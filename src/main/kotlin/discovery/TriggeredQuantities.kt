package dev.mtg.assistant.discovery

import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.battlefield.LastKnownPermanentComponent
import com.wingedsheep.engine.state.components.stack.TriggeredAbilityOnStackComponent
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.TriggerBinding
import com.wingedsheep.sdk.scripting.TriggeredAbility
import com.wingedsheep.sdk.scripting.effects.Effect
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.values.ContextPropertyKey
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import com.wingedsheep.sdk.scripting.values.EntityNumericProperty
import kotlinx.serialization.Serializable

@Serializable enum class QuantitySubject { SOURCE, TRIGGERING_OBJECT, TRIGGERING_EVENT }
@Serializable enum class QuantityMeasure { POWER, TOUGHNESS, DAMAGE_DEALT, LIFE_GAINED, LIFE_LOST, COUNTERS_PLACED }
@Serializable enum class QuantityCheckpoint { RESOLUTION_OR_LAST_KNOWN, DEPARTING_BATTLEFIELD_OBJECT, CAPTURED_EVENT, CURRENT_PROJECTED }

/** A view of the quantity already present on the operation. A checkpoint supplies neither a
 * concrete state nor a guarantee that the operation can be performed. */
@Serializable data class TriggeredQuantity(
    val subject: QuantitySubject,
    val measure: QuantityMeasure,
    val checkpoint: QuantityCheckpoint,
    val bounds: AmountBounds
) {
    val positivePotential: Verdict get() = bounds.positivePotential()
}

internal fun triggeredQuantity(expression: DynamicAmount, event: EventContext): TriggeredQuantity? {
    val pattern = event.trigger
    val key = (expression as? DynamicAmount.ContextProperty)?.key
    val captured = when (key) {
        ContextPropertyKey.TRIGGER_DAMAGE_AMOUNT -> QuantityMeasure.DAMAGE_DEALT.takeIf {
            pattern is EventPattern.DamageEvent || pattern is EventPattern.DealsDamageEvent || pattern is EventPattern.DamageReceivedEvent
        }
        ContextPropertyKey.TRIGGER_LIFE_GAINED -> QuantityMeasure.LIFE_GAINED.takeIf { pattern is EventPattern.LifeGainEvent }
        ContextPropertyKey.TRIGGER_LIFE_LOST -> QuantityMeasure.LIFE_LOST.takeIf {
            (pattern is EventPattern.LifeLossEvent && !pattern.batch) || pattern is EventPattern.LifePaymentEvent
        }
        ContextPropertyKey.TRIGGER_COUNTERS_PLACED_AMOUNT -> QuantityMeasure.COUNTERS_PLACED.takeIf {
            pattern is EventPattern.CountersPlacedEvent && !pattern.batch && !pattern.perCounter
        }
        else -> null
    }
    if (captured != null)
        return TriggeredQuantity(QuantitySubject.TRIGGERING_EVENT, captured, QuantityCheckpoint.CAPTURED_EVENT, AmountBounds(1, null))

    val property = expression as? DynamicAmount.EntityProperty ?: return null
    val measure = when (property.numericProperty) {
        EntityNumericProperty.Power -> QuantityMeasure.POWER
        EntityNumericProperty.Toughness -> QuantityMeasure.TOUGHNESS
        else -> return null
    }
    val movement = pattern as? EventPattern.ZoneChangeEvent
    val departure = movement?.from == Zone.BATTLEFIELD && movement.to != null && movement.to != Zone.BATTLEFIELD
    val entry = movement?.to == Zone.BATTLEFIELD && movement.from != Zone.BATTLEFIELD
    val subject = when (property.entity) {
        EffectTarget.Self -> QuantitySubject.SOURCE.takeIf { event.sourceIsCreature && event.activeZones == setOf(Zone.BATTLEFIELD) }
        EffectTarget.TriggeringEntity -> QuantitySubject.TRIGGERING_OBJECT.takeIf {
            (departure || entry) && event.binding in setOf(TriggerBinding.SELF, TriggerBinding.ANY, TriggerBinding.OTHER, TriggerBinding.ATTACHED)
        }
        else -> null
    } ?: return null
    val checkpoint = if (departure && (subject == QuantitySubject.TRIGGERING_OBJECT || event.binding == TriggerBinding.SELF))
        QuantityCheckpoint.DEPARTING_BATTLEFIELD_OBJECT else QuantityCheckpoint.RESOLUTION_OR_LAST_KNOWN
    return TriggeredQuantity(subject, measure, checkpoint, amountBounds(expression))
}

