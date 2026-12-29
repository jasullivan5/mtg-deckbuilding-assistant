package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Supertype
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.model.CommanderEligibility
import com.wingedsheep.sdk.tooling.CardValidator
import com.wingedsheep.sdk.tooling.LintSeverity
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.extensions.DefinitionReview
import dev.mtg.assistant.extensions.Provenance
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable enum class DefinitionAvailability { UPSTREAM_NATIVE, APPLICATION_EXTENSION, MISSING_FROM_PINNED_CATALOG }
@Serializable enum class CommanderBlocker { INVALID_REQUEST, MISSING_DEFINITION, NOT_PHYSICAL_FRONT, LEGALITY_UNRESOLVED, NOT_COMMANDER_LEGAL, IDENTITY_UNRESOLVED, INELIGIBLE_COMMANDER, UNSUPPORTED_CONSTRUCTION, INVALID_NATIVE_DEFINITION }
@Serializable enum class MechanicalReviewStatus { NOT_INDEPENDENTLY_VERIFIED, ENGINE_SCENARIOS_RECORDED, KNOWN_INCOMPLETE }
@Serializable data class CommanderProblem(val code: CommanderBlocker, val reason: String, val nextAction: String)
@Serializable data class CommanderInspection(
    val requestedName: String, val definitionName: String?, val availability: DefinitionAvailability,
    val provenance: Provenance?, val formatLegality: Verdict?, val authoritativeIdentity: Boolean,
    val colorIdentity: List<String>, val nativeCommanderEligible: Boolean?, val physicalFront: Boolean,
    val blockers: List<CommanderProblem>, val mechanicalReview: MechanicalReviewStatus,
    val nativeValidationErrors: List<String>, val scenarioReferences: List<String>, val knownLimitations: List<String>,
    val constructionScope: String = "Single fixed-identity commander; pairs and chosen-color construction unsupported",
    val mechanicalCaveat: String = "Selection eligibility and structural validation do not certify complete rules correctness; scenarios verify only their recorded cases",
    val selectable: Boolean = blockers.isEmpty(),
    val effectiveMetadata: dev.mtg.assistant.eligibility.EffectiveEligibility? = null,
    val nativeValidationWarnings: List<String> = emptyList(),
    val translationAssurance: dev.mtg.assistant.extensions.TranslationAssurance? = null,
    val argentumCommit: String = ARGENTUM_SHA
)

/** Keep the existing discovery policy when the native SDK adds new default commander forms. */
internal fun unresolvedSpecialCommanderForm(card: CardDefinition): Boolean {
    val type = card.typeLine
    val special = type.subtypes.filter { it.value in setOf("Vehicle", "Spacecraft") }
    return !type.isCreature && Supertype.LEGENDARY in type.supertypes && special.isNotEmpty() &&
        !CommanderEligibility.isLegalCommander(card.copy(typeLine = type.copy(subtypes = type.subtypes - special.toSet())))
}

private fun hasUnsupportedCommanderConstruction(card: CardDefinition): Boolean {
    val chosen = card.oracleText.contains("before the game begins", true) && card.oracleText.contains("color", true)
    return chosen || CommanderEligibility.isBackground(card) || unresolvedSpecialCommanderForm(card)
}

internal fun isIntegratedCommanderCandidate(card: CardDefinition): Boolean =
    CommanderEligibility.isLegalCommander(card) || hasUnsupportedCommanderConstruction(card)

