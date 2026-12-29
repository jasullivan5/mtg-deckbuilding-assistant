package dev.mtg.assistant

import com.wingedsheep.sdk.core.*
import com.wingedsheep.sdk.dsl.card
import com.wingedsheep.sdk.tooling.CardValidator
import com.wingedsheep.sdk.tooling.LintSeverity
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.extensions.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path

class ExtensionIntegrationTest : FunSpec({
    val cards=retiredExtensions.map { it.definition }
    val catalog by lazy { Catalog() }
    val root = TestFiles.root
    test("archived extensions retain source identity and match the active native physical card") {
        cards.forEach { c ->
            val source=Json.parseToJsonElement(Files.readString(root.resolve("src/test/resources/cards/${TestFiles.slug(c.name)}-source.json"))).jsonObject
            c.oracleId shouldBe source.getValue("oracle_id").jsonPrimitive.content
            c.name shouldBe source.getValue("name").jsonPrimitive.content
            c.oracleText shouldBe source.getValue("oracle_text").jsonPrimitive.content
            c.typeLine.toString() shouldBe source.getValue("type_line").jsonPrimitive.content
            c.manaCost.toString() shouldBe source.getValue("mana_cost").jsonPrimitive.content
            c.metadata.scryfallId shouldBe source.getValue("id").jsonPrimitive.content
            c.setCode shouldBe source.getValue("set").jsonPrimitive.content.uppercase()
            c.metadata.collectorNumber shouldBe source.getValue("collector_number").jsonPrimitive.content
            c.colorIdentityOverride!!.map { it.symbol.toString() }.sorted() shouldBe source.getValue("color_identity").jsonArray.map { it.jsonPrimitive.content }.sorted()
            (DeckFormat.COMMANDER in c.legalFormats) shouldBe true
            source.getValue("legalities").jsonObject.getValue("commander").jsonPrimitive.content shouldBe "legal"
            val native = checkNotNull(catalog.card(c.name))
            CardValidator.validate(native).filter { it.severity==LintSeverity.ERROR } shouldBe emptyList()
            native.oracleId shouldBe c.oracleId
            catalog.provenance(c.name).origin shouldBe "UPSTREAM_ARGENTUM"
        }
    }
    test("token mode is interpreted without pretending graveyard to hand is reanimation") {
        val token=discover(catalog,"Oviya Pashiri, Sage Lifecrafter","name:Planewide", "create-creature-tokens")
        token.facts.any { it.card==PlanewideCelebration.name && it.kind==FactKind.CREATE_TOKEN } shouldBe true
        val reanimate=discover(catalog,"Oviya Pashiri, Sage Lifecrafter","name:Planewide", "reanimate-own-creatures")
        reanimate.facts.any { it.card==PlanewideCelebration.name && it.destinationZone==Zone.BATTLEFIELD && it.kind==FactKind.MOVE_OBJECT } shouldBe false
    }
    test("token production remains inspectable and retrace is not direct reanimation") {
        val token=discover(catalog,"Oviya Pashiri, Sage Lifecrafter","name:Savage Conception", "create-creature-tokens")
        token.facts.any { it.card==SavageConception.name && it.kind==FactKind.CREATE_TOKEN } shouldBe true
        val reanimate=discover(catalog,"Oviya Pashiri, Sage Lifecrafter","name:Savage Conception", "reanimate-own-creatures")
        reanimate.results.none { it.card==SavageConception.name && it.verdict==Verdict.MATCH } shouldBe true
    }
    test("retained Assay costs and effects agree while native display descriptions remain separate") {
        fun normalize(value: JsonElement): JsonElement = when(value) {
            is JsonArray -> JsonArray(value.map(::normalize))
            is JsonObject -> JsonObject(value.filterKeys {
                it!="descriptionOverride" && (it!="id" || !("cost" in value && "effect" in value))
            }.mapValues { normalize(it.value) })
            else -> value
        }
        for(c in listOf(ParadiseMantle,ThroneOfMakindi)) {
            val source=Files.readString(root.resolve("src/test/resources/cards/${TestFiles.slug(c.name)}-native-proposal.json"))
            val parsed=com.wingedsheep.sdk.tooling.CardLoader.fromJsonPreservingIds(source)
            fun tree(card: com.wingedsheep.sdk.model.CardDefinition)=normalize(Json.parseToJsonElement(com.wingedsheep.sdk.tooling.CardExporter.exportToJson(card)).jsonObject.getValue("script"))
            tree(c) shouldBe tree(parsed)
        }
    }
    test("extension registration leaves unrelated controlled discovery unchanged") {
        val control = card("Synthetic Registration Control") {
            manaCost = "{G}"
            colorIdentity = "G"
            typeLine = "Creature"
            power = 1
            toughness = 1
        }.copy(oracleId = "fcc9dd0c-8b54-4cf1-a5ae-e562069bb713", legalFormats = setOf(DeckFormat.COMMANDER))
        val extended = Catalog(listOf(ExtensionDefinition(
            control, Provenance("APPLICATION_EXTENSION", "synthetic registration control", "2026-12-28")
        )))
        for(who in listOf("Judith, the Scourge Diva","Krenko, Mob Boss","Oviya Pashiri, Sage Lifecrafter"))
            for(objective in listOf("own-nontoken-creature-deaths","reanimate-own-creatures","create-creature-tokens")) {
                val before=discover(catalog,who,"name:Kuldotha",objective)
                val after=discover(extended,who,"name:Kuldotha",objective)
                after.facts shouldBe before.facts;after.actions shouldBe before.actions;after.results shouldBe before.results
                after.unsupported shouldBe before.unsupported;after.structuralSupport shouldBe before.structuralSupport
                after.eligibility.filterNot { it.card==control.name } shouldBe before.eligibility
            }
    }
})
