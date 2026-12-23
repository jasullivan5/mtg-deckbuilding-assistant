package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.TokenComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.discovery.*
import kotlinx.serialization.Serializable

/** Restrict the study to a native, chosen, single-creature nonmana activation from the battlefield. */
internal data class SacrificeQuote(val action: ActivateAbility, val payer: ObjectRef,
    val targets: List<List<ChosenTarget>>) {
    fun completions(): List<ActivateAbility> = targets.map { action.copy(targets = it) }
}

internal fun sacrificeQuotes(state: GameState, offers: List<LegalAction>, focal: EntityId): List<SacrificeQuote> =
    offers.flatMap { offer ->
        val action = offer.action as? ActivateAbility ?: return@flatMap emptyList()
        val cost = offer.additionalCostInfo ?: return@flatMap emptyList()
        if (!offer.affordable || offer.isManaAbility || offer.hasXCost || offer.targetRequirements != null ||
            offer.modalEnumeration != null || cost.costType != "SacrificePermanent" || cost.sacrificeCount != 1 ||
            cost.alsoRequired.isNotEmpty() || cost.countIsX || cost.costAfterSacrifice.isNotEmpty() ||
            cost.sacrificeMinPowerIsX || state.logicalZone(action.sourceId)?.zoneType != Zone.BATTLEFIELD)
            return@flatMap emptyList()
        val targets = NativeSampling.targets(state, offer, graveyardTargets = true) ?: return@flatMap emptyList()
        cost.validSacrificeTargets.mapNotNull { payer ->
            if (!state.projectedState.isCreature(payer) || state.projectedState.getController(payer) != focal)
                return@mapNotNull null
            val visit = state.objectRef(payer) ?: return@mapNotNull null
            SacrificeQuote(action.copy(costPayment = (action.costPayment ?: AdditionalCostPayment())
                .copy(sacrificedPermanents = listOf(payer))), visit, targets)
        }
    }

private data class SacrificeJoin(val source: String, val ability: String, val responder: String,
    val conditions: DeathPairConditions)

internal class SacrificeRelationships(definitions: List<CardDefinition>) {
    private val producers = linkedMapOf<Pair<String, String>, DeathProducer>()
    private val responders = linkedMapOf<String, List<DeathResponder>>()
    private val joins = mutableMapOf<SacrificeJoin, Verdict>()
    val outlets: Set<String>
    val uncertainOutletPaths = mutableListOf<String>()

    init {
        for (card in definitions.distinctBy { it.name }) {
            val walk = PathwayExtractor(inspectCardEntries = true).extract(listOf(card))
            for (producer in deathProducers(card, walk)) {
                val idx = producer.action.activatedIndex() ?: continue
                if (producer.action.face != "front" || producer.payment.sacrificeChoice == null ||
                    producer.ability().isManaAbility || producer.ability().activateFromZone != Zone.BATTLEFIELD) continue
                if (producer.supportedPayment() != Verdict.MATCH) {
                    uncertainOutletPaths += "${card.name} ${producer.payment.path}"
                    continue
                }
                producers[card.name to card.script.activatedAbilities[idx].id.value] = producer
            }
            val declarations = deathResponders(card, walk)
            if (declarations.isNotEmpty()) responders[card.name] = declarations
        }
        outlets = producers.keys.map { it.first }.toSet()
    }

    fun responses(state: GameState, focal: EntityId, quote: SacrificeQuote, board: List<EntityId>): Map<ObjectRef, Verdict> =
        buildMap {
            val source = state.cardName(quote.action.sourceId)
            val payer = quote.payer.entityId
            val entity = state.getEntity(payer)
            val token = if (entity?.has<TokenComponent>() == true) DeathToken.TOKEN else DeathToken.NONTOKEN
            val owner = when (entity?.get<CardComponent>()?.ownerId) {
                focal -> DeathOwner.PAYER
                null -> DeathOwner.ANY
                else -> DeathOwner.OPPONENT
            }
            for (id in board) {
                val name = state.cardName(id)
                val declarations = responders[name] ?: continue
                val ref = state.objectRef(id) ?: continue
                val subject = when {
                    payer == quote.action.sourceId && payer == id -> DeathSubject.ANY
                    payer == quote.action.sourceId -> DeathSubject.PRODUCER
                    payer == id -> DeathSubject.RESPONDER
                    else -> DeathSubject.OTHER
                }
                val condition = DeathPairConditions(subject = subject, token = token, owner = owner)
                val key = SacrificeJoin(source, quote.action.abilityId.value, name, condition)
                put(ref, joins.getOrPut(key) {
                    val producer = producers[source to quote.action.abilityId.value]
                    if (producer == null || owner == DeathOwner.ANY || subject == DeathSubject.ANY) Verdict.UNKNOWN
                    else {
                        val found = declarations.map { evaluateDeathInteraction(producer, it, condition).verdict }
                        when {
                            Verdict.MATCH in found -> Verdict.MATCH
                            Verdict.UNKNOWN in found -> Verdict.UNKNOWN
                            else -> Verdict.NO_MATCH
                        }
                    }
                })
            }
        }
}

