package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.model.CardLayout
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.coverage.oracleId
import dev.mtg.assistant.extensions.TranslationAssurance
import dev.mtg.assistant.extensions.QualificationState
import dev.mtg.assistant.objectives.GRAVEYARD_CREATURE_OBJECTIVE
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.EncodeDefault

@Serializable
enum class FocusedObjective(val id: String, val configurationRequired: Boolean = false) {
    @SerialName("own-nontoken-creature-deaths") DEATHS("own-nontoken-creature-deaths"),
    @SerialName("reanimate-own-creatures") REANIMATION("reanimate-own-creatures"),
    @SerialName("create-creature-tokens") TOKENS("create-creature-tokens"),
    @SerialName(DEATH_HISTORY_OBJECTIVE) DEATH_HISTORY(DEATH_HISTORY_OBJECTIVE),
    @SerialName(GRAVEYARD_CREATURE_OBJECTIVE) GRAVEYARD(GRAVEYARD_CREATURE_OBJECTIVE),
    @SerialName(COUNTER_OBJECTIVE) COUNTERS(COUNTER_OBJECTIVE),
    @SerialName(CHARACTERISTIC_OBJECTIVE) CHARACTERISTICS(CHARACTERISTIC_OBJECTIVE, true),
    @SerialName(KEYWORD_OBJECTIVE) KEYWORDS(KEYWORD_OBJECTIVE, true),
    @SerialName(CREATURE_STATE_OBJECTIVE) CREATURE_STATE(CREATURE_STATE_OBJECTIVE, true),
    @SerialName(MANA_OBJECTIVE) MANA(MANA_OBJECTIVE, true),
    @SerialName(DRAW_OBJECTIVE) DRAW(DRAW_OBJECTIVE, true),
    @SerialName(LIFE_GAIN_OBJECTIVE) LIFE_GAIN(LIFE_GAIN_OBJECTIVE, true),
    @SerialName(PLAYER_DAMAGE_OBJECTIVE) PLAYER_DAMAGE(PLAYER_DAMAGE_OBJECTIVE, true),
    @SerialName(LIFE_LOSS_OBJECTIVE) LIFE_LOSS(LIFE_LOSS_OBJECTIVE, true)
}

@Serializable enum class AttributeSelector(val cardType: CardType?) {
    CREATURE(CardType.CREATURE), ARTIFACT(CardType.ARTIFACT), LAND(CardType.LAND), POWER_4(null)
}
@Serializable enum class CompositionRole { INCLUDE, REQUIRE, EXCLUDE }
@Serializable sealed interface CompositionComponent {
    @Serializable @SerialName("focused")
    data class Focused(val objective: FocusedObjective) : CompositionComponent
    @Serializable @SerialName("configured")
    data class Configured(val configuration: FocusedConfiguration) : CompositionComponent
    @Serializable @SerialName("attribute")
    data class Attribute(val selector: AttributeSelector) : CompositionComponent
}
private val CompositionComponent.family: FocusedObjective? get() = when (this) {
    is CompositionComponent.Focused -> objective
    is CompositionComponent.Configured -> configuration.family
    is CompositionComponent.Attribute -> null
}
private val CompositionComponent.key: String get() = when (this) {
    is CompositionComponent.Focused -> objective.id
    is CompositionComponent.Configured -> configuration.key
    is CompositionComponent.Attribute -> "attribute:${selector.name}"
}
@Serializable data class CompositionTerm(val role: CompositionRole, val component: CompositionComponent)
@Serializable data class CompositionRequest(val commander: String?, val terms: List<CompositionTerm>, val schemaVersion: Int = 1) {
    fun validate() {
        require(schemaVersion == 1) { "Unsupported composition request version." }
        require(commander == null || (commander.isNotBlank() && commander.length <= 200 && commander.none(Char::isISOControl))) {
            "Select one Commander by exact name."
        }
        require(terms.count { it.component.family != null } in 1..2) {
            "Select one or two focused objectives."
        }
        require(terms.count { it.component is CompositionComponent.Attribute } <= 2) { "Select at most two attributes." }
        require(terms.none { (it.component as? CompositionComponent.Focused)?.objective?.configurationRequired == true }) {
            "Configure the selected objective component."
        }
        require(terms.any { it.role == CompositionRole.INCLUDE }) { "Use Include for at least one component." }
        require(terms.count { it.role == CompositionRole.REQUIRE } <= 2) { "Use at most two Require components." }
        require(terms.count { it.role == CompositionRole.EXCLUDE } <= 1) { "Use at most one Exclude component." }
        require(terms.map { it.component.key }.distinct().size == terms.size) { "Use each objective or attribute only once." }
    }
}

