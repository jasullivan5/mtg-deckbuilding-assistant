package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlin.random.Random
import kotlin.system.measureNanoTime

@Serializable
private data class DiscoveryCell(
    val configuration: String, val engineBase: Long, val policyBase: Long, val allocationSeed: Long, val games: Int,
    val gamesWithOffers: Map<CommitmentTiming, Int>, val gamesWithoutOffers: Int,
    val offerWindows: Map<CommitmentTiming, Int>, val distinctOffers: Map<CommitmentTiming, Int>,
    val firstOfferSubmissions: Map<CommitmentTiming, Int>, val naturallyTaken: Map<CommitmentTiming, Int>,
    val naturalLethalHits: Int, val nativeSubmissions: Int, val stops: Map<String, Int>,
    val validateCalls: Int, val validateFailures: Int, val completionExclusions: Int,
    val livePendingWindows: Int, val livePendingWithAffordableDamage: Int,
    val initNs: Long, val discoveryNs: Long, val probeNs: Long, val captureNs: Long, val freshNs: Long
)

@Serializable
private data class StudyPair(
    val configuration: String, val engineSeed: Long, val policySeed: Long, val suffixSeed: Long,
    val timing: CommitmentTiming, val target: ObjectRef, val targetName: String, val pending: List<EntityId>,
    val prefix: Int, val turn: Int, val step: String, val rootDigest: String, val original: GameAction,
    val alternatives: List<StudyArm>
)

@Serializable
private data class StudyArm(
    val action: GameAction, val isolatedSubmissions: Int, val isolatedNs: Long, val isolatedEvents: List<String>,
    val leftBattlefieldIsolated: Boolean, val isolatedPending: String?,
    val forkNs: Long, val suffixSubmissions: Int, val suffixNs: Long,
    val stop: String, val failure: String?, val finalLife: List<Int>, val finalDigest: String, val followingDisruption: String,
    val castOffset: Int?, val suffixEvents: List<String>, val replayNs: Long, val fullReplayBytes: Int
)

