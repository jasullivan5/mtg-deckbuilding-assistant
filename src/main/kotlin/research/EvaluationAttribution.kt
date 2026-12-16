package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.identity.TokenComponent
import com.wingedsheep.engine.state.components.stack.EntitySnapshot
import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AbilityTriggerCause
import dev.mtg.assistant.discovery.*
import kotlinx.serialization.Serializable

@Serializable
internal enum class EvaluationObjective {
    CREATURE_TOKENS, OPPONENT_NONCOMBAT_DAMAGE, OPPONENT_EXPLICIT_LIFE_LOSS;

    fun configuration(): FocusedConfiguration = when (this) {
        CREATURE_TOKENS -> FocusedConfiguration.Tokens(CreatedTokenType.CREATURE, CreatedTokenSubtype.ANY)
        OPPONENT_NONCOMBAT_DAMAGE -> FocusedConfiguration.PlayerEvent(PlayerEventKind.DAMAGE)
        OPPONENT_EXPLICIT_LIFE_LOSS -> FocusedConfiguration.PlayerEvent(PlayerEventKind.LOSE_LIFE)
    }
}

@Serializable
internal data class Realization(
    val objective: EvaluationObjective, val submission: Int, val turn: Int, val amount: Int,
    val source: String?, val sourceId: EntityId?, val resolutionId: EntityId?,
    val tokens: List<EntityId> = emptyList(), val linkedProductionAt: Int? = null,
    val onOpponentLossTransaction: Boolean = false
)

@Serializable
internal data class ObjectiveObservation(
    val observed: Int, val attributed: Int, val linkedFromTokenProduction: Int,
    val sources: Map<String, Int>, val examples: List<Realization>, val omittedExamples: Int
)

private data class Resolution(val sourceId: EntityId, val id: EntityId?, val name: String, val controller: EntityId?)
private data class EntryLink(val sourceId: EntityId, val productionAt: Int)

internal class EvaluationAttribution(
    private val focal: EntityId, private val opponent: EntityId,
    private val matches: Map<EvaluationObjective, Set<String>>
) {
    private val spellControllers = mutableMapOf<EntityId, EntityId>()
    private val tokenPayoffs = mutableMapOf<EntityId, EntryLink>()
    private val observations = mutableMapOf<EvaluationObjective, MutableList<Realization>>()
    var confirmedCreatureDeaths = 0
        private set
    var ownSacrifices = 0
        private set
    var tokenCombatDamage = 0
        private set
    private val created = mutableSetOf<EntityId>()

    fun observe(submission: Int, row: StepRecord, state: GameState) {
        val events = row.events
        val moves = events.filterIsInstance<ZoneChangeEvent>()
        val departures = moves.filter { it.fromZone == Zone.BATTLEFIELD }.associateBy { it.entityId }
        val deaths = departures.values.filter { it.toZone == Zone.GRAVEYARD }
        confirmedCreatureDeaths += deaths.count {
            it.lastKnown?.controllerId == focal && it.lastKnown.isCreature()
        }
        ownSacrifices += departures.values.count { it.wasSacrificed && it.lastKnown?.controllerId == focal }
        val closing = events.any { it is PlayerLostEvent && it.playerId == opponent }
        val resolutions = events.mapNotNull {
            when (it) {
                is AbilityResolvedEvent -> Resolution(it.sourceId, it.abilityEntityId, it.sourceName, it.controllerId)
                is ResolvedEvent -> Resolution(it.entityId, it.entityId, it.name, spellControllers[it.entityId])
                else -> null
            }
        }
        val resolution = resolutions.singleOrNull()?.takeIf { it.controller == focal }
        fun record(objective: EvaluationObjective, amount: Int,
            source: Resolution?, tokens: List<EntityId> = emptyList()) {
            if (amount <= 0 || objective !in matches) return
            val attribution = source?.takeIf { it.name in matches.getValue(objective) }
            val link = attribution?.id?.let(tokenPayoffs::get)?.takeIf { it.sourceId == attribution.sourceId }
            observations.getOrPut(objective, ::mutableListOf).add(Realization(
                objective, submission, row.turn, amount, attribution?.name, attribution?.sourceId, attribution?.id,
                tokens, link?.productionAt, closing
            ))
        }
        val entries = moves.filter { it.toZone == Zone.BATTLEFIELD }
        val tokens = entries.filter {
            val entity = state.getEntity(it.entityId)
            it.fromZone == null && it.ownerId == focal &&
                (entity?.has<TokenComponent>() == true && state.projectedState.isCreature(it.entityId) ||
                    departures[it.entityId]?.lastKnown?.let { snapshot -> snapshot.wasToken && snapshot.isCreature() } == true)
        }.map { it.entityId }
        val producer = resolution?.takeIf { entries.size == tokens.size }
        record(EvaluationObjective.CREATURE_TOKENS, tokens.size, producer, tokens)

        // Require an isolated, all-token entry and distinct native payoff trigger IDs. There is
        // no per-token pairing when multiple simultaneous entries supply the same payoff.
        if (producer != null && tokens.isNotEmpty()) {
            val groups = events.filterIsInstance<AbilityTriggeredEvent>()
                .filter { it.controllerId == focal && it.sourceId !in tokens && it.triggerCause == AbilityTriggerCause.PERMANENT_ENTERING }
                .groupBy { it.sourceId }
            for ((source, triggers) in groups) {
                val ids = triggers.mapNotNull { it.abilityEntityId }.distinct()
                if (ids.size == triggers.size && ids.size == tokens.size) {
                    ids.forEach { tokenPayoffs[it] = EntryLink(source, submission) }
                }
            }
        }
        for (hit in events.filterIsInstance<DamageDealtEvent>().filter { it.targetId == opponent }) {
            if (hit.isCombatDamage) {
                if (hit.sourceId in created) tokenCombatDamage += hit.amount
                continue
            }
            val source = resolution?.takeIf { it.sourceId == hit.sourceId }
            record(EvaluationObjective.OPPONENT_NONCOMBAT_DAMAGE, hit.amount, source)
        }
        for (loss in events.filterIsInstance<LifeChangedEvent>()) {
            if (loss.playerId == opponent && loss.reason == LifeChangeReason.LIFE_LOSS) {
                record(EvaluationObjective.OPPONENT_EXPLICIT_LIFE_LOSS, loss.oldLife - loss.newLife, resolution)
            }
        }

        created.removeAll(departures.keys)
        created.addAll(tokens.filterNot { it in departures })
        events.filterIsInstance<SpellCastEvent>().forEach { spellControllers[it.spellEntityId] = it.casterId }
    }

    fun result(): Map<EvaluationObjective, ObjectiveObservation> = matches.keys.associateWith { objective ->
        val receipts = observations[objective].orEmpty()
        val bound = receipts.filter { it.sourceId != null }
        val examples = receipts.sortedByDescending {
            when {
                it.onOpponentLossTransaction -> 3
                it.linkedProductionAt != null -> 2
                it.sourceId != null -> 1
                else -> 0
            }
        }.take(12).sortedBy { it.submission }
        ObjectiveObservation(receipts.sumOf { it.amount }, bound.sumOf { it.amount },
            bound.filter { it.linkedProductionAt != null }.sumOf { it.amount },
            bound.groupBy { checkNotNull(it.source) }.mapValues { (_, rows) -> rows.sumOf { it.amount } },
            examples, receipts.size - examples.size)
    }
}

private fun EntitySnapshot?.isCreature() = this?.typeLine?.cardTypes?.contains(CardType.CREATURE) == true
