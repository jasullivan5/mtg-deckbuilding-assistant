package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import com.wingedsheep.sdk.scripting.values.ManaColorSet
import dev.mtg.assistant.Catalog
import kotlinx.serialization.Serializable

internal const val MANA_OBJECTIVE = "add-mana"

@Serializable enum class ManaColor { ANY, WHITE, BLUE, BLACK, RED, GREEN, COLORLESS }
@Serializable enum class ManaChoice { FIXED, ONE_COLOR, DISTRIBUTED, DISTINCT_COLORS, UNRESOLVED }

@Serializable data class ManaProduction(
    val family: String, val choice: ManaChoice, val colors: Set<ManaColor>?, val colorDescription: String,
    val amount: AmountBounds, val amountDescription: String, val receiver: String, val chooser: String?,
    val restriction: String?, val expiry: String?, val spendingRiders: List<String>
) {
    fun decisions(confidence: Verdict, configuration: FocusedConfiguration.Mana): List<Decision> {
        val requested = configuration.color
        val color = when {
            colors?.isEmpty() == true -> Verdict.NO_MATCH
            requested == ManaColor.COLORLESS && choice != ManaChoice.FIXED -> Verdict.NO_MATCH
            colors == null -> Verdict.UNKNOWN
            requested == ManaColor.ANY || requested in colors -> Verdict.MATCH
            else -> Verdict.NO_MATCH
        }
        val cap = if (choice == ManaChoice.DISTINCT_COLORS)
            if (requested == ManaColor.ANY) colors?.size else 1 else null
        fun capped(value: Long?) = if (cap == null) value else minOf(value ?: cap.toLong(), cap.toLong())
        val upper = capped(amount.upper)
        val lower = amount.lower?.let(::capped)
        val count = when {
            upper != null && upper < configuration.minimum -> Verdict.NO_MATCH
            lower != null && lower >= configuration.minimum -> Verdict.MATCH
            else -> Verdict.UNKNOWN
        }
        fun decision(key: String, verdict: Verdict, reason: String) = Decision(key, verdict, "MECHANICAL", reason)
        return listOf(
            decision("mana-recipient", when (receiver) {
                "YOU" -> Verdict.MATCH
                "OPPONENT", "OPPONENTS" -> Verdict.NO_MATCH
                else -> Verdict.UNKNOWN
            }, "Native pool recipient: $receiver."),
            decision("mana-color", color, "Native output: $colorDescription. Requested ${requested.name.lowercase()}."),
            decision("mana-quantity", count, "Requires at least ${configuration.minimum} units from one operation. Native quantity: $amountDescription."),
            decision("mana-branch", confidence, "The native action and branch must permit the production instruction.")
        )
    }
}

internal fun manaInstruction(effect: Effect, receiver: String): ManaProduction? {
    fun colors(values: Iterable<Color>) = values.mapTo(linkedSetOf()) { ManaColor.valueOf(it.name) }
    fun production(family: String, choice: ManaChoice, colors: Set<ManaColor>?, description: String,
        amount: DynamicAmount, restriction: ManaRestriction?, expiry: ManaExpiry? = null,
        riders: Set<ManaSpellRider> = emptySet(), chooser: String? = null) =
        ManaProduction(family, choice, colors, description, amountBounds(amount), amount.description, receiver, chooser,
            restriction?.description, expiry?.name, riders.map { it.description }.sorted())
    return when (effect) {
        is AddManaEffect -> production("AddMana", ManaChoice.FIXED, colors(listOf(effect.color)), effect.color.name.lowercase(),
            effect.amount, effect.restriction, effect.expiry, effect.riders)
        is AddColorlessManaEffect -> production("AddColorlessMana", ManaChoice.FIXED, setOf(ManaColor.COLORLESS), "colorless",
            effect.amount, effect.restriction, effect.expiry, effect.riders)
        is AddManaOfChoiceEffect -> production("AddManaOfChoice", ManaChoice.ONE_COLOR, when (val set = effect.colorSet) {
            ManaColorSet.AnyColor -> colors(Color.entries)
            is ManaColorSet.Specific -> colors(set.colors)
            else -> null
        }, effect.colorSet.description, effect.amount, effect.restriction, riders = effect.riders,
            chooser = if (effect.colorChosenByRecipient) "RECIPIENT" else "CONTROLLER")
        is AddDynamicManaEffect -> production("AddDynamicMana",
            if (effect.differentColors) ManaChoice.DISTINCT_COLORS else ManaChoice.DISTRIBUTED,
            colors(effect.allowedColors), effect.allowedColors.joinToString(", ") { it.name.lowercase() },
            effect.amountSource, effect.restriction, effect.expiry, chooser = "CONTROLLER")
        is AddOneManaOfEachColorAmongEffect -> ManaProduction("AddOneManaOfEachColorAmong", ManaChoice.UNRESOLVED, null,
            "colors read from the game state", AmountBounds(0, 5), "one unit per resolved color", receiver, null, effect.restriction?.description, null, emptyList())
        else -> null
    }
}

