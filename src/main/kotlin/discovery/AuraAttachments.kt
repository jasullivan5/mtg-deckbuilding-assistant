package dev.mtg.assistant.discovery

import com.wingedsheep.engine.core.EngineServices
import com.wingedsheep.engine.handlers.EffectContext
import com.wingedsheep.engine.handlers.PredicateContext
import com.wingedsheep.engine.handlers.PredicateEvaluator
import com.wingedsheep.engine.handlers.effects.permanent.attachments.AttachmentMover
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.battlefield.AttachedToComponent
import com.wingedsheep.engine.state.components.battlefield.AttachmentHostLeftComponent
import com.wingedsheep.engine.state.components.battlefield.GainedEnchantRestrictionComponent
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.sdk.core.Subtype
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.model.CardScript
import com.wingedsheep.sdk.scripting.*
import com.wingedsheep.sdk.scripting.conditions.Condition
import com.wingedsheep.sdk.scripting.conditions.EntityMatches
import com.wingedsheep.sdk.scripting.costs.CostAtom
import com.wingedsheep.sdk.scripting.effects.DealDamageEffect
import com.wingedsheep.sdk.scripting.filters.unified.GroupFilter
import com.wingedsheep.sdk.scripting.filters.unified.Scope
import com.wingedsheep.sdk.scripting.filters.unified.TargetFilter
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.targets.TargetObject
import com.wingedsheep.sdk.scripting.targets.TargetRequirement
import kotlinx.serialization.Serializable
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.json.JsonElement

@Serializable enum class AttachmentCheckpoint { CURRENT_ATTACHMENT, CONTINUOUS_EVALUATION, TRIGGER_DETECTION }
@Serializable enum class AttachmentOperationKind { CONTINUOUS_STATS, TRIGGERED_OPERATION, UNRESOLVED, CONTINUOUS_KEYWORD }

@Serializable data class EquipRoute(val actionId: String, val target: TargetRequirement, val manaCost: String,
    val timing: TimingRule)

/** One declaration using, granting to, or potentially referring to the host. */
@Serializable data class AttachmentDependency(
    val path: String,
    val actionId: String,
    val kind: AttachmentOperationKind,
    val checkpoint: AttachmentCheckpoint,
    val verdict: Verdict,
    val reason: String,
    val native: JsonElement,
    val stats: ModifyStats? = null,
    val eventOutcomeIds: List<String> = emptyList(),
    val timingPlayer: Player? = null,
    val triggerBinding: TriggerBinding? = null,
    val timingUsesHostController: Boolean? = null,
    val recipient: EffectTarget? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val recipientGroup: GroupFilter? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val condition: Condition? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val conditionPath: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val conditionSupport: Verdict? = null
)

/** Structural source-to-host relationship. A casting selection and a current host are separate evidence. */
@Serializable data class AttachmentRelationship(
    val actionId: String,
    val restrictionPath: String = "script.auraTarget",
    val restriction: TargetRequirement?,
    val sourceZone: Zone = Zone.BATTLEFIELD,
    val hostReference: EffectTarget = EffectTarget.EnchantedPermanent,
    val hostZone: Zone? = null,
    val support: Verdict,
    val dependencies: List<AttachmentDependency>,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val equipRoutes: List<EquipRoute> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val castManaCost: String? = null
) {
    /** Inspect a current native relationship. A remembered host must still be the same object generation. */
    internal fun observe(
        action: ActionEvidence, state: GameState, source: ObjectRef, registry: CardRegistry,
        evaluator: PredicateEvaluator, expectedHost: ObjectRef? = null
    ): AttachmentObservation {
        if (action.id != actionId || action.attachment != this) return AttachmentObservation(Verdict.UNKNOWN)
        if (!state.isCurrentObject(source) || state.logicalZone(source.entityId)?.zoneType != sourceZone)
            return AttachmentObservation(Verdict.NO_MATCH)
        if (state.getEntity(source.entityId)?.has<AttachmentHostLeftComponent>() == true)
            return AttachmentObservation(Verdict.NO_MATCH)
        if (state.getEntity(source.entityId)?.has<GainedEnchantRestrictionComponent>() == true)
            return AttachmentObservation(Verdict.UNKNOWN)
        val sourceCard = state.getEntity(source.entityId)?.get<CardComponent>() ?: return AttachmentObservation(Verdict.UNKNOWN)
        val definition = registry.getCard(sourceCard.cardDefinitionId) ?: return AttachmentObservation(Verdict.UNKNOWN)
        val equipment = hostReference == EffectTarget.EquippedCreature
        val authored = if (equipment) definition.isEquipment && equipRoutes == ordinaryEquipRoutes(action, definition.script)
            else definition.isAura && definition.script.auraTarget == restriction
        if (sourceCard.name != action.card || action.face != "front" || !authored)
            return AttachmentObservation(Verdict.UNKNOWN)
        val hostId = state.getEntity(source.entityId)?.get<AttachedToComponent>()?.targetId
            ?: return AttachmentObservation(Verdict.NO_MATCH)
        val host = state.objectRef(hostId) ?: return AttachmentObservation(Verdict.UNKNOWN)
        if (expectedHost != null && expectedHost != host) return AttachmentObservation(Verdict.NO_MATCH)
        if (support != Verdict.MATCH) return AttachmentObservation(Verdict.UNKNOWN)
        if (state.logicalZone(hostId)?.zoneType != hostZone) return AttachmentObservation(Verdict.NO_MATCH)
        val projected = state.projectedState
        val sourceController = projected.getController(source.entityId) ?: return AttachmentObservation(Verdict.UNKNOWN)
        val hostController = projected.getController(hostId) ?: return AttachmentObservation(Verdict.UNKNOWN)
        val legal = AttachmentMover.canAttach(state, evaluator, registry, source.entityId, hostId)
        return AttachmentObservation(if (legal) Verdict.MATCH else Verdict.NO_MATCH,
            source, host, sourceController, hostController)
    }
}

