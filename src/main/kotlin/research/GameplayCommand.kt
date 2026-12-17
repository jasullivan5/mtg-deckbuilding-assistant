package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.mtg.sets.tokens.PredefinedTokens
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.identity.FaceDownComponent
import com.wingedsheep.sdk.model.CardDefinition
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.EngineBuild
import dev.mtg.assistant.discovery.Verdict
import dev.mtg.assistant.discovery.identityRestrictions
import dev.mtg.assistant.discovery.resolveCommander
import dev.mtg.assistant.discovery.selectedCommanderEligibility
import dev.mtg.assistant.explorer.labNativeJson
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import kotlin.math.roundToInt
import kotlin.random.Random

@Serializable
internal data class PhysicalDefinition(
    val name: String, val oracleId: String?, val printingId: String?, val set: String?, val collector: String?
)

internal fun physicalDefinition(card: CardDefinition) =
    PhysicalDefinition(card.name, card.oracleId, card.metadata.scryfallId, card.setCode, card.metadata.collectorNumber)

@Serializable
internal data class ControlBranch(
    val label: String, val action: GameAction, val response: GameAction?, val life: List<Int>,
    val rng: Long, val events: List<GameEvent>, val error: String?, val finalStateSha256: String
)

@Serializable
private data class CheckpointRecord(
    val publicCreatures: Int,
    val prefixSubmissions: Int,
    val prefixSpells: Map<String, Int>,
    val prefixDamageSources: Map<String, Int>,
    val selected: Boolean = false,
    val continued: Boolean = false,
    val visiblePermanentCount: Int? = null
)

@Serializable
private data class AllocationReceipt(
    val peakRetained: Int,
    val eligible: Int,
    val selected: Int,
    val continued: Int,
    val bookkeepingNs: Long
)

@Serializable
private data class BranchReceipt(val additionalFutures: Int, val sharedPrefixSubmissions: Int, val forkNs: Long)

@Serializable
private data class DecisionReceipt(
    val windows: Int, val validations: Int, val probeNs: Long, val comparisons: List<DecisionComparison>
)

@Serializable
private data class PreferenceReceipt(val eligible: Int, val changed: Int, val unsupportedRetries: Int, val wallNs: Long)

private data class SampledBranch(val trajectory: Trajectory, val lineage: BranchLineage)

private class PausedSample(val game: GameplayCheckpoint, var trajectory: Trajectory) {
    val additional = mutableListOf<SampledBranch>()
    var evidence: CheckpointRecord? = null
    var decisionFamily: String? = null
}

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
    val damageSources: Map<String, Int>,
    val checkpoint: CheckpointRecord?,
    val branch: BranchLineage?,
    val entryEvidence: List<EntryEvidence>? = null,
    val producerOffers: ProducerOffers? = null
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
    val offerAudit: OfferAudit?,
    val allocation: AllocationReceipt?,
    val traceReplayNs: Long,
    val branching: BranchReceipt?,
    val decisionBranching: DecisionReceipt? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val preferenceEvidence: PreferenceReceipt? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val commanderEvidence: CommanderReceipt? = null
)

@Serializable
private data class CommanderReceipt(
    val commandCastsByManaSpent: Map<String, Int>, val namedCardZoneChanges: Map<String, Int>,
    val multiDefenderAttackSubmissions: Int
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
    val definitions = gameplayDefinitions(lookup, request)
    val runner = NativeGameplay(nativeResearchServices(definitions), request)
    val report = runBatch(runner, request, definitions, revision)
    val saved = labNativeJson.encodeToString(GameplayReport.serializer(), report)
    output.toAbsolutePath().parent?.let(Files::createDirectories)
    Files.writeString(output, saved + "\n", CREATE_NEW)
    out("Wrote $output (${Files.size(output)} bytes, ${report.samplesStarted} samples, ${report.stops})")
}

