package dev.mtg.assistant

import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.explain
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class SubjectConstraintsTest : FunSpec({
    val catalog by lazy { Catalog() }
    val population by lazy { discoveryPopulation(catalog, "Kenrith, the Returned King") }
    val names = setOf("Bitter Reunion", "Goblin Chieftain", "Giant Growth", "Steel Overseer",
        "Sandstorm Salvager", "Kaya, Geist Hunter", "Abzan Ascendancy", "Travel Preparations",
        "Hardened Scales", "Doubling Season", "Animating Faerie", "Katsumasa, the Animator", "Necrogen Censer")
    val cohort by lazy { population.eligible.filter { it.name in names } }
    val extracted by lazy { FocusedExtraction.COUNTERS.extract(cohort, inspectKeywordRecipients = true) }
    fun report(configuration: FocusedConfiguration) = evaluateFocused(catalog, population, cohort, configuration.family.id,
        scopedEvidence = true, extracted = extracted, configuration = configuration)
    fun matches(configuration: FocusedConfiguration) = report(configuration).results.filter { it.verdict == Verdict.MATCH }
    val artifact = SubjectConstraints(artifact = ArtifactConstraint.ARTIFACT)
    val tokens = SubjectConstraints(token = TokenConstraint.TOKEN)
    val nontokens = SubjectConstraints(token = TokenConstraint.NONTOKEN)
    val nonartifact = SubjectConstraints(artifact = ArtifactConstraint.NONARTIFACT)
    val growth = FocusedConfiguration.Counters(PlacementCounter.PLUS_ONE_PLUS_ONE, PlacementRecipient.CREATURE)

    test("schema 1 preserves unrestricted identities and rejects duplicate components") {
        val omitted = """{"type":"counters","counter":"PLUS_ONE_PLUS_ONE","recipient":"CREATURE"}"""
        val explicit = """{"type":"counters","counter":"PLUS_ONE_PLUS_ONE","recipient":"CREATURE","subject":{"artifact":"ANY","token":"ANY"}}"""
        val first = reportJson.decodeFromString<FocusedConfiguration>(omitted)
        val second = reportJson.decodeFromString<FocusedConfiguration>(explicit)
        first shouldBe second
        first.key shouldBe COUNTER_OBJECTIVE
        reportJson.encodeToString<FocusedConfiguration>(second) shouldBe omitted
        val filtered = growth.copy(subject = tokens)
        val terms = listOf(CompositionTerm(CompositionRole.INCLUDE, CompositionComponent.Configured(first)),
            CompositionTerm(CompositionRole.REQUIRE, CompositionComponent.Configured(filtered)))
        val request = CompositionRequest("Kenrith, the Returned King", terms)
        request.validate()
        reportJson.decodeFromString<CompositionRequest>(reportJson.encodeToString(request)) shouldBe request
        shouldThrow<IllegalArgumentException> {
            request.copy(terms = terms.take(1) + terms.last().copy(component = CompositionComponent.Configured(second))).validate()
        }
        val artifactCounter = growth.copy(recipient = PlacementRecipient.ARTIFACT)
        artifactCounter.key shouldBe artifactCounter.copy(subject = artifact).key
        shouldThrow<IllegalArgumentException> { artifactCounter.copy(subject = nonartifact) }
    }

    test("a single native recipient satisfies the requested properties through each objective") {
        cohort.map { it.name }.toSet() shouldBe names
        val haste = FocusedConfiguration.Keywords(capability = Keyword.HASTE)
        val temporaryToughness = FocusedConfiguration.Characteristics(characteristic = Characteristic.TOUGHNESS,
            duration = ModificationDuration.END_OF_TURN)
        val hasteCards = matches(haste.copy(subject = artifact)).map { it.card }.toSet()
        hasteCards.containsAll(setOf("Bitter Reunion", "Goblin Chieftain")) shouldBe true
        matches(temporaryToughness.copy(subject = artifact)).map { it.card }.toSet() shouldBe setOf("Giant Growth")
        val tokenPlacements = matches(growth.copy(subject = tokens))
        tokenPlacements.any { it.card == "Kaya, Geist Hunter" } shouldBe true
        tokenPlacements.any { it.card == "Sandstorm Salvager" } shouldBe true
        tokenPlacements.any { it.card == "Hardened Scales" && it.branch == Contribution.COUNTER_MODIFICATION } shouldBe true
        matches(growth.copy(subject = nontokens)).none { it.card in setOf("Kaya, Geist Hunter", "Sandstorm Salvager") } shouldBe true
        matches(growth.copy(subject = nonartifact)).none { it.card == "Steel Overseer" } shouldBe true
        matches(growth.copy(subject = artifact.copy(token = TokenConstraint.TOKEN))).any { it.card == "Steel Overseer" } shouldBe true
        val chargeToken = FocusedConfiguration.Counters(PlacementCounter.CHARGE, PlacementRecipient.ARTIFACT, tokens)
        matches(chargeToken).none { it.card == "Necrogen Censer" } shouldBe true
        matches(chargeToken).any { it.card == "Doubling Season" && it.branch == Contribution.COUNTER_MODIFICATION } shouldBe true
        val kaya = tokenPlacements.single { it.card == "Kaya, Geist Hunter" }
        explain(kaya, configuration = growth.copy(subject = tokens)).requirements.joinToString() shouldContain
            "Requested recipient restriction: creature tokens."
        for ((broad, restricted) in listOf(haste to haste.copy(subject = artifact),
            temporaryToughness to temporaryToughness.copy(subject = artifact), growth to growth.copy(subject = tokens))) {
            fun keys(configuration: FocusedConfiguration) = matches(configuration).map { it.actionId to it.abilityPath }.toSet()
            keys(broad).containsAll(keys(restricted)) shouldBe true
        }
    }

    test("combined constraints cannot borrow an incompatible alternative or a token for the source") {
        val matcher = catalog.creatureRecipients
        val scope = ObjectScope(GameObjectFilter(anyOf = listOf(
            GameObjectFilter.Creature.copy(controllerPredicate = ControllerPredicate.ControlledByOpponent),
            GameObjectFilter.Artifact.copy(cardPredicates = listOf(CardPredicate.IsArtifact, CardPredicate.IsNoncreature),
                controllerPredicate = ControllerPredicate.ControlledByYou))))
        matcher.evaluate(scope, Controller.YOU, constraints = artifact) shouldBe Verdict.NO_MATCH
        val own = ObjectScope(actor = "YOU", printedSelfCreature = true)
        matcher.evaluate(own, Controller.YOU, setOf(CardType.CREATURE), sourceBound = true, constraints = artifact) shouldBe Verdict.NO_MATCH
        matcher.evaluate(own, Controller.YOU, setOf(CardType.CREATURE), sourceBound = true, constraints = tokens) shouldBe Verdict.UNKNOWN
        matcher.evaluate(own, Controller.YOU, setOf(CardType.CREATURE), sourceBound = true, constraints = nontokens) shouldBe Verdict.MATCH
        val projected = report(FocusedConfiguration.Characteristics(subject = artifact)).results.single {
            it.card == "Animating Faerie" && it.operation == "PLACE_COUNTERS"
        }
        projected.verdict shouldBe Verdict.UNKNOWN
    }
})
