package dev.mtg.assistant.scenarios

import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.Verdict
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.CommanderEvaluationReport
import dev.mtg.assistant.research.CommanderEvaluationRequest
import dev.mtg.assistant.research.CoverageAllocation
import dev.mtg.assistant.research.EvaluationPressure
import dev.mtg.assistant.research.EvaluationObjective
import dev.mtg.assistant.runCli
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.serialization.json.Json

class CommanderCoverageTest : FunSpec({
    test("matched dependency study distinguishes Krenko and independent contributions") {
        if (System.getenv("MODEL_C_CAPABILITY_DEPENDENCY") != "1") return@test
        val fixture = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/krenko-dependency-request.json")
        val request = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(fixture))
        val output = Files.createTempDirectory("commander-dependency").resolve("report.json")
        val compact = Json(labNativeJson) { encodeDefaults = false }
        try {
            runCli(arrayOf("research", "commander-evaluate", "--request", fixture.toString(), "--output", output.toString()),
                { Catalog() }, {}, { error(it) }) shouldBe 0
            val report = labNativeJson.decodeFromString<CommanderEvaluationReport>(Files.readString(output))
            println("DEPENDENCY_REPORT " + compact.encodeToString(report.copy(cells = report.cells.map { cell ->
                cell.copy(games = cell.games.map { it.copy(replay = null) })
            })))
            val variant = request.decks.last().id
            check(report.discovery.single { it.deck == variant && it.objective == EvaluationObjective.CREATURE_TOKENS }
                .findings.any { it.card == "Squee, Dubious Monarch" && it.verdict == Verdict.MATCH })
            for (cell in report.cells) {
                val run = checkNotNull(cell.coverage)
                cell.games.size shouldBe request.samples
                run.matchedBroadReproduced shouldBe request.samples
                run.referenceAttempts shouldBe run.broadAttempts + run.diagnosticAttempts + run.branchAttempts
                run.reference.take(request.samples).map { it.production } shouldBe run.broad.map { it.production }
                check(run.branchReplayAttempts < checkNotNull(run.costs).unsharedBranchReplayAttempts)
                for (path in run.broad + run.branches + run.reference) {
                    val production = checkNotNull(path.production)
                    val ledger = checkNotNull(production.dependency)
                    ledger.hits.filter { it.kind == "COMBAT" }.sumOf { it.amount } shouldBe production.opposingCombatDamage
                    check(ledger.hits.all { it.tokenBirth == null || it.tokenBirth <= it.at })
                }
            }
        } finally {
            Files.deleteIfExists(output)
            Files.deleteIfExists(output.parent)
        }
    }

    test("matched commander disruption compares native Bolt and its parked control") {
        if (System.getenv("MODEL_C_COMMANDER_RECOVERY") != "1") return@test
        val fixture = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/krenko-recovery-request.json")
        val request = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(fixture))
        val output = Files.createTempDirectory("commander-recovery").resolve("report.json")
        val compact = Json(labNativeJson) { encodeDefaults = false }
        try {
            runCli(arrayOf("research", "commander-evaluate", "--request", fixture.toString(), "--output", output.toString()),
                { Catalog() }, {}, { error(it) }) shouldBe 0
            val report = labNativeJson.decodeFromString<CommanderEvaluationReport>(Files.readString(output))
            println("RECOVERY_REPORT " + compact.encodeToString(report.copy(cells = report.cells.map { cell ->
                cell.copy(games = cell.games.map { it.copy(replay = null) })
            })))
            for (cell in report.cells) {
                val run = checkNotNull(cell.coverage)
                cell.games.size shouldBe request.samples
                run.matchedBroadReproduced shouldBe request.samples
                run.referenceAttempts shouldBe run.broadAttempts + run.diagnosticAttempts + run.branchAttempts
                run.reference.take(request.samples).map { it.production } shouldBe run.broad.map { it.production }
                check(run.branchReplayAttempts < checkNotNull(run.costs).unsharedBranchReplayAttempts)
                val evidence = run.broad.map { checkNotNull(it.production?.disruption) }
                if (cell.condition.pressure == EvaluationPressure.UNOPPOSED) check(evidence.none { it.exposure != null })
                else check(evidence.any { it.cast != null })
                for ((i, disruption) in evidence.withIndex()) {
                    disruption.exposure?.at shouldBe cell.games[i].pressure.releasedAt
                    disruption.cast?.at shouldBe cell.games[i].pressure.castAt
                    if (disruption.damage != null) disruption.settlement?.at shouldBe cell.games[i].pressure.hitAt
                    if (disruption.loss?.inBoltHitTransaction == true)
                        disruption.loss.time shouldBe disruption.settlement
                }
            }
        } finally {
            Files.deleteIfExists(output)
            Files.deleteIfExists(output.parent)
        }
    }

    test("matched producer timing compares the established Krenko list and one haste substitution") {
        if (System.getenv("MODEL_C_PRODUCER_TIMING") != "1") return@test
        val fixture = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/krenko-timing-request.json")
        val request = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(fixture))
        val output = Files.createTempDirectory("commander-timing").resolve("report.json")
        val compact = Json(labNativeJson) { encodeDefaults = false }
        try {
            runCli(arrayOf("research", "commander-evaluate", "--request", fixture.toString(), "--output", output.toString()),
                { Catalog() }, {}, { error(it) }) shouldBe 0
            val report = labNativeJson.decodeFromString<CommanderEvaluationReport>(Files.readString(output))
            println("TIMING_REPORT " + compact.encodeToString(report.copy(cells = report.cells.map { cell ->
                cell.copy(games = cell.games.map { it.copy(replay = null) })
            })))
            check(report.hasteDiscovery.getValue(request.decks.last().id).any {
                it.card == "Mass Hysteria" && it.verdict == Verdict.MATCH && it.deckEligibility == Verdict.MATCH
            })
            for (cell in report.cells) {
                val run = checkNotNull(cell.coverage)
                cell.games.size shouldBe request.samples
                run.matchedBroadReproduced shouldBe request.samples
                run.referenceAttempts shouldBe run.broadAttempts + run.diagnosticAttempts + run.branchAttempts
                run.reference.take(request.samples).map { it.production } shouldBe run.broad.map { it.production }
                check(run.branchReplayAttempts < checkNotNull(run.costs).unsharedBranchReplayAttempts)
                for (branch in run.branches) {
                    val ledger = checkNotNull(branch.production)
                    val timing = checkNotNull(ledger.timing)
                    check(timing.moments.all { it.turn <= checkNotNull(branch.endTurn) })
                    check(ledger.uses.all { it.birth <= it.at && it.turn != null })
                }
            }
        } finally {
            Files.deleteIfExists(output)
            Files.deleteIfExists(output.parent)
        }
    }

    test("creature production coverage transfers to matched Krenko gameplay") {
        if (System.getenv("MODEL_C_PRODUCTION_COVERAGE") != "1") return@test
        val fixture = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/krenko-transfer-request.json")
        val request = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(fixture))
        val catalog = Catalog()
        val directory = Files.createTempDirectory("commander-production")
        val input = directory.resolve("request.json")
        val output = directory.resolve("report.json")
        val compact = Json(labNativeJson) { encodeDefaults = false }
        try {
            var earlier: CommanderEvaluationReport? = null
            var verifiedCountedProduction = false
            var linkedCombat = false
            for (allocation in listOf(CoverageAllocation.BREADTH, CoverageAllocation.ADAPTIVE)) {
                val run = request.copy(coverage = checkNotNull(request.coverage).copy(allocation = allocation))
                Files.writeString(input, compact.encodeToString(run))
                runCli(arrayOf("research", "commander-evaluate", "--request", input.toString(), "--output", output.toString()),
                    { catalog }, {}, { error(it) }) shouldBe 0
                val report = labNativeJson.decodeFromString<CommanderEvaluationReport>(Files.readString(output))
                println("PRODUCTION_REPORT " + compact.encodeToString(report.copy(cells = report.cells.map { cell ->
                    cell.copy(games = cell.games.map { it.copy(replay = null) })
                })))
                for ((index, cell) in report.cells.withIndex()) {
                    val coverage = checkNotNull(cell.coverage)
                    cell.games.size shouldBe request.samples
                    coverage.matchedBroadReproduced shouldBe cell.games.size
                    coverage.referenceAttempts shouldBe coverage.broadAttempts + coverage.diagnosticAttempts + coverage.branchAttempts
                    coverage.reference.take(request.samples).map { it.production } shouldBe coverage.broad.map { it.production }
                    earlier?.cells?.get(index)?.coverage?.let { coverage.broad shouldBe it.broad }
                    check(coverage.branchReplayAttempts < checkNotNull(coverage.costs).unsharedBranchReplayAttempts)
                }
                val branches = report.cells.flatMap { checkNotNull(it.coverage).branches }
                check(branches.any { it.family == "ESTABLISH_COMMAND" && it.production?.establishedFromCommand?.isNotEmpty() == true })
                for (path in branches) {
                    val ledger = checkNotNull(path.production)
                    for (batch in ledger.batches.filter { it.nativeCountBeforeResolution != null }) {
                        batch.nativeCountBeforeResolution shouldBe batch.evidence.amount
                        if (ledger.commitments.any { it.stackId == batch.evidence.resolutionId && it.tapped })
                            verifiedCountedProduction = true
                    }
                    if (ledger.uses.any { it.kind == "COMBAT" &&
                        it.token.entityId in ledger.inheritedBirths[it.birth]?.tokens.orEmpty() }) linkedCombat = true
                }
                earlier = report
                Files.delete(output)
            }
            check(verifiedCountedProduction) { "A submitted tap activation must link to its native battlefield count and production." }
            check(linkedCombat) { "A branch must link a native combat hit to the exact inherited token birth." }
        } finally {
            Files.deleteIfExists(output)
            Files.deleteIfExists(input)
            Files.deleteIfExists(directory)
        }
    }

    test("compare adaptive and breadth coverage on two fresh matched Judith populations") {
        if (System.getenv("MODEL_C_COVERAGE_EFFICIENCY") != "1") return@test
        val fixture = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/judith-coverage-efficiency-request.json")
        val original = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(fixture))
        val catalog = Catalog()
        val directory = Files.createTempDirectory("commander-efficiency")
        val input = directory.resolve("request.json")
        val output = directory.resolve("report.json")
        val compact = Json(labNativeJson) { encodeDefaults = false }
        try {
            repeat(2) { batch ->
                val arms = CoverageAllocation.entries.let { if (batch == 0) it else it.reversed() }
                var earlier: CommanderEvaluationReport? = null
                for (allocation in arms) {
                    val request = original.copy(engineSeed = original.engineSeed + batch * 10_000,
                        policySeed = original.policySeed + batch * 10_000,
                        coverage = checkNotNull(original.coverage).copy(allocation = allocation))
                    Files.writeString(input, compact.encodeToString(request))
                    runCli(arrayOf("research", "commander-evaluate", "--request", input.toString(), "--output", output.toString()),
                        { catalog }, {}, { error(it) }) shouldBe 0
                    val report = labNativeJson.decodeFromString<CommanderEvaluationReport>(Files.readString(output))
                    for ((index, cell) in report.cells.withIndex()) {
                        val run = checkNotNull(cell.coverage)
                        val costs = checkNotNull(run.costs)
                        cell.games.size shouldBe request.samples
                        run.matchedBroadReproduced shouldBe cell.games.size
                        run.referenceAttempts shouldBe run.broadAttempts + run.diagnosticAttempts + run.branchAttempts
                        run.branchAttempts shouldBe run.branches.sumOf { it.attempts }
                        check(run.branchReplayAttempts < costs.unsharedBranchReplayAttempts)
                        earlier?.cells?.get(index)?.coverage?.let { run.broad shouldBe it.broad }
                    }
                    println("EFFICIENCY_REPORT " + compact.encodeToString(report.copy(cells = report.cells.map { it.copy(games = emptyList()) })))
                    earlier = report
                    Files.delete(output)
                }
            }
        } finally {
            Files.deleteIfExists(output)
            Files.deleteIfExists(input)
            Files.deleteIfExists(directory)
        }
    }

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
