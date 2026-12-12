package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.LifeTotalComponent
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.Deck
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.explorer.labNativeJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.security.MessageDigest
import kotlin.math.ln
import kotlin.random.Random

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
    val prepared: Boolean = false
) {
    init {
        require(decks.size == 2 && decks.all { it.size in 7..100 }) { "Supply two ordered lists of 7–100 native card names." }
        require(samples in 1..10_000 && turns in 1..40 && actions in 1..3_000 &&
            seconds in 1..300 && traces in 0..16) { "A gameplay budget is outside its supported range." }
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
    val events: List<GameEvent>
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
    val replayed: Boolean
)

internal class GameplayMetrics {
    var enumerationNs = 0L
    var decisionNs = 0L
    var processNs = 0L
    var decisionSubmitNs = 0L
    var decisions = 0
    var submitted = 0
    var accepted = 0
    var passOnly = 0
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

    fun record(events: List<GameEvent>) {
        for (event in events) {
            this.events.count(event.kind())
            when (event) {
                is SpellCastEvent -> castCards.count(event.cardName)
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
    val pathCandidateLog10: Double
)

internal class NativeGameplay(private val services: EngineServices, private val request: GameplayRequest) {
    private val processor = ActionProcessor(services, computeUndo = false)
    private val enumerator = services.legalActionEnumerator
    private val initializer = GameInitializer(services.cardRegistry)

    fun start(seed: Long): Start {
        val players = request.decks.mapIndexed { index, cards ->
            PlayerConfig("Seat ${index + 1}", Deck(cards), if (request.prepared && index == 1) 3 else 20)
        }
        val init = initializer.initializeGame(GameConfig(
            players, startingHandSize = if (request.prepared) 0 else 7, skipMulligans = true,
            startingPlayerIndex = if (request.prepared) 0 else null, seed = seed
        ))
        val begun = processor.beginGame(init.state, init.events)
        check(begun.error == null) { begun.error.orEmpty() }
        if (!request.prepared) return Start(begun.state, begun.events, init.playerIds)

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

    fun explore(start: Start, policySeed: Long, deadline: Long, metrics: GameplayMetrics, retain: Boolean): Trajectory {
        val random = Random(policySeed)
        var state = start.state
        val stopAtTurn = state.turnNumber + request.turns
        var first: GameAction? = null
        var growth = 0.0
        val records = mutableListOf<StepRecord>()
        fun finish(stop: String, reason: String? = null) = Trajectory(stop, state, records, first, reason, growth / ln(10.0))
        metrics.record(start.events)
        repeat(request.actions) {
            if (state.gameOver) return finish("TERMINAL")
            if (System.nanoTime() >= deadline) return finish("TIME_LIMIT")
            if (state.turnNumber >= stopAtTurn && state.pendingDecision == null) return finish("TURN_LIMIT")
            val decision = state.pendingDecision
            val label: String
            val proposal: Proposal
            var offers: Int? = null
            var affordable: Int? = null
            if (decision != null) {
                val mark = System.nanoTime()
                proposal = NativeSampling.decision(decision, random)
                metrics.decisionNs += System.nanoTime() - mark
                metrics.decisions++
                label = decision.kind()
                metrics.decisionKinds.count(label)
            } else {
                val player = state.priorityPlayerId ?: return finish("NO_PRIORITY")
                val mark = System.nanoTime()
                val listed = enumerator.enumerate(state, player)
                metrics.enumerationNs += System.nanoTime() - mark
                val candidates = listed.filter { it.affordable }
                offers = listed.size
                affordable = candidates.size
                metrics.offerCounts.count(offers)
                metrics.affordableCounts.count(affordable)
                if (candidates.isEmpty()) return finish("NO_AFFORDABLE_OFFER")
                if (candidates.singleOrNull()?.action is PassPriority) metrics.passOnly++
                val offer = candidates.pick(random)
                label = offer.description
                proposal = NativeSampling.action(state, offer, random)
                growth += ln(affordable.toDouble())
            }
            growth += proposal.logChoices
            metrics.maxCandidateLog10 = maxOf(metrics.maxCandidateLog10, proposal.logChoices / ln(10.0))
            val action = proposal.action
            if (action == null) {
                if (retain) records += StepRecord(state.turnNumber, state.step, label, offers, affordable, 0.0, null, null, emptyList())
                return finish(if (decision == null) "UNSUPPORTED_OFFER" else "UNSUPPORTED_DECISION", label)
            }
            if (first == null) first = action
            metrics.actionKinds.count(action.kind())
            val mark = System.nanoTime()
            val result = execute(state, action)
            val transactionNs = System.nanoTime() - mark
            metrics.processNs += transactionNs
            if (decision != null) metrics.decisionSubmitNs += transactionNs
            metrics.submitted++
            if (result.outcome !is Outcome.Rejected) metrics.accepted++
            metrics.record(result.events)
            if (retain) records += StepRecord(state.turnNumber, state.step, label, offers, affordable,
                proposal.logChoices, action, result.outcome, result.events)
            state = result.state
            if (result.outcome is Outcome.Rejected) return finish("REJECTED", "${result.outcome.kind()}: ${result.error}")
        }
        return finish(when {
            state.gameOver -> "TERMINAL"
            state.turnNumber >= stopAtTurn && state.pendingDecision == null -> "TURN_LIMIT"
            else -> "ACTION_LIMIT"
        })
    }

    fun trace(start: Start, trajectory: Trajectory, sample: Int, engineSeed: Long, policySeed: Long): Trace {
        val fresh = this.start(engineSeed)
        check(stateDigest(fresh.state) == stateDigest(start.state) && fresh.events == start.events) {
            "Initialization diverged for sample $sample"
        }
        var state = fresh.state
        for (record in trajectory.steps) {
            val action = record.submission ?: break
            val result = execute(state, action)
            check(result.outcome == record.outcome && result.events == record.events) {
                "Native submission replay diverged for sample $sample at ${record.turn}/${record.step}: $action"
            }
            state = result.state
        }
        val expected = stateDigest(trajectory.state)
        check(stateDigest(state) == expected) { "Native replay produced a different checkpoint for sample $sample" }
        return Trace(sample, engineSeed, policySeed, labNativeJson.encodeToJsonElement(GameState.serializer(), start.state),
            start.events, trajectory.steps, expected, trajectory.stop, true)
    }
}

internal fun stateDigest(state: GameState): String =
    MessageDigest.getInstance("SHA-256").digest(labNativeJson.encodeToString(GameState.serializer(), state).toByteArray())
        .joinToString("") { "%02x".format(it) }

internal fun GameState.cardName(id: EntityId): String = getEntity(id)?.get<CardComponent>()?.name ?: id.value
internal fun GameState.life(id: EntityId): Int = requireNotNull(getEntity(id)?.get<LifeTotalComponent>()).life
internal fun Any.kind(): String = javaClass.simpleName
internal fun <T> MutableMap<T, Int>.count(key: T) { merge(key, 1, Int::plus) }
