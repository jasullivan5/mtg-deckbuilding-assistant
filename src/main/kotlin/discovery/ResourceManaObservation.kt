package dev.mtg.assistant.discovery

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.mechanics.mana.ManaUnit
import com.wingedsheep.engine.mechanics.mana.SpentMana
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.TokenComponent
import com.wingedsheep.engine.state.components.player.ManaPoolComponent
import com.wingedsheep.engine.state.components.stack.SpellOnStackComponent
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Subtype
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import kotlinx.serialization.Serializable

@Serializable data class TreasureArrival(
    val productionFactId: String, val controller: EntityId, val owner: EntityId,
    val resource: ObjectRef, val arrival: ZoneChangeEvent, val triggeredProduction: NativeDeathTrace
)

/** Bind the root creation operation to the already verified death-trigger resolution. */
fun TreasureProduction.observeArrival(trace: NativeDeathTrace, after: GameState): TreasureArrival? {
    val trigger = trace.trigger
    val resolution = trace.resolution ?: return null
    val controller = trigger.controller ?: return null
    if (verdict != Verdict.MATCH || trace.payment.verdict != Verdict.MATCH || trigger.verdict != Verdict.MATCH ||
        resolution.verdict != Verdict.MATCH || trigger.stack?.entityId != resolution.resolved?.abilityEntityId ||
        fact.actionId != trigger.responderActionId || outcomes.none { it.factId == fact.id && it.kind == OutcomeKind.CREATE_TOKEN } ||
        fact.path != "${trigger.responderActionId.substringAfterLast('|')}.effect") return null
    val arrival = resolution.outcomes.filterIsInstance<ZoneChangeEvent>().singleOrNull {
        it.fromZone == null && it.toZone == Zone.BATTLEFIELD && it.oldObject == null &&
            it.ownerId == controller && it.newObject?.let(after::isCurrentObject) == true &&
            after.hasNativeTreasure(it.entityId) && after.projectedState.getController(it.entityId) == controller
    } ?: return null
    return TreasureArrival(fact.id, controller, arrival.ownerId, checkNotNull(arrival.newObject), arrival, trace)
}

@Serializable data class TreasureConsumption(
    val activation: AbilityActivatedEvent, val tap: TappedEvent,
    val sacrifice: PermanentsSacrificedEvent, val departure: ZoneChangeEvent
)

@Serializable data class TreasureManaProduction(
    val color: Color, val unit: ManaUnit?, val added: ManaAddedEvent, val resolved: ManaAbilityResolvedEvent,
    val turn: Int, val step: Step
)

@Serializable data class TreasureUse(
    val creation: TreasureArrival, val payer: EntityId, val availability: Verdict,
    val consumption: TreasureConsumption? = null, val production: TreasureManaProduction? = null,
    val reason: String
)

private fun GameState.hasNativeTreasure(id: EntityId): Boolean {
    val entity = getEntity(id) ?: return false
    return entity.has<TokenComponent>() && entity.get<CardComponent>()?.cardDefinitionId == treasureDefinition.name &&
        projectedState.getTypes(id).any { it.equals("Artifact", ignoreCase = true) } &&
        projectedState.getSubtypes(id).any { it.equals("Treasure", ignoreCase = true) }
}

internal fun GameState.resourceManaPool(player: EntityId) =
    getEntity(player)?.get<ManaPoolComponent>() ?: ManaPoolComponent()

