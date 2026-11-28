package dev.mtg.assistant.discovery

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.TokenComponent
import com.wingedsheep.engine.state.components.stack.*
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AbilityCost
import com.wingedsheep.sdk.scripting.AbilityIdentity
import kotlinx.serialization.Serializable

@Serializable data class DeathPaymentObservation(
    val verdict: Verdict, val reason: String, val producerFactId: String,
    val source: ObjectRef? = null, val payer: EntityId? = null, val activationStack: ObjectRef? = null,
    val sacrifice: PermanentsSacrificedEvent? = null, val departure: ZoneChangeEvent? = null
)

@Serializable data class DeathTriggerObservation(
    val verdict: Verdict, val reason: String, val responderActionId: String, val source: ObjectRef,
    val controller: EntityId? = null, val stack: ObjectRef? = null, val placement: AbilityTriggeredEvent? = null,
    val targets: TargetsComponent? = null, val conditions: DeathPairConditions? = null,
    val stackAtPlacement: List<ObjectRef> = emptyList()
)

/** The action and event slice must be from one native activation and its immediate trigger placement. */
fun DeathProducer.observePayment(before: GameState, after: GameState, actionTaken: ActivateAbility,
    events: List<GameEvent>, services: EngineServices): DeathPaymentObservation {
    fun unknown(reason: String) = DeathPaymentObservation(Verdict.UNKNOWN,reason,payment.id)
    if (supportedPayment() != Verdict.MATCH) return unknown("Activation payment shape is unresolved")
    val rule = ability()
    val source = before.objectRef(actionTaken.sourceId) ?: return unknown("Missing source generation")
    val sourceCard = before.getEntity(source.entityId)?.get<CardComponent>() ?: return unknown("Missing source identity")
    val definition = services.cardRegistry.getCard(sourceCard.cardDefinitionId)
    val rules = definition?.script?.activatedAbilities.orEmpty()
    if (definition?.name != action.card || rules.getOrNull(action.activatedIndex() ?: -1) != rule ||
        rules.count { it.id == rule.id } != 1 || actionTaken.abilityId != rule.id ||
        before.projectedState.getController(source.entityId) != actionTaken.playerId)
        return unknown("Native source, activation declaration or payer does not bind")
    val activation = events.filterIsInstance<AbilityActivatedEvent>().singleOrNull {
        it.sourceId == source.entityId && it.controllerId == actionTaken.playerId && !it.isManaAbility
    } ?: return unknown("No unique accepted activation in the supplied transaction")
    val stack = activation.abilityEntityId?.let(after::objectRef) ?: return unknown("Missing activation stack generation")
    val snapshot = after.getEntity(stack.entityId)?.get<ActivatedAbilityOnStackComponent>()
    if (stack.entityId !in after.stack || before.isCurrentObject(stack) || snapshot?.activatedAbility != rule ||
        snapshot.abilityIdentity != AbilityIdentity(sourceCard.cardDefinitionId,rule.id) ||
        snapshot.objectReferences.origin != source || snapshot.controllerId != actionTaken.playerId)
        return unknown("Activated stack snapshot does not bind the exact source and rule")
    val victimId = if (rule.cost == AbilityCost.SacrificeSelf) source.entityId
        else actionTaken.costPayment?.sacrificedPermanents?.singleOrNull()
            ?: return unknown("The transaction did not supply one exact chosen payment object")
    val victim = before.objectRef(victimId) ?: return unknown("Missing payment object generation")
    val sacrificed = events.filterIsInstance<PermanentsSacrificedEvent>().singleOrNull {
        it.playerId == actionTaken.playerId && it.permanentIds == listOf(victimId)
    } ?: return unknown("No unique native sacrifice payment")
    val moved = events.filterIsInstance<ZoneChangeEvent>().singleOrNull {
        it.entityId == victimId && it.oldObject == victim && it.isBattlefieldDeparture && it.fromZone == Zone.BATTLEFIELD
    } ?: return unknown("No unique actual battlefield departure for the payment object")
    val lki = moved.lastKnown ?: return unknown("Native departure lacks last-known characteristics")
    if (lki.objectRef != victim || lki.controllerId != actionTaken.playerId ||
        lki.ownerId != moved.ownerId || before.getEntity(victimId)?.get<CardComponent>()?.ownerId != moved.ownerId)
        return unknown("Exact departure controller, owner or generation could not be established")
    val death = lki.typeLine?.isCreature?.let { it && moved.toZone == Zone.GRAVEYARD }
        ?: return unknown("Departure creature characteristics are unavailable")
    return DeathPaymentObservation(if (death) Verdict.MATCH else Verdict.NO_MATCH,
        if (death) "Native sacrifice payment produced this creature death" else "Native sacrifice departed without a qualifying creature death",
        payment.id,source,actionTaken.playerId,stack,sacrificed,moved)
}