internal fun nativeResearchServices(definitions: Iterable<CardDefinition>): EngineServices {
    // Native predefined effects need templates even when the token cannot be in either deck.
    // Deck definitions take precedence for shared names such as Mutavault.
    val tokenTemplates = CardRegistry().apply { register(PredefinedTokens.allTokens) }
    return EngineServices(CardRegistry(tokenTemplates).apply { register(definitions) })
}

internal fun gameplayDefinitions(lookup: Catalog, request: GameplayRequest): List<CardDefinition> {
    val definitions = (request.decks.flatten() + request.commanders).distinct().map { name ->
        requireNotNull(lookup.card(name)) { "Unknown native card: $name" }.also {
            require(it.name == name) { "Use the exact native card name: ${it.name}" }
        }
    }
    val byName = definitions.associateBy { it.name }
    request.commanders.forEachIndexed { index, name ->
        val commander = resolveCommander(lookup, name)
        val allowed = lookup.eligibility.resolve(commander).colors + identityRestrictions(commander)
        val copies = request.decks[index].groupingBy { it }.eachCount()
        require(name !in copies) { "Commander $name must be supplied separately from its 99." }
        val ineligible = copies.keys.mapNotNull { cardName ->
            val card = byName.getValue(cardName)
            val effective = lookup.eligibility.resolve(card)
            val identity = selectedCommanderEligibility(card, allowed, effective)
            // Argentum's ordinary basic-land builder leaves the explicit identity unset.
            val intrinsic = identityRestrictions(card).singleOrNull()
            val basicIdentity = identity == Verdict.UNKNOWN && card.typeLine.isFreelyAddedBasicLand &&
                card.name == card.typeLine.subtypes.singleOrNull()?.value && intrinsic != null && intrinsic in allowed &&
                (card.oracleText.isBlank() || card.oracleText == "({T}: Add {${intrinsic.symbol}}.)")
            if (effective.commanderLegality == Verdict.MATCH && (identity == Verdict.MATCH || basicIdentity)) null
            else "$cardName (format=${effective.commanderLegality}, identity=$identity)"
        }
        require(ineligible.isEmpty()) { "Seat ${index + 1} has ineligible cards for $name: ${ineligible.joinToString()}." }
        for ((cardName, count) in copies) {
            require(count == 1 || byName.getValue(cardName).typeLine.isBasicLand) {
                "Seat ${index + 1} repeats nonbasic $cardName."
            }
        }
    }
    return definitions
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
    val metrics = GameplayMetrics(request.commanders.toSet())
    val rootActions = mutableSetOf<GameAction>()
    val growth = sortedMapOf<Int, Int>()
    val traces = mutableListOf<Trace>()
    val trajectories = mutableListOf<TrajectoryRecord>()
    val specialTraceStops = mutableSetOf<String>()
    var samples = 0
    var replayNs = 0L
    var bookkeepingNs = 0L
    var peakRetained = 0
    var eligible = 0
    var selectedCount = 0
    var continuedCount = 0
    var extraFutures = 0
    var sharedPrefixSubmissions = 0
    var forkNs = 0L
    var probedWindows = 0
    var validations = 0
    val comparisons = mutableListOf<DecisionComparison>()
    val retain = request.traces > 0
    val allocation = request.allocation
    val allocationRandom = allocation?.let { Random(it.seed) }

    fun record(
        index: Int, start: Start, trajectory: Trajectory, checkpoint: CheckpointRecord? = null,
        branch: BranchLineage? = null, decisionFamily: String? = null
    ) {
        val engineSeed = if (prepared == null) request.engineSeed + index else request.engineSeed
        val policySeed = request.policySeed + index
        val state = trajectory.state
        if (branch == null || branch.ordinal == 0) samples++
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
        if (trajectory.stop == "TURN_LIMIT" && (allocation == null || checkpoint?.continued == true)) {
            metrics.horizonLifePairs.count(life)
        }
        val winner = if (state.gameOver) state.winnerId?.let { "seat${start.players.indexOf(it) + 1}" } ?: "draw" else null
        winner?.let(metrics.winners::count)
        trajectory.observation?.let {
            trajectories += TrajectoryRecord(index, engineSeed, policySeed, trajectory.stop, trajectory.failure,
                state.turnNumber, state.step.name, life, battlefield, winner, it.submissions, it.events, it.spells, it.damageSources,
                checkpoint, branch, it.entryEvidence, it.producerOffers)
        }
        metrics.outcomeKeys += outcomeKey(start, state, life, trajectory.stop)
        val special = when {
            trajectory.stop !in setOf("TURN_LIMIT", "TERMINAL") -> "incomplete"
            trajectory.stop == "TERMINAL" -> "terminal"
            decisionFamily != null -> "$decisionFamily-${branch?.ordinal}"
            branch?.suffixPolicySeed != null -> "reseeded-suffix"
            checkpoint?.continued == true -> "continuation"
            trajectory.steps.any { (it.submission as? SubmitDecision)?.response is CombatResolutionResponse } -> "combat-response"
            trajectory.steps.any { it.submission is SubmitDecision } -> "pending-response"
            else -> null
        }
        if (request.traces > 0 && (index < request.traces || (special != null && specialTraceStops.add(special)))) {
            special?.let(specialTraceStops::add)
            val mark = System.nanoTime()
            traces += runner.trace(start, trajectory, index, engineSeed, policySeed, checkpoint?.prefixSubmissions, branch)
            replayNs += System.nanoTime() - mark
        }
    }

    val groupSize = allocation?.groupSize ?: 1
    for (groupStart in 0 until request.samples step groupSize) {
        if (System.nanoTime() >= deadline) break
        if (allocation == null) {
            val start = prepared ?: runner.start(request.engineSeed + groupStart)
            record(groupStart, start, runner.explore(start, request.policySeed + groupStart, deadline, metrics, retain))
            continue
        }
        val group = linkedMapOf<Int, PausedSample>()
        for (index in groupStart until minOf(request.samples, groupStart + groupSize)) {
            if (System.nanoTime() >= deadline) break
            val start = runner.start(request.engineSeed + index)
            val game = runner.checkpoint(start, request.policySeed + index, metrics, retain)
            val prefix = runner.advance(game, allocation.shortTurns, deadline, metrics)
            val mark = System.nanoTime()
            val paused = PausedSample(game, prefix)
            if (prefix.stop == "TURN_LIMIT" && game.submissions < request.actions) {
                val state = prefix.state
                val battlefield = state.controlledBattlefield(start.players.first())
                val count = battlefield.count(state.projectedState::isCreature)
                val named = allocation.visiblePermanent?.let { name ->
                    battlefield.count { id -> state.getEntity(id)?.has<FaceDownComponent>() == false && state.cardName(id) == name }
                }
                paused.evidence = CheckpointRecord(count, game.submissions,
                    game.observation?.spells?.toMap().orEmpty(), game.observation?.damageSources?.toMap().orEmpty(),
                    visiblePermanentCount = named)
                eligible++
            }
            group[index] = paused
            peakRetained = maxOf(peakRetained, group.size)
            bookkeepingNs += System.nanoTime() - mark
        }
        val mark = System.nanoTime()
        val publicCounts = group.mapNotNull { (index, paused) ->
            paused.evidence?.let { index to (it.visiblePermanentCount ?: it.publicCreatures) }
        }.toMap()
        val selected = if (System.nanoTime() < deadline)
            continuationChoices(allocation, publicCounts, group.size, checkNotNull(allocationRandom)) else emptySet()
        selectedCount += selected.size
        bookkeepingNs += System.nanoTime() - mark
        for (index in selected) {
            val paused = group.getValue(index)
            val canContinue = System.nanoTime() < deadline
            val before = System.nanoTime()
            paused.evidence = checkNotNull(paused.evidence).copy(selected = true, continued = canContinue)
            bookkeepingNs += System.nanoTime() - before
            if (canContinue) {
                continuedCount++
                if (allocation.suffixSeed == null) {
                    paused.trajectory = runner.advance(paused.game, request.turns, deadline, metrics)
                } else {
                    val probe = allocation.decisionSeed?.let {
                        DecisionProbe(Random(it + index), paused.game.state.turnNumber + 3)
                    }
                    if (probe != null) {
                        paused.trajectory = runner.advance(paused.game, request.turns, deadline, metrics, probe = probe)
                        probedWindows += probe.windows
                        validations += probe.validations
                        if (probe.choice == null) continue
                        paused.evidence = checkNotNull(paused.evidence).copy(prefixSubmissions = paused.game.submissions,
                            prefixSpells = paused.game.observation?.spells?.toMap().orEmpty(),
                            prefixDamageSources = paused.game.observation?.damageSources?.toMap().orEmpty())
                    }
                    val choice = probe?.choice
                    paused.decisionFamily = choice?.family
                    val transactions = mutableListOf<BranchTransaction?>()
                    for (ordinal in 0 until allocation.branchesPerCheckpoint) {
                        if (ordinal > 0 && System.nanoTime() >= deadline) break
                        val suffixSeed = if (ordinal == 0 || (choice != null && ordinal == 1)) null else
                            allocation.suffixSeed + index.toLong() * 3 + ordinal
                        val forkStarted = System.nanoTime()
                        val child = paused.game.fork(suffixSeed)
                        forkNs += System.nanoTime() - forkStarted
                        val submission = if (ordinal == 0) choice?.original else choice?.alternative
                        var transaction: BranchTransaction? = null
                        val capture: ((BranchTransaction) -> Unit)? = if (choice != null || allocation.captureBranchTransactions) {
                            { captured -> transaction = captured }
                        } else null
                        val result = runner.advance(child, request.turns, deadline, metrics, submission, firstTransaction = capture)
                        if (capture != null) transactions += transaction
                        if (ordinal == 0) paused.trajectory = result
                        else {
                            paused.additional += SampledBranch(result, BranchLineage(ordinal, suffixSeed))
                            extraFutures++
                            sharedPrefixSubmissions += paused.game.submissions
                        }
                    }
                    if (transactions.isNotEmpty()) comparisons += DecisionComparison(index, choice?.family ?: "turn-boundary",
                        paused.game.submissions, transactions)
                }
            }
        }
        group.forEach { (index, paused) ->
            val primary = if (allocation.suffixSeed != null && paused.evidence?.continued == true &&
                (allocation.decisionSeed == null || paused.decisionFamily != null)) BranchLineage(0, null) else null
            record(index, paused.game.start, paused.trajectory, paused.evidence, primary, paused.decisionFamily)
            paused.additional.forEach {
                record(index, paused.game.start, it.trajectory, paused.evidence, it.lineage, paused.decisionFamily)
            }
        }
    }
    return GameplayReport(
        (when {
            request.variant.extended -> "native-offer-then-completion/extended-v1"
            request.variant.combat -> "native-offer-then-completion/combat-split-v1"
            else -> "native-offer-then-completion/v1"
        }) + if (request.preference == SamplingPreference.UNFRAMED) "" else "/${request.preference.name}",
        revision, EngineBuild.revision, request,
        definitions.map(::physicalDefinition),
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
        ) else null,
        allocation?.let { AllocationReceipt(peakRetained, eligible, selectedCount, continuedCount, bookkeepingNs) }, replayNs,
        if (allocation?.suffixSeed == null) null else BranchReceipt(extraFutures, sharedPrefixSubmissions, forkNs),
        if (allocation?.decisionSeed == null && allocation?.captureBranchTransactions != true) null else
            DecisionReceipt(probedWindows, validations, metrics.probeNs, comparisons),
        if (request.preference == SamplingPreference.UNFRAMED) null else PreferenceReceipt(metrics.preferenceEligible,
            metrics.preferenceChanges, metrics.preferenceUnsupported, metrics.preferenceNs),
        if (request.commanders.isEmpty()) null else CommanderReceipt(metrics.commandCasts, metrics.commanderZoneChanges,
            metrics.splitAttacks)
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
