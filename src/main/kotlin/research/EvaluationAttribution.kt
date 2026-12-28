package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.handlers.EffectContext
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.battlefield.BattlefieldEntryTimestampComponent
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.TokenComponent
import com.wingedsheep.engine.state.components.stack.*
import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AbilityTriggerCause
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.discovery.*
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

@Serializable
internal enum class EvaluationObjective {
    CREATURE_TOKENS, OPPONENT_NONCOMBAT_DAMAGE, OPPONENT_EXPLICIT_LIFE_LOSS, PLUS_ONE_COUNTER_PLACEMENT;

    fun configuration(): FocusedConfiguration = when (this) {
        CREATURE_TOKENS -> FocusedConfiguration.Tokens(CreatedTokenType.CREATURE, CreatedTokenSubtype.ANY)
        OPPONENT_NONCOMBAT_DAMAGE -> FocusedConfiguration.PlayerEvent(PlayerEventKind.DAMAGE)
        OPPONENT_EXPLICIT_LIFE_LOSS -> FocusedConfiguration.PlayerEvent(PlayerEventKind.LOSE_LIFE)
        PLUS_ONE_COUNTER_PLACEMENT -> FocusedConfiguration.Counters(PlacementCounter.PLUS_ONE_PLUS_ONE, PlacementRecipient.CREATURE)
    }
}

@Serializable
internal enum class AttributionEvidence { EVENT_SOURCE, RESOLUTION_INFERENCE, SOURCE_ONLY, OBSERVATION_ONLY }

@Serializable
internal data class Realization(
    val objective: EvaluationObjective, val submission: Int, val turn: Int, val amount: Int,
    val source: String?, val sourceId: EntityId?, val resolutionId: EntityId?,
    val evidence: AttributionEvidence, val sourceCardHasStructuralMatch: Boolean?, val nativeEffect: String?,
    val tokens: List<EntityId> = emptyList(), val linkedProductionAt: Int? = null,
    val linkedToken: ObjectRef? = null, val onOpponentLossTransaction: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val placement: PlacementReceipt? = null
)

@Serializable
internal data class ObjectiveObservation(
    val observed: Int, val attributed: Int, val inferred: Int, val sourceOnly: Int, val linkedFromTokenProduction: Int,
    val sources: Map<String, Int>, val examples: List<Realization>, val omittedExamples: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val counters: CounterEvaluation? = null
)

internal data class Resolution(
    val sourceId: EntityId, val id: EntityId, val name: String, val controller: EntityId,
    val effect: Effect?, val triggerObject: ObjectRef? = null
)
internal data class TokenEntry(val ref: ObjectRef, val battlefieldTimestamp: Long?, val submission: Int)

internal data class ObservedTokenHit(val token: ObjectRef, val birth: Int, val damage: Int)

