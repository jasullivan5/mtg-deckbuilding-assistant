package dev.mtg.assistant.research

import com.wingedsheep.engine.core.CombatResolutionDecision
import com.wingedsheep.engine.core.CombatResolutionResponse
import com.wingedsheep.engine.core.DamageEdgeAmount
import com.wingedsheep.engine.core.DamageEdgeDirection
import com.wingedsheep.engine.core.SubmitDecision

/** Enumerate one bounded split from the board and let the native submission validator filter it. */
internal fun combatProposals(
    decision: CombatResolutionDecision,
    twoBlockers: Boolean = false,
    accepts: (SubmitDecision) -> Boolean
): List<SubmitDecision> {
    if (decision.firstStrike || decision.coChooserId != null) return emptyList()
    val bySource = decision.edges.groupBy { it.sourceId }
    val split = bySource.values.filter { it.size > 1 }.singleOrNull() ?: return emptyList()
    if (split.size != 2 || split.any { it.editableBy != decision.playerId }) return emptyList()

    val attacker = decision.attackers.singleOrNull { it.id == split.first().sourceId } ?: return emptyList()
    if (attacker.bandId != null) return emptyList()
    val blockers = split.filter { it.direction == DamageEdgeDirection.ATTACKER_TO_BLOCKER }
    val drain = split.singleOrNull { it.direction == DamageEdgeDirection.ATTACKER_TO_PLAYER && it.isTrampleDrain }
    val (first, second) = when {
        attacker.hasTrample && blockers.size == 1 && drain != null &&
            attacker.blockedByIds == listOf(blockers.single().targetId) &&
            attacker.attackedDefenderId == drain.targetId -> blockers.single() to drain
        twoBlockers && !attacker.hasTrample && blockers.size == 2 &&
            attacker.blockedByIds.size == 2 && blockers.map { it.targetId }.distinct().size == 2 &&
            attacker.blockedByIds.toSet() == blockers.map { it.targetId }.toSet() -> blockers[0] to blockers[1]
        else -> return emptyList()
    }
    val budget = first.maximum
    if (budget !in 1..32 || second.maximum != budget) return emptyList()

    return (0..budget).mapNotNull { amount ->
        val response = CombatResolutionResponse(decision.id, listOf(
            DamageEdgeAmount(first.id, budget - amount),
            DamageEdgeAmount(second.id, amount)
        ))
        SubmitDecision(decision.playerId, response).takeIf(accepts)
    }
}
