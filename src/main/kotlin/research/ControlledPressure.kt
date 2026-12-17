package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.model.EntityId
import kotlinx.serialization.Serializable

@Serializable
internal enum class EvaluationPressure {
    UNOPPOSED, COMMANDER_BOLT, COMBAT_REFERENCE, COMBAT_RESISTANCE;

    val stagesDefenders get() = this == COMBAT_REFERENCE || this == COMBAT_RESISTANCE
}

@Serializable
internal data class EvaluationCondition(val pressure: EvaluationPressure, val earliestTurn: Int? = null) {
    init {
        val scheduled = pressure == EvaluationPressure.COMMANDER_BOLT || pressure == EvaluationPressure.COMBAT_RESISTANCE
        require(if (scheduled) earliestTurn != null && earliestTurn in 1..40 else earliestTurn == null) {
            "COMMANDER_BOLT and COMBAT_RESISTANCE require earliestTurn in 1..40. Passive conditions take no release turn."
        }
    }
}

internal fun stagePressureCards(start: Start, placements: List<Pair<String, Zone>>): Start {
    val shell = start.players.last()
    var state = start.state
    for ((name, destination) in placements) {
        val id = (state.getHand(shell) + state.getZone(shell, Zone.LIBRARY)).first { state.cardName(it) == name }
        state = state.moveToZone(id, checkNotNull(state.logicalZone(id)), ZoneKey(shell, destination))
    }
    return start.copy(state = state)
}

internal fun passivePressureAction(offers: List<LegalAction>): GameAction =
    offers.single { it.action is PassPriority || it.action is DeclareAttackers || it.action is DeclareBlockers }.action

internal class CommanderPressure(private val condition: EvaluationCondition, services: EngineServices) {
    private val blockProbe = ActionProcessor(services, computeUndo = false)

    fun stage(start: Start): Start = stagePressureCards(start,
        listOf("Mountain" to Zone.BATTLEFIELD, "Lightning Bolt" to Zone.EXILE) +
            defenderNames.filter { condition.pressure.stagesDefenders }.map { it to Zone.EXILE })

    private fun parked(start: Start, name: String) =
        start.state.getZone(start.players.last(), Zone.EXILE).single { start.state.cardName(it) == name }

    fun bolt(start: Start) = parked(start, "Lightning Bolt")
    fun commander(start: Start) = start.state.getZone(start.players.first(), Zone.COMMAND).single()
    fun defenders(start: Start) = if (condition.pressure.stagesDefenders) defenderNames.map { parked(start, it) } else emptyList()

    fun canRelease(start: Start, state: GameState): Boolean {
        if (condition.pressure != EvaluationPressure.COMMANDER_BOLT) return false
        val turn = condition.earliestTurn ?: return false
        return !state.gameOver && state.turnNumber >= turn &&
            state.isCurrentObject(checkNotNull(start.state.objectRef(bolt(start)))) &&
            commander(start) in state.controlledBattlefield(start.players.first())
    }

    fun release(start: Start, state: GameState): GameState {
        val shell = start.players.last()
        if (canRelease(start, state)) {
            return state.moveToZone(bolt(start), ZoneKey(shell, Zone.EXILE), ZoneKey(shell, Zone.HAND))
        }
        return deployable(start, state).fold(state) { current, defender ->
            current.moveToZone(defender, ZoneKey(shell, Zone.EXILE), ZoneKey(shell, Zone.BATTLEFIELD))
        }
    }

    fun deployable(start: Start, state: GameState): List<EntityId> {
        if (condition.pressure != EvaluationPressure.COMBAT_RESISTANCE || state.gameOver ||
            state.turnNumber < checkNotNull(condition.earliestTurn) || state.step != Step.PRECOMBAT_MAIN ||
            state.stack.isNotEmpty() || state.pendingDecision != null
        ) return emptyList()
        return defenders(start).filter { state.isCurrentObject(checkNotNull(start.state.objectRef(it))) }
    }

    fun choose(start: Start, state: GameState, offers: List<LegalAction>): GameAction? {
        val shell = start.players.last()
        if (state.priorityPlayerId != shell) return null
        val staged = checkNotNull(start.state.objectRef(bolt(start)))
        if (condition.pressure == EvaluationPressure.COMMANDER_BOLT &&
            state.successorZone(staged) == ZoneKey(shell, Zone.HAND)
        ) {
            val cast = offers.firstOrNull {
                (it.action as? CastSpell)?.cardId == bolt(start) && commander(start) in it.validTargets.orEmpty()
            }?.action as? CastSpell
            if (cast != null) return cast.copy(targets = listOf(ChosenTarget.Permanent(commander(start))))
        }
        if (condition.pressure == EvaluationPressure.COMBAT_RESISTANCE) {
            val offer = offers.singleOrNull { it.action is DeclareBlockers }
            if (offer != null) return chooseResistanceBlocks(offer, defenders(start)) {
                // Pair legality lives in native combat execution, beyond the initial action validator.
                blockProbe.process(state, it).result.error == null
            }
        }
        return passivePressureAction(offers)
    }

    companion object {
        const val shellCommander = "Niv-Mizzet, Parun"
        private val defenderNames = listOf("Horned Turtle", "Goblin Piker")
        fun shellLibrary(pressure: EvaluationPressure): List<String> {
            val defenders = if (pressure.stagesDefenders) defenderNames else emptyList()
            return List(98 - defenders.size) { "Mountain" } + "Lightning Bolt" + defenders
        }
    }
}

/** Lexicographic policy over at most two staged creatures and the first eight native attacker IDs. */
internal fun chooseResistanceBlocks(
    offer: LegalAction, staged: List<EntityId>, accepts: (DeclareBlockers) -> Boolean
): DeclareBlockers {
    val declaration = offer.action as DeclareBlockers
    val mandatory = offer.mandatoryBlockerAssignments.orEmpty()
    val blockers = staged.filter { it in offer.validBlockers.orEmpty() && it !in mandatory }.take(2)
    val attackers = offer.blockableAttackers.orEmpty().take(8)
    fun candidate(extra: Map<EntityId, List<EntityId>>) = declaration.copy(blockers = mandatory + extra)

    if (blockers.size == 2) {
        val (first, second) = blockers
        for (a in attackers) for (b in attackers) if (a != b) {
            val pair = candidate(mapOf(first to listOf(a), second to listOf(b)))
            if (accepts(pair)) return pair
        }
        for (attacker in attackers) {
            val pair = candidate(mapOf(first to listOf(attacker), second to listOf(attacker)))
            if (accepts(pair)) return pair
        }
    }
    for (blocker in blockers) for (attacker in attackers) {
        val single = candidate(mapOf(blocker to listOf(attacker)))
        if (accepts(single)) return single
    }
    return candidate(emptyMap())
}
