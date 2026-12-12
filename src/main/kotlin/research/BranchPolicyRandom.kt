package dev.mtg.assistant.research

import kotlin.random.Random

/** Recreates the seeded stream from policy RNG calls alone; no native transactions are replayed. */
internal class BranchPolicyRandom(private val seed: Long) : Random() {
    private val delegate = Random(seed)
    private val draws = mutableListOf<(Random) -> Unit>()

    private fun <T> draw(operation: (Random) -> T): T {
        val result = operation(delegate)
        draws += { operation(it) }
        return result
    }

    override fun nextBits(bitCount: Int): Int = draw { it.nextBits(bitCount) }
    override fun nextInt(until: Int): Int = draw { it.nextInt(until) }
    override fun nextLong(): Long = draw { it.nextLong() }

    fun fork(): BranchPolicyRandom = BranchPolicyRandom(seed).also { child ->
        draws.forEach { it(child.delegate) }
        child.draws.addAll(draws)
    }
}