internal class EvaluationAttribution(
    private val focal: EntityId, private val opponent: EntityId,
    private val matches: Map<EvaluationObjective, Set<String>>,
    private val retainTokenHits: Boolean = false,
    services: EngineServices? = null
) {
    private val counters = if (EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT in matches)
        CounterEvaluationObserver(focal, opponent, checkNotNull(services)) else null
    private val entryTriggers = mutableSetOf<EntityId>()
    private val created = mutableMapOf<EntityId, TokenEntry>()
    private val observations = mutableMapOf<EvaluationObjective, MutableList<Realization>>()
    var confirmedCreatureDeaths = 0
        private set
    var ownSacrifices = 0
        private set
    var tokenCombatDamage = 0
        private set
    var uncertainCreatureTokenEntries = 0
        private set
    val tokenHits = mutableListOf<ObservedTokenHit>()

    fun tokenHit(hit: DamageDealtEvent): ObservedTokenHit? {
        val source = hit.sourceLastKnown?.takeIf { it.entityId == hit.sourceId && it.controllerId == focal } ?: return null
        val birth = created[source.entityId] ?: return null
        if (birth.battlefieldTimestamp == null || birth.battlefieldTimestamp != source.battlefieldEntryTimestamp) return null
        return ObservedTokenHit(birth.ref, birth.submission, hit.amount)
    }

    fun currentTokenEntries(state: GameState) = created.values.filter { state.isCurrentObject(it.ref) }

    fun inheritTokenEntries(entries: List<TokenEntry>) {
        entries.forEach { created[it.ref.entityId] = it }
    }

    fun observe(submission: Int, row: StepRecord, before: GameState, after: GameState) {
        if (retainTokenHits) tokenHits.clear()
        val events = row.events
        val moves = events.filterIsInstance<ZoneChangeEvent>()
        val departures = moves.filter { it.isBattlefieldDeparture }
        confirmedCreatureDeaths += departures.count {
            it.toZone == Zone.GRAVEYARD && it.lastKnown?.controllerId == focal &&
                CardType.CREATURE in it.lastKnown?.typeLine?.cardTypes.orEmpty()
        }
        ownSacrifices += departures.count { it.wasSacrificed && it.lastKnown?.controllerId == focal }
        val closing = events.any { it is PlayerLostEvent && it.playerId == opponent }
        val resolutionEvent = events.filter { it is ResolvedEvent || it is AbilityResolvedEvent }.singleOrNull()
        val resolution = before.resolution(resolutionEvent)
        val focalResolution = resolution?.takeIf { it.controller == focal }

        fun record(objective: EvaluationObjective, amount: Int, evidence: AttributionEvidence,
            sourceId: EntityId? = null, sourceName: String? = null, sourceResolution: Resolution? = null,
            tokens: List<EntityId> = emptyList(), placement: PlacementReceipt? = null) {
            if (amount <= 0 || objective !in matches) return
            val triggerObject = sourceResolution?.triggerObject?.takeIf { sourceResolution.id in entryTriggers }
            val linkedAt = triggerObject?.let { created[it.entityId]?.takeIf { birth -> birth.ref == it }?.submission }
            observations.getOrPut(objective, ::mutableListOf).add(Realization(
                objective, submission, row.turn, amount, sourceName, sourceId, sourceResolution?.id, evidence,
                sourceName?.let { it in matches.getValue(objective) }, sourceResolution?.effect?.kind(), tokens,
                linkedAt, triggerObject.takeIf { linkedAt != null }, closing, placement
            ))
        }

        counters?.observe(submission, row, before, after, resolution) { placement, source ->
            record(EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT, placement.event.amount,
                if (source == null) AttributionEvidence.OBSERVATION_ONLY else AttributionEvidence.RESOLUTION_INFERENCE,
                source?.sourceId, source?.name, source, placement = placement)
        }

        val controlChanges = events.filterIsInstance<ControlChangedEvent>().map { it.permanentId }.toSet()
        val entries = moves.filter { it.toZone == Zone.BATTLEFIELD && it.fromZone == null }
        val tokens = entries.mapNotNull { entry ->
            val ref = entry.newObject
            val snapshot = ref?.let { birth -> departures.firstOrNull { it.oldObject == birth }?.lastKnown }
            val entity = after.getEntity(entry.entityId)?.takeIf { ref != null && after.isCurrentObject(ref) }
            val template = snapshot?.copiableCard ?: entity?.get<CardComponent>()
            val isToken = snapshot?.wasToken ?: (entity?.has<TokenComponent>() == true)
            if (!isToken || CardType.CREATURE !in template?.typeLine?.cardTypes.orEmpty()) return@mapNotNull null
            // Ownership is irrelevant here. Without a stable battlefield visit and controller,
            // leave the entry outside the focal count.
            val controller = if (entry.entityId in controlChanges) null
                else snapshot?.controllerId ?: entity?.let { after.projectedState.getController(entry.entityId) }
            if (controller == null) uncertainCreatureTokenEntries++
            val timestamp = entry.enteredBattlefieldTimestamp ?: snapshot?.battlefieldEntryTimestamp
                ?: entity?.get<BattlefieldEntryTimestampComponent>()?.timestamp
            ref?.takeIf { controller == focal }?.let { TokenEntry(it, timestamp, submission) }
        }.distinctBy { it.ref }
        tokens.forEach { created[it.ref.entityId] = it }
        val producer = focalResolution?.takeIf {
            it.effect is CreateTokenEffect && it.effect.controller in setOf(
                null, EffectTarget.Controller, EffectTarget.PlayerRef(Player.You)
            ) &&
                entries.size == tokens.size && entries.all { entry -> entry.transitionCause == ZoneTransitionCause.PRIMARY }
        }
        record(EvaluationObjective.CREATURE_TOKENS, tokens.size,
            if (producer == null) AttributionEvidence.OBSERVATION_ONLY else AttributionEvidence.RESOLUTION_INFERENCE,
            producer?.sourceId, producer?.name, producer, tokens.map { it.ref.entityId })

        events.filterIsInstance<AbilityTriggeredEvent>().filter { it.triggerCause == AbilityTriggerCause.PERMANENT_ENTERING }
            .mapNotNullTo(entryTriggers) { it.abilityEntityId }
        val opponentHits = events.filterIsInstance<DamageDealtEvent>().filter { it.targetIsPlayer && it.targetId == opponent }
        for (hit in opponentHits) {
            val source = hit.sourceLastKnown?.takeIf { it.entityId == hit.sourceId }
            val sourceResolution = focalResolution?.takeIf {
                it.sourceId == hit.sourceId && it.effect is DealDamageEffect &&
                    it.effect.damageSource == null && !it.effect.excessToController &&
                    before.bindsOpponent(it, it.effect.target, opponent) && opponentHits.count { candidate ->
                        !candidate.isCombatDamage && candidate.sourceId == it.sourceId &&
                            candidate.sourceLastKnown?.controllerId in setOf(null, focal)
                    } == 1
            }
            val actor = source?.controllerId ?: sourceResolution?.controller
            if (hit.isCombatDamage) {
                tokenHit(hit)?.let {
                    tokenCombatDamage += it.damage
                    if (retainTokenHits) tokenHits += it
                }
                continue
            }
            if (actor != null && actor != focal) continue
            val confirmed = actor == focal && source?.controllerId == focal
            val inferred = !confirmed && sourceResolution != null && actor == focal
            val evidence = when {
                confirmed && sourceResolution != null -> AttributionEvidence.EVENT_SOURCE
                confirmed -> AttributionEvidence.SOURCE_ONLY
                inferred -> AttributionEvidence.RESOLUTION_INFERENCE
                else -> AttributionEvidence.OBSERVATION_ONLY
            }
            val bound = evidence != AttributionEvidence.OBSERVATION_ONLY
            record(EvaluationObjective.OPPONENT_NONCOMBAT_DAMAGE, hit.amount, evidence,
                hit.sourceId.takeIf { bound }, (hit.sourceName ?: sourceResolution?.name).takeIf { bound },
                sourceResolution.takeIf { bound })
        }
        val lifeLoss = events.filterIsInstance<LifeChangedEvent>().filter {
            it.playerId == opponent && it.reason == LifeChangeReason.LIFE_LOSS && it.newLife < it.oldLife
        }
        val drain = focalResolution?.takeIf { source ->
            val loss = lifeLoss.singleOrNull()
            loss != null && (loss.causeControllerId == null || loss.causeControllerId == source.controller) &&
                source.effect.explicitLoss()?.let { before.bindsOpponent(source, it.target, opponent) } == true
        }
        for (loss in lifeLoss) {
            record(EvaluationObjective.OPPONENT_EXPLICIT_LIFE_LOSS, loss.oldLife - loss.newLife,
                if (drain == null) AttributionEvidence.OBSERVATION_ONLY else AttributionEvidence.RESOLUTION_INFERENCE,
                drain?.sourceId, drain?.name, drain)
        }
    }

    fun realizedAt(submission: Int): List<Realization> = observations.values.flatMap { rows ->
        rows.asReversed().takeWhile { it.submission == submission }
    }

    fun result(window: IntRange? = null): Map<EvaluationObjective, ObjectiveObservation> = matches.keys.associateWith { objective ->
        val observed = observations[objective].orEmpty()
        val receipts = if (window == null) observed else observed.filter { it.submission in window }
        val bound = receipts.filter { it.evidence != AttributionEvidence.OBSERVATION_ONLY }
        val examples = receipts.sortedByDescending {
            when {
                it.onOpponentLossTransaction -> 3
                it.placement?.modifier != null -> 2
                it.linkedProductionAt != null -> 2
                it.evidence != AttributionEvidence.OBSERVATION_ONLY -> 1
                else -> 0
            }
        }.take(12).sortedBy { it.submission }
        ObjectiveObservation(receipts.sumOf { it.amount },
            bound.filter { it.evidence == AttributionEvidence.EVENT_SOURCE }.sumOf { it.amount },
            bound.filter { it.evidence == AttributionEvidence.RESOLUTION_INFERENCE }.sumOf { it.amount },
            bound.filter { it.evidence == AttributionEvidence.SOURCE_ONLY }.sumOf { it.amount },
            bound.filter { it.linkedProductionAt != null }.sumOf { it.amount },
            bound.groupBy { it.source ?: checkNotNull(it.sourceId).value }.mapValues { (_, rows) -> rows.sumOf { it.amount } },
            examples, receipts.size - examples.size,
            if (objective == EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT) counters?.result(window, receipts) else null)
    }
}

