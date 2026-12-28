package dev.mtg.assistant

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.dsl.Effects
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.conditions.Exists
import com.wingedsheep.sdk.scripting.conditions.ComparisonOperator
import com.wingedsheep.sdk.scripting.conditions.Compare
import com.wingedsheep.sdk.scripting.conditions.NotCondition
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class PopulationPrerequisiteTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun extract(name: String) = PathwayExtractor(inspectStateDependencies = true).extract(listOf(card(name)))

    test("native aggregate counts preserve zone thresholds and keep collection bounds unresolved") {
        fun prerequisite(amount: DynamicAmount) = populationPrerequisite(
            Compare(amount, ComparisonOperator.GTE, DynamicAmount.Fixed(2)),
            "condition", PopulationCheckpoint.RESOLUTION_INSTRUCTION, "then"
        )
        val graveyard = DynamicAmount.AggregateZone(Player.You, Zone.GRAVEYARD, GameObjectFilter.Creature)
        checkNotNull(prerequisite(graveyard)).zone shouldBe Zone.GRAVEYARD
        prerequisite(graveyard.copy(player = Player.EachOpponent)) shouldBe null

        val selected = DynamicAmount.AggregateBattlefield(
            Player.You, GameObjectFilter.Creature, withinCollection = "selected"
        )
        prerequisite(selected) shouldBe null
        tokenQuantityPotential(selected) shouldBe Verdict.UNKNOWN
        statDirection(selected).increase shouldBe Verdict.UNKNOWN
    }

    test("frozen source requirements identify the maintained native files") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val engine = System.getenv("ARGENTUM_ENGINE_DIR")?.let(Path::of) ?: root.parent.resolve("argentum-engine")
        val receipt = reportJson.parseToJsonElement(Files.readString(root.resolve(
            "src/test/resources/regression/conditional-prerequisite-sources.json"))).jsonObject
        for ((name, entry) in receipt.getValue("cases").jsonObject) {
            val source = entry.jsonObject
            val content = Files.readString(engine.resolve(source.getValue("nativePath").jsonPrimitive.content))
                .replace("\r\n", "\n")
            MessageDigest.getInstance("SHA-256").digest(content.toByteArray()).joinToString("") { "%02x".format(it) } shouldBe
                source.getValue("nativeLfSha256").jsonPrimitive.content
            card(name).name shouldBe name
        }
    }

    test("Scute Swarm binds opposite native branch paths at the six-land check") {
        val extracted = extract("Scute Swarm")
        val action = extracted.actions.single { it.populationPrerequisites.isNotEmpty() }
        val gate = action.populationPrerequisites.single()
        gate.checkpoint shouldBe PopulationCheckpoint.RESOLUTION_INSTRUCTION
        gate.threshold shouldBe 6
        gate.zone shouldBe Zone.BATTLEFIELD
        gate.comparison shouldBe ComparisonOperator.GTE
        gate.whenTruePath.endsWith(".then") shouldBe true
        gate.whenFalsePath?.endsWith(".otherwise") shouldBe true
        gate.trueLinks.eventOutcomeIds.size shouldBe 1
        gate.falseLinks.eventOutcomeIds.size shouldBe 1
        gate.trueLinks.eventOutcomeIds.intersect(gate.falseLinks.eventOutcomeIds.toSet()) shouldBe emptySet()
        val json = reportJson.encodeToJsonElement(ActionEvidence.serializer(), action).jsonObject
        reportJson.decodeFromJsonElement(ActionEvidence.serializer(), json) shouldBe action
        reportJson.decodeFromJsonElement(ActionEvidence.serializer(),
            JsonObject(json - "populationPrerequisites")).populationPrerequisites shouldBe emptyList()
    }

    test("Omnath's independent counter placement does not inherit the land threshold") {
        val extracted = extract("Omnath, Locus of the Roil")
        val gate = extracted.actions.flatMap { it.populationPrerequisites }.single()
        gate.threshold shouldBe 8
        extracted.eventOutcomes.filter { it.id in gate.trueLinks.eventOutcomeIds }.map { it.kind } shouldBe listOf(OutcomeKind.DRAW_CARDS)
    }

    test("absence and source exclusion remain literal while other players and compound cases are unresolved") {
        val absence = extract("Fathom Fleet Boarder").actions.flatMap { it.populationPrerequisites }.single()
        absence.comparison shouldBe ComparisonOperator.EQ
        absence.threshold shouldBe 0
        absence.excludeSource shouldBe true
        val raw = Exists(Player.EachOpponent, Zone.BATTLEFIELD, GameObjectFilter.Creature)
        populationPrerequisite(raw, "condition", PopulationCheckpoint.RESOLUTION_INSTRUCTION, "then") shouldBe null
        populationPrerequisite(NotCondition(raw), "condition", PopulationCheckpoint.RESOLUTION_INSTRUCTION, "then") shouldBe null
    }

    test("configured death discovery separates the graveyard prerequisite from the dying creature") {
        val cards = listOf("Dragonfly Swarm", "Walltop Sentries", "Attendant of Vraska").map(::card)
        val population = discoveryPopulation(catalog, "Kenrith, the Returned King")
        val configuration = FocusedConfiguration.Deaths(DeathToken.NONTOKEN, setOf(DeathContributionMode.RESPONDS))
        val extracted = FocusedExtraction.STANDARD.extract(cards)
        val results = evaluateFocused(catalog, population, cards, configuration.family.id, scopedEvidence = true,
            extracted = extracted, configuration = configuration).results
        for (name in listOf("Dragonfly Swarm", "Walltop Sentries")) {
            val outcome = extracted.eventOutcomes.single { it.card == name }
            val gate = extracted.actions.single { it.id == outcome.actionId }.populationPrerequisites.single()
            gate.checkpoint shouldBe PopulationCheckpoint.TRIGGER_AND_RESOLUTION
            gate.zone shouldBe Zone.GRAVEYARD
            gate.trueLinks.eventOutcomeIds shouldBe listOf(outcome.id)
            deathResponses(listOf(outcome)).single().verdict shouldBe Verdict.UNKNOWN
            results.single { it.card == name }.verdict shouldBe Verdict.MATCH
        }
        results.single { it.card == "Attendant of Vraska" }.verdict shouldBe Verdict.UNKNOWN
    }
})
