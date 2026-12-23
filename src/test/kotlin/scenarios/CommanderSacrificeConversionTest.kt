package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.Verdict
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random

private val opportunityJson = Json(labNativeJson) { encodeDefaults = false }

private data class OpportunitySite(val condition: EvaluationCondition, val seed: Long, val kind: String,
    val checkpoint: GameplayCheckpoint, val quote: SacrificeQuote)

@Serializable
private data class OpportunitySuffix(val label: String, val seed: Long?, val attempts: Int, val actions: List<GameAction>,
    val stop: String, val failure: String?, val digest: String, val receipt: SacrificeConversion)

@Serializable
private data class OpportunityComparison(val condition: EvaluationPressure, val seed: Long, val policy: Long,
    val kind: String, val prefix: Int, val turn: Int, val digest: String, val localAttempts: Int, val sampledAttempts: Int,
    val localNs: Long, val sampledNs: Long, val replayNs: Long, val local: List<OpportunitySuffix>,
    val sampled: List<OpportunitySuffix>)

private fun compareOpportunity(site: OpportunitySite, runner: NativeGameplay, game: GameplayRequest, policy: Long,
    scope: SacrificeRelationships, matches: Map<EvaluationObjective, Set<String>>) {
    val localMark = System.nanoTime()
    val root = site.checkpoint
    val start = root.start
    val (focal, opponent) = start.players
    val prefix = root.submissions
    val offers = runner.rootOffers(start.copy(state = root.state))
    val quotes = sacrificeQuotes(root.state, offers, focal)
    val first = quotes.first { it.payer == site.quote.payer && it.action.sourceId == site.quote.action.sourceId &&
        it.action.abilityId == site.quote.action.abilityId }
    // Hold the first source fixed while testing alternative targets and a distinct eligible payment.
    val related = quotes.filter { it.action.sourceId == first.action.sourceId && it.action.abilityId == first.action.abilityId }
    val targetChoices = first.completions()
    val chosenTargets = listOfNotNull(
        targetChoices.firstOrNull { it.targets.singleOrNull() == ChosenTarget.Player(opponent) },
        targetChoices.firstOrNull { it.targets.singleOrNull() == ChosenTarget.Permanent(first.payer.entityId) },
        targetChoices.firstOrNull { it.targets.singleOrNull() == ChosenTarget.Player(focal) },
        targetChoices.first()
    ).distinct().take(3)
    val alternatePayer = related.firstOrNull { it.payer != first.payer }?.completions()?.first()
    val alternateOutlet = quotes.firstOrNull { it.action.sourceId != first.action.sourceId && it.payer == first.payer }
        ?.completions()?.first()
    val actions = chosenTargets + listOfNotNull(alternatePayer, alternateOutlet) + PassPriority(focal)
    val records = mutableListOf<Pair<Long?, Trajectory>>()
    val local = LocalNative(runner, start, 12)
    fun observer() = SacrificeConversionObserver(focal, scope).also { it.offers(prefix + 1, root.state, offers, runner, verifyOpening = false) }
    val exact = actions.mapIndexed { index, action ->
        val tracking = observer()
        val attribution = EvaluationAttribution(focal, opponent, matches)
        val completionRandom = Random(1_573_000L)
        var path = LocalPath(root.state)
        var next = action
        do {
            val before = path.state
            path = local.submit(path, next)
            val at = prefix + path.rows.size
            val row = path.rows.last()
            attribution.observe(at, row, before, path.state)
            tracking.observe(at, row, before, path.state, attribution.realizedAt(at))
            if (path.rejected || path.rows.size == 12 || path.state.gameOver) break
            val decision = path.state.pendingDecision
            next = if (decision != null) {
                NativeSampling.decision(decision, completionRandom, expanded = true, optionDecisions = true,
                    nativeManaColor = true).action ?: break
            } else {
                if (path.state.stack.isEmpty()) break
                PassPriority(path.state.priorityPlayerId ?: break)
            }
        } while (true)
        val stop = when {
            path.rejected -> "REJECTED"
            path.state.gameOver -> "TERMINAL"
            path.state.pendingDecision != null -> "PENDING"
            path.state.stack.isNotEmpty() -> "STACK_OPEN"
            else -> "ISOLATED"
        }
        val failure = (path.rows.last().outcome as? Outcome.Rejected)?.reason?.message ?: path.state.pendingDecision?.kind()
        val record = Trajectory(stop, path.state, root.records + path.rows, root.first, failure, 0.0, null, null)
        records += null to record
        OpportunitySuffix("local ${index + 1}", null, path.rows.size, path.rows.mapNotNull(StepRecord::submission),
            stop, failure, stateDigest(path.state), tracking.result(prefix + path.rows.size))
    }
    val localNs = System.nanoTime() - localMark
    val sampleMark = System.nanoTime()
    val ledger = GameplayMetrics()
    val sampled = buildList {
        while (ledger.submitted < local.submissions && size < local.submissions + 6) {
            val suffix = 1_575_000L + size
            val fork = root.fork(suffix)
            val tracking = observer()
            val attribution = EvaluationAttribution(focal, opponent, matches)
            val left = minOf(12, local.submissions - ledger.submitted)
            val result = runner.advance(fork, game.turns, Long.MAX_VALUE, ledger,
                checkpointAfterSubmissions = prefix + left,
                observeTransaction = { row, before, after ->
                    attribution.observe(fork.submissions, row, before, after)
                    tracking.observe(fork.submissions, row, before, after, attribution.realizedAt(fork.submissions))
                })
            val rows = result.steps.drop(prefix).mapNotNull(StepRecord::submission)
            records += suffix to result
            add(OpportunitySuffix("ordinary", suffix, rows.size, rows, result.stop, result.failure,
                stateDigest(result.state), tracking.result(fork.submissions)))
        }
    }
    val sampleNs = System.nanoTime() - sampleMark
    val replayMark = System.nanoTime()
    records.forEachIndexed { index, (suffix, result) ->
        runner.trace(start, result, index, site.seed, policy, prefix, BranchLineage(index, suffix)).replayed shouldBe true
    }
    println("CONVERSION_ROOT " + opportunityJson.encodeToString(OpportunityComparison(site.condition.pressure,
        site.seed, policy, site.kind, prefix, root.state.turnNumber, stateDigest(root.state),
        local.submissions, ledger.submitted, localNs, sampleNs, System.nanoTime() - replayMark, exact, sampled)))
}

class CommanderSacrificeConversionTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("track bounded sacrifice opportunities and compare isolated and sampled continuations") {
        val mode = System.getenv("MODEL_C_OPPORTUNITY_CONVERSION")
        if (mode !in setOf("pilot", "1")) return@test
        val pilot = mode == "pilot"
        val fixture = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/commander-resistance-request.json")
        val original = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(fixture))
        val deck = original.decks.single { it.id == "judith-sacrifice" }
        val request = original.copy(decks = listOf(deck), engineSeed = if (pilot) 473000 else 475000,
            policySeed = if (pilot) 483000 else 485000, samples = if (pilot) 3 else 8, turns = 32, actions = 1350,
            secondsPerCell = 60, replaysPerCell = 1, sacrificeConversion = true)
        val scope = SacrificeRelationships((listOf(deck.commander) + deck.library).distinct().map(catalog.registry::requireCard))
        val sites = linkedMapOf<Pair<EvaluationPressure, String>, OpportunitySite>()
        val started = System.nanoTime()
        val report = evaluateCommanderDecks(catalog, request, System.getProperty("assistant.applicationRevision") ?: "study") {
                condition, seed, checkpoint, state, quotes ->
            if (!pilot && state.turnNumber in 6..29 && state.stack.isEmpty() &&
                checkpoint.submissions + 12 < request.actions) {
                fun capture(kind: String, quote: SacrificeQuote?) {
                    if (quote == null) return
                    val key = condition.pressure to kind
                    if (key in sites || sites.values.any { it.condition == condition && it.seed == seed &&
                            it.checkpoint.submissions == checkpoint.submissions }) return
                    sites[key] = OpportunitySite(condition, seed, kind, checkpoint.capturePriority(state, seed, 0), quote)
                }
                val focal = checkpoint.start.players.first()
                val board = state.controlledBattlefield(focal)
                capture("compatible responder", quotes.firstOrNull {
                    Verdict.MATCH in scope.responses(state, focal, it, board).values
                })
                capture("target alternatives", quotes.firstOrNull { it.targets.size > 1 })
            }
        }
        val broadNs = System.nanoTime() - started
        report.cells.sumOf { it.games.size } shouldBe request.samples * request.conditions.size
        if (pilot) {
            val plain = evaluateCommanderDecks(catalog, request.copy(samples = 1, sacrificeConversion = false), "study")
            report.cells.zip(plain.cells).forEach { (instrumented, unchanged) ->
                instrumented.games.first().copy(sacrificeConversion = null) shouldBe unchanged.games.single()
            }
        }
        println("CONVERSION_BROAD " + opportunityJson.encodeToString(report))
        println("CONVERSION_TIME $broadNs")
        if (!pilot) {
            val matches = report.discovery.associate { row ->
                row.objective to row.findings.filter { it.verdict == Verdict.MATCH }.map { it.card }.toSet()
            }
            for (site in sites.values) {
                val gameplay = commanderGameplayRequest(deck, site.condition, request.turns, request.actions)
                val services = nativeResearchServices(gameplayDefinitions(catalog, gameplay))
                val runner = commanderGameplay(gameplay, services, CommanderPressure(site.condition, services))
                compareOpportunity(site, runner, gameplay, request.policySeed + site.seed - request.engineSeed, scope, matches)
            }
        }
    }
})
