package dev.mtg.assistant

import com.wingedsheep.sdk.dsl.Costs
import com.wingedsheep.sdk.dsl.Effects
import com.wingedsheep.sdk.dsl.card
import com.wingedsheep.sdk.scripting.GameObjectFilter
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class InteractionInvestigatorTest : FunSpec({
    val catalog by lazy { Catalog() }
    val service by lazy { InteractionInvestigator(catalog, "test-revision") }
    val root = Path.of(System.getProperty("assistant.projectRoot"))
    val frozen = Json.parseToJsonElement(Files.readString(root.resolve(
        "src/test/resources/regression/interaction-investigator-controls.json"))).jsonObject
    fun text(row: JsonObject, key: String) = row.getValue(key).jsonPrimitive.content

    test("frozen native definitions, receipt identities and conditioned control verdicts agree") {
        fun hash(path: Path) = MessageDigest.getInstance("SHA-256")
            .digest(Files.readString(path).replace("\r\n", "\n").toByteArray())
            .joinToString("") { "%02x".format(it) }
        for (row in frozen.getValue("sources").jsonArray.map { it.jsonObject }) {
            hash(TestFiles.engineSource(text(row, "nativePath"))) shouldBe text(row, "nativeLfSha256")
        }
        val receiptFile = root.resolve(text(frozen, "nativeReceiptPath"))
        hash(receiptFile) shouldBe text(frozen, "nativeReceiptSha256")
        val receipt = reportJson.decodeFromString<NativeDeathReceipt>(Files.readString(receiptFile))
        receipt.engine shouldBe text(frozen, "engine")
        receipt.application shouldBe "cd4646f606501b820836735512a57b945ef46dbc"
        for (row in frozen.getValue("controls").jsonArray.map { it.jsonObject }) {
            val producer = text(row, "producer")
            val responder = text(row, "responder")
            val expected = Verdict.valueOf(text(row, "verdict"))
            val conditions = DeathPairConditions(DeathResponderController.valueOf(text(row, "responderController")),
                DeathSubject.valueOf(text(row, "subject")), DeathToken.valueOf(text(row, "token")), DeathOwner.valueOf(text(row, "owner")))
            val result = service.search(InteractionSearchRequest(producer, service.producer(producer).actions.single().id,
                conditions, expected, responder))
            val path = result.results.single { it.card == responder }.paths.single()
            path.verdict shouldBe expected
            path.recordings.isNotEmpty() shouldBe (receipt.engine == ARGENTUM_SHA && row.getValue("recorded").jsonPrimitive.boolean)
            for (recording in path.recordings) {
                recording.engine shouldBe ARGENTUM_SHA
                recording.application shouldBe "cd4646f606501b820836735512a57b945ef46dbc"
                recording.conditions shouldBe conditions
                recording.producerPath shouldBe result.action.paymentPath
                recording.responderPath shouldBe path.path
            }
            if (responder == "Grim Haruspex" && conditions.token == DeathToken.TOKEN)
                path.reasons.any { "token status" in it } shouldBe true
            if (responder == "Blood Artist") path.targets.isNotEmpty() shouldBe true
            if (responder == "Mayhem Devil") path.reasons.single().contains("outside") shouldBe true
        }
    }

    test("the real population is stable and card paging retains mixed ability declarations") {
        val name = "Viscera Seer"
        val req = InteractionSearchRequest(name, service.producer(name).actions.single().id)
        val first = service.search(req)
        first.physicalCards shouldBe physicalCards(catalog.cards).size
        (first.evaluated.declarations >= first.evaluated.cards) shouldBe true
        first.counts.values.sumOf { it.declarations } shouldBe first.evaluated.declarations
        first.results.size shouldBe 12
        val second = service.search(req.copy(page = 1))
        second.results.size shouldBe 12
        val names = (first.results + second.results).map { it.card }
        names.distinct().sorted() shouldBe names
        service.search(req).results shouldBe first.results
        val elenda = service.search(req.copy(name = "Elenda, the Dusk Rose",
            conditions = DeathPairConditions(subject = DeathSubject.OTHER))).results.single()
        elenda.paths.map { it.actionId }.distinct().size shouldBe 2
        elenda.paths.associate { it.binding to it.verdict } shouldBe
            mapOf("OTHER" to Verdict.MATCH, "SELF" to Verdict.NO_MATCH)
    }

    test("a producer with two supported payments selects their exact action IDs") {
        val definition = card("Interaction Investigator two abilities") {
            typeLine = "Creature — Human"
            power = 1
            toughness = 1
            activatedAbility { cost = Costs.SacrificeSelf; effect = Effects.Scry(1) }
            activatedAbility { cost = Costs.Sacrifice(GameObjectFilter.Creature); effect = Effects.DrawCards(1) }
        }
        catalog.registry.register(definition)
        val producer = service.producer(definition.name)
        producer.actions.map { it.path } shouldBe listOf("script.activatedAbilities[0]", "script.activatedAbilities[1]")
        for ((index, expected) in listOf(Verdict.NO_MATCH, Verdict.MATCH).withIndex()) {
            val result = service.search(InteractionSearchRequest(producer.card, producer.actions[index].id,
                DeathPairConditions(subject = DeathSubject.OTHER), expected, "Pitiless Plunderer"))
            result.results.single().paths.single().verdict shouldBe expected
        }
        shouldThrow<InteractionInputError> { service.producer("Murder") }.code shouldBe "UNSUPPORTED_PRODUCER"
        shouldThrow<InteractionInputError> {
            service.search(InteractionSearchRequest("Viscera Seer", producer.actions[0].id))
        }.code shouldBe "ACTION_NOT_FOUND"
    }

    test("bounded typed routes work without a commander run") {
        val app = ExplorerServer(catalog, 0, revision = "test-revision")
        app.use { server ->
            server.start()
            val client = HttpClient.newHttpClient()
            fun request(route: String, body: String? = null) = client.send(
                HttpRequest.newBuilder(URI("http://127.0.0.1:${server.port}/api/v1/interactions/$route")).apply {
                    if (body != null) header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body))
                }.build(), HttpResponse.BodyHandlers.ofString())
            request("producer").statusCode() shouldBe 405
            request("producer", """{"producer":"Viscera Seer","path":"file"}""").statusCode() shouldBe 400
            request("producer", """{"producer":"Murder"}""").statusCode() shouldBe 422
            request("producer", """{"producer":"${"a".repeat(4100)}"}""").statusCode() shouldBe 413
            val producer = request("producer", """{"producer":"Viscera Seer"}""")
            producer.statusCode() shouldBe 200
            val action = reportJson.decodeFromString<InteractionProducerView>(producer.body()).actions.single()
            fun search(query: InteractionSearchRequest) = request("search", reportJson.encodeToString(InteractionSearchRequest.serializer(), query))
            val query = InteractionSearchRequest("Viscera Seer", action.id)
            search(query.copy(page = 501)).statusCode() shouldBe 400
            search(query.copy(actionId = "wrong")).statusCode() shouldBe 422
            val response = search(query)
            response.statusCode() shouldBe 200
            (response.body().toByteArray().size < 256_000) shouldBe true
            reportJson.decodeFromString<InteractionSearchResult>(response.body()).results.size shouldBe 12
        }
    }
})
