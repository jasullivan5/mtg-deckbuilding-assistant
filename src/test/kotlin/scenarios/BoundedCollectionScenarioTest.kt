package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.handlers.EffectContext
import com.wingedsheep.engine.handlers.PipelineState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class BoundedCollectionScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun leaves(effect: Effect): List<Effect> =
        if (effect is CompositeEffect) effect.effects.flatMap(::leaves) else listOf(effect)

    test("Ringleader entry moves distinct same-name members of the bounded Goblin subset") {
        val source = card("Goblin Ringleader")
        val goblin = card("Mogg Fanatic")
        val driver = scenarioDriver(source, goblin)
        val first = driver.putCardOnTopOfLibrary(driver.player1, goblin.name)
        val second = driver.putCardOnTopOfLibrary(driver.player1, goblin.name)
        val nonGoblin = driver.putCardOnTopOfLibrary(driver.player1, "Hill Giant")
        val before = driver.state
        val refs = listOf(first, second).map { checkNotNull(before.objectRef(it)) }
        val mark = driver.events.size
        driver.giveMana(driver.player1, Color.RED, 4)
        driver.castSpell(driver.player1, driver.putCardInHand(driver.player1, source.name)).error shouldBe null
        driver.resolvePendingActions()
        val walk = PathwayExtractor().extract(listOf(source))
        val outcome = walk.eventOutcomes.single { it.movement?.collection != null && it.movement.requestedZone == Zone.HAND }
        val move = checkNotNull(outcome.movement)
        val input = walk.actions.single { it.id == outcome.actionId }.collectionStages
            .single { it.id == move.collection?.inputStageId }
        val observed = move.observeCollectionMovement(input, before, driver.state, refs, driver.events.drop(mark)
            .filterIsInstance<ZoneChangeEvent>().filter { it.fromZone == Zone.LIBRARY && it.toZone == Zone.HAND })
        observed.verdict shouldBe Verdict.MATCH
        observed.nativeStoredIds shouldBe null
        observed.members.map { it.outcome } shouldBe List(2) { CollectionMoveOutcome.ARRIVED }
        observed.currentArrivals.toSet() shouldBe listOf(first, second).map { checkNotNull(driver.state.objectRef(it)) }.toSet()
        observed.members.map { it.currentZoneOwner }.distinct() shouldBe listOf(driver.player1)
        driver.getHand(driver.player1).contains(nonGoblin) shouldBe false
    }

    test("Cavalier's native two-card request over a smaller or empty pool selects actual members") {
        val source = card("Cavalier of Gales")
        val selection = leaves(source.script.triggeredAbilities.first().effect).filterIsInstance<SelectFromCollectionEffect>().single()
        val driver = scenarioDriver(source)
        val actual = driver.getHand(driver.player1).first()
        for (pool in listOf(listOf(actual), emptyList())) {
            val ctx = EffectContext(sourceId = null, controllerId = driver.player1,
                pipeline = PipelineState(storedCollections = mapOf(selection.from to pool)))
            val result = driver.services.effectExecutorRegistry.execute(driver.state, selection, ctx)
            result.updatedCollections[selection.storeSelected] shouldBe pool
        }
    }

    test("Kairi's real death can choose fewer than two cards from its own post-mill graveyard") {
        val kairi = card("Kairi, the Swirling Sky")
        val seer = card("Viscera Seer")
        val spell = card("Shock")
        val driver = scenarioDriver(kairi, seer, spell)
        val source = driver.putCreatureOnBattlefield(driver.player1, kairi.name)
        val outlet = driver.putCreatureOnBattlefield(driver.player1, seer.name)
        val owned = driver.putCardOnTopOfLibrary(driver.player1, spell.name)
        val other = driver.putCardInGraveyard(driver.player2, spell.name)
        driver.submit(ActivateAbility(driver.player1, outlet, seer.script.activatedAbilities.single().id,
            costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(source)))).error shouldBe null
        val mode = driver.pendingDecision as ChooseOptionDecision
        driver.submitDecision(mode.playerId, OptionChosenResponse(mode.id, 1)).error shouldBe null
        driver.bothPass().error shouldBe null
        val decision = driver.pendingDecision as SelectCardsDecision
        val original = checkNotNull(driver.state.objectRef(owned))
        val mark = driver.events.size
        driver.submitCardSelection(decision.playerId, listOf(owned)).error shouldBe null
        driver.resolvePendingActions()
        val moves = driver.events.drop(mark).filterIsInstance<ZoneChangeEvent>()
        moves.filter { it.toZone == Zone.HAND }.map { it.oldObject } shouldBe listOf(original)
        driver.getHand(driver.player1).contains(other) shouldBe false
    }

    test("native Graveyard Glutton filters exactly the ordered exile result from two owners") {
        val source = card("Graveyard Trespasser")
        val driver = scenarioDriver(source)
        val walker = PathwayExtractor().extract(listOf(source))
        val action = walker.actions.first { a -> a.collectionUses.any { it.consumer == "FILTER" && it.requiredResultZone == Zone.EXILE } }
        val use = action.collectionUses.single { it.consumer == "FILTER" }
        val stage = action.collectionStages.single { it.id == use.producerId }
        val effect = leaves(checkNotNull(source.backFace).script.triggeredAbilities.first().effect)
        val move = effect.filterIsInstance<MoveCollectionEffect>().single()
        val filter = effect.filterIsInstance<FilterCollectionEffect>().single()
        val creature = driver.putCardInGraveyard(driver.player1, "Hill Giant")
        val land = driver.putCardInGraveyard(driver.player2, "Forest")
        val ids = listOf(land, creature)
        val before = driver.state
        val refs = ids.map { checkNotNull(before.objectRef(it)) }
        val ctx = EffectContext(sourceId = null, controllerId = driver.player1,
            pipeline = PipelineState(storedCollections = mapOf(move.from to ids)))
        val executor = driver.services.effectExecutorRegistry
        val moved = executor.execute(before, move, ctx)
        val stored = moved.updatedCollections[stage.variable]
        stored shouldBe ids
        val observation = stage.observeMovement(moved.state, refs, moved.events, stored, before)
        observation.members.map { it.owner } shouldBe listOf(driver.player2, driver.player1)
        val eligibility = checkNotNull(use.observeMovedMembers(moved.state, observation, stored))
        eligibility.map { it.member?.entityId } shouldBe ids
        use.observeMovedMembers(moved.state, observation, ids.reversed()) shouldBe null
        use.copy(producerId = "different action or branch").observeMovedMembers(moved.state, observation, stored) shouldBe null
        val native = executor.execute(moved.state, filter, ctx.copy(pipeline = PipelineState(storedCollections = moved.updatedCollections)))
        native.updatedCollections[filter.storeMatching] shouldBe listOf(creature)
        reportJson.decodeFromString<CollectionMovementObservation>(
            reportJson.encodeToString(CollectionMovementObservation.serializer(), observation)) shouldBe observation
    }

    test("a redirected input is witnessed without taking a slot in the battlefield result") {
        val driver = scenarioDriver(card("Containment Priest"))
        driver.putCreatureOnBattlefield(driver.player2, "Containment Priest")
        val creature = driver.putCardInGraveyard(driver.player2, "Hill Giant")
        val land = driver.putCardInGraveyard(driver.player1, "Forest")
        val stage = CollectionStage("batch", "test", "move", "output", CollectionMembership.NATIVE_MOVED_RESULT,
            "input", maximum = 2, sourceZone = Zone.GRAVEYARD, destinationZone = Zone.BATTLEFIELD,
            movementFactIds = emptyList(), prerequisites = emptyList(), support = Verdict.MATCH, unresolved = emptyList())
        val use = CollectionUse(stage.actionId, "consumer", stage.variable, stage.id, "INDEXED_OBJECT", 0,
            Verdict.MATCH, emptyList(), emptyList(), requiredResultZone = Zone.BATTLEFIELD)
        val context = EffectContext(sourceId = null, controllerId = driver.player1,
            pipeline = PipelineState(storedCollections = mapOf("input" to listOf(creature, land))))
        val native = driver.services.effectExecutorRegistry
        val before = driver.state
        val moved = native.execute(before, MoveCollectionEffect("input", CardDestination.ToZone(Zone.BATTLEFIELD),
            storeMovedAs = stage.variable, underOwnersControl = true), context)
        val ids = moved.updatedCollections.getValue(stage.variable)
        ids shouldBe listOf(land)
        val refs = listOf(creature, land).map { checkNotNull(before.objectRef(it)) }
        val movement = stage.observeMovement(moved.state, refs, moved.events, ids, before)
        movement.members.map { it.outcome } shouldBe listOf(CollectionMoveOutcome.REDIRECTED, CollectionMoveOutcome.ARRIVED)
        movement.members.map { it.currentBattlefieldController } shouldBe listOf(null, driver.player1)
        movement.members.map { it.transition?.toZone } shouldBe listOf(Zone.EXILE, Zone.BATTLEFIELD)
        use.observeMovedMember(moved.state, movement, ids).member shouldBe moved.state.objectRef(land)
        val second = use.copy(index = 1)
        second.observeMovedMember(moved.state, movement, ids).verdict shouldBe Verdict.NO_MATCH
        use.observeMovedMember(moved.state, movement, listOf(creature, land)).verdict shouldBe Verdict.UNKNOWN

        val partial = stage.observeMovement(moved.state, refs,
            moved.events.filterNot { it is ZoneChangeEvent && it.entityId == creature }, ids, before)
        partial.verdict shouldBe Verdict.UNKNOWN
        partial.members.first().outcome shouldBe CollectionMoveOutcome.UNRESOLVED
        use.observeMovedMember(moved.state, partial, ids).verdict shouldBe Verdict.MATCH
        val impossible = stage.observeMovement(moved.state, listOf(ObjectRef(creature, refs[0].generation + 100), refs[1]),
            moved.events, ids, before)
        impossible.members.first().outcome shouldBe CollectionMoveOutcome.STALE_INPUT
        use.observeMovedMember(moved.state, impossible, ids).verdict shouldBe Verdict.MATCH

        val away = native.execute(moved.state, MoveToZoneEffect(EffectTarget.SpecificEntity(land), Zone.EXILE), context)
        val renewed = native.execute(away.state, MoveToZoneEffect(EffectTarget.SpecificEntity(land), Zone.BATTLEFIELD), context)
        use.observeMovedMember(renewed.state, movement, ids).verdict shouldBe Verdict.NO_MATCH
        println("BOUNDED_COLLECTION_NATIVE " + reportJson.encodeToString(CollectionMovementObservation.serializer(), movement))
    }

    test("arrivals under their owners' control keep separate controllers and generations") {
        val driver = scenarioDriver()
        val ids = listOf(driver.player2, driver.player1).map { driver.putCardInGraveyard(it, "Forest") }
        val before = driver.state
        val context = EffectContext(sourceId = null, controllerId = driver.player1,
            pipeline = PipelineState(storedCollections = mapOf("selected" to ids)))
        val stage = CollectionStage("owner batch", "test", "move", "result", CollectionMembership.NATIVE_MOVED_RESULT,
            "selected", maximum = 2, sourceZone = Zone.GRAVEYARD, destinationZone = Zone.BATTLEFIELD,
            movementFactIds = emptyList(), prerequisites = emptyList(), support = Verdict.MATCH, unresolved = emptyList())
        val result = driver.services.effectExecutorRegistry.execute(before, MoveCollectionEffect("selected",
            CardDestination.ToZone(Zone.BATTLEFIELD), underOwnersControl = true, storeMovedAs = stage.variable), context)
        val observation = stage.observeMovement(result.state, ids.map { checkNotNull(before.objectRef(it)) },
            result.events, result.updatedCollections[stage.variable], before)
        observation.members.map { it.currentBattlefieldController } shouldBe listOf(driver.player2, driver.player1)
        observation.currentArrivals.map { it.entityId } shouldBe ids
        observation.input.zip(observation.currentArrivals).all { (old, current) -> old != current } shouldBe true
    }
})