/** The slice covers one activation and, if needed, its native color decision. */
fun TreasureArrival.observeUse(before: GameState, after: GameState, action: ActivateAbility,
    events: List<GameEvent>, services: EngineServices): TreasureUse {
    val payer = action.playerId
    val id = resource.entityId
    fun unsupported(reason: String) = TreasureUse(this, payer, Verdict.UNKNOWN, reason = reason)
    if (action.sourceId != id || action.abilityId != treasureAbility.id ||
        services.cardRegistry.getCard(treasureDefinition.name)?.script?.activatedAbilities?.singleOrNull() != treasureAbility)
        return unsupported("The action does not bind the native Treasure ability")
    if (!before.isCurrentObject(resource) || before.logicalZone(id)?.zoneType != Zone.BATTLEFIELD ||
        before.projectedState.getController(id) != payer)
        return TreasureUse(this, payer, Verdict.NO_MATCH, reason = "Expected battlefield generation or payer control is unavailable")
    if (!before.hasNativeTreasure(id)) return unsupported("Projected resource characteristics are unresolved")
    val activation = events.filterIsInstance<AbilityActivatedEvent>().singleOrNull {
        it.sourceId == id && it.controllerId == payer && it.costsTap && it.isManaAbility && it.abilityEntityId == null
    } ?: return unsupported("Accepted off-stack activation is unproven")
    val tap = events.filterIsInstance<TappedEvent>().singleOrNull { it.entityId == id }
    val sacrifice = events.filterIsInstance<PermanentsSacrificedEvent>().singleOrNull {
        it.playerId == payer && it.permanentIds == listOf(id)
    }
    val departure = events.filterIsInstance<ZoneChangeEvent>().singleOrNull {
        it.oldObject == resource && it.fromZone == Zone.BATTLEFIELD && it.isBattlefieldDeparture &&
            it.ownerId == owner && it.lastKnown?.controllerId == payer
    }
    if (tap == null || sacrifice == null || departure == null || after.isCurrentObject(resource))
        return TreasureUse(this, payer, Verdict.MATCH, reason = "Native cost attribution is unresolved")
    val consumed = TreasureConsumption(activation, tap, sacrifice, departure)
    val added = events.filterIsInstance<ManaAddedEvent>().singleOrNull { it.sourceId == id && it.playerId == payer }
    val resolved = events.filterIsInstance<ManaAbilityResolvedEvent>().singleOrNull {
        it.sourceId == id && it.playerId == payer && it.amount == 1
    }
    val oldPool = before.resourceManaPool(payer)
    val newPool = after.resourceManaPool(payer)
    val unit = newPool.manaUnits.singleOrNull { it.source.sourceId == id }
    val color = added?.coloredAmounts()?.entries?.singleOrNull { it.value == 1 }?.key
    val tagged = unit?.takeIf { it.color == color && Subtype("Treasure") in it.source.subtypes &&
        newPool.manaUnits.removing(oldPool.manaUnits) == listOf(it) && oldPool.manaUnits.none { entry -> entry.source.sourceId == id } }
    val production = if (added != null && added.total == 1 && resolved != null && color != null &&
        (action.manaColorChoice == null || action.manaColorChoice == color) &&
        newPool.total == oldPool.total + 1 && before.turnNumber == after.turnNumber && before.step == after.step &&
        newPool.coloredAmounts().getValue(color) == oldPool.coloredAmounts().getValue(color) + 1)
        TreasureManaProduction(color, tagged, added, resolved, after.turnNumber, after.step) else null
    return TreasureUse(this, payer, Verdict.MATCH, consumed, production,
        when {
            production == null -> "Native mana production is unresolved"
            production.unit == null -> "Native mana production observed; the pool unit is unresolved"
            else -> "Native sacrifice and one colored source-tagged unit observed"
        })
}

@Serializable data class ManaPaymentObservation(
    val requirement: ManaRequirement, val payer: EntityId, val accepted: Verdict, val attribution: Verdict,
    val before: ManaPoolComponent, val after: ManaPoolComponent, val reason: String,
    val cast: SpellCastEvent? = null, val spent: ManaSpentEvent? = null, val stack: ObjectRef? = null,
    val contributingTreasures: List<ObjectRef> = emptyList(), val separateSacrifices: List<PermanentsSacrificedEvent> = emptyList(),
    val separateDepartures: List<ZoneChangeEvent> = emptyList()
)

@Serializable data class ManaConsumerResolution(val event: ResolvedEvent, val outcomes: List<GameEvent>)

@Serializable data class ManaEmptyingObservation(
    val player: EntityId, val beforeStep: Step, val afterStep: Step,
    val before: ManaPoolComponent, val after: ManaPoolComponent, val unusedTreasure: ObjectRef
)

@Serializable data class ResourceManaTrace(
    val scenario: String, val resources: List<TreasureUse>, val payment: ManaPaymentObservation,
    val resolution: ManaConsumerResolution? = null, val emptying: ManaEmptyingObservation? = null
)
@Serializable data class ResourceManaReceipt(val application: String, val engine: String, val traces: List<ResourceManaTrace>)

/** A second checkpoint, with the witnessed spell alone resolving from the top of the stack. */
fun ManaPaymentObservation.observeResolution(before: GameState, after: GameState,
    events: List<GameEvent>): ManaConsumerResolution? {
    val spell = stack ?: return null
    if (accepted != Verdict.MATCH || before.stack.lastOrNull() != spell.entityId ||
        !before.isCurrentObject(spell) || after.isCurrentObject(spell) || spell.entityId in after.stack) return null
    val resolved = events.filterIsInstance<ResolvedEvent>().singleOrNull { it.entityId == spell.entityId } ?: return null
    return ManaConsumerResolution(resolved, events.filter { it is CardsDrawnEvent || it is LifeChangedEvent })
}

