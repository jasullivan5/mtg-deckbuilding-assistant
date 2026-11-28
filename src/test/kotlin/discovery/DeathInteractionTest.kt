package dev.mtg.assistant

import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class DeathInteractionTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun pair(a: String,b: String,c: DeathPairConditions = DeathPairConditions()) = deathPairReport(catalog,"fixture",a,b,c)

    test("freeze exact printings and paths and keep the cost and responding action independent") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val cases = Json.parseToJsonElement(Files.readString(root.resolve(
            "src/test/resources/regression/cross-card-death-sources.json"))).jsonObject.getValue("cases").jsonArray
        cases.map { it.jsonObject.getValue("printingId") }.distinct().size shouldBe 6
        for (row in cases.map { it.jsonObject }) {
            val path = root.parent.resolve("argentum-engine").resolve(row.getValue("nativePath").jsonPrimitive.content)
            val bytes = Files.readString(path).replace("\r\n","\n").toByteArray()
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } shouldBe
                row.getValue("nativeLfSha256").jsonPrimitive.content
        }
        val report = pair("Viscera Seer","Pitiless Plunderer")
        report.verdict shouldBe Verdict.MATCH
        val relationship = report.relationships.single()
        relationship.producer.payment.path shouldBe "script.activatedAbilities[0].cost.atom"
        relationship.responder.action.path shouldBe "script.triggeredAbilities[0]"
        relationship.responder.outcomes.single().kind shouldBe OutcomeKind.CREATE_TOKEN
        val json = reportJson.encodeToString(DeathPairReport.serializer(),report)
        reportJson.decodeFromString(DeathPairReport.serializer(),json) shouldBe report
        reportJson.encodeToString(DeathPairReport.serializer(),pair("Viscera Seer","Pitiless Plunderer")) shouldBe json
    }

    test("the same event assignments enforce two controller contexts, ownership, tokens and object identities") {
        val other = DeathPairConditions(subject=DeathSubject.OTHER)
        val opponent = other.copy(responderController=DeathResponderController.OPPONENT,owner=DeathOwner.OPPONENT)
        pair("Viscera Seer","Zulaport Cutthroat",opponent).verdict shouldBe Verdict.NO_MATCH
        pair("Viscera Seer","Blood Artist",opponent).verdict shouldBe Verdict.MATCH
        pair("Viscera Seer","Zulaport Cutthroat",other.copy(owner=DeathOwner.OPPONENT)).verdict shouldBe Verdict.MATCH
        pair("Viscera Seer","Pitiless Plunderer",other.copy(token=DeathToken.TOKEN)).verdict shouldBe Verdict.MATCH
        pair("Viscera Seer","Grim Haruspex",other.copy(token=DeathToken.TOKEN)).verdict shouldBe Verdict.NO_MATCH
        pair("Viscera Seer","Grim Haruspex",other.copy(subject=DeathSubject.RESPONDER)).verdict shouldBe Verdict.NO_MATCH
        pair("Viscera Seer","Doomed Dissenter",other.copy(subject=DeathSubject.RESPONDER)).verdict shouldBe Verdict.MATCH
        pair("Mogg Fanatic","Doomed Dissenter").verdict shouldBe Verdict.NO_MATCH
        pair("Mogg Fanatic","Zulaport Cutthroat",other).verdict shouldBe Verdict.NO_MATCH
        pair("Mogg Fanatic","Zulaport Cutthroat").verdict shouldBe Verdict.MATCH
        pair("Murder","Blood Artist").verdict shouldBe Verdict.UNKNOWN
        pair("Viscera Seer","Mayhem Devil").verdict shouldBe Verdict.UNKNOWN
    }
})