@Serializable
internal data class SacrificeOutcome(val at: Int, val objective: EvaluationObjective, val amount: Int,
    val source: EntityId?, val resolution: EntityId?, val evidence: AttributionEvidence)

@Serializable
internal data class SacrificeOpportunity(val source: ObjectRef, val sourceName: String, val ability: String,
    val payer: ObjectRef, val payerName: String, val responders: Map<ObjectRef, Verdict>, val at: Int,
    var lastAt: Int = at, var windows: Int = 1, val verifiedAtOpening: Boolean, val probeFailure: String?,
    var end: String = "OPEN", var endedAt: Int? = null, var rejected: Int = 0, var activation: EntityId? = null,
    var selectedAt: Int? = null, var activationOutcome: String? = null, var activationEndedAt: Int? = null,
    var target: EntityId? = null, var downstreamPayments: Int = 0,
    val triggerIds: MutableList<EntityId> = mutableListOf(), val objectiveEvents: MutableList<SacrificeOutcome> = mutableListOf())

@Serializable
internal data class SacrificeConversion(val windows: Map<String, Int>, val instances: List<SacrificeOpportunity>,
    val recognizedOutlets: Set<String>, val uncertainOutletPaths: List<String>, val probeAttempts: Int,
    val observerNs: Long)

private data class SacrificePair(val source: ObjectRef, val ability: String, val payer: ObjectRef)

/** Focal offer windows are observations. The same outlet, payer and response bindings share an episode. */
internal class SacrificeConversionObserver(private val focal: EntityId, private val relationships: SacrificeRelationships) {
    private val active = linkedMapOf<SacrificePair, SacrificeOpportunity>()
    private val instances = mutableListOf<SacrificeOpportunity>()
    private val windows = sortedMapOf<String, Int>()
    private val linked = mutableMapOf<EntityId, SacrificeOpportunity>()
    private val tokens = mutableMapOf<EntityId, Pair<ObjectRef, SacrificeOpportunity>>()
    private var probeAttempts = 0
    private var ns = 0L

    private fun SacrificeOpportunity.close(reason: String, at: Int) {
        end = reason
        endedAt = at
    }

    fun offers(at: Int, state: GameState, offers: List<LegalAction>, runner: NativeGameplay,
        verifyOpening: Boolean = true): List<SacrificeQuote> {
        if (state.priorityPlayerId != focal) return emptyList()
        val started = System.nanoTime()
        val board = state.controlledBattlefield(focal)
        val quotes = sacrificeQuotes(state, offers, focal)
        val standing = board.any { state.cardName(it) in relationships.outlets }
        val body = board.any(state.projectedState::isCreature)
        windows.count("FOCAL")
        if (!standing) windows.count("NO_RECOGNIZED_STANDING_OUTLET")
        if (!body) windows.count("NO_CONTROLLED_CREATURE")
        if (standing && body && quotes.isEmpty()) windows.count("PRESENT_WITHOUT_SUPPORTED_QUOTE")
        if (quotes.isNotEmpty()) windows.count("OFFERED")
        val seen = linkedSetOf<SacrificePair>()
        val qualified = mutableListOf<SacrificeQuote>()
        for (quote in quotes) {
            val source = state.objectRef(quote.action.sourceId) ?: continue
            val key = SacrificePair(source, quote.action.abilityId.value, quote.payer)
            if (!seen.add(key)) continue
            val responders = relationships.responses(state, focal, quote, board)
            val old = active[key]
            val episode = if (old != null && old.responders == responders) {
                old.windows++
                old.lastAt = at
                old
            } else {
                old?.close("RESPONSE_CHANGED", at)
                val result = if (verifyOpening) {
                    probeAttempts++
                    runner.execute(state, quote.completions().first())
                } else null
                val paid = result?.events?.any {
                    it is ZoneChangeEvent && it.oldObject == quote.payer && it.wasSacrificed
                } == true
                SacrificeOpportunity(source, state.cardName(source.entityId), key.ability, quote.payer,
                    state.cardName(quote.payer.entityId), responders, at, verifiedAtOpening = result != null && result.error == null && paid,
                    probeFailure = result?.let { it.error ?: "Native payment unconfirmed".takeUnless { paid } }).also {
                    active[key] = it
                    instances += it
                }
            }
            if (episode.verifiedAtOpening) qualified += quote
        }
        val vanished = active.keys.filter { it !in seen }
        for (key in vanished) active.remove(key)?.close("QUOTE_LOST", at)
        ns += System.nanoTime() - started
        return qualified
    }

