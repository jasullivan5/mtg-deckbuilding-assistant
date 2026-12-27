package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.core.Color
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.Verdict
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import dev.mtg.assistant.scenarioDriver
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random

private val opportunityJson = Json(labNativeJson) { encodeDefaults = false }

internal data class OpportunitySite(val condition: EvaluationCondition, val seed: Long, val kind: String,
    val checkpoint: GameplayCheckpoint, val quote: SacrificeQuote?, val deck: String? = null, val slot: String? = null,
    val cast: CastSpell? = null, val slotIsOutlet: Boolean = false)

@Serializable
private data class OpportunitySuffix(val label: String, val seed: Long?, val attempts: Int, val actions: List<GameAction>,
    val stop: String, val failure: String?, val digest: String, val receipt: SacrificeConversion,
    val damage: List<OpportunityDamage>, val moves: List<OpportunityMove>, val slotAfter: OpportunitySlot? = null)

@Serializable
private data class OpportunitySlot(val entity: EntityId, val zone: Zone?, val power: Int?, val toughness: Int?)

private fun GameState.slotState(id: EntityId) = OpportunitySlot(id, logicalZone(id)?.zoneType,
    projectedState.getPower(id), projectedState.getToughness(id))

@Serializable
private data class OpportunityDamage(val at: Int, val source: EntityId?, val sourceName: String?, val target: EntityId,
    val targetName: String?, val amount: Int, val combat: Boolean)

@Serializable
private data class OpportunityMove(val at: Int, val entity: EntityId, val from: Zone?, val to: Zone,
    val sacrificed: Boolean)

@Serializable
private data class OpportunityComparison(val condition: EvaluationPressure, val seed: Long, val policy: Long,
    val kind: String, val prefix: Int, val turn: Int, val digest: String, val localAttempts: Int, val sampledAttempts: Int,
    val localNs: Long, val sampledNs: Long, val replayNs: Long, val local: List<OpportunitySuffix>,
    val sampled: List<OpportunitySuffix>, val isolatedNs: Long, val isolatedAttempts: Int,
    val isolated: List<OpportunitySuffix>, val deck: String? = null, val slotBefore: OpportunitySlot? = null)

private data class OpportunityPath(val path: LocalPath, val states: List<GameState> = emptyList()) {
    fun submit(native: LocalNative, action: GameAction): OpportunityPath {
        val next = native.submit(path, action)
        return OpportunityPath(next, states + next.state)
    }
}

private fun OpportunityPath.complete(native: LocalNative, random: Random,
    fork: ((OpportunityPath, PendingDecision) -> List<OpportunityPath>?)? = null): List<OpportunityPath> {
    var cursor = this
    while (true) {
        val (state, rows) = cursor.path
        if (cursor.path.rejected || rows.size == 12 || state.gameOver) break
        val decision = state.pendingDecision
        val next = if (decision != null) {
            fork?.invoke(cursor, decision)?.let { return it }
            NativeSampling.decision(decision, random, expanded = true, optionDecisions = true,
                nativeManaColor = true).action ?: break
        } else {
            if (state.stack.isEmpty()) break
            PassPriority(state.priorityPlayerId ?: break)
        }
        cursor = cursor.submit(native, next)
    }
    return listOf(cursor)
}

private fun opportunitySuffix(label: String, seed: Long?, rows: List<StepRecord>, stop: String, failure: String?,
    state: GameState, receipt: SacrificeConversion, prefix: Int, slot: EntityId?): OpportunitySuffix {
    val damage = mutableListOf<OpportunityDamage>()
    val moves = mutableListOf<OpportunityMove>()
    for ((index, row) in rows.withIndex()) for (event in row.events) {
        val at = prefix + index + 1
        when (event) {
            is DamageDealtEvent -> damage += OpportunityDamage(at, event.sourceId, event.sourceName, event.targetId,
                event.targetName, event.amount, event.isCombatDamage)
            is ZoneChangeEvent -> if (event.isBattlefieldDeparture || event.toZone == Zone.COMMAND) {
                moves += OpportunityMove(at, event.entityId, event.fromZone, event.toZone, event.wasSacrificed)
            }
            else -> Unit
        }
    }
    return OpportunitySuffix(label, seed, rows.size, rows.mapNotNull(StepRecord::submission), stop, failure,
        stateDigest(state), receipt, damage, moves, slot?.let(state::slotState))
}

