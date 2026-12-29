package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.EnumerationMode
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.legalactions.MeaningfulActionFilter
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.LifeTotalComponent
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Format
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.Deck
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.explorer.labNativeJson
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.security.MessageDigest
import kotlin.math.ln
import kotlin.random.Random

@Serializable
internal enum class GameplayVariant(val fastOffers: Boolean, val combat: Boolean, val extended: Boolean = false) {
    REFERENCE(false, false), EFFICIENCY(true, false), COVERAGE(false, true), COMBINED(true, true),
    EXTENDED(true, true, true)
}

@Serializable
internal data class GameplayRequest(
    val decks: List<List<String>>,
    val engineSeed: Long = 1000,
    val policySeed: Long = 2000,
    val samples: Int = 16,
    val turns: Int = 6,
    val actions: Int = 360,
    val seconds: Int = 30,
    val traces: Int = 2,
    val prepared: Boolean = false,
    val variant: GameplayVariant = GameplayVariant.REFERENCE,
    val recordTrajectories: Boolean = false,
    val auditOffers: Boolean = false,
    val allocation: ContinuationAllocation? = null,
    val entryEvidence: EntryEvidenceRequest? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val preference: SamplingPreference = SamplingPreference.UNFRAMED,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val commanders: List<String> = emptyList()
) {
    init {
        require(allocation == null || (!prepared && allocation.shortTurns < turns)) {
            "Continuation requires a deck-origin run and a shorter checkpoint horizon."
        }
        if (commanders.isEmpty()) {
            require(decks.size == 2 && decks.all { it.size in 7..100 }) { "Supply two ordered lists of 7–100 native card names." }
        } else {
            require(!prepared && decks.size in 2..4 && commanders.size == decks.size && decks.all { it.size == 99 }) {
                "Commander research requires two to four seats, one commander per seat and 99 other cards per seat."
            }
        }
        require(samples in 1..10_000 && turns in 1..40 && actions in 1..3_000 &&
            seconds in 1..300 && traces in 0..16) { "A gameplay budget is outside its supported range." }
        require(entryEvidence == null || recordTrajectories) { "Entry evidence requires compact trajectory records." }
    }
}

internal data class Start(val state: GameState, val events: List<GameEvent>, val players: List<EntityId>)

@Serializable
internal data class StepRecord(
    val turn: Int,
    val step: Step,
    val candidate: String,
    val offers: Int?,
    val affordable: Int?,
    val logCompletionCandidates: Double,
    val submission: GameAction?,
    val outcome: Outcome?,
    val events: List<GameEvent>,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val originalProposal: GameAction? = null
)

@Serializable
internal data class BranchLineage(val ordinal: Int, val suffixPolicySeed: Long?)

internal data class NativeReplayWitness(
    val trajectory: Trajectory, val checkpoint: Int, val checkpointDigest: String
)

@Serializable
internal data class Trace(
    val sample: Int,
    val engineSeed: Long,
    val policySeed: Long,
    val opening: JsonElement,
    val openingEvents: List<GameEvent>,
    val steps: List<StepRecord>,
    val finalStateSha256: String,
    val stop: String,
    val replayed: Boolean,
    val checkpointSubmissions: Int? = null,
    val branch: BranchLineage? = null
)

