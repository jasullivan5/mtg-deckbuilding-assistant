package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.events.Recipient
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.Catalog

const val CHARACTERISTIC_OBJECTIVE = "modify-creature-characteristic"

private fun decision(stage: String, verdict: Verdict, reason: String) = Decision(stage, verdict, "MECHANICAL", reason)
private fun verdict(matches: Boolean) = if (matches) Verdict.MATCH else Verdict.NO_MATCH

internal fun FocusedConfiguration.Characteristics.placementDecisions(placement: CounterPlacement,
    recipients: CreatureRecipientCompatibility, sourceTypes: Set<CardType>?,
    group: Pair<GroupOperationRecipient, Verdict>?): List<Decision> {
    val required = if (direction == ModificationDirection.INCREASE) CounterType.PLUS_ONE_PLUS_ONE else CounterType.MINUS_ONE_MINUS_ONE
    return listOf(
        decision("characteristic-direction", verdict(placement.type == required), "${placement.type.printed} counter placement"),
        decision("characteristic-recipient", recipients.evaluate(placement.recipient.scope(), recipient.controller, sourceTypes,
            sourceBound = placement.target == EffectTarget.Self || placement.recipient.sourceCreature != null,
            excludedSource = placement.action.card.takeIf { group?.first?.excludesSource == true }),
            group?.first?.population ?: placement.recipient.filter.description),
        decision("positive-placement", placement.quantity, "Quantity per recipient: ${placement.amount.description}"),
        decision("placement-context", group?.second ?: placement.context, group?.first?.let {
            "Each member qualifies at battlefield iteration entry. Native action and branch requirements still apply."
        } ?: "Native placement conditions and any applicable choices must hold"),
        counterDuration()
    )
}

internal fun FocusedConfiguration.Characteristics.modifierDecisions(modifier: CounterPlacementModifier,
    recipients: CreatureRecipientCompatibility, sourceTypes: Set<CardType>?): List<Decision> {
    fun compatible(pattern: Recipient): Verdict = when (pattern) {
        Recipient.Self -> recipients.evaluate(ObjectScope(actor = "YOU", printedSelfCreature = modifier.sourceCreature),
            recipient.controller, sourceTypes, sourceBound = true)
        is Recipient.Object -> recipients.evaluate(ObjectScope(pattern.filter), recipient.controller)
        is Recipient.AnyOf -> any(pattern.options.map(::compatible))
        is Recipient.Player, Recipient.AnotherPlayer -> Verdict.NO_MATCH
    }
    val event = modifier.pattern as? EventPattern.CounterPlacementEvent
    val positiveAdditional = when (val change = modifier.transformation) {
        null -> Verdict.UNKNOWN
        is CounterTransformation.Additive -> verdict(change.delta > 0)
        is CounterTransformation.Multiplicative -> verdict(change.factor > 1)
    }
    return counterModifierDecisions(modifier, CounterQuestion(CounterType.PLUS_ONE_PLUS_ONE,
        Requirements(controller = recipient.controller)), event?.recipient?.let(::compatible) ?: Verdict.UNKNOWN) + listOf(
        decision("characteristic-direction", verdict(direction == ModificationDirection.INCREASE),
            "Only increases from additional +1/+1 counters are supported for replacement effects"),
        decision("positive-counter-contribution", positiveAdditional, "Must increase a separate positive +1/+1 counter placement"),
        counterDuration()
    )
}

private fun FocusedConfiguration.Characteristics.counterDuration() = decision("modification-duration",
    verdict(duration == ModificationDuration.ANY), "Counters can remain on the object. Their placement has no end-of-turn or static-effect duration.")

