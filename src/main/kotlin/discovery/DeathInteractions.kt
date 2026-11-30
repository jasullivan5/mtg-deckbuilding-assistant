package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.scripting.*
import com.wingedsheep.sdk.scripting.costs.CostAtom
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.decodeFromJsonElement

@Serializable enum class DeathResponderController { SAME, OPPONENT }
@Serializable enum class DeathSubject { ANY, PRODUCER, RESPONDER, OTHER }
@Serializable enum class DeathToken { ANY, TOKEN, NONTOKEN }
@Serializable enum class DeathOwner { ANY, PAYER, OPPONENT }

/** Relative to the payer. OPPONENT means the other player in the bounded two-player model. */
@Serializable data class DeathPairConditions(
    val responderController: DeathResponderController = DeathResponderController.SAME,
    val subject: DeathSubject = DeathSubject.ANY,
    val token: DeathToken = DeathToken.ANY,
    val owner: DeathOwner = DeathOwner.ANY
)

@Serializable data class DeathProducer(val action: ActionEvidence, val payment: MechanicalFact, val sourceIsCreature: Boolean?)
@Serializable data class DeathResponder(val action: ActionEvidence, val event: EventContext, val outcomes: List<EventOutcome>)
@Serializable data class DeathInteraction(
    val producer: DeathProducer, val responder: DeathResponder, val conditions: DeathPairConditions,
    val verdict: Verdict, val decisions: List<Decision>, val witnesses: List<DeathPairConditions>
)

private val activatedPath = Regex("script\\.activatedAbilities\\[(\\d+)]")
private val triggeredPath = Regex("script\\.triggeredAbilities\\[(\\d+)]")
internal fun ActionEvidence.activatedIndex() = activatedPath.matchEntire(path)?.groupValues?.get(1)?.toIntOrNull()
internal fun ActionEvidence.triggeredIndex() = triggeredPath.matchEntire(path)?.groupValues?.get(1)?.toIntOrNull()

internal fun deathProducers(card: CardDefinition, walk: PathwayExtractor): List<DeathProducer> {
    val actions = walk.actions.associateBy { it.id }
    return walk.facts.mapNotNull { fact ->
        if (fact.kind != FactKind.SACRIFICE) return@mapNotNull null
        val action = actions[fact.actionId] ?: return@mapNotNull null
        DeathProducer(action,fact,card.isCreature.takeIf { action.face == "front" })
    }
}

internal fun deathResponders(card: CardDefinition, walk: PathwayExtractor): List<DeathResponder> {
    val outcomes = walk.eventOutcomes.groupBy { it.actionId }
    return walk.actions.mapNotNull { action ->
        if (action.triggeredIndex() == null) return@mapNotNull null
        val rule = nativeJson.decodeFromJsonElement(TriggeredAbility.serializer(),action.native)
        val linked = outcomes[action.id].orEmpty()
        val event = linked.firstOrNull()?.event ?: EventContext(rule.trigger,rule.binding,rule.activeZones,
            action.face == "front" && card.isCreature,action.native,Verdict.UNKNOWN,action.prerequisites)
        // Keep potential but uninterpreted death patterns. Other triggers are outside this population.
        val zone = rule.trigger as? EventPattern.ZoneChangeEvent
        if (zone != null && (zone.from != null && zone.from != Zone.BATTLEFIELD ||
                zone.to != null && zone.to != Zone.GRAVEYARD)) return@mapNotNull null
        if (zone == null && eventIntersection(event,ZoneEventRequirement(Zone.BATTLEFIELD,Zone.GRAVEYARD)) == Verdict.NO_MATCH)
            return@mapNotNull null
        DeathResponder(action,event,linked)
    }
}

internal fun DeathProducer.ability() = nativeJson.decodeFromJsonElement(ActivatedAbility.serializer(),action.native)
internal fun DeathResponder.ability() = nativeJson.decodeFromJsonElement(TriggeredAbility.serializer(),action.native)