internal class GameplayMetrics(private val commanders: Set<String> = emptySet()) {
    var enumerationNs = 0L
    var decisionNs = 0L
    var processNs = 0L
    var decisionSubmitNs = 0L
    var probeNs = 0L
    var experimentalBoundaryNs = 0L
    var preferenceNs = 0L
    var preferenceEligible = 0
    var preferenceChanges = 0
    var preferenceUnsupported = 0
    var decisions = 0
    var submitted = 0
    var accepted = 0
    var deferredAutoPay = 0
    var passOnly = 0
    var auditedWindows = 0
    var auditedStackWindows = 0
    var nativeAutoPassWindows = 0
    var nativeAutoPassWithAlternatives = 0
    val autoPassAlternatives = sortedMapOf<String, Int>()
    val combatCandidateCounts = sortedMapOf<Int, Int>()
    var maxCandidateLog10 = 0.0
    val offerCounts = sortedMapOf<Int, Int>()
    val affordableCounts = sortedMapOf<Int, Int>()
    val actionKinds = sortedMapOf<String, Int>()
    val events = sortedMapOf<String, Int>()
    val castCards = sortedMapOf<String, Int>()
    val damage = sortedMapOf<String, Int>()
    val decisionKinds = sortedMapOf<String, Int>()
    val stops = sortedMapOf<String, Int>()
    val failureReasons = sortedMapOf<String, Int>()
    val lifePairs = sortedMapOf<String, Int>()
    val horizonLifePairs = sortedMapOf<String, Int>()
    val boardPairs = sortedMapOf<String, Int>()
    val winners = sortedMapOf<String, Int>()
    val openingKeys = mutableSetOf<String>()
    val outcomeKeys = mutableSetOf<String>()
    val commandCasts = sortedMapOf<String, Int>()
    val commanderZoneChanges = sortedMapOf<String, Int>()
    var splitAttacks = 0

    fun record(events: List<GameEvent>, observation: TrajectoryObservation?) {
        for (event in events) {
            this.events.count(event.kind())
            observation?.record(event)
            when (event) {
                is SpellCastEvent -> {
                    castCards.count(event.cardName)
                    if (event.castFromZone == Zone.COMMAND && event.cardName in commanders) {
                        commandCasts.count("${event.cardName}/${event.totalManaSpent}")
                    }
                }
                is ZoneChangeEvent -> if (event.entityName in commanders) {
                    commanderZoneChanges.count("${event.entityName}/${event.fromZone}->${event.toZone}")
                }
                is DamageDealtEvent -> damage.count(
                    "${event.sourceName}:${event.amount}:${if (event.targetIsPlayer) "player" else "permanent"}"
                )
                else -> Unit
            }
        }
    }
}

internal data class Trajectory(
    val stop: String,
    val state: GameState,
    val steps: List<StepRecord>,
    val firstAction: GameAction?,
    val failure: String?,
    val pathCandidateLog10: Double,
    val observation: TrajectoryObservation?,
    val policyMarker: Long?
)

internal class TrajectoryObservation(private val entryRequest: EntryEvidenceRequest? = null) {
    val spells = sortedMapOf<String, Int>()
    val damageSources = sortedMapOf<String, Int>()
    var events = 0
        private set
    var submissions = 0
    val entryEvidence: List<EntryEvidence>? get() = entries
    private val entries = entryRequest?.let { mutableListOf<EntryEvidence>() }
    var producerOffers = entryRequest?.takeIf { it.includeProducerLifecycle }?.let { ProducerOffers() }
        private set

    fun fork(): TrajectoryObservation = TrajectoryObservation(entryRequest).also {
        it.spells.putAll(spells)
        it.damageSources.putAll(damageSources)
        it.events = events
        it.submissions = submissions
        entries?.let { rows -> checkNotNull(it.entries).addAll(rows) }
        it.producerOffers = producerOffers?.copy()
    }

    fun recordOffers(state: GameState, affordable: List<LegalAction>) {
        producerOffers?.record(state, affordable, checkNotNull(entryRequest), submissions)
    }

    fun recordTransaction(turn: Int, step: Step, stepAfter: Step, action: GameAction, events: List<GameEvent>) {
        entryRequest?.collect(turn, submissions, events, stepAfter, step, action)?.let { checkNotNull(entries).add(it) }
    }

    fun record(event: GameEvent) {
        events++
        when (event) {
            is SpellCastEvent -> spells.count(event.cardName)
            is DamageDealtEvent -> event.sourceName?.let(damageSources::count)
            else -> Unit
        }
    }
}

