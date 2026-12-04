package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.scripting.values.ContextPropertyKey
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.Catalog
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class TriggeredQuantityTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun outcomes(name: String) = PathwayExtractor().extract(listOf(checkNotNull(catalog.card(name)))).eventOutcomes

    test("frozen source cohort matches the maintained native definitions") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val receipt = reportJson.parseToJsonElement(Files.readString(root.resolve(
            "src/test/resources/regression/dynamic-quantity-sources.json"))).jsonObject
        for ((name, entry) in receipt.getValue("cases").jsonObject) {
            val source = entry.jsonObject
            val file = root.parent.resolve("argentum-engine").resolve(source.getValue("nativePath").jsonPrimitive.content)
            val bytes = Files.readString(file).replace("\r\n", "\n").toByteArray()
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } shouldBe
                source.getValue("nativeLfSha256").jsonPrimitive.content
            catalog.card(name)?.name shouldBe name
        }
    }

    test("the same property distinguishes departure and resolution checkpoints") {
        val death = outcomes("Fireblade Charger").single { it.kind == OutcomeKind.DEAL_PLAYER_DAMAGE }
        val live = outcomes("Boulderbranch Golem").single { it.kind == OutcomeKind.GAIN_LIFE }
        val other = outcomes("Righteous Valkyrie").single { it.kind == OutcomeKind.GAIN_LIFE }
        death.quantityEvidence shouldBe TriggeredQuantity(QuantitySubject.SOURCE, QuantityMeasure.POWER,
            QuantityCheckpoint.DEPARTING_BATTLEFIELD_OBJECT, AmountBounds(null, null))
        live.quantityEvidence?.checkpoint shouldBe QuantityCheckpoint.RESOLUTION_OR_LAST_KNOWN
        other.quantityEvidence?.subject shouldBe QuantitySubject.TRIGGERING_OBJECT
        other.quantityEvidence?.measure shouldBe QuantityMeasure.TOUGHNESS
        death.quantityEvidence?.positivePotential shouldBe Verdict.UNKNOWN
        outcomes("Dreadhorde Butcher").single { it.kind == OutcomeKind.DEAL_PLAYER_DAMAGE }.quantityEvidence shouldBe death.quantityEvidence
        val encoded = reportJson.encodeToJsonElement(EventOutcome.serializer(), death).jsonObject
        reportJson.decodeFromJsonElement(EventOutcome.serializer(), encoded) shouldBe death
        reportJson.decodeFromJsonElement(EventOutcome.serializer(), JsonObject(encoded - "quantityEvidence")).quantityEvidence shouldBe null
    }

    test("one captured damage relationship is reused by life gain draw and token creation") {
        for ((name, kind) in listOf("Wall of Hope" to OutcomeKind.GAIN_LIFE,
            "Body of Knowledge" to OutcomeKind.DRAW_CARDS, "Broodhatch Nantuko" to OutcomeKind.CREATE_TOKEN)) {
            val operation = outcomes(name).single { it.kind == kind }
            operation.quantityEvidence?.checkpoint shouldBe QuantityCheckpoint.CAPTURED_EVENT
            operation.quantityEvidence?.measure shouldBe QuantityMeasure.DAMAGE_DEALT
            operation.quantityEvidence?.positivePotential shouldBe Verdict.MATCH
            operation.positiveQuantity shouldBe Verdict.UNKNOWN
        }
        val wall = outcomes("Wall of Hope").single { it.kind == OutcomeKind.GAIN_LIFE }
        eventOperationDecisions(wall, ZoneEventRequirement()).single { it.stage == "positive-outcome-quantity" }.verdict shouldBe Verdict.MATCH
        triggeredQuantity(DynamicAmount.ContextProperty(ContextPropertyKey.TRIGGER_LIFE_GAINED), wall.event) shouldBe null
    }

    test("legacy amounts and unrelated quantity families keep their own interpretation") {
        val bond = outcomes("Sanguine Bond").single { it.kind == OutcomeKind.LOSE_LIFE }
        bond.quantityEvidence?.measure shouldBe QuantityMeasure.LIFE_GAINED
        bond.quantityEvidence?.positivePotential shouldBe Verdict.MATCH
        deathResponses(listOf(bond)).single().decisions.single { it.stage == "positive-outcome-quantity" }.verdict shouldBe Verdict.UNKNOWN
        outcomes("The Kenriths' Royal Funeral").filter { it.kind in setOf(OutcomeKind.DRAW_CARDS, OutcomeKind.LOSE_LIFE) }
            .all { it.quantityEvidence == null } shouldBe true
        outcomes("Blood Artist").filter { it.kind == OutcomeKind.LOSE_LIFE }.single().quantityEvidence shouldBe null
    }
})
