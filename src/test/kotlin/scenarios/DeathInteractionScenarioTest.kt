package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.engine.support.GameTestDriver
import com.wingedsheep.mtg.sets.tokens.PredefinedTokens
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.discovery.*
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

class DeathInteractionScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    val traces = mutableListOf<NativeDeathTrace>()
    fun card(name: String) = checkNotNull(catalog.card(name)) { "Missing native scenario card: $name" }
    fun game(vararg names: String) = scenarioDriver(*names.distinct().map(::card).toTypedArray()).also {
        it.registerCards(PredefinedTokens.allTokens)
    }
    fun pair(a: String,b: String, conditions: DeathPairConditions = DeathPairConditions()) =
        deathPairReport(catalog,"fixture",a,b,conditions).relationships.single()
    fun GameTestDriver.priority(player: EntityId) {
        if (priorityPlayer != player) passPriority(checkNotNull(priorityPlayer)).error shouldBe null
        priorityPlayer shouldBe player
    }
    fun GameTestDriver.cast(name: String, player: EntityId = player1, target: EntityId? = null) {
        priority(player)
        Color.entries.forEach { giveMana(player,it,8) }
        val spell = putCardInHand(player,name)
        submit(CastSpell(player,spell,target?.let { listOf(ChosenTarget.Permanent(it)) }.orEmpty(),
            paymentStrategy=PaymentStrategy.FromPool)).error shouldBe null
        bothPass().error shouldBe null
    }
    fun GameTestDriver.placeTriggers(artistTarget: EntityId? = null) {
        repeat(8) {
            when (val choice = pendingDecision) {
                is OrderTriggersDecision -> submitDecision(choice.playerId,TriggerOrderResponse(choice.id,choice.triggers.indices.toList())).error shouldBe null
                is ChooseTargetsDecision -> submitTargetSelection(choice.playerId,listOf(checkNotNull(artistTarget))).error shouldBe null
                null -> return
                else -> error("Unexpected decision: $choice")
            }
        }
        error("Native trigger placement did not finish")
    }
    fun GameTestDriver.seer(source: EntityId, victim: EntityId) = ActivateAbility(player1,source,
        card("Viscera Seer").script.activatedAbilities.single().id,costPayment=AdditionalCostPayment(sacrificedPermanents=listOf(victim)))
    fun GameTestDriver.mogg(source: EntityId, player: EntityId, victim: EntityId?) = ActivateAbility(player,source,
        card("Mogg Fanatic").script.activatedAbilities.single().id,victim?.let { listOf(ChosenTarget.Player(it)) }.orEmpty())
    fun GameTestDriver.payment(plan: DeathInteraction, before: GameState, action: ActivateAbility, mark: Int,
        expected: Verdict = Verdict.MATCH): DeathPaymentObservation =
        plan.producer.observePayment(before,state,action,events.drop(mark),services).also {
            withClue(it.reason) { it.verdict shouldBe expected }
        }
    fun GameTestDriver.witness(plan: DeathInteraction, before: GameState, payment: DeathPaymentObservation, mark: Int,
        responder: EntityId, verdict: Verdict = Verdict.MATCH): DeathTriggerObservation =
        plan.observeTrigger(before,state,events.drop(mark),payment,checkNotNull(before.objectRef(responder)),services).also {
            withClue(it.reason) { it.verdict shouldBe verdict }
        }
    fun GameTestDriver.resolveResponses(scenario: String, pay: DeathPaymentObservation, placements: List<DeathTriggerObservation>) :
        List<DeathResolutionObservation> {
        val positive = placements.filter { it.verdict == Verdict.MATCH }.associateBy { it.stack!!.entityId }
        val resolved = List(positive.size) {
            val before = state
            val trigger = positive.getValue(before.stack.last())
            val mark = events.size
            bothPass().error shouldBe null
            val observation = trigger.observeResolution(before,state,events.drop(mark))
            withClue(observation.reason) { observation.verdict shouldBe Verdict.MATCH }
            traces += NativeDeathTrace(scenario,pay,trigger,observation)
            observation
        }
        placements.filter { it.verdict != Verdict.MATCH }.forEach { traces += NativeDeathTrace(scenario,pay,it) }
        return resolved
    }

    test("a token and a nontoken independently place same-name, life, Treasure and draw responses") {
        val seerName = "Viscera Seer"
        val zulaport = "Zulaport Cutthroat"
        val pitiless = "Pitiless Plunderer"
        val grim = "Grim Haruspex"
        val g = game(seerName,zulaport,pitiless,grim,"Raise the Alarm","Hill Giant")
        g.cast("Raise the Alarm")
        val token = g.tokenIds(g.player1).first()
        val source = g.putCreatureOnBattlefield(g.player1,seerName)
        val non = g.putCreatureOnBattlefield(g.player1,"Hill Giant")
        val responders = listOf(zulaport,zulaport,pitiless,grim).map { it to g.putCreatureOnBattlefield(g.player1,it) }
        for (victim in listOf(token,non)) {
            val before = g.state
            val mark = g.events.size
            val action = g.seer(source,victim)
            g.submit(action).error shouldBe null
            g.placeTriggers()
            val pay = g.payment(pair(seerName,zulaport),before,action,mark)
            pay.departure?.lastKnown?.wasToken shouldBe (victim == token)
            val witnesses = responders.map { (name,id) ->
                g.witness(pair(seerName,name),before,pay,mark,id,
                    if (name == grim && victim == token) Verdict.NO_MATCH else Verdict.MATCH)
            }
            witnesses.filter { it.verdict == Verdict.MATCH }.map { it.stack }.toSet().size shouldBe
                if (victim == token) 3 else 4
            val wrong = checkNotNull(before.objectRef(responders.first().second))
            pair(seerName,zulaport).observeTrigger(before,g.state,g.events.drop(mark),pay,
                wrong.copy(generation=wrong.generation+1),g.services).verdict shouldBe Verdict.UNKNOWN
            val outcomes = g.resolveResponses(if (victim == token) "token and independent responders" else "nontoken and independent responders",pay,witnesses)
                .flatMap { it.outcomes }
            outcomes.filterIsInstance<LifeChangedEvent>().count { it.reason == LifeChangeReason.LIFE_LOSS } shouldBe 2
            outcomes.filterIsInstance<LifeChangedEvent>().count { it.reason == LifeChangeReason.LIFE_GAIN } shouldBe 2
            outcomes.filterIsInstance<ZoneChangeEvent>().count { it.toZone == Zone.BATTLEFIELD } shouldBe 1
            outcomes.filterIsInstance<CardsDrawnEvent>().size shouldBe if (victim == token) 0 else 1
            g.state.stack.single() shouldBe pay.activationStack?.entityId
            g.resolvePendingActions()
        }
    }

    test("Mogg pays itself and Zulaport resolves before the independent damage ability") {
        val a = "Mogg Fanatic"; val b = "Zulaport Cutthroat"
        val g = game(a,b)
        val source = g.putCreatureOnBattlefield(g.player1,a)
        val responder = g.putCreatureOnBattlefield(g.player1,b)
        val plan = pair(a,b)
        val before = g.state
        val illegal = g.submit(g.mogg(source,g.player1,null))
        (illegal.error != null) shouldBe true
        g.state.objectRef(source) shouldBe before.objectRef(source)
        plan.producer.observePayment(before,g.state,g.mogg(source,g.player1,null),illegal.events,g.services).verdict shouldBe Verdict.UNKNOWN
        val mark = g.events.size
        val action = g.mogg(source,g.player1,g.player2)
        g.submit(action).error shouldBe null
        val pay = g.payment(plan,before,action,mark)
        pay.source shouldBe pay.departure?.oldObject
        val trigger = g.witness(plan,before,pay,mark,responder)
        g.state.stack shouldBe listOf(pay.activationStack!!.entityId,trigger.stack!!.entityId)
        g.resolveResponses("source sacrifice before damage",pay,listOf(trigger))
        g.getLifeTotal(g.player2) shouldBe 19
        g.state.stack.single() shouldBe pay.activationStack.entityId
        g.resolvePendingActions()
        g.getLifeTotal(g.player2) shouldBe 18
    }

    test("another excludes Haruspex itself while an independent self-only death ability responds") {
        val a = "Viscera Seer"; val b = "Grim Haruspex"; val self = "Doomed Dissenter"
        val g = game(a,b,self,"Zulaport Cutthroat")
        val source = g.putCreatureOnBattlefield(g.player1,a)
        val grim = g.putCreatureOnBattlefield(g.player1,b)
        val doomed = g.putCreatureOnBattlefield(g.player1,self)
        val zulaport = g.putCreatureOnBattlefield(g.player1,"Zulaport Cutthroat")
        for ((name,victim) in listOf(b to grim,self to doomed)) {
            val before = g.state
            val mark = g.events.size
            val action = g.seer(source,victim)
            val plan = pair(a,name)
            g.submit(action).error shouldBe null
            g.placeTriggers()
            val pay = g.payment(plan,before,action,mark)
            val trigger = g.witness(plan,before,pay,mark,victim,if (victim == grim) Verdict.NO_MATCH else Verdict.MATCH)
            val inclusive = g.witness(pair(a,"Zulaport Cutthroat"),before,pay,mark,zulaport)
            g.resolveResponses("self versus another",pay,listOf(trigger,inclusive))
            g.resolvePendingActions()
        }
    }

    test("Blood Artist sees opposing death and the announced player can become illegal") {
        val a = "Mogg Fanatic"; val b = "Blood Artist"; val controlled = "Zulaport Cutthroat"
        for (protect in listOf(false,true)) {
            val g = game(a,b,controlled,"Vedalken Orrery","Leyline of Sanctity")
            val source = g.putCreatureOnBattlefield(g.player2,a)
            val artist = g.putCreatureOnBattlefield(g.player1,b)
            val zulaport = g.putCreatureOnBattlefield(g.player1,controlled)
            if (protect) g.putPermanentOnBattlefield(g.player2,"Vedalken Orrery")
            val opposite = DeathPairConditions(DeathResponderController.OPPONENT)
            val plan = pair(a,b,opposite)
            g.priority(g.player2)
            val before = g.state
            val mark = g.events.size
            val action = g.mogg(source,g.player2,g.player1)
            g.submit(action).error shouldBe null
            g.placeTriggers(g.player2)
            val pay = g.payment(plan,before,action,mark)
            val placed = g.witness(plan,before,pay,mark,artist)
            placed.controller shouldBe g.player1
            placed.targets?.targets shouldBe listOf(ChosenTarget.Player(g.player2))
            val excluded = g.witness(pair(a,controlled,opposite),before,pay,mark,zulaport,Verdict.NO_MATCH)
            if (protect) g.cast("Leyline of Sanctity",g.player2)
            val old = g.state
            val resolutionMark = g.events.size
            g.bothPass().error shouldBe null
            val resolution = placed.observeResolution(old,g.state,g.events.drop(resolutionMark))
            withClue(resolution.reason) { resolution.verdict shouldBe if (protect) Verdict.NO_MATCH else Verdict.MATCH }
            g.getLifeTotal(g.player1) shouldBe if (protect) 20 else 21
            g.getLifeTotal(g.player2) shouldBe if (protect) 20 else 19
            traces += NativeDeathTrace(if (protect) "Blood Artist target becomes illegal" else "Blood Artist sees opposing death",pay,placed,resolution)
            traces += NativeDeathTrace("controlled responder rejects opposing death",pay,excluded)
        }
    }

    test("borrowed creature dies under the payer's control and goes to its owner's graveyard") {
        val a = "Viscera Seer"; val b = "Zulaport Cutthroat"
        val g = game(a,b,"Flash Conscription","Hill Giant")
        val source = g.putCreatureOnBattlefield(g.player1,a)
        val responder = g.putCreatureOnBattlefield(g.player1,b)
        val victim = g.putCreatureOnBattlefield(g.player2,"Hill Giant")
        val unpaid = g.state
        val failedMark = g.events.size
        val illegal = g.seer(source,victim)
        check(g.submit(illegal).error != null)
        g.events.drop(failedMark).filterIsInstance<PermanentsSacrificedEvent>() shouldBe emptyList()
        g.payment(pair(a,b),unpaid,illegal,failedMark,Verdict.UNKNOWN)
        g.cast("Flash Conscription",target=victim)
        val before = g.state
        val mark = g.events.size
        val action = g.seer(source,victim)
        g.submit(action).error shouldBe null
        val plan = pair(a,b,DeathPairConditions(owner=DeathOwner.OPPONENT))
        val pay = g.payment(plan,before,action,mark)
        pay.departure?.ownerId shouldBe g.player2
        pay.departure?.lastKnown?.controllerId shouldBe g.player1
        (victim in g.state.getGraveyard(g.player2)) shouldBe true
        g.resolveResponses("borrowed creature and owner graveyard",pay,listOf(g.witness(plan,before,pay,mark,responder)))
    }

    test("Rest in Peace preserves payment but removes the required native death") {
        val a = "Viscera Seer"; val b = "Pitiless Plunderer"
        val g = game(a,b,"Rest in Peace","Hill Giant")
        val source = g.putCreatureOnBattlefield(g.player1,a)
        val responder = g.putCreatureOnBattlefield(g.player1,b)
        val victim = g.putCreatureOnBattlefield(g.player1,"Hill Giant")
        g.putPermanentOnBattlefield(g.player2,"Rest in Peace")
        val before = g.state
        val mark = g.events.size
        val action = g.seer(source,victim)
        g.submit(action).error shouldBe null
        val plan = pair(a,b)
        val pay = g.payment(plan,before,action,mark,Verdict.NO_MATCH)
        pay.departure?.toZone shouldBe Zone.EXILE
        g.events.drop(mark).filterIsInstance<AbilityTriggeredEvent>() shouldBe emptyList()
        val excluded = g.witness(plan,before,pay,mark,responder,Verdict.NO_MATCH)
        traces += NativeDeathTrace("replacement redirects payment to exile",pay,excluded)
    }

    afterSpec {
        val path = System.getenv("MTG_DEATH_TRACE_RECEIPT") ?: return@afterSpec
        val build = Properties().apply {
            DeathInteractionScenarioTest::class.java.classLoader.getResourceAsStream("application-build.properties")?.use(::load)
        }
        Files.writeString(Path.of(path),reportJson.encodeToString(NativeDeathReceipt.serializer(),
            NativeDeathReceipt(build.getProperty("revision","unknown"),ARGENTUM_SHA,traces.toList())))
    }
})
