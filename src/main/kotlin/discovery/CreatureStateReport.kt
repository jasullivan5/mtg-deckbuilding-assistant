package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.Catalog
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

const val CREATURE_STATE_OBJECTIVE = "control-creature-characteristic"

private fun stateDecision(stage: String, verdict: Verdict, reason: String) = Decision(stage, verdict, "MECHANICAL", reason)
private fun supports(value: Boolean) = if (value) Verdict.MATCH else Verdict.NO_MATCH

private fun FocusedConfiguration.CreatureState.contribution(route: CreatureStateRoute, checkpoint: String,
    witness: CreatureStateWitness? = null) = CreatureStateEvidence(
    CharacteristicStateMode.CONTRIBUTES, route, characteristic, threshold, checkpoint, witness)

private fun FocusedConfiguration.CreatureState.crossing(catalog: Catalog, scope: ObjectScope, checks: List<Decision>,
    increment: Int?, sourceBound: Boolean, card: String, face: String, excludesSource: Boolean = false): CreatureStateWitness? {
    if (increment == null || increment <= 0 || all(checks.map { it.verdict }) != Verdict.MATCH || sourceBound && face != "front") return null
    val lower = (threshold.toLong() - increment).coerceAtLeast(Int.MIN_VALUE.toLong()).toInt()
    return catalog.creatureRecipients.characteristicWitness(scope, characteristic, lower until threshold,
        exactSource = card.takeIf { sourceBound }, excludesSource = card.takeIf { excludesSource })
        ?.copy(assumedIncrease = increment)
}

private fun crossingDecision(witness: CreatureStateWitness?) = stateDecision("same-creature-crossing",
    if (witness == null) Verdict.UNKNOWN else Verdict.MATCH,
    if (witness == null) "No bounded same-creature starting value and fixed increase establish a crossing."
    else "Assume ${witness.example} has its printed value ${witness.startingValue} at the checkpoint. The same creature receives +${witness.assumedIncrease}.")

