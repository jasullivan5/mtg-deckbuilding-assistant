package dev.mtg.assistant.research

import com.wingedsheep.engine.core.CombatResolutionDecision
import com.wingedsheep.engine.core.CombatResolutionResponse
import com.wingedsheep.engine.core.DamageEdgeAmount
import com.wingedsheep.engine.core.DamageEdgeDirection
import com.wingedsheep.engine.core.SubmitDecision

/** Enumerate one bounded split from the board and let the native submission validator filter it. */
internal fun combatProposals(
    decision: CombatResolutionDecision,
    accepts: (SubmitDecision) -> Boolean
): List<SubmitDecision> {
    if (decision.firstStrike || decision.coChooserId != null) return emptyList()
    val bySource = decision.edges.groupBy { it.sourceId }
    val split = bySource.values.filter { it.size > 1 }.singleOrNull() ?: return emptyList()
    if (split.size != 2 || split.any { it.editableBy != decision.playerId }) return emptyList()
    val blocker = split.singleOrNull { it.direction == DamageEdgeDirection.ATTACKER_TO_BLOCKER }
        ?: return emptyList()
    val drain = split.singleOrNull { it.direction == DamageEdgeDirection.ATTACKER_TO_PLAYER && it.isTrampleDrain }
        ?: return emptyList()
    val attacker = decision.attackers.singleOrNull { it.id == blocker.sourceId } ?: return emptyList()
    val budget = blocker.maximum
    if (!attacker.hasTrample || attacker.bandId != null || attacker.blockedByIds != listOf(blocker.targetId) ||
        attacker.attackedDefenderId != drain.targetId || budget !in 1..32 || drain.maximum != budget
    ) return emptyList()

    return (0..budget).mapNotNull { overflow ->
        val response = CombatResolutionResponse(decision.id, listOf(
            DamageEdgeAmount(blocker.id, budget - overflow),
            DamageEdgeAmount(drain.id, overflow)
        ))
        SubmitDecision(decision.playerId, response).takeIf(accepts)
    }
}
