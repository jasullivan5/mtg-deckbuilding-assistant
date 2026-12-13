package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.identity.FaceDownComponent
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

/** Optional native evidence of a token supplier and its downstream payoff. */
@Serializable
internal data class EntryEvidenceRequest(
    val producer: String, val consumer: String, val token: String, val includeProducerLifecycle: Boolean = false,
    val contextPermanent: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val includeDeathTransactions: Boolean = false
) {
    init {
        require(listOf(producer, consumer, token).all { it.isNotBlank() })
        require(contextPermanent == null || (includeProducerLifecycle && contextPermanent.isNotBlank()))
    }

    fun collect(
        turn: Int, submission: Int, events: List<GameEvent>, step: Step? = null,
        stepBefore: Step? = null, action: GameAction? = null
    ): EntryEvidence? {
        if (includeDeathTransactions) {
            val relevant = events.any { event ->
                when (event) {
                    is AbilityActivatedEvent -> event.sourceName == producer
                    is AbilityResolvedEvent -> event.sourceName == producer || event.sourceName == consumer
                    is AbilityTriggeredEvent -> event.sourceName == consumer
                    is AbilityFizzledEvent -> true
                    is ZoneChangeEvent -> event.entityName == producer || event.entityName == consumer
                    else -> false
                }
            }
            return if (relevant) EntryEvidence(turn, submission, events, step, stepBefore, action) else null
        }
        val produced = events.any {
            (it is ResolvedEvent && it.name == producer) ||
                (includeProducerLifecycle && it is AbilityResolvedEvent && it.sourceName == producer)
        }
        val evidence = events.filter { event ->
            when (event) {
                is ResolvedEvent -> produced
                is ZoneChangeEvent -> (produced && event.toZone == Zone.BATTLEFIELD) ||
                    (includeProducerLifecycle && (event.entityName == producer || event.entityName == consumer ||
                        event.entityName == contextPermanent))
                is AbilityTriggeredEvent -> (produced && event.sourceName == consumer) ||
                    (includeProducerLifecycle && event.sourceName == producer)
                is AbilityResolvedEvent -> event.sourceName == consumer ||
                    (includeProducerLifecycle && event.sourceName == producer)
                is DamageDealtEvent -> event.sourceName == consumer || (event.isCombatDamage && event.sourceName == token)
                is SpellCastEvent -> includeProducerLifecycle && event.cardName == producer
                is AbilityActivatedEvent -> includeProducerLifecycle && event.sourceName == producer
                is TappedEvent -> includeProducerLifecycle && event.entityName == producer
                is AttackersDeclaredEvent -> includeProducerLifecycle && event.attackers.isNotEmpty()
                else -> false
            }
        }
        return if (evidence.isEmpty()) null else EntryEvidence(turn, submission, evidence, step.takeIf { includeProducerLifecycle })
    }
}

@Serializable
internal data class EntryEvidence(
    val turn: Int, val submission: Int, val events: List<GameEvent>, val stepAfter: Step? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val stepBefore: Step? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val action: GameAction? = null
)

@Serializable
internal data class ActivationContext(
    val turn: Int, val afterSubmissions: Int, val sourceId: EntityId, val haste: Boolean, val permanents: List<EntityId>
)

@Serializable
internal data class ProducerOffers(
    var firstCastTurn: Int? = null, var firstActivationTurn: Int? = null,
    var castWindows: Int = 0, var activationWindows: Int = 0,
    var activationContexts: List<ActivationContext>? = null
) {
    fun record(state: GameState, affordable: List<LegalAction>, request: EntryEvidenceRequest, submissions: Int) {
        if (affordable.any { (it.action as? CastSpell)?.cardId?.let(state::cardName) == request.producer }) {
            if (firstCastTurn == null) firstCastTurn = state.turnNumber
            castWindows++
        }
        if (affordable.any {
            (it.action as? ActivateAbility)?.sourceId?.let(state::cardName) == request.producer
        }) {
            if (firstActivationTurn == null) firstActivationTurn = state.turnNumber
            activationWindows++
            request.contextPermanent?.let { name ->
                // More than one physical source may be offered. Preserve its identity at each distinct context.
                val contexts = activationContexts.orEmpty()
                val added = affordable.mapNotNull { it.action as? ActivateAbility }
                    .filter { state.cardName(it.sourceId) == request.producer }.distinctBy { it.sourceId }.mapNotNull { action ->
                        val permanents = state.controlledBattlefield(action.playerId).filter {
                            state.getEntity(it)?.has<FaceDownComponent>() == false && state.cardName(it) == name
                        }
                        val haste = state.projectedState.hasKeyword(action.sourceId, Keyword.HASTE)
                        if (contexts.any { it.turn == state.turnNumber && it.sourceId == action.sourceId &&
                                it.haste == haste && it.permanents == permanents }) null
                        else ActivationContext(state.turnNumber, submissions, action.sourceId, haste, permanents)
                    }
                if (added.isNotEmpty()) activationContexts = contexts + added
            }
        }
    }
}
