package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable
internal enum class SamplingPreference { UNFRAMED, PAYMENT_AWARE_TARGET, PRIORITY_RETRY }

internal data class PreferredSubmission(val offer: LegalAction, val proposal: Proposal)

/** One bounded retry of a sampled proposal. The original always keeps a nonzero chance. */
internal fun SamplingPreference.retry(
    state: GameState, offer: LegalAction, proposal: Proposal, affordable: List<LegalAction>, random: Random,
    metrics: GameplayMetrics
): PreferredSubmission? = when (this) {
    SamplingPreference.UNFRAMED -> null
    SamplingPreference.PAYMENT_AWARE_TARGET -> {
        val action = proposal.action as? ActivateAbility
        val target = action?.targets?.singleOrNull() as? ChosenTarget.Permanent
        if (offer.additionalCostType != "SacrificeSelf" || action == null || target?.entityId != action.sourceId) null
        else {
            val others = NativeSampling.targets(state, offer).orEmpty().filter { it.isNotEmpty() && it != action.targets }
            if (others.isEmpty()) null else {
                metrics.preferenceEligible++
                if (random.nextInt(4) == 0) null else PreferredSubmission(offer,
                    proposal.copy(action = action.copy(targets = others.pick(random))))
            }
        }
    }
    SamplingPreference.PRIORITY_RETRY -> {
        if (proposal.action !is PassPriority) null else {
            val others = affordable.filter {
                it.action is PlayLand || it.action is CastSpell || (it.action is ActivateAbility && !it.isManaAbility)
            }
            if (others.isEmpty()) null else {
                metrics.preferenceEligible++
                if (random.nextInt(2) == 0) null else {
                    val alternate = others.pick(random)
                    val completed = NativeSampling.action(state, alternate, random)
                    if (completed.action == null) {
                        metrics.preferenceUnsupported++
                        null
                    } else PreferredSubmission(alternate, completed)
                }
            }
        }
    }
}
