package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.filters.unified.TargetFilter
import com.wingedsheep.sdk.scripting.targets.*
import com.wingedsheep.sdk.scripting.effects.SelectionMode
import com.wingedsheep.sdk.scripting.effects.Chooser
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import com.wingedsheep.engine.core.GameEvent
import com.wingedsheep.engine.core.ZoneChangeEvent
import com.wingedsheep.engine.core.ZoneTransitionCause
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.OwnerComponent

/** Alternative clauses belong to ONE requirement. Neither selection nor movement is asserted. */
@Serializable data class UnionTarget(
    val actionId: String, val requirementIndex: Int, val binding: String?,
    val requirement: TargetObject, val clauses: List<TargetFilter>,
    val minimum: Int, val maximum: Int?, val checkpoint: String,
    val support: Verdict, val unresolved: List<String>,
    val operationPaths: List<String> = emptyList(), val movementFactIds: List<String> = emptyList())

internal fun unionTargets(actionId: String, targets: List<TargetRequirement>, checkpoint: String): List<UnionTarget> =
    targets.mapIndexedNotNull { index, raw ->
        val t = raw as? TargetObject ?: return@mapIndexedNotNull null
        if (!t.filter.isUnion) return@mapIndexedNotNull null
        val problems = listOfNotNull(
            if (targets.size != 1 || t.count != 1 || t.unlimited || t.dynamicMaxCount != null || t.dynamicMinCount != null)
                "Only one fixed object-target requirement is supported" else null,
            if (t.chooser != TargetChooser.Controller) "Chooser requires additional binding" else null,
            // Retain all native correlated restrictions rather than interpreting their English.
            if (nativeJson.encodeToJsonElement(TargetRequirement.serializer(), t).jsonObject.keys.any {
                    it !in setOf("type", "count", "minCount", "optional", "filter", "id", "chooser", "descriptionOverride")
                }) "Additional target restriction requires native validation" else null)
        UnionTarget(actionId,index,t.id,t,t.filter.clauses(),t.effectiveMinCount,
            t.count.takeUnless { t.unlimited || t.dynamicMaxCount != null },checkpoint,
            if (problems.isEmpty()) Verdict.MATCH else Verdict.UNKNOWN,problems)
    }

@Serializable data class UnionSelectedObject(val objectRef: ObjectRef, val current: Boolean,
    val sourceZone: Zone?, val zonePlayer: EntityId?, val owner: EntityId?, val controller: EntityId?,
    val zoneClauseIndices: List<Int>)

@Serializable data class UnionSelectionObservation(val actionId: String, val requirementIndex: Int,
    val checkpoint: String, val subjects: List<UnionSelectedObject>, val countCompatibility: Verdict,
    val sourceZoneCompatibility: Verdict, val nativeLegality: Verdict = Verdict.UNKNOWN,
    val scope: String = "Current selected generations and permitted source-zone clauses only. Native target validation owns filters, restrictions, choices and resolution legality; this observation establishes neither successful movement nor a future return.")

/** Observe immediately at selection, using objects from the native selection transaction.
 * An old generation is never recaptured through its entity ID. No targeting solver is added. */
fun UnionTarget.observeSelection(state: GameState, selected: List<ObjectRef>): UnionSelectionObservation {
    val subjects=selected.map { ref ->
        val current=state.isCurrentObject(ref)
        val key=state.logicalZone(ref.entityId).takeIf { current }
        val entity=state.getEntity(ref.entityId).takeIf { current }
        UnionSelectedObject(ref,current,key?.zoneType,key?.ownerId,
            entity?.get<OwnerComponent>()?.playerId ?: entity?.get<CardComponent>()?.ownerId,
            if(key?.zoneType==Zone.BATTLEFIELD) state.projectedState.getController(ref.entityId) else null,
            clauses.indices.filter { clauses[it].zone==key?.zoneType })
    }
    return UnionSelectionObservation(actionId,requirementIndex,checkpoint,subjects,
        if(maximum==null) Verdict.UNKNOWN else if(selected.size in minimum..maximum) Verdict.MATCH else Verdict.NO_MATCH,
        if(subjects.isEmpty()) Verdict.NO_MATCH else if(subjects.all { it.current && it.zoneClauseIndices.isNotEmpty() }) Verdict.MATCH else Verdict.UNKNOWN)
}