internal fun DeathProducer.supportedPayment(): Verdict {
    if (action.face != "front" || action.activatedIndex() == null || payment.costOrEffect != "ACTIVATION_COST")
        return Verdict.UNKNOWN
    val rule = ability()
    if (rule.activateFromZone != Zone.BATTLEFIELD || rule.isManaAbility ||
        ActivationRestriction.AnyPlayerMay in rule.restrictions) return Verdict.UNKNOWN
    val route = when (val cost = rule.cost) {
        AbilityCost.SacrificeSelf -> payment.path == "${action.path}.cost" &&
            payment.cardEntry?.sourceCreatureAtArrival == Verdict.MATCH
        is AbilityCost.Atom -> (cost.atom as? CostAtom.Sacrifice)?.count == 1 &&
            payment.path == "${action.path}.cost.atom"
        else -> false
    }
    if (!route) return Verdict.UNKNOWN
    return payment.compatible(FactConstraints(creature=true,from=Zone.BATTLEFIELD,to=Zone.GRAVEYARD,
        sourceController=Controller.YOU))
}

internal fun DeathResponder.boundedEvent(): Verdict {
    if (action.face != "front" || event.activeZones != setOf(Zone.BATTLEFIELD) ||
        event.binding !in setOf(TriggerBinding.SELF,TriggerBinding.ANY,TriggerBinding.OTHER))
        return Verdict.UNKNOWN
    val zone = event.trigger as? EventPattern.ZoneChangeEvent ?: return Verdict.UNKNOWN
    if (zone.excludeSacrifice) return Verdict.NO_MATCH
    if (zone.requireCraftMaterial || zone.requireEmergeSacrifice) return Verdict.UNKNOWN
    if (!zone.filter.hasBoundControllers()) return Verdict.UNKNOWN
    return if (zone.from == Zone.BATTLEFIELD && zone.to == Zone.GRAVEYARD) event.confidence
    else if (zone.from != null && zone.from != Zone.BATTLEFIELD || zone.to != null && zone.to != Zone.GRAVEYARD)
        Verdict.NO_MATCH else Verdict.UNKNOWN
}

/** Target-relative controllers need announcement context beyond the event's two player roles. */
private fun GameObjectFilter.hasBoundControllers(): Boolean {
    fun supported(predicate: ControllerPredicate?): Boolean = when (predicate) {
        null, ControllerPredicate.ControlledByAny, ControllerPredicate.ControlledByYou,
        ControllerPredicate.ControlledByOpponent, ControllerPredicate.OwnedByYou,
        ControllerPredicate.OwnedByOpponent -> true
        is ControllerPredicate.And -> predicate.predicates.all(::supported)
        is ControllerPredicate.Or -> predicate.predicates.all(::supported)
        is ControllerPredicate.Not -> supported(predicate.predicate)
        else -> false
    }
    return supported(controllerPredicate) && anyOf.all { it.hasBoundControllers() }
}

