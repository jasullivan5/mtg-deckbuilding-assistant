package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.components.battlefield.CountersComponent
import com.wingedsheep.engine.state.components.combat.AttackersDeclaredThisCombatComponent
import com.wingedsheep.engine.state.components.combat.BlockersDeclaredThisCombatComponent
import com.wingedsheep.engine.state.components.player.ManaPoolComponent
import com.wingedsheep.engine.state.components.stack.ActivatedAbilityOnStackComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.Step
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class CommanderResourceInvestmentTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    val bill by lazy { card("Bristly Bill, Spine Sower") }
    val bear by lazy { card("Runeclaw Bear") }
    val rishkar by lazy { card("Rishkar, Peema Renegade") }
    val baloth by lazy { card("Rumbling Baloth") }
    val bolt by lazy { card("Lightning Bolt") }
    val counter = CounterType.PLUS_ONE_PLUS_ONE

    for (method in listOf("automatic", "explicit", "pool", "short")) {
        test("Bristly Bill payment control with $method payment") {
            val d = scenarioDriver(bill, bear)
            val me = d.player1
            val lands = if (method in listOf("automatic", "explicit")) {
                List(5) { d.putLandOnBattlefield(me, "Forest") }
            } else emptyList()
            val source = d.putCreatureOnBattlefield(me, bill.name)
            val recipient = d.putCreatureOnBattlefield(me, bear.name)
            d.addComponent(recipient, CountersComponent(mapOf(counter to 2)))
            val strategy = when (method) {
                "automatic" -> PaymentStrategy.AutoPay
                "explicit" -> PaymentStrategy.Explicit(lands)
                else -> PaymentStrategy.FromPool
            }
            if (method == "pool") d.giveMana(me, Color.GREEN, 6)
            if (method == "short") d.giveMana(me, Color.GREEN, 4)
            fun pool() = d.state.getEntity(me)?.get<ManaPoolComponent>()?.green ?: 0
            val before = pool()
            val action = ActivateAbility(me, source, bill.activatedAbilities.single().id, paymentStrategy = strategy)
            val result = d.submit(action)
            val receipts = result.events.filterIsInstance<ManaSpentEvent>()
            val addedMana = result.events.filterIsInstance<ManaAddedEvent>().sumOf { it.total }
            if (method == "short") {
                (result.outcome is Outcome.Rejected) shouldBe true
                result.events shouldBe emptyList()
                pool() shouldBe before
                d.stackSize shouldBe 0
                d.state.battlefieldPlusOneCounters(me) shouldBe 2
                println("payment $method rejected pool=$before->${pool()} spentReceipt=0")
            } else {
                result.error shouldBe null
                val receipt = receipts.single()
                receipt.playerId shouldBe me
                receipt.green shouldBe 5
                receipt.total shouldBe 5
                val paid = d.state.getEntity(d.state.stack.single())!!.get<ActivatedAbilityOnStackComponent>()!!.manaSpent
                paid.green shouldBe 5
                pool() shouldBe if (method == "pool") 1 else 0
                val tapped = lands.count(d::isTapped)
                tapped shouldBe lands.size
                val after = pool()
                d.bothPass().events.filterIsInstance<CountersAddedEvent>().single().amount shouldBe 2
                d.state.battlefieldPlusOneCounters(me) shouldBe 4
                println("payment $method pool=$before->$after tapped=$tapped stackSpent=${paid.total} spentReceipt=${receipt.total} addedManaReceipt=$addedMana countersAdded=2")
            }
        }
    }

    test("matched combat window compares doubling, development and conservation under a Rishkar removal control") {
        val cards = listOf(bill, bear, rishkar, baloth, bolt)
        val d = scenarioDriver(*cards.toTypedArray())
        val services = nativeResearchServices(cards)
        val me = d.player1
        val opponent = d.player2
        val lands = List(4) { d.putLandOnBattlefield(me, "Forest") }
        val commander = d.putCreatureOnBattlefield(me, rishkar.name)
        val source = d.putCreatureOnBattlefield(me, bill.name)
        val attacker = d.putCreatureOnBattlefield(me, bear.name)
        d.removeSummoningSickness(attacker)
        d.addComponent(attacker, CountersComponent(mapOf(counter to 2)))
        val development = d.putCardInHand(me, baloth.name)
        val pressure = d.putCardInHand(opponent, bolt.name)
        val grant = services.castPermissionUtils.getStaticGrantedAbilitiesWithGranter(attacker, d.state)
            .single { it.granterId == commander }
        val tap = ActivateAbility(me, attacker, grant.ability.id)
        val double = ActivateAbility(me, source, bill.activatedAbilities.single().id)
        val checkpoint = d.state
        val objective = EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT
        for (lane in listOf("double", "develop", "hold", "remove then hold")) {
            d.replaceState(checkpoint)
            val observer = EvaluationAttribution(me, opponent, mapOf(objective to setOf(bill.name)), services = services)
            val rows = mutableListOf<StepRecord>()
            fun submit(action: GameAction, accepted: Boolean = true) {
                val prior = d.state
                val result = if (accepted) d.submitSuccess(action) else d.submitExpectFailure(action)
                if (!accepted) {
                    (result.outcome is Outcome.Rejected) shouldBe true
                    result.events shouldBe emptyList()
                }
                val row = StepRecord(prior.turnNumber, prior.step, lane, null, null, 0.0, action, result.outcome, result.events)
                rows += row
                observer.observe(rows.size, row, prior, d.state)
            }
            fun pass() = submit(PassPriority(checkNotNull(d.state.priorityPlayerId)))
            fun resolve() { pass(); pass() }
            fun advance(step: Step) {
                repeat(24) {
                    if (d.state.step == step) return
                    val damage = d.state.pendingDecision as? CombatResolutionDecision
                    when {
                        damage != null -> submit(SubmitDecision(damage.playerId, CombatResolutionResponse(damage.id,
                            damage.edges.map { DamageEdgeAmount(it.id, it.amount) })))
                        d.state.step == Step.DECLARE_BLOCKERS && d.state.priorityPlayerId == opponent &&
                            d.state.getEntity(opponent)?.get<BlockersDeclaredThisCombatComponent>() == null ->
                            submit(DeclareBlockers(opponent, emptyMap()))
                        else -> pass()
                    }
                }
                error("Did not reach ${step.name} in $lane")
            }

            if (lane == "remove then hold") {
                pass()
                d.giveMana(opponent, Color.RED)
                submit(CastSpell(opponent, pressure, listOf(ChosenTarget.Permanent(commander)),
                    paymentStrategy = PaymentStrategy.FromPool))
                resolve()
                (commander in d.state.getBattlefield()) shouldBe false
                submit(double, accepted = false)
            }
            when (lane) {
                "double" -> {
                    submit(tap)
                    submit(double.copy(paymentStrategy = PaymentStrategy.Explicit(lands)))
                    d.state.getEntity(d.state.stack.single())!!.get<ActivatedAbilityOnStackComponent>()!!.manaSpent.total shouldBe 5
                    resolve()
                }
                "develop" -> {
                    submit(CastSpell(me, development, paymentStrategy = PaymentStrategy.Explicit(lands)))
                    resolve()
                }
            }
            val readyGrant = !d.isTapped(attacker) && d.state.counterManaGrant(tap, services) != null
            readyGrant shouldBe (lane == "develop" || lane == "hold")
            val spent = windowResources(me, rows).manaSpent
            spent shouldBe when (lane) {
                "double" -> 5
                "develop" -> 4
                else -> 0
            }
            advance(Step.DECLARE_ATTACKERS)
            val attacks = if (d.isTapped(attacker)) emptyMap() else mapOf(attacker to opponent)
            if (d.state.getEntity(me)?.get<AttackersDeclaredThisCombatComponent>() != null) {
                attacks shouldBe emptyMap()
            } else {
                submit(DeclareAttackers(me, attacks))
            }
            advance(Step.POSTCOMBAT_MAIN)
            val observed = observer.result().getValue(objective)
            val effects = checkNotNull(observed.counters)
            observed.observed shouldBe if (lane == "double") 2 else 0
            effects.dependentMana.sumOf { it.amount } shouldBe if (lane == "double") 1 else 0
            effects.combatDamage shouldBe if (lane == "double") 0 else 4
            val established = development in d.state.getBattlefield()
            established shouldBe (lane == "develop")
            d.passPriorityUntil(Step.PRECOMBAT_MAIN, me, maxPasses = 64)
            val next = if (lane == "remove then hold") d.submitExpectFailure(tap) else d.submitSuccess(tap)
            if (lane == "remove then hold") (next.outcome is Outcome.Rejected) shouldBe true
            val nextMana = next.events.filterIsInstance<ManaAddedEvent>().filter { it.sourceId == attacker }.sumOf { it.total }
            nextMana shouldBe if (lane == "remove then hold") 0 else 1
            println("window $lane spentReceipt=$spent counters=${observed.observed} produced=${effects.dependentMana.sumOf { it.amount }} readyGrant=$readyGrant combat=${effects.combatDamage} established=$established nextMana=$nextMana")
        }
    }
})
