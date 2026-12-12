package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import kotlinx.serialization.Serializable

/** Optional native evidence of a token supplier and its downstream payoff. */
@Serializable
internal data class EntryEvidenceRequest(
    val producer: String, val consumer: String, val token: String, val includeProducerLifecycle: Boolean = false
) {
    init { require(listOf(producer, consumer, token).all { it.isNotBlank() }) }

    fun collect(turn: Int, submission: Int, events: List<GameEvent>, step: Step? = null): EntryEvidence? {
        val produced = events.any {
            (it is ResolvedEvent && it.name == producer) ||
                (includeProducerLifecycle && it is AbilityResolvedEvent && it.sourceName == producer)
        }
        val evidence = events.filter { event ->
            when (event) {
                is ResolvedEvent -> produced
                is ZoneChangeEvent -> (produced && event.toZone == Zone.BATTLEFIELD) ||
                    (includeProducerLifecycle && (event.entityName == producer || event.entityName == consumer))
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
internal data class EntryEvidence(val turn: Int, val submission: Int, val events: List<GameEvent>, val stepAfter: Step? = null)

@Serializable
internal data class ProducerOffers(
    var firstCastTurn: Int? = null, var firstActivationTurn: Int? = null,
    var castWindows: Int = 0, var activationWindows: Int = 0
) {
    fun record(state: GameState, affordable: List<LegalAction>, producer: String) {
        if (affordable.any { (it.action as? CastSpell)?.cardId?.let(state::cardName) == producer }) {
            if (firstCastTurn == null) firstCastTurn = state.turnNumber
            castWindows++
        }
        if (affordable.any { (it.action as? ActivateAbility)?.sourceId?.let(state::cardName) == producer }) {
            if (firstActivationTurn == null) firstActivationTurn = state.turnNumber
            activationWindows++
        }
    }
}
