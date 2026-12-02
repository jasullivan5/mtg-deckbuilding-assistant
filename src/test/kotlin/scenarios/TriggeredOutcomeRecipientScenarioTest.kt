package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.components.battlefield.CountersComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.engine.state.components.stack.TriggeredAbilityOnStackComponent
import com.wingedsheep.engine.support.GameTestDriver
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TriggeredOutcomeRecipientScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun game(vararg cards: String) = scenarioDriver(*cards.map(::card).toTypedArray())
    fun GameTestDriver.cast(name: String, player: EntityId = player1, target: EntityId? = null) {
        if (priorityPlayer != player) passPriority(checkNotNull(priorityPlayer)).error shouldBe null
        Color.entries.forEach { giveMana(player, it, 8) }
        val spell = putCardInHand(player, name)
        submit(CastSpell(player, spell, target?.let { listOf(ChosenTarget.Permanent(it)) }.orEmpty(),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        bothPass().error shouldBe null
    }
    fun GameTestDriver.sacrifice(seer: EntityId, victim: EntityId) {
        if (priorityPlayer != player1) passPriority(checkNotNull(priorityPlayer)).error shouldBe null
        submit(ActivateAbility(player1, seer, card("Viscera Seer").script.activatedAbilities.single().id,
            costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(victim)))).error shouldBe null
    }
    fun GameTestDriver.trigger() = state.getEntity(state.stack.last())?.get<TriggeredAbilityOnStackComponent>()
    fun GameTestDriver.counters(id: EntityId) =
        state.getEntity(id)?.get<CountersComponent>()?.getCount(CounterType.PLUS_ONE_PLUS_ONE) ?: 0

    test("the departed borrowed creature's controller loses life even when its owner controls the trigger") {
        for (opposingObserver in listOf(true, false)) {
            val d = game("Viscera Seer", "Archfiend of the Dross", "Flash Conscription", "Hill Giant")
            val triggerController = if (opposingObserver) d.player2 else d.player1
            val observer = d.putCreatureOnBattlefield(triggerController, "Archfiend of the Dross")
            val seer = d.putCreatureOnBattlefield(d.player1, "Viscera Seer")
            val victim = d.putCreatureOnBattlefield(d.player2, "Hill Giant")
            d.cast("Flash Conscription", target = victim)
            val mark = d.events.size
            d.sacrifice(seer, victim)
            val departure = d.events.drop(mark).filterIsInstance<ZoneChangeEvent>().single { it.entityId == victim }
            departure.ownerId shouldBe d.player2
            departure.lastKnown?.controllerId shouldBe d.player1
            departure.toZone shouldBe Zone.GRAVEYARD
            d.trigger()?.sourceId shouldBe observer.takeIf { opposingObserver }
            d.trigger()?.controllerId shouldBe triggerController.takeIf { opposingObserver }
            if (opposingObserver) d.bothPass().error shouldBe null
            d.getLifeTotal(d.player1) shouldBe if (opposingObserver) 18 else 20
            d.getLifeTotal(d.player2) shouldBe 20
        }
    }

    test("the opponent owner can lose life independently of the borrowed creature's controller") {
        for (eligible in listOf(true, false)) {
            val d = game("Viscera Seer", "Bloodchief Ascension", "Flash Conscription", "Hill Giant")
            val ascension = d.putPermanentOnBattlefield(d.player1, "Bloodchief Ascension")
            if (eligible) d.addComponent(ascension, CountersComponent(mapOf(CounterType.QUEST to 3)))
            val seer = d.putCreatureOnBattlefield(d.player1, "Viscera Seer")
            val victim = d.putCreatureOnBattlefield(d.player2, "Hill Giant")
            d.cast("Flash Conscription", target = victim)
            d.sacrifice(seer, victim)
            d.trigger()?.sourceId shouldBe ascension.takeIf { eligible }
            d.resolvePendingActions(accept = true)
            d.getLifeTotal(d.player1) shouldBe if (eligible) 22 else 20
            d.getLifeTotal(d.player2) shouldBe if (eligible) 18 else 20
        }
    }

    test("the entry controller receives Blood Seeker's optional operation only when accepted") {
        for (accept in listOf(true, false)) {
            val d = game("Blood Seeker", "Hill Giant")
            val seeker = d.putCreatureOnBattlefield(d.player1, "Blood Seeker")
            d.passPriorityUntil(Step.PRECOMBAT_MAIN, d.player2)
            d.cast("Hill Giant", d.player2)
            d.trigger()?.sourceId shouldBe seeker
            d.resolvePendingActions(accept = accept)
            d.getLifeTotal(d.player1) shouldBe 20
            d.getLifeTotal(d.player2) shouldBe if (accept) 19 else 20
        }
    }

    test("the entry controller reference follows a control change before resolution") {
        val d = game("Blood Seeker", "Hill Giant", "Flash Conscription")
        val seeker = d.putCreatureOnBattlefield(d.player1, "Blood Seeker")
        d.passPriorityUntil(Step.PRECOMBAT_MAIN, d.player2)
        val mark = d.events.size
        d.cast("Hill Giant", d.player2)
        val entrant = d.events.drop(mark).filterIsInstance<ZoneChangeEvent>().single { it.toZone == Zone.BATTLEFIELD }
        d.trigger()?.sourceId shouldBe seeker
        d.cast("Flash Conscription", d.player1, entrant.entityId)
        d.trigger()?.sourceId shouldBe seeker
        d.resolvePendingActions(accept = true)
        d.getLifeTotal(d.player1) shouldBe 19
        d.getLifeTotal(d.player2) shouldBe 20
    }

    test("the native any-target alternative changes who receives damage and preserves separate life gain") {
        for (playerTarget in listOf(true, false)) {
            val d = game("Viscera Seer", "Fear of Lost Teeth", "Hill Giant")
            val seer = d.putCreatureOnBattlefield(d.player1, "Viscera Seer")
            val victim = d.putCreatureOnBattlefield(d.player1, "Fear of Lost Teeth")
            val other = d.putCreatureOnBattlefield(d.player2, "Hill Giant")
            d.sacrifice(seer, victim)
            d.submitTargetSelection(d.player1, listOf(if (playerTarget) d.player2 else other)).error shouldBe null
            d.trigger()?.sourceId shouldBe victim
            d.bothPass().error shouldBe null
            d.getLifeTotal(d.player1) shouldBe 21
            d.getLifeTotal(d.player2) shouldBe if (playerTarget) 19 else 20
        }
    }

    test("a queued source counter uses the surviving object generation") {
        for (blink in listOf(false, true)) {
            val d = game("Viscera Seer", "Unruly Mob", "Hill Giant", "Cloudshift")
            val mob = d.putCreatureOnBattlefield(d.player1, "Unruly Mob")
            val original = d.state.objectRef(mob)
            val seer = d.putCreatureOnBattlefield(d.player1, "Viscera Seer")
            val victim = d.putCreatureOnBattlefield(d.player1, "Hill Giant")
            d.sacrifice(seer, victim)
            d.trigger()?.sourceId shouldBe mob
            if (blink) {
                d.cast("Cloudshift", target = mob)
                (d.state.objectRef(mob) != original) shouldBe true
            }
            d.bothPass().error shouldBe null
            d.counters(mob) shouldBe if (blink) 0 else 1
        }
    }
})
