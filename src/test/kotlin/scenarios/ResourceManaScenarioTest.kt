package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.engine.support.GameTestDriver
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AbilityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.discovery.*
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

class ResourceManaScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    val traces = mutableListOf<ResourceManaTrace>()
    val plan by lazy { deathPairReport(catalog, "fixture", "Viscera Seer", "Pitiless Plunderer").relationships.single() }
    val producer by lazy { treasureProduction(PathwayExtractor().extract(listOf(card("Pitiless Plunderer")))).single() }

    fun scene(): GameTestDriver = scenarioDriver(*listOf("Viscera Seer", "Pitiless Plunderer", "Hill Giant",
        "Sign in Blood", "Costly Plunder", "Duress", "Swamp", "Mountain").map(::card).toTypedArray(), treasureDefinition)
        .also {
            it.putCreatureOnBattlefield(it.player1, "Viscera Seer")
            it.putCreatureOnBattlefield(it.player1, "Pitiless Plunderer")
        }

    fun GameTestDriver.createTreasure(): TreasureArrival {
        val seer = checkNotNull(findPermanent(player1, "Viscera Seer"))
        val plunderer = checkNotNull(findPermanent(player1, "Pitiless Plunderer"))
        val victim = putCreatureOnBattlefield(player1, "Hill Giant")
        val action = ActivateAbility(player1, seer, card("Viscera Seer").script.activatedAbilities.single().id,
            costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(victim)))
        val original = state
        val activation = submit(action)
        activation.error shouldBe null
        val paid = plan.producer.observePayment(original, state, action, activation.events, services)
        withClue(paid.reason) { paid.verdict shouldBe Verdict.MATCH }
        val triggered = plan.observeTrigger(original, state, activation.events, paid,
            checkNotNull(original.objectRef(plunderer)), services)
        withClue(triggered.reason) { triggered.verdict shouldBe Verdict.MATCH }
        val before = state
        val mark = events.size
        bothPass().error shouldBe null
        val resolution = triggered.observeResolution(before, state, events.drop(mark))
        val trace = NativeDeathTrace("paid creature death and resolved Treasure trigger", paid, triggered, resolution)
        val arrival = checkNotNull(producer.observeArrival(trace, state)) {
            "Missing exact Treasure arrival; ${resolution.reason}, ${resolution.outcomes}, ${producer.outcomes}"
        }
        resolvePendingActions()
        return arrival
    }

    fun GameTestDriver.use(resource: TreasureArrival, color: Color): TreasureUse {
        val action = ActivateAbility(player1, resource.resource.entityId, treasureAbility.id)
        val before = state
        val mark = events.size
        submit(action).error shouldBe null
        val choice = checkNotNull(pendingDecision as? ChooseColorDecision)
        submitDecision(choice.playerId, ColorChosenResponse(choice.id, color)).error shouldBe null
        val use = resource.observeUse(before, state, action, events.drop(mark), services)
        withClue(use.reason) { use.production?.unit?.color shouldBe color }
        val stale = resource.copy(resource = resource.resource.copy(generation = resource.resource.generation + 1))
        stale.observeUse(before, state, action, events.drop(mark), services).availability shouldBe Verdict.NO_MATCH
        checkNotNull(use.consumption).departure.toZone shouldBe Zone.GRAVEYARD
        state.stack shouldBe before.stack
        return use
    }

    fun GameTestDriver.tapBasic(land: EntityId, color: Color) {
        submit(ActivateAbility(player1, land, AbilityId.intrinsicMana(color.symbol))).error shouldBe null
    }

    fun GameTestDriver.castObserved(name: String, resources: List<TreasureUse>, sacrifice: TreasureArrival? = null,
        label: String = name): ManaPaymentObservation {
        val spell = putCardInHand(player1, name)
        val targets = if (name == "Costly Plunder") emptyList()
            else listOf(ChosenTarget.Player(if (name == "Duress") player2 else player1))
        val action = CastSpell(player1, spell, targets, paymentStrategy = PaymentStrategy.FromPool,
            additionalCostPayment = sacrifice?.let { AdditionalCostPayment(sacrificedPermanents = listOf(it.resource.entityId)) })
        val before = state
        val result = submit(action)
        val requirement = manaRequirements(card(name)).first { it.activation == null }
        return requirement.observeCast(before, action, result, resources, services).also {
            traces += ResourceManaTrace(label, resources, it)
        }
    }

    test("two separate Plunderer Treasures fund the two black pips after one or zero fails") {
        val g = scene()
        val first = g.createTreasure()
        g.state.resourceManaPool(g.player1).total shouldBe 0
        val unused = TreasureUse(first, g.player1, Verdict.MATCH, reason = "Created, no activation submitted")
        g.castObserved("Sign in Blood", listOf(unused), label = "existing Treasure produces no mana by itself").accepted shouldBe Verdict.NO_MATCH
        val one = g.use(first, Color.BLACK)
        g.castObserved("Sign in Blood", listOf(one), label = "one black cannot pay two pips").also {
            it.accepted shouldBe Verdict.NO_MATCH
            it.before.black shouldBe 1
            it.after.black shouldBe 1
        }
        val second = g.createTreasure()
        (first.resource != second.resource) shouldBe true
        val two = g.use(second, Color.BLACK)
        val payment = g.castObserved("Sign in Blood", listOf(one, two), label = "two witnessed Treasures pay BB")
        withClue(payment.reason) { payment.accepted shouldBe Verdict.MATCH; payment.attribution shouldBe Verdict.MATCH }
        payment.spent?.black shouldBe 2
        payment.contributingTreasures.toSet() shouldBe setOf(first.resource, second.resource)
        g.getLifeTotal(g.player1) shouldBe 20
        g.state.stack.lastOrNull() shouldBe payment.stack?.entityId
        val beforeResolution = g.state
        val mark = g.events.size
        g.resolvePendingActions()
        g.getLifeTotal(g.player1) shouldBe 18
        val resolution = checkNotNull(payment.observeResolution(beforeResolution, g.state, g.events.drop(mark)))
        resolution.outcomes.filterIsInstance<CardsDrawnEvent>().sumOf { it.count } shouldBe 2
        traces[traces.lastIndex] = traces.last().copy(resolution = resolution)
        g.castObserved("Duress", listOf(one, two), label = "spent black mana cannot be reused").accepted shouldBe Verdict.NO_MATCH
    }

    test("one specifically observed black unit establishes Duress") {
        val g = scene()
        val use = g.use(g.createTreasure(), Color.BLACK)
        val payment = g.castObserved("Duress", listOf(use), label = "one exact Treasure pays B")
        withClue(payment.reason) { payment.attribution shouldBe Verdict.MATCH }
        payment.contributingTreasures shouldBe listOf(use.creation.resource)
        payment.after.total shouldBe 0
    }

    test("red is not black and unspent colored mana expires while a new Treasure can remain") {
        val g = scene()
        val used = g.use(g.createTreasure(), Color.RED)
        g.castObserved("Duress", listOf(used), label = "red cannot pay B").accepted shouldBe Verdict.NO_MATCH
        val idle = g.createTreasure()
        val earlier = g.state
        earlier.resourceManaPool(g.player1).red shouldBe 1
        g.passPriorityUntil(Step.BEGIN_COMBAT)
        g.state.isCurrentObject(idle.resource) shouldBe true
        g.state.resourceManaPool(g.player1).total shouldBe 0
        g.state.resourceManaPool(g.player1).manaUnits shouldBe emptyList()
        traces[traces.lastIndex] = traces.last().copy(emptying = ManaEmptyingObservation(g.player1, earlier.step,
            g.state.step, earlier.resourceManaPool(g.player1), g.state.resourceManaPool(g.player1), idle.resource))
    }

    test("partial black payment with competing native sources leaves exact attribution unresolved") {
        val g = scene()
        val swamp = g.putPermanentOnBattlefield(g.player1, "Swamp")
        val use = g.use(g.createTreasure(), Color.BLACK)
        g.tapBasic(swamp, Color.BLACK)
        val payment = g.castObserved("Duress", listOf(use), label = "competing black sources")
        withClue(payment.reason) {
            payment.accepted shouldBe Verdict.MATCH
            payment.attribution shouldBe Verdict.UNKNOWN
        }
        payment.before.black shouldBe 2
        payment.after.black shouldBe 1
    }

    test("direct artifact sacrifice is independent of mana and the departed Treasure cannot activate") {
        val g = scene()
        val treasure = g.createTreasure()
        val unused = TreasureUse(treasure, g.player1, Verdict.MATCH, reason = "Available at casting announcement")
        val swamp = g.putPermanentOnBattlefield(g.player1, "Swamp")
        val mountain = g.putPermanentOnBattlefield(g.player1, "Mountain")
        g.tapBasic(swamp, Color.BLACK)
        g.tapBasic(mountain, Color.RED)
        val mark = g.events.size
        val paid = g.castObserved("Costly Plunder", listOf(unused), treasure, "direct sacrifice with independent mana")
        withClue(paid.reason) { paid.accepted shouldBe Verdict.MATCH }
        paid.spent?.total shouldBe 2
        paid.separateSacrifices.flatMap { it.permanentIds } shouldBe listOf(treasure.resource.entityId)
        paid.separateDepartures.single().oldObject shouldBe treasure.resource
        g.events.drop(mark).filterIsInstance<ManaAddedEvent>() shouldBe emptyList()
        g.state.isCurrentObject(treasure.resource) shouldBe false
        val action = ActivateAbility(g.player1, treasure.resource.entityId, treasureAbility.id, manaColorChoice = Color.BLACK)
        val before = g.state
        val rejected = g.submit(action)
        check(rejected.error != null)
        treasure.observeUse(before, g.state, action, rejected.events, g.services).availability shouldBe Verdict.NO_MATCH
        g.state.resourceManaPool(g.player1).total shouldBe 0
    }

    afterSpec {
        val path = System.getenv("MTG_RESOURCE_MANA_RECEIPT") ?: return@afterSpec
        val build = Properties().apply {
            ResourceManaScenarioTest::class.java.classLoader.getResourceAsStream("application-build.properties")?.use(::load)
        }
        val receipt = ResourceManaReceipt(build.getProperty("revision", "unknown"), ARGENTUM_SHA, traces.toList())
        val encoded = reportJson.encodeToString(ResourceManaReceipt.serializer(), receipt)
        reportJson.decodeFromString(ResourceManaReceipt.serializer(), encoded) shouldBe receipt
        Files.writeString(Path.of(path), encoded)
    }
})