internal data class AttachmentObservation(
    val verdict: Verdict,
    val source: ObjectRef? = null, val host: ObjectRef? = null,
    val sourceController: EntityId? = null, val hostController: EntityId? = null,
    val checkpoint: AttachmentCheckpoint = AttachmentCheckpoint.CURRENT_ATTACHMENT
)

internal data class AttachmentPrerequisiteObservation(
    val attachment: AttachmentObservation, val activeSource: Verdict? = null,
    val hostCondition: Verdict? = null, val recipientMembership: Verdict? = null
)

/** Native observations of necessary inputs at this checkpoint. Other effects still determine the projected result. */
internal fun AttachmentRelationship.observePrerequisites(
    root: ActionEvidence, dependency: AttachmentDependency, state: GameState, services: EngineServices,
    source: ObjectRef, recipient: ObjectRef
): AttachmentPrerequisiteObservation {
    val attached = observe(root, state, source, services.cardRegistry, services.predicateEvaluator)
    val group = dependency.recipientGroup
    if (attached.verdict != Verdict.MATCH || group == null || dependency !in dependencies ||
        dependency.verdict != Verdict.MATCH) return AttachmentPrerequisiteObservation(attached)
    val definitionId = state.getEntity(source.entityId)?.get<CardComponent>()?.cardDefinitionId
    val declarationIndex = dependency.path.substringAfter("script.staticAbilities[").substringBefore(']').toIntOrNull()
    val declaration = definitionId?.let(services.cardRegistry::getCard)?.script?.staticAbilities
        ?.let { declarations -> declarationIndex?.let(declarations::getOrNull) }
    if (declaration == null || nativeJson.encodeToJsonElement(StaticAbility.serializer(), declaration) != dependency.native)
        return AttachmentPrerequisiteObservation(attached)
    val controller = checkNotNull(attached.sourceController)
    val projected = state.projectedState
    val active = !projected.hasLostAllAbilities(source.entityId)
    val gate = dependency.condition?.let {
        services.conditionEvaluator.evaluate(state, it, EffectContext(sourceId = source.entityId, controllerId = controller), projected)
    } ?: true
    val eligible = state.isCurrentObject(recipient) && state.logicalZone(recipient.entityId)?.zoneType == Zone.BATTLEFIELD &&
        if (group.scope == Scope.AttachedTo) attached.host == recipient
        else (!group.excludeSelf || recipient != source) && services.predicateEvaluator.matches(state, projected,
            recipient.entityId, group.baseFilter, PredicateContext(controllerId = controller, sourceId = source.entityId))
    fun verdict(ok: Boolean) = if (ok) Verdict.MATCH else Verdict.NO_MATCH
    return AttachmentPrerequisiteObservation(attached, verdict(active), verdict(gate), verdict(eligible))
}

internal fun attachmentRestrictionSupport(restriction: TargetRequirement?): Verdict {
    val target = restriction as? TargetObject ?: return Verdict.UNKNOWN
    return if (target == TargetObject(filter = TargetFilter.Creature) ||
        target == TargetObject(filter = TargetFilter.Creature.youControl()) ||
        target == TargetObject(filter = TargetFilter.Permanent) ||
        target == TargetObject(filter = TargetFilter.Land)) Verdict.MATCH else Verdict.UNKNOWN
}

