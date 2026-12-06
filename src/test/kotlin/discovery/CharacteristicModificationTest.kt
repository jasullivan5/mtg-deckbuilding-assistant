package dev.mtg.assistant

import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Subtype
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.explain
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class CharacteristicModificationTest : FunSpec({
    val catalog by lazy { Catalog() }
    val commander = "Kenrith, the Returned King"
    val population by lazy { discoveryPopulation(catalog, commander) }
    val names = setOf("Giant Growth", "Disfigure", "Flowstone Giant", "Castle Embereth", "Goblin Chieftain",
        "Might of the Masses", "Steel Overseer", "Travel Preparations", "Hardened Scales", "Branching Evolution",
        "Skinrender", "Turn to Frog", "Grizzly Bears")
    val cohort by lazy { population.eligible.filter { it.name in names } }
    val extraction by lazy { FocusedExtraction.COUNTERS.extract(cohort) }
    val defaults = FocusedConfiguration.Characteristics()
    fun findings(configuration: FocusedConfiguration.Characteristics = defaults) =
        evaluateFocused(catalog, population, cohort, CHARACTERISTIC_OBJECTIVE, scopedEvidence = true,
            extracted = extraction, configuration = configuration).results.groupBy { it.card }
    fun term(configuration: FocusedConfiguration.Characteristics, role: CompositionRole = CompositionRole.INCLUDE) =
        CompositionTerm(role, CompositionComponent.Configured(configuration))

    test("typed defaults and all settings participate in canonical identity") {
        val defaultsWire = """{"type":"characteristics"}"""
        reportJson.decodeFromString<FocusedConfiguration>(defaultsWire) shouldBe defaults
        val distinct = listOf(defaults.copy(characteristic = Characteristic.TOUGHNESS),
            defaults.copy(direction = ModificationDirection.DECREASE),
            defaults.copy(recipient = ModificationRecipient.OPPOSING),
            defaults.copy(duration = ModificationDuration.ONGOING))
        (distinct + defaults).map { it.key }.distinct().size shouldBe 5
        val request = CompositionRequest(commander, listOf(term(defaults), term(distinct.first(), CompositionRole.EXCLUDE)))
        request.validate()
        reportJson.decodeFromString<CompositionRequest>(reportJson.encodeToString(request)) shouldBe request
        shouldThrow<IllegalArgumentException> {
            request.copy(terms = listOf(term(defaults), term(defaults.copy(), CompositionRole.REQUIRE))).validate()
        }
        shouldThrow<IllegalArgumentException> {
            reportJson.decodeFromString<FocusedConfiguration>("""{"type":"characteristics","duration":"FOREVER"}""")
        }
    }

    test("direct temporary, static, counters and separate replacements qualify on their own paths") {
        cohort.map { it.name }.toSet() shouldBe names
        val rows = findings()
        for (name in listOf("Giant Growth", "Flowstone Giant", "Castle Embereth", "Goblin Chieftain", "Might of the Masses",
            "Steel Overseer", "Travel Preparations", "Hardened Scales", "Branching Evolution")) {
            rows.getValue(name).map { it.verdict } shouldContain Verdict.MATCH
        }
        val giant = rows.getValue("Giant Growth").single { it.verdict == Verdict.MATCH }
        explain(giant, configuration = defaults).summary shouldContain "+3/+3 until end of turn"
        val goblin = rows.getValue("Goblin Chieftain").single { it.verdict == Verdict.MATCH }
        goblin.statModification?.excludesSource shouldBe true
        explain(goblin, configuration = defaults).requirements.joinToString() shouldContain "Goblin"
        rows.getValue("Steel Overseer").single { it.verdict == Verdict.MATCH }.branch shouldBe Contribution.COUNTER_PLACEMENT
        val scales = rows.getValue("Hardened Scales").single { it.verdict == Verdict.MATCH }
        scales.branch shouldBe Contribution.COUNTER_MODIFICATION
        explain(scales, configuration = defaults).outcome shouldContain "separate qualifying placement"
        rows.getValue("Branching Evolution").single { it.verdict == Verdict.MATCH }
            .counterModifier?.transformation shouldBe CounterTransformation.Multiplicative(2)
        rows["Turn to Frog"].orEmpty().none { it.verdict == Verdict.MATCH } shouldBe true
        rows["Grizzly Bears"] shouldBe null
    }

    test("direction and duration cannot be borrowed from other properties or mechanisms") {
        val temporary = findings(defaults.copy(duration = ModificationDuration.END_OF_TURN))
        val ongoing = findings(defaults.copy(duration = ModificationDuration.ONGOING))
        temporary.getValue("Giant Growth").map { it.verdict } shouldContain Verdict.MATCH
        ongoing.getValue("Giant Growth").map { it.verdict }.distinct() shouldBe listOf(Verdict.NO_MATCH)
        ongoing.getValue("Goblin Chieftain").map { it.verdict } shouldContain Verdict.MATCH
        for (rows in listOf(temporary, ongoing))
            for (name in listOf("Steel Overseer", "Hardened Scales", "Travel Preparations"))
                rows.getValue(name).map { it.verdict }.distinct() shouldBe listOf(Verdict.NO_MATCH)
        val own = defaults.copy(characteristic = Characteristic.TOUGHNESS, direction = ModificationDirection.DECREASE)
        findings(own).getValue("Flowstone Giant").map { it.verdict } shouldContain Verdict.MATCH
        val opposing = findings(own.copy(recipient = ModificationRecipient.OPPOSING))
        opposing.getValue("Flowstone Giant").map { it.verdict }.distinct() shouldBe listOf(Verdict.NO_MATCH)
        opposing.getValue("Disfigure").map { it.verdict } shouldContain Verdict.MATCH
        opposing.getValue("Skinrender").map { it.verdict } shouldContain Verdict.MATCH
        opposing.getValue("Hardened Scales").map { it.verdict }.distinct() shouldBe listOf(Verdict.NO_MATCH)
    }

    test("bounded witnesses preserve same-recipient branches and player assignments") {
        val evaluator = CreatureRecipientCompatibility(listOf(catalog.card("Goblin Chieftain")!!, catalog.card("Grizzly Bears")!!))
        val goblin = CardPredicate.HasSubtype(Subtype("Goblin"))
        val green = CardPredicate.HasColor(Color.GREEN)
        fun supported(filter: GameObjectFilter, source: Set<CardType>? = null, actor: String = "ANY") =
            evaluator.evaluate(ObjectScope(filter, actor), Controller.YOU, source, sourceBound = source != null)
        supported(GameObjectFilter.Creature.copy(cardPredicates = listOf(goblin))) shouldBe Verdict.MATCH
        supported(GameObjectFilter.Creature.copy(cardPredicates = listOf(goblin, green))) shouldBe Verdict.UNKNOWN
        supported(GameObjectFilter.Creature.copy(cardPredicates = listOf(goblin)), setOf(CardType.CREATURE)) shouldBe Verdict.UNKNOWN
        supported(GameObjectFilter.Any.copy(cardPredicates = listOf(CardPredicate.IsNoncreature))) shouldBe Verdict.NO_MATCH
        val branches = GameObjectFilter.Any.copy(anyOf = listOf(
            GameObjectFilter.Creature.copy(controllerPredicate = ControllerPredicate.ControlledByOpponent),
            GameObjectFilter.Any.copy(cardPredicates = listOf(CardPredicate.IsNoncreature),
                controllerPredicate = ControllerPredicate.ControlledByYou)
        ))
        supported(branches) shouldBe Verdict.NO_MATCH
        supported(GameObjectFilter.Creature.copy(controllerPredicate = ControllerPredicate.OwnedByOpponent)) shouldBe Verdict.MATCH
        supported(GameObjectFilter.Creature.copy(controllerPredicate = ControllerPredicate.OwnedByOpponent), actor = "OWNER") shouldBe Verdict.NO_MATCH
    }
})
