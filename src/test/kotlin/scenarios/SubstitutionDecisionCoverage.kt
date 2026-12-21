package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.components.battlefield.TappedComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

private const val immediateDepth = 8
private const val extraDepth = 6
private const val targetCap = 16
private const val castCap = 4
private val receiptJson = Json(labNativeJson) { encodeDefaults = false }

@Serializable
private data class SubstitutionPathEvidence(
    val arm: String, val suffixSeed: Long?, val immediate: Int?,
    val actions: List<GameAction>, val stop: String, val failure: String?, val digest: String,
    val retainedAtImmediate: Boolean?, val untappedLandsAtImmediate: List<EntityId>?, val retainedAtEnd: Boolean, val life: List<Int>,
    val facts: List<SubstitutionTransactionFacts>
)

@Serializable
private data class SubstitutionTransactionFacts(val at: Int, val events: List<GameEvent>)

@Serializable
private data class MethodEvidence(val attempts: Int, val initialAttempts: Int, val offerWindows: Int,
    val enumerationNs: Long, val nanos: Long,
    val paths: List<SubstitutionPathEvidence>)

@Serializable
private data class SubstitutionCoverage(
    val candidate: String, val dose: TokenDose, val seed: Long, val context: String,
    val prefix: Int, val turn: Int, val step: Step, val token: EntityId, val toughness: Int?,
    val pressureSpell: EntityId?, val players: List<EntityId>, val digest: String, val targetChoices: Int,
    val castChoices: Int, val local: MethodEvidence, val completions: MethodEvidence, val ordinary: MethodEvidence,
    val replayNs: Long
)

private data class MeasuredPath(val arm: String, val suffix: Long?, val immediate: LocalPath?, val full: Trajectory)

