package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.FaceDownComponent
import com.wingedsheep.engine.state.components.stack.ActivatedAbilityOnStackComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.engine.state.components.stack.TriggeredAbilityOnStackComponent
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.effects.DealDamageEffect
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import kotlin.random.Random
import kotlin.system.measureNanoTime

internal enum class CommitmentTiming { BEFORE_FIRST, PENDING, BETWEEN }

internal data class DisruptionOffer(
    val cast: CastSpell, val target: ObjectRef, val timing: CommitmentTiming, val pending: List<EntityId>
)

internal data class DisruptionCheckpoint(
    val game: GameplayCheckpoint, val offer: DisruptionOffer, val pass: PassPriority, val suffixSeed: Long
)

/** Screening and study allocation only. Neither supplies decisions to the original trajectory. */
internal class ProspectiveInterventionProbe(
    private val registry: CardRegistry,
    private val interrupter: EntityId,
    private val allocation: Random,
    private val availableStages: Set<CommitmentTiming>
) {
    val selected = mutableListOf<DisruptionCheckpoint>()
    val offeredWindows = mutableMapOf<CommitmentTiming, Int>()
    val offeredAt = mutableMapOf<Int, List<DisruptionOffer>>()
    val distinct = mutableSetOf<DisruptionOffer>()
    var validationCalls = 0
        private set
    var validationFailures = 0
        private set
    var completionExclusions = 0
        private set
    var captureNs = 0L
        private set
    var livePendingWindows = 0
        private set
    var livePendingWithAffordableDamage = 0
        private set

    private val unavailableStages = mutableSetOf<CommitmentTiming>()
    private val committed = mutableSetOf<EntityId>()
    private var historyRead = 0

    fun consider(
        state: GameState, player: EntityId, offers: List<LegalAction>, history: List<StepRecord>, submissions: Int,
        validate: (GameAction) -> Boolean, capture: (Long) -> GameplayCheckpoint
    ) {
        if (player != interrupter) return
        val pass = offers.firstNotNullOfOrNull { it.action as? PassPriority } ?: return
        val damageOffers = offers.filter { offer ->
            val action = offer.action as? CastSpell ?: return@filter false
            val damage = state.getEntity(action.cardId)?.get<CardComponent>()?.spellEffect as? DealDamageEffect
            damage?.amount is DynamicAmount.Fixed
        }
        val stackSources = state.stack.mapNotNull { id ->
            val entry = state.getEntity(id)
            val source = entry?.get<ActivatedAbilityOnStackComponent>()?.sourceId
                ?: entry?.get<TriggeredAbilityOnStackComponent>()?.sourceId
            source?.let { it to id }
        }.groupBy({ it.first }, { it.second })
        if (stackSources.keys.any { id ->
                state.logicalZone(id)?.zoneType == Zone.BATTLEFIELD &&
                    state.projectedState.getController(id)?.let { it != player } == true
            }) {
            livePendingWindows++
            if (damageOffers.isNotEmpty()) livePendingWithAffordableDamage++
        }
        if (damageOffers.isEmpty()) return
        // Reset when a physical card starts a new battlefield visit. The workload has no blink or copied abilities.
        while (historyRead < history.size) {
            for (event in history[historyRead++].events) {
                when (event) {
                    is ZoneChangeEvent -> if (event.toZone == Zone.BATTLEFIELD || event.fromZone == Zone.BATTLEFIELD)
                        committed.remove(event.entityId)
                    is AbilityTriggeredEvent -> committed.add(event.sourceId)
                    is AbilityActivatedEvent -> if (!event.isManaAbility) committed.add(event.sourceId)
                    else -> Unit
                }
            }
        }
        val projection = state.projectedState
        val candidates = damageOffers.flatMap { offer ->
            val targets = if (offer.requiresTargets && offer.minTargets == 1 && offer.targetRequirements.orEmpty().size <= 1)
                NativeSampling.targets(state, offer) else null
            if (targets == null) {
                completionExclusions++
                return@flatMap emptyList()
            }
            val action = offer.action as CastSpell
            targets.mapNotNull { chosen ->
                val permanent = chosen.singleOrNull() as? ChosenTarget.Permanent ?: return@mapNotNull null
                val id = permanent.entityId
                if (projection.getController(id) == player || !projection.isCreature(id) ||
                    projection.hasLostAllAbilities(id) || state.getEntity(id)?.has<FaceDownComponent>() == true) return@mapNotNull null
                val definition = registry.getCard(state.cardName(id)) ?: return@mapNotNull null
                if (definition.triggeredAbilities.isEmpty() && definition.activatedAbilities.none { !it.isManaAbility })
                    return@mapNotNull null
                val ref = state.objectRef(id) ?: return@mapNotNull null
                val pending = stackSources[id].orEmpty()
                val timing = when {
                    pending.isNotEmpty() -> CommitmentTiming.PENDING
                    id in committed -> CommitmentTiming.BETWEEN
                    else -> CommitmentTiming.BEFORE_FIRST
                }
                DisruptionOffer(action.copy(targets = chosen), ref, timing, pending)
            }
        }.distinct()
        if (candidates.isEmpty()) return
        offeredAt[submissions] = candidates
        distinct.addAll(candidates)
        for ((timing, group) in candidates.groupBy { it.timing }) {
            offeredWindows.count(timing)
            if (timing !in availableStages || timing in unavailableStages) continue
            for (candidate in group.shuffled(allocation)) {
                validationCalls++
                if (!validate(candidate.cast)) {
                    validationFailures++
                    continue
                }
                validationCalls++
                check(validate(pass)) { "Native enumerated priority pass rejected at turn ${state.turnNumber}" }
                val suffixSeed = allocation.nextLong()
                captureNs += measureNanoTime { selected += DisruptionCheckpoint(capture(suffixSeed), candidate, pass, suffixSeed) }
                unavailableStages.add(timing)
                break
            }
        }
    }
}
