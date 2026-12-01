package dev.mtg.assistant

import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import dev.mtg.assistant.discovery.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.jsonObject

class FocusedConfigurationTest : FunSpec({
    val catalog by lazy { Catalog() }
    val commander = "Kenrith, the Returned King"
    val population by lazy { discoveryPopulation(catalog, commander) }
    val frozen by lazy {
        requireNotNull(javaClass.getResourceAsStream("/regression/configured-objective-sources.json")).bufferedReader().use {
            val evidence = reportJson.parseToJsonElement(it.readText()).jsonObject
            evidence.getValue("cases").jsonObject.keys + evidence.getValue("supplementalCases").jsonObject.keys
        }
    }
    val cohort by lazy { population.eligible.filter { it.name in frozen } }
    val tokens by lazy { FocusedExtraction.STANDARD.extract(cohort) }
    val counters by lazy { FocusedExtraction.COUNTERS.extract(cohort) }
    fun token(type: CreatedTokenType = CreatedTokenType.ANY, subtype: CreatedTokenSubtype = CreatedTokenSubtype.ANY) =
        FocusedConfiguration.Tokens(type, subtype)
    fun counter(type: PlacementCounter, recipient: PlacementRecipient) = FocusedConfiguration.Counters(type, recipient)
    fun rows(configuration: FocusedConfiguration) = evaluateFocused(catalog, population, cohort, configuration.family.id,
        scopedEvidence = true, extracted = if (configuration is FocusedConfiguration.Tokens) tokens else counters,
        configuration = configuration).results
    fun term(configuration: FocusedConfiguration, role: CompositionRole = CompositionRole.INCLUDE) =
        CompositionTerm(role, CompositionComponent.Configured(configuration))

    test("configured expressions round trip and canonical aliases reject duplicates") {
        val creature = token(CreatedTokenType.CREATURE)
        val treasure = token(subtype = CreatedTokenSubtype.TREASURE)
        val expression = CompositionRequest(commander, listOf(term(treasure), term(creature, CompositionRole.REQUIRE)))
        expression.validate()
        val wire = reportJson.encodeToString(expression)
        reportJson.decodeFromString<CompositionRequest>(wire) shouldBe expression
        shouldThrow<IllegalArgumentException> { expression.copy(terms = listOf(term(treasure), term(treasure))).validate() }
        shouldThrow<IllegalArgumentException> { expression.copy(terms = listOf(term(creature),
            CompositionTerm(CompositionRole.REQUIRE, CompositionComponent.Focused(FocusedObjective.TOKENS)))).validate() }
        shouldThrow<IllegalArgumentException> { expression.copy(terms = listOf(
            term(counter(PlacementCounter.PLUS_ONE_PLUS_ONE, PlacementRecipient.CREATURE)),
            CompositionTerm(CompositionRole.EXCLUDE, CompositionComponent.Focused(FocusedObjective.COUNTERS)))).validate() }
        shouldThrow<IllegalArgumentException> {
            reportJson.decodeFromString<CompositionRequest>(wire.replace("TREASURE", "FOOD"))
        }
    }

    test("real token effects evaluate their templates, controller and guarded branches") {
        fun verdicts(configuration: FocusedConfiguration.Tokens, name: String) =
            rows(configuration).filter { it.card == name }.map { it.verdict }
        val artifact = token(CreatedTokenType.ARTIFACT)
        val zombie = token(CreatedTokenType.CREATURE, CreatedTokenSubtype.ZOMBIE)
        verdicts(zombie, "Doomed Dissenter") shouldBe listOf(Verdict.MATCH)
        verdicts(zombie, "Doomed Traveler") shouldBe listOf(Verdict.NO_MATCH)
        verdicts(artifact, "Sram's Expertise") shouldBe listOf(Verdict.MATCH)
        verdicts(token(CreatedTokenType.CREATURE), "Sram's Expertise") shouldBe listOf(Verdict.MATCH)
        verdicts(token(subtype = CreatedTokenSubtype.TREASURE), "Pitiless Plunderer") shouldBe listOf(Verdict.MATCH)
        verdicts(artifact, "Solemn Simulacrum") shouldBe emptyList()
        val opponentToken = rows(token()).single { it.card == "Hunted Horror" }
        opponentToken.verdict shouldBe Verdict.NO_MATCH
        dev.mtg.assistant.explorer.explain(opponentToken, configuration = token()).summary shouldBe
            "This ability creates tokens. The configured properties must hold for the same token entering under your control."
        verdicts(artifact, "Scute Swarm") shouldBe listOf(Verdict.UNKNOWN, Verdict.NO_MATCH)
    }

    test("two Magma Opus paths do not supply Treasure and Creature to the same subject") {
        val treasure = rows(token(subtype = CreatedTokenSubtype.TREASURE)).single { it.card == "Magma Opus" && it.verdict == Verdict.MATCH }
        val creature = rows(token(CreatedTokenType.CREATURE)).single { it.card == "Magma Opus" && it.verdict == Verdict.MATCH }
        (treasure.actionId != creature.actionId) shouldBe true
        treasure.createdTokenSubject?.types shouldBe setOf(CardType.ARTIFACT)
        rows(token(CreatedTokenType.CREATURE, CreatedTokenSubtype.TREASURE)).filter { it.card == "Magma Opus" }
            .map { it.verdict } shouldBe listOf(Verdict.NO_MATCH, Verdict.NO_MATCH)
    }

    test("counter evidence separates entry, direct effects, modifiers and player recipients") {
        val charge = rows(counter(PlacementCounter.CHARGE, PlacementRecipient.ARTIFACT))
        val cornucopia = charge.single { it.card == "Astral Cornucopia" }
        cornucopia.verdict shouldBe Verdict.UNKNOWN
        cornucopia.counterPlacement?.timing shouldBe PlacementTiming.ENTRY
        val censer = charge.single { it.card == "Necrogen Censer" }
        censer.verdict shouldBe Verdict.MATCH
        censer.counterPlacement?.timing shouldBe PlacementTiming.ENTRY
        censer.counterPlacement?.amount shouldBe com.wingedsheep.sdk.scripting.values.DynamicAmount.Fixed(2)
        val doubling = charge.single { it.card == "Doubling Season" }
        doubling.verdict shouldBe Verdict.MATCH
        doubling.counterModifier?.effectsOnly shouldBe true
        doubling.counterModifier?.transformation shouldBe CounterTransformation.Multiplicative(2)
        charge.filter { it.card == "Winding Constrictor" }.map { it.verdict } shouldBe listOf(Verdict.MATCH, Verdict.NO_MATCH)
        charge.single { it.card == "Hardened Scales" }.verdict shouldBe Verdict.NO_MATCH
        charge.single { it.card == "Travel Preparations" }.verdict shouldBe Verdict.NO_MATCH
        val ozolith = rows(counter(PlacementCounter.PLUS_ONE_PLUS_ONE, PlacementRecipient.ARTIFACT))
            .filter { it.card == "Ozolith, the Shattered Spire" && it.verdict == Verdict.MATCH }
        ozolith.map { it.branch } shouldBe listOf(Contribution.COUNTER_PLACEMENT, Contribution.COUNTER_MODIFICATION)
    }

    test("artifact recipient requires a single compatible branch and respects its controller") {
        val filter = GameObjectFilter.Any.copy(anyOf = listOf(
            GameObjectFilter.Artifact.copy(controllerPredicate = ControllerPredicate.ControlledByOpponent),
            GameObjectFilter.Any.copy(cardPredicates = listOf(CardPredicate.IsNonartifact),
                controllerPredicate = ControllerPredicate.ControlledByYou)
        ))
        ObjectScope(filter).artifactCompatibility(Controller.YOU) shouldBe Verdict.NO_MATCH
        ObjectScope(filter).artifactCompatibility(Controller.OPPONENT) shouldBe Verdict.MATCH
        val contradiction = GameObjectFilter.Any.copy(cardPredicates = listOf(CardPredicate.IsCreature, CardPredicate.IsNoncreature))
        ObjectScope(contradiction).artifactCompatibility(Controller.YOU) shouldBe Verdict.NO_MATCH
        ObjectScope(GameObjectFilter.Creature).artifactCompatibility(Controller.YOU) shouldBe Verdict.MATCH
        ObjectScope(GameObjectFilter.Creature).artifactCompatibility(Controller.YOU, setOf(CardType.CREATURE)) shouldBe Verdict.NO_MATCH
        ObjectScope(GameObjectFilter.Creature, unresolved = "unknown binding").artifactCompatibility(Controller.YOU) shouldBe Verdict.UNKNOWN
    }

    test("configured equivalents retain exact original rows and catalog scope") {
        for ((configuration, extraction) in listOf(token(CreatedTokenType.CREATURE) to tokens,
            counter(PlacementCounter.PLUS_ONE_PLUS_ONE, PlacementRecipient.CREATURE) to counters)) {
            val legacy = evaluateFocused(catalog, population, cohort, configuration.family.id, scopedEvidence = true, extracted = extraction)
            rows(configuration) shouldBe legacy.results
        }
        (population.eligible.any { it.name == "Walking Ballista" }) shouldBe false
    }
})