internal fun compareSubstitutionDecisions(candidate: String, dose: TokenDose, seed: Long, context: String,
    root: GameplayCheckpoint, token: EntityId, runner: NativeGameplay, request: GameplayRequest) {
    val start = root.start
    val prefix = root.submissions
    val digest = stateDigest(root.state)
    val objectRef = checkNotNull(root.state.objectRef(token))
    val pressure = dose.parked(start)
    val local = LocalNative(runner, start, immediateDepth)
    val origin = LocalPath(root.state)
    val selectionSeed = 810000L + seed
    val sweepStarted = System.nanoTime()
    val offers = local.offers(root.state)
    val outlet = bombardmentChoices(root.state, offers, token)
    val pass = offers.mapNotNull { it.action as? PassPriority }.single()
    val mana = resourceMana(offers, token)
    val manaPath = mana?.let { local.submit(origin, it) }
    val before = plainCasts(root.state, offers)
    val after = if (manaPath != null && !manaPath.rejected && root.state.stack.isEmpty())
        plainCasts(manaPath.state, local.offers(manaPath.state)) else emptyList()
    val castProbes = if (root.state.stack.isEmpty()) (before + after).distinctBy {
        root.state.cardName(it.cardId)
    } else emptyList()
    val opponent = ChosenTarget.Player(start.players.last())
    val extendedOutlet = outlet.firstOrNull { opponent in it.targets } ?: outlet.firstOrNull()
    val metrics = GameplayMetrics()

    fun extend(arm: String, immediate: LocalPath, seedOffset: Long?, ledger: GameplayMetrics): MeasuredPath {
        val steps = root.records + immediate.rows
        val stop = when {
            immediate.rejected -> "REJECTED"
            immediate.state.gameOver -> "TERMINAL"
            immediate.state.pendingDecision != null -> "PENDING"
            immediate.state.stack.isNotEmpty() -> "STACK_OPEN"
            else -> "LOCAL_BOUNDARY"
        }
        val suffix = seedOffset?.let { selectionSeed + it }
        if (suffix == null || stop != "LOCAL_BOUNDARY") return MeasuredPath(arm, null, immediate,
            Trajectory(stop, immediate.state, steps, root.first,
                (immediate.rows.lastOrNull()?.outcome as? Outcome.Rejected)?.reason?.toString(), 0.0, null, null))
        val fork = root.fork(suffix)
        fork.state = immediate.state
        fork.submissions += immediate.rows.size
        fork.records.addAll(immediate.rows)
        fork.deferredOffers.clear()
        val limit = minOf(fork.submissions + extraDepth, prefix + immediateDepth + extraDepth, request.actions - 1)
        val full = runner.advance(fork, request.turns, Long.MAX_VALUE, ledger, checkpointAfterSubmissions = limit)
        return MeasuredPath(arm, suffix, immediate, full)
    }

    val systematic = buildList {
        add(extend("pass", local.settle(local.submit(origin, pass)), 0, metrics))
        // Preserve the prospectively selected player-target continuation even if the target list is capped.
        val actions = (listOfNotNull(extendedOutlet) + outlet).distinct().take(targetCap)
        for (action in actions) {
            add(extend("outlet", local.settle(local.submit(origin, action)),
                if (action == extendedOutlet) 0 else null, metrics))
        }
        if (manaPath != null) {
            add(extend("mana", local.settle(manaPath), 0, metrics))
        }
        for ((index, cast) in castProbes.take(castCap).withIndex()) {
            add(extend("direct-cast", local.settle(local.submit(origin, cast)), index + 1L, metrics))
            if (manaPath != null && !manaPath.rejected) {
                add(extend("mana-cast", local.settle(local.submit(manaPath, cast)), index + 1L, metrics))
            }
        }
    }
    val budget = local.submissions + metrics.submitted
    val sweepNs = System.nanoTime() - sweepStarted

    fun sample(focused: Boolean): Triple<List<MeasuredPath>, GameplayMetrics, Long> {
        val started = System.nanoTime()
        val random = Random(selectionSeed)
        val ledger = GameplayMetrics()
        val casts = plainCasts(root.state, offers.filter { it.affordable })
        val families = listOf(listOf(pass), listOfNotNull(mana), outlet, casts)
            .filter { it.isNotEmpty() }.shuffled(random)
        val paths = buildList {
            while (ledger.submitted < budget) {
                val suffix = selectionSeed + 100 + size
                val trial = root.fork(suffix)
                val limit = minOf(immediateDepth + extraDepth, budget - ledger.submitted, request.actions - prefix - 1)
                val family = if (focused) families[size % families.size] else emptyList()
                val beforeAttempt = ledger.submitted
                val trajectory = runner.advance(trial, request.turns, Long.MAX_VALUE, ledger,
                    firstSubmission = family.takeIf { it.isNotEmpty() }?.pick(random),
                    checkpointAfterSubmissions = prefix + limit)
                check(ledger.submitted > beforeAttempt) { "No native submission from captured priority root" }
                add(MeasuredPath(if (focused) "completion-sample" else "ordinary", suffix, null, trajectory))
            }
        }
        return Triple(paths, ledger, System.nanoTime() - started)
    }

    val (completions, completionMetrics, completionNs) = sample(focused = true)
    val (ordinary, ordinaryMetrics, ordinaryNs) = sample(focused = false)
    val replayStarted = System.nanoTime()
    for ((index, path) in (systematic + completions + ordinary).withIndex()) {
        check(path.full.steps.take(prefix) == root.records)
        runner.trace(start, path.full, index, seed, seed + 10_000, prefix, BranchLineage(index, path.suffix))
    }
    check(stateDigest(root.state) == digest)
    val replayNs = System.nanoTime() - replayStarted

    fun evidence(path: MeasuredPath): SubstitutionPathEvidence {
        val rows = path.full.steps.drop(prefix)
        val facts = rows.mapIndexedNotNull { index, row ->
            val events = row.events.filter { event ->
                when (event) {
                    is DamageDealtEvent, is LifeChangedEvent, is ZoneChangeEvent, is ManaAddedEvent,
                    is SpellCastEvent, is ResolvedEvent, is AbilityResolvedEvent, is AbilityFizzledEvent,
                    is SpellFizzledEvent, is SpellCounteredEvent, is AbilityActivatedEvent, is AbilityTriggeredEvent,
                    is PermanentsSacrificedEvent, is PlayerLostEvent -> true
                    is TappedEvent -> row.submission is CastSpell && event.entityName in listOf("Swamp", "Mountain")
                    else -> false
                }
            }
            events.takeIf { it.isNotEmpty() }?.let { SubstitutionTransactionFacts(index + 1, it) }
        }
        val untappedLands = path.immediate?.state?.let { state ->
            state.controlledBattlefield(start.players.first()).filter { id ->
                state.cardName(id) in listOf("Swamp", "Mountain") && state.getEntity(id)?.has<TappedComponent>() == false
            }
        }
        return SubstitutionPathEvidence(path.arm, path.suffix, path.immediate?.rows?.size,
            rows.mapNotNull(StepRecord::submission), path.full.stop, path.full.failure, stateDigest(path.full.state),
            path.immediate?.state?.isCurrentObject(objectRef), untappedLands, path.full.state.isCurrentObject(objectRef),
            start.players.map(path.full.state::life), facts)
    }

    fun method(paths: List<MeasuredPath>, ledger: GameplayMetrics, ns: Long, initialAttempts: Int = 0,
        additionalWindows: Int = 0, additionalEnumerationNs: Long = 0) = MethodEvidence(ledger.submitted + initialAttempts,
        initialAttempts, additionalWindows + ledger.offerCounts.values.sum(), additionalEnumerationNs + ledger.enumerationNs,
        ns, paths.map(::evidence))

    println("SUB_ROOT " + receiptJson.encodeToString(SubstitutionCoverage(candidate, dose, seed, context, prefix,
        root.state.turnNumber, root.state.step, token, root.state.projectedState.getToughness(token), pressure, start.players,
        digest, outlet.size, castProbes.size, method(systematic, metrics, sweepNs, local.submissions, local.enumerations,
            local.enumerationNs), method(completions, completionMetrics, completionNs), method(ordinary, ordinaryMetrics,
            ordinaryNs), replayNs)))
}
