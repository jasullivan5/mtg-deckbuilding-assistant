package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.effects.CreateTokenEffect
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.research.*
import dev.mtg.assistant.scenarioDriver
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path

class ContextualContributionTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))

    test("token and damage objectives supply exact declarations for a replay profile") {
        val producers = listOf("Dragon Fodder", "Hordeling Outburst").map(::card)
        val consumer = card("Impact Tremors")
        val population = discoveryPopulation(catalog, "Krenko, Mob Boss")
        val tokens = FocusedConfiguration.Tokens(CreatedTokenType.CREATURE, CreatedTokenSubtype.ANY)
        val damage = FocusedConfiguration.PlayerEvent(PlayerEventKind.DAMAGE)
        val tokenReport = evaluateFocused(catalog, population, producers, tokens.family.id, scopedEvidence = true,
            configuration = tokens)
        val damageReport = evaluateFocused(catalog, population, listOf(consumer), damage.family.id, scopedEvidence = true,
            configuration = damage)
        val outcome = damageReport.eventOutcomes.single { it.card == consumer.name && it.kind == OutcomeKind.DEAL_PLAYER_DAMAGE }
        val trigger = outcome.event.trigger as EventPattern.ZoneChangeEvent
        trigger.to shouldBe Zone.BATTLEFIELD
        eventIntersection(outcome.event, ZoneEventRequirement(to = Zone.BATTLEFIELD, controller = Controller.YOU,
            token = TokenStatus.TOKEN)) shouldBe Verdict.MATCH
        outcome.recipient shouldBe "OPPONENT"
        outcome.optional shouldBe false
        val damageResult = damageReport.results.single { it.abilityPath == outcome.path && it.actionId == outcome.actionId }
        damageResult.verdict shouldBe Verdict.MATCH
        val damageAmount = (outcome.quantity as DynamicAmount.Fixed).amount
        damageAmount shouldBe 1
        val profiles = producers.associate { definition ->
            val fact = tokenReport.facts.single { it.card == definition.name && it.kind == FactKind.CREATE_TOKEN }
            val result = tokenReport.results.single { it.actionId == fact.actionId && it.abilityPath == fact.path }
            result.verdict shouldBe Verdict.MATCH
            fact.path shouldBe "script.spellEffect"
            fact.destinationController shouldBe "YOU"
            val effect = definition.script.spellEffect as CreateTokenEffect
            val token = effect.name ?: "${effect.creatureTypes.single()} Token"
            val quantity = (checkNotNull(fact.tokenCreation).quantity as DynamicAmount.Fixed).amount
            definition.name to buildJsonObject {
                put("producer", definition.name)
                put("consumer", consumer.name)
                put("token", token)
                put("quantity", quantity)
                put("damageAmount", damageAmount)
                put("mechanism", "spell")
                put("castCost", definition.manaCost.toString())
                put("producerFact", reportJson.encodeToJsonElement(fact))
                put("consumerOutcome", reportJson.encodeToJsonElement(outcome))
                put("producerVerdict", result.verdict.name)
                put("consumerVerdict", damageResult.verdict.name)
            }
        }
        profiles.values.map { it.getValue("quantity").jsonPrimitive.int } shouldBe listOf(2, 3)
        if (System.getenv("MODEL_C_CONTEXT_PROFILE") == "1") {
            val root = Path.of(System.getProperty("assistant.projectRoot"), "generated", "model-c-contextual")
            Files.createDirectories(root)
            Files.writeString(root.resolve("profile.json"), reportJson.encodeToString(profiles))
        }
    }

    test("Zurgo is listed for a real legal block and flat offer lists do not describe the allowed pairs") {
        val driver = scenarioDriver(card("Zurgo Bellstriker"), card("Goblin Piker"), card("Raging Goblin"))
        val attacker = checkNotNull(driver.activePlayer)
        val defender = driver.state.turnOrder.single { it != attacker }
        val small = driver.putCreatureOnBattlefield(attacker, "Raging Goblin")
        val big = driver.putCreatureOnBattlefield(attacker, "Goblin Piker")
        val zurgo = driver.putCreatureOnBattlefield(defender, "Zurgo Bellstriker")
        driver.removeSummoningSickness(big)
        driver.passPriorityUntil(Step.DECLARE_ATTACKERS)
        driver.declareAttackers(attacker, listOf(small, big), defender).error shouldBe null
        driver.passPriorityUntil(Step.DECLARE_BLOCKERS)
        val boundary = driver.state
        val processor = ActionProcessor(driver.services, computeUndo = false)
        val offer = driver.services.legalActionEnumerator.enumerate(boundary, defender).single { it.action is DeclareBlockers }
        offer.validBlockers.orEmpty().contains(zurgo) shouldBe true
        offer.blockableAttackers.orEmpty().toSet() shouldBe setOf(small, big)
        val allowed = DeclareBlockers(defender, mapOf(zurgo to listOf(small)))
        val denied = DeclareBlockers(defender, mapOf(zurgo to listOf(big)))
        processor.process(boundary, allowed).result.error shouldBe null
        processor.validate(boundary, denied) shouldBe null
        val rejected = processor.process(boundary, denied).result
        rejected.error shouldBe "Zurgo Bellstriker can block only creature with power 1 or less"
        rejected.state shouldBe boundary
        rejected.events shouldBe emptyList()
        println("ZURGO_CONTROL available=${offer.blockableAttackers.orEmpty().map(boundary::cardName)} rejected=${rejected.error}")
    }

    test("a native response can interrupt a paid producer without realizing its conditional chain") {
        val driver = scenarioDriver(card("Dragon Fodder"), card("Impact Tremors"), card("Counterspell"))
        val actor = checkNotNull(driver.activePlayer)
        val defender = driver.state.turnOrder.single { it != actor }
        val producer = driver.putCardInHand(actor, "Dragon Fodder")
        val counter = driver.putCardInHand(defender, "Counterspell")
        val payoff = driver.putPermanentOnBattlefield(actor, "Impact Tremors")
        driver.giveMana(actor, Color.RED, 2)
        driver.giveMana(defender, Color.BLUE, 2)
        val processor = ActionProcessor(driver.services, computeUndo = false)
        fun submit(state: GameState, action: GameAction) = processor.process(state, action).result.also {
            it.error shouldBe null
        }
        fun pass(state: GameState) = submit(state, PassPriority(checkNotNull(state.priorityPlayerId)))
        val paid = submit(driver.state, CastSpell(actor, producer))
        paid.events.filterIsInstance<SpellCastEvent>().single().totalManaSpent shouldBe 2
        val response = pass(paid.state).state
        val ordinary = pass(response)
        ordinary.events.filterIsInstance<ZoneChangeEvent>().count {
            it.fromZone == null && it.toZone == Zone.BATTLEFIELD && it.entityName == "Goblin Token"
        } shouldBe 2
        ordinary.events.filterIsInstance<AbilityTriggeredEvent>().count { it.sourceId == payoff } shouldBe 2

        val answered = submit(response, CastSpell(defender, counter, listOf(ChosenTarget.Spell(producer))))
        val interrupted = pass(pass(answered.state).state)
        interrupted.events.filterIsInstance<SpellCounteredEvent>().single().spellEntityId shouldBe producer
        interrupted.events.none { it is AbilityTriggeredEvent && it.sourceId == payoff } shouldBe true
        interrupted.events.none { it is ZoneChangeEvent && it.fromZone == null && it.toZone == Zone.BATTLEFIELD } shouldBe true
        println("CONTEXTUAL_INTERRUPTION producer=Dragon Fodder mana=2 ordinaryTokens=2 ordinaryTriggers=2 counteredTokens=0")
    }

    test("replay the archival sampled blocking rejection") {
        val request = GameplayRequest(allocationDecks(initialPilot = false), turns = 23, actions = 1_050,
            variant = GameplayVariant.EXTENDED, recordTrajectories = true)
        val services = EngineServices(CardRegistry().apply { register(gameplayDefinitions(catalog, request)) })
        val native = NativeGameplay(services, request)
        val start = native.start(261_021)
        val trace = native.explore(start, 271_021, Long.MAX_VALUE, GameplayMetrics(), retain = true)
        trace.stop shouldBe "REJECTED"
        val attempted = trace.steps.last().submission as DeclareBlockers
        var state = start.state
        for (step in trace.steps.dropLast(1)) state = native.execute(state, checkNotNull(step.submission)).state
        val offer = native.rootOffers(start.copy(state = state)).single { it.action is DeclareBlockers }
        val zu = attempted.blockers.keys.single { state.cardName(it) == "Zurgo Bellstriker" }
        val target = attempted.blockers.getValue(zu).single()
        (zu in offer.validBlockers.orEmpty()) shouldBe true
        (target in offer.blockableAttackers.orEmpty()) shouldBe true
        val nativeResult = native.execute(state, attempted)
        nativeResult.error shouldBe "Zurgo Bellstriker can block only creature with power 1 or less"
        (checkNotNull(state.projectedState.getPower(target)) > 1) shouldBe true
        native.trace(start, trace, 0, 261_021, 271_021).replayed shouldBe true
        println("ZURGO_ARCHIVE step=${trace.steps.size} attackers=${offer.blockableAttackers.orEmpty().map {
            state.cardName(it) to state.projectedState.getPower(it)
        }} attempted=${state.cardName(target)}/${target.value} error=${nativeResult.error}")
    }
})
