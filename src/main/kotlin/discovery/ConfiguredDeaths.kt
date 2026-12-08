package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.TriggerBinding
import dev.mtg.assistant.Catalog
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class DeathContribution(val token: DeathToken, val mode: DeathContributionMode, val event: String = "CREATURE_DIES",
    val from: Zone = Zone.BATTLEFIELD, val to: Zone = Zone.GRAVEYARD, val controller: String = "YOU")

internal val DeathToken.subjectLabel: String get() = when (this) {
    DeathToken.ANY -> "creature you control"
    DeathToken.TOKEN -> "creature token you control"
    DeathToken.NONTOKEN -> "nontoken creature you control"
}

internal fun configuredDeathTrigger(event: EventContext, token: DeathToken): Decision {
    fun subjectIntersection(context: EventContext): Verdict {
        val pattern = context.trigger
        if (pattern is EventPattern.AnyOf)
            return any(pattern.events.map { subjectIntersection(context.copy(trigger = it)) })
        // An intrinsic SELF ability describes the authored object. Token copies
        // or ability grants on other objects require a separate relationship.
        return any(creatureEventWitnesses(token).map { witness ->
            if (context.binding == TriggerBinding.SELF && witness.token == TokenStatus.TOKEN) Verdict.NO_MATCH
            else eventIntersection(context, ZoneEventRequirement(Zone.BATTLEFIELD, Zone.GRAVEYARD,
                controller = Controller.YOU, token = witness.token), witness)
        })
    }
    return Decision("configured-death-event", subjectIntersection(event), "MECHANICAL",
        "A ${token.subjectLabel} must move from battlefield to graveyard. Native binding=${event.binding}; trigger=${event.trigger}.")
}

private fun directOperation(pathway: Pathway, fact: MechanicalFact?): Verdict {
    val native = pathway.native as? JsonObject
    if ((native?.get("count") as? JsonPrimitive)?.content == "0") return Verdict.NO_MATCH
    return when (pathway.operation) {
        "SACRIFICE", "DESTROY", "MOVE_TO_GRAVEYARD" -> all(listOf(pathway.operationCompatibility,
            fact?.confidence ?: Verdict.UNKNOWN))
        // A damage or toughness change can be relevant without proving a
        // compatible state-based death in this bounded interpretation.
        else -> Verdict.UNKNOWN
    }
}

private fun configuredGeneration(catalog: Catalog, extracted: PathwayExtractor, byName: Map<String, EligibilityEvidence>,
    token: DeathToken): List<ResultEvidence> {
    val facts = extracted.facts.associateBy { it.id }
    val movements = extracted.facts.filter { it.kind == FactKind.MOVE_OBJECT }.groupBy { it.actionId to it.path }
    val witnesses = creatureEventWitnesses(token)
    val movementOperations = setOf("DESTROY", "MOVE_TO_GRAVEYARD")
    val operations = setOf("SACRIFICE", "DESTROY", "MOVE_TO_GRAVEYARD", "DAMAGE_POTENTIALLY_LETHAL", "TOUGHNESS_REDUCTION")
    val evaluated = extracted.pathways.filter { it.branch == Contribution.DIRECT_DEATH_GENERATOR && it.operation in operations }.map { pathway ->
        val fact = facts[pathway.factId]
        val self = fact?.binding == "SELF" || pathway.scope.printedSelfCreature != null
        val movement = movements[pathway.actionId to pathway.path].orEmpty()
        val subject = any(witnesses.map { witness ->
            if (self && witness.token == TokenStatus.TOKEN) Verdict.NO_MATCH
            else if (movement.isNotEmpty() && pathway.operation in movementOperations)
                any(movement.map { candidate ->
                    // A bound object may have moved earlier in this same action.
                    // Evaluate the native branch preserved by the movement walker.
                    if (candidate.sourcePlayer == "OPPONENT" || pathway.scope.actor == "OPPONENT") Verdict.NO_MATCH
                    else {
                        val controller = if (pathway.scope.actor == "UNKNOWN" && candidate.sourcePlayer != "YOU")
                            Verdict.UNKNOWN else Verdict.MATCH
                        // Creature-or-player and creature-or-planeswalker targets
                        // have an explicit battlefield creature branch in ObjectScope.
                        val zone = candidate.sourceZone ?: Zone.BATTLEFIELD.takeIf {
                            pathway.scope.battlefield && pathway.scope.unresolved == null && candidate.unresolved.isEmpty()
                        }
                        all(listOf(controller, candidate.copy(sourcePlayer = "YOU", sourceZone = zone)
                            .compatible(FactConstraints(creature = true, token = witness.token,
                                from = Zone.BATTLEFIELD, to = Zone.GRAVEYARD), witness)))
                    }
                })
            else fact?.let { pathway.scope.deathCompatibility(it, witness) } ?: Verdict.UNKNOWN
        })
        EvaluatedPathway(pathway, listOf(
            Decision("death-producing-operation", directOperation(pathway, fact), "MECHANICAL",
                "The native operation must be capable of moving the creature from battlefield to graveyard. Lethality and replacement effects depend on the game state."),
            Decision("configured-death-subject", subject, "MECHANICAL",
                "Requires a ${token.subjectLabel} immediately before departure. ${pathway.scope.description}")
        ))
    }
    return deathPathwayResults(catalog, evaluated, byName, extracted)
}