@Serializable enum class ComponentVerdict { MATCH, NO_MATCH, UNKNOWN, UNEXAMINED }
@Serializable enum class CompositionStatus { CONFIRMED, UNRESOLVED, EXCLUDED, NOT_SELECTED, OUTSIDE_SCOPE }
@Serializable enum class CompositionScope { ELIGIBLE, BASIC_LAND, FORMAT_UNRESOLVED, FORMAT_INELIGIBLE, IDENTITY_UNRESOLVED, IDENTITY_INELIGIBLE }
@Serializable data class CompositionIdentity(
    val key: String, val nativeOracleId: String?, val setCode: String?, val collectorNumber: String?,
    val nativePrintingId: String?, val joinLimitation: String?
)
@Serializable data class AttributeEvidence(
    val selector: AttributeSelector, val face: String?, val layout: String, val characteristic: String?,
    val numericPower: Int?, val verdict: ComponentVerdict, val reason: String, val nativeField: String
)
@Serializable data class FocusedPathReference(
    val face: String, val actionId: String, val abilityPath: String, val branch: Contribution,
    val verdict: Verdict, val operation: String, val costOrEffect: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val deathMode: DeathContributionMode? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val characteristicStateMode: CharacteristicStateMode? = null
)
@Serializable data class ComponentEvidence(
    val termIndex: Int, val verdict: ComponentVerdict, val reason: String,
    val paths: List<FocusedPathReference> = emptyList(), val unsupportedRecords: Int = 0,
    val attribute: AttributeEvidence? = null, val pathCount: Int = paths.size
)
@Serializable data class ComposedCard(
    val index: Int, val card: String, val identity: CompositionIdentity, val scope: CompositionScope,
    val status: CompositionStatus, val components: List<ComponentEvidence>, val colorIdentity: List<String>,
    val commanderLegality: Verdict, val deckEligibility: Verdict?, val recordedQualification: QualificationState?,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val identityAuthoritative: Boolean? = null
)
@Serializable data class CompositionSummary(
    val applicationRevision: String, val argentumCommit: String, val commander: String?,
    val allowedIdentity: List<String>?, val request: CompositionRequest, val integratedPhysicalCards: Int,
    val commanderEligibleBeforeBasicLandExclusion: Int?, val evaluatedPhysicalCards: Int,
    val counts: Map<CompositionStatus, Int>, val scopeCounts: Map<CompositionScope, Int>,
    val limitations: List<String>, val schemaVersion: Int = 1,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val formatEligibleBeforeBasicLandExclusion: Int? = null
)
@Serializable data class CompositionReport(val summary: CompositionSummary, val cards: List<ComposedCard>)
@Serializable data class ComposedFocusedDetail(
    val termIndex: Int, val objective: FocusedObjective, val results: List<ResultEvidence>,
    val actions: List<ActionEvidence>, val facts: List<MechanicalFact>, val structuralSupport: List<StructuralSupport>,
    val unsupported: List<Unsupported>, val eventOutcomes: List<EventOutcome>, val selfReturns: List<SelfReturnLink>,
    val conditionalArrivals: List<dev.mtg.assistant.objectives.ConditionalArrival>, val stateDependencies: List<StateDependency>,
    val limitations: List<String>,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val configuration: FocusedConfiguration? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val objectiveKey: String? = null
)
@Serializable data class ComposedCardDetail(
    val card: ComposedCard, val eligibility: EligibilityEvidence, val typeLine: String, val oracleText: String,
    val source: String, val translationAssurance: TranslationAssurance?, val focused: List<ComposedFocusedDetail>
)