fun DeathInteraction.observeTrigger(before: GameState, after: GameState, events: List<GameEvent>,
    payment: DeathPaymentObservation, responderRef: ObjectRef, services: EngineServices): DeathTriggerObservation {
    fun result(v: Verdict, reason: String) = DeathTriggerObservation(v,reason,responder.action.id,responderRef)
    if (payment.producerFactId != producer.payment.id || payment.source == responderRef ||
        !before.isCurrentObject(responderRef) || before.logicalZone(responderRef.entityId)?.zoneType != Zone.BATTLEFIELD)
        return result(Verdict.UNKNOWN,"Separate current responder generation is unproven")
    val cardComponent = before.getEntity(responderRef.entityId)?.get<CardComponent>()
    val definition = cardComponent?.let { services.cardRegistry.getCard(it.cardDefinitionId) }
    val rule = responder.ability()
    val rules = definition?.script?.triggeredAbilities.orEmpty()
    if (definition?.name != responder.action.card || rules.getOrNull(responder.action.triggeredIndex() ?: -1) != rule ||
        rules.count { it.id == rule.id } != 1)
        return result(Verdict.UNKNOWN,"Exact native responder declaration is unresolved")
    if (payment.verdict == Verdict.UNKNOWN) return result(payment.verdict,payment.reason)
    val moved = payment.departure ?: return result(Verdict.UNKNOWN,"Missing death event")
    val nativePayment = payment.sacrifice ?: return result(Verdict.UNKNOWN,"Missing native sacrifice event")
    if (moved !in events || nativePayment !in events)
        return result(Verdict.UNKNOWN,"The supplied transaction does not contain the witnessed payment and departure")
    val victim = moved.oldObject ?: return result(Verdict.UNKNOWN,"Missing departing object generation")
    val controller = if (victim == responderRef) moved.lastKnown?.controllerId
        else before.projectedState.getController(responderRef.entityId)
    if (controller == null || payment.payer == null || before.turnOrder.size != 2)
        return result(Verdict.UNKNOWN,"Two-player controller context is unresolved")
    val actual = DeathPairConditions(
        if (controller == payment.payer) DeathResponderController.SAME else DeathResponderController.OPPONENT,
        when (victim) {
            responderRef -> DeathSubject.RESPONDER
            payment.source -> DeathSubject.PRODUCER
            else -> DeathSubject.OTHER
        },
        if (moved.lastKnown?.wasToken == true) DeathToken.TOKEN else DeathToken.NONTOKEN,
        if (moved.ownerId == payment.payer) DeathOwner.PAYER else DeathOwner.OPPONENT
    )
    if (conditions.responderController != actual.responderController ||
        conditions.subject !in setOf(DeathSubject.ANY,actual.subject) ||
        conditions.token !in setOf(DeathToken.ANY,actual.token) || conditions.owner !in setOf(DeathOwner.ANY,actual.owner))
        return result(Verdict.UNKNOWN,"This native transaction belongs to different explicit pair conditions")
    if (payment.verdict == Verdict.NO_MATCH)
        return result(Verdict.NO_MATCH,payment.reason).copy(controller=controller,conditions=actual)
    // Native placement decides positive attribution. Structural exclusions explain a missing
    // qualifying trigger without asserting suppression or target availability for other cases.
    val producingStack = payment.activationStack ?: return result(Verdict.UNKNOWN,"Missing producing activation generation")
    val placements = events.filterIsInstance<AbilityTriggeredEvent>().mapNotNull { event ->
        val ref = event.abilityEntityId?.let(after::objectRef) ?: return@mapNotNull null
        val stack = after.getEntity(ref.entityId)?.get<TriggeredAbilityOnStackComponent>() ?: return@mapNotNull null
        if (event.sourceId == responderRef.entityId && event.controllerId == controller &&
            stack.sourceId == responderRef.entityId && stack.controllerId == controller &&
            stack.resolvingTriggeredAbility == rule && stack.granterId == null &&
            stack.objectReferences.origin == responderRef && stack.triggerContext?.triggeringOrigin == victim &&
            stack.triggerContext?.triggeringEntityId == victim.entityId && !before.isCurrentObject(ref) &&
            ref.entityId in after.stack && producingStack.entityId in after.stack &&
            after.isCurrentObject(producingStack)) ref to event else null
    }
    val placement = placements.singleOrNull()
    if (placement == null) {
        val ruledOut = evaluateDeathInteraction(producer,responder,actual).verdict == Verdict.NO_MATCH
        return result(if (placements.isEmpty() && ruledOut) Verdict.NO_MATCH else Verdict.UNKNOWN,
            if (placements.isEmpty() && ruledOut) "No bound placement and the event fails the trigger requirements"
            else "No unique native trigger placement bound to this exact death").copy(controller=controller,conditions=actual)
    }
    return DeathTriggerObservation(Verdict.MATCH,"Native trigger placement binds the exact departing and responding objects",
        responder.action.id,responderRef,controller,placement.first,placement.second,
        after.getEntity(placement.first.entityId)?.get<TargetsComponent>(),actual,after.stack.mapNotNull(after::objectRef))
}