/** Interpret existing declarations once, retaining links to the native walker's event operations. */
private fun ordinaryEquipRoutes(root: ActionEvidence, script: CardScript): List<EquipRoute> =
    script.activatedAbilities.mapIndexedNotNull { index, ability ->
        val cost = ((ability.cost as? AbilityCost.Atom)?.atom as? CostAtom.Mana)?.cost ?: return@mapIndexedNotNull null
        if (!ability.isEquipAbility || cost.hasX || ability != ActivatedAbility.equip(cost, id = ability.id))
            return@mapIndexedNotNull null
        EquipRoute("${root.id.removeSuffix("|script")}|script.activatedAbilities[$index]",
            ability.targetRequirements.single(), cost.toString(), ability.timing)
    }

internal fun attachmentRelationship(
    root: ActionEvidence, script: CardScript, equipment: Boolean, creature: Boolean, castManaCost: String
): AttachmentRelationship {
    val routes = if (equipment) ordinaryEquipRoutes(root, script) else emptyList()
    val support = if (equipment) {
        if (!creature && routes.isNotEmpty() && script.staticAbilities.none { it is EquipmentAttachRestriction ||
            it is ConditionalStaticAbility && it.ability is EquipmentAttachRestriction }) Verdict.MATCH else Verdict.UNKNOWN
    } else attachmentRestrictionSupport(script.auraTarget)
    val relation = AttachmentRelationship(root.id,
        restrictionPath = if (equipment) "script.activatedAbilities" else "script.auraTarget",
        restriction = script.auraTarget, hostReference = if (equipment) EffectTarget.EquippedCreature else EffectTarget.EnchantedPermanent,
        hostZone = if (equipment) Zone.BATTLEFIELD else (script.auraTarget as? TargetObject)?.filter?.zone,
        support = support, dependencies = emptyList(), equipRoutes = routes, castManaCost = castManaCost)
    return relation.copy(dependencies = script.staticAbilities.mapIndexed { index, ability ->
        relation.staticDependency(index, ability)
    })
}

private val basicLandSubtypes = setOf(Subtype.PLAINS, Subtype.ISLAND, Subtype.SWAMP, Subtype.MOUNTAIN, Subtype.FOREST)

private fun AttachmentRelationship.staticDependency(index: Int, ability: StaticAbility): AttachmentDependency {
    val path = "script.staticAbilities[$index]"
    val wrapper = ability as? ConditionalStaticAbility
    val operation = wrapper?.ability ?: ability
    val stats = operation as? ModifyStats
    val leaf = if (wrapper == null) path else "$path.ability"
    val keyword = operation.keywordProjection(leaf, "$path.condition".takeIf { wrapper != null })
        ?.takeIf { (instruction, _) -> instruction.change == KeywordChange.GRANT }
    val group = stats?.filter ?: keyword?.second
    val condition = wrapper?.condition as? EntityMatches
    val attached = group?.scope == Scope.AttachedTo
    val equipment = hostReference == EffectTarget.EquippedCreature
    val bindsHost = when (condition?.entity) {
        EffectTarget.EquippedCreature -> equipment
        EffectTarget.EnchantedPermanent, EffectTarget.EnchantedCreature -> !equipment
        else -> false
    }
    val supportedCondition = when {
        wrapper == null -> Verdict.MATCH
        condition == null || !bindsHost -> Verdict.UNKNOWN
        attached && boundedConditionFilter(condition.filter, legendary = true) -> Verdict.MATCH
        !attached && restriction == TargetObject(filter = TargetFilter.Land) &&
            condition.entity == EffectTarget.EnchantedPermanent &&
            basicLandSubtypes.any { condition.filter == GameObjectFilter.BasicLand.withSubtype(it) } -> Verdict.MATCH
        else -> Verdict.UNKNOWN
    }
    val dependent = group != null && (attached || bindsHost)
    val supportedRecipient = if (attached) {
        group == GroupFilter.attachedCreature() && (equipment || restriction in listOf(
            TargetObject(filter = TargetFilter.Creature), TargetObject(filter = TargetFilter.Creature.youControl())))
    } else group != null && boundedBattlefieldGroup(group)
    val supported = dependent && supportedRecipient && support == Verdict.MATCH && supportedCondition == Verdict.MATCH
    return AttachmentDependency(if (dependent) leaf else path, "${actionId.removeSuffix("|script")}|$path",
        when {
            dependent && stats != null -> AttachmentOperationKind.CONTINUOUS_STATS
            dependent && keyword != null -> AttachmentOperationKind.CONTINUOUS_KEYWORD
            else -> AttachmentOperationKind.UNRESOLVED
        }, AttachmentCheckpoint.CONTINUOUS_EVALUATION, if (supported) Verdict.MATCH else Verdict.UNKNOWN,
        if (supported) "Continuous modification requires an active source, legal attachment and any host condition."
        else "Native static declaration retained; its dependency or operation is outside bounded attachment interpretation.",
        nativeJson.encodeToJsonElement(StaticAbility.serializer(), ability),
        stats = stats.takeIf { dependent }, recipientGroup = group.takeIf { dependent },
        condition = wrapper?.condition.takeIf { dependent }, conditionPath = "$path.condition".takeIf { dependent && wrapper != null },
        conditionSupport = supportedCondition.takeIf { dependent && wrapper != null })
}