/** Pure inspection also accepts isolated SDK fixtures; no card-name exceptions or Oracle effect parser. */
fun inspectCommanderDefinition(name: String, card: CardDefinition?, provenance: Provenance? = null,
    physicalFront: Boolean = true, review: DefinitionReview = DefinitionReview(),
    metadata: dev.mtg.assistant.eligibility.EffectiveEligibility? = null,
    assurance: dev.mtg.assistant.extensions.TranslationAssurance? = null): CommanderInspection {
    val problems=mutableListOf<CommanderProblem>()
    fun block(code: CommanderBlocker, reason: String, action: String) { problems += CommanderProblem(code,reason,action) }
    if(name.isBlank()) block(CommanderBlocker.INVALID_REQUEST,"A single exact commander name is required; pairs are unsupported","Supply one physical card's exact front name")
    if(card==null) {
        block(CommanderBlocker.MISSING_DEFINITION,"No exact native definition for '$name' in the pinned catalog; this does not establish whether the Magic card exists","Check exact spelling/case, then verify authoritative sources and author a reviewed native extension if absent")
        return CommanderInspection(name,null,DefinitionAvailability.MISSING_FROM_PINNED_CATALOG,null,null,false,emptyList(),null,false,problems,MechanicalReviewStatus.NOT_INDEPENDENTLY_VERIFIED,emptyList(),emptyList(),emptyList())
    }
    val effective=metadata ?: dev.mtg.assistant.eligibility.nativeEligibility(card)
    val legal=effective.commanderLegality
    val eligible=CommanderEligibility.isLegalCommander(card)
    if(!physicalFront) block(CommanderBlocker.NOT_PHYSICAL_FRONT,"Select the physical card's front name; back/flip/meld aliases cannot be commanders here","Inspect and select its physical front card")
    if(legal==Verdict.UNKNOWN) block(CommanderBlocker.LEGALITY_UNRESOLVED,"Commander legality metadata is unresolved","Verify current format legality before supplying metadata")
    if(legal==Verdict.NO_MATCH) block(CommanderBlocker.NOT_COMMANDER_LEGAL,"The definition's verified formats do not include Commander","Check current authoritative legality; do not infer legality from card type")
    if(!effective.authoritativeIdentity) block(CommanderBlocker.IDENTITY_UNRESOLVED,"Commander has no authoritative full identity override","Verify full identity including all faces; heuristic colors are insufficient")
    if(hasUnsupportedCommanderConstruction(card))
        block(CommanderBlocker.UNSUPPORTED_CONSTRUCTION,"Commander construction requires unsupported chosen colors, pairing, or a special commander form","Use a supported single fixed-identity commander; do not approximate construction rules")
    else if(!eligible) block(CommanderBlocker.INELIGIBLE_COMMANDER,"Not a supported commander: native eligibility rejects this card","Choose a legendary creature or a native explicit commander override")
    val findings=CardValidator.validate(card)
    val errors=findings.filter { it.severity == LintSeverity.ERROR }.map { it.toString() }
    val warnings=findings.filter { it.severity == LintSeverity.WARNING }.map { it.toString() }
    if(errors.isNotEmpty()) block(CommanderBlocker.INVALID_NATIVE_DEFINITION,"Native structural validation failed","Repair and test the application extension or report the upstream limitation")
    val mechanical=when {
        errors.isNotEmpty() || review.knownLimitations.isNotEmpty() -> MechanicalReviewStatus.KNOWN_INCOMPLETE
        review.scenarioReferences.isNotEmpty() -> MechanicalReviewStatus.ENGINE_SCENARIOS_RECORDED
        else -> MechanicalReviewStatus.NOT_INDEPENDENTLY_VERIFIED
    }
    return CommanderInspection(name,card.name,if(provenance?.origin=="APPLICATION_EXTENSION") DefinitionAvailability.APPLICATION_EXTENSION else DefinitionAvailability.UPSTREAM_NATIVE,
        provenance,legal,effective.authoritativeIdentity,(if(effective.authoritativeIdentity) effective.colors + identityRestrictions(card) else fullIdentity(card)).map { it.name }.sorted(),eligible,physicalFront,problems,mechanical,errors,review.scenarioReferences,review.knownLimitations,effectiveMetadata=effective.takeIf { it.corrections.isNotEmpty() },nativeValidationWarnings=warnings,translationAssurance=assurance)
}

fun inspectCommander(catalog: Catalog, name: String): CommanderInspection {
    val card=catalog.card(name)
    if (card == null) return inspectCommanderDefinition(name, null)
    val physicalFront = physicalCards(catalog.cards).any { it.name == card.name }
    return inspectCatalogCommander(catalog, name, card, physicalFront)
}

internal fun inspectCatalogCommander(catalog: Catalog, name: String, card: CardDefinition, physicalFront: Boolean): CommanderInspection =
    inspectCommanderDefinition(name, card, catalog.provenance(card.name), physicalFront, catalog.definitionReview(name),
        if (physicalFront) catalog.eligibility.resolve(card) else null, catalog.translationAssurance(name))

fun commanderCommand(args: List<String>, catalog: Catalog, out: (String)->Unit) {
    require(args.firstOrNull()=="inspect") { "Usage: commander inspect <exact name> [--json]" }
    val values=args.drop(1)
    val json=values.lastOrNull()=="--json"
    val names=if(json) values.dropLast(1) else values
    require(names.isNotEmpty() && names.none { it.startsWith("--") }) { "Usage: commander inspect <exact name> [--json]" }
    val report=inspectCommander(catalog,names.joinToString(" "))
    if(json) out(reportJson.encodeToString(report)) else out(buildString {
        appendLine("Commander: ${report.requestedName}")
        appendLine("Engine build: ${report.argentumCommit}")
        appendLine("Availability: ${report.availability}; selectable: ${report.selectable}")
        appendLine("Provenance: ${report.provenance ?: "No native definition"}")
        appendLine("Commander legality: ${report.formatLegality}; authoritative identity: ${report.authoritativeIdentity}; colors: ${report.colorIdentity}")
        appendLine("Native commander eligibility: ${report.nativeCommanderEligible}; physical front: ${report.physicalFront}")
        report.effectiveMetadata?.let { appendLine("Reviewed eligibility corrections: ${it.corrections.map { c -> c.record.id to c.state }}; original identity: ${it.originalIdentity}; original format: ${it.originalCommanderLegality}") }
        report.blockers.forEach { appendLine("${it.code}: ${it.reason}. Next: ${it.nextAction}") }
        report.translationAssurance?.let { appendLine("Translation assurance: ${it.qualification}; ${it.reasons}") }
        appendLine("Mechanical review: ${report.mechanicalReview}")
        report.nativeValidationWarnings.forEach { appendLine("Native warning: $it") }
        report.nativeValidationErrors.forEach { appendLine("Native validation: $it") }
        report.knownLimitations.forEach { appendLine("Known limitation: $it") }
        report.scenarioReferences.forEach { appendLine("Recorded scenarios: $it") }
        appendLine(report.constructionScope)
        appendLine(report.mechanicalCaveat)
    }.trimEnd())
}
