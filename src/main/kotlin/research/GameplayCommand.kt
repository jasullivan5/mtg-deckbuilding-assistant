package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.sdk.model.CardDefinition
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.EngineBuild
import dev.mtg.assistant.explorer.labNativeJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import kotlin.math.roundToInt
import kotlin.random.Random

@Serializable
private data class PhysicalDefinition(
    val name: String, val oracleId: String?, val printingId: String?, val set: String?, val collector: String?
)

@Serializable
internal data class ControlBranch(
    val label: String, val action: GameAction, val response: GameAction?, val life: List<Int>,
    val rng: Long, val events: List<GameEvent>, val error: String?, val finalStateSha256: String
)

@Serializable
private data class TrajectoryRecord(
    val sample: Int,
    val engineSeed: Long,
    val policySeed: Long,
    val stop: String,
    val failure: String?,
    val turn: Int,
    val step: String,
    val life: String,
    val battlefieldSizes: String,
    val winner: String?,
    val submissions: Int,
    val nativeEvents: Int,
    val spells: Map<String, Int>,
    val damageSources: Map<String, Int>
)

@Serializable
private data class GameplayReport(
    val policy: String,
    val application: String,
    val engine: String,
    val request: GameplayRequest,
    val definitions: List<PhysicalDefinition>,
    val runtime: String,
    val samplesStarted: Int,
    val wallNs: Long,
    val enumerationNs: Long,
    val decisionNs: Long,
    val processNs: Long,
    val decisionSubmitNs: Long,
    val heapPeakBytes: Long,
    val heapMaxBytes: Long,
    val decisions: Int,
    val submitted: Int,
    val accepted: Int,
    val passOnlyWindows: Int,
    val offerCounts: Map<Int, Int>,
    val affordableOfferCounts: Map<Int, Int>,
    val largestCompletionCandidateLog10: Double,
    val pathCandidateLog10Buckets: Map<Int, Int>,
    val actionKinds: Map<String, Int>,
    val decisionKinds: Map<String, Int>,
    val events: Map<String, Int>,
    val castCards: Map<String, Int>,
    val damageAmounts: Map<String, Int>,
    val stops: Map<String, Int>,
    val failureReasons: Map<String, Int>,
    val lifePairs: Map<String, Int>,
    val horizonLifePairs: Map<String, Int>,
    val battlefieldSizePairs: Map<String, Int>,
    val terminalWinners: Map<String, Int>,
    val distinctOrderedOpeningHands: Int,
    val distinctProjectedOutcomes: Int,
    val controlOfferCount: Int?,
    val controlBranches: List<ControlBranch>,
    val controlSampledRootActions: Int,
    val traces: List<Trace>,
    val trajectories: List<TrajectoryRecord>,
    val combatCandidateCounts: Map<Int, Int>,
    val offerAudit: OfferAudit?
)

@Serializable
private data class OfferAudit(
    val windows: Int,
    val stackWindows: Int,
    val nativeAutoPassWindows: Int,
    val nativeAutoPassWithAlternatives: Int,
    val autoPassAlternatives: Map<String, Int>
)

internal fun gameplayCommand(
    options: Map<String, String>, catalog: () -> Catalog, revision: String, output: Path, out: (String) -> Unit
) {
    require(options.keys == setOf("--request", "--output")) {
        "Use research native-gameplay --request <config.json> --output <new-report.json>."
    }
    val bytes = Files.newInputStream(Path.of(options.getValue("--request"))).use { it.readNBytes(65_537) }
    require(bytes.size <= 65_536) { "Gameplay request exceeds 64 KiB." }
    val request = Json.decodeFromString<GameplayRequest>(bytes.toString(Charsets.UTF_8))
    val lookup = catalog()
    val definitions = request.decks.flatten().distinct().map { name ->
        requireNotNull(lookup.card(name)) { "Unknown native card: $name" }.also {
            require(it.name == name) { "Use the exact native card name: ${it.name}" }
        }
    }
    val registry = CardRegistry().apply { register(definitions) }
    val runner = NativeGameplay(EngineServices(registry), request)
    val report = runBatch(runner, request, definitions, revision)
    val saved = labNativeJson.encodeToString(GameplayReport.serializer(), report)
    output.toAbsolutePath().parent?.let(Files::createDirectories)
    Files.writeString(output, saved + "\n", CREATE_NEW)
    out("Wrote $output (${Files.size(output)} bytes, ${report.samplesStarted} samples, ${report.stops})")
}

