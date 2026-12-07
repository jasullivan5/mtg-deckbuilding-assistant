package dev.mtg.assistant

import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.dsl.Costs
import com.wingedsheep.sdk.dsl.Effects
import com.wingedsheep.sdk.dsl.card
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.filters.unified.GroupFilter
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.explain
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class CounterPlacementConsolidationTest : FunSpec({
    val catalog by lazy { Catalog() }
    val commander = "Kenrith, the Returned King"
    val population by lazy { discoveryPopulation(catalog, commander) }
    val names = setOf("Steel Overseer", "Abzan Ascendancy", "Kaya, Geist Hunter", "Sandstorm Salvager",
        "Travel Preparations", "Hardened Scales", "Doubling Season", "Animating Faerie", "Katsumasa, the Animator")
    val cohort by lazy { population.eligible.filter { it.name in names } }
    val extraction by lazy { FocusedExtraction.COUNTERS.extract(cohort, inspectKeywordRecipients = true,
        inspectCharacteristicStates = true) }
    fun report(configuration: FocusedConfiguration) = evaluateFocused(catalog, population, cohort,
        configuration.family.id, scopedEvidence = true, extracted = extraction, configuration = configuration)
    fun result(rows: DiscoveryReport, name: String) = rows.results.single { it.card == name && it.operation == "PLACE_COUNTERS" }
    val creatures = FocusedConfiguration.Counters(PlacementCounter.PLUS_ONE_PLUS_ONE, PlacementRecipient.CREATURE)
    val artifacts = creatures.copy(recipient = PlacementRecipient.ARTIFACT)

    test("shared placement evidence retains the same native leaf and dimensions across objectives") {
        cohort.map { it.name }.toSet() shouldBe names
        val direct = report(creatures)
        val stat = report(FocusedConfiguration.Characteristics())
        val state = report(FocusedConfiguration.CreatureState(modes = setOf(CharacteristicStateMode.CONTRIBUTES)))
        for (name in listOf("Steel Overseer", "Abzan Ascendancy", "Kaya, Geist Hunter", "Sandstorm Salvager")) {
            val placed = result(direct, name)
            val modified = result(stat, name)
            val crossing = state.results.single { it.card == name && it.abilityPath == placed.abilityPath &&
                it.actionId == placed.actionId && it.creatureState?.route == CreatureStateRoute.COUNTER_PLACEMENT }
            placed.verdict shouldBe Verdict.MATCH
            modified.verdict shouldBe Verdict.MATCH
            crossing.verdict shouldBe if (name in setOf("Kaya, Geist Hunter", "Sandstorm Salvager")) Verdict.UNKNOWN else Verdict.MATCH
            for (row in listOf(modified, crossing)) {
                row.nativeOperation shouldBe placed.nativeOperation
                row.decisions.single { it.stage == "placement-context" } shouldBe placed.decisions.single { it.stage == "placement-context" }
                row.decisions.single { it.stage == "positive-placement" } shouldBe placed.decisions.single { it.stage == "positive-placement" }
                row.decisions.single { it.stage == "characteristic-recipient" }.verdict shouldBe Verdict.MATCH
            }
        }
        val steel = result(direct, "Steel Overseer")
        val action = direct.actions.single { it.id == steel.actionId }
        val explanation = explain(steel, action = action, configuration = creatures)
        explanation.summary shouldContain "each qualifying permanent"
        explanation.requirements.joinToString() shouldContain "battlefield iteration"
        explanation.requirements.joinToString() shouldContain "artifact"
        result(report(artifacts), "Sandstorm Salvager").verdict shouldBe Verdict.MATCH
        direct.results.filter { it.card in setOf("Hardened Scales", "Doubling Season") }.map { it.operation }.toSet() shouldBe
            setOf("MODIFY_COUNTER_PLACEMENT")
    }

    test("native templates witness token status and correlated type, controller and owner filters") {
        val recipients = CreatureRecipientCompatibility(emptyList())
        fun filter(vararg predicates: CardPredicate) = GameObjectFilter(cardPredicates = predicates.toList())
        fun verdict(filter: GameObjectFilter, kind: RecipientKind = RecipientKind.CREATURE) =
            recipients.evaluate(ObjectScope(filter), Controller.YOU, kind = kind)
        verdict(filter(CardPredicate.IsToken, CardPredicate.IsCreature)) shouldBe Verdict.MATCH
        verdict(filter(CardPredicate.IsToken, CardPredicate.IsArtifact, CardPredicate.IsCreature),
            RecipientKind.ARTIFACT_CREATURE) shouldBe Verdict.MATCH
        verdict(filter(CardPredicate.IsToken, CardPredicate.IsNontoken)) shouldBe Verdict.NO_MATCH
        verdict(filter(CardPredicate.IsToken, CardPredicate.IsNonartifact), RecipientKind.ARTIFACT) shouldBe Verdict.NO_MATCH
        verdict(filter(CardPredicate.IsToken, CardPredicate.IsNoncreature), RecipientKind.ARTIFACT) shouldBe Verdict.MATCH
        verdict(filter(CardPredicate.IsToken, CardPredicate.IsNoncreature), RecipientKind.ARTIFACT_CREATURE) shouldBe Verdict.NO_MATCH
        verdict(filter(CardPredicate.IsToken).tapped()) shouldBe Verdict.UNKNOWN

        val disjoint = GameObjectFilter(anyOf = listOf(
            filter(CardPredicate.IsNonartifact).copy(controllerPredicate = ControllerPredicate.ControlledByYou),
            filter(CardPredicate.IsArtifact).copy(controllerPredicate = ControllerPredicate.ControlledByOpponent)))
        verdict(disjoint, RecipientKind.ARTIFACT) shouldBe Verdict.NO_MATCH
        val opposingOwned = filter(CardPredicate.IsToken).copy(controllerPredicate = ControllerPredicate.And(listOf(
            ControllerPredicate.ControlledByYou, ControllerPredicate.OwnedByOpponent)))
        verdict(opposingOwned) shouldBe Verdict.MATCH
        recipients.evaluate(ObjectScope(opposingOwned, ownerScope = "YOU"), Controller.YOU) shouldBe Verdict.NO_MATCH

        val printedCreature = checkNotNull(catalog.card("Grizzly Bears"))
        val printedOnly = CreatureRecipientCompatibility(listOf(printedCreature))
        // A source-relative instruction cannot borrow a token witness from the population.
        printedOnly.evaluate(ObjectScope(filter(CardPredicate.IsToken), printedSelfCreature = true), Controller.YOU,
            sourceBound = true, sourceTypes = setOf(CardType.CREATURE)) shouldBe Verdict.UNKNOWN
    }

    test("a negated creature selector can precede a change to the recipient's type") {
        val animated = result(report(FocusedConfiguration.Characteristics()), "Animating Faerie")
        animated.verdict shouldBe Verdict.UNKNOWN
        animated.decisions.single { it.stage == "characteristic-recipient" }.verdict shouldBe Verdict.UNKNOWN
        val keyword = report(FocusedConfiguration.Keywords()).results.single {
            it.card == "Katsumasa, the Animator" && it.keywordOperation?.nativeKeyword == "FLYING"
        }
        keyword.verdict shouldBe Verdict.UNKNOWN
        result(report(artifacts), "Animating Faerie").verdict shouldBe Verdict.MATCH
    }

    test("a non-bounded group still needs a supported iteration context") {
        val fixture = card("Guarded group fixture") {
            typeLine = "Artifact"
            activatedAbility {
                cost = Costs.Tap
                effect = Effects.ForEachInGroup(GroupFilter(GameObjectFilter.Creature.youControl().tapped()),
                    Effects.AddCounters(CounterType.PLUS_ONE_PLUS_ONE, 1, EffectTarget.IterationEntity))
            }
        }
        val extraction = FocusedExtraction.COUNTERS.extract(listOf(fixture))
        val evidence = extraction.placementEvidence(extraction.counterPlacements.single(), catalog.creatureRecipients)
        evidence.group shouldBe null
        evidence.decisions(CounterType.PLUS_ONE_PLUS_ONE, RecipientKind.CREATURE, Controller.YOU)
            .single { it.stage == "placement-context" }.verdict shouldBe Verdict.UNKNOWN
    }
})