@Serializable data class DeathResolutionObservation(val verdict: Verdict, val reason: String,
    val resolved: AbilityResolvedEvent? = null, val outcomes: List<GameEvent> = emptyList())

/** Confirm resolution separately. These events are bounded observations in the resolution
 * transaction, while the structural outcomes remain the original EventOutcome records. */
fun DeathTriggerObservation.observeResolution(before: GameState, after: GameState,
    events: List<GameEvent>): DeathResolutionObservation {
    val ref = stack
    if (verdict != Verdict.MATCH || ref == null || !before.isCurrentObject(ref) ||
        before.stack.lastOrNull() != ref.entityId || ref.entityId in after.stack)
        return DeathResolutionObservation(Verdict.UNKNOWN,"The witnessed trigger's separate resolution is unresolved")
    val snapshot = before.getEntity(ref.entityId)?.get<TriggeredAbilityOnStackComponent>()
    if (snapshot?.objectReferences?.origin != source || snapshot.controllerId != controller)
        return DeathResolutionObservation(Verdict.UNKNOWN,"Native resolving stack snapshot no longer binds")
    val resolved = events.filterIsInstance<AbilityResolvedEvent>().singleOrNull {
        it.abilityEntityId == ref.entityId && it.sourceId == source.entityId && it.controllerId == controller
    }
    if (resolved == null) {
        val fizzle = events.filterIsInstance<AbilityFizzledEvent>().singleOrNull { it.sourceId == source.entityId }
        return if (fizzle == null) DeathResolutionObservation(Verdict.UNKNOWN,"No uniquely bound successful resolution")
        else DeathResolutionObservation(Verdict.NO_MATCH,fizzle.reason)
    }
    val outcomes = events.filter {
        it is LifeChangedEvent && it.reason in setOf(LifeChangeReason.LIFE_GAIN,LifeChangeReason.LIFE_LOSS) ||
            it is CardsDrawnEvent ||
            it is ZoneChangeEvent && it.toZone == Zone.BATTLEFIELD && it.newObject?.let(after::isCurrentObject) == true &&
            before.objectRef(it.entityId) == null && after.getEntity(it.entityId)?.get<TokenComponent>() != null
    }
    return DeathResolutionObservation(Verdict.MATCH,"Native trigger resolved; observed life, draw and token arrivals are separate evidence",resolved,outcomes)
}
