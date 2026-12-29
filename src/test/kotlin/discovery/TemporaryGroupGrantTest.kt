package dev.mtg.assistant

import com.wingedsheep.sdk.scripting.Duration
import com.wingedsheep.sdk.scripting.effects.GrantActivatedAbilityToGroupEffect
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class TemporaryGroupGrantTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun extract(name: String) = PathwayExtractor().extract(listOf(checkNotNull(catalog.card(name))))
    fun grant(name: String) = extract(name).actions.flatMap { it.temporaryGrants }.single()

    test("current group instructions retain receiver-relative bodies and historical paths stay revision-scoped") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val receipt = Json.parseToJsonElement(Files.readString(root.resolve(
            "src/test/resources/regression/temporary-group-grant-sources.json"))).jsonObject
        val cases = receipt.getValue("cases").jsonArray
        val historical = EngineBuild.evidenceCompatible(receipt.getValue("engine").jsonPrimitive.content)
        cases.map { it.jsonObject.getValue("printingId") }.distinct().size shouldBe 5
        for (row in cases.map { it.jsonObject }) {
            if (historical) {
                val native = TestFiles.engineSource(row.getValue("nativePath").jsonPrimitive.content)
                val bytes = Files.readString(native).replace("\r\n","\n").toByteArray()
                MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } shouldBe
                    row.getValue("nativeLfSha256").jsonPrimitive.content
            }
            val extracted = extract(row.getValue("name").jsonPrimitive.content)
            val action = extracted.actions.single { it.temporaryGrants.isNotEmpty() }
            val grant = action.temporaryGrants.single()
            if (historical) grant.path shouldBe row.getValue("declarationPath").jsonPrimitive.content
            grant.body.action.path shouldBe grant.path + ".ability"
            val nativeEffect = grant.effect as GrantActivatedAbilityToGroupEffect
            grant.groupRecipient?.filter shouldBe nativeEffect.filter
            grant.groupRecipient?.filterSupport shouldBe Verdict.MATCH
            val expected = if (row.getValue("relationship").jsonPrimitive.content in setOf("SPELL","TRIGGER","ACTIVATION"))
                Verdict.MATCH else Verdict.UNKNOWN
            grant.groupRecipient?.checkpointSupport shouldBe expected
            grant.support shouldBe expected
            grant.body.controller shouldBe "ACTIVATOR"
            grant.body.action.associatedActionId shouldBe action.id
            extracted.facts.none { it.actionId == grant.body.action.id } shouldBe true
            reportJson.decodeFromString(ActionEvidence.serializer(),reportJson.encodeToString(ActionEvidence.serializer(),action)) shouldBe action
        }
    }

    test("group predicates, expiry support and old individual evidence are separate") {
        val slaughter = checkNotNull(grant("Gruesome Slaughter").groupRecipient)
        slaughter.filter.baseFilter.cardPredicates.contains(CardPredicate.IsColorless) shouldBe true
        val lands = checkNotNull(grant("Divergent Growth").groupRecipient)
        lands.filter.baseFilter.cardPredicates.contains(CardPredicate.IsLand) shouldBe true
        val song = extract("Song of Freyalise").actions.flatMap { it.temporaryGrants }
        song.size shouldBe 2
        song.forEach {
            (it.duration is Duration.UntilYourNextTurn) shouldBe true
            it.expiryCheckpoint shouldBe null
            it.support shouldBe Verdict.UNKNOWN
        }
        val old = reportJson.encodeToJsonElement(TemporaryGrant.serializer(),grant("Run Wild")).jsonObject
        ("groupRecipient" in old) shouldBe false
        reportJson.decodeFromJsonElement(TemporaryGrant.serializer(),old).groupRecipient shouldBe null
    }
})