internal fun FocusedConfiguration.Characteristics.statDecisions(fact: MechanicalFact, modification: StatModification,
    recipients: CreatureRecipientCompatibility, sourceTypes: Set<CardType>?): List<Decision> {
    val amount = modification.amount(characteristic)
    val directionVerdict = if (direction == ModificationDirection.INCREASE) amount.increase else amount.decrease
    val durationVerdict = when {
        modification.duration == StatDuration.OTHER -> Verdict.UNKNOWN
        duration == ModificationDuration.ANY -> Verdict.MATCH
        duration == ModificationDuration.ONGOING -> verdict(modification.duration == StatDuration.ONGOING)
        else -> verdict(modification.duration == StatDuration.TURN_CLEANUP)
    }
    return listOf(
        decision("characteristic-direction", directionVerdict,
            "${characteristic.name.lowercase()} can ${direction.name.lowercase()}" +
                if (amount.requiresNonemptyPopulation) " when the counted population is nonempty" else ""),
        decision("modification-duration", durationVerdict, when (modification.duration) {
            StatDuration.TURN_CLEANUP -> "Until end of turn"
            StatDuration.ONGOING -> "Ongoing while the static ability is active"
            StatDuration.OTHER -> "The native duration has no supported classification"
        }),
        decision("characteristic-recipient", recipients.evaluate(
            fact.statRecipientScope(),
            recipient.controller, sourceTypes, sourceBound = modification.recipient == StatRecipient.SOURCE,
            excludedSource = fact.card.takeIf { modification.excludesSource }),
            fact.objectFilter.description + if (modification.excludesSource) ". Excludes the source." else "."),
        decision("modification-context", fact.confidence, "Native branch and action prerequisites apply")
    )
}

internal fun characteristicModificationReport(catalog: Catalog, commander: String, identity: List<String>, query: String?,
    eligibility: List<EligibilityEvidence>, counts: Map<String, Int>, extracted: PathwayExtractor, inputCards: List<String>,
    configuration: FocusedConfiguration.Characteristics): DiscoveryReport {
    val counters = counterPlacementReport(catalog, commander, identity, query, eligibility, counts, extracted, inputCards,
        characteristic = configuration)
    val byName = eligibility.associateBy { it.card }
    val statResults = extracted.facts.mapNotNull { fact ->
        val stat = fact.statModification ?: return@mapNotNull null
        val card = checkNotNull(catalog.card(fact.card))
        val provenance = catalog.provenance(fact.card)
        val eligible = byName.getValue(fact.card)
        val sourceTypes = extracted.counterSourceTypes[fact.card to fact.face].takeIf { stat.recipient == StatRecipient.SOURCE }
        val decisions = configuration.statDecisions(fact, stat, catalog.creatureRecipients, sourceTypes)
        val result = all(decisions.map { it.verdict })
        ResultEvidence(fact.card, card.oracleId ?: "${card.setCode}:${card.metadata.collectorNumber}:${card.name}",
            fact.face, fact.actionId, fact.path, Contribution.CHARACTERISTIC_MODIFICATION, result, fact.operation, fact.costOrEffect,
            fact.objectFilter.description, fact.prerequisites, null, fact.native, decisions,
            listOfNotNull(DefinitionSources.paths[fact.card]?.let { "$ARGENTUM_REPOSITORY_URL/blob/$ARGENTUM_SHA/$it" },
                if (provenance.origin == "APPLICATION_EXTENSION") provenance.source else "native:${fact.face}.${fact.path}"),
            eligible.format, eligible.deck, contributionClassification = Contribution.CHARACTERISTIC_MODIFICATION.takeIf { result == Verdict.MATCH },
            provenance = provenance, mechanicalCompatibility = result, policyAcceptance = Verdict.MATCH,
            circumstances = fact.circumstances, statModification = stat)
    }
    val results = statResults + counters.results
    val matches = results.filter { it.verdict == Verdict.MATCH }
    return counters.copy(objective = CHARACTERISTIC_OBJECTIVE, results = results, counts = counts + mapOf(
        "accepted_characteristic_pathways" to matches.size, "accepted_characteristic_cards" to matches.distinctBy { it.card }.size,
        "unknown_query_pathways" to results.count { it.verdict == Verdict.UNKNOWN }),
        limitations = discoveryLimitations + listOf(
            "Each contribution independently satisfies direction, creature recipient and duration. Actual choices, board state and replacement effects may change the result.",
            "Supported counters qualify for any supported duration. A replacement requires a separate qualifying placement.",
            "Characteristic setting, counter removal, unsupported recipient bindings and unclassified durations do not establish a contribution."))
}

internal fun StatModification.amount(characteristic: Characteristic) =
    if (characteristic == Characteristic.POWER) power else toughness

internal fun MechanicalFact.statRecipientScope() =
    ObjectScope(objectFilter, sourcePlayer, unresolved = unresolved.firstOrNull(),
        battlefield = sourceZone == Zone.BATTLEFIELD || sourceZone == null, ownerScope = ownerScope)
