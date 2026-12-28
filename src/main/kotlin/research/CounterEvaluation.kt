package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.handlers.EffectContext
import com.wingedsheep.engine.handlers.effects.ReplacementEffectUtils
import com.wingedsheep.engine.legalactions.utils.StaticGrantedAbility
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.battlefield.CountersComponent
import com.wingedsheep.engine.state.components.battlefield.ClassLevelComponent
import com.wingedsheep.engine.state.components.battlefield.ReplacementEffectSourceComponent
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.ownActivatedAbilitiesAsPrinted
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.engine.state.components.stack.TargetsComponent
import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.*
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.discovery.CounterTransformation
import kotlinx.serialization.Serializable

private val plusOne = CounterType.PLUS_ONE_PLUS_ONE

@Serializable
internal data class PlacementReceipt(val event: CountersAddedEvent, val eventIndex: Int, val recipient: ObjectRef,
    val requested: Int?, val withoutStaticModifiers: Int?, val modifier: CounterModifierReceipt?)

@Serializable
internal data class CounterModifierReceipt(val card: String, val source: ObjectRef,
    val transformation: CounterTransformation, val extra: Int)

@Serializable
internal data class CounterTargetOpportunity(val at: Int, val turn: Int, val source: String, val eligibleCreatures: Int)

@Serializable
internal data class CounterDependentMana(val at: Int, val turn: Int, val provider: String, val providerVisit: ObjectRef,
    val creature: String, val creatureVisit: ObjectRef, val amount: Int)

@Serializable
internal data class CounterEvaluation(val events: Int, val boundRequests: Int, val baseQuantity: Int,
    val modifierExtra: Map<String, Int>, val unresolvedQuantity: Int, val uncertainRecipientEvents: Int,
    val targetOpportunities: List<CounterTargetOpportunity>, val dependentMana: List<CounterDependentMana>,
    val combatDamage: Int, val combatDamageFromCounteredCreatures: Int)

private fun GameState.isFocalCreature(id: EntityId, focal: EntityId): Boolean =
    id in getBattlefield() && projectedState.getController(id) == focal && projectedState.isCreature(id)

internal fun GameState.battlefieldPlusOneCounters(focal: EntityId): Int = getBattlefield().sumOf {
    if (isFocalCreature(it, focal)) getEntity(it)?.get<CountersComponent>()?.getCount(plusOne) ?: 0 else 0
}

private fun Effect?.fixedTargetPlacement(): AddCountersEffect? = when (this) {
    is ForEachEffect -> (body as? AddCountersEffect)?.takeIf {
        space == IterationSpace.Targets && collectCollections.isEmpty() && it.target == EffectTarget.ContextTarget(0)
    }
    is AddCountersEffect -> takeIf { target is EffectTarget.ContextTarget || target is EffectTarget.BoundVariable }
    else -> null
}?.takeIf { it.counterType == plusOne && it.count > 0 && !it.asCost }

internal fun GameState.counterTargetPrompt(focal: EntityId): Pair<ChooseTargetsDecision, TriggeredAbilityContinuation>? {
    val prompt = pendingDecision as? ChooseTargetsDecision ?: return null
    val answer = (peekContinuation() as? Suspension)?.answer as? TriggeredAbilityContinuation ?: return null
    if (answer.controllerId != focal || prompt.playerId != focal || answer.elseEffect != null ||
        answer.carriedPipeline != null || answer.effect.fixedTargetPlacement() == null) return null
    return prompt to answer
}

