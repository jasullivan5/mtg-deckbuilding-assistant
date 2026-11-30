package dev.mtg.assistant.discovery

import com.wingedsheep.mtg.sets.tokens.PredefinedTokens
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.ManaCost
import com.wingedsheep.sdk.core.ManaSymbol
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.scripting.AbilityCost
import com.wingedsheep.sdk.scripting.ActivatedAbility
import com.wingedsheep.sdk.scripting.AdditionalCost
import com.wingedsheep.sdk.scripting.costs.CostAtom
import dev.mtg.assistant.Catalog
import kotlinx.serialization.Serializable
import java.nio.file.Files
import java.nio.file.Path

internal val treasureDefinition get() = PredefinedTokens.Treasure
internal val treasureAbility get() = treasureDefinition.script.activatedAbilities.single()

@Serializable data class TreasureProduction(val fact: MechanicalFact, val outcomes: List<EventOutcome>, val verdict: Verdict)

@Serializable data class ManaRequirement(
    val card: String, val path: String, val cost: ManaCost,
    val additionalCosts: List<AdditionalCost> = emptyList(), val activation: ActivatedAbility? = null
) {
    fun contribution(color: Color?): Verdict {
        if (cost.symbols.any { it !is ManaSymbol.Colored && it !is ManaSymbol.Generic && it != ManaSymbol.Colorless })
            return Verdict.UNKNOWN
        val eligible = cost.symbols.any {
            it is ManaSymbol.Generic && it.cmc > 0 || it is ManaSymbol.Colored && (color == null || it.color == color)
        }
        return if (eligible) Verdict.MATCH else Verdict.NO_MATCH
    }
}

internal fun treasureProduction(walk: PathwayExtractor): List<TreasureProduction> {
    val outcomes = walk.eventOutcomes.filter { it.factId != null }.groupBy { it.factId }
    return walk.facts.mapNotNull { fact ->
        if (fact.kind != FactKind.CREATE_TOKEN ||
            fact.tokenCreation?.templateReference != "PredefinedTokens:${treasureDefinition.name}") return@mapNotNull null
        val support = all(listOf(fact.confidence, fact.tokenCreation.positiveQuantity,
            if (fact.destinationController == "YOU" && fact.unresolved.isEmpty()) Verdict.MATCH else Verdict.UNKNOWN))
        TreasureProduction(fact, outcomes[fact.id].orEmpty(), support)
    }
}

internal fun manaRequirements(card: CardDefinition): List<ManaRequirement> = buildList {
    if (!card.typeLine.isLand && !card.manaCost.isEmpty())
        add(ManaRequirement(card.name, "manaCost", card.manaCost, card.script.additionalCosts))
    card.script.activatedAbilities.forEachIndexed { index, ability ->
        val atom = (ability.cost as? AbilityCost.Atom)?.atom as? CostAtom.Mana
        if (atom != null)
            add(ManaRequirement(card.name, "script.activatedAbilities[$index].cost.atom", atom.cost, activation = ability))
    }
}

@Serializable data class ResourceCompatibility(val productionFactId: String, val requirementPath: String, val verdict: Verdict)
@Serializable data class ResourceChainReport(
    val application: String, val engine: String, val producer: String, val consumer: String,
    val resource: String, val resourceAbilityPath: String, val ability: ActivatedAbility, val consideredColor: Color?,
    val structural: Verdict,
    val productions: List<TreasureProduction>, val requirements: List<ManaRequirement>,
    val consumerActions: List<ActionEvidence>,
    val relationships: List<ResourceCompatibility>, val retainedObservationApplication: String? = null,
    val retainedObservations: List<ResourceManaTrace> = emptyList(),
    val prerequisites: List<String> = listOf("The producing instruction resolves and creates the resource under the payer's control",
        "The exact Treasure is available for its native tap-and-sacrifice activation",
        "The chosen mana survives until payment; every other payment requirement must also be met")
)

fun resourceChain(catalog: Catalog, revision: String, producer: String, consumer: String, color: Color? = null,
    receipt: ResourceManaReceipt? = null): ResourceChainReport {
    val source = requireNotNull(catalog.card(producer)) { "Unknown producer $producer" }
    val sink = requireNotNull(catalog.card(consumer)) { "Unknown consumer $consumer" }
    require(source.name != sink.name) { "Select distinct card definitions" }
    require(receipt == null || receipt.engine == ARGENTUM_SHA) { "Resource receipt uses a different engine revision" }
    val productions = treasureProduction(PathwayExtractor().extract(listOf(source)))
    val requirements = manaRequirements(sink)
    val consumerPaths = requirements.map { if (it.activation == null) "script.spell" else it.path.removeSuffix(".cost.atom") }.toSet()
    val actions = PathwayExtractor().extract(listOf(sink)).actions.filter { it.face == "front" && it.path in consumerPaths }
    val links = productions.flatMap { p -> requirements.map { c ->
        ResourceCompatibility(p.fact.id, c.path, all(listOf(p.verdict, c.contribution(color))))
    } }
    val ids = productions.map { it.fact.id }.toSet()
    val traces = receipt?.traces.orEmpty().filter { trace ->
        trace.payment.requirement in requirements && trace.resources.any {
            it.creation.productionFactId in ids && (color == null || it.production?.color == color)
        }
    }
    return ResourceChainReport(revision, ARGENTUM_SHA, source.name, sink.name, treasureDefinition.name,
        "PredefinedTokens.Treasure.script.activatedAbilities[0]", treasureAbility, color,
        if (links.isEmpty()) Verdict.UNKNOWN else any(links.map { it.verdict }), productions, requirements, actions, links,
        receipt?.application?.takeIf { traces.isNotEmpty() }, traces)
}

internal fun resourceChainCommand(options: Map<String, String>, catalog: Catalog, revision: String): ResourceChainReport {
    require(options.keys.all { it in setOf("--producer", "--consumer", "--color", "--observations", "--output") })
    val receipt = options["--observations"]?.let { reportJson.decodeFromString<ResourceManaReceipt>(Files.readString(Path.of(it))) }
    return resourceChain(catalog, revision, requireNotNull(options["--producer"]), requireNotNull(options["--consumer"]),
        options["--color"]?.let { Color.valueOf(it.uppercase()) }, receipt)
}

@Serializable data class ResourceCensus(
    val application: String, val engine: String, val physicalCards: Int, val producerCards: Int,
    val producerActions: Int, val productionOperations: Int, val supportedProduction: Int,
    val triggeredOutcomeLinks: Int, val resourceManaAbilities: Int, val paymentCards: Int,
    val spellCosts: Map<Verdict, Int>, val standaloneActivationCosts: Map<Verdict, Int>
)

fun resourceCensus(catalog: Catalog, revision: String): ResourceCensus {
    val cards = physicalCards(catalog.cards)
    val walk = PathwayExtractor()
    val productions = cards.flatMap { treasureProduction(walk.extract(listOf(it))) }
    val payment = cards.flatMap(::manaRequirements)
    val (spells, activations) = payment.partition { it.activation == null }
    fun breakdown(costs: List<ManaRequirement>) = costs.groupingBy { it.contribution(null) }.eachCount().toSortedMap()
    return ResourceCensus(revision, ARGENTUM_SHA, cards.size, productions.map { it.fact.card }.distinct().size,
        productions.map { it.fact.actionId }.distinct().size, productions.size,
        productions.count { it.verdict == Verdict.MATCH }, productions.sumOf { it.outcomes.size },
        treasureDefinition.script.activatedAbilities.count { it.isManaAbility }, payment.map { it.card }.distinct().size,
        breakdown(spells), breakdown(activations))
}