internal fun evaluateAttribute(card: CardDefinition, selector: AttributeSelector): AttributeEvidence {
    val type = selector.cardType
    val field = if (type == null) "CardDefinition.creatureStats.basePower" else "CardDefinition.typeLine"
    fun evidence(verdict: ComponentVerdict, reason: String, characteristic: String? = null,
        power: Int? = null, face: String? = card.name) =
        AttributeEvidence(selector, face, card.layout.name, characteristic, power, verdict, reason, field)
    if (card.layout == CardLayout.SPLIT) return evidence(ComponentVerdict.UNKNOWN,
        "The split layout has no single printed face for this selector.", face = null)
    if (type != null) {
        val line = card.typeLine.toString()
        if (card.typeLine.cardTypes.isEmpty()) return evidence(ComponentVerdict.UNKNOWN, "Native card types are unavailable.", line)
        val matches = type in card.typeLine.cardTypes
        return evidence(if (matches) ComponentVerdict.MATCH else ComponentVerdict.NO_MATCH,
            if (matches) "The printed type line includes ${type.name.lowercase()}."
            else "The printed type line does not include ${type.name.lowercase()}.", line)
    }
    if (card.layout != CardLayout.NORMAL || card.backFace != null || card.flipSide != null || card.cardFaces.isNotEmpty())
        return evidence(ComponentVerdict.UNKNOWN, "This alternate-face layout is outside the printed power selector.", face = null)
    val stats = card.creatureStats
    val power = stats?.basePower ?: return evidence(ComponentVerdict.UNKNOWN,
        if (stats == null) "No numeric printed power is available." else "Printed power depends on a variable characteristic.",
        stats?.power?.description)
    return evidence(if (power >= 4) ComponentVerdict.MATCH else ComponentVerdict.NO_MATCH,
        if (power >= 4) "Printed power ${power} meets the threshold of 4." else "Printed power ${power} is below 4.",
        power.toString(), power)
}

internal fun compositionStatus(terms: List<CompositionTerm>, components: List<ComponentEvidence>): CompositionStatus {
    val decisions = components.map { terms[it.termIndex].role to it.verdict }
    val included = decisions.any { (role, verdict) -> role == CompositionRole.INCLUDE && verdict == ComponentVerdict.MATCH }
    val possible = decisions.any { (role, verdict) -> role == CompositionRole.INCLUDE && verdict != ComponentVerdict.NO_MATCH }
    if (!possible) return CompositionStatus.NOT_SELECTED
    if (decisions.any { (role, verdict) -> role == CompositionRole.EXCLUDE && verdict == ComponentVerdict.MATCH })
        return CompositionStatus.EXCLUDED
    if (decisions.any { (role, verdict) -> role == CompositionRole.REQUIRE && verdict == ComponentVerdict.NO_MATCH })
        return CompositionStatus.NOT_SELECTED
    return if (included && decisions.all { (role, verdict) -> role != CompositionRole.REQUIRE || verdict == ComponentVerdict.MATCH })
        CompositionStatus.CONFIRMED else CompositionStatus.UNRESOLVED
}

private fun scope(card: CardDefinition, eligibility: EligibilityEvidence) = when {
    card.typeLine.isBasicLand -> CompositionScope.BASIC_LAND
    eligibility.format == Verdict.UNKNOWN -> CompositionScope.FORMAT_UNRESOLVED
    eligibility.format == Verdict.NO_MATCH -> CompositionScope.FORMAT_INELIGIBLE
    eligibility.deck == Verdict.UNKNOWN -> CompositionScope.IDENTITY_UNRESOLVED
    eligibility.deck == Verdict.NO_MATCH -> CompositionScope.IDENTITY_INELIGIBLE
    else -> CompositionScope.ELIGIBLE
}

private fun ResultEvidence.reference() =
    FocusedPathReference(face, actionId, abilityPath, branch, verdict, operation, costOrEffect, deathContribution?.mode, creatureState?.mode)

