package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import dev.mtg.assistant.Catalog
import kotlinx.serialization.json.JsonNull

const val KEYWORD_OBJECTIVE = "modify-creature-keyword"

/** Exact, parameter-free battlefield capability identities. */
internal val objectiveKeywords = setOf(
    Keyword.FLYING, Keyword.MENACE, Keyword.INTIMIDATE, Keyword.FEAR, Keyword.SHADOW,
    Keyword.HORSEMANSHIP, Keyword.SKULK,
    Keyword.SWAMPWALK, Keyword.FORESTWALK, Keyword.ISLANDWALK, Keyword.MOUNTAINWALK,
    Keyword.PLAINSWALK, Keyword.DESERTWALK, Keyword.NONBASIC_LANDWALK, Keyword.LEGENDARY_LANDWALK,
    Keyword.FIRST_STRIKE, Keyword.DOUBLE_STRIKE, Keyword.TRAMPLE, Keyword.DEATHTOUCH,
    Keyword.LIFELINK, Keyword.VIGILANCE, Keyword.REACH, Keyword.PROVOKE, Keyword.FLANKING,
    Keyword.EXALTED, Keyword.MYRIAD, Keyword.INGEST, Keyword.BANDING, Keyword.DEFENDER,
    Keyword.INDESTRUCTIBLE, Keyword.HEXPROOF, Keyword.SHROUD, Keyword.HASTE, Keyword.PROWESS, Keyword.RIOT
)

private fun KeywordRecipientBinding.description(operation: KeywordOperation): String {
    val filter = scope.filter
    val subject = when (operation.recipient) {
        KeywordRecipient.SOURCE -> "the source creature"
        KeywordRecipient.ATTACHED_HOST -> "the attached host"
        KeywordRecipient.UNRESOLVED -> "the native recipient"
        else -> when (filter.controllerPredicate) {
            ControllerPredicate.ControlledByYou -> "${filter.copy(controllerPredicate = null).description} you control"
            ControllerPredicate.ControlledByOpponent -> "${filter.copy(controllerPredicate = null).description} an opponent controls"
            else -> filter.description
        }
    }
    return subject + if (excludesSource) ", except the source" else ""
}

private fun FocusedConfiguration.Keywords.decisions(operation: KeywordOperation, recipientVerdict: Verdict,
    scope: KeywordRecipientBinding, nativeFound: Boolean): List<Decision> {
    val ongoing = operation.applicationCheckpoint == KeywordCheckpoint.STATIC_WHILE_ACTIVE
    fun matches(value: Boolean) = if (value) Verdict.MATCH else Verdict.NO_MATCH
    fun check(stage: String, verdict: Verdict, reason: String) = Decision(stage, verdict, "MECHANICAL", reason)
    val durationDecision = when {
        !ongoing && operation.expiry == null -> Verdict.UNKNOWN
        duration == ModificationDuration.ANY -> Verdict.MATCH
        duration == ModificationDuration.ONGOING -> matches(ongoing)
        else -> matches(operation.expiry == KeywordExpiry.TURN_CLEANUP)
    }
    val durationReason = when {
        ongoing -> "Ongoing while the static ability remains active."
        operation.expiry == KeywordExpiry.TURN_CLEANUP -> "Until end of turn."
        else -> "This native duration lacks a supported classification."
    }
    return listOf(
        check("keyword-identity", if (operation.capability == null) Verdict.UNKNOWN else matches(operation.nativeKeyword == capability.name),
            operation.capability ?: "Unresolved native keyword ${operation.nativeKeyword}."),
        check("keyword-change", matches(operation.change == modification), "Native instruction ${operation.change.name.lowercase()}s the capability."),
        check("keyword-recipient", recipientVerdict, scope.scope.unresolved ?: scope.description(operation)),
        check("keyword-duration", durationDecision, durationReason),
        check("keyword-activation", scope.activationSupport, "Native activation restrictions and any source-consuming cost must allow the contribution."),
        check("keyword-branch", operation.branchSupport, "Native action and branch prerequisites apply."),
        check("keyword-active-condition", scope.conditionSupport ?: if (operation.ongoingConditionPath == null) Verdict.MATCH else Verdict.UNKNOWN,
            operation.ongoingConditionPath?.let { "The native condition at $it must hold while the change applies." }
                ?: "The instruction has no separate ongoing condition."),
        check("keyword-native-path", if (nativeFound) Verdict.MATCH else Verdict.UNKNOWN, "Native instruction at ${operation.path}.")
    )
}

