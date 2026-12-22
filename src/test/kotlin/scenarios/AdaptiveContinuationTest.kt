package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random

private const val warmDepth = 6
private const val depthCap = 144

private data class Opening(val name: String, val actions: List<GameAction>)
private data class ContinuationLane(val opening: Opening, val seed: Long, var cursor: GameplayCheckpoint,
    val contribution: ContinuationContribution, var result: Trajectory? = null)

@Serializable
private enum class ContinuationAllocationArm { FIXED, RANDOM, ADAPTIVE }

@Serializable
private data class AllocationReceipt(val method: ContinuationAllocationArm, val planned: Int, val attempts: Int, val accepted: Int,
    val warmup: Int, val offerNs: Long, val processNs: Long, val allocationNs: Long, val elapsedNs: Long,
    val replayNs: Long, val selections: Map<String, Int>, val paths: List<ContinuationReceipt>)

@Serializable
private data class ContinuationReceipt(val opening: String, val seed: Long, val actions: List<GameAction>,
    val rejectedAt: List<Int>, val warmDigest: String, val stop: String, val failure: String?, val digest: String,
    val stack: List<EntityId>, val frontier: String?, val replacementPresent: Boolean, val observations: List<ContributionObservation>,
    val losses: List<EntityId>, val life: List<Int>)

@Serializable
private data class ContinuationRootReceipt(val candidate: String, val dose: TokenDose, val context: String, val seed: Long,
    val policy: Long, val prefix: Int, val token: EntityId, val pressure: EntityId?, val digest: String,
    val preparationNs: Long, val rounds: List<AllocationReceipt>)

private fun openings(root: JsonObject, token: EntityId): List<Opening> {
    val paths = root.getValue("local").jsonObject.getValue("paths").jsonArray.map { it.jsonObject }
    fun actions(label: String) = paths.filter { it.getValue("arm").jsonPrimitive.content == label }.map { path ->
        path.getValue("actions").jsonArray.map { labNativeJson.decodeFromJsonElement<GameAction>(it) }
    }
    val outlet = actions("outlet").map { it.first() as ActivateAbility }
    return buildList {
        add(Opening("ordinary", emptyList()))
        add(Opening("pass", actions("pass").single().take(1)))
        val player = outlet.first { it.targets.singleOrNull() == ChosenTarget.Player(EntityId("e1")) }
        add(Opening("opponent outlet", listOf(player)))
        val self = outlet.first { it.targets.singleOrNull() == ChosenTarget.Permanent(token) }
        add(Opening("self outlet", listOf(self)))
        actions("mana").singleOrNull()?.let { add(Opening("mana", it.take(1))) }
        actions("direct-cast").singleOrNull()?.let { add(Opening("direct cast", it.take(1))) }
        actions("mana-cast").singleOrNull()?.let { add(Opening("mana then cast", it.take(2))) }
    }
}

private fun allocate(method: ContinuationAllocationArm, runner: NativeGameplay, request: GameplayRequest, root: GameplayCheckpoint,
    token: EntityId, pressure: EntityId?, engineSeed: Long, policy: Long, choices: List<Opening>, replicates: Int,
    fixedDepth: Int): AllocationReceipt {
    val mark = System.nanoTime()
    val metrics = GameplayMetrics()
    val selections = linkedMapOf<String, Int>()
    val prefix = root.submissions
    val (focal, opponent) = root.start.players
    val visit = checkNotNull(root.state.objectRef(token))
    val lanes = choices.flatMap { opening ->
        List(replicates) { repeat ->
            // Match ordinary policy seeds over openings as well as over allocation arms.
            val suffix = engineSeed + 1_000_000L + repeat * 131L
            ContinuationLane(opening, suffix, root.fork(suffix), ContinuationContribution(visit, pressure, focal, opponent))
        }
    }
    fun ContinuationLane.depth() = cursor.submissions - prefix
    fun ContinuationLane.open() = result?.stop == "DECISION_CHECKPOINT" && depth() < depthCap
    fun ContinuationLane.play(steps: Int, action: GameAction? = null) {
        val current = if (result == null) cursor else cursor.fork()
        cursor = current
        result = runner.advance(current, request.turns, Long.MAX_VALUE, metrics, firstSubmission = action,
            checkpointAfterSubmissions = current.submissions + steps,
            observeTransaction = { row, before, after ->
                contribution.observe(current.submissions - prefix, row, before, after)
            })
    }
    for (lane in lanes) {
        for (action in lane.opening.actions) {
            if (lane.result != null && !lane.open()) break
            lane.play(1, action)
        }
        if (lane.result == null || lane.open()) lane.play(warmDepth - lane.depth())
    }
    val warmup = metrics.submitted
    val warmDigests = lanes.map { stateDigest(it.cursor.state) }
    val budget = warmup + lanes.count { it.open() } * (fixedDepth - warmDepth)
    val random = Random(engineSeed + 2_000_000L)
    var bursts = 0
    var allocationNs = 0L
    while (metrics.submitted < budget) {
        val selectionMark = System.nanoTime()
        val live = lanes.filter { it.open() }
        if (live.isEmpty()) break
        val lane = when (method) {
            ContinuationAllocationArm.FIXED -> live.minBy { it.depth() }
            ContinuationAllocationArm.RANDOM -> live.random(random)
            ContinuationAllocationArm.ADAPTIVE -> {
                val mechanicallyOpen = if (bursts % 3 == 2) emptyList() else live.filter {
                    it.contribution.frontier(it.cursor.state) != null
                }
                (mechanicallyOpen.ifEmpty { live }).random(random)
            }
        }
        selections.count(lane.contribution.frontier(lane.cursor.state) ?: "other")
        allocationNs += System.nanoTime() - selectionMark
        lane.play(minOf(warmDepth, budget - metrics.submitted, depthCap - lane.depth()))
        bursts++
    }
    val elapsedNs = System.nanoTime() - mark
    val replayMark = System.nanoTime()
    val paths = lanes.mapIndexed { index, lane ->
        val result = checkNotNull(lane.result)
        check(result.steps.take(prefix) == root.records)
        runner.trace(root.start, result, index, engineSeed, policy, prefix, BranchLineage(index, lane.seed)).replayed shouldBe true
        val rows = result.steps.drop(prefix).filter { it.submission != null }
        val live = lane.open()
        val stop = when {
            live -> "BUDGET"
            result.stop == "DECISION_CHECKPOINT" -> "DEPTH_CAP"
            else -> result.stop
        }
        ContinuationReceipt(lane.opening.name, lane.seed, rows.map { checkNotNull(it.submission) },
            rows.mapIndexedNotNull { at, row -> (at + 1).takeIf { row.outcome is Outcome.Rejected } },
            warmDigests[index], stop, result.failure, stateDigest(result.state), result.state.stack,
            lane.contribution.frontier(result.state), result.state.isCurrentObject(visit), lane.contribution.observations,
            rows.flatMap { it.events }.filterIsInstance<PlayerLostEvent>().map { it.playerId },
            root.start.players.map(result.state::life))
    }
    metrics.submitted shouldBe paths.sumOf { it.actions.size }
    return AllocationReceipt(method, budget, metrics.submitted, metrics.accepted, warmup, metrics.enumerationNs,
        metrics.processNs, allocationNs, elapsedNs, System.nanoTime() - replayMark, selections, paths)
}

class AdaptiveContinuationTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("compare matched native continuations around linked contributions") {
        val mode = System.getenv("MODEL_C_ADAPTIVE_CONTINUATION")
        if (mode !in listOf("pilot", "1")) return@test
        val pilot = mode == "pilot"
        val receipt = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/contextual-card-substitution-receipt.json")
        val former = Json.parseToJsonElement(Files.readString(receipt)).jsonObject
        val roots = former.getValue("roots").jsonArray.map { it.jsonObject }.filter {
            val context = it.getValue("context").jsonPrimitive.content
            context == "PRESSURE" || (context == "TIGHT_MAIN" && it.getValue("dose").jsonPrimitive.content == "PASSIVE")
        }
        roots.size shouldBe 3
        for ((index, old) in roots.withIndex()) {
            val started = System.nanoTime()
            val candidate = old.getValue("candidate").jsonPrimitive.content
            val tokenName = if (candidate == "Carrier Thrall") "Eldrazi Scion Token" else "Zombie Token"
            val context = old.getValue("context").jsonPrimitive.content
            val dose = TokenDose.valueOf(old.getValue("dose").jsonPrimitive.content)
            val token = labNativeJson.decodeFromJsonElement<EntityId>(old.getValue("token"))
            val prefix = old.getValue("prefix").jsonPrimitive.int
            val engineSeed = old.getValue("seed").jsonPrimitive.long
            val policy = engineSeed + 10_000L
            val request = tokenPressurePopulation(candidate)
            val services = nativeResearchServices(gameplayDefinitions(catalog, request))
            val runner = substitutionGameplay(services, request, dose, tokenName)
            val start = runner.start(engineSeed)
            val root = runner.checkpoint(start, policy, GameplayMetrics(), retain = true, branchable = true)
            runner.advance(root, request.turns, Long.MAX_VALUE, GameplayMetrics(),
                checkpointAfterSubmissions = prefix).stop shouldBe "DECISION_CHECKPOINT"
            val digest = stateDigest(root.state)
            digest shouldBe old.getValue("digest").jsonPrimitive.content
            val pressure = dose.parked(start)?.takeIf { it in root.state.stack }
            val choices = openings(old, token)
            val preparationNs = System.nanoTime() - started
            // Rotate method order across the three roots to reduce consistent warm-up order effects.
            val order = ContinuationAllocationArm.entries.drop(index) + ContinuationAllocationArm.entries.take(index)
            val rounds = order.map { method ->
                allocate(method, runner, request, root, token, pressure, engineSeed, policy, choices, if (pilot) 1 else 3,
                    if (pilot) 12 else 36)
            }.sortedBy { it.method }
            rounds.map { it.planned }.distinct().size shouldBe 1
            val fixed = rounds.first()
            for (round in rounds) {
                if (context == "TIGHT_MAIN") {
                    round.paths.filter { it.opening == "direct cast" }.forEach { it.rejectedAt shouldBe listOf(1) }
                    round.paths.filter { it.opening == "mana then cast" }.forEach {
                        check(it.observations.any { event -> event.chain == "Scion-paid outlet established" })
                    }
                }
                round.paths.map { it.warmDigest } shouldBe fixed.paths.map { it.warmDigest }
                round.paths.zip(fixed.paths).forEach { (lane, reference) ->
                    val shared = minOf(lane.actions.size, reference.actions.size)
                    lane.actions.take(shared) shouldBe reference.actions.take(shared)
                }
            }
            stateDigest(root.state) shouldBe digest
            println("ADAPT_ROOT " + labNativeJson.encodeToString(ContinuationRootReceipt(candidate, dose, context,
                engineSeed, policy, prefix, token, pressure, digest, preparationNs, rounds)))
        }
    }
})