@Serializable data class TriggeredQuantityObservation(
    val actionId: String,
    val path: String,
    val stackObject: ObjectRef,
    val subject: ObjectRef?,
    val checkpoint: QuantityCheckpoint,
    val amount: Int,
)

/** Inspect native inputs at the top of the stack for an ordinary direct effect. A null result
 * means the same action, snapshot, or current generation could not be established. Reading the
 * quantity does not establish legal targets, successful resolution, or a resulting amount dealt. */
fun EventOutcome.observeQuantity(state: GameState, stackObject: ObjectRef): TriggeredQuantityObservation? {
    val evidence = quantityEvidence ?: return null
    if (path != actionId.substringAfterLast('|') + ".effect" ||
        !state.isCurrentObject(stackObject) || state.getTopOfStack() != stackObject.entityId) return null
    val stack = state.getEntity(stackObject.entityId)?.get<TriggeredAbilityOnStackComponent>() ?: return null
    val ability = stack.resolvingTriggeredAbility ?: return null
    if (stack.copyIndex != null || stack.granterId != null ||
        nativeJson.encodeToJsonElement(TriggeredAbility.serializer(), ability) != event.nativeAbility ||
        nativeJson.encodeToJsonElement(Effect.serializer(), stack.effect) != native) return null
    val context = stack.triggerContext ?: return null
    if (evidence.checkpoint == QuantityCheckpoint.CAPTURED_EVENT) {
        val value = if (evidence.measure == QuantityMeasure.COUNTERS_PLACED) context.counterCount else context.damageAmount
        return value?.takeIf { it > 0 }?.let {
            TriggeredQuantityObservation(actionId, path, stackObject, null, evidence.checkpoint, it)
        }
    }

    val refs = stack.objectReferences
    if (!refs.captured || refs.permittedMoves.isNotEmpty()) return null
    val self = evidence.subject == QuantitySubject.SOURCE
    val ref = (if (self) refs.origin else context.triggeringOrigin ?: refs.triggering) ?: return null
    if (ref.entityId != (if (self) stack.sourceId else context.triggeringEntityId)) return null
    val power = evidence.measure == QuantityMeasure.POWER
    val current = evidence.checkpoint != QuantityCheckpoint.DEPARTING_BATTLEFIELD_OBJECT &&
        ref == (if (self) refs.source else refs.triggering) && state.isCurrentObject(ref) &&
        state.logicalZone(ref.entityId)?.zoneType == Zone.BATTLEFIELD
    val actual = if (current) {
        val projected = state.projectedState
        if (!projected.isCreature(ref.entityId)) 0
        else if (power) projected.getPower(ref.entityId) else projected.getToughness(ref.entityId)
    } else {
        val eventSnapshot = context.triggeringLastKnownSnapshot?.takeIf { it.objectRef == ref }
        val sourceSnapshot = if (self) stack.lastKnownSourceSnapshot ?:
            state.getEntity(ref.entityId)?.get<LastKnownPermanentComponent>()?.snapshot else null
        // A later departure can overwrite the entity's fallback snapshot. It cannot supply this quantity.
        if (sourceSnapshot != null && sourceSnapshot.objectRef != ref) return null
        val snapshot = sourceSnapshot ?: eventSnapshot ?: return null
        if (snapshot.typeLine?.isCreature == false) 0
        else if (power) snapshot.power else snapshot.toughness
    } ?: return null
    val checkpoint = if (current) QuantityCheckpoint.CURRENT_PROJECTED else QuantityCheckpoint.DEPARTING_BATTLEFIELD_OBJECT
    return TriggeredQuantityObservation(actionId, path, stackObject, ref, checkpoint, actual)
}
