package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import kotlinx.serialization.Serializable

@Serializable
internal enum class EvaluationPressure { UNOPPOSED, COMMANDER_BOLT }

@Serializable
internal data class EvaluationCondition(val pressure: EvaluationPressure, val earliestTurn: Int? = null) {
    init {
        require(if (pressure == EvaluationPressure.UNOPPOSED) earliestTurn == null else earliestTurn != null && earliestTurn in 1..40) {
            "COMMANDER_BOLT requires earliestTurn in 1..40. UNOPPOSED takes no release turn."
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

/** One physical, staged removal spell. Both arms use the same shell opening. */
internal class CommanderPressure(private val condition: EvaluationCondition) {
    fun stage(start: Start): Start =
        stagePressureCards(start, listOf("Mountain" to Zone.BATTLEFIELD, "Lightning Bolt" to Zone.EXILE))

    fun bolt(start: Start) = start.state.getZone(start.players.last(), Zone.EXILE).single()
    fun commander(start: Start) = start.state.getZone(start.players.first(), Zone.COMMAND).single()

    fun canRelease(start: Start, state: GameState): Boolean {
        val turn = condition.earliestTurn ?: return false
        return !state.gameOver && state.turnNumber >= turn &&
            state.isCurrentObject(checkNotNull(start.state.objectRef(bolt(start)))) &&
            commander(start) in state.controlledBattlefield(start.players.first())
    }

    fun release(start: Start, state: GameState): GameState {
        if (!canRelease(start, state)) return state
        val shell = start.players.last()
        return state.moveToZone(bolt(start), ZoneKey(shell, Zone.EXILE), ZoneKey(shell, Zone.HAND))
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
        return passivePressureAction(offers)
    }

    companion object {
        const val shellCommander = "Niv-Mizzet, Parun"
        val shellLibrary = List(98) { "Mountain" } + "Lightning Bolt"
    }
}