internal class CounterEvaluationObserver(private val focal: EntityId, private val opponent: EntityId,
    private val services: EngineServices) {
    private val opportunities = mutableListOf<CounterTargetOpportunity>()
    private val mana = mutableListOf<CounterDependentMana>()
    private val hits = mutableListOf<Triple<Int, Int, Boolean>>()
    private val uncertain = mutableListOf<Int>()

    fun observe(at: Int, row: StepRecord, before: GameState, after: GameState,
        resolution: Resolution?, record: (PlacementReceipt, Resolution?) -> Unit) {
        if (row.outcome is Outcome.Rejected) return
        // Count a new native offer once, including offers where the player eventually picks no targets.
        after.counterTargetPrompt(focal)?.let { (prompt, answer) ->
            if (prompt.id != before.pendingDecision?.id) {
                val eligible = prompt.legalTargets.values.flatten().distinct().count { after.isFocalCreature(it, focal) }
                if (eligible > 0) opportunities += CounterTargetOpportunity(at, row.turn, answer.sourceName, eligible)
            }
        }
        for (hit in row.events.filterIsInstance<DamageDealtEvent>()) {
            val source = hit.sourceLastKnown
            if (hit.isCombatDamage && hit.targetIsPlayer && hit.targetId == opponent && source?.controllerId == focal)
                hits += Triple(at, hit.amount, source.plusOnePlusOneCounters > 0)
        }
        observeMana(at, row, before)
        val placements = row.events.withIndex().mapNotNull { (index, event) ->
            (event as? CountersAddedEvent)?.takeIf { it.counterType == plusOne && it.amount > 0 }?.let { index to it }
        }
        if (placements.isEmpty()) return
        val moves = row.events.filterIsInstance<ZoneChangeEvent>().filter { it.isBattlefieldDeparture || it.toZone == Zone.BATTLEFIELD }
            .groupBy { it.entityId }
        val changed = row.events.filterIsInstance<ControlChangedEvent>().map { it.permanentId }.toSet()
        for ((index, event) in placements) {
            val id = event.entityId
            val visitMoves = moves[id].orEmpty()
            val entry = visitMoves.singleOrNull()?.takeIf { it.toZone == Zone.BATTLEFIELD }
            val departure = visitMoves.singleOrNull()?.takeIf { it.isBattlefieldDeparture }
            val onBoardBefore = id in before.getBattlefield()
            val onBoardAfter = id in after.getBattlefield()
            val controller = when {
                id in changed -> null
                entry != null && onBoardAfter -> after.projectedState.getController(id)
                departure != null && onBoardBefore -> departure.lastKnown?.controllerId
                visitMoves.isEmpty() && onBoardBefore && onBoardAfter ->
                    before.projectedState.getController(id)?.takeIf { it == after.projectedState.getController(id) }
                else -> null
            }
            val creature = when {
                entry != null && onBoardAfter -> after.projectedState.isCreature(id)
                departure != null && onBoardBefore -> departure.lastKnown?.typeLine?.cardTypes?.contains(CardType.CREATURE)
                visitMoves.isEmpty() && onBoardBefore && onBoardAfter ->
                    before.projectedState.isCreature(id).takeIf { it == after.projectedState.isCreature(id) }
                else -> null
            }
            val ref = entry?.newObject ?: before.objectRef(id)?.takeIf { onBoardBefore }
            if (controller == null || creature == null || ref == null) {
                uncertain += at
                continue
            }
            if (controller != focal || !creature) continue

            val bound = resolution?.takeIf {
                event.placedBy == it.controller && onBoardBefore && entry == null &&
                    placements.count { (_, candidate) -> candidate.entityId == id } == 1 &&
                    row.events.none { e -> e is CountersRemovedEvent || e is SpellCastEvent || e is AbilityActivatedEvent }
            }
            val requested = bound?.let { before.fixedRequest(it, id, ref) }
            val split = requested?.takeIf { changed.isEmpty() && moves.isEmpty() }?.let { splitPlacement(before, event, it) }
            record(PlacementReceipt(event, index, ref, requested, split?.first, split?.second),
                bound.takeIf { requested != null })
        }
    }

    private fun GameState.fixedRequest(resolution: Resolution, id: EntityId, ref: ObjectRef): Int? {
        val effect = resolution.effect.fixedTargetPlacement() ?: return null
        val targets = getEntity(resolution.id)?.get<TargetsComponent>() ?: return null
        val recipient = ChosenTarget.Permanent(id)
        val matched = when (val target = effect.target) {
            is EffectTarget.ContextTarget -> if (resolution.effect is ForEachEffect)
                targets.targets.count { it == recipient } == 1 else targets.targets.getOrNull(target.index) == recipient
            is EffectTarget.BoundVariable -> targets.targetRequirements.size == 1 && targets.targets.size == 1 &&
                EffectContext.buildNamedTargets(targets.targetRequirements, targets.targets)[target.name] == recipient
            else -> false
        }
        val expectedVisit = targets.targetObjectRefs[id]
        return effect.count.takeIf { matched && (expectedVisit == null || expectedVisit == ref) }
    }

    // Probe the native placement operation from the bound pre-resolution checkpoint. Only
    // positive static additions and doubles are decomposed. Interacting modifiers retain a
    // joint excess without assigning it to individual cards.
    private fun splitPlacement(state: GameState, event: CountersAddedEvent, requested: Int): Pair<Int, CounterModifierReceipt?>? {
        if (state.activeCounterPlacementModifiers.isNotEmpty()) return null
        val candidates = state.abilitySources().mapNotNull { id ->
            val effects = state.activeReplacementSource(id)?.replacementEffects.orEmpty().filter {
                when (it) {
                    is ModifyCounterPlacement -> it.appliesTo is EventPattern.CounterPlacementEvent && it.fromKeyword == null
                    is ScaleCounterPlacement -> it.appliesTo is EventPattern.CounterPlacementEvent
                    is CapCounterPlacementThisTurn -> true
                    else -> false
                }
            }
            if (effects.isEmpty()) null else id to effects
        }
        if (candidates.any { (_, effects) -> effects.any { it.transformation() == null } }) return null
        fun amount(s: GameState) = ReplacementEffectUtils.applyCounterPlacementModifiers(s, event.entityId,
            plusOne, requested, event.placedBy, services.predicateEvaluator, byEffect = true)
        fun without(s: GameState, id: EntityId) =
            s.withEntity(id, checkNotNull(s.getEntity(id)).without<ReplacementEffectSourceComponent>())

        if (amount(state) != event.amount) return null
        val base = amount(candidates.fold(state) { s, (id, _) -> without(s, id) })
        if (base != requested) return null
        if (base == event.amount) return base to null
        val contributing = candidates.filter { (id, _) -> amount(without(state, id)) < event.amount }
        val (id, effects) = contributing.singleOrNull() ?: return base to null
        val transform = effects.singleOrNull()?.transformation() ?: return base to null
        val visit = state.objectRef(id) ?: return base to null
        if (amount(without(state, id)) != base) return base to null
        return base to CounterModifierReceipt(state.cardName(id), visit, transform, event.amount - base)
    }

    private fun ReplacementEffect.transformation(): CounterTransformation? = when (this) {
        is ModifyCounterPlacement -> modifier.takeIf { it > 0 }?.let { CounterTransformation.Additive(it) }
        is ScaleCounterPlacement -> CounterTransformation.Multiplicative(2).takeIf { scale == CounterPlacementScale.DOUBLE }
        else -> null
    }

    private fun observeMana(at: Int, row: StepRecord, state: GameState) {
        val action = (row.submission as? ActivateAbility)?.takeIf { it.playerId == focal } ?: return
        val id = action.sourceId
        val additions = row.events.filterIsInstance<ManaAddedEvent>().filter { it.playerId == focal && it.sourceId == id }
        val addition = additions.singleOrNull()?.takeIf { it.total > 0 } ?: return
        val grant = state.counterManaGrant(action, services) ?: return
        val provider = state.objectRef(grant.granterId) ?: return
        val visit = state.objectRef(id) ?: return
        mana += CounterDependentMana(at, row.turn, state.cardName(grant.granterId), provider, state.cardName(id), visit, addition.total)
    }

    fun result(window: IntRange?, receipts: List<Realization>): CounterEvaluation {
        fun includes(at: Int) = window == null || at in window
        val placements = receipts.mapNotNull { it.placement }
        val base = placements.sumOf { it.withoutStaticModifiers ?: 0 }
        val modifiers = placements.mapNotNull { it.modifier }.groupBy { it.card }
            .mapValues { (_, rows) -> rows.sumOf { it.extra } }.toSortedMap()
        val damage = hits.filter { includes(it.first) }
        return CounterEvaluation(placements.size, placements.count { it.requested != null },
            base, modifiers, receipts.sumOf { it.amount } - base - modifiers.values.sum(), uncertain.count(::includes),
            opportunities.filter { includes(it.at) }, mana.filter { includes(it.at) },
            damage.sumOf { it.second }, damage.filter { it.third }.sumOf { it.second })
    }
}

internal fun GameState.counterManaGrant(action: ActivateAbility, services: EngineServices): StaticGrantedAbility? {
    val id = action.sourceId
    val receiver = getEntity(id) ?: return null
    val counters = receiver.get<CountersComponent>() ?: return null
    if (counters.getCount(plusOne) <= 0 || !isFocalCreature(id, action.playerId)) return null
    val ability = action.abilityId
    val card = receiver.get<CardComponent>() ?: return null
    if (ownActivatedAbilitiesAsPrinted(card, services.cardRegistry.getCard(card.cardDefinitionId),
            receiver.get<ClassLevelComponent>()?.currentLevel).any { it.id == ability } ||
        grantedActivatedAbilities.any { it.entityId == id && it.ability.id == ability }) return null
    val grant = services.castPermissionUtils.getStaticGrantedAbilitiesWithGranter(id, this)
        .singleOrNull { it.ability.id == ability && it.ability.isManaAbility } ?: return null
    val without = withEntity(id, receiver.with(counters.copy(counters = counters.counters - plusOne)))
    return grant.takeIf {
        services.castPermissionUtils.getStaticGrantedAbilitiesWithGranter(id, without).none { it.ability.id == ability }
    }
}