class ProspectiveInterventionTest : FunSpec({
    val catalog by lazy { Catalog() }
    test("live native disruption opportunities yield isolated branches without altering the reference") {
        val observedTimings = mutableSetOf<CommitmentTiming>()
        for (configuration in listOf("Both", "Neither")) {
            val request = interventionPopulation(configuration)
            val registry = CardRegistry().apply {
                register(request.decks.flatten().distinct().map { catalog.registry.requireCard(it) })
            }
            val native = NativeGameplay(EngineServices(registry), request)
            val bases = if (configuration == "Both") listOf(141000L, 142000L, 143000L) else listOf(141000L, 142000L)
            for (engineBase in bases) {
                val followUp = engineBase == 143000L
                val startsPerCell = if (followUp) 24 else 12
                val policyBase = engineBase + 10000
                val allocationSeed = engineBase + 20000
                val allocation = Random(allocationSeed)
                val discovered = GameplayMetrics()
                val reference = GameplayMetrics()
                val budgetedStages = if (followUp) setOf(CommitmentTiming.PENDING)
                    else setOf(CommitmentTiming.BEFORE_FIRST, CommitmentTiming.PENDING)
                val selected = mutableSetOf<CommitmentTiming>()
                val gamesWithOffers = mutableMapOf<CommitmentTiming, Int>()
                val firstOfferSubmissions = mutableMapOf<CommitmentTiming, Int>()
                val offeredWindows = mutableMapOf<CommitmentTiming, Int>()
                val distinctOffers = mutableMapOf<CommitmentTiming, Int>()
                val naturallyTaken = mutableMapOf<CommitmentTiming, Int>()
                val stops = sortedMapOf<String, Int>()
                var gamesWithoutOffers = 0
                var naturalLethalHits = 0
                var validateCalls = 0
                var validateFailures = 0
                var completionExclusions = 0
                var livePendingWindows = 0
                var livePendingWithAffordableDamage = 0
                var captureNs = 0L
                var initNs = 0L
                var discoveryNs = 0L
                var freshNs = 0L
                repeat(startsPerCell) { index ->
                    val engineSeed = engineBase + index
                    val policySeed = policyBase + index
                    lateinit var start: Start
                    initNs += measureNanoTime { start = native.start(engineSeed) }
                    val probe = ProspectiveInterventionProbe(registry, start.players.last(), allocation, budgetedStages - selected)
                    val parent = native.checkpoint(start, policySeed, discovered, true)
                    lateinit var result: Trajectory
                    lateinit var fresh: Trajectory
                    fun discover(): Long = measureNanoTime {
                        result = native.advance(parent, request.turns, System.nanoTime() + 10_000_000_000L,
                            discovered, interventionProbe = probe)
                    }
                    fun ordinary(): Long = measureNanoTime {
                        fresh = native.explore(start, policySeed, System.nanoTime() + 10_000_000_000L, reference, true)
                    }
                    if (index % 2 == 0) {
                        discoveryNs += discover()
                        freshNs += ordinary()
                    } else {
                        freshNs += ordinary()
                        discoveryNs += discover()
                    }
                    result.steps shouldBe fresh.steps
                    result.stop shouldBe fresh.stop
                    check(result.stop in listOf("TURN_LIMIT", "TERMINAL", "ACTION_LIMIT", "UNSUPPORTED_OFFER", "UNSUPPORTED_DECISION"))
                    stateDigest(result.state) shouldBe stateDigest(fresh.state)
                    parent.random.nextLong() shouldBe fresh.policyMarker
                    stops.count(result.stop)
                    if (probe.offeredAt.isEmpty()) gamesWithoutOffers++
                    val priorSubmissions = discovered.submitted - parent.submissions
                    for ((timing, windows) in probe.offeredWindows) {
                        offeredWindows.merge(timing, windows, Int::plus)
                        gamesWithOffers.count(timing)
                        firstOfferSubmissions.putIfAbsent(timing, priorSubmissions +
                            probe.offeredAt.entries.first { (_, offers) -> offers.any { it.timing == timing } }.key)
                    }
                    for (offer in probe.distinct) distinctOffers.count(offer.timing)
                    validateCalls += probe.validationCalls
                    validateFailures += probe.validationFailures
                    completionExclusions += probe.completionExclusions
                    livePendingWindows += probe.livePendingWindows
                    livePendingWithAffordableDamage += probe.livePendingWithAffordableDamage
                    captureNs += probe.captureNs
                    val matchActions = probe.offeredAt.mapNotNull { (ordinal, offers) ->
                        val cast = fresh.steps.getOrNull(ordinal)?.submission as? CastSpell ?: return@mapNotNull null
                        offers.firstOrNull { it.cast.cardId == cast.cardId && it.cast.targets == cast.targets }
                    }
                    val lethalHits = fresh.steps.flatMap { it.events }.count { event ->
                        event is ZoneChangeEvent && event.fromZone == Zone.BATTLEFIELD && event.toZone == Zone.GRAVEYARD &&
                            matchActions.any { selected ->
                                event.oldObject == selected.target && event.lastKnown?.damageSources.orEmpty().any {
                                    it.sourceId == selected.cast.cardId
                                }
                            }
                    }
                    naturalLethalHits += lethalHits
                    matchActions.forEach { naturallyTaken.count(it.timing) }
                    for (checkpoint in probe.selected) {
                        selected.add(checkpoint.offer.timing) shouldBe true
                        observedTimings.add(checkpoint.offer.timing)
                        val pair = investigate(native, request, checkpoint, fresh, configuration, engineSeed, policySeed)
                        println("MODEL_C_PROSPECTIVE_PAIR " + labNativeJson.encodeToString(StudyPair.serializer(), pair))
                    }
                }
                discovered.submitted shouldBe reference.submitted
                if (validateFailures == 0) {
                    selected shouldBe budgetedStages.intersect(offeredWindows.keys)
                }
                val cell = DiscoveryCell(configuration, engineBase, policyBase, allocationSeed, startsPerCell,
                    gamesWithOffers, gamesWithoutOffers, offeredWindows, distinctOffers, firstOfferSubmissions, naturallyTaken,
                    naturalLethalHits, discovered.submitted, stops, validateCalls, validateFailures, completionExclusions,
                    livePendingWindows, livePendingWithAffordableDamage, initNs,
                    discoveryNs, discovered.probeNs, captureNs, freshNs)
                println("MODEL_C_PROSPECTIVE_CELL " + labNativeJson.encodeToString(DiscoveryCell.serializer(), cell))
            }
        }
        (CommitmentTiming.BEFORE_FIRST in observedTimings) shouldBe true
    }
})