internal fun compareOpportunity(site: OpportunitySite, runner: NativeGameplay, game: GameplayRequest, policy: Long,
    scope: SacrificeRelationships, matches: Map<EvaluationObjective, Set<String>>, initialTargetsInNativeOrder: Boolean = false) {
    val localMark = System.nanoTime()
    val root = site.checkpoint
    val start = root.start
    val (focal, opponent) = start.players
    val prefix = root.submissions
    val slot = site.cast?.cardId ?: site.slot?.let { name ->
        root.state.controlledBattlefield(focal).singleOrNull { root.state.cardName(it) == name }
    }
    val offers = runner.rootOffers(start.copy(state = root.state))
    fun payments(first: SacrificeQuote, quotes: List<SacrificeQuote>): List<GameAction> {
        val targetChoices = first.completions()
        val chosenTargets = if (initialTargetsInNativeOrder) targetChoices.take(2) else listOfNotNull(
            targetChoices.firstOrNull { it.targets.singleOrNull() == ChosenTarget.Player(opponent) },
            targetChoices.firstOrNull { it.targets.singleOrNull() == ChosenTarget.Permanent(first.payer.entityId) },
            targetChoices.firstOrNull { it.targets.singleOrNull() == ChosenTarget.Player(focal) },
            targetChoices.first()
        ).distinct().take(3)
        val alternatePayer = quotes.firstOrNull { it.action.sourceId == first.action.sourceId &&
            it.action.abilityId == first.action.abilityId && it.payer != first.payer }?.completions()?.first()
        val alternateOutlet = quotes.firstOrNull { it.action.sourceId != first.action.sourceId && it.payer == first.payer }
            ?.completions()?.first()
        return chosenTargets + listOfNotNull(alternatePayer, alternateOutlet)
    }
    val records = mutableListOf<Pair<Long?, Trajectory>>()
    val local = LocalNative(runner, start, 12)
    fun observer() = SacrificeConversionObserver(focal, scope).also {
        if (site.cast == null) it.offers(prefix + 1, root.state, offers, runner, verifyOpening = false)
    }
    fun collect(native: LocalNative, downstream: Boolean): List<OpportunitySuffix> {
        val beginning = OpportunityPath(LocalPath(root.state))
        val cast = site.cast
        val setup = cast?.let { beginning.submit(native, it).complete(native, Random(1_573_000L)).single() }
        val boundary = setup?.path?.state ?: root.state
        val boundaryOffers = when {
            setup == null -> offers
            setup.path.rejected || boundary.priorityPlayerId != focal || boundary.stack.isNotEmpty() ||
                setup.path.rows.size == 12 || boundary.logicalZone(checkNotNull(cast).cardId)?.zoneType != Zone.BATTLEFIELD -> emptyList()
            else -> native.offers(boundary)
        }
        val quotes = sacrificeQuotes(boundary, boundaryOffers, focal)
        val slotQuotes = quotes.filter { if (site.slotIsOutlet) it.action.sourceId == slot else it.payer.entityId == slot }
        val first = site.quote?.let { captured -> quotes.first {
            it.payer == captured.payer && it.action.sourceId == captured.action.sourceId && it.action.abilityId == captured.action.abilityId
        } } ?: slotQuotes.firstOrNull { candidate -> quotes.any { alternative ->
            if (site.slotIsOutlet) alternative.payer == candidate.payer && alternative.action.sourceId != candidate.action.sourceId
            else alternative.payer != candidate.payer && alternative.action.sourceId == candidate.action.sourceId &&
                alternative.action.abilityId == candidate.action.abilityId
        } } ?: slotQuotes.firstOrNull()
        val spending = first?.let { payments(it, quotes) }.orEmpty()
            .map { action -> (setup ?: beginning).submit(native, action) }
        val retain = beginning.submit(native, PassPriority(focal))
        val paths = spending + listOfNotNull(setup, retain)
        return paths.flatMapIndexed { index, initial ->
            val payment = initial.path.rows.last().events.filterIsInstance<ZoneChangeEvent>()
                .singleOrNull { it.wasSacrificed && it.toZone == Zone.GRAVEYARD }
            val old = payment?.oldObject
            val graveyard = payment?.newObject
            fun targetFork(partial: OpportunityPath, decision: PendingDecision): List<OpportunityPath>? {
                if (decision !is ChooseTargetsDecision || old == null || graveyard == null ||
                    partial.path.state.targetsForDeath(old, graveyard) != decision) return null
                return NativeSampling.targetResponses(decision).take(8).takeIf { it.size > 1 }?.flatMap { response ->
                    partial.submit(native, SubmitDecision(decision.playerId, response)).complete(native, Random(1_573_000L))
                }
            }
            val leaves = initial.complete(native, Random(1_573_000L)) { partial, decision ->
                when {
                    !downstream -> null
                    decision is YesNoDecision && graveyard != null &&
                        partial.path.state.commanderChoiceForDeath(graveyard) == decision ->
                        listOf(false, true).flatMap { answer ->
                            val response = SubmitDecision(decision.playerId, YesNoResponse(decision.id, answer))
                            partial.submit(native, response).complete(native, Random(1_573_000L), ::targetFork)
                        }
                    else -> targetFork(partial, decision)
                }
            }
            leaves.mapIndexed { branch, leaf ->
                val path = leaf.path
                val tracking = observer()
                val attribution = EvaluationAttribution(focal, opponent, matches)
                for ((i, row) in path.rows.withIndex()) {
                    val before = leaf.states.getOrNull(i - 1) ?: root.state
                    val after = leaf.states[i]
                    val at = prefix + i + 1
                    if (setup != null && i == setup.path.rows.size && before === boundary) {
                        tracking.offers(at, before, boundaryOffers, runner, verifyOpening = false)
                    }
                    attribution.observe(at, row, before, after)
                    tracking.observe(at, row, before, after, attribution.realizedAt(at))
                }
                val stop = when {
                    path.rejected -> "REJECTED"
                    path.state.gameOver -> "TERMINAL"
                    path.state.pendingDecision != null -> "PENDING"
                    path.state.stack.isNotEmpty() -> "STACK_OPEN"
                    else -> "ISOLATED"
                }
                val failure = (path.rows.last().outcome as? Outcome.Rejected)?.reason?.message ?: path.state.pendingDecision?.kind()
                records += null to Trajectory(stop, path.state, root.records + path.rows, root.first, failure, 0.0, null, null)
                val label = if (downstream) "downstream ${index + 1}.${branch + 1}" else "isolated ${index + 1}"
                opportunitySuffix(label, null, path.rows, stop, failure, path.state,
                    tracking.result(prefix + path.rows.size), prefix, slot)
            }
        }
    }
    val exact = collect(local, downstream = true)
    val localNs = System.nanoTime() - localMark
    val isolatedMark = System.nanoTime()
    val isolatedNative = LocalNative(runner, start, 12)
    val isolated = collect(isolatedNative, downstream = false)
    val isolatedNs = System.nanoTime() - isolatedMark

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
                observeOffers = if (site.cast == null) null else { state, available ->
                    tracking.offers(fork.submissions + 1, state, available, runner, verifyOpening = false)
                },
                observeTransaction = { row, before, after ->
                    attribution.observe(fork.submissions, row, before, after)
                    tracking.observe(fork.submissions, row, before, after, attribution.realizedAt(fork.submissions))
                })
            val rows = result.steps.drop(prefix).filter { it.submission != null }
            records += suffix to result
            add(opportunitySuffix("ordinary", suffix, rows, result.stop, result.failure,
                result.state, tracking.result(fork.submissions), prefix, slot))
        }
    }
    val sampleNs = System.nanoTime() - sampleMark
    val replayMark = System.nanoTime()
    records.forEachIndexed { index, (suffix, result) ->
        runner.trace(start, result, index, site.seed, policy, prefix, BranchLineage(index, suffix)).replayed shouldBe true
    }
    println("CONVERSION_ROOT " + opportunityJson.encodeToString(OpportunityComparison(site.condition.pressure,
        site.seed, policy, site.kind, prefix, root.state.turnNumber, stateDigest(root.state),
        local.submissions, ledger.submitted, localNs, sampleNs, System.nanoTime() - replayMark, exact, sampled,
        isolatedNs, isolatedNative.submissions, isolated, site.deck, slot?.let(root.state::slotState))))
}

class CommanderSacrificeConversionTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("deferred death responses bind each payment visit and exclude an intervening death from the same source") {
        val names = listOf("Goblin Bombardment", "Judith, the Scourge Diva", "Zulaport Cutthroat",
            "Nested Shambler", "Goblin Piker", "Shock")
        val cards = names.map(catalog.registry::requireCard)
        val driver = scenarioDriver(*cards.toTypedArray())
        val (focal, opponent) = driver.state.turnOrder
        val outlet = driver.putPermanentOnBattlefield(focal, names[0])
        val judith = driver.putCreatureOnBattlefield(focal, names[1])
        driver.putCreatureOnBattlefield(focal, names[2])
        val payer = driver.putCreatureOnBattlefield(focal, names[3])
        val bystander = driver.putCreatureOnBattlefield(focal, names[4])
        val shock = driver.putCardInHand(focal, names[5])
        driver.giveMana(focal, Color.RED)
        val request = GameplayRequest(List(2) { List(10) { "Forest" } })
        val runner = NativeGameplay(nativeResearchServices(cards + catalog.registry.requireCard("Forest")), request)
        val start = Start(driver.state, emptyList(), listOf(focal, opponent))
        val observer = SacrificeConversionObserver(focal, SacrificeRelationships(cards))
        val evaluator = EvaluationAttribution(focal, opponent,
            listOf(EvaluationObjective.CREATURE_TOKENS, EvaluationObjective.OPPONENT_NONCOMBAT_DAMAGE,
                EvaluationObjective.OPPONENT_EXPLICIT_LIFE_LOSS).associateWith { names.toSet() })
        val native = LocalNative(runner, start, 40)
        var path = LocalPath(start.state)
        fun submit(action: GameAction) {
            val before = path.state
            path = native.submit(path, action)
            path.rejected shouldBe false
            val row = path.rows.last()
            evaluator.observe(path.rows.size, row, before, path.state)
            observer.observe(path.rows.size, row, before, path.state, evaluator.realizedAt(path.rows.size))
        }
        fun answerTargets() {
            val decision = path.state.pendingDecision as ChooseTargetsDecision
            submit(SubmitDecision(focal, NativeSampling.targetResponses(decision).single {
                it.selectedTargets.values.single() == listOf(opponent)
            }))
        }
        fun passPair() {
            repeat(2) { submit(PassPriority(checkNotNull(path.state.priorityPlayerId))) }
        }
        val quotes = observer.offers(1, start.state, runner.rootOffers(start), runner)
        val spend = quotes.single { it.payer.entityId == payer }.completions()
            .single { it.targets == listOf(ChosenTarget.Player(opponent)) }
        submit(spend)
        val death = path.rows.single().events.filterIsInstance<ZoneChangeEvent>().single { it.wasSacrificed }
        checkNotNull(path.state.targetsForDeath(checkNotNull(death.oldObject), checkNotNull(death.newObject)))
        answerTargets()
        // A separate cast kills another creature while the first stack is still open.
        submit(CastSpell(focal, shock, targets = listOf(ChosenTarget.Permanent(bystander))))
        passPair()
        answerTargets()
        while (path.state.stack.isNotEmpty()) passPair()
        val token = evaluator.result().getValue(EvaluationObjective.CREATURE_TOKENS).examples.single().tokens.first()
        submit(spend.copy(sourceId = outlet, costPayment = spend.costPayment!!.copy(sacrificedPermanents = listOf(token))))
        val paid = observer.result(path.rows.size).instances.single { it.selectedAt != null }
        paid.triggers.map { it.name }.toSet() shouldBe names.slice(1..3).toSet()
        paid.triggers.all { it.outcome == "RESOLVED" } shouldBe true
        paid.triggers.single { it.source == judith }.announcedAt shouldBe 2
        paid.prompts.single().answeredAt shouldBe 2
        paid.prompts.single().announcedTrigger shouldBe paid.triggers.single { it.source == judith }.id
        paid.objectiveEvents.filter { it.objective == EvaluationObjective.OPPONENT_NONCOMBAT_DAMAGE }.sumOf { it.amount } shouldBe 2
        paid.objectiveEvents.single { it.objective == EvaluationObjective.OPPONENT_EXPLICIT_LIFE_LOSS }.amount shouldBe 1
        paid.downstreamPayments shouldBe 1
        paid.resourceUses.single().token.entityId shouldBe token
        evaluator.result().getValue(EvaluationObjective.OPPONENT_NONCOMBAT_DAMAGE).observed shouldBe 3
        evaluator.result().getValue(EvaluationObjective.OPPONENT_EXPLICIT_LIFE_LOSS).observed shouldBe 2
    }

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
        val report = evaluateCommanderDecks(catalog, request, System.getProperty("assistant.applicationRevision") ?: "study") { window ->
            val (_, condition, seed, checkpoint, state, _, quotes) = window
            if (quotes.isNotEmpty() && !pilot && state.turnNumber in 6..29 && state.stack.isEmpty() &&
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
