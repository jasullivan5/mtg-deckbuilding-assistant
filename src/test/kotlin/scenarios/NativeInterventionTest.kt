package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlin.system.measureNanoTime

private data class InterventionRoot(
    val name: String, val configuration: String, val engineSeed: Long, val policySeed: Long,
    val prefix: Int, val source: String, val target: String, val targetName: String,
    val deathTriggers: Int, val replacement: Boolean = false
)

private val interventionRoots = listOf(
    InterventionRoot("fanatic-target", "Both", 96007, 106007, 392, "e2", "e19", "Zulaport Cutthroat", 2),
    InterventionRoot("shock-cutthroat", "Payoff-only", 97028, 107028, 448, "e54", "e12", "Zulaport Cutthroat", 2),
    InterventionRoot("shock-child", "Neither", 97028, 107028, 448, "e54", "e12", "Child of Night", 0),
    InterventionRoot("shock-dissenter", "Both", 97029, 107029, 290, "e44", "e12", "Doomed Dissenter", 0, true)
)

@Serializable
private data class InterventionReceipt(
    val root: String, val configuration: String, val engineSeed: Long, val policySeed: Long,
    val prefixSubmissions: Int, val prefixNs: Long, val prefixStateSha256: String,
    val rootLife: List<Int>, val rootStack: Int, val rootTurn: Int, val rootStep: String,
    val arms: List<InterventionArm>, val fullReplayNs: Long, val fullReplayBytes: Int
)

@Serializable
private data class InterventionArm(
    val action: GameAction, val isolatedSubmissions: Int, val firstSubmissionEvents: List<String>,
    val resolutionEvents: List<String>, val lifeAfterResolution: List<Int>, val targetPresent: Boolean,
    val retainedCutthroats: List<String>, val isolatedStateSha256: String, val suffixes: List<SuffixReceipt>
)

@Serializable
private data class SuffixReceipt(
    val suffixSeed: Long?, val forkNs: Long, val wallNs: Long, val submissions: Int, val stop: String,
    val finalTurn: Int, val life: List<Int>, val winner: String?, val targetPresent: Boolean,
    val eventKinds: Int, val stateSha256: String, val significantEvents: List<String>
)

@Serializable
private data class FreshReceipt(
    val firstEngineSeed: Long, val firstPolicySeed: Long, val gamesPerConfiguration: Int,
    val configuration: String, val wallNs: Long, val submissions: Int, val stops: Map<String, Int>,
    val relevantGames: Map<String, Int>
)

internal fun interventionPopulation(configuration: String): GameplayRequest {
    val outlet = if (configuration == "Both") "Mogg Fanatic" else "Raging Goblin"
    val payoff = if (configuration == "Neither") "Child of Night" else "Zulaport Cutthroat"
    val seat1 = List(8) { "Mountain" } + List(8) { "Swamp" } + List(3) { outlet } + List(3) { payoff } +
        listOf("Goblin Arsonist", "Goblin Arsonist", "Doomed Dissenter", "Doomed Dissenter", "Shock", "Goblin Piker")
    val seat2 = List(16) { "Mountain" } + List(3) { "Raging Goblin" } + List(3) { "Goblin Piker" } +
        listOf("Shock", "Shock", "Goblin Piker", "Goblin Piker", "Raging Goblin", "Goblin Piker")
    return GameplayRequest(listOf(seat1, seat2), turns = 20, actions = 960, variant = GameplayVariant.EXTENDED,
        recordTrajectories = true)
}

private fun tokenEntries(events: List<GameEvent>) = events.filterIsInstance<ZoneChangeEvent>()
    .filter { it.toZone == Zone.BATTLEFIELD && it.entityName == "Zombie Token" }