// Resolve the actual stack object. Its effect can differ from another ability on the same card.
private fun GameState.resolution(event: GameEvent?): Resolution? = when (event) {
    is AbilityResolvedEvent -> event.abilityEntityId?.takeIf { it in stack }?.let { id ->
        val objectOnStack = getEntity(id)
        val trigger = objectOnStack?.get<TriggeredAbilityOnStackComponent>()
        val activation = objectOnStack?.get<ActivatedAbilityOnStackComponent>()
        when {
            trigger != null && trigger.sourceId == event.sourceId && trigger.controllerId == event.controllerId ->
                Resolution(event.sourceId, id, event.sourceName, event.controllerId, trigger.effect,
                    trigger.triggerContext?.triggeringObject)
            activation != null && activation.sourceId == event.sourceId && activation.controllerId == event.controllerId ->
                Resolution(event.sourceId, id, event.sourceName, event.controllerId, activation.effect)
            else -> null
        }
    }
    is ResolvedEvent -> event.entityId.takeIf { it in stack }?.let(::getEntity)?.let { entity ->
        entity.get<SpellOnStackComponent>()?.let { spell ->
            val plain = !spell.castFaceDown && !spell.wasCleaved && !spell.wasOverloaded &&
                spell.splicedCardNames.isEmpty() && spell.chosenModes.isEmpty()
            Resolution(event.entityId, event.entityId, event.name, spell.casterId,
                entity.get<CardComponent>()?.spellEffect.takeIf { plain })
        }
    }
    else -> null
}

