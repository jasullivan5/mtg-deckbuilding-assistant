package dev.mtg.assistant.discovery

import dev.mtg.assistant.Catalog
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.system.measureNanoTime

private data class NativeRoute(val path: ConstructionPath, val mechanic: ConstructionMechanic)

private fun ResultEvidence.constructionKey() = NativeRoute(ConstructionPath(card, face, actionId, abilityPath), when (branch) {
    Contribution.CREATE_CREATURE_TOKEN -> ConstructionMechanic.TOKEN
    Contribution.COUNTER_PLACEMENT -> ConstructionMechanic.PLACEMENT
    Contribution.COUNTER_MODIFICATION -> ConstructionMechanic.PLACEMENT_CHANGE
    Contribution.CHARACTERISTIC_MODIFICATION -> ConstructionMechanic.STAT
    Contribution.KEYWORD_MODIFICATION -> ConstructionMechanic.KEYWORD
    Contribution.CREATURE_CHARACTERISTIC_STATE -> when (checkNotNull(creatureState).route) {
        CreatureStateRoute.TOKEN -> ConstructionMechanic.TOKEN
        CreatureStateRoute.GRAVEYARD_ARRIVAL -> ConstructionMechanic.ARRIVAL
        CreatureStateRoute.STAT_INCREASE -> ConstructionMechanic.STAT
        CreatureStateRoute.COUNTER_PLACEMENT -> ConstructionMechanic.PLACEMENT
        CreatureStateRoute.EXISTING_CREATURE, CreatureStateRoute.ENTERING_CREATURE -> ConstructionMechanic.DEPENDENCY
    }
    else -> error("Unexpected family $branch")
})

private class ResultsCensus {
    private val cards = sortedMapOf<String, Int>()
    private val byMechanic = sortedMapOf<String, Int>()
    fun add(totalCards: Int, rows: List<Pair<NativeRoute, Verdict>>) {
        val found = rows.groupBy { it.first.path.card }
        cards.merge("UNEXAMINED", totalCards - found.size, Int::plus)
        for (routes in found.values) cards.merge(any(routes.map { it.second }).name, 1, Int::plus)
        for ((route, verdict) in rows) byMechanic.merge("${route.mechanic}/$verdict", 1, Int::plus)
    }
    override fun toString() = "cards=$cards paths=$byMechanic"
}

private class QuestionComparison {
    val experimental = ResultsCensus()
    val production = ResultsCensus()
    val differences = sortedMapOf<String, Int>()
    private val examples = sortedMapOf<String, MutableList<String>>()
    var prototypeNanos = 0L
    var productionNanos = 0L

    private fun count(kind: String, example: String) {
        differences.merge(kind, 1, Int::plus)
        val sample = examples.getOrPut(kind) { mutableListOf() }
        if (sample.size < 3) sample += example
    }

    fun compare(studied: List<ConstructionFinding>, reference: List<ResultEvidence>, catalog: Catalog) {
        val actual = studied.groupBy { NativeRoute(it.route.path, it.route.mechanic) }
        val expected = reference.groupBy { it.constructionKey() }
        for (key in actual.keys + expected.keys) {
            val rows = actual[key].orEmpty()
            val oldRows = expected[key].orEmpty()
            val label = "${key.path.card}/${key.path.face}/${key.path.action}/${key.path.path}"
            for (native in (rows.map { it.route.native } + oldRows.map { it.nativeOperation }).distinct()) {
                val current = rows.filter { it.route.native == native }
                val previous = oldRows.filter { it.nativeOperation == native }
                if (current.size > 1 || previous.size > 1) count("repeated-path/native", label)
                for ((finding, other) in current.zip(previous)) {
                    if (finding.verdict == other.verdict) count("same-path-verdict", label)
                    else count("${key.mechanic}: ${other.verdict} -> ${finding.verdict}", label)
                    if (!other.prerequisites.toSet().containsAll(finding.route.prerequisites))
                        count("prerequisite-difference", label)
                    if (other.prerequisites.toSet() != finding.route.prerequisites.toSet())
                        count("production-or-study-only-prerequisites", label)
                    if (other.provenance != catalog.provenance(key.path.card) || other.sourceReferences.isEmpty())
                        count("provenance-difference", label)
                    for ((studyStage, productionStage) in listOf("recipient" to "counter-recipient",
                        "recipient" to "characteristic-recipient", "placement-context" to "placement-context",
                        "crossing" to "same-creature-crossing", "entrant-power" to "entrant-base-threshold")) {
                        val ours = finding.decisions.firstOrNull { it.stage == studyStage }
                        val theirs = other.decisions.firstOrNull { it.stage == productionStage }
                        if (ours != null && theirs != null && ours.verdict != theirs.verdict)
                            count("$productionStage: ${theirs.verdict} -> ${ours.verdict}", label)
                    }
                }
                repeat((current.size - previous.size).coerceAtLeast(0)) { count("study-only ${key.mechanic}", label) }
                repeat((previous.size - current.size).coerceAtLeast(0)) { count("production-only ${key.mechanic}", label) }
            }
            if (rows.isNotEmpty() && oldRows.isNotEmpty() &&
                rows.map { it.route.native }.toSet() != oldRows.map { it.nativeOperation }.toSet()) count("native-variant-difference", label)
        }
        val a = studied.filter { it.verdict == Verdict.MATCH }.map { it.route.path.card }.toSet()
        val b = reference.filter { it.verdict == Verdict.MATCH }.map { it.card }.toSet()
        for (card in a - b) count("study-only matched card", card)
        for (card in b - a) count("production-only matched card", card)
    }

