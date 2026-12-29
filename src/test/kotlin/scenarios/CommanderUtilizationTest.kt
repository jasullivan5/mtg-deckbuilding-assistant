package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.EnumerationMode
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.battlefield.CountersComponent
import com.wingedsheep.engine.state.components.combat.BlockersDeclaredThisCombatComponent
import com.wingedsheep.engine.state.components.player.ManaPoolComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path

private val objective = EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT

@Serializable
private data class UtilizationWindow(
    val submissions: Int, val manaSpent: Int, val countersAdded: Int, val modifierExtra: Map<String, Int>,
    val grantMana: Int, val combatDamage: Int, val counteredCombat: Int,
)

private class UtilizationAudit(private val focal: EntityId, opponent: EntityId, services: EngineServices, matches: Set<String>) {
    private val observer = EvaluationAttribution(focal, opponent, mapOf(objective to matches), services = services)
    private val rows = mutableListOf<StepRecord>()

    fun observe(row: StepRecord, before: GameState, after: GameState) {
        rows += row
        observer.observe(rows.size, row, before, after)
    }

    fun observation() = observer.result().getValue(objective)

    fun window(): UtilizationWindow {
        val result = observation()
        val counters = checkNotNull(result.counters)
        return UtilizationWindow(rows.size, windowResources(focal, rows).manaSpent, result.observed, counters.modifierExtra,
            counters.dependentMana.sumOf { it.amount }, counters.combatDamage, counters.combatDamageFromCounteredCreatures)
    }
}

class CommanderUtilizationTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = catalog.registry.requireCard(name)
    fun emit(row: JsonObject) = println("UTILIZATION " + labNativeJson.encodeToString(row))

    test("known Rishkar history forks a live modifier and fixed placement through the next focal turn") {
        // This exact seed is research evidence. New engine revisions may change ordinary sampling.
        if (System.getenv("MODEL_C_UTILIZATION") != "1") return@test
        val plan = Json.parseToJsonElement(Files.readString(Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/commander-counters-plan.json"))).jsonObject
        fun JsonElement.names() = jsonArray.map { it.jsonPrimitive.content }
        val library = List(plan.getValue("forests").jsonPrimitive.int) { "Forest" } + plan.getValue("shared").names() +
            plan.getValue("packages").jsonObject.getValue("amplification").names()
        val deck = EvaluationDeck("amplification", plan.getValue("commander").jsonPrimitive.content, library)
        val condition = EvaluationCondition(EvaluationPressure.UNOPPOSED)
        val request = commanderGameplayRequest(deck, condition, turns = 30, actions = 1000)
        val services = nativeResearchServices(gameplayDefinitions(catalog, request))
        val runner = commanderGameplay(request, services, CommanderPressure(condition, services),
            nativeManaPayment = true, countedSelfZonePayment = true, twoTargetPrompts = true, nativeActionCompletion = true)
        val query = objective.configuration()
        val findings = evaluateFocused(catalog, discoveryPopulation(catalog, deck.commander),
            (library + deck.commander).distinct().map(::card), query.family.id, scopedEvidence = true, configuration = query)
            .results.filter { it.verdict == Verdict.MATCH }
        val modifiers = findings.filter { it.counterModifier != null }.map { it.card }.toSet()
        val placers = findings.filter { it.counterPlacement != null }.map { it.card }.toSet()
        val source = "Bond Beetle"
        ("Hardened Scales" in modifiers) shouldBe true
        (source in placers) shouldBe true
        val seed = 840007L
        val policy = 850007L
        val suffix = 860007L
        val start = runner.start(seed)
        val (focal, opponent) = start.players
        val ordinaryMetrics = GameplayMetrics()
        val cursor = runner.checkpoint(start, policy, ordinaryMetrics, retain = true)
        var root: GameplayCheckpoint? = null
        val ordinary = runner.advance(cursor, request.turns, Long.MAX_VALUE, ordinaryMetrics, observeDecision = { state, _ ->
            val (_, trigger) = state.counterTargetPrompt(focal) ?: return@advance
            val liveModifier = state.getBattlefield().any {
                state.projectedState.getController(it) == focal && state.cardName(it) in modifiers
            }
            if (root == null && trigger.sourceName in placers && liveModifier) {
                root = cursor.capturePriority(state, suffix, 0)
            }
        })
        ordinary.stop shouldBe "TURN_LIMIT"
        val checkpoint = checkNotNull(root)
        val (prompt, trigger) = checkNotNull(checkpoint.state.counterTargetPrompt(focal))
        trigger.sourceName shouldBe source
        checkpoint.submissions shouldBe 486
        val prefixDigest = stateDigest(checkpoint.state)
        val answers = NativeSampling.targetResponses(prompt, twoTargetPrompts = true)
        val witnesses = listOf("Llanowar Elves", "Bond Beetle").map { recipient ->
            val response = answers.single {
                it.selectedTargets.values.flatten().singleOrNull()?.let(checkpoint.state::cardName) == recipient
            }
            val audit = UtilizationAudit(focal, opponent, services, placers + modifiers)
            val result = runner.advance(checkpoint.fork(suffix), 26, Long.MAX_VALUE, GameplayMetrics(),
                firstSubmission = SubmitDecision(focal, response), checkpointAfterSubmissions = checkpoint.submissions + 96,
                observeTransaction = audit::observe)
            result.stop shouldBe "TURN_LIMIT"
            result.state.turnNumber shouldBe 27
            val placement = audit.observation().examples.single { it.source == source }.placement!!
            placement.event.entityName shouldBe recipient
            placement.requested shouldBe 1
            placement.modifier?.extra shouldBe 1
            emit(buildJsonObject {
                put("kind", "natural")
                put("seed", seed)
                put("policy", policy)
                put("suffix", suffix)
                put("prefix", checkpoint.submissions)
                put("prefixDigest", prefixDigest)
                put("recipient", recipient)
                put("endpointDigest", stateDigest(result.state))
                put("endTurn", result.state.turnNumber)
                put("window", labNativeJson.encodeToJsonElement(audit.window()))
            })
            NativeReplayWitness(result, checkpoint.submissions, prefixDigest)
        }
        val replay = runner.verifyReplayBatch(start, seed,
            witnesses + NativeReplayWitness(ordinary, checkpoint.submissions, prefixDigest))
        emit(buildJsonObject {
            put("kind", "natural-replay")
            put("ordinarySubmissions", ordinaryMetrics.submitted)
            put("ordinaryEndpointDigest", stateDigest(ordinary.state))
            put("sharedReplaySubmissions", replay)
        })
    }

    data class Lane(val name: String, val recipient: String?, val scaled: Boolean = true,
        val spend: Boolean = false, val blocked: Boolean = true, val remove: Boolean = false)
    val lanes = listOf(
        Lane("hold", null),
        Lane("new-unused", "Runeclaw Bear"),
        Lane("new-spent", "Runeclaw Bear", spend = true),
        Lane("new-spent-unscaled", "Runeclaw Bear", scaled = false, spend = true),
        Lane("strengthen-blocked", "Garruk's Companion"),
        Lane("strengthen-blocked-unscaled", "Garruk's Companion", scaled = false),
        Lane("strengthen-open", "Garruk's Companion", blocked = false),
        Lane("new-removed", "Runeclaw Bear", remove = true),
    )
    for (lane in lanes) test("prepared utilization at postcombat main: ${lane.name}") {
        val names = listOf("Rishkar, Peema Renegade", "Hardened Scales", "Bond Beetle", "Runeclaw Bear",
            "Garruk's Companion", "Experiment One", "Rumbling Baloth", "Lightning Bolt")
        val cards = names.map(::card)
        val d = scenarioDriver(*cards.toTypedArray())
        val services = nativeResearchServices(cards)
        val me = d.player1
        val opponent = d.player2
        val commander = d.putCreatureOnBattlefield(me, names[0])
        if (lane.scaled) d.putPermanentOnBattlefield(me, names[1])
        val beetle = d.putCardInHand(me, names[2])
        val bear = d.putCreatureOnBattlefield(me, names[3])
        val companion = d.putCreatureOnBattlefield(me, names[4])
        val development = d.putCardInHand(me, names[5])
        val blocker = d.putCreatureOnBattlefield(opponent, names[6])
        val removal = d.putCardInHand(opponent, names[7])
        for (creature in listOf(bear, companion)) d.removeSummoningSickness(creature)
        d.addComponent(companion, CountersComponent(mapOf(CounterType.PLUS_ONE_PLUS_ONE to 1)))
        d.giveMana(me, Color.GREEN)
        d.giveMana(opponent, Color.RED)
        val audit = UtilizationAudit(me, opponent, services, setOf(names[1], names[2]))
        fun submit(action: GameAction) {
            val prior = d.state
            val result = d.submit(action)
            check(result.outcome !is Outcome.Rejected) { "${lane.name}: $action rejected: ${result.error}" }
            audit.observe(StepRecord(prior.turnNumber, prior.step, lane.name, null, null, 0.0, action, result.outcome,
                result.events), prior, d.state)
        }
        fun pass() = submit(PassPriority(checkNotNull(d.state.priorityPlayerId)))
        fun resolve() { pass(); pass() }
        fun grantOffers() = services.legalActionEnumerator.enumerate(d.state, me, EnumerationMode.ACTIONS_ONLY)
            .filter { it.affordable }.mapNotNull { it.action as? ActivateAbility }
            .filter { d.state.counterManaGrant(it, services) != null }
        fun advance(step: Step) {
            repeat(24) {
                if (d.state.step == step) return
                val damage = d.state.pendingDecision as? CombatResolutionDecision
                when {
                    damage != null -> submit(SubmitDecision(damage.playerId, CombatResolutionResponse(damage.id,
                        damage.edges.map { DamageEdgeAmount(it.id, it.amount) })))
                    d.state.step == Step.DECLARE_BLOCKERS && d.state.priorityPlayerId == opponent &&
                        d.state.getEntity(opponent)?.get<BlockersDeclaredThisCombatComponent>() == null ->
                        submit(DeclareBlockers(opponent, if (lane.blocked) mapOf(blocker to listOf(companion)) else emptyMap()))
                    else -> pass()
                }
            }
            error("Did not reach ${step.name} in ${lane.name}")
        }
        val initialGrants = grantOffers().map { it.sourceId }
        initialGrants shouldBe listOf(companion)
        if (lane.recipient != null) {
            submit(CastSpell(me, beetle, paymentStrategy = PaymentStrategy.FromPool))
            resolve()
            val (decision, _) = checkNotNull(d.state.counterTargetPrompt(me))
            val target = if (lane.recipient == names[3]) bear else companion
            val response = NativeSampling.targetResponses(decision).single { it.selectedTargets.values.flatten() == listOf(target) }
            submit(SubmitDecision(me, response))
            resolve()
        }
        val afterPlacement = grantOffers()
        val newGrants = afterPlacement.map { it.sourceId }.toSet() - initialGrants.toSet()
        newGrants shouldBe if (lane.recipient == names[3]) setOf(bear) else emptySet()
        if (lane.remove) {
            pass()
            submit(CastSpell(opponent, removal, listOf(ChosenTarget.Permanent(commander)), paymentStrategy = PaymentStrategy.FromPool))
            resolve()
            (commander in d.state.getBattlefield()) shouldBe false
        }
        val beforeUse = grantOffers()
        if (lane.remove) beforeUse shouldBe emptyList()
        if (lane.spend) {
            d.state.getEntity(me)!!.get<ManaPoolComponent>()!!.green shouldBe 0
            submit(beforeUse.single { it.sourceId == bear })
            d.state.getEntity(me)!!.get<ManaPoolComponent>()!!.green shouldBe 1
            submit(CastSpell(me, development, paymentStrategy = PaymentStrategy.FromPool))
            d.state.getEntity(me)!!.get<ManaPoolComponent>()!!.green shouldBe 0
            resolve()
        }
        val power = checkNotNull(d.state.projectedState.getPower(companion))
        advance(Step.DECLARE_ATTACKERS)
        submit(DeclareAttackers(me, mapOf(companion to opponent)))
        advance(Step.POSTCOMBAT_MAIN)
        val observed = audit.window()
        val spent = (if (lane.recipient != null) 1 else 0) + (if (lane.spend) 1 else 0)
        observed.manaSpent shouldBe spent
        observed.countersAdded shouldBe when {
            lane.recipient == null -> 0
            lane.scaled -> 2
            else -> 1
        }
        observed.modifierExtra shouldBe if (lane.scaled && lane.recipient != null) mapOf("Hardened Scales" to 1) else emptyMap()
        observed.grantMana shouldBe if (lane.spend) 1 else 0
        val expectedDamage = when (lane.name) {
            "strengthen-blocked" -> 2
            "strengthen-blocked-unscaled" -> 1
            "strengthen-open" -> 6
            else -> 0
        }
        observed.combatDamage shouldBe expectedDamage
        val established = development in d.state.getBattlefield()
        established shouldBe lane.spend
        val companionSurvives = companion in d.state.getBattlefield()
        companionSurvives shouldBe (expectedDamage in listOf(2, 6))
        emit(buildJsonObject {
            put("kind", "prepared")
            put("lane", lane.name)
            put("newGrant", newGrants.isNotEmpty())
            put("readyGrantsBeforeUse", beforeUse.size)
            put("paidWithNewMana", if (established) 1 else 0)
            put("developmentEstablished", established)
            put("attackPower", power)
            put("attackerSurvived", companionSurvives)
            put("window", labNativeJson.encodeToJsonElement(observed))
        })
    }
})
