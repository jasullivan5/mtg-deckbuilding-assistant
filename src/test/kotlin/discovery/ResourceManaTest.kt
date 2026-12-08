package dev.mtg.assistant

import com.wingedsheep.mtg.sets.tokens.PredefinedTokens
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.ManaCost
import com.wingedsheep.sdk.dsl.Effects
import com.wingedsheep.sdk.scripting.AbilityCost
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class ResourceManaTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("source frozen printings, native hashes and the independently registered Treasure ability agree") {
        fun source(row: JsonObject) = Files.readString(TestFiles.engineSource(row.getValue("nativePath").jsonPrimitive.content))
            .replace("\r\n", "\n")
        fun digest(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val snapshot = Json.parseToJsonElement(Files.readString(root.resolve(
            "src/test/resources/regression/resource-mana-sources.json"))).jsonObject
        val cards = snapshot.getValue("cases").jsonArray.map { it.jsonObject }
        cards.map { it.getValue("printingId") }.distinct().size shouldBe 5
        for (row in cards) {
            digest(source(row)) shouldBe row.getValue("nativeLfSha256").jsonPrimitive.content
        }
        val resource = snapshot.getValue("resource").jsonObject
        val tokenSource = source(resource)
        if (ARGENTUM_SHA == snapshot.getValue("engine").jsonPrimitive.content) {
            digest(tokenSource) shouldBe resource.getValue("nativeLfSha256").jsonPrimitive.content
        }
        // The declaration digest comes from the historical file with the whole-file hash above.
        // New entries in the shared token registry leave this source binding intact.
        val declaration = Regex("""(?m)^    val Treasure = card\("Treasure"\) \{\n[\s\S]+?^    \}""")
            .find(tokenSource)?.value ?: error("Treasure declaration not found in the engine token source")
        digest(declaration) shouldBe "4158cb66d7181b837ef05161180232068f66df83599f1e5f3ddad0a36c68564c"
        PredefinedTokens.allTokens.single { it.name == "Treasure" } shouldBe treasureDefinition
        treasureAbility.cost shouldBe AbilityCost.Composite(listOf(AbilityCost.Tap, AbilityCost.SacrificeSelf))
        treasureAbility.effect shouldBe Effects.AddAnyColorMana(1)
        treasureAbility.isManaAbility shouldBe true
    }

    test("structural contribution is per unit, keeps separate sacrifice, and round trips deterministically") {
        fun report(consumer: String, color: Color) = resourceChain(catalog, "fixture", "Pitiless Plunderer", consumer, color)
        val black = report("Sign in Blood", Color.BLACK)
        black.requirements.single().cost shouldBe ManaCost.parse("{B}{B}")
        black.relationships.single().verdict shouldBe Verdict.MATCH
        black.productions.single().fact.path shouldBe "script.triggeredAbilities[0].effect"
        report("Sign in Blood", Color.RED).relationships.single().verdict shouldBe Verdict.NO_MATCH
        report("Costly Plunder", Color.RED).requirements.single().additionalCosts.size shouldBe 1
        report("Costly Plunder", Color.RED).relationships.single().verdict shouldBe Verdict.MATCH
        val unsupported = ManaRequirement("fixture", "manaCost", ManaCost.parse("{X}{B}"))
        unsupported.contribution(Color.BLACK) shouldBe Verdict.UNKNOWN
        unsupported.copy(cost = ManaCost.parse("{C}")).contribution(Color.BLACK) shouldBe Verdict.NO_MATCH
        val encoded = reportJson.encodeToString(ResourceChainReport.serializer(), black)
        reportJson.decodeFromString(ResourceChainReport.serializer(), encoded) shouldBe black
        reportJson.encodeToString(ResourceChainReport.serializer(), report("Sign in Blood", Color.BLACK)) shouldBe encoded
    }
})