@Serializable enum class CollectionMembership { GATHERED, SELECTED, MATCHING, COMPLEMENT, ALIAS, NATIVE_MOVED_RESULT, RETAINED_INPUT }

/** An action-local, versioned binding. Zero is always a possible structural membership count. */
@Serializable data class CollectionStage(
    val id: String, val actionId: String, val path: String, val variable: String,
    val membership: CollectionMembership, val inputId: String?, val minimum: Int = 0,
    val maximum: Int?, val sourceZone: Zone?, val destinationZone: Zone?,
    val movementFactIds: List<String>,
    val prerequisites: List<String>, val support: Verdict, val unresolved: List<String>,
    val selection: SelectionMode? = null, val chooser: Chooser? = null,
    val identity: String = "Original cards are related only through native transitions; each zone transition creates a new ObjectRef generation. Native stored IDs alone do not establish current membership or arrival.")

@Serializable data class CollectionUse(
    val actionId: String, val path: String, val variable: String, val producerId: String?,
    val consumer: String, val index: Int?, val support: Verdict, val prerequisites: List<String>,
    val unresolved: List<String>, val movementFactIds: List<String> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val requiredResultZone: Zone? = null)

@Serializable data class CollectionMemberObservation(val verdict: Verdict, val member: ObjectRef? = null)

/** Read a witnessed result, with its native index order and observed transition. The supplied state
 * is the consumer's checkpoint. A later visit cannot replace the originally arrived generation. */
fun CollectionUse.observeMovedMember(state: GameState, movement: CollectionMovementObservation,
    consumerStoredIds: List<EntityId>?): CollectionMemberObservation {
    val index = index ?: return CollectionMemberObservation(Verdict.UNKNOWN)
    val stored = boundResult(movement, consumerStoredIds) ?: return CollectionMemberObservation(Verdict.UNKNOWN)
    val id = stored.getOrNull(index) ?: return CollectionMemberObservation(Verdict.NO_MATCH)
    return observeResultSlot(state, movement, id, stored.count { it == id } == 1)
}

/** The exact ordered input to a native filter. Each slot has its own eligibility for the required
 * zone. The filter's predicate and actual selected subset still belong to native execution. */
fun CollectionUse.observeMovedMembers(state: GameState, movement: CollectionMovementObservation,
    consumerStoredIds: List<EntityId>?): List<CollectionMemberObservation>? {
    if (consumer != "FILTER" || index != null) return null
    val stored = boundResult(movement, consumerStoredIds) ?: return null
    val counts = stored.groupingBy { it }.eachCount()
    return stored.map { observeResultSlot(state, movement, it, counts[it] == 1) }
}

private fun CollectionUse.boundResult(movement: CollectionMovementObservation,
    consumerStoredIds: List<EntityId>?): List<EntityId>? =
    movement.nativeStoredIds?.takeIf {
        requiredResultZone != null && producerId == movement.stageId && support == Verdict.MATCH &&
            (movement.scope ?: movement.verdict) == Verdict.MATCH && consumerStoredIds == it
    }