private fun runBatch(
    runner: NativeGameplay, request: GameplayRequest, definitions: List<CardDefinition>, revision: String
): GameplayReport {
    // The exact control executes separately from the sampled batch budget.
    val prepared = if (request.prepared) runner.start(request.engineSeed) else null
    val controlOffers = prepared?.let(runner::rootOffers)
    val controls = if (prepared == null) emptyList() else enumerateControl(runner, prepared)
    val measuredAt = System.nanoTime()
    val deadline = measuredAt + request.seconds * 1_000_000_000L
    val heap = ManagementFactory.getMemoryPoolMXBeans().filter { it.type == java.lang.management.MemoryType.HEAP }
    heap.forEach { it.resetPeakUsage() }
    val metrics = GameplayMetrics()
    val rootActions = mutableSetOf<GameAction>()
    val growth = sortedMapOf<Int, Int>()
    val traces = mutableListOf<Trace>()
    val trajectories = mutableListOf<TrajectoryRecord>()
    val specialTraceStops = mutableSetOf<String>()
    var samples = 0
    for (index in 0 until request.samples) {
        if (System.nanoTime() >= deadline) break
        val engineSeed = if (prepared == null) request.engineSeed + index else request.engineSeed
        val policySeed = request.policySeed + index
        val start = prepared ?: runner.start(engineSeed)
        // Keep one candidate trace at a time so first occurrences of exceptional categories are available.
        val trajectory = runner.explore(start, policySeed, deadline, metrics, request.traces > 0)
        val state = trajectory.state
        samples++
        metrics.stops.count(trajectory.stop)
        trajectory.failure?.let { metrics.failureReasons.count(it) }
        if (prepared != null) trajectory.firstAction?.let(rootActions::add)
        growth.count(trajectory.pathCandidateLog10.roundToInt())
        metrics.openingKeys += start.players.joinToString(" | ") { player ->
            start.state.getHand(player).joinToString(",") { start.state.cardName(it) }
        }
        val life = start.players.joinToString("/") { state.life(it).toString() }
        val battlefield = start.players.joinToString("/") { state.getBattlefield(it).size.toString() }
        metrics.lifePairs.count(life)
        metrics.boardPairs.count(battlefield)
        if (trajectory.stop == "TURN_LIMIT") metrics.horizonLifePairs.count(life)
        val winner = if (state.gameOver) state.winnerId?.let { "seat${start.players.indexOf(it) + 1}" } ?: "draw" else null
        winner?.let(metrics.winners::count)
        trajectory.observation?.let {
            trajectories += TrajectoryRecord(index, engineSeed, policySeed, trajectory.stop, trajectory.failure,
                state.turnNumber, state.step.name, life, battlefield, winner, it.submissions, it.events, it.spells, it.damageSources)
        }
        metrics.outcomeKeys += outcomeKey(start, state, life, trajectory.stop)
        val special = when {
            trajectory.stop !in setOf("TURN_LIMIT", "TERMINAL") -> "incomplete"
            trajectory.stop == "TERMINAL" -> "terminal"
            trajectory.steps.any { (it.submission as? SubmitDecision)?.response is CombatResolutionResponse } -> "combat-response"
            trajectory.steps.any { it.submission is SubmitDecision } -> "pending-response"
            else -> null
        }
        if (request.traces > 0 && (index < request.traces || (special != null && specialTraceStops.add(special)))) {
            special?.let(specialTraceStops::add)
            traces += runner.trace(start, trajectory, index, engineSeed, policySeed)
        }
    }
    return GameplayReport(
        when {
            request.variant.extended -> "native-offer-then-completion/extended-v1"
            request.variant.combat -> "native-offer-then-completion/combat-split-v1"
            else -> "native-offer-then-completion/v1"
        },
        revision, EngineBuild.revision, request,
        definitions.map { PhysicalDefinition(it.name, it.oracleId, it.metadata.scryfallId, it.setCode, it.metadata.collectorNumber) },
        "${System.getProperty("java.runtime.version")}, ${System.getProperty("os.name")} ${System.getProperty("os.arch")}, " +
            "${Runtime.getRuntime().availableProcessors()} JVM processors",
        samples, System.nanoTime() - measuredAt, metrics.enumerationNs, metrics.decisionNs, metrics.processNs, metrics.decisionSubmitNs,
        heap.sumOf { it.peakUsage.used }, Runtime.getRuntime().maxMemory(),
        metrics.decisions, metrics.submitted, metrics.accepted, metrics.passOnly, metrics.offerCounts, metrics.affordableCounts,
        metrics.maxCandidateLog10, growth, metrics.actionKinds, metrics.decisionKinds, metrics.events, metrics.castCards,
        metrics.damage, metrics.stops, metrics.failureReasons, metrics.lifePairs, metrics.horizonLifePairs, metrics.boardPairs,
        metrics.winners, metrics.openingKeys.size, metrics.outcomeKeys.size, controlOffers?.size, controls, rootActions.size,
        traces, trajectories, metrics.combatCandidateCounts, if (request.auditOffers) OfferAudit(
            metrics.auditedWindows, metrics.auditedStackWindows, metrics.nativeAutoPassWindows,
            metrics.nativeAutoPassWithAlternatives, metrics.autoPassAlternatives
        ) else null
    )
}