private fun Effect?.explicitLoss(): LoseLifeEffect? = when (this) {
    is LoseLifeEffect -> takeIf { origin == LifeLossOrigin.EFFECT }
    is CompositeEffect -> effects.filterNot { it is GainLifeEffect }.singleOrNull() as? LoseLifeEffect
    else -> null
}?.takeIf { it.origin == LifeLossOrigin.EFFECT }

// Admit only bindings directly recoverable from the native stack or native opponent relation.
private fun GameState.bindsOpponent(resolution: Resolution, target: EffectTarget, opponent: EntityId): Boolean {
    val binding = getEntity(resolution.id)?.get<TargetsComponent>()
    val targets = binding?.targets.orEmpty()
    fun chosen(index: Int) = (targets.getOrNull(index) as? ChosenTarget.Player)?.playerId == opponent
    return when (target) {
        is EffectTarget.ContextTarget -> chosen(target.index)
        is EffectTarget.BoundVariable -> binding != null && binding.targetRequirements.size == 1 && targets.size == 1 &&
            (EffectContext.buildNamedTargets(binding.targetRequirements, targets)[target.name] as? ChosenTarget.Player)
                ?.playerId == opponent
        is EffectTarget.PlayerRef -> when (target.player) {
            Player.EachOpponent, Player.AnOpponent -> opponent in getOpponents(resolution.controller)
            Player.TargetOpponent, Player.TargetPlayer -> targets.size == 1 && chosen(0)
            else -> false
        }
        else -> false
    }
}
