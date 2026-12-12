package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.targets.TargetPlayer
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.Catalog
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

internal const val DRAW_OBJECTIVE = "draw-cards"
internal const val LIFE_GAIN_OBJECTIVE = "gain-life"
internal const val PLAYER_DAMAGE_OBJECTIVE = "deal-noncombat-player-damage"
internal const val LIFE_LOSS_OBJECTIVE = "cause-opponent-life-loss"

@Serializable
enum class PlayerEventKind(val outcome: OutcomeKind, val maximumMinimum: Int, val opponent: Boolean = false) {
    DRAW(OutcomeKind.DRAW_CARDS, 6),
    GAIN_LIFE(OutcomeKind.GAIN_LIFE, 10),
    DAMAGE(OutcomeKind.DEAL_PLAYER_DAMAGE, 10, opponent = true),
    LOSE_LIFE(OutcomeKind.LOSE_LIFE, 10, opponent = true)
}

@Serializable data class PlayerDamageSource(
    val target: EffectTarget?,
    val description: String,
    val compatibility: Verdict,
)

@Serializable
data class PlayerEventProduction(
    val kind: PlayerEventKind,
    val amount: DynamicAmount,
    val bounds: AmountBounds,
    val binding: EventPlayerBinding,
    val recipientCompatibility: Verdict,
    val branchCompatibility: Verdict,
    val optional: Boolean,
    val checkpoint: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val damageSource: PlayerDamageSource? = null,
)

internal data class PlayerEventPath(
    val card: String,
    val face: String,
    val actionId: String,
    val path: String,
    val production: PlayerEventProduction,
    val prerequisites: List<String>,
    val native: JsonElement,
    val circumstances: Circumstances,
    val outcome: EventOutcome?,
) {
    fun decisions(minimum: Int): List<Decision> {
        val (lower, upper) = production.bounds
        val amount = when {
            upper != null && upper < minimum -> Verdict.NO_MATCH
            lower != null && lower >= minimum -> Verdict.MATCH
            else -> Verdict.UNKNOWN
        }
        val recipientRequirement = if (production.kind.opponent) "An opponent of the action's player must be eligible."
            else "The action's player must be an eligible recipient."
        return listOf(
            Decision("player-event-recipient", production.recipientCompatibility, "MECHANICAL",
                "Recipient: ${production.binding.description}. $recipientRequirement"),
            Decision("player-event-quantity", amount, "MECHANICAL",
                "One instruction must supply at least $minimum per player. Native amount: ${production.amount.description}."),
            Decision("player-event-branch", production.branchCompatibility, "MECHANICAL",
                "The native action, timing and selected branch must permit this operation."),
        ) + listOfNotNull(production.damageSource?.let {
            Decision("player-event-damage-source", it.compatibility, "MECHANICAL", "Damage source: ${it.description}.")
        })
    }
}

internal fun TargetPlayer.permitsChoosingController(): Boolean =
    restriction == null && count == 1 && !unlimited && dynamicMinCount == null && dynamicMaxCount == null

internal fun playerEventReport(catalog: Catalog, commander: String?, identity: List<String>?, query: String?,
    eligibility: List<EligibilityEvidence>, counts: Map<String, Int>, extracted: PathwayExtractor, input: List<String>,
    configuration: FocusedConfiguration.PlayerEvent): DiscoveryReport {
    val byName = eligibility.associateBy { it.card }
    val results = extracted.playerEventPaths.asSequence().filter { it.production.kind == configuration.event }.map { path ->
        val card = checkNotNull(catalog.card(path.card))
        val eligible = byName.getValue(path.card)
        val provenance = catalog.provenance(path.card)
        val decisions = path.decisions(configuration.minimum)
        val verdict = all(decisions.map { it.verdict })
        val contribution = Contribution.PLAYER_EVENT_GENERATION
        ResultEvidence(path.card, card.oracleId ?: "${card.setCode}:${card.metadata.collectorNumber}:${card.name}",
            path.face, path.actionId, path.path, contribution, verdict, path.production.kind.outcome.name, "EFFECT",
            path.production.binding.description, path.prerequisites, null, path.native, decisions,
            listOfNotNull(DefinitionSources.paths[path.card]?.let { "$ARGENTUM_REPOSITORY_URL/blob/$ARGENTUM_SHA/$it" },
                if (provenance.origin == "APPLICATION_EXTENSION") provenance.source else "native:${path.face}.${path.path}"),
            eligible.format, eligible.deck, contributionClassification = contribution.takeIf { verdict == Verdict.MATCH },
            controllerCompatibility = path.production.recipientCompatibility, provenance = provenance, mechanicalCompatibility = verdict,
            policyAcceptance = Verdict.MATCH, circumstances = path.circumstances, eventOutcome = path.outcome, playerEvent = path.production)
    }.toList()
    val matches = results.filter { it.verdict == Verdict.MATCH }
    val interpreted = results.filter { it.mechanicalCompatibility != Verdict.UNKNOWN }.mapTo(hashSetOf()) { it.actionId to it.abilityPath }
    return DiscoveryReport(objective = configuration.family.id, commander = commander, allowedIdentity = identity,
        conventionalQuery = query, counts = counts + mapOf("accepted_player_event_paths" to matches.size,
            "accepted_player_event_cards" to matches.distinctBy { it.card }.size,
            "unknown_query_pathways" to results.count { it.verdict == Verdict.UNKNOWN }),
        eligibility = eligibility, results = results, actions = extracted.actions,
        unsupported = extracted.unsupported.filter { it.actionId to it.path !in interpreted },
        limitations = discoveryLimitations + listOf(
            "Counts are per recipient and per native instruction. Costs, other effects and separate occurrences remain independent.",
            if (configuration.event.opponent)
                "Actual damage or life loss depends on native execution, legal choices and applicable prevention or replacement effects."
            else "Actual drawing or life gain depends on native execution, legal choices and applicable replacement effects.",
            "Indirect production, unbound quantities and unsupported player or branch contexts need separate evidence."),
        structuralSupport = extracted.structuralSupport.map { support ->
            if (support.status == SupportStatus.UNSUPPORTED && support.actionId to support.path in interpreted)
                support.copy(status = SupportStatus.SUPPORTED,
                    reason = "The direct player operation is interpreted for this configuration. See its separate recipient, quantity and branch decisions.")
            else support
        }, facts = extracted.facts, mechanicalInputCards = input,
        translationAssurance = eligibility.mapNotNull { catalog.translationAssurance(it.card) },
        eventOutcomes = extracted.eventOutcomes, selfReturns = extracted.selfReturns)
}