// Intentionally coarse end-state signature. Object identity, priority, order and timestamps are omitted.
private fun outcomeKey(start: Start, state: GameState, life: String, stop: String): String = buildString {
    append(state.turnNumber).append('/').append(state.step).append('/').append(stop).append('/').append(life)
    for (player in start.players) {
        val piles = listOf(state.getHand(player), state.getBattlefield(player), state.getGraveyard(player))
        for (pile in piles) append('|').append(pile.map(state::cardName).sorted())
    }
}

internal fun enumerateControl(runner: NativeGameplay, start: Start): List<ControlBranch> {
    val root = start.state
    val fingerprint = stateDigest(root)
    val result = mutableListOf<ControlBranch>()
    for (offer in runner.rootOffers(start).filter { it.affordable }) {
        val completions = when (val template = offer.action) {
            is CastSpell -> requireNotNull(NativeSampling.targets(root, offer)).map { template.copy(targets = it) }
            is ActivateAbility -> requireNotNull(NativeSampling.targets(root, offer)).map { template.copy(targets = it) }
            else -> listOf(requireNotNull(NativeSampling.action(root, offer, Random(0)).action))
        }
        for (action in completions) {
            var transaction = runner.execute(root, action)
            val events = transaction.events.toMutableList()
            // Isolate the immediate effect of the root choice with explicit passes over its stack item.
            repeat(8) {
                if (transaction.state.stack.isNotEmpty() && transaction.state.pendingDecision == null &&
                    transaction.error == null && !transaction.state.gameOver) {
                    transaction = runner.execute(transaction.state, PassPriority(requireNotNull(transaction.state.priorityPlayerId)))
                    events += transaction.events
                }
            }
            val paused = transaction.pendingDecision
            val responses = if (paused == null) listOf(null) else
                requireNotNull(NativeSampling.cardSelections(paused)) { "Unsupported prepared control: ${paused.kind()}" }.map {
                    SubmitDecision(paused.playerId, CardsSelectedResponse(paused.id, it))
                }
            for (response in responses) {
                val end = response?.let { runner.execute(transaction.state, it) } ?: transaction
                val allEvents = if (response == null) events.toList() else events + end.events
                result += ControlBranch(offer.description, action, response, start.players.map(end.state::life),
                    end.state.rng.state, allEvents, end.error, stateDigest(end.state))
            }
            check(stateDigest(root) == fingerprint) { "Control branch changed its shared root" }
        }
    }
    return result
}