internal fun keywordModificationReport(catalog: Catalog, commander: String?, identity: List<String>?, query: String?,
    eligibility: List<EligibilityEvidence>, counts: Map<String, Int>, extracted: PathwayExtractor, inputCards: List<String>,
    configuration: FocusedConfiguration.Keywords): DiscoveryReport {
    val byName = eligibility.associateBy { it.card }
    val results = buildList {
        for (action in extracted.actions) {
            for (operation in action.keywordOperations) {
                val binding = extracted.keywordRecipients[action.id to operation.path] ?: continue
                val card = checkNotNull(catalog.card(action.card))
                val provenance = catalog.provenance(action.card)
                val eligible = byName.getValue(action.card)
                val self = operation.recipient == KeywordRecipient.SOURCE
                val excluded = action.card.takeIf { binding.excludesSource }
                val ordinary = catalog.creatureRecipients.evaluate(binding.scope, configuration.recipient.controller,
                    sourceBound = self, excludedSource = excluded)
                val recipient = if (ordinary != Verdict.MATCH || configuration.subject == SubjectConstraints()) ordinary
                else catalog.creatureRecipients.evaluate(binding.scope, configuration.recipient.controller,
                    sourceTypes = extracted.counterSourceTypes[action.card to action.face].takeIf { self },
                    sourceBound = self, excludedSource = excluded, constraints = configuration.subject)
                val native = nativeAt(action, operation.path)
                val decisions = configuration.decisions(operation, recipient, binding, native != null)
                val verdict = all(decisions.map { it.verdict })
                val ongoing = operation.applicationCheckpoint == KeywordCheckpoint.STATIC_WHILE_ACTIVE
                add(ResultEvidence(action.card, card.oracleId ?: "${card.setCode}:${card.metadata.collectorNumber}:${card.name}",
                    action.face, action.id, operation.path, Contribution.KEYWORD_MODIFICATION, verdict,
                    if (operation.change == KeywordChange.GRANT) "GRANT_KEYWORD" else "REMOVE_KEYWORD",
                    if (ongoing) "STATIC" else "EFFECT", binding.description(operation),
                    binding.prerequisites, null, native ?: JsonNull, decisions,
                    listOfNotNull(DefinitionSources.paths[action.card]?.let { "$ARGENTUM_REPOSITORY_URL/blob/$ARGENTUM_SHA/$it" },
                        if (provenance.origin == "APPLICATION_EXTENSION") provenance.source else "native:${action.face}.${operation.path}"),
                    eligible.format, eligible.deck, contributionClassification = Contribution.KEYWORD_MODIFICATION.takeIf { verdict == Verdict.MATCH },
                    provenance = provenance, mechanicalCompatibility = verdict, policyAcceptance = Verdict.MATCH,
                    keywordOperation = operation))
            }
        }
    }
    val matches = results.filter { it.verdict == Verdict.MATCH }
    return DiscoveryReport(objective = KEYWORD_OBJECTIVE, commander = commander, allowedIdentity = identity, conventionalQuery = query,
        counts = counts + mapOf("accepted_keyword_paths" to matches.size, "accepted_keyword_cards" to matches.distinctBy { it.card }.size,
            "unknown_query_pathways" to results.count { it.verdict == Verdict.UNKNOWN }),
        eligibility = eligibility, results = results, actions = extracted.actions, unsupported = extracted.unsupported,
        limitations = discoveryLimitations + listOf(
            "Each contribution must qualify for the same exact keyword, change, recipient and duration.",
            "Current battlefield membership, conditions and the projected outcome depend on native execution.",
            "Keyword counters, attachment restrictions outside bounded Aura and Equipment relationships, and parameterized keyword families remain unresolved."),
        structuralSupport = extracted.structuralSupport, facts = extracted.facts, mechanicalInputCards = inputCards,
        translationAssurance = eligibility.mapNotNull { catalog.translationAssurance(it.card) },
        eventOutcomes = extracted.eventOutcomes, selfReturns = extracted.selfReturns)
}
