package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import kotlinx.serialization.Serializable
import kotlin.random.Random

internal data class DecisionChoice(val family: String, val original: GameAction, val alternative: GameAction)

/** This stream only picks opportunities and proposals. It never supplies gameplay policy draws. */
internal class DecisionProbe(
    private val random: Random, private val lastTurn: Int, private val firstTurn: Int = 0,
    // Null keeps the ordinary proposal pool. An empty pool leaves this window unbranched.
    private val select: ((GameState, GameAction, List<LegalAction>) -> List<GameAction>?)? = null
) {
    var choice: DecisionChoice? = null
        private set
    var windows = 0
        private set
    var validations = 0
        private set

    fun consider(
        state: GameState, original: GameAction, originalOffer: LegalAction?, candidates: List<LegalAction>,
        combat: List<SubmitDecision>, validate: (GameAction) -> Boolean
    ): Boolean {
        if (state.turnNumber !in firstTurn..lastTurn) return false
        val focused = candidates.filter { offer ->
            when (offer.action) {
                is CastSpell, is DeclareAttackers, is DeclareBlockers -> true
                is ActivateAbility -> !offer.isManaAbility
                else -> false
            }
        }
        if (combat.size < 2 && focused.isEmpty()) return false
        if (originalOffer?.isManaAbility == true || original is PlayLand) return false
        windows++
        val selected = select?.invoke(state, original, focused)
        if (selected?.isEmpty() == true) return false
        if (random.nextInt(4) != 0) return false
        val offers = if (originalOffer in focused) focused + candidates.filter { it.action is PassPriority } else focused
        repeat(6) {
            val candidate = if (selected != null) selected.pick(random) else if (combat.size >= 2) combat.pick(random) else
                NativeSampling.action(state, offers.pick(random), random).action ?: return@repeat
            if (candidate == original) return@repeat
            // A different physical copy of the same card, with the same targets, is outside this probe.
            val family = when {
                original is CastSpell && candidate is CastSpell && state.cardName(original.cardId) == state.cardName(candidate.cardId) ->
                    if (original.targets != candidate.targets) "spell-target" else return@repeat
                original is ActivateAbility && candidate is ActivateAbility && original.abilityId == candidate.abilityId &&
                    state.cardName(original.sourceId) == state.cardName(candidate.sourceId) ->
                    if (original.targets != candidate.targets) "ability-target" else return@repeat
                candidate is SubmitDecision -> "damage-assignment"
                candidate is DeclareAttackers -> "declare-attackers"
                candidate is DeclareBlockers -> "declare-blockers"
                candidate is ActivateAbility || original is ActivateAbility -> "activation"
                else -> "cast"
            }
            validations++
            if (!validate(candidate)) return@repeat
            validations++
            if (!validate(original)) return false
            choice = DecisionChoice(family, original, candidate)
            return true
        }
        return false
    }
}

@Serializable
internal data class BranchTransaction(val step: StepRecord, val lifeBefore: List<Int>, val lifeAfter: List<Int>)

@Serializable
internal data class DecisionComparison(
    val sample: Int, val family: String, val prefixSubmissions: Int, val transactions: List<BranchTransaction?>
)