internal fun interventionEvents(events: List<GameEvent>, currentTargets: Set<EntityId>): List<String> {
    val ids = currentTargets + tokenEntries(events).map { it.entityId }
    return events.mapNotNull { event ->
        when (event) {
            is ManaSpentEvent -> if (event.reason == "Cast Shock") "mana ${event.playerId} Shock red=${event.red}" else null
            is SpellCastEvent -> if (event.cardName == "Shock") "cast ${event.spellEntityId} Shock -> ${event.targetNames}" else null
            is ZoneChangeEvent -> if (event.entityId in ids &&
                (event.fromZone == Zone.BATTLEFIELD || event.toZone == Zone.BATTLEFIELD)) {
                "zone ${event.entityId} ${event.entityName} ${event.fromZone}->${event.toZone} sacrifice=${event.wasSacrificed}"
            } else null
            is AbilityTriggeredEvent -> if (event.sourceId in ids || event.sourceName == "Zulaport Cutthroat")
                "trigger ${event.sourceId} ${event.sourceName} ${event.abilityEntityId}" else null
            is AbilityResolvedEvent -> if (event.sourceId in ids || event.sourceName == "Zulaport Cutthroat")
                "resolve ${event.sourceId} ${event.sourceName} ${event.abilityEntityId}" else null
            is AbilityFizzledEvent -> "fizzle ${event.sourceId} ${event.reason}"
            is LifeChangedEvent -> "life ${event.playerId} ${event.oldLife}->${event.newLife} ${event.reason}"
            is DamageDealtEvent -> if (event.sourceId in ids || event.targetId in ids)
                "damage ${event.sourceId} ${event.sourceName} -> ${event.targetId} ${event.amount} combat=${event.isCombatDamage}" else null
            is AttackersDeclaredEvent -> event.attackers.filter { it in ids }.takeIf { it.isNotEmpty() }
                ?.let { "attack $it" }
            else -> null
        }
    }
}

internal fun resolveIntervention(
    native: NativeGameplay, state: GameState, action: GameAction, stopOnDecision: Boolean = false
): List<ExecutionResult> {
    val results = mutableListOf(native.execute(state, action))
    check(results.last().error == null)
    while (results.last().state.stack.isNotEmpty()) {
        val next = results.last().state
        if (stopOnDecision && next.pendingDecision != null) break
        check(results.size < 13 && next.pendingDecision == null)
        results += native.execute(next, PassPriority(requireNotNull(next.priorityPlayerId)))
        check(results.last().error == null)
    }
    return results
}

class NativeInterventionTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun runner(request: GameplayRequest): NativeGameplay {
        val registry = CardRegistry().apply { register(request.decks.flatten().distinct().map { catalog.registry.requireCard(it) }) }
        return NativeGameplay(EngineServices(registry), request)
    }

    test("natural checkpoint interventions isolate payment and committed outcomes and replay matched suffixes") {
        for (spec in interventionRoots) {
            val request = interventionPopulation(spec.configuration)
            val native = runner(request)
            val deadline = System.nanoTime() + 30_000_000_000L
            val start = native.start(spec.engineSeed)
            val root = native.checkpoint(start, spec.policySeed, GameplayMetrics(), true, branchable = true)
            val prefixNs = measureNanoTime {
                native.advance(root, request.turns, deadline, GameplayMetrics(),
                    checkpointAfterSubmissions = spec.prefix).stop shouldBe "DECISION_CHECKPOINT"
            }
            root.submissions shouldBe spec.prefix
            root.state.pendingDecision shouldBe null
            val rootDigest = stateDigest(root.state)
            val rootRecords = root.records.toList()
            val source = EntityId(spec.source)
            val target = EntityId(spec.target)
            root.state.cardName(target) shouldBe spec.targetName
            (target in root.state.getBattlefield()) shouldBe true
            val player = requireNotNull(root.state.priorityPlayerId)
            val offers = native.rootOffers(start.copy(state = root.state)).filter { it.affordable }

            val unchanged = native.advance(root.fork(), request.turns, deadline, GameplayMetrics())
            val continuous = native.explore(start, spec.policySeed, deadline, GameplayMetrics(), true)
            unchanged.steps shouldBe continuous.steps
            stateDigest(unchanged.state) shouldBe stateDigest(continuous.state)
            unchanged.observation?.events shouldBe continuous.observation?.events
            val historical = checkNotNull(unchanged.steps[spec.prefix].submission)
            val actions = when (historical) {
                is ActivateAbility -> {
                    player shouldBe start.players.first()
                    historical.sourceId shouldBe source
                    historical.targets shouldBe listOf(ChosenTarget.Permanent(source))
                    offers.any { (it.action as? ActivateAbility)?.sourceId == source && it.requiresTargets } shouldBe true
                    listOf(historical, historical.copy(targets = listOf(ChosenTarget.Permanent(target))))
                }
                is CastSpell -> {
                    player shouldBe start.players.last()
                    historical.cardId shouldBe source
                    historical.targets shouldBe listOf(ChosenTarget.Permanent(target))
                    offers.any { (it.action as? CastSpell)?.cardId == source && it.requiresTargets } shouldBe true
                    listOf(offers.single { it.action is PassPriority }.action, historical)
                }
                else -> error("Historical root changed for ${spec.name}: $historical")
            }
            var replayNs = 0L
            var replayBytes = 0
            val arms = actions.mapIndexed { arm, action ->
                val resolution = resolveIntervention(native, root.state, action)
                val first = resolution.first()
                val after = resolution.drop(1).flatMap { it.events }
                val isolated = resolution.last().state
                val events = first.events + after
                val targetPresent = target in isolated.getBattlefield()
                val triggers = events.filterIsInstance<AbilityTriggeredEvent>()
                val resolved = events.filterIsInstance<AbilityResolvedEvent>()
                fun paidOut(event: AbilityTriggeredEvent) = resolved.any { it.abilityEntityId == event.abilityEntityId }
                val drains = triggers.filter { it.sourceName == "Zulaport Cutthroat" }
                drains.size shouldBe if (arm == 1) spec.deathTriggers else if (historical is ActivateAbility) 1 else 0
                drains.all(::paidOut) shouldBe true
                targetPresent shouldBe (arm == 0)
                if (historical is ActivateAbility) {
                    first.events.filterIsInstance<ZoneChangeEvent>().any { it.entityId == source && it.wasSacrificed } shouldBe true
                    events.filterIsInstance<AbilityFizzledEvent>().any { it.sourceId == source } shouldBe (arm == 0)
                }
                if (arm == 1) {
                    val damage = events.filterIsInstance<DamageDealtEvent>().single { it.sourceId == source && it.targetId == target }
                    damage.amount shouldBe if (historical is CastSpell) 2 else 1
                    if (historical is CastSpell) first.events.filterIsInstance<ManaSpentEvent>().single().red shouldBe 1
                    if (spec.deathTriggers > 0) drains.any { it.sourceId == target && paidOut(it) } shouldBe true
                }
                tokenEntries(events).size shouldBe if (spec.replacement && arm == 1) 1 else 0
                if (spec.replacement && arm == 1) triggers.any { it.sourceId == target && paidOut(it) } shouldBe true

                val suffixes = listOf(null, 505001L).mapIndexed { seedIndex, seed ->
                    lateinit var fork: GameplayCheckpoint
                    val forkNs = measureNanoTime { fork = root.fork(seed) }
                    val metrics = GameplayMetrics()
                    lateinit var result: Trajectory
                    val wallNs = measureNanoTime { result = native.advance(fork, request.turns, deadline, metrics, action) }
                    metrics.submitted shouldBe fork.submissions - spec.prefix
                    result.steps.take(spec.prefix) shouldBe rootRecords
                    result.steps[spec.prefix].events shouldBe first.events
                    check(result.stop in listOf("TURN_LIMIT", "TERMINAL", "UNSUPPORTED_OFFER", "UNSUPPORTED_DECISION"))
                    if (seedIndex == 0) {
                        replayNs += measureNanoTime {
                            val trace = native.trace(start, result, 0, spec.engineSeed, spec.policySeed, spec.prefix,
                                BranchLineage(arm, seed))
                            replayBytes += labNativeJson.encodeToString(Trace.serializer(), trace).encodeToByteArray().size
                        }
                    }
                    val suffixEvents = result.steps.drop(spec.prefix).flatMap { it.events }
                    SuffixReceipt(seed, forkNs, wallNs, metrics.submitted, result.stop, result.state.turnNumber,
                        start.players.map(result.state::life), result.state.winnerId?.value,
                        target in result.state.getBattlefield(), metrics.events.size, stateDigest(result.state),
                        interventionEvents(suffixEvents, setOf(source, target)))
                }
                stateDigest(root.state) shouldBe rootDigest
                root.records shouldBe rootRecords
                root.submissions shouldBe spec.prefix
                InterventionArm(action, resolution.size, interventionEvents(first.events, setOf(source, target)),
                    interventionEvents(after, setOf(source, target)), start.players.map(isolated::life), targetPresent,
                    isolated.getBattlefield(start.players.first()).filter { isolated.cardName(it) == "Zulaport Cutthroat" }.map { it.value },
                    stateDigest(isolated), suffixes)
            }
            val receipt = InterventionReceipt(spec.name, spec.configuration, spec.engineSeed, spec.policySeed,
                spec.prefix, prefixNs, rootDigest, start.players.map(root.state::life), root.state.stack.size,
                root.state.turnNumber, root.state.step.name, arms, replayNs, replayBytes)
            println("MODEL_C_INTERVENTION " + labNativeJson.encodeToString(InterventionReceipt.serializer(), receipt))
        }
    }

    test("fresh seed batches provide a bounded recurrence reference") {
        val games = 4
        for (configuration in listOf("Both", "Payoff-only", "Neither")) {
            val request = interventionPopulation(configuration)
            val native = runner(request)
            for (base in listOf(121000L, 122000L)) {
                val metrics = GameplayMetrics()
                val stops = sortedMapOf<String, Int>()
                val relevant = sortedMapOf<String, Int>()
                val wallNs = measureNanoTime {
                    val deadline = System.nanoTime() + 30_000_000_000L
                    repeat(games) { index ->
                        val start = native.start(base + index)
                        val result = native.explore(start, base + 10000 + index, deadline, metrics, true)
                        stops.count(result.stop)
                        val events = result.steps.flatMap { it.events }
                        val damage = events.filterIsInstance<DamageDealtEvent>()
                        val deaths = events.filterIsInstance<ZoneChangeEvent>()
                        if (events.filterIsInstance<AbilityFizzledEvent>().any { fizzle -> fizzle.description == "Mogg Fanatic" }) {
                            relevant.count("fanatic-fizzle")
                        }
                        for (name in listOf("Zulaport Cutthroat", "Child of Night", "Doomed Dissenter")) {
                            val targets = damage.filter { it.sourceName == "Shock" && it.targetName == name }
                            if (targets.any { hit -> hit.sourceLastKnown?.ownerId == start.players.last() &&
                                deaths.any { it.entityId == hit.targetId && it.fromZone == Zone.BATTLEFIELD &&
                                    it.toZone == Zone.GRAVEYARD && it.ownerId == start.players.first() } }) {
                                relevant.count("opposing-shock-hit-and-death/$name")
                            }
                        }
                    }
                }
                val receipt = FreshReceipt(base, base + 10000, games, configuration, wallNs, metrics.submitted, stops, relevant)
                println("MODEL_C_INTERVENTION_FRESH " + labNativeJson.encodeToString(FreshReceipt.serializer(), receipt))
            }
        }
    }
})