internal fun creatureStateReport(catalog: Catalog, commander: String, identity: List<String>, query: String?,
    eligibility: List<EligibilityEvidence>, counts: Map<String, Int>, extracted: PathwayExtractor, inputCards: List<String>,
    configuration: FocusedConfiguration.CreatureState): DiscoveryReport {
    val byName = eligibility.associateBy { it.card }
    val actions = extracted.actions.associateBy { it.id }
    val projection = FocusedConfiguration.Characteristics(characteristic = configuration.characteristic)
    val results = buildList {
        fun row(cardName: String, face: String, actionId: String, path: String, scope: String, native: JsonElement,
            evidence: CreatureStateEvidence, decisions: List<Decision>, prerequisites: List<String>) {
            val card = checkNotNull(catalog.card(cardName))
            val provenance = catalog.provenance(cardName)
            val eligible = byName.getValue(cardName)
            val verdict = all(decisions.map { it.verdict })
            add(ResultEvidence(cardName, card.oracleId ?: "${card.setCode}:${card.metadata.collectorNumber}:${card.name}",
                face, actionId, path, Contribution.CREATURE_CHARACTERISTIC_STATE, verdict,
                evidence.route.name, if (evidence.mode == CharacteristicStateMode.DEPENDS) "CONDITION" else "EFFECT",
                scope, prerequisites.distinct(), evidence.outcomePath, native, decisions,
                listOfNotNull(DefinitionSources.paths[cardName]?.let { "$ARGENTUM_REPOSITORY_URL/blob/$ARGENTUM_SHA/$it" },
                    if (provenance.origin == "APPLICATION_EXTENSION") provenance.source else "native:$face.$path"),
                eligible.format, eligible.deck, contributionClassification = Contribution.CREATURE_CHARACTERISTIC_STATE.takeIf { verdict == Verdict.MATCH },
                provenance = provenance, mechanicalCompatibility = verdict, policyAcceptance = Verdict.MATCH, creatureState = evidence))
        }
        if (CharacteristicStateMode.CONTRIBUTES in configuration.modes) {
            for (fact in extracted.facts) {
                val stat = fact.statModification
                val token = fact.tokenCreation
                when {
                    token != null -> {
                        val base = extracted.creatureStateTokenBases[fact.id]
                        val value = base?.value(configuration.characteristic)
                        val witness = value?.let { CreatureStateWitness(token.templateReference, it) }
                        val decisions = listOf(
                            stateDecision("controlled-creature-token", fact.compatible(FactConstraints(kind = FactKind.CREATE_TOKEN,
                                createdCreature = true, controller = Controller.YOU, positiveQuantity = true)),
                                "At least one creature token must enter under your control."),
                            stateDecision("token-context", extracted.creatureStateTokenContexts[fact.id] ?: Verdict.UNKNOWN, "Native timing and branch must permit token creation."),
                            stateDecision("token-base-threshold", value?.let { supports(it >= configuration.threshold) } ?: Verdict.UNKNOWN,
                                "Fixed template value ${value ?: "unresolved"} for the selected characteristic."),
                            stateDecision("viable-base-toughness", if ((base?.toughness ?: 0) > 0) Verdict.MATCH else Verdict.UNKNOWN,
                                "A positive fixed base toughness witnesses a viable creature before other state changes."))
                        row(fact.card, fact.face, fact.actionId, fact.path, token.templateReference, fact.native,
                            configuration.contribution(CreatureStateRoute.TOKEN, "BATTLEFIELD_ENTRY", witness), decisions, fact.prerequisites)
                    }
                    fact.kind == FactKind.MOVE_OBJECT && fact.sourceZone == Zone.GRAVEYARD && fact.destinationZone == Zone.BATTLEFIELD -> {
                        val sourceBound = fact.binding == "Self"
                        val native = fact.native as? JsonObject
                        val target = (native?.get("target") as? JsonObject)?.get("type")
                        val direct = native?.get("type") == JsonPrimitive("MoveToZone") && fact.movesOriginalCard &&
                            (sourceBound || target in listOf(JsonPrimitive("ContextTarget"), JsonPrimitive("BoundVariable")))
                        val scope = ObjectScope(fact.objectFilter)
                        val constraint = FactConstraints(kind = FactKind.MOVE_OBJECT, creature = true,
                            token = TokenStatus.NONTOKEN, from = Zone.GRAVEYARD, to = Zone.BATTLEFIELD, controller = Controller.YOU)
                        val destination = fact.compatible(constraint)
                        val applicable = direct && destination == Verdict.MATCH
                        val fixedSource = if (sourceBound && fact.face == "front") catalog.card(fact.card)?.fixedCreatureBase() else null
                        val fixedValue = fixedSource?.value(configuration.characteristic)
                        val witness = when {
                            !applicable -> null
                            sourceBound -> fixedValue?.takeIf { fixedSource.toughness?.let { t -> t > 0 } == true }
                                ?.let { CreatureStateWitness(fact.card, it) }
                            else -> catalog.creatureRecipients.characteristicWitness(scope, configuration.characteristic,
                                configuration.threshold..Int.MAX_VALUE)
                        }
                        val decisions = listOf(
                            stateDecision("controlled-creature-arrival", destination, "The original creature card must arrive under your control."),
                            stateDecision("direct-arrival", if (direct) Verdict.MATCH else Verdict.UNKNOWN, "Requires a bounded direct graveyard move."),
                            stateDecision("entrant-base-threshold", when {
                                fixedValue != null && fixedValue < configuration.threshold -> Verdict.NO_MATCH
                                witness != null -> Verdict.MATCH
                                else -> Verdict.UNKNOWN
                            }, witness?.let { "${it.example} has a fixed printed value of ${it.startingValue}." }
                                ?: "No qualifying fixed printed characteristic is established for the entrant."))
                        row(fact.card, fact.face, fact.actionId, fact.path, fact.objectFilter.description, fact.native,
                            configuration.contribution(CreatureStateRoute.GRAVEYARD_ARRIVAL, "BATTLEFIELD_ENTRY", witness), decisions, fact.prerequisites)
                    }
                    stat != null -> {
                        val sourceBound = stat.recipient == StatRecipient.SOURCE
                        val types = extracted.counterSourceTypes[fact.card to fact.face].takeIf { sourceBound }
                        val checks = projection.statDecisions(fact, stat, catalog.creatureRecipients, types)
                        val bounds = stat.amount(configuration.characteristic).bounds
                        val increment = bounds.lower?.takeIf { it == bounds.upper && it in 1..Int.MAX_VALUE.toLong() }?.toInt()
                            ?.takeUnless { sourceBound && stat.duration == StatDuration.ONGOING }
                        val witness = configuration.crossing(catalog, fact.statRecipientScope(), checks, increment,
                            sourceBound, fact.card, fact.face, stat.excludesSource)
                        val checkpoint = if (stat.duration == StatDuration.ONGOING) "WHEN_STATIC_BONUS_STARTS_APPLYING" else "RESOLUTION_INSTRUCTION"
                        row(fact.card, fact.face, fact.actionId, fact.path, fact.objectFilter.description, fact.native,
                            configuration.contribution(CreatureStateRoute.STAT_INCREASE, checkpoint, witness),
                            checks + crossingDecision(witness), fact.prerequisites)
                    }
                }
            }
            for (placement in extracted.counterPlacements) {
                if (placement.type != CounterType.PLUS_ONE_PLUS_ONE) continue
                val origin = placement.action
                val group = extracted.counterGroupContexts[origin.actionId to origin.path]
                val sourceBound = placement.target == EffectTarget.Self || placement.recipient.sourceCreature != null
                val types = extracted.counterSourceTypes[origin.card to origin.face].takeIf { sourceBound }
                val checks = projection.placementDecisions(placement, catalog.creatureRecipients, types, group)
                val increase = (placement.amount as? DynamicAmount.Fixed)?.amount.takeIf { placement.timing == PlacementTiming.RESOLUTION }
                val witness = configuration.crossing(catalog, placement.recipient.scope(), checks, increase,
                    sourceBound, origin.card, origin.face, group?.first?.excludesSource == true)
                row(origin.card, origin.face, origin.actionId, origin.path, placement.recipient.filter.description, origin.native,
                    configuration.contribution(CreatureStateRoute.COUNTER_PLACEMENT,
                        if (placement.timing == PlacementTiming.ENTRY) "BATTLEFIELD_ENTRY" else "RESOLUTION_INSTRUCTION", witness),
                    checks + crossingDecision(witness), origin.prerequisites)
            }
        }
        if (CharacteristicStateMode.DEPENDS in configuration.modes) {
            for (dependency in extracted.characteristicDependencies) {
                val action = actions[dependency.actionId] ?: continue
                val native = nativeAt(action, dependency.path)
                val decisions = listOf(
                    stateDecision("required-characteristic", supports(dependency.characteristic == configuration.characteristic),
                        "The mechanic checks ${dependency.characteristic.name.lowercase()}."),
                    stateDecision("minimum-implies-requested", supports(dependency.minimum >= configuration.threshold),
                        "The native minimum is ${dependency.minimum}."),
                    stateDecision("controlled-creature-subject", catalog.creatureRecipients.evaluate(dependency.scope, Controller.YOU,
                        excludedSource = action.card.takeIf { dependency.excludesSource }),
                        "The required creature must be under your control and meet the native filter."),
                    stateDecision("dependency-context", dependency.support, "Native timing and subject binding must establish the requirement."),
                    stateDecision("dependency-native-path", if (native == null) Verdict.UNKNOWN else Verdict.MATCH, dependency.path))
                row(action.card, action.face, action.id, dependency.path, dependency.scope.filter.description, native ?: JsonNull,
                    CreatureStateEvidence(CharacteristicStateMode.DEPENDS, dependency.route, dependency.characteristic,
                        configuration.threshold, dependency.checkpoint.name, requiredMinimum = dependency.minimum, outcomePath = dependency.outcomePath),
                    decisions, dependency.prerequisites + listOfNotNull("The source cannot satisfy the requirement.".takeIf { dependency.excludesSource }))
            }
        }
    }
    val matches = results.filter { it.verdict == Verdict.MATCH }
    return DiscoveryReport(objective = CREATURE_STATE_OBJECTIVE, commander = commander, allowedIdentity = identity,
        conventionalQuery = query, counts = counts + mapOf("accepted_state_pathways" to matches.size,
            "accepted_state_cards" to matches.distinctBy { it.card }.size, "unknown_query_pathways" to results.count { it.verdict == Verdict.UNKNOWN }),
        eligibility = eligibility, results = results, actions = extracted.actions, unsupported = extracted.unsupported,
        limitations = discoveryLimitations + listOf(
            "Printed values and native templates supply bounded examples. Argentum determines actual projected characteristics.",
            "A modification can establish a crossing only with a same-creature starting example below the minimum.",
            "Dependency requires a native minimum at least as strict as the selected one and a supported controlled-creature binding."),
        structuralSupport = extracted.structuralSupport, facts = extracted.facts, mechanicalInputCards = inputCards,
        translationAssurance = eligibility.mapNotNull { catalog.translationAssurance(it.card) },
        eventOutcomes = extracted.eventOutcomes, selfReturns = extracted.selfReturns)
}
