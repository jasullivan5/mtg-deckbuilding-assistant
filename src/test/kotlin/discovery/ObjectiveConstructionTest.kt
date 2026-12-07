package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Keyword
import dev.mtg.assistant.Catalog
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val KENRITH = "Kenrith, the Returned King"
private val controlCards = setOf(
    "Rampaging Baloths", "Raise the Alarm", "Hunted Horror", "Reanimate", "Bloodghast", "Craw Wurm",
    "Flamewake Phoenix", "Garruk's Uprising", "Garruk's Packleader", "Giant Growth", "Castle Embereth",
    "Might of the Masses", "Steel Overseer", "Hardened Scales", "Travel Preparations", "Levitation",
    "Winged Sliver", "Goblin Chieftain", "Bitter Reunion", "Quick Draw"
)

class ObjectiveConstructionTest : FunSpec({
    val catalog by lazy { Catalog() }
    val population by lazy { discoveryPopulation(catalog, KENRITH) }
    val cohort by lazy { population.eligible.filter { it.name in controlCards } }
    val extracted by lazy { FocusedExtraction.COUNTERS.extract(cohort,
        inspectKeywordRecipients = true, inspectCharacteristicStates = true) }
    val routes by lazy { ConstructionRoutes(catalog).extract(extracted) }
    fun findings(question: String, card: String) =
        constructionQuestions.single { it.key == question }.evaluate(routes.filter { it.path.card == card })
    fun verdict(question: String, card: String) =
        findings(question, card).takeIf { it.isNotEmpty() }?.let { any(it.map { row -> row.verdict }) }

    test("an existing event predicate combines with a fixed token-template threshold") {
        cohort.map { it.name }.toSet() shouldBe controlCards
        verdict("creature-tokens", "Raise the Alarm") shouldBe Verdict.MATCH
        verdict("create-base-power-4-tokens", "Rampaging Baloths") shouldBe Verdict.MATCH
        verdict("create-base-power-4-tokens", "Raise the Alarm") shouldBe Verdict.NO_MATCH
        verdict("create-base-power-4-tokens", "Hunted Horror") shouldBe Verdict.NO_MATCH
        verdict("create-base-power-4-tokens", "Craw Wurm") shouldBe null
    }

    test("artifact compatibility is reused for keyword and stat changes") {
        verdict("haste-for-artifact-creatures", "Bitter Reunion") shouldBe Verdict.MATCH
        verdict("haste-for-artifact-creatures", "Goblin Chieftain") shouldBe Verdict.MATCH
        verdict("haste-for-artifact-creatures", "Levitation") shouldBe Verdict.NO_MATCH
        verdict("grant-flying", "Winged Sliver") shouldBe Verdict.MATCH
        verdict("temporary-artifact-toughness", "Giant Growth") shouldBe Verdict.MATCH
        verdict("temporary-artifact-toughness", "Castle Embereth") shouldBe Verdict.NO_MATCH
        verdict("temporary-artifact-toughness", "Goblin Chieftain") shouldBe Verdict.NO_MATCH
        val unresolved = findings("grant-flying", "Quick Draw")
            .first { it.route.keyword?.nativeKeyword == Keyword.FIRST_STRIKE.name && it.route.keyword.change == KeywordChange.REMOVE }
        unresolved.decisions.single { it.stage == "recipient" }.verdict shouldBe Verdict.UNKNOWN
        unresolved.verdict shouldBe Verdict.NO_MATCH
    }

    test("a threshold witness, positive directional change and an entailed minimum are distinct") {
        verdict("establish-power-4", "Giant Growth") shouldBe Verdict.MATCH
        verdict("establish-power-4", "Reanimate") shouldBe Verdict.MATCH
        verdict("establish-power-4", "Bloodghast") shouldBe Verdict.NO_MATCH
        verdict("establish-power-4", "Might of the Masses") shouldBe Verdict.UNKNOWN
        verdict("raise-power", "Might of the Masses") shouldBe Verdict.MATCH
        verdict("establish-power-4", "Craw Wurm") shouldBe null
        verdict("depend-on-power-4", "Flamewake Phoenix") shouldBe Verdict.MATCH
        verdict("depend-on-power-4", "Garruk's Uprising") shouldBe Verdict.MATCH
        verdict("depend-on-power-4", "Garruk's Packleader") shouldBe Verdict.NO_MATCH
    }

    test("replacement and group placement stay independent through exact native paths") {
        verdict("place-growth-counters", "Hardened Scales") shouldBe null
        verdict("raise-power", "Hardened Scales") shouldBe Verdict.MATCH
        verdict("place-growth-counters", "Steel Overseer") shouldBe Verdict.MATCH
        verdict("place-growth-counters", "Travel Preparations") shouldBe Verdict.MATCH
        val placement = findings("place-growth-counters", "Steel Overseer").single()
        val legacy = evaluateFocused(catalog, population, cohort, COUNTER_OBJECTIVE, scopedEvidence = true,
            configuration = FocusedConfiguration.Counters(PlacementCounter.PLUS_ONE_PLUS_ONE, PlacementRecipient.CREATURE))
            .results.single { it.card == placement.route.path.card && it.abilityPath == placement.route.path.path }
        legacy.nativeOperation shouldBe placement.route.native
        legacy.counterPlacement?.context shouldBe Verdict.UNKNOWN
        legacy.verdict shouldBe Verdict.MATCH
        legacy.decisions.single { it.stage == "placement-context" }.verdict shouldBe Verdict.MATCH
        placement.decisions.single { it.stage == "placement-context" }.verdict shouldBe Verdict.MATCH
    }

    test("two rows cannot donate different qualifiers to a single route") {
        val large = routes.first { it.path.card == "Rampaging Baloths" && it.mechanic == ConstructionMechanic.TOKEN }
        val small = routes.first { it.path.card == "Raise the Alarm" && it.mechanic == ConstructionMechanic.TOKEN }
        val sameAction = small.copy(path = large.path.copy(path = "${large.path.path}.alternative"))
        val opposingLarge = large.copy(creature = { Verdict.NO_MATCH })
        val question = constructionQuestions.single { it.key == "create-base-power-4-tokens" }
        question.evaluate(listOf(opposingLarge, sameAction)).map { it.verdict } shouldBe listOf(Verdict.NO_MATCH, Verdict.NO_MATCH)
    }
})
