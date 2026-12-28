package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.values.Aggregation
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

@Serializable enum class StatDuration { TURN_CLEANUP, ONGOING, OTHER }
@Serializable enum class StatRecipient { SOURCE, ANNOUNCED_TARGET, BATTLEFIELD_GROUP, UNRESOLVED, ATTACHED_HOST }

@Serializable data class StatDirection(
    val bounds: AmountBounds,
    val increase: Verdict,
    val decrease: Verdict,
    val requiresNonemptyPopulation: Boolean = false
)

@Serializable data class StatModification(
    val power: StatDirection,
    val toughness: StatDirection,
    val duration: StatDuration,
    val recipient: StatRecipient,
    val excludesSource: Boolean = false,
    val groupRecipientId: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val attachmentSourceId: String? = null
)

private val simpleCountPopulations = setOf(
    GameObjectFilter.Creature, GameObjectFilter.Artifact, GameObjectFilter.Land, GameObjectFilter.Permanent
)

/** A bounded witness for directional possibility. Native bounds keep their original meaning. */
private fun populationSign(amount: DynamicAmount): Int = when (amount) {
    is DynamicAmount.AggregateBattlefield -> if (amount.aggregation == Aggregation.COUNT &&
        amount.player == Player.You && amount.filter in simpleCountPopulations && amount.property == null &&
        amount.measure == null && amount.counterType == null && amount.withinCollection == null &&
        !amount.excludeSelf && !amount.excludeTriggeringEntity) 1 else 0
    is DynamicAmount.Multiply -> if (amount.multiplier == 1 || amount.multiplier == -1)
        amount.multiplier * populationSign(amount.amount) else 0
    else -> 0
}

internal fun statDirection(amount: DynamicAmount): StatDirection {
    val bounds = amountBounds(amount)
    val population = populationSign(amount)
    return StatDirection(bounds,
        if (population > 0) Verdict.MATCH else bounds.positivePotential(),
        if (population < 0) Verdict.MATCH else bounds.negativePotential(),
        requiresNonemptyPopulation = population != 0)
}
