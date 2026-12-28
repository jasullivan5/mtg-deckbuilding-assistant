package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.handlers.EffectContext
import com.wingedsheep.engine.handlers.PipelineState
import com.wingedsheep.engine.state.components.battlefield.AttachedToComponent
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TriggeredCollectionScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))

    test("native death chooses one among same-name objects or declines at resolution") {
        for (choose in listOf(true, false)) {
            val d = scenarioDriver(card("Brazen Upstart"), card("Viscera Seer"))
            val source = d.putCreatureOnBattlefield(d.player1, "Brazen Upstart")
            val seer = d.putCreatureOnBattlefield(d.player1, "Viscera Seer")
            val selected = d.putCardOnTopOfLibrary(d.player1, "Hill Giant")
            val sameName = d.putCardOnTopOfLibrary(d.player1, "Hill Giant")
            val original = checkNotNull(d.state.objectRef(selected))
            d.submitSuccess(ActivateAbility(d.player1, seer, card("Viscera Seer").script.activatedAbilities.single().id,
                costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(source))))
            d.bothPass().error shouldBe null
            val choice = d.pendingDecision as SelectCardsDecision
            val mark = d.events.size
            d.submitCardSelection(choice.playerId, if (choose) listOf(selected) else emptyList()).error shouldBe null
            d.resolvePendingActions()
            val moved = d.events.drop(mark).filterIsInstance<ZoneChangeEvent>().filter { it.toZone == Zone.HAND }
            moved.map { it.oldObject } shouldBe if (choose) listOf(original) else emptyList()
            d.getHand(d.player1).contains(sameName) shouldBe false
            d.state.isCurrentObject(original) shouldBe !choose
        }
    }

    test("a required native selection over an empty pool manufactures no graveyard return") {
        val d = scenarioDriver(card("Death's Oasis"), card("Viscera Seer"))
        d.putPermanentOnBattlefield(d.player1, "Death's Oasis")
        val seer = d.putCreatureOnBattlefield(d.player1, "Viscera Seer")
        val victim = d.putCreatureOnBattlefield(d.player1, "Hill Giant")
        val mark = d.events.size
        d.submitSuccess(ActivateAbility(d.player1, seer, card("Viscera Seer").script.activatedAbilities.single().id,
            costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(victim))))
        d.bothPass().error shouldBe null
        d.pendingDecision shouldBe null
        val moves = d.events.drop(mark).filterIsInstance<ZoneChangeEvent>()
        moves.count { it.fromZone == Zone.LIBRARY && it.toZone == Zone.GRAVEYARD } shouldBe 2
        moves.none { it.fromZone == Zone.GRAVEYARD && it.toZone == Zone.HAND } shouldBe true
    }

    test("native indexed attachment reads only the resulting object and cannot borrow another resolution's member") {
        val coat = card("Cryptic Coat")
        val d = scenarioDriver(coat)
        val source = d.putPermanentOnBattlefield(d.player1, coat.name)
        val selected = d.putCardOnTopOfLibrary(d.player1, "Forest")
        val other = d.putCardOnTopOfLibrary(d.player1, "Forest")
        val original = checkNotNull(d.state.objectRef(selected))
        val action = PathwayExtractor().extract(listOf(coat)).actions.single { it.collectionUses.any { use -> use.requiredResultZone != null } }
        val use = action.collectionUses.single { it.requiredResultZone != null }
        val stage = action.collectionStages.single { it.id == use.producerId }
        val effects = (coat.script.triggeredAbilities.single().effect as CompositeEffect).effects
        val move = effects.filterIsInstance<MoveCollectionEffect>().single()
        val attach = effects.filterIsInstance<AttachEquipmentEffect>().single()
        val ctx = EffectContext(sourceId = source, controllerId = d.player1,
            pipeline = PipelineState(storedCollections = mapOf(move.from to listOf(selected))))
        val native = d.services.effectExecutorRegistry
        // Use the real card's native movement and attachment nodes at their isolated boundaries so
        // the executor's stored result is observable before the resolution ends.
        val moved = native.execute(d.state, move, ctx)
        val ids = moved.updatedCollections.getValue(stage.variable)
        val observation = stage.observeMovement(moved.state, listOf(original), moved.events, ids)
        val member = checkNotNull(moved.state.objectRef(selected))
        use.observeMovedMember(moved.state, observation, ids) shouldBe CollectionMemberObservation(Verdict.MATCH, member)
        use.observeMovedMember(moved.state, observation, listOf(other)).verdict shouldBe Verdict.UNKNOWN
        val consuming = ctx.copy(pipeline = ctx.pipeline.copy(storedCollections = ctx.pipeline.storedCollections + moved.updatedCollections))
        val attached = native.execute(moved.state, attach, consuming)
        attached.state.getEntity(source)?.get<AttachedToComponent>()?.targetId shouldBe selected
        val exile = native.execute(attached.state, MoveToZoneEffect(EffectTarget.SpecificEntity(selected), Zone.EXILE), ctx)
        val renewed = native.execute(exile.state, MoveToZoneEffect(EffectTarget.SpecificEntity(selected), Zone.BATTLEFIELD), ctx)
        use.observeMovedMember(renewed.state, observation, ids).verdict shouldBe Verdict.NO_MATCH

        val empty = native.execute(d.state, move, ctx.copy(pipeline = PipelineState(storedCollections = mapOf(move.from to emptyList()))))
        val emptyResult = empty.updatedCollections.getValue(stage.variable)
        emptyResult shouldBe emptyList()
        val emptyObservation = stage.observeMovement(empty.state, emptyList(), empty.events, emptyResult)
        use.observeMovedMember(empty.state, emptyObservation, emptyResult).verdict shouldBe Verdict.NO_MATCH
        use.observeMovedMember(empty.state, emptyObservation, null).verdict shouldBe Verdict.UNKNOWN
        val unattached = native.execute(empty.state, attach, ctx.copy(pipeline = PipelineState(storedCollections = empty.updatedCollections)))
        unattached.state.getEntity(source)?.get<AttachedToComponent>()?.targetId shouldBe null
    }

    test("a redirect to exile leaves the native battlefield result empty") {
        val d = scenarioDriver(card("Containment Priest"))
        d.putCreatureOnBattlefield(d.player2, "Containment Priest")
        val selected = d.putCardInGraveyard(d.player1, "Hill Giant")
        val stage = CollectionStage("result", "action", "effect", "result", CollectionMembership.NATIVE_MOVED_RESULT,
            "selection", maximum = 1, sourceZone = Zone.GRAVEYARD, destinationZone = Zone.BATTLEFIELD,
            movementFactIds = emptyList(), prerequisites = emptyList(), support = Verdict.MATCH, unresolved = emptyList())
        val use = CollectionUse("action", "consumer", "result", stage.id, "INDEXED_OBJECT", 0,
            Verdict.MATCH, emptyList(), emptyList(), requiredResultZone = Zone.BATTLEFIELD)
        val ctx = EffectContext(controllerId = d.player1, sourceId = null,
            pipeline = PipelineState(storedCollections = mapOf("selection" to listOf(selected))))
        val original = checkNotNull(d.state.objectRef(selected))
        val moved = d.services.effectExecutorRegistry.execute(d.state,
            MoveCollectionEffect("selection", CardDestination.ToZone(Zone.BATTLEFIELD), storeMovedAs = stage.variable), ctx)
        val ids = moved.updatedCollections.getValue(stage.variable)
        val observed = stage.observeMovement(moved.state, listOf(original), moved.events, ids)
        ids shouldBe emptyList()
        observed.transitions.single().toZone shouldBe Zone.EXILE
        observed.members.single().outcome shouldBe CollectionMoveOutcome.REDIRECTED
        observed.members.single().currentResult shouldBe moved.state.objectRef(selected)
        observed.arrived shouldBe emptyList()
        use.observeMovedMember(moved.state, observed, ids).verdict shouldBe Verdict.NO_MATCH
    }

    test("native collection entry keeps the receiving controller distinct from the original owner") {
        for (ownersControl in listOf(false, true)) {
            val d = scenarioDriver()
            val card = d.putCardInGraveyard(d.player2, "Hill Giant")
            val old = checkNotNull(d.state.objectRef(card))
            val context = EffectContext(controllerId = d.player1, sourceId = null,
                pipeline = PipelineState(storedCollections = mapOf("selected" to listOf(card))))
            val moved = d.services.effectExecutorRegistry.execute(d.state, MoveCollectionEffect("selected",
                CardDestination.ToZone(Zone.BATTLEFIELD), underOwnersControl = ownersControl), context)
            val arrival = moved.events.filterIsInstance<ZoneChangeEvent>().single { it.oldObject == old }
            arrival.ownerId shouldBe d.player2
            moved.state.projectedState.getController(card) shouldBe if (ownersControl) d.player2 else d.player1
        }
    }
})