private fun CollectionUse.observeResultSlot(state: GameState, movement: CollectionMovementObservation,
    id: EntityId, unique: Boolean): CollectionMemberObservation {
    val zone = requiredResultZone ?: return CollectionMemberObservation(Verdict.UNKNOWN)
    if (!unique) return CollectionMemberObservation(Verdict.UNKNOWN)
    val ref = if (movement.scope != null) {
        val member = movement.members.singleOrNull { it.input.entityId == id }
            ?: return CollectionMemberObservation(Verdict.UNKNOWN)
        when (member.outcome) {
            CollectionMoveOutcome.REDIRECTED, CollectionMoveOutcome.STALE_INPUT ->
                return CollectionMemberObservation(Verdict.NO_MATCH)
            CollectionMoveOutcome.ARRIVED -> member.transition?.takeIf { it.toZone == zone }?.newObject
            else -> null
        }
    } else {
        // Observations serialized before per-member evidence was available.
        val transition = movement.transitions.singleOrNull { it.newObject?.entityId == id }
            ?: return CollectionMemberObservation(Verdict.UNKNOWN)
        if (transition.toZone != zone) return CollectionMemberObservation(Verdict.NO_MATCH)
        transition.newObject?.takeIf { it in movement.currentArrivals }
    } ?: return CollectionMemberObservation(Verdict.UNKNOWN)
    return if (state.isCurrentObject(ref) && state.logicalZone(ref.entityId)?.zoneType == zone)
        CollectionMemberObservation(Verdict.MATCH, ref) else CollectionMemberObservation(Verdict.NO_MATCH)
}

internal fun directlyFollows(prior: String, next: String): Boolean {
    val container = prior.substringBeforeLast(".effects[", "")
    if (container.isEmpty() || next.substringBeforeLast(".effects[", "") != container) return false
    val index = prior.substringAfterLast(".effects[").removeSuffix("]").toIntOrNull() ?: return false
    return next.substringAfterLast(".effects[").removeSuffix("]").toIntOrNull() == index + 1
}

@Serializable data class CollectionMovementObservation(
    val stageId: String, val input: List<ObjectRef>, val transitions: List<ZoneChangeEvent>,
    val nativeStoredIds: List<EntityId>?, val arrived: List<ObjectRef>, val currentArrivals: List<ObjectRef>,
    val verdict: Verdict, val reason: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val scope: Verdict? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val members: List<CollectionMovementMember> = emptyList())

@Serializable enum class CollectionMoveOutcome { ARRIVED, REDIRECTED, NO_MOVEMENT_OBSERVED, STALE_INPUT, UNRESOLVED }

@Serializable data class CollectionMovementMember(
    val input: ObjectRef, val outcome: CollectionMoveOutcome, val transition: ZoneChangeEvent? = null,
    val owner: EntityId? = null, val previousController: EntityId? = null,
    val currentResult: ObjectRef? = null, val currentZoneOwner: EntityId? = null,
    val currentBattlefieldController: EntityId? = null)

/** Supply ONE movement instruction's event slice and its native result binding, when observable.
 * Raw stored IDs never establish identity: only a transition from a supplied generation can do so.
 * This observes execution; it neither computes collection membership nor executes a replacement. */
fun CollectionStage.observeMovement(state: GameState, input: List<ObjectRef>, events: List<GameEvent>,
    nativeStoredIds: List<EntityId>? = null, before: GameState? = null): CollectionMovementObservation =
    observeCollection(id, sourceZone, destinationZone, maximum, membership == CollectionMembership.NATIVE_MOVED_RESULT,
        before, state, input, events, nativeStoredIds)

/** Observe the exact movement instruction, including declarations which do not write a result.
 * Supplied events and references are from its native execution, before any later continuation. */
fun TriggeredMovement.observeCollectionMovement(inputStage: CollectionStage, before: GameState, state: GameState,
    input: List<ObjectRef>, events: List<GameEvent>, nativeStoredIds: List<EntityId>? = null): CollectionMovementObservation {
    val binding = collection
    val scoped = binding != null && binding.inputStageId == inputStage.id &&
        (nativeStoredIds == null || binding.movedResultStageId != null)
    return observeCollection(binding?.movedResultStageId ?: inputStage.id, sourceZone, requestedZone,
        binding?.maximum, scoped, before, state, input, events, nativeStoredIds)
}