/** A single-use continuation owns the live policy stream and all accumulated native evidence. */
internal class GameplayCheckpoint(
    val start: Start,
    val random: Random,
    val retain: Boolean,
    val observation: TrajectoryObservation?
) {
    var state = start.state
    var submissions = 0
    var first: GameAction? = null
    var growth = 0.0
    val records = mutableListOf<StepRecord>()
    val deferredOffers = mutableSetOf<LegalAction>()
    var stop: String? = null
    var horizon = 0
    fun fork(suffixSeed: Long? = null): GameplayCheckpoint {
        require(stop == "TURN_LIMIT" || stop == "UNSUPPORTED_DECISION" || stop == "DECISION_CHECKPOINT")
        return copyAt(state, suffixSeed, horizon)
    }

    /** Capture a live priority window before its policy draw and leave the running cursor alone. */
    fun capturePriority(boundary: GameState, suffixSeed: Long, previousHorizon: Int): GameplayCheckpoint {
        require(retain && stop == null)
        return copyAt(boundary, suffixSeed, previousHorizon).also { it.stop = "DECISION_CHECKPOINT" }
    }

    private fun copyAt(boundary: GameState, suffixSeed: Long?, spentHorizon: Int): GameplayCheckpoint {
        val policy = if (suffixSeed == null) (random as BranchPolicyRandom).fork() else BranchPolicyRandom(suffixSeed)
        return GameplayCheckpoint(start, policy, retain, observation?.fork()).also {
            it.state = boundary
            it.submissions = submissions
            it.first = first
            it.growth = growth
            it.horizon = spentHorizon
            it.deferredOffers.addAll(deferredOffers)
            // A pending-choice stop has one diagnostic record with no native submission.
            it.records.addAll(if (stop == "UNSUPPORTED_DECISION") records.dropLast(1) else records)
        }
    }
}