    fun summary() = buildString {
        appendLine("Study: $experimental")
        appendLine("Comparator: $production")
        appendLine("Difference counters: $differences")
        for ((kind, sample) in examples) if (kind != "same-path-verdict") appendLine("$kind examples: ${sample.joinToString()}")
        appendLine("Study evaluation ms=${prototypeNanos / 1_000_000}; production evaluation and report projection ms=${productionNanos / 1_000_000}")
    }
}

/** Run explicitly. The normal suite exercises ObjectiveConstructionTest without a catalog sweep. */
class ObjectiveConstructionCatalogTest : FunSpec({
    val output = System.getProperty("objectiveConstructionOutput")
    test("compare independently constructed questions over exact production populations").config(enabled = output != null, timeout = kotlin.time.Duration.parse("20m")) {
        val catalog = Catalog()
        val heap = ManagementFactory.getMemoryMXBean()
        val maxHeap = Runtime.getRuntime().maxMemory()
        maxHeap shouldBe 1_073_741_824L
        val receipt = StringBuilder("engine=$ARGENTUM_SHA; maxHeapBytes=$maxHeap\n")
        for (commander in listOf("Kenrith, the Returned King", "Judith, the Scourge Diva")) {
            val population = discoveryPopulation(catalog, commander)
            val input = population.eligible.filterNot { it.typeLine.isBasicLand }
            val hash = MessageDigest.getInstance("SHA-256").digest(input.joinToString("\n") {
                "${it.name}|${it.setCode}|${it.metadata.collectorNumber}"
            }.toByteArray()).joinToString("") { "%02x".format(it) }
            val comparisons = constructionQuestions.associate { it.key to QuestionComparison() }
            val routes = ConstructionRoutes(catalog)
            var extraction = 0L
            var projection = 0L
            var sampledHeap = 0L
            for (batch in input.chunked(384)) {
                val expanded: PathwayExtractor
                val counters: PathwayExtractor
                val keywords: PathwayExtractor
                val plain: PathwayExtractor
                extraction += measureNanoTime {
                    expanded = FocusedExtraction.COUNTERS.extract(batch,
                        inspectKeywordRecipients = true, inspectCharacteristicStates = true)
                    counters = FocusedExtraction.COUNTERS.extract(batch)
                    keywords = FocusedExtraction.STANDARD.extract(batch, inspectKeywordRecipients = true)
                    plain = FocusedExtraction.STANDARD.extract(batch)
                }
                val projected: List<ConstructionRoute>
                projection += measureNanoTime { projected = routes.extract(expanded) }
                for (question in constructionQuestions) {
                    val comparison = comparisons.getValue(question.key)
                    val results: List<ConstructionFinding>
                    comparison.prototypeNanos += measureNanoTime { results = question.evaluate(projected) }
                    comparison.experimental.add(batch.size, results.map { NativeRoute(it.route.path, it.route.mechanic) to it.verdict })
                    val config = question.equivalent ?: continue
                    val comparator = when (config) {
                        is FocusedConfiguration.Tokens -> plain
                        is FocusedConfiguration.Keywords -> keywords
                        is FocusedConfiguration.CreatureState -> expanded
                        else -> counters
                    }
                    val previous: List<ResultEvidence>
                    comparison.productionNanos += measureNanoTime {
                        previous = evaluateFocused(catalog, population, batch, config.family.id, scopedEvidence = true,
                            extracted = comparator, configuration = config).results
                    }
                    comparison.production.add(batch.size, previous.map { it.constructionKey() to it.verdict })
                    comparison.compare(results, previous, catalog)
                    sampledHeap = maxOf(sampledHeap, heap.heapMemoryUsage.used)
                }
            }
            receipt.appendLine("\n$commander: ${input.size} physical cards, populationSha256=$hash")
            receipt.appendLine("Extraction (four passes) ms=${extraction / 1_000_000}; study adaptation ms=${projection / 1_000_000}; sampledHeapBytes=$sampledHeap")
            for (question in constructionQuestions) {
                val comparison = comparisons.getValue(question.key)
                receipt.appendLine("\n${question.key}")
                receipt.append(comparison.summary())
                (comparison.differences["native-variant-difference"] ?: 0) shouldBe 0
                (comparison.differences["provenance-difference"] ?: 0) shouldBe 0
            }
        }
        val path = Path.of(checkNotNull(output))
        Files.createDirectories(path.parent)
        Files.writeString(path, receipt.toString())
    }
})