    fun observe(at: Int, row: StepRecord, before: GameState, state: GameState, realized: List<Realization>) {
        val started = System.nanoTime()
        val action = row.submission as? ActivateAbility
        val payments = row.events.filterIsInstance<ZoneChangeEvent>().filter { it.wasSacrificed }
        val payer = action?.costPayment?.sacrificedPermanents?.singleOrNull()
        val key = if (action == null || action.playerId != focal || payer == null) null else {
            val source = before.objectRef(action.sourceId)
            val input = before.objectRef(payer)
            if (source == null || input == null) null else SacrificePair(source, action.abilityId.value, input)
        }
        val current = key?.let(active::get)
        if (row.outcome is Outcome.Rejected && current != null) current.rejected++
        if (current != null && payments.any { it.oldObject == current.payer }) {
            current.close("SELECTED", at)
            active.remove(key)
            current.selectedAt = at
            current.target = when (val chosen = action?.targets?.singleOrNull()) {
                is ChosenTarget.Player -> chosen.playerId
                is ChosenTarget.Permanent -> chosen.entityId
                is ChosenTarget.Card -> chosen.cardId
                else -> null
            }
            val activation = row.events.filterIsInstance<AbilityActivatedEvent>().singleOrNull { it.sourceId == current.source.entityId }
            current.activation = activation?.abilityEntityId
            current.activation?.let { linked[it] = current }
            val deaths = row.events.filterIsInstance<ZoneChangeEvent>().filter { it.isBattlefieldDeparture && it.toZone == Zone.GRAVEYARD }
            if (deaths.singleOrNull()?.oldObject == current.payer) {
                val sources = current.responders.keys.map { it.entityId }.toSet()
                row.events.filterIsInstance<AbilityTriggeredEvent>()
                    .filter { it.controllerId == focal && it.sourceId in sources }.mapNotNull { it.abilityEntityId }.forEach {
                        current.triggerIds += it
                        linked[it] = current
                    }
            }
        }
        val departures = active.keys.filter { !state.isCurrentObject(it.payer) || !state.isCurrentObject(it.source) }
        for (pair in departures) active.remove(pair)?.close("OBJECT_LEFT", at)

        val resolutions = row.events.filterIsInstance<AbilityResolvedEvent>()
        for (event in resolutions) {
            val opportunity = linked[event.abilityEntityId] ?: continue
            if (event.abilityEntityId == opportunity.activation) {
                opportunity.activationOutcome = "RESOLVED"
                opportunity.activationEndedAt = at
            }
        }
        for (event in row.events.filterIsInstance<AbilityCounteredEvent>()) {
            val opportunity = linked[event.abilityEntityId] ?: continue
            if (event.abilityEntityId == opportunity.activation) {
                opportunity.activationOutcome = "COUNTERED"
                opportunity.activationEndedAt = at
            }
        }
        val vanished = if (row.events.any { it is AbilityFizzledEvent }) (before.stack - state.stack.toSet()).singleOrNull() else null
        val fizzled = linked[vanished]
        if (fizzled != null && vanished == fizzled.activation && row.events.any {
                it is AbilityFizzledEvent && it.sourceId == fizzled.source.entityId
            }) {
            fizzled.activationOutcome = "FIZZLED"
            fizzled.activationEndedAt = at
        }

        for (event in realized) {
            // The evaluator's source-only damage can be bound here by the isolated native activation.
            val resolution = event.resolutionId ?: resolutions.singleOrNull()?.takeIf {
                event.sourceId != null && it.sourceId == event.sourceId &&
                    (event.objective != EvaluationObjective.OPPONENT_NONCOMBAT_DAMAGE ||
                        linked[it.abilityEntityId]?.target == row.events.filterIsInstance<DamageDealtEvent>().singleOrNull()?.targetId)
            }?.abilityEntityId
            val opportunity = linked[resolution] ?: continue
            if (event.evidence == AttributionEvidence.OBSERVATION_ONLY) continue
            opportunity.objectiveEvents += SacrificeOutcome(at, event.objective, event.amount, event.sourceId, resolution, event.evidence)
            for (id in event.tokens) state.objectRef(id)?.let { tokens[id] = it to opportunity }
        }
        for (payment in payments) {
            val birth = tokens[payment.entityId] ?: continue
            if (payment.oldObject == birth.first) {
                birth.second.downstreamPayments++
                tokens.remove(payment.entityId)
            }
        }
        ns += System.nanoTime() - started
    }

    fun result(at: Int): SacrificeConversion {
        active.values.forEach { it.close("CENSORED", at) }
        active.clear()
        return SacrificeConversion(windows, instances, relationships.outlets, relationships.uncertainOutletPaths, probeAttempts, ns)
    }
}
