package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.CounterType
import dev.mtg.assistant.Catalog

internal fun counterPlacementReport(catalog: Catalog, commander: String?, identity: List<String>?, query: String?,
    eligibility: List<EligibilityEvidence>, counts: Map<String, Int>, extracted: PathwayExtractor, inputCards: List<String>,
    configuration: FocusedConfiguration.Counters? = null,
    characteristic: FocusedConfiguration.Characteristics? = null): DiscoveryReport {
    val byName = eligibility.associateBy { it.card }
    val artifact = configuration?.recipient == PlacementRecipient.ARTIFACT
    val kind = if (artifact) RecipientKind.ARTIFACT else RecipientKind.CREATURE
    val constraints = configuration?.recipientSubject ?: SubjectConstraints()
    val recipients = Requirements(creature = !artifact, controller = Controller.YOU)
    val question = CounterQuestion(configuration?.counter?.native ?: CounterType.PLUS_ONE_PLUS_ONE, recipients)
    fun row(origin: CounterAction, branch: Contribution, decisions: List<Decision>,
            placement: CounterPlacement? = null, modifier: CounterPlacementModifier? = null): ResultEvidence {
        val card = checkNotNull(catalog.card(origin.card))
        val eligible = byName.getValue(origin.card)
        val provenance = catalog.provenance(origin.card)
        val verdict = all(decisions.map { it.verdict })
        return ResultEvidence(origin.card, card.oracleId ?: "${card.setCode}:${card.metadata.collectorNumber}:${card.name}",
            origin.face, origin.actionId, origin.path, branch, verdict,
            if (placement != null) "PLACE_COUNTERS" else "MODIFY_COUNTER_PLACEMENT",
            if (placement?.timing == PlacementTiming.ENTRY) "ENTRY" else if (placement != null) "EFFECT" else "REPLACEMENT",
            placement?.recipient?.filter?.description ?: modifier?.pattern?.description.orEmpty(),
            origin.prerequisites, modifier?.pattern?.description, origin.native, decisions,
            listOfNotNull(DefinitionSources.paths[origin.card]?.let { "$ARGENTUM_REPOSITORY_URL/blob/$ARGENTUM_SHA/$it" },
                if (provenance.origin == "APPLICATION_EXTENSION") provenance.source else "native:${origin.face}.${origin.path}"),
            eligible.format, eligible.deck, contributionClassification = branch.takeIf { verdict == Verdict.MATCH },
            provenance = provenance, mechanicalCompatibility = verdict, policyAcceptance = Verdict.MATCH,
            enablingRelationship = if (placement != null) "INITIATES_COUNTER_PLACEMENT" else "REPLACES_AN_IMPENDING_COUNTER_PLACEMENT",
            localSupport = if (verdict == Verdict.UNKNOWN) SupportStatus.PARTIALLY_SUPPORTED else SupportStatus.SUPPORTED,
            counterPlacement = placement, counterModifier = modifier)
    }
    val results = extracted.counterPlacements.asSequence().filter {
        characteristic == null || it.type == CounterType.PLUS_ONE_PLUS_ONE || it.type == CounterType.MINUS_ONE_MINUS_ONE
    }.map {
        val evidence = extracted.placementEvidence(it, catalog.creatureRecipients)
        val decisions = if (characteristic != null) characteristic.placementDecisions(evidence)
            else evidence.decisions(question.type, kind, recipients.controller, constraints = constraints)
        row(it.action, Contribution.COUNTER_PLACEMENT, decisions, placement = it)
    }.toList() + extracted.counterModifiers.map {
        val sourceTypes = extracted.counterSourceTypes[it.action.card to it.action.face]
        val decisions = if (characteristic != null) characteristic.modifierDecisions(it, catalog.creatureRecipients, sourceTypes)
            else counterModifierDecisions(it, question,
                it.supportedRecipient(catalog.creatureRecipients, kind, recipients.controller, sourceTypes, constraints), artifact)
        row(it.action, Contribution.COUNTER_MODIFICATION, decisions, modifier = it)
    }
    val matches = results.filter { it.verdict == Verdict.MATCH }
    return DiscoveryReport(objective = COUNTER_OBJECTIVE, commander = commander, allowedIdentity = identity, conventionalQuery = query,
        counts = counts + mapOf("accepted_counter_pathways" to matches.size,
            "accepted_counter_cards" to matches.distinctBy { it.card }.size,
            "unknown_query_pathways" to results.count { it.verdict == Verdict.UNKNOWN }),
        eligibility = eligibility, results = results, actions = extracted.actions, unsupported = extracted.unsupported,
        limitations = discoveryLimitations + listOf(
            "Supported placement instructions and bounded additive replacement declarations. A modifier requires a separate qualifying placement.",
            "Compound amounts, recipient bindings and replacement ordering can remain unresolved. These results do not establish gameplay or a card pairing."),
        structuralSupport = extracted.structuralSupport, facts = extracted.facts, mechanicalInputCards = inputCards,
        translationAssurance = eligibility.mapNotNull { catalog.translationAssurance(it.card) },
        eventOutcomes = extracted.eventOutcomes, selfReturns = extracted.selfReturns)
}
