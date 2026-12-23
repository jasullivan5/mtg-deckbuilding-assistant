package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val judithRootJson = Json(labNativeJson) { encodeDefaults = false }

@Serializable
private data class JudithBranchResult(val label: String, val suffix: Long?, val actions: List<GameAction>,
    val firstRejection: String?, val stop: String, val failure: String?, val life: List<Int>, val digest: String,
    val sacrifices: Int, val deaths: Int, val objectives: Map<EvaluationObjective, ObjectiveObservation>,
    val relevantEvents: List<GameEvent>)

@Serializable
private data class JudithRootResult(val kind: String, val condition: EvaluationPressure, val seed: Long,
    val policy: Long, val prefix: Int, val turn: Int, val digest: String, val option: GameAction,
    val quotedPaymentsBefore: Int, val quotedPaymentsAfter: Int, val suffixOfferWindows: Map<String, Int>,
    val attempts: Int, val elapsedNs: Long, val replayNs: Long, val paths: List<JudithBranchResult>)

internal fun examineJudithRoot(kind: String, root: GameplayCheckpoint, option: GameAction, runner: NativeGameplay,
    request: GameplayRequest, pressure: EvaluationPressure, seed: Long, policy: Long,
    matches: Map<EvaluationObjective, Set<String>>) {
    val mark = System.nanoTime()
    val start = root.start
    val (focal, opponent) = start.players
    val prefix = root.submissions
    val digest = stateDigest(root.state)
    val local = LocalNative(runner, start, 12)
    val origin = LocalPath(root.state)
    val immediate = local.settle(local.submit(origin, option))
    fun payments(state: GameState) = if (state.priorityPlayerId != focal) emptyList() else
        judithPayments(state, local.offers(state), focal)
    val before = payments(root.state)
    val after = payments(immediate.state)
    val available = after.filter { it.action is ActivateAbility }
    val existing = root.state.controlledBattlefield(focal).toSet()
    val second = (available.firstOrNull { it.payer in existing } ?: available.firstOrNull())
        ?.let { local.settle(local.submit(immediate, it.action)) }

    val replay = mutableListOf<Pair<Long?, Trajectory>>()
    fun evidence(label: String, suffix: Long?, path: Trajectory, attribution: EvaluationAttribution): JudithBranchResult {
        replay += suffix to path
        val rows = path.steps.drop(prefix)
        val relevant = if (suffix != null) emptyList() else rows.flatMap { it.events }.filter {
            it is SpellCastEvent || it is ResolvedEvent || it is AbilityActivatedEvent ||
                it is AbilityResolvedEvent || it is AbilityTriggeredEvent || it is DamageDealtEvent ||
                it is ZoneChangeEvent || it is PermanentsSacrificedEvent || it is LifeChangedEvent
        }
        return JudithBranchResult(label, suffix, rows.mapNotNull(StepRecord::submission),
            rows.firstNotNullOfOrNull { (it.outcome as? Outcome.Rejected)?.reason?.message },
            path.stop, path.failure, start.players.map(path.state::life), stateDigest(path.state),
            attribution.ownSacrifices, attribution.confirmedCreatureDeaths, attribution.result(), relevant)
    }
    fun localEvidence(label: String, path: LocalPath): JudithBranchResult {
        val attribution = EvaluationAttribution(focal, opponent, matches)
        var state = root.state
        for ((i, row) in path.rows.withIndex()) {
            val result = runner.execute(state, checkNotNull(row.submission))
            attribution.observe(prefix + i + 1, row, state, result.state)
            state = result.state
        }
        stateDigest(state) shouldBe stateDigest(path.state)
        val stop = when {
            path.rejected -> "REJECTED"
            state.pendingDecision != null -> "PENDING"
            state.stack.isNotEmpty() -> "STACK_OPEN"
            else -> "ISOLATED"
        }
        return evidence(label, null, Trajectory(stop, path.state, root.records + path.rows, root.first, null, 0.0, null, null),
            attribution)
    }

    val metrics = GameplayMetrics()
    val windows = linkedMapOf<String, Int>()
    val paths = buildList {
        add(localEvidence("establish or substitute", immediate))
        if (second != null) add(localEvidence("establish then pay", second))
        for (suffix in listOf(1473000L, 1473001L)) {
            for ((label, action) in listOf("choice" to option, "pass" to PassPriority(focal), "ordinary" to null)) {
                val fork = root.fork(suffix)
                val observer = EvaluationAttribution(focal, opponent, matches)
                val path = runner.advance(fork, request.turns, Long.MAX_VALUE, metrics, firstSubmission = action,
                    checkpointAfterSubmissions = prefix + 42, observeTransaction = { row, previous, state ->
                        observer.observe(fork.submissions, row, previous, state)
                    }, observeOffers = { state, offers ->
                        if (state.priorityPlayerId == focal && judithPayments(state, offers, focal).isNotEmpty())
                            windows.count(label)
                    })
                add(evidence(label, suffix, path, observer))
            }
        }
    }
    val elapsed = System.nanoTime() - mark
    val replayMark = System.nanoTime()
    replay.forEachIndexed { i, (suffix, path) ->
        runner.trace(start, path, i, seed, policy, prefix, BranchLineage(i, suffix)).replayed shouldBe true
    }
    stateDigest(root.state) shouldBe digest
    println("JUDITH_ROOT " + judithRootJson.encodeToString(JudithRootResult(kind, pressure, seed, policy, prefix,
        root.state.turnNumber, digest, option, before.size, after.size, windows,
        local.submissions + metrics.submitted + immediate.rows.size + (second?.rows?.size ?: 0),
        elapsed, System.nanoTime() - replayMark, paths)))
}