private fun configuredResponses(catalog: Catalog, extracted: PathwayExtractor, byName: Map<String, EligibilityEvidence>,
    configuration: FocusedConfiguration.Deaths): List<ResultEvidence> {
    val interpreted = deathResponseResults(catalog, extracted.eventOutcomes, byName, extracted.unsupported, configuration)
    val outcomesByAction = interpreted.groupBy { it.actionId }
    val unresolvedByAction = extracted.unsupported.groupBy { it.actionId }
    val unresolved = extracted.actions.flatMap { action ->
        val event = extracted.deathTriggerDeclarations[action.id] ?: return@flatMap emptyList()
        val unsupportedPaths = unresolvedByAction[action.id].orEmpty().filter { it.path.startsWith("${action.path}.effect") }
        val linkedPaths = outcomesByAction[action.id]?.mapTo(hashSetOf()) { it.abilityPath }
        val branches = if (linkedPaths != null) unsupportedPaths.filter { it.path !in linkedPaths }.map { it.path to it.reason }
            else listOf("${action.path}.effect" to "The native trigger has no interpreted outcome for this instruction.")
        val eligibility = byName.getValue(action.card)
        val card = catalog.card(action.card)!!
        val eventDecision = configuredDeathTrigger(event, configuration.token)
        branches.distinct().map { (path, reason) ->
            val verdict = all(listOf(eventDecision.verdict, Verdict.UNKNOWN))
            ResultEvidence(action.card, card.oracleId ?: "${card.setCode}:${card.metadata.collectorNumber}:${card.name}",
                action.face, action.id, path, Contribution.DEATH_TRIGGERED_OUTCOME, verdict,
                "UNRESOLVED_OUTCOME", "EFFECT", event.trigger.description, event.requirements, event.trigger.description,
                event.nativeAbility, listOf(eventDecision, Decision("trigger-outcome", Verdict.UNKNOWN, "MECHANICAL", reason)),
                listOf("native:${action.face}.$path"), eligibility.format, eligibility.deck,
                mechanicalCompatibility = verdict, localSupport = SupportStatus.PARTIALLY_SUPPORTED,
                provenance = catalog.provenance(action.card))
        }
    }
    return interpreted + unresolved
}

private fun configuredSupplies(catalog: Catalog, commander: String?, identity: List<String>?, eligibility: List<EligibilityEvidence>,
    extracted: PathwayExtractor, token: DeathToken): List<ResultEvidence> = buildList {
    val names = eligibility.map { it.card }
    if (token != DeathToken.NONTOKEN) {
        addAll(factObjectiveReport(catalog, commander, identity, null, eligibility, emptyMap(), extracted, names,
            FocusedObjective.TOKENS.id).results)
    }
    if (token != DeathToken.TOKEN) {
        val intrinsic = creatureInputResults(catalog, extracted, eligibility.associateBy { it.card })
            .filter { it.selfReturn?.binding == Verdict.MATCH && it.selfReturn.destinationZone == Zone.BATTLEFIELD }
        addAll(intrinsic)
        val returns = extracted.selfReturns.associateBy { it.factId }
        addAll(factObjectiveReport(catalog, commander, identity, null, eligibility, emptyMap(), extracted, names,
            FocusedObjective.REANIMATION.id,
            selectFact = { fact -> fact.kind == FactKind.MOVE_OBJECT && fact.movesOriginalCard &&
                returns[fact.id]?.binding != Verdict.MATCH &&
                (fact.sourceZone == Zone.GRAVEYARD || fact.sourceZone == null) && fact.destinationZone == Zone.BATTLEFIELD },
            extraDecision = { fact -> returns[fact.id]?.limits?.firstOrNull { it.kind == "DEATH_REPLACEMENT" }?.let {
                Decision("finality-barrier", Verdict.UNKNOWN, "MECHANICAL", it.explanation)
            } }).results)
    }
}

internal fun configuredDeathReport(catalog: Catalog, commander: String?, identity: List<String>?, eligibility: List<EligibilityEvidence>,
    extracted: PathwayExtractor, configuration: FocusedConfiguration.Deaths): DiscoveryReport {
    val byName = eligibility.associateBy { it.card }
    val results = DeathContributionMode.entries.filter { it in configuration.modes }.flatMap { mode ->
        val rows = when (mode) {
            DeathContributionMode.GENERATES -> configuredGeneration(catalog, extracted, byName, configuration.token)
            DeathContributionMode.RESPONDS -> configuredResponses(catalog, extracted, byName, configuration)
            DeathContributionMode.SUPPLIES -> configuredSupplies(catalog, commander, identity, eligibility, extracted, configuration.token)
        }
        rows.map { row -> row.copy(deathContribution = DeathContribution(configuration.token, mode),
            prerequisites = if (mode == DeathContributionMode.SUPPLIES) row.prerequisites +
                "Supplies an input only. A later death requires a separate legal operation and actual graveyard arrival." else row.prerequisites) }
    }
    return DiscoveryReport(objective = configuration.key, commander = commander, allowedIdentity = identity, conventionalQuery = null,
        counts = mapOf("configured_death_pathways" to results.size), eligibility = eligibility, results = results,
        actions = extracted.actions, unsupported = extracted.unsupported, structuralSupport = extracted.structuralSupport,
        facts = extracted.facts, eventOutcomes = extracted.eventOutcomes, selfReturns = extracted.selfReturns,
        limitations = listOf("Generation, response and supply are independent relationships. A match describes structural potential.",
            "Ordinary creature cards need a supported supply instruction. Damage and toughness changes need additional evidence to establish a death."))
}