private fun observeCollection(stageId: String, sourceZone: Zone?, destinationZone: Zone?, bound: Int?,
    scoped: Boolean, before: GameState?, state: GameState, input: List<ObjectRef>, events: List<GameEvent>,
    nativeStoredIds: List<EntityId>?): CollectionMovementObservation {
    val refs = input.toSet()
    val transitions = events.filterIsInstance<ZoneChangeEvent>().filter {
        it.oldObject in refs && it.transitionCause == ZoneTransitionCause.PRIMARY
    }
    val byInput = transitions.groupBy { it.oldObject }
    val scope = if (scoped && destinationZone != null &&
        bound != null && input.size <= bound && input.distinctBy { it.entityId }.size == input.size)
        Verdict.MATCH else Verdict.UNKNOWN
    val members = input.map { ref ->
        val matches = byInput[ref].orEmpty()
        val event = matches.singleOrNull()
        val result = event?.newObject
        val oldZone = before?.logicalZone(ref.entityId)?.zoneType
        val outcome = when {
            scope != Verdict.MATCH -> CollectionMoveOutcome.UNRESOLVED
            before?.isCurrentObject(ref) == false -> CollectionMoveOutcome.STALE_INPUT
            before != null && sourceZone != null && oldZone != sourceZone -> CollectionMoveOutcome.UNRESOLVED
            event == null -> if (matches.isEmpty() && state.isCurrentObject(ref))
                CollectionMoveOutcome.NO_MOVEMENT_OBSERVED else CollectionMoveOutcome.UNRESOLVED
            event.requestedDestination != destinationZone || sourceZone != null && event.fromZone != sourceZone ||
                event.lastKnown?.wasToken == true || event.fromZone == Zone.BATTLEFIELD && event.lastKnown == null ||
                event.meldedPermanent != null || result == null || result.entityId != ref.entityId || result == ref ->
                CollectionMoveOutcome.UNRESOLVED
            event.toZone != destinationZone -> CollectionMoveOutcome.REDIRECTED
            else -> CollectionMoveOutcome.ARRIVED
        }
        val moved = outcome == CollectionMoveOutcome.ARRIVED || outcome == CollectionMoveOutcome.REDIRECTED
        val current = result?.takeIf { moved && state.isCurrentObject(it) }
        val zone = current?.let { state.logicalZone(it.entityId) }
        val beforeEntity = before?.getEntity(ref.entityId)?.takeIf { before.isCurrentObject(ref) }
        CollectionMovementMember(ref, outcome, event,
            event?.ownerId?.takeIf { moved } ?: beforeEntity?.get<OwnerComponent>()?.playerId ?: beforeEntity?.get<CardComponent>()?.ownerId,
            event?.lastKnown?.controllerId?.takeIf { moved }
                ?: before?.projectedState?.getController(ref.entityId)?.takeIf { beforeEntity != null && oldZone == Zone.BATTLEFIELD },
            current, zone?.ownerId?.takeUnless { zone.zoneType == Zone.BATTLEFIELD },
            current?.let { state.projectedState.getController(it.entityId) }.takeIf { zone?.zoneType == Zone.BATTLEFIELD })
    }
    val arrivals = members.filter { it.outcome == CollectionMoveOutcome.ARRIVED }
    val observedIds = members.filter { it.outcome in setOf(CollectionMoveOutcome.ARRIVED, CollectionMoveOutcome.REDIRECTED) }
        .mapTo(hashSetOf()) { it.input.entityId }
    val complete = scope == Verdict.MATCH && members.all {
        it.input.entityId in observedIds ||
            it.outcome == CollectionMoveOutcome.NO_MOVEMENT_OBSERVED && nativeStoredIds != null && it.input.entityId !in nativeStoredIds
    } && nativeStoredIds?.let { ids -> ids.distinct().size == ids.size && ids.all { it in observedIds } } != false
    return CollectionMovementObservation(stageId, input, transitions, nativeStoredIds,
        arrivals.mapNotNull { it.transition?.newObject }, arrivals.mapNotNull { it.currentResult },
        if (complete) Verdict.MATCH else Verdict.UNKNOWN,
        "Observed only the supplied instruction and generations. An absent transition does not identify why a member failed to move.",
        scope, members)
}
