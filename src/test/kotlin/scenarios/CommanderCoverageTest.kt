package dev.mtg.assistant.scenarios

import dev.mtg.assistant.Catalog
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.CommanderEvaluationReport
import dev.mtg.assistant.runCli
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.nio.file.Files
import java.nio.file.Path

class CommanderCoverageTest : FunSpec({
    test("Commander coverage reuses natural decisions and matches an independent ordinary budget") {
        if (System.getenv("MODEL_C_COMMANDER_COVERAGE") != "1") return@test
        val request = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/judith-coverage-request.json")
        val directory = Files.createTempDirectory("commander-coverage")
        val output = directory.resolve("report.json")
        try {
            runCli(arrayOf("research", "commander-evaluate", "--request", request.toString(), "--output", output.toString()),
                { Catalog() }, {}, { error(it) }) shouldBe 0
            val raw = Files.readString(output).trimEnd()
            val report = labNativeJson.decodeFromString<CommanderEvaluationReport>(raw)
            report.cells.size shouldBe 6
            for (cell in report.cells) {
                val run = checkNotNull(cell.coverage)
                cell.games.size shouldBe report.request.samples
                run.matchedBroadReproduced shouldBe cell.games.size
                run.referenceAttempts shouldBe run.broadAttempts + run.diagnosticAttempts + run.branchAttempts
                run.branchAttempts shouldBe run.branches.sumOf { it.attempts }
                check(run.branches.map { it.engineSeed }.distinct().size > 1)
                check(run.branches.any { it.family?.startsWith("ESTABLISH_") == true })
                check(run.branches.any { it.family == "PAYMENT" })
                check(run.branches.all { it.actions.size == it.attempts && it.prefix > 0 })
            }
            println("COVERAGE_REPORT " + raw)
        } finally {
            Files.deleteIfExists(output)
            Files.deleteIfExists(directory)
        }
    }
})
