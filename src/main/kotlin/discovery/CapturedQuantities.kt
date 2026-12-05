package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.targets.TargetRequirement
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import com.wingedsheep.sdk.scripting.values.EntityNumericProperty
import kotlinx.serialization.Serializable

@Serializable enum class CapturedQuantitySubject {
    FIXED, SOURCE, CHOSEN_TARGET, TRIGGERING_OBJECT, TRIGGERING_EVENT,
    SELECTED_COLLECTION_MEMBER, FILTERED_NATIVE_MOVEMENT_RESULT, UNKNOWN
}
@Serializable enum class CapturedQuantityMeasure { FIXED, POWER, TOUGHNESS, MANA_VALUE, EVENT_AMOUNT, UNKNOWN }

/** The authored amount stays on the native action. The path identifies its exact capture. */
@Serializable data class QuantityCapture(
    val id: String,
    val path: String,
    val variable: String,
    val subject: CapturedQuantitySubject,
    val measure: CapturedQuantityMeasure,
    val bounds: AmountBounds,
    val prerequisites: List<String>,
    val targetIndex: Int? = null,
    val collectionStageId: String? = null,
    val collectionInputStageId: String? = null,
    val triggeredInput: TriggeredQuantity? = null,
    val unresolved: String? = null,
    val checkpoint: String = "STORE_NUMBER_EXECUTION",
)

@Serializable data class CapturedQuantityUse(
    val path: String,
    val operation: String,
    val variable: String,
    val captureId: String?,
    val prerequisites: List<String>,
    val unresolved: String? = null,
    val checkpoint: String = "STORED_NUMBER_READ_AT_CONSUMER",
)

/** Only direct siblings in a native ordered composite share this scope. A step whose
 * numeric or collection outputs aren't understood ends that chain. */
internal class QuantitySequence {
    val captures = mutableMapOf<String, QuantityCapture>()
    val collections = mutableMapOf<String, CollectionStage>()
    val greatestManaValueInputs = mutableMapOf<String, CollectionStage>()

    fun advance(effect: Effect) {
        when (effect) {
            is StoreNumberEffect, is GatherCardsEffect, is SelectFromCollectionEffect,
            is FilterCollectionEffect, is MoveCollectionEffect -> Unit
            else -> {
                collections.clear()
                greatestManaValueInputs.clear()
            }
        }
        when (effect) {
            is StoreNumberEffect, is GatherCardsEffect, is SelectFromCollectionEffect,
            is FilterCollectionEffect, is MoveCollectionEffect, is MoveToZoneEffect,
            is CounterEffect, is DrawCardsEffect, is GainLifeEffect, is LoseLifeEffect,
            is CreateTokenEffect, is CreatePredefinedTokenEffect, is AddDynamicCountersEffect,
            is ModifyStatsEffect, is AddDynamicManaEffect, is AddColorlessManaEffect -> Unit
            else -> captures.clear()
        }
    }
}