internal fun AttachmentRelationship.recipientScope(dependency: AttachmentDependency): ObjectScope {
    val group = checkNotNull(dependency.recipientGroup)
    val filter = if (group.scope == Scope.AttachedTo && dependency.verdict == Verdict.MATCH) {
        val enchant = (restriction as? TargetObject)?.filter?.baseFilter
        val hostGate = (dependency.condition as? EntityMatches)?.filter.takeIf { dependency.conditionSupport == Verdict.MATCH }
        group.baseFilter.copy(cardPredicates = (group.baseFilter.cardPredicates + enchant?.cardPredicates.orEmpty() +
            hostGate?.cardPredicates.orEmpty()).distinct(), controllerPredicate = enchant?.controllerPredicate)
    } else group.baseFilter
    return ObjectScope(filter, unresolved = dependency.reason.takeIf { dependency.verdict != Verdict.MATCH })
}

internal fun AttachmentRelationship.prerequisites(dependency: AttachmentDependency): List<String> = buildList {
    add("The source must be active on the battlefield with a legal current attachment.")
    equipRoutes.firstOrNull()?.let {
        add("Ordinary equip costs ${it.manaCost} at sorcery timing and targets a creature you control. Its current host can change controller.")
    }
    restriction?.let { add("Enchant restriction: ${it.description}.") }
    castManaCost?.let { add("The source's printed casting cost is $it. Native casting and attachment requirements still apply.") }
    dependency.condition?.let { add("Continuous condition: ${it.description}.") }
    if (dependency.recipientGroup?.scope == Scope.Battlefield) add("The affected battlefield group is separate from the attached host.")
}

/** Link the already-recorded native trigger outcomes to the same attachment source. */
internal fun AttachmentRelationship.withAttachedTriggers(
    script: CardScript, outcomes: List<EventOutcome>
): AttachmentRelationship {
    val prefix = actionId.removeSuffix("|script")
    return copy(dependencies = dependencies + buildList {
        script.triggeredAbilities.forEachIndexed { index, ability ->
            if (ability.binding != TriggerBinding.ATTACHED) return@forEachIndexed
            val path = "script.triggeredAbilities[$index]"
            val action = "$prefix|$path"
            val event = ability.trigger as? EventPattern.StepEvent
            val linked = outcomes.filter { it.actionId == action }
            val recipient = linked.singleOrNull()?.playerBinding?.target
            val damage = ability.effect as? DealDamageEffect
            val supportedSource = damage == null || damage.damageSource == null || damage.damageSource == EffectTarget.Self
            val supported = supportedSource && support == Verdict.MATCH && event?.player == Player.You &&
                ability.activeZones == setOf(Zone.BATTLEFIELD) && ability.interveningIf == null &&
                ability.triggerRestriction == null && ability.elseEffect == null &&
                !ability.controlledByTriggeringEntityController &&
                linked.size == 1 && linked.single().path == "$path.effect" &&
                recipient == EffectTarget.PlayerRef(Player.TriggeringPlayer) &&
                linked.single().positiveQuantity == Verdict.MATCH &&
                linked.single().kind in setOf(OutcomeKind.LOSE_LIFE, OutcomeKind.GAIN_LIFE, OutcomeKind.DEAL_PLAYER_DAMAGE)
            add(AttachmentDependency(path, action, AttachmentOperationKind.TRIGGERED_OPERATION,
                AttachmentCheckpoint.TRIGGER_DETECTION,
                if (supported) Verdict.MATCH else Verdict.UNKNOWN,
                if (supported) "At trigger detection, the attached host's controller determines the step. TriggeringPlayer is retained for resolution; the Aura controls its ability."
                else "Attachment-bound trigger retained; event, branch or recipient remains unresolved",
                nativeJson.encodeToJsonElement(TriggeredAbility.serializer(), ability),
                eventOutcomeIds = linked.map { it.id }, timingPlayer = event?.player,
                triggerBinding = ability.binding, timingUsesHostController = true.takeIf { supported }, recipient = recipient))
        }
    })
}