private fun investigate(
    native: NativeGameplay, request: GameplayRequest, checkpoint: DisruptionCheckpoint, fresh: Trajectory,
    configuration: String, engineSeed: Long, policySeed: Long
): StudyPair {
    val root = checkpoint.game
    val (cast, target, timing, pending) = checkpoint.offer
    val state = root.state
    val digest = stateDigest(state)
    val prefix = root.submissions
    val records = fresh.steps.take(prefix)
    root.records shouldBe records
    val focus = setOf(target.entityId, cast.cardId)
    val deadline = System.nanoTime() + 10_000_000_000L
    val alternatives = listOf(checkpoint.pass, cast).mapIndexed { arm, action ->
        lateinit var isolated: List<ExecutionResult>
        val isolatedNs = measureNanoTime { isolated = resolveIntervention(native, state, action, stopOnDecision = true) }
        val isolatedEvents = isolated.flatMap { it.events }
        val left = isolatedEvents.filterIsInstance<ZoneChangeEvent>().any { it.oldObject == target }
        val damage = isolatedEvents.filterIsInstance<DamageDealtEvent>().any {
            it.sourceId == cast.cardId && it.targetId == target.entityId
        }
        if (arm == 1) {
            damage shouldBe true
            isolated.first().state.stack.containsAll(pending) shouldBe true
        }
        val metrics = GameplayMetrics()
        lateinit var fork: GameplayCheckpoint
        val forkNs = measureNanoTime { fork = root.fork() }
        lateinit var suffix: Trajectory
        val suffixNs = measureNanoTime { suffix = native.advance(fork, request.turns, deadline, metrics, action) }
        suffix.steps.take(prefix) shouldBe records
        suffix.steps[prefix].events shouldBe isolated.first().events
        fork.submissions - prefix shouldBe metrics.submitted
        check(suffix.stop in listOf("TURN_LIMIT", "TERMINAL", "ACTION_LIMIT", "UNSUPPORTED_OFFER", "UNSUPPORTED_DECISION"))
        val future = suffix.steps.drop(prefix)
        val laterCastOffset = future.indexOfFirst { row ->
            val submitted = row.submission as? CastSpell
            submitted?.cardId == cast.cardId
        }
        val laterCast = future.getOrNull(laterCastOffset)?.submission as? CastSpell
        val following = when {
            arm == 1 -> "intervened"
            laterCast == null -> "not-spent-in-suffix"
            laterCast.targets != cast.targets -> "redirected"
            future.take(laterCastOffset).any { row ->
                row.events.filterIsInstance<ZoneChangeEvent>().any { it.oldObject == target }
            } -> "same-entity-new-visit"
            else -> "same-target-later"
        }
        var replayBytes = 0
        val replayNs = measureNanoTime {
            val trace = native.trace(root.start, suffix, 0, engineSeed, policySeed, prefix,
                BranchLineage(arm, checkpoint.suffixSeed))
            replayBytes = labNativeJson.encodeToString(Trace.serializer(), trace).encodeToByteArray().size
        }
        stateDigest(root.state) shouldBe digest
        root.records shouldBe records
        root.submissions shouldBe prefix
        StudyArm(action, isolated.size, isolatedNs, interventionEvents(isolatedEvents, focus), left,
            isolated.last().state.pendingDecision?.kind(),
            forkNs, metrics.submitted, suffixNs, suffix.stop, suffix.failure, root.start.players.map(suffix.state::life),
            stateDigest(suffix.state), following, laterCastOffset.takeIf { it >= 0 },
            interventionEvents(future.flatMap { it.events }, focus), replayNs, replayBytes)
    }
    return StudyPair(configuration, engineSeed, policySeed, checkpoint.suffixSeed, timing, target,
        state.cardName(target.entityId), pending, prefix, state.turnNumber, state.step.name, digest,
        checkNotNull(fresh.steps[prefix].submission), alternatives)
}
