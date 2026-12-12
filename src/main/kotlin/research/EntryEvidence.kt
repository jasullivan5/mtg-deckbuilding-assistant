package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.sdk.core.Zone
import kotlinx.serialization.Serializable

/** Optional event extract for comparing single-spell token suppliers in a research run. */
@Serializable
internal data class EntryEvidenceRequest(val producer: String, val consumer: String, val token: String) {
    init { require(listOf(producer, consumer, token).all { it.isNotBlank() }) }

    fun collect(turn: Int, submission: Int, events: List<GameEvent>): EntryEvidence? {
        val produced = events.any { it is ResolvedEvent && it.name == producer }
        val evidence = events.filter { event ->
            when (event) {
                is ResolvedEvent -> produced
                is ZoneChangeEvent -> produced && event.toZone == Zone.BATTLEFIELD
                is AbilityTriggeredEvent -> produced && event.sourceName == consumer
                is AbilityResolvedEvent -> event.sourceName == consumer
                is DamageDealtEvent -> event.sourceName == consumer || (event.isCombatDamage && event.sourceName == token)
                else -> false
            }
        }
        return if (evidence.isEmpty()) null else EntryEvidence(turn, submission, evidence)
    }
}

@Serializable
internal data class EntryEvidence(val turn: Int, val submission: Int, val events: List<GameEvent>)
