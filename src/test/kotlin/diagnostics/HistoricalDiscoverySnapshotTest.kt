package dev.mtg.assistant

import dev.mtg.assistant.audit.*
import dev.mtg.assistant.discovery.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.collections.shouldContain
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*
import java.nio.file.Files

class HistoricalDiscoverySnapshotTest : FunSpec({
    val fixture by lazy {
        reportJson.parseToJsonElement(Files.readString(TestFiles.root.resolve(
            "src/test/resources/regression/historical-native-wire.json"))).jsonObject
    }
    fun snapshot() = fixture.getValue("snapshot").jsonObject
    fun withResult(raw:JsonObject,result:JsonObject)=JsonObject(raw + ("results" to JsonArray(listOf(result))))

    test("a real pre-integration mana trigger stays opaque while recorded decisions and revision remain readable") {
        val raw=snapshot()
        val decoded=discoverySnapshot(raw)
        decoded.original shouldBe raw
        decoded.report.argentumCommit shouldBe fixture.getValue("source").jsonObject.getValue("engine").jsonPrimitive.content
        decoded.report.results.single().verdict shouldBe Verdict.NO_MATCH
        decoded.original.getValue("eventOutcomes").jsonArray.single().jsonObject.getValue("event")
            .jsonObject.getValue("trigger").jsonObject.getValue("type").jsonPrimitive.content shouldBe "LandTappedForMana"
        val path=Files.createTempFile("historical-discovery-", ".json")
        try {
            Files.writeString(path,raw.toString())
            val output=mutableListOf<String>()
            runCli(arrayOf("audit","diff","--before",path.toString(),"--after",path.toString(),"--json"),
                {error("Historical diff must not construct a live catalog")},output::add) shouldBe 0
            val diff=reportJson.decodeFromString<ChangeReport>(output.single())
            diff.comparablePool shouldBe true
            diff.changes shouldBe emptyList()
        } finally { Files.deleteIfExists(path) }
    }

    test("changed opaque SDK evidence is retained verbatim and never reclassified as a current native event") {
        val raw=snapshot()
        val outcome=raw.getValue("eventOutcomes").jsonArray.single().jsonObject
        val result=raw.getValue("results").jsonArray.single().jsonObject
        // Wire-only mutation of a source-derived payload, not an observed game or new admission.
        val changed=JsonObject(outcome + ("event" to JsonObject(outcome.getValue("event").jsonObject +
            ("trigger" to buildJsonObject { put("type","FutureArchivedTrigger");put("uninterpreted",true) }))))
        val before=withResult(raw,JsonObject(result + ("eventOutcome" to outcome)))
        val after=withResult(raw,JsonObject(result + ("eventOutcome" to changed)))
        val diff=diffSnapshots(before,after)
        val change=diff.changes.single { it.kind=="PATHWAY_CHANGED" }
        change.before!!.jsonObject.getValue("eventOutcome") shouldBe outcome
        change.after!!.jsonObject.getValue("eventOutcome") shouldBe changed
        change.attribution shouldContain "RECORDED_OPAQUE_EVIDENCE"
        diff.transitions["RECORDED_OPAQUE_EVIDENCE_CHANGED"] shouldBe 1
        change.after!!.jsonObject.getValue("verdict").jsonPrimitive.content shouldBe "NO_MATCH"
        val beforePath = Files.createTempFile("historical-before-", ".json")
        val afterPath = Files.createTempFile("historical-after-", ".json")
        try {
            Files.writeString(beforePath,before.toString())
            Files.writeString(afterPath,after.toString())
            val output = mutableListOf<String>()
            runCli(arrayOf("audit","diff","--before",beforePath.toString(),"--after",afterPath.toString(),"--json"),
                { error("Historical diff must not construct a live catalog") },output::add) shouldBe 0
            reportJson.decodeFromString<ChangeReport>(output.single()) shouldBe diff
        } finally {
            Files.deleteIfExists(beforePath)
            Files.deleteIfExists(afterPath)
        }
    }

    test("missing historical revision and unknown application decision values still fail closed") {
        shouldThrow<IllegalArgumentException> { discoverySnapshot(JsonObject(snapshot() - "argentumCommit")) }
        val raw=snapshot()
        val result=raw.getValue("results").jsonArray.single().jsonObject
        shouldThrow<SerializationException> {
            discoverySnapshot(withResult(raw,JsonObject(result + ("verdict" to JsonPrimitive("FUTURE_VERDICT")))))
        }
    }

    test("offline benchmark keeps historical action bindings without decoding discarded SDK types") {
        val raw = snapshot()
        val revision = raw.getValue("argentumCommit").jsonPrimitive.content
        val result = discoverySnapshot(raw).report.results.single()
        val review = ReviewedBenchmark("wire-control", revision, "Bounded serialization control", "2026-12-28",
            listOf(ReviewCase("orchard", result.card, "", result.face, result.abilityPath, "EXACT", result.branch,
                result.operation, mechanicalVerdict(result), policyVerdict(result), result.contributionClassification,
                result.costOrEffect, "CONFIRMED", emptyList(), emptyMap(), "Recorded negative control", emptyList())))
        val file = Files.createTempFile("historical-benchmark-", ".json")
        val reviewFile = Files.createTempFile("historical-review-", ".json")
        try {
            Files.writeString(file, raw.toString())
            Files.writeString(reviewFile, reportJson.encodeToString(ReviewedBenchmark.serializer(), review))
            val output = mutableListOf<String>()
            runCli(arrayOf("audit", "benchmark", "--snapshot", file.toString(), "--benchmark", reviewFile.toString(), "--json"),
                { error("Historical benchmark must not load the current catalog") }, output::add) shouldBe 0
            val report = reportJson.decodeFromString<BenchmarkReport>(output.single())
            report.discoveryArgentumCommit shouldBe revision
            report.cases.single().mappingStatus shouldBe "UNIQUE_PATHWAY"
            report.cases.single().issues shouldBe emptyList()
            Files.readString(file) shouldBe raw.toString()
        } finally {
            Files.deleteIfExists(file)
            Files.deleteIfExists(reviewFile)
        }
    }
})