/** Attribute completed ordinary FromPool casts using event evidence and an exact, fully tagged unit delta. */
fun ManaRequirement.observeCast(before: GameState, action: CastSpell, result: ExecutionResult,
    resources: List<TreasureUse>, services: EngineServices): ManaPaymentObservation {
    val payer = action.playerId
    val old = before.resourceManaPool(payer)
    val remaining = result.state.resourceManaPool(payer)
    fun observation(accepted: Verdict, reason: String) =
        ManaPaymentObservation(this, payer, accepted, Verdict.UNKNOWN, old, remaining, reason)
    val definition = before.getEntity(action.cardId)?.get<CardComponent>()?.let {
        services.cardRegistry.getCard(it.cardDefinitionId)
    }
    if (definition == null || this !in manaRequirements(definition) || activation != null ||
        action.paymentStrategy != PaymentStrategy.FromPool || action.alternativePayment != null || action.useAlternativeCost ||
        action.castFaceDown || action.castPrototyped || action.xValue != null || action.declaredCostSlot != null ||
        before.logicalZone(action.cardId)?.zoneType != Zone.HAND)
        return observation(Verdict.UNKNOWN, "The submitted cast is outside the bounded printed payment snapshot")
    if (result.outcome is Outcome.Rejected) return observation(Verdict.NO_MATCH, checkNotNull(result.error))
    if (result.outcome !is Outcome.Done) return observation(Verdict.UNKNOWN, "Native payment has not completed")
    val cast = result.events.filterIsInstance<SpellCastEvent>().singleOrNull {
        it.casterId == payer && it.spellEntityId == action.cardId
    }
    val stack = result.state.objectRef(action.cardId)?.takeIf {
        result.state.stack.contains(it.entityId) && !before.isCurrentObject(it) &&
            result.state.getEntity(it.entityId)?.get<SpellOnStackComponent>()?.casterId == payer
    }
    if (cast == null || stack == null) return observation(Verdict.UNKNOWN, "Exact native cast/stack placement is unresolved")
    val spent = result.events.filterIsInstance<ManaSpentEvent>().singleOrNull { it.playerId == payer }
    val sacrifices = result.events.filterIsInstance<PermanentsSacrificedEvent>().filter { it.playerId == payer }
    val victims = sacrifices.flatMap { it.permanentIds }.mapNotNull(before::objectRef).toSet()
    val departures = result.events.filterIsInstance<ZoneChangeEvent>().filter {
        it.fromZone == Zone.BATTLEFIELD && it.oldObject?.let(victims::contains) == true
    }
    val paid = observation(Verdict.MATCH, "Native cast established; exact resource contribution is unresolved")
        .copy(cast = cast, spent = spent, stack = stack, separateSacrifices = sacrifices, separateDepartures = departures)
    if (spent == null || spent.total != cost.cmc || contribution(null) != Verdict.MATCH ||
        !SpentMana(spent.white, spent.blue, spent.black, spent.red, spent.green, spent.colorless).couldPay(cost) ||
        old.restrictedMana.isNotEmpty() || remaining.restrictedMana.isNotEmpty() ||
        result.events.any { it is ManaAddedEvent && it.playerId == payer } ||
        before.turnNumber != result.state.turnNumber || before.step != result.state.step) return paid
    val removed = old.manaUnits.removing(remaining.manaUnits)
    val spentAmounts = spent.coloredAmounts()
    val spentByColor = spentAmounts.filterValues { it > 0 }
    val oldAmounts = old.coloredAmounts()
    val remainingAmounts = remaining.coloredAmounts()
    val exact = spent.colorless == 0 && removed.none { it.source.isSnow } &&
        old.total - remaining.total == spent.total && remaining.manaUnits.removing(old.manaUnits).isEmpty() &&
        removed.groupingBy { it.color }.eachCount() == spentByColor &&
        spentByColor.keys.all { color -> oldAmounts[color] == old.manaUnits.count { it.color == color } } &&
        Color.entries.all { oldAmounts.getValue(it) - remainingAmounts.getValue(it) == spentAmounts[it] } &&
        removed.map { it.source.sourceId }.toSet() == cast.spentManaSourceIds
    if (!exact) return paid
    val attributed = mutableListOf<ObjectRef>()
    for (unit in removed.filter { Subtype("Treasure") in it.source.subtypes }) {
        val resource = resources.singleOrNull {
            it.payer == payer && it.creation.resource.entityId == unit.source.sourceId &&
                it.production?.unit == unit && it.production.turn == before.turnNumber &&
                it.production.step == before.step && it.consumption?.departure?.oldObject == it.creation.resource &&
                before.objectRef(it.creation.resource.entityId) == null
        } ?: return paid
        attributed += resource.creation.resource
    }
    if (attributed.distinct().size != attributed.size) return paid
    return paid.copy(attribution = if (attributed.isEmpty()) Verdict.NO_MATCH else Verdict.MATCH,
        contributingTreasures = attributed, reason = "Exact native spent units agree with the cast's recorded source IDs")
}

private fun <T> List<T>.removing(other: List<T>): List<T> {
    val remaining = other.toMutableList()
    return filter { !remaining.remove(it) }
}

private fun colored(white: Int, blue: Int, black: Int, red: Int, green: Int) =
    mapOf(Color.WHITE to white, Color.BLUE to blue, Color.BLACK to black, Color.RED to red, Color.GREEN to green)

private fun ManaAddedEvent.coloredAmounts() = colored(white, blue, black, red, green)
private fun ManaSpentEvent.coloredAmounts() = colored(white, blue, black, red, green)
private fun ManaPoolComponent.coloredAmounts() = colored(white, blue, black, red, green)
