package dev.mtg.assistant.discovery

import com.wingedsheep.engine.handlers.EffectContext
import com.wingedsheep.engine.handlers.PredicateEvaluator
import com.wingedsheep.engine.handlers.effects.BattlefieldFilterUtils
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.identity.OwnerComponent
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import kotlinx.serialization.Serializable

@Serializable
enum class GroupOperationExecution { PER_MEMBER, SIMULTANEOUS_DAMAGE, GROUPED_GRAVEYARD_MOVEMENT }

/** Native filter and quantities stay at their paths in the parent action. */
@Serializable
data class GroupOperationRecipient(
    val id: String,
    val filterPath: String,
    val operationPath: String,
    val recipientPath: String,
    val operation: String,
    val population: String,
    val excludesSource: Boolean,
    val execution: GroupOperationExecution,
    val quantityPaths: List<String>,
    val factIds: List<String> = emptyList(),
    val checkpoint: String = "PROJECTED_BATTLEFIELD_AT_ITERATION_ENTRY"
)

@Serializable
data class GroupCounterRecipient(val operationId: String, val population: String, val context: Verdict)

private fun ForEachEffect.boundedGroup(tokenStatus: Boolean = false): IterationSpace.Group? {
    val group = space as? IterationSpace.Group ?: return null
    if (!boundedBattlefieldGroup(group.filter, tokenStatus = tokenStatus)) return null
    val target = when (val body = body) {
        is AddCountersEffect -> body.target
        is AddDynamicCountersEffect -> body.target
        is DealDamageEffect -> body.target
        is ModifyStatsEffect -> body.target
        is MoveToZoneEffect -> body.target
        is TapUntapEffect -> body.target
        else -> body.keywordInstruction()?.target ?: return null
    }
    return group.takeIf { target == EffectTarget.IterationEntity }
}

internal fun groupOperationRecipient(effect: ForEachEffect, actionId: String, path: String,
    tokenStatus: Boolean = false): GroupOperationRecipient? {
    val space = effect.boundedGroup(tokenStatus) ?: return null
    val body = effect.body
    val operation = "$path.body"
    val execution = when {
        body is DealDamageEffect -> GroupOperationExecution.SIMULTANEOUS_DAMAGE
        body is MoveToZoneEffect && body.destination == Zone.GRAVEYARD -> GroupOperationExecution.GROUPED_GRAVEYARD_MOVEMENT
        else -> GroupOperationExecution.PER_MEMBER
    }
    val quantities = when (body) {
        is AddCountersEffect -> listOf("count")
        is DealDamageEffect, is AddDynamicCountersEffect -> listOf("amount")
        is ModifyStatsEffect -> listOf("powerModifier", "toughnessModifier")
        else -> emptyList()
    }
    val filter = space.filter.baseFilter
    val description = filter.copy(controllerPredicate = null).description
    val controller = when (filter.controllerPredicate) {
        ControllerPredicate.ControlledByYou -> " you control"
        ControllerPredicate.ControlledByOpponent -> " an opponent controls"
        else -> ""
    }
    return GroupOperationRecipient("$actionId|$operation|GROUP_RECIPIENT", "$path.space.filter",
        operation, "$operation.target", body.javaClass.simpleName, description + controller,
        space.filter.excludeSelf, execution, quantities.map { "$operation.$it" })
}

internal data class GroupMemberAtEntry(val ref: ObjectRef, val controller: EntityId?, val owner: EntityId?)

/** The supplied state and native context must be at loop entry. This records membership only.
 * Later per-item execution can use a different generation and can fail independently. */
internal fun groupMembersAtEntry(
    state: GameState, effect: ForEachEffect, context: EffectContext, predicates: PredicateEvaluator
): List<GroupMemberAtEntry>? {
    val space = effect.boundedGroup() ?: return null
    val members = BattlefieldFilterUtils.resolveGroup(state, space.filter, context, predicates)
    return members.map { id ->
        val ref = state.objectRef(id) ?: return null
        GroupMemberAtEntry(ref, state.projectedState.getController(id), state.getEntity(id)?.get<OwnerComponent>()?.playerId)
    }
}
