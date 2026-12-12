package dev.mtg.assistant.research

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable
internal enum class ContinuationRule { RANDOM, VISIBLE_CREATURES, VISIBLE_PERMANENT }

@Serializable
internal data class ContinuationAllocation(
    val rule: ContinuationRule,
    val seed: Long,
    val shortTurns: Int = 8,
    val groupSize: Int = 8,
    val continueCount: Int = 2,
    val branchesPerCheckpoint: Int = 1,
    val suffixSeed: Long? = null,
    val decisionSeed: Long? = null,
    val captureBranchTransactions: Boolean = false,
    val visiblePermanent: String? = null
) {
    init {
        require(branchesPerCheckpoint in 1..3 && (branchesPerCheckpoint == 1) == (suffixSeed == null)) {
            "Branching supports up to three futures and requires a separate suffix seed."
        }
        require(shortTurns in 1..39 && groupSize in 2..16 && continueCount in 2..groupSize) {
            "Continuation needs a bounded group and at least two slots, one available to any checkpoint."
        }
        require((decisionSeed == null && !captureBranchTransactions) || branchesPerCheckpoint >= 2)
        require((rule == ContinuationRule.VISIBLE_PERMANENT) == (visiblePermanent != null) &&
            visiblePermanent?.isBlank() != true)
    }
}

/** Selections use the allocator's stream and public checkpoint observations exclusively. */
internal fun continuationChoices(
    allocation: ContinuationAllocation, publicCounts: Map<Int, Int>, starts: Int, random: Random
): Set<Int> {
    val quota = minOf(publicCounts.size, starts * allocation.continueCount / allocation.groupSize)
    val order = publicCounts.keys.shuffled(random)
    if (allocation.rule == ContinuationRule.RANDOM) return order.take(quota).toSet()
    val threshold = if (allocation.rule == ContinuationRule.VISIBLE_PERMANENT) 1 else 2
    val preferred = order.filter { publicCounts.getValue(it) >= threshold }.take((quota - 1).coerceAtLeast(0))
    return (preferred + order.filterNot { it in preferred }.take(quota - preferred.size)).toSet()
}
