package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.conditions.Compare
import com.wingedsheep.sdk.scripting.conditions.ComparisonOperator
import com.wingedsheep.sdk.scripting.conditions.Condition
import com.wingedsheep.sdk.scripting.conditions.Exists
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.values.Aggregation
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

@Serializable enum class PopulationCheckpoint { ACTIVATION, RESOLUTION_INSTRUCTION, TRIGGER_DETECTION, TRIGGER_AND_RESOLUTION }

/** The exact condition and filter remain on the native action at conditionPath. The count
 * belongs to the action controller, with control on the battlefield and zone membership elsewhere. */
@Serializable data class PopulationPrerequisite(
    val conditionPath: String,
    val checkpoint: PopulationCheckpoint,
    val zone: Zone,
    val comparison: ComparisonOperator,
    val threshold: Int,
    val excludeSource: Boolean,
    val whenTruePath: String,
    val whenFalsePath: String? = null,
    val enclosingRequirements: List<String> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val trueLinks: ConditionalBranchLinks = ConditionalBranchLinks(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val falseLinks: ConditionalBranchLinks = ConditionalBranchLinks(),
)

private val boundedZones = setOf(Zone.BATTLEFIELD, Zone.GRAVEYARD, Zone.HAND, Zone.LIBRARY, Zone.EXILE)
private val plainTypes = setOf(CardPredicate.IsPermanent, CardPredicate.IsCreature, CardPredicate.IsLand,
    CardPredicate.IsArtifact, CardPredicate.IsEnchantment, CardPredicate.IsPlaneswalker, CardPredicate.IsBattle)

private fun populationFilter(filter: GameObjectFilter, zone: Zone): Boolean =
    filter.anyOf.isEmpty() && filter.statePredicates.isEmpty() &&
        (filter.controllerPredicate == null ||
            zone == Zone.BATTLEFIELD && filter.controllerPredicate == ControllerPredicate.ControlledByYou) &&
        filter.cardPredicates.all { it in plainTypes || it is CardPredicate.HasSubtype ||
            it is CardPredicate.HasColor || it == CardPredicate.IsColorless }

internal fun populationPrerequisite(condition: Condition, path: String, checkpoint: PopulationCheckpoint,
    whenTrue: String, whenFalse: String? = null, requirements: List<String> = emptyList()): PopulationPrerequisite? {
    fun bind(player: Player, zone: Zone, filter: GameObjectFilter, operator: ComparisonOperator, threshold: Int,
        excludeSource: Boolean = false): PopulationPrerequisite? =
        if (player == Player.You && zone in boundedZones && populationFilter(filter, zone))
            PopulationPrerequisite(path, checkpoint, zone, operator, threshold, excludeSource, whenTrue, whenFalse, requirements)
        else null

    return when (condition) {
        is Exists -> bind(condition.player, condition.zone, condition.filter,
            if (condition.negate) ComparisonOperator.EQ else ComparisonOperator.GTE,
            if (condition.negate) 0 else 1, condition.excludeSelf)
        is Compare -> {
            val threshold = (condition.right as? DynamicAmount.Fixed)?.amount ?: return null
            when (val amount = condition.left) {
                is DynamicAmount.AggregateZone -> if (amount.aggregation == Aggregation.COUNT &&
                    amount.property == null && amount.measure == null)
                    bind(amount.player, amount.zone, amount.filter, condition.operator, threshold)
                else null
                is DynamicAmount.AggregateBattlefield -> if (amount.aggregation == Aggregation.COUNT &&
                    amount.property == null && amount.measure == null && amount.counterType == null &&
                    !amount.excludeTriggeringEntity && amount.withinCollection == null)
                    bind(amount.player, Zone.BATTLEFIELD, amount.filter, condition.operator, threshold, amount.excludeSelf)
                else null
                else -> null
            }
        }
        else -> null
    }
}

/** In a death response an already-present card in the action controller's graveyard can
 * independently satisfy a positive single-subtype existence check at both checkpoints.
 * The dying object supplies no part of this witness. */
@Serializable data class IndependentPopulationPrerequisite(val conditionPath: String, val subtype: String)

internal fun independentGraveyardWitness(condition: Condition, path: String): IndependentPopulationPrerequisite? {
    if (condition !is Exists || condition.player != Player.You || condition.zone != Zone.GRAVEYARD ||
        condition.negate || condition.excludeSelf || !populationFilter(condition.filter, Zone.GRAVEYARD)) return null
    val subtype = condition.filter.cardPredicates.singleOrNull() as? CardPredicate.HasSubtype ?: return null
    return IndependentPopulationPrerequisite(path, subtype.subtype.value)
}

/** Evaluate only the count that has already been supplied for this exact population. */
internal fun comparePopulationCount(count: Int, operator: ComparisonOperator, threshold: Int): Boolean = when (operator) {
    ComparisonOperator.LT -> count < threshold
    ComparisonOperator.LTE -> count <= threshold
    ComparisonOperator.EQ -> count == threshold
    ComparisonOperator.NEQ -> count != threshold
    ComparisonOperator.GT -> count > threshold
    ComparisonOperator.GTE -> count >= threshold
}