internal fun captureQuantity(effect: StoreNumberEffect, actionId: String, path: String,
    targets: List<TargetRequirement>, event: EventContext?, prerequisites: List<String>,
    collection: CollectionStage?, collectionInput: CollectionStage?,
): QuantityCapture {
    val amount = effect.amount
    val property = amount as? DynamicAmount.EntityProperty
    fun TargetRequirement.fixedSingle() = count == 1 && !unlimited && dynamicMinCount == null && dynamicMaxCount == null
    val targetIndex = when (val target = property?.entity) {
        is EffectTarget.ContextTarget -> target.index.takeIf { index ->
            targets.getOrNull(index)?.fixedSingle() == true &&
                targets.take(index).all { it.fixedSingle() && it.requiresExactlyOneTarget }
        }
        is EffectTarget.BoundVariable -> targets.indices.singleOrNull { targets[it].id == target.name }
            ?.takeIf { targets[it].fixedSingle() }
        else -> null
    }
    val trigger = event?.let { triggeredQuantity(amount, it) }
    val subject = when {
        amount is DynamicAmount.Fixed -> CapturedQuantitySubject.FIXED
        collection?.membership == CollectionMembership.SELECTED -> CapturedQuantitySubject.SELECTED_COLLECTION_MEMBER
        collectionInput?.membership == CollectionMembership.NATIVE_MOVED_RESULT ->
            CapturedQuantitySubject.FILTERED_NATIVE_MOVEMENT_RESULT
        trigger?.subject == QuantitySubject.TRIGGERING_EVENT -> CapturedQuantitySubject.TRIGGERING_EVENT
        property?.numericProperty !in setOf(EntityNumericProperty.Power, EntityNumericProperty.Toughness,
            EntityNumericProperty.ManaValue) -> CapturedQuantitySubject.UNKNOWN
        property?.entity == EffectTarget.Self -> CapturedQuantitySubject.SOURCE
        targetIndex != null -> CapturedQuantitySubject.CHOSEN_TARGET
        property?.entity == EffectTarget.TriggeringEntity && (trigger?.subject == QuantitySubject.TRIGGERING_OBJECT ||
            event?.trigger is EventPattern.BlocksOrBecomesBlockedByEvent) ->
            CapturedQuantitySubject.TRIGGERING_OBJECT
        else -> CapturedQuantitySubject.UNKNOWN
    }
    val measure = when {
        amount is DynamicAmount.Fixed -> CapturedQuantityMeasure.FIXED
        trigger?.subject == QuantitySubject.TRIGGERING_EVENT -> CapturedQuantityMeasure.EVENT_AMOUNT
        property?.numericProperty == EntityNumericProperty.Power -> CapturedQuantityMeasure.POWER
        property?.numericProperty == EntityNumericProperty.Toughness -> CapturedQuantityMeasure.TOUGHNESS
        collection != null || property?.numericProperty == EntityNumericProperty.ManaValue -> CapturedQuantityMeasure.MANA_VALUE
        else -> CapturedQuantityMeasure.UNKNOWN
    }
    val bounds = when {
        trigger != null -> trigger.bounds
        measure == CapturedQuantityMeasure.MANA_VALUE && subject != CapturedQuantitySubject.UNKNOWN -> AmountBounds(0, null)
        amount is DynamicAmount.Fixed -> amountBounds(amount)
        else -> AmountBounds(null, null)
    }
    val unresolved = when (subject) {
        CapturedQuantitySubject.UNKNOWN -> "Native input or measurement is outside the bounded capture interpretation."
        CapturedQuantitySubject.FILTERED_NATIVE_MOVEMENT_RESULT ->
            "The native movement result may contain redirected moves. Actual requested-zone arrivals require transition evidence."
        CapturedQuantitySubject.SELECTED_COLLECTION_MEMBER -> collection?.unresolved?.firstOrNull()
        else -> null
    }
    return QuantityCapture("$actionId|$path|NUMBER|${effect.name}", path, effect.name,
        subject, measure, bounds, prerequisites, targetIndex, collection?.id, collectionInput?.id, trigger, unresolved)
}

/** Direct reads of a numeric slot on interpreted native operation fields. Arithmetic and
 * predicate trees stay in the native declaration. The reserved collection count suffix is
 * handled by Argentum before the numeric store is consulted. */
internal fun numericReads(effect: Effect): List<Pair<String, DynamicAmount.VariableReference>> {
    fun read(field: String, amount: DynamicAmount?) =
        (amount as? DynamicAmount.VariableReference)?.takeUnless { it.variableName.endsWith("_count") }?.let { field to it }
    return when (effect) {
        is DrawCardsEffect -> listOfNotNull(read("count", effect.count))
        is LoseLifeEffect -> listOfNotNull(read("amount", effect.amount))
        is GainLifeEffect -> listOfNotNull(read("amount", effect.amount))
        is DealDamageEffect -> listOfNotNull(read("amount", effect.amount))
        is CreateTokenEffect -> listOfNotNull(read("count", effect.count), read("dynamicPower", effect.dynamicPower),
            read("dynamicToughness", effect.dynamicToughness))
        is CreatePredefinedTokenEffect -> listOfNotNull(read("dynamicCount", effect.dynamicCount))
        is AddDynamicCountersEffect -> listOfNotNull(read("amount", effect.amount))
        is ModifyStatsEffect -> listOfNotNull(read("powerModifier", effect.powerModifier),
            read("toughnessModifier", effect.toughnessModifier))
        is AddDynamicManaEffect -> listOfNotNull(read("amountSource", effect.amountSource))
        is ForceSacrificeEffect -> listOfNotNull(read("dynamicCount", effect.dynamicCount))
        else -> emptyList()
    }
}