internal class NativeGameplay(
    internal val services: EngineServices,
    private val request: GameplayRequest,
    // Applied on every start, including when replay reconstructs the initial position.
    private val experimentalStart: ((Start) -> Start)? = null,
    private val externalPriority: ((Start, GameState, List<LegalAction>) -> GameAction?)? = null,
    private val expandedCompletions: Boolean = false,
    // Deterministic experimental state change after native acceptance. Reapplied during trace replay.
    private val experimentalBoundary: ((Start, GameState) -> GameState)? = null,
    private val deferFailedAutoPay: Boolean = false,
    private val libraryReorderLimit: Int = 12,
    private val graveyardTargets: Boolean = false,
    private val optionDecisions: Boolean = false,
    private val countedEscape: Boolean = false,
    private val nativeManaColor: Boolean = false,
    private val nativeManaPayment: Boolean = false,
    private val countedSelfZonePayment: Boolean = false,
    private val twoTargetPrompts: Boolean = false,
    private val nativeActionCompletion: Boolean = false
) {
    private val processor = ActionProcessor(services, computeUndo = false)
    private val enumerator = services.legalActionEnumerator
    private val initializer = GameInitializer(services.cardRegistry)

    fun start(seed: Long): Start {
        val players = request.decks.mapIndexed { index, cards ->
            PlayerConfig("Seat ${index + 1}", Deck(cards), if (request.prepared && index == 1) 3 else 20,
                commanderCardNames = listOfNotNull(request.commanders.getOrNull(index)))
        }
        val init = initializer.initializeGame(GameConfig(
            players, startingHandSize = if (request.prepared) 0 else 7, skipMulligans = true,
            startingPlayerIndex = if (request.prepared) 0 else null, seed = seed,
            format = if (request.commanders.isEmpty()) Format.Standard else Format.Commander()
        ))
        val begun = processor.beginGame(init.state, init.events)
        check(begun.error == null) { begun.error.orEmpty() }
        if (!request.prepared) {
            val start = Start(begun.state, begun.events, init.playerIds)
            return experimentalStart?.invoke(start) ?: start
        }

        // Seed real objects from deck slots. The control starts in a main phase with no prior play.
        val player = init.playerIds.first()
        val library = ZoneKey(player, Zone.LIBRARY)
        var state = begun.state.copy(turnNumber = 2, phase = Step.PRECOMBAT_MAIN.phase, step = Step.PRECOMBAT_MAIN)
        for ((name, zone) in listOf("Mountain" to Zone.BATTLEFIELD, "Evolving Wilds" to Zone.BATTLEFIELD,
            "Mogg Fanatic" to Zone.BATTLEFIELD, request.decks.first().first() to Zone.HAND)) {
            val id = state.getZone(library).firstOrNull { state.cardName(it) == name }
            requireNotNull(id) { "Prepared control needs ${name} in seat 1's library." }
            state = state.moveToZone(id, library, ZoneKey(player, zone))
        }
        return Start(state, begun.events, init.playerIds)
    }

    fun rootOffers(start: Start) = enumerator.enumerate(start.state, requireNotNull(start.state.priorityPlayerId))

    fun execute(state: GameState, action: GameAction) = processor.process(state, action).result

    fun combatChoices(state: GameState, decision: CombatResolutionDecision): List<SubmitDecision> =
        combatProposals(decision, request.variant.extended) { processor.validate(state, it) == null }

    private fun audit(state: GameState, player: EntityId, listed: List<LegalAction>, metrics: GameplayMetrics) {
        val otherMode = if (request.variant.fastOffers) EnumerationMode.FULL else EnumerationMode.ACTIONS_ONLY
        val comparison = enumerator.enumerate(state, player, otherMode)
        fun LegalAction.withoutPreviews() = copy(autoTapPreview = null, manaCostByTargetCount = null)
        check(listed.map { it.withoutPreviews() } == comparison.map { it.withoutPreviews() }) {
            "Enumeration parity failed on turn ${state.turnNumber} at ${state.step} for $player"
        }
        metrics.auditedWindows++
        if (state.stack.isNotEmpty()) metrics.auditedStackWindows++
        if (MeaningfulActionFilter.canAutoPassWithoutEnumerating(state, player, services.cardRegistry)) {
            metrics.nativeAutoPassWindows++
            val alternatives = listed.filter { it.affordable && it.action !is PassPriority }
            if (alternatives.isNotEmpty()) metrics.nativeAutoPassWithAlternatives++
            alternatives.forEach { metrics.autoPassAlternatives.count(it.actionType) }
        }
    }

    fun checkpoint(
        start: Start, policySeed: Long, metrics: GameplayMetrics, retain: Boolean,
        branchable: Boolean = request.allocation?.suffixSeed != null
    ): GameplayCheckpoint {
        val observation = if (request.recordTrajectories) TrajectoryObservation(request.entryEvidence) else null
        metrics.record(start.events, observation)
        val random = if (branchable) BranchPolicyRandom(policySeed) else Random(policySeed)
        return GameplayCheckpoint(start, random, retain, observation)
    }

    fun explore(start: Start, policySeed: Long, deadline: Long, metrics: GameplayMetrics, retain: Boolean): Trajectory {
        val game = checkpoint(start, policySeed, metrics, retain)
        val result = advance(game, request.turns, deadline, metrics)
        return result.copy(policyMarker = if (retain) game.random.nextLong() else null)
    }

    /** Both boundaries are cumulative. A submission checkpoint pauses before the next policy draw. */
    fun advance(
        game: GameplayCheckpoint, turns: Int, deadline: Long, metrics: GameplayMetrics,
        firstSubmission: GameAction? = null, probe: DecisionProbe? = null,
        firstTransaction: ((BranchTransaction) -> Unit)? = null,
        checkpointAfterSubmissions: Int? = null,
        interventionProbe: ProspectiveInterventionProbe? = null,
        observeTransaction: ((StepRecord, GameState, GameState) -> Unit)? = null,
        observeOffers: ((GameState, List<LegalAction>) -> Unit)? = null,
        observeDecision: ((GameState, PendingDecision) -> Unit)? = null
    ): Trajectory {
        require(turns in (game.horizon + 1)..request.turns && (game.stop == null || game.stop == "TURN_LIMIT"))
        require(checkpointAfterSubmissions == null || checkpointAfterSubmissions in (game.submissions + 1) until request.actions)
        require(interventionProbe == null || (game.retain && game.submissions == 0))
        val previousHorizon = game.horizon
        game.horizon = turns
        var state = game.state
        val stopAtTurn = game.start.state.turnNumber + turns
        val random = game.random
        val observation = game.observation
        fun finish(stop: String, reason: String? = null): Trajectory {
            game.state = state
            game.stop = stop
            return Trajectory(stop, state, game.records.toList(), game.first, reason, game.growth / ln(10.0), observation, null)
        }
        var explicit = firstSubmission
        var capture = firstTransaction
        while (game.submissions < request.actions) {
            if (state.gameOver) return finish("TERMINAL")
            if (System.nanoTime() >= deadline) return finish("TIME_LIMIT")
            if (state.turnNumber >= stopAtTurn && state.pendingDecision == null) return finish("TURN_LIMIT")
            if (game.submissions == checkpointAfterSubmissions) {
                game.horizon = previousHorizon
                return finish("DECISION_CHECKPOINT")
            }
            val decision = state.pendingDecision
            val label: String
            val proposal: Proposal
            var offers: Int? = null
            var affordable: Int? = null
            var candidates = emptyList<LegalAction>()
            var originalOffer: LegalAction? = null
            var originalProposal: GameAction? = null
            var assignments = emptyList<SubmitDecision>()
            val intervention = explicit
            if (intervention != null) {
                explicit = null
                label = "Explicit native submission"
                proposal = Proposal(intervention)
                if (decision != null) {
                    metrics.decisions++
                    metrics.decisionKinds.count(decision.kind())
                }
            } else if (decision != null) {
                observeDecision?.invoke(state, decision)
                val mark = System.nanoTime()
                proposal = if (request.variant.combat && decision is CombatResolutionDecision) {
                    val choices = combatChoices(state, decision)
                    assignments = choices
                    metrics.combatCandidateCounts.count(choices.size)
                    if (choices.isEmpty()) Proposal(null) else Proposal(choices.pick(random), ln(choices.size.toDouble()))
                } else NativeSampling.decision(decision, random, expandedCompletions, libraryReorderLimit, optionDecisions,
                    nativeManaColor, nativeManaPayment, twoTargetPrompts && state.counterTargetPrompt(decision.playerId) != null,
                    nativeActionCompletion)
                metrics.decisionNs += System.nanoTime() - mark
                metrics.decisions++
                label = decision.kind()
                metrics.decisionKinds.count(label)
            } else {
                val player = state.priorityPlayerId ?: return finish("NO_PRIORITY")
                val mark = System.nanoTime()
                val mode = if (request.variant.fastOffers) EnumerationMode.ACTIONS_ONLY else EnumerationMode.FULL
                val listed = enumerator.enumerate(state, player, mode)
                metrics.enumerationNs += System.nanoTime() - mark
                if (request.auditOffers) audit(state, player, listed, metrics)
                val nativeAffordable = listed.filter { it.affordable }
                if (game.deferredOffers.isEmpty()) {
                    observeOffers?.invoke(state, nativeAffordable)
                    observation?.recordOffers(state, nativeAffordable)
                    metrics.offerCounts.count(listed.size)
                    metrics.affordableCounts.count(nativeAffordable.size)
                    if (nativeAffordable.singleOrNull()?.action is PassPriority) metrics.passOnly++
                    candidates = nativeAffordable
                } else {
                    candidates = nativeAffordable.filterNot { it in game.deferredOffers }
                }
                offers = listed.size
                affordable = candidates.size
                if (candidates.isEmpty()) return finish("NO_AFFORDABLE_OFFER")
                if (interventionProbe != null) {
                    val started = System.nanoTime()
                    interventionProbe.consider(state, player, candidates, game.records, game.submissions,
                        validate = { processor.validate(state, it) == null },
                        capture = { seed -> game.capturePriority(state, seed, previousHorizon) })
                    metrics.probeNs += System.nanoTime() - started
                }
                val external = externalPriority?.invoke(game.start, state, candidates)
                if (external != null) {
                    label = "Controlled external priority"
                    proposal = Proposal(external)
                    candidates = emptyList() // Only focal choices contribute to branching.
                } else {
                    val offer = candidates.pick(random)
                    val sampled = NativeSampling.action(state, offer, random, expandedCompletions, graveyardTargets,
                        countedEscape, nativeManaColor, countedSelfZonePayment, nativeActionCompletion)
                    val preferred = if (request.preference == SamplingPreference.UNFRAMED) null else {
                        val started = System.nanoTime()
                        request.preference.retry(state, offer, sampled, candidates, random, metrics).also {
                            metrics.preferenceNs += System.nanoTime() - started
                        }
                    }
                    originalOffer = preferred?.offer ?: offer
                    label = originalOffer.description
                    proposal = preferred?.proposal ?: sampled
                    if (preferred != null) {
                        originalProposal = sampled.action
                        metrics.preferenceChanges++
                    }
                    game.growth += ln(affordable.toDouble())
                }
            }
            game.growth += proposal.logChoices
            metrics.maxCandidateLog10 = maxOf(metrics.maxCandidateLog10, proposal.logChoices / ln(10.0))
            val action = proposal.action
            if (action == null) {
                if (game.retain) game.records += StepRecord(state.turnNumber, state.step, label, offers, affordable, 0.0, null, null, emptyList())
                return finish(if (decision == null) "UNSUPPORTED_OFFER" else "UNSUPPORTED_DECISION", label)
            }
            if (probe != null && (candidates.isNotEmpty() || assignments.size >= 2)) {
                val mark = System.nanoTime()
                val matched = probe.consider(state, action, originalOffer, candidates, assignments) {
                    processor.validate(state, it) == null
                }
                metrics.probeNs += System.nanoTime() - mark
                if (matched) {
                    game.horizon = previousHorizon
                    return finish("DECISION_CHECKPOINT")
                }
            }
            if (game.first == null) game.first = action
            metrics.actionKinds.count(action.kind())
            if (request.commanders.isNotEmpty() && action is DeclareAttackers && action.attackers.values.toSet().size > 1) {
                metrics.splitAttacks++
            }
            val mark = System.nanoTime()
            val result = execute(state, action)
            val transactionNs = System.nanoTime() - mark
            metrics.processNs += transactionNs
            if (decision != null) metrics.decisionSubmitNs += transactionNs
            game.submissions++
            metrics.submitted++
            if (result.outcome !is Outcome.Rejected) metrics.accepted++
            observation?.let {
                it.submissions++
                it.recordTransaction(state.turnNumber, state.step, result.state.step, action, result.events)
            }
            metrics.record(result.events, observation)
            if (game.retain || capture != null || observeTransaction != null) {
                val row = StepRecord(state.turnNumber, state.step, label, offers, affordable,
                    proposal.logChoices, action, result.outcome, result.events, originalProposal)
                if (game.retain) game.records += row
                capture?.invoke(BranchTransaction(row, game.start.players.map(state::life), game.start.players.map(result.state::life)))
                observeTransaction?.invoke(row, state, result.state)
                capture = null
            }
            val outcome = result.outcome
            if (outcome is Outcome.Rejected) {
                // Native process is atomic on rejection. Sample the remaining offers at this exact
                // boundary, including standalone mana abilities. Never insert a payment action.
                val refusedAutoPay = when (action) {
                    is CastSpell -> action.paymentStrategy == PaymentStrategy.AutoPay &&
                        outcome.reason is Rejection.ExecutionFailed && result.error == "Not enough mana to auto-pay"
                    is ActivateAbility -> nativeManaPayment && action.paymentStrategy == PaymentStrategy.AutoPay &&
                        result.error == "Not enough mana to activate this ability"
                    else -> false
                }
                if (deferFailedAutoPay && result.state === state && result.events.isEmpty() && refusedAutoPay &&
                    originalOffer != null && candidates.any { it != originalOffer }
                ) {
                    game.deferredOffers.add(originalOffer)
                    metrics.deferredAutoPay++
                    continue
                }
                state = result.state
                return finish("REJECTED", "${outcome.kind()}: ${result.error}")
            }
            state = result.state
            game.deferredOffers.clear()
            if (experimentalBoundary != null) {
                val boundaryStarted = System.nanoTime()
                state = experimentalBoundary.invoke(game.start, state)
                metrics.experimentalBoundaryNs += System.nanoTime() - boundaryStarted
            }
        }
        return finish(when {
            state.gameOver -> "TERMINAL"
            state.turnNumber >= stopAtTurn && state.pendingDecision == null -> "TURN_LIMIT"
            else -> "ACTION_LIMIT"
        })
    }

    fun trace(
        start: Start, trajectory: Trajectory, sample: Int, engineSeed: Long, policySeed: Long,
        checkpointSubmissions: Int? = null, branch: BranchLineage? = null
    ): Trace {
        val fresh = replayStart(start, engineSeed)
        var state = fresh.state
        for (record in trajectory.steps) {
            if (record.submission == null) break
            state = replayStep(fresh, state, record)
        }
        val expected = stateDigest(trajectory.state)
        check(stateDigest(state) == expected) { "Native replay produced a different checkpoint for sample $sample" }
        return Trace(sample, engineSeed, policySeed, labNativeJson.encodeToJsonElement(GameState.serializer(), start.state),
            start.events, trajectory.steps, expected, trajectory.stop, true, checkpointSubmissions, branch)
    }

    /** Replay from a fresh initialization, sharing only equal recorded prefixes in this batch. */
    fun verifyReplayBatch(start: Start, engineSeed: Long, witnesses: List<NativeReplayWitness>): Int {
        if (witnesses.isEmpty()) return 0
        data class Path(val records: List<StepRecord>, val checkpoint: Int, val boundary: String, val endpoint: String)
        data class Boundary(val state: GameState, val index: Int, val paths: List<Path>)
        val fresh = replayStart(start, engineSeed)
        val paths = witnesses.map { witness ->
            val records = witness.trajectory.steps.takeWhile { it.submission != null }
            require(witness.checkpoint in 0..records.size)
            Path(records, witness.checkpoint, witness.checkpointDigest, stateDigest(witness.trajectory.state))
        }
        val work = ArrayDeque<Boundary>()
        work.addLast(Boundary(fresh.state, 0, paths))
        var attempted = 0
        while (work.isNotEmpty()) {
            val (state, index, pending) = work.removeLast()
            val checks = pending.flatMap { path ->
                listOfNotNull(path.boundary.takeIf { index == path.checkpoint },
                    path.endpoint.takeIf { index == path.records.size })
            }
            if (checks.isNotEmpty()) {
                val actual = stateDigest(state)
                check(checks.all { actual == it }) { "Native batch replay diverged for seed $engineSeed at submission $index" }
            }
            for ((record, children) in pending.filter { index < it.records.size }.groupBy { it.records[index] }) {
                work.addLast(Boundary(replayStep(fresh, state, record), index + 1, children))
                attempted++
            }
        }
        return attempted
    }

    private fun replayStart(expected: Start, seed: Long): Start = start(seed).also { fresh ->
        check(stateDigest(fresh.state) == stateDigest(expected.state) && fresh.events == expected.events) {
            "Initialization diverged for seed $seed"
        }
    }

    private fun replayStep(start: Start, state: GameState, record: StepRecord): GameState {
        val action = checkNotNull(record.submission)
        val result = execute(state, action)
        check(result.outcome == record.outcome && result.events == record.events) {
            "Native submission replay diverged at ${record.turn}/${record.step}: $action"
        }
        return if (result.outcome is Outcome.Rejected) result.state else
            experimentalBoundary?.invoke(start, result.state) ?: result.state
    }
}

internal fun stateDigest(state: GameState): String =
    MessageDigest.getInstance("SHA-256").digest(labNativeJson.encodeToString(GameState.serializer(), state).toByteArray())
        .joinToString("") { "%02x".format(it) }

internal fun GameState.cardName(id: EntityId): String = getEntity(id)?.get<CardComponent>()?.name ?: id.value
internal fun GameState.life(id: EntityId): Int = requireNotNull(getEntity(id)?.get<LifeTotalComponent>()).life
internal fun Any.kind(): String = javaClass.simpleName
internal fun <T> MutableMap<T, Int>.count(key: T) { merge(key, 1, Int::plus) }