internal fun manaProductionReport(catalog: Catalog, commander: String?, identity: List<String>?, query: String?,
    eligibility: List<EligibilityEvidence>, counts: Map<String, Int>, extracted: PathwayExtractor, inputCards: List<String>,
    configuration: FocusedConfiguration.Mana): DiscoveryReport {
    val byName = eligibility.associateBy { it.card }
    val results = extracted.facts.mapNotNull { fact ->
        val mana = fact.manaProduction ?: return@mapNotNull null
        val card = checkNotNull(catalog.card(fact.card))
        val provenance = catalog.provenance(fact.card)
        val eligible = byName.getValue(fact.card)
        val decisions = mana.decisions(fact.confidence, configuration)
        val verdict = all(decisions.map { it.verdict })
        ResultEvidence(fact.card, card.oracleId ?: "${card.setCode}:${card.metadata.collectorNumber}:${card.name}",
            fact.face, fact.actionId, fact.path, Contribution.MANA_PRODUCTION, verdict, fact.operation, fact.costOrEffect,
            "Mana pool: ${mana.receiver}", fact.prerequisites, null, fact.native, decisions,
            listOfNotNull(DefinitionSources.paths[fact.card]?.let { "$ARGENTUM_REPOSITORY_URL/blob/$ARGENTUM_SHA/$it" },
                if (provenance.origin == "APPLICATION_EXTENSION") provenance.source else "native:${fact.face}.${fact.path}"),
            eligible.format, eligible.deck, contributionClassification = Contribution.MANA_PRODUCTION.takeIf { verdict == Verdict.MATCH },
            provenance = provenance, mechanicalCompatibility = verdict, policyAcceptance = Verdict.MATCH,
            circumstances = fact.circumstances, manaProduction = mana)
    }
    val matches = results.filter { it.verdict == Verdict.MATCH }
    return DiscoveryReport(objective = MANA_OBJECTIVE, commander = commander, allowedIdentity = identity, conventionalQuery = query,
        counts = counts + mapOf("accepted_mana_paths" to matches.size, "accepted_mana_cards" to matches.distinctBy { it.card }.size,
            "unknown_query_pathways" to results.count { it.verdict == Verdict.UNKNOWN }),
        eligibility = eligibility, results = results, actions = extracted.actions, unsupported = extracted.unsupported,
        limitations = discoveryLimitations + listOf(
            "Each result describes gross output from one native operation. Timing and costs remain separate.",
            "Context-dependent colors and quantities remain unresolved where the native declaration does not establish the requested possibility.",
            "Resource creation, granted abilities, and mana-production modifiers use separate relationships."),
        structuralSupport = extracted.structuralSupport, facts = extracted.facts, mechanicalInputCards = inputCards,
        translationAssurance = eligibility.mapNotNull { catalog.translationAssurance(it.card) },
        eventOutcomes = extracted.eventOutcomes, selfReturns = extracted.selfReturns)
}