private fun focusedEvidence(index: Int, paths: List<FocusedPathReference>, unsupported: Int): ComponentEvidence {
    val (verdict, reason) = when {
        paths.any { it.verdict == Verdict.MATCH } -> ComponentVerdict.MATCH to "An existing focused objective pathway qualifies."
        paths.any { it.verdict == Verdict.UNKNOWN } -> ComponentVerdict.UNKNOWN to "An evaluated pathway has an unresolved objective decision."
        paths.isNotEmpty() -> ComponentVerdict.NO_MATCH to "The evaluated pathways do not qualify for this objective."
        else -> ComponentVerdict.UNEXAMINED to "The objective emitted no relevant pathway for this card."
    }
    return ComponentEvidence(index, verdict, reason, paths, unsupported)
}

internal class ComposedDiscovery(private val catalog: Catalog, val request: CompositionRequest, revision: String) {
    init { request.validate() }
    private val population = discoveryPopulation(catalog, request.commander)
    private val definitions = population.roots.sortedBy { it.name }
    private data class Focus(val index: Int, val family: FocusedObjective, val configuration: FocusedConfiguration?, val key: String)
    private val focused = request.terms.mapIndexedNotNull { index, term ->
        term.component.family?.let { Focus(index, it, (term.component as? CompositionComponent.Configured)?.configuration, term.component.key) }
    }
    var extractionNanos: Long = 0
        private set

    val report: CompositionReport = run {
        val scopeByName = definitions.associate { it.name to scope(it, population.byName.getValue(it.name)) }
        val input = definitions.filter { scopeByName.getValue(it.name) == CompositionScope.ELIGIBLE }
        val identityCounts = definitions.mapNotNull { oracleId(it.oracleId) }.groupingBy { it }.eachCount()
        val findings = focused.associate { it.index to mutableMapOf<String, ComponentEvidence>() }
        // Bound extraction memory. Only objectives with identical walker options share facts.
        focused.groupBy { focusedExtraction(it.family.id) }.forEach { (settings, objectives) ->
            input.chunked(1024).forEach { slice ->
                check(!Thread.currentThread().isInterrupted) { "Composition interrupted" }
                val extractionStarted = System.nanoTime()
                val extraction = settings.extract(slice,
                    inspectKeywordRecipients = objectives.any { it.family == FocusedObjective.KEYWORDS },
                    inspectCharacteristicStates = objectives.any { it.family == FocusedObjective.CREATURE_STATE },
                    inspectManaProduction = objectives.any { it.family == FocusedObjective.MANA },
                    inspectPlayerEvents = objectives.any { (it.configuration as? FocusedConfiguration.PlayerEvent)?.event?.opponent == false },
                    inspectOpponentEvents = objectives.any { (it.configuration as? FocusedConfiguration.PlayerEvent)?.event?.opponent == true })
                extractionNanos += System.nanoTime() - extractionStarted
                for (focus in objectives) {
                    val index = focus.index
                    val result = evaluateFocused(catalog, population, slice, focus.family.id, scopedEvidence = true, extracted = extraction,
                        configuration = focus.configuration)
                    val paths = result.results.groupBy({ it.card }, { it.reference() })
                    val diagnostics = result.unsupported.groupingBy { it.card }.eachCount()
                    val byName = findings.getValue(index)
                    slice.forEach { card ->
                        byName[card.name] = focusedEvidence(index, paths[card.name].orEmpty(), diagnostics[card.name] ?: 0)
                    }
                }
            }
        }
        val cards = definitions.mapIndexed { index, card ->
            val status = scopeByName.getValue(card.name)
            val eligibility = population.byName.getValue(card.name)
            val oracle = oracleId(card.oracleId)
            val unique = oracle != null && identityCounts[oracle] == 1
            val identity = CompositionIdentity(if (unique) "oracle:$oracle" else "native:${card.setCode}:${card.metadata.collectorNumber}:${card.name}",
                card.oracleId, card.setCode, card.metadata.collectorNumber, card.metadata.scryfallId,
                if (unique) null else "No unique native Oracle identity is available. This root remains separate.")
            val components = if (status != CompositionScope.ELIGIBLE) emptyList() else request.terms.mapIndexed { termIndex, term ->
                when (val component = term.component) {
                    is CompositionComponent.Focused, is CompositionComponent.Configured -> findings.getValue(termIndex).getValue(card.name)
                    is CompositionComponent.Attribute -> evaluateAttribute(card, component.selector).let {
                        ComponentEvidence(termIndex, it.verdict, it.reason, attribute = it)
                    }
                }
            }
            ComposedCard(index, card.name, identity, status, if (status == CompositionScope.ELIGIBLE)
                compositionStatus(request.terms, components) else CompositionStatus.OUTSIDE_SCOPE, components,
                eligibility.identity, eligibility.format, eligibility.deck, catalog.translationAssurance(card.name)?.qualification,
                eligibility.identityAuthoritative)
        }
        CompositionReport(CompositionSummary(revision, ARGENTUM_SHA, population.commander?.name,
            population.allowed?.map { it.name }?.sorted(), request, definitions.size,
            population.eligible.size.takeIf { population.commander != null }, input.size,
            CompositionStatus.entries.associateWith { status -> cards.count { it.status == status } },
            CompositionScope.entries.associateWith { status -> cards.count { it.scope == status } },
            listOf(
                "Population consists of integrated native physical roots and approved application extensions. Source-only cards are outside coverage.",
                "Printed types use native physical-front characteristics for supported layouts. Printed power uses fixed base power on single-face definitions.",
                "Objective decisions are structural. Their prerequisites still apply independently.",
                "A missing pathway is unexamined. Exclusion requires a supported positive match.",
                "Unique Oracle IDs are native catalog associations. Original source qualification is available separately."
            ), formatEligibleBeforeBasicLandExclusion = population.legal.size.takeIf { population.commander == null }), cards)
    }