/** Join only two explicitly selected declarations. Use one token/owner assignment on both sides. */
fun evaluateDeathInteraction(producer: DeathProducer, responder: DeathResponder,
    conditions: DeathPairConditions = DeathPairConditions(), explain: Boolean = false): DeathInteraction {
    val pay = producer.supportedPayment()
    val trigger = responder.boundedEvent()
    val sourcePayment = pay == Verdict.MATCH && producer.ability().cost == AbilityCost.SacrificeSelf
    val samePlayer = conditions.responderController == DeathResponderController.SAME
    val subjects = if (conditions.subject == DeathSubject.ANY) listOf(DeathSubject.PRODUCER,DeathSubject.RESPONDER,DeathSubject.OTHER)
        else listOf(conditions.subject)
    val tokens = if (conditions.token == DeathToken.ANY) listOf(DeathToken.TOKEN,DeathToken.NONTOKEN) else listOf(conditions.token)
    val owners = if (conditions.owner == DeathOwner.ANY) listOf(DeathOwner.PAYER,DeathOwner.OPPONENT) else listOf(conditions.owner)
    val exclusions = linkedSetOf<String>()
    val evaluated = subjects.flatMap { subject -> tokens.flatMap { token -> owners.map { owner ->
        val sameCard = producer.action.card == responder.action.card
        val identityConflict = when {
            sameCard -> null
            subject == DeathSubject.RESPONDER && !samePlayer -> "The sacrifice player cannot pay with the opposing responder."
            responder.event.binding == TriggerBinding.SELF && subject != DeathSubject.RESPONDER -> "This ability requires the responder itself to die."
            responder.event.binding == TriggerBinding.OTHER && subject == DeathSubject.RESPONDER -> "This ability requires another creature to die."
            sourcePayment && subject != DeathSubject.PRODUCER -> "This payment sacrifices the producer itself."
            producer.payment.sacrificeChoice?.excludesSource == true && subject == DeathSubject.PRODUCER && pay == Verdict.MATCH ->
                "The sacrifice payment excludes the producing permanent."
            else -> null
        }
        val identity = when {
            sameCard -> Verdict.UNKNOWN
            identityConflict != null -> Verdict.NO_MATCH
            pay != Verdict.MATCH -> pay
            subject == DeathSubject.PRODUCER && producer.sourceIsCreature != true -> Verdict.UNKNOWN
            subject == DeathSubject.RESPONDER && !responder.event.sourceIsCreature -> Verdict.UNKNOWN
            else -> Verdict.MATCH
        }
        val status = if (token == DeathToken.TOKEN) TokenStatus.TOKEN else TokenStatus.NONTOKEN
        val payerOwns = owner == DeathOwner.PAYER
        val payerOwner = if (payerOwns) Controller.YOU else Controller.OPPONENT
        val responderOwner = if (payerOwns == samePlayer) Controller.YOU else Controller.OPPONENT
        val eventController = if (samePlayer) Controller.YOU else Controller.OPPONENT
        val filter = producer.payment.compatible(FactConstraints(creature=true,token=status,owner=payerOwner,sourceController=Controller.YOU))
        val eventRequirement = ZoneEventRequirement(Zone.BATTLEFIELD,Zone.GRAVEYARD,
            controller=eventController,token=status,owner=responderOwner)
        val event = eventIntersection(responder.event,eventRequirement)
        if (explain) {
            identityConflict?.let(exclusions::add)
            if (trigger == Verdict.NO_MATCH) exclusions += "This trigger excludes the sacrifice or required departure."
            if (filter == Verdict.NO_MATCH) exclusions += "This creature assignment fails the native sacrifice filter."
            if (event == Verdict.NO_MATCH) {
                val reasons = listOfNotNull(
                    "The trigger excludes this token status.".takeIf { eventIntersection(responder.event,eventRequirement.copy(token=null)) != Verdict.NO_MATCH },
                    "The dying creature's controller fails the trigger requirement.".takeIf { eventIntersection(responder.event,eventRequirement.copy(controller=null)) != Verdict.NO_MATCH },
                    "The dying creature's owner fails the trigger requirement.".takeIf { eventIntersection(responder.event,eventRequirement.copy(owner=null)) != Verdict.NO_MATCH })
                exclusions += reasons.ifEmpty { listOf("This death assignment fails the native event filter.") }
            }
        }
        val printedToken = if (subject != DeathSubject.OTHER && token == DeathToken.TOKEN) Verdict.UNKNOWN else Verdict.MATCH
        conditions.copy(subject=subject,token=token,owner=owner) to all(listOf(pay,trigger,identity,filter,event,printedToken))
    } } }
    val joined = any(evaluated.map { it.second })
    return DeathInteraction(producer,responder,conditions,joined,listOf(
        Decision("sacrifice-payment",pay,"MECHANICAL","One bounded native activation payment; the controlled creature must actually reach its owner's graveyard"),
        Decision("responder-event",trigger,"MECHANICAL","Battlefield death binding, filter and detection restrictions"),
        Decision("shared-event",joined,"MECHANICAL","Payer and responder controller are independent; verify target legality, actual payment, destination, detection, stack placement and resolution separately")
    ) + if (explain && joined == Verdict.NO_MATCH) exclusions.map { Decision("exclusion",Verdict.NO_MATCH,"MECHANICAL",it) }
        else emptyList(),evaluated.filter { it.second == Verdict.MATCH }.map { it.first })
}
