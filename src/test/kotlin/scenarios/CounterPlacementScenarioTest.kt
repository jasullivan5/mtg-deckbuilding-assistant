package dev.mtg.assistant

import com.wingedsheep.engine.core.CastSpell
import com.wingedsheep.engine.core.ActivateAbility
import com.wingedsheep.engine.core.CountersAddedEvent
import com.wingedsheep.engine.core.PaymentStrategy
import com.wingedsheep.engine.core.ChooseTargetsDecision
import com.wingedsheep.engine.core.GameAction
import com.wingedsheep.engine.core.PassPriority
import com.wingedsheep.engine.core.SubmitDecision
import com.wingedsheep.engine.core.TargetsResponse
import com.wingedsheep.engine.state.components.battlefield.CountersComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.CounterType
import dev.mtg.assistant.discovery.CounterTransformation
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class CounterPlacementScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    val plus = CounterType.PLUS_ONE_PLUS_ONE

    for ((modifiers, expected, transformation) in listOf(
        Triple(emptyList(), 1, null),
        Triple(listOf("Hardened Scales"), 2, CounterTransformation.Additive(1)),
        Triple(listOf("Branching Evolution"), 2, CounterTransformation.Multiplicative(2)),
        Triple(listOf("Hardened Scales", "Branching Evolution"), 4, null)
    )) test("evaluation follows a native Rishkar placement with modifiers $modifiers") {
        val cards = (listOf("Rishkar, Peema Renegade", "Walking Corpse") + modifiers).map(::card)
        val d = scenarioDriver(*cards.toTypedArray())
        val me = d.player1
        val opponent = d.player2
        val objective = EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT
        val services = nativeResearchServices(cards)
        val observer = EvaluationAttribution(me, opponent, mapOf(objective to setOf(cards.first().name)), services = services)
        var at = 0
        fun submit(action: GameAction) {
            val before = d.state
            val result = d.submit(action)
            result.error shouldBe null
            observer.observe(++at, StepRecord(before.turnNumber, before.step, "counter control", null, null,
                0.0, action, result.outcome, result.events), before, d.state)
        }
        val mine = d.putCreatureOnBattlefield(me, "Walking Corpse")
        val theirs = d.putCreatureOnBattlefield(opponent, "Walking Corpse")
        d.removeSummoningSickness(mine)
        modifiers.forEach { d.putPermanentOnBattlefield(me, it) }
        d.giveMana(me, Color.GREEN, 3)
        val rishkar = d.putCardInHand(me, cards.first().name)
        submit(CastSpell(me, rishkar, paymentStrategy = PaymentStrategy.FromPool))
        repeat(2) { submit(PassPriority(checkNotNull(d.state.priorityPlayerId))) }
        val decision = d.state.pendingDecision as ChooseTargetsDecision
        val index = decision.targetRequirements.single().index
        val response = TargetsResponse(decision.id, mapOf(index to listOf(mine, theirs)))
        NativeSampling.targetResponses(decision).size shouldBe 0
        NativeSampling.targetResponses(decision, twoTargetPrompts = true).any {
            it.selectedTargets.getValue(index).toSet() == setOf(mine, theirs)
        } shouldBe true
        submit(SubmitDecision(me, response))
        repeat(2) { submit(PassPriority(checkNotNull(d.state.priorityPlayerId))) }
        val placementAt = at
        val resolved = observer.result().getValue(objective)
        resolved.observed shouldBe expected
        resolved.inferred shouldBe expected
        val placement = checkNotNull(resolved.examples.single().placement)
        placement.requested shouldBe 1
        placement.withoutStaticModifiers shouldBe 1
        placement.event.entityId shouldBe mine
        placement.modifier?.transformation shouldBe transformation
        val counters = checkNotNull(resolved.counters)
        counters.targetOpportunities.single().eligibleCreatures shouldBe 2
        counters.unresolvedQuantity shouldBe if (modifiers.size == 2) 3 else 0
        d.state.battlefieldPlusOneCounters(me) shouldBe expected
        d.state.battlefieldPlusOneCounters(opponent) shouldBe 1
        val grant = services.castPermissionUtils.getStaticGrantedAbilitiesWithGranter(mine, d.state)
            .single { it.granterId == rishkar }
        submit(ActivateAbility(me, mine, grant.ability.id))
        val manaWindow = observer.result(at..at).getValue(objective)
        manaWindow.observed shouldBe 0
        manaWindow.counters?.dependentMana?.single()?.amount shouldBe 1
        observer.result(placementAt..placementAt).getValue(objective).counters?.dependentMana shouldBe emptyList()
    }

    test("evaluation binds a fixed named target on an authored creature trigger") {
        val beetle = card("Ironshell Beetle")
        val scales = card("Hardened Scales")
        val d = scenarioDriver(beetle, scales)
        val me = d.player1
        d.putPermanentOnBattlefield(me, scales.name)
        d.giveMana(me, Color.GREEN, 2)
        val entrant = d.putCardInHand(me, beetle.name)
        d.submit(CastSpell(me, entrant, paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.bothPass().error shouldBe null
        d.submitTargetSelection(me, listOf(entrant)).error shouldBe null
        val before = d.state
        val result = d.bothPass()
        result.error shouldBe null
        val objective = EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT
        val observer = EvaluationAttribution(me, d.player2, mapOf(objective to setOf(beetle.name)),
            services = nativeResearchServices(listOf(beetle, scales)))
        observer.observe(1, StepRecord(before.turnNumber, before.step, "named target control", null, null,
            0.0, null, result.outcome, result.events), before, d.state)
        val observed = observer.result().getValue(objective)
        observed.observed shouldBe 2
        observed.examples.single().source shouldBe beetle.name
        observed.examples.single().placement?.modifier?.extra shouldBe 1
    }

    test("Steel Overseer places one counter per controlled artifact creature") {
        val overseer = card("Steel Overseer")
        val ordinary = card("Walking Corpse")
        val d = scenarioDriver(overseer, ordinary)
        val me = d.player1
        val source = d.putCreatureOnBattlefield(me, overseer.name)
        val other = d.putCreatureOnBattlefield(me, overseer.name)
        d.putCreatureOnBattlefield(d.player2, overseer.name)
        d.putCreatureOnBattlefield(me, ordinary.name)
        d.removeSummoningSickness(source)

        d.submit(ActivateAbility(me, source, overseer.activatedAbilities.single().id)).error shouldBe null
        d.resolvePendingActions()
        val placements = d.events.filterIsInstance<CountersAddedEvent>().filter { it.counterType == plus }
        placements.associate { it.entityId to it.amount } shouldBe mapOf(source to 1, other to 1)
        placements.size shouldBe 2
    }

    test("Doubling Season doubles Jace Beleren's entry but skips the loyalty cost") {
        val season = card("Doubling Season")
        val jace = card("Jace Beleren")
        val d = scenarioDriver(season, jace)
        val me = d.player1
        d.giveMana(me, Color.GREEN, 5)
        d.submit(CastSpell(me, d.putCardInHand(me, season.name), paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.resolvePendingActions()
        d.giveMana(me, Color.BLUE, 3)
        val walker = d.putCardInHand(me, jace.name)
        d.submit(CastSpell(me, walker, paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.resolvePendingActions()
        fun loyalty() = d.state.getEntity(walker)?.get<CountersComponent>()?.getCount(CounterType.LOYALTY)
        loyalty() shouldBe 6
        d.submit(ActivateAbility(me, walker, jace.activatedAbilities.first().id)).error shouldBe null
        loyalty() shouldBe 8
    }

    test("Doubling Season modifies Travel Preparations only for the qualifying recipient") {
        val season = card("Doubling Season")
        val travel = card("Travel Preparations")
        val body = card("Walking Corpse")
        val d = scenarioDriver(season, travel, body)
        val me = d.player1
        val mine = d.putCreatureOnBattlefield(me, body.name)
        val theirs = d.putCreatureOnBattlefield(d.player2, body.name)
        d.giveMana(me, Color.GREEN, 7)
        d.submit(CastSpell(me, d.putCardInHand(me, season.name), paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.resolvePendingActions()
        d.submit(CastSpell(me, d.putCardInHand(me, travel.name), listOf(ChosenTarget.Permanent(mine), ChosenTarget.Permanent(theirs)),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.resolvePendingActions()
        val additions = d.events.filterIsInstance<CountersAddedEvent>().filter { it.counterType == plus }
        for ((recipient, expected) in listOf(mine to 2, theirs to 1)) {
            additions.filter { it.entityId == recipient }.map { it.amount } shouldBe listOf(expected)
            d.state.getEntity(recipient)?.get<CountersComponent>()?.getCount(plus) shouldBe expected
        }
    }

    for ((withSeason, x) in listOf(false to 2, true to 2, true to 0))
        test("Walking Ballista entry with Doubling Season=$withSeason and X=$x") {
            val season = card("Doubling Season")
            val ballista = card("Walking Ballista")
            val d = scenarioDriver(season, ballista)
            val me = d.player1
            d.giveMana(me, Color.GREEN, 9)
            if (withSeason) {
                d.submit(CastSpell(me, d.putCardInHand(me, season.name), paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
                d.resolvePendingActions()
            }
            val entrant = d.putCardInHand(me, ballista.name)
            d.submit(CastSpell(me, entrant, xValue = x, paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
            d.resolvePendingActions()
            val expected = if (withSeason) x * 2 else x
            d.events.filterIsInstance<CountersAddedEvent>().filter { it.entityId == entrant && it.counterType == plus }
                .map { it.amount } shouldBe if (expected == 0) emptyList() else listOf(expected)
            (d.state.getEntity(entrant)?.get<CountersComponent>()?.getCount(plus) ?: 0) shouldBe expected
        }

    for (scalesActive in listOf(false, true)) test("Travel Preparations places counters on chosen creatures with Scales active=$scalesActive") {
        val scales = card("Hardened Scales")
        val travel = card("Travel Preparations")
        val body = card("Walking Corpse")
        val d = scenarioDriver(scales, travel, body)
        val me = d.player1
        val mine = d.putCreatureOnBattlefield(me, body.name)
        val theirs = d.putCreatureOnBattlefield(d.player2, body.name)
        d.giveMana(me, Color.GREEN, 3)
        if (scalesActive) {
            d.submit(CastSpell(me, d.putCardInHand(me, scales.name), paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
            d.resolvePendingActions()
        }
        d.submit(CastSpell(me, d.putCardInHand(me, travel.name), listOf(ChosenTarget.Permanent(mine), ChosenTarget.Permanent(theirs)),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.resolvePendingActions()
        val additions = d.events.filterIsInstance<CountersAddedEvent>().filter { it.counterType == plus }
        additions.filter { it.entityId == mine }.map { it.amount } shouldBe listOf(if (scalesActive) 2 else 1)
        additions.filter { it.entityId == theirs }.map { it.amount } shouldBe listOf(1)
    }

    for (x in listOf(0, 1)) test("Walking Ballista entry under Hardened Scales with X=$x") {
        val scales = card("Hardened Scales")
        val ballista = card("Walking Ballista")
        val d = scenarioDriver(scales, ballista)
        val me = d.player1
        d.giveMana(me, Color.GREEN, 5)
        d.submit(CastSpell(me, d.putCardInHand(me, scales.name), paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.resolvePendingActions()
        val entrant = d.putCardInHand(me, ballista.name)
        d.submit(CastSpell(me, entrant, xValue = x, paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.resolvePendingActions()
        d.events.filterIsInstance<CountersAddedEvent>().filter { it.entityId == entrant && it.counterType == plus }
            .map { it.amount } shouldBe if (x == 0) emptyList() else listOf(2)
        (d.state.getEntity(entrant)?.get<CountersComponent>()?.getCount(plus) ?: 0) shouldBe if (x == 0) 0 else 2
    }
})