    fun card(index: Int): ComposedCardDetail? {
        val finding = report.cards.getOrNull(index) ?: return null
        val card = definitions[index]
        val extractions = mutableMapOf<FocusedExtraction, PathwayExtractor>()
        val details = if (finding.scope != CompositionScope.ELIGIBLE) emptyList() else focused.map { focus ->
            val settings = focusedExtraction(focus.family.id)
            val input = listOf(card)
            val extraction = extractions.getOrPut(settings) {
                val compatible = focused.filter { focusedExtraction(it.family.id) == settings }
                settings.extract(input,
                    inspectKeywordRecipients = compatible.any { it.family == FocusedObjective.KEYWORDS },
                    inspectCharacteristicStates = compatible.any { it.family == FocusedObjective.CREATURE_STATE },
                    inspectManaProduction = compatible.any { it.family == FocusedObjective.MANA },
                    inspectPlayerEvents = compatible.any { (it.configuration as? FocusedConfiguration.PlayerEvent)?.event?.opponent == false },
                    inspectOpponentEvents = compatible.any { (it.configuration as? FocusedConfiguration.PlayerEvent)?.event?.opponent == true })
            }
            val report = evaluateFocused(catalog, population, input, focus.family.id, scopedEvidence = true, extracted = extraction,
                configuration = focus.configuration)
            check(report.results.map { it.reference() } == finding.components[focus.index].paths)
            ComposedFocusedDetail(focus.index, focus.family, report.results, report.actions, report.facts, report.structuralSupport,
                report.unsupported, report.eventOutcomes, report.selfReturns, report.conditionalArrivals,
                report.stateDependencies, report.limitations, focus.configuration, focus.key.takeIf { focus.configuration != null })
        }
        val provenance = catalog.provenance(card.name)
        val source = if (provenance.origin == "UPSTREAM_ARGENTUM") DefinitionSources.paths[card.name]?.let {
            "$ARGENTUM_REPOSITORY_URL/blob/$ARGENTUM_SHA/$it"
        } ?: provenance.source else provenance.source
        return ComposedCardDetail(finding, population.byName.getValue(card.name), card.typeLine.toString(),
            card.oracleText, source, catalog.translationAssurance(card.name), details)
    }
}
