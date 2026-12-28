package dev.mtg.assistant

import com.wingedsheep.engine.core.ChooseTargetsDecision
import com.wingedsheep.engine.core.Outcome
import com.wingedsheep.engine.core.ZoneChangeEvent
import com.wingedsheep.engine.handlers.EffectContext
import com.wingedsheep.engine.handlers.PipelineState
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import com.wingedsheep.sdk.scripting.values.EntityNumericProperty
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.discovery.treasureDefinition
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class CapturedQuantityScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    val funeral by lazy { card("The Kenriths' Royal Funeral") }

    test("Funeral's real trigger exiles two chosen generations and applies the same maximum twice") {
        val smaller = card("Krenko, Mob Boss")
        val greater = card("Kenrith, the Returned King")
        val driver = scenarioDriver(funeral, smaller, greater)
        val small = driver.putCardInGraveyard(driver.player1, smaller.name)
        val great = driver.putCardInGraveyard(driver.player1, greater.name)
        val old = listOf(small, great).map { checkNotNull(driver.state.objectRef(it)) }
        val spell = driver.putCardInHand(driver.player1, funeral.name)
        driver.giveMana(driver.player1, Color.WHITE, 3)
        driver.giveMana(driver.player1, Color.BLACK)
        driver.castSpell(driver.player1, spell).error shouldBe null
        driver.bothPass().error shouldBe null
        val choice = driver.pendingDecision as ChooseTargetsDecision
        driver.submitTargetSelection(choice.playerId, listOf(small, great)).error shouldBe null
        val hand = driver.getHand(driver.player1).size
        val offset = driver.events.size
        driver.resolvePendingActions()
        driver.getHand(driver.player1).size - hand shouldBe 5
        driver.getLifeTotal(driver.player1) shouldBe 15
        val moved = driver.events.drop(offset).filterIsInstance<ZoneChangeEvent>().filter { it.toZone == Zone.EXILE }
        moved.map { it.oldObject }.toSet() shouldBe old.toSet()
        old.none { driver.state.isCurrentObject(it) } shouldBe true
    }

    test("Funeral native filter and store handle empty, zero and nonempty movement inputs") {
        val steps = (funeral.script.triggeredAbilities.single().effect as CompositeEffect).effects
        val movement = steps.filterIsInstance<MoveCollectionEffect>().single()
        val filter = steps.filterIsInstance<FilterCollectionEffect>().single()
        val capture = steps.filterIsInstance<StoreNumberEffect>().single()
        val greater = card("Kenrith, the Returned King")
        val driver = scenarioDriver(funeral, greater)
        val land = driver.putCardInGraveyard(driver.player1, "Forest")
        val legend = driver.putCardInGraveyard(driver.player1, greater.name)
        val executor = driver.services.effectExecutorRegistry
        val context = EffectContext(sourceId = null, controllerId = driver.player1)
        val emptyMove = executor.execute(driver.state, movement,
            context.copy(pipeline = PipelineState(storedCollections = mapOf(movement.from to emptyList<EntityId>()))))
        emptyMove.outcome shouldBe Outcome.Done
        emptyMove.updatedCollections.getValue(filter.from) shouldBe emptyList()
        val emptyFilter = executor.execute(emptyMove.state, filter,
            context.copy(pipeline = PipelineState(storedCollections = emptyMove.updatedCollections)))
        emptyFilter.outcome shouldBe Outcome.Done
        val zero = executor.execute(emptyFilter.state, capture,
            context.copy(pipeline = PipelineState(storedCollections = emptyFilter.updatedCollections)))
        zero.updatedStoredNumbers shouldBe mapOf(capture.name to 0)
        val absent = executor.execute(emptyMove.state, filter, context)
        (absent.outcome as Outcome.Rejected).reason.message shouldBe "No collection named '${filter.from}' in storedCollections"
        val emptyRead = executor.execute(driver.state, capture, context)
        emptyRead.updatedStoredNumbers shouldBe mapOf(capture.name to 0)
        for ((members, expected) in listOf(listOf(land) to 0, listOf(land, legend) to 5)) {
            // Isolated native executor checkpoints. This bypasses target selection so a zero-MV
            // card can exercise the same property read without being a legal Funeral target.
            val moved = executor.execute(driver.state, movement,
                context.copy(pipeline = PipelineState(storedCollections = mapOf(movement.from to members))))
            moved.updatedCollections.getValue(filter.from) shouldBe members
            val filtered = executor.execute(moved.state, filter,
                context.copy(pipeline = PipelineState(storedCollections = moved.updatedCollections)))
            val stored = executor.execute(filtered.state, capture,
                context.copy(pipeline = PipelineState(storedCollections = filtered.updatedCollections)))
            stored.updatedStoredNumbers shouldBe mapOf(capture.name to expected)
        }
    }

    test("Spell Swindle counters a real spell and creates Treasure from its captured mana value") {
        val swindle = card("Spell Swindle")
        val shock = card("Shock")
        val driver = scenarioDriver(swindle, shock, treasureDefinition)
        driver.giveMana(driver.player1, Color.RED)
        driver.giveMana(driver.player1, Color.BLUE, 5)
        val earlier = driver.putCardInHand(driver.player1, shock.name)
        driver.castSpell(driver.player1, earlier, listOf(driver.player2)).error shouldBe null
        val aimedAt = checkNotNull(driver.state.getTopOfStack())
        driver.castSpellWithTargets(driver.player1, driver.putCardInHand(driver.player1, swindle.name),
            listOf(ChosenTarget.Spell(aimedAt))).error shouldBe null
        driver.resolvePendingActions()
        driver.getLifeTotal(driver.player2) shouldBe 20
        driver.tokenIds(driver.player1).size shouldBe 1
        driver.state.logicalZone(earlier)?.zoneType shouldBe Zone.GRAVEYARD
    }

    test("native missing reads return zero without materializing storage, unlike an explicit zero write") {
        val driver = scenarioDriver()
        val context = EffectContext(sourceId = null, controllerId = driver.player1)
        val executor = driver.services.effectExecutorRegistry
        val read = DrawCardsEffect(DynamicAmount.VariableReference("n"))
        val missing = executor.execute(driver.state, read, context)
        missing.updatedStoredNumbers shouldBe emptyMap()
        val capture = executor.execute(driver.state, StoreNumberEffect("n", DynamicAmount.Fixed(0)), context)
        capture.updatedStoredNumbers shouldBe mapOf("n" to 0)
        val explicit = executor.execute(driver.state, read,
            context.copy(pipeline = PipelineState(storedNumbers = capture.updatedStoredNumbers)))
        explicit.events shouldBe missing.events
    }

    test("reading the saved value differs from reevaluating its source after a native pump") {
        val creature = card("Kenrith, the Returned King")
        val growth = card("Giant Growth")
        val driver = scenarioDriver(creature, growth)
        val source = driver.putCreatureOnBattlefield(driver.player1, creature.name)
        val ref = checkNotNull(driver.state.objectRef(source))
        val executor = driver.services.effectExecutorRegistry
        val context = EffectContext(sourceId = source, controllerId = driver.player1)
        val power = DynamicAmount.EntityProperty(EffectTarget.Self, EntityNumericProperty.Power)
        val capture = StoreNumberEffect("power", power)
        val saved = executor.execute(driver.state, capture, context).updatedStoredNumbers
        saved shouldBe mapOf("power" to 5)
        driver.giveMana(driver.player1, Color.GREEN)
        driver.castSpell(driver.player1, driver.putCardInHand(driver.player1, growth.name), listOf(source)).error shouldBe null
        driver.resolvePendingActions()
        driver.state.isCurrentObject(ref) shouldBe true
        val fresh = executor.execute(driver.state, capture, context).updatedStoredNumbers
        fresh shouldBe mapOf("power" to 8)
        val read = GainLifeEffect(DynamicAmount.VariableReference("power"))
        val oldValue = executor.execute(driver.state, read, context.copy(pipeline = PipelineState(storedNumbers = saved)))
        val newValue = executor.execute(driver.state, read, context.copy(pipeline = PipelineState(storedNumbers = fresh)))
        oldValue.events.filterIsInstance<com.wingedsheep.engine.core.LifeChangedEvent>().single().newLife shouldBe 25
        newValue.events.filterIsInstance<com.wingedsheep.engine.core.LifeChangedEvent>().single().newLife shouldBe 28
    }
})
