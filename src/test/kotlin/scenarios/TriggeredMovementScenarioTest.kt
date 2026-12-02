package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.components.battlefield.CountersComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.engine.state.components.stack.TargetsComponent
import com.wingedsheep.engine.state.components.stack.TriggeredAbilityOnStackComponent
import com.wingedsheep.engine.support.GameTestDriver
import com.wingedsheep.sdk.core.*
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TriggeredMovementScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun game(vararg names: String) = scenarioDriver(*names.map(::card).toTypedArray())
    fun movement(name: String) = checkNotNull(PathwayExtractor().extract(listOf(card(name))).eventOutcomes
        .single { it.kind == OutcomeKind.MOVE_OBJECT }.movement)
    fun GameTestDriver.cast(name: String, target: EntityId? = null, targetZone: Zone = Zone.BATTLEFIELD) {
        if (priorityPlayer != player1) passPriority(checkNotNull(priorityPlayer)).error shouldBe null
        Color.entries.forEach { giveMana(player1, it, 8) }
        val chosen = target?.let { if (targetZone == Zone.BATTLEFIELD) ChosenTarget.Permanent(it) else ChosenTarget.Card(it, player1, targetZone) }
        submit(CastSpell(player1, putCardInHand(player1, name), listOfNotNull(chosen),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        bothPass().error shouldBe null
    }
    fun GameTestDriver.sacrifice(seer: EntityId, creature: EntityId) {
        if (priorityPlayer != player1) passPriority(checkNotNull(priorityPlayer)).error shouldBe null
        submit(ActivateAbility(player1, seer, card("Viscera Seer").script.activatedAbilities.single().id,
            costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(creature)))).error shouldBe null
    }
    fun GameTestDriver.trigger() = checkNotNull(state.getEntity(state.stack.last())?.get<TriggeredAbilityOnStackComponent>())

    test("the death object returns under its owner and a replacement redirects the same bound card") {
        for (replace in listOf(false, true)) {
            val d = game("Luminous Broodmoth", "Viscera Seer", "Hill Giant", "Flash Conscription", "Containment Priest")
            val moth = d.putCreatureOnBattlefield(d.player1, "Luminous Broodmoth")
            val seer = d.putCreatureOnBattlefield(d.player1, "Viscera Seer")
            val victim = d.putCreatureOnBattlefield(d.player2, "Hill Giant")
            if (replace) d.putCreatureOnBattlefield(d.player2, "Containment Priest")
            d.cast("Flash Conscription", victim)
            val start = d.events.size
            d.sacrifice(seer, victim)
            val death = d.events.drop(start).filterIsInstance<ZoneChangeEvent>().single { it.entityId == victim }
            death.lastKnown?.controllerId shouldBe d.player1
            death.ownerId shouldBe d.player2
            death.toZone shouldBe Zone.GRAVEYARD
            val trigger = d.trigger()
            trigger.sourceId shouldBe moth
            trigger.controllerId shouldBe d.player1
            trigger.objectReferences.triggering shouldBe death.newObject
            val before = d.state
            val mark = d.events.size
            d.bothPass().error shouldBe null
            val observed = movement("Luminous Broodmoth").observeArrival(before, d.state, checkNotNull(death.newObject),
                trigger.controllerId, d.events.drop(mark))
            observed.verdict shouldBe if (replace) Verdict.NO_MATCH else Verdict.MATCH
            observed.transition?.toZone shouldBe if (replace) Zone.EXILE else Zone.BATTLEFIELD
            observed.transition?.oldObject shouldBe death.newObject
            (observed.transition?.newObject != death.newObject) shouldBe true
            if (!replace) {
                observed.resultingController shouldBe d.player2
                d.state.getEntity(victim)?.get<CountersComponent>()?.getCount(CounterType.FLYING) shouldBe 1
            }
        }
    }

    test("the creature token triggers the ability but cannot return") {
        val d = game("Luminous Broodmoth", "Viscera Seer", "Raise the Alarm")
        val moth = d.putCreatureOnBattlefield(d.player1, "Luminous Broodmoth")
        val seer = d.putCreatureOnBattlefield(d.player1, "Viscera Seer")
        d.cast("Raise the Alarm")
        val token = d.tokenIds(d.player1).first()
        d.sacrifice(seer, token)
        val trigger = d.trigger()
        trigger.sourceId shouldBe moth
        trigger.triggerContext?.triggeringEntityId shouldBe token
        val mark = d.events.size
        d.bothPass().error shouldBe null
        d.events.drop(mark).filterIsInstance<ZoneChangeEvent>().any { it.entityId == token && it.toZone == Zone.BATTLEFIELD } shouldBe false
    }

    test("entry trigger chooses a different permanent and does not recapture it after a blink") {
        for (blink in listOf(false, true)) {
            val d = game("Aether Adept", "Hill Giant", "Cloudshift")
            val victim = d.putCreatureOnBattlefield(d.player1, "Hill Giant")
            val bystander = d.putCreatureOnBattlefield(d.player1, "Hill Giant")
            d.cast("Aether Adept")
            val choice = d.pendingDecision as ChooseTargetsDecision
            d.submitTargetSelection(choice.playerId, listOf(victim)).error shouldBe null
            val trigger = d.trigger()
            (trigger.sourceId != victim) shouldBe true
            trigger.objectReferences.triggering shouldBe d.state.objectRef(trigger.sourceId)
            val targets = checkNotNull(d.state.getEntity(d.state.stack.last())?.get<TargetsComponent>())
            val selected = checkNotNull(targets.targetObjectRefs[victim])
            selected shouldBe d.state.objectRef(victim)
            if (blink) d.cast("Cloudshift", victim)
            val before = d.state
            val mark = d.events.size
            d.bothPass().error shouldBe null
            val outcome = movement("Aether Adept").observeArrival(before, d.state, selected, trigger.controllerId, d.events.drop(mark))
            outcome.verdict shouldBe if (blink) Verdict.NO_MATCH else Verdict.MATCH
            if (blink) {
                (d.state.objectRef(victim) != selected) shouldBe true
                d.events.drop(mark).filterIsInstance<ZoneChangeEvent>().none { it.entityId == victim } shouldBe true
            } else outcome.transition?.toZone shouldBe Zone.HAND
            d.state.logicalZone(bystander)?.zoneType shouldBe Zone.BATTLEFIELD
        }
    }

    test("a self-death trigger moves the source's public arrival rather than its departed battlefield generation") {
        for (exileInResponse in listOf(false, true)) {
            val d = game("Rancor", "Naturalize", "Hill Giant", "Cremate")
            val host = d.putCreatureOnBattlefield(d.player1, "Hill Giant")
            d.cast("Rancor", host)
            val source = d.getPermanents(d.player1).single { d.getCardName(it) == "Rancor" }
            val battlefield = checkNotNull(d.state.objectRef(source))
            d.cast("Naturalize", source)
            val trigger = d.trigger()
            trigger.objectReferences.origin shouldBe battlefield
            val graveyard = checkNotNull(trigger.objectReferences.source)
            graveyard shouldBe d.state.objectRef(source)
            if (exileInResponse) d.cast("Cremate", source, Zone.GRAVEYARD)
            val before = d.state
            val mark = d.events.size
            d.bothPass().error shouldBe null
            val outcome = movement("Rancor").observeArrival(before, d.state, graveyard, trigger.controllerId, d.events.drop(mark))
            outcome.verdict shouldBe if (exileInResponse) Verdict.NO_MATCH else Verdict.MATCH
            d.state.logicalZone(source)?.zoneType shouldBe if (exileInResponse) Zone.EXILE else Zone.HAND
            (d.state.objectRef(source) != graveyard) shouldBe true
        }
    }

    test("the blocked attacker can be returned by the optional nondeath trigger") {
        for (accept in listOf(false, true)) {
            val d = game("Cunning Evasion", "Hill Giant")
            d.putPermanentOnBattlefield(d.player1, "Cunning Evasion")
            val attacker = d.putCreatureOnBattlefield(d.player1, "Hill Giant")
            val blocker = d.putCreatureOnBattlefield(d.player2, "Hill Giant")
            d.removeSummoningSickness(attacker)
            d.passPriorityUntil(Step.DECLARE_ATTACKERS, d.player1)
            d.declareAttackers(d.player1, listOf(attacker), d.player2).error shouldBe null
            d.passPriorityUntil(Step.DECLARE_BLOCKERS, d.player1)
            d.declareBlockers(d.player2, mapOf(blocker to listOf(attacker))).error shouldBe null
            val captured = d.state.objectRef(attacker)
            val trigger = d.trigger()
            trigger.objectReferences.triggering shouldBe captured
            val before = d.state
            val mark = d.events.size
            d.resolvePendingActions(accept = accept)
            val result = movement("Cunning Evasion").observeArrival(before, d.state, checkNotNull(captured), trigger.controllerId, d.events.drop(mark))
            result.verdict shouldBe if (accept) Verdict.MATCH else Verdict.UNKNOWN
            d.state.logicalZone(attacker)?.zoneType shouldBe if (accept) Zone.HAND else Zone.BATTLEFIELD
        }
    }
})
