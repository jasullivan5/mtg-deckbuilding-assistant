package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.Verdict
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.io.File

private val establishmentJson = Json(labNativeJson) { encodeDefaults = false }

@Serializable
private data class EstablishmentGame(val deck: String, val condition: EvaluationPressure, val seed: Long,
    val attempts: Int, val stop: String, val failure: String?, val digest: String, val counts: Map<String, Int>,
    val probes: Int, val diagnosticNs: Long)

@Serializable
private data class EstablishmentPath(val label: String, val seed: Long, val startsAfter: Int,
    val attempts: Int, val stop: String, val failure: String?, val digest: String, val actions: List<GameAction>,
    val slotAtEnd: Zone?, val slotPower: Int?, val life: List<Int>, val events: Map<String, Int>,
    val supportingEpisodes: List<SacrificeOpportunity>, val slotObjectives: List<Realization>,
    val slotMoves: List<EstablishmentMove>)

@Serializable
private data class EstablishmentMove(val at: Int, val from: Zone?, val to: Zone, val sacrificed: Boolean)

@Serializable
private data class EstablishmentResult(val deck: String, val condition: EvaluationPressure, val seed: Long,
    val kind: String, val prefix: Int, val digest: String, val turn: Int, val slot: EntityId,
    val systematic: List<EstablishmentPath>, val ordinary: List<EstablishmentPath>, val systematicAttempts: Int,
    val ordinaryAttempts: Int, val enumerationNs: Long, val executionNs: Long, val replayNs: Long)

private data class EstablishmentRoot(val checkpoint: GameplayCheckpoint, val kind: String, val slot: EntityId,
    val cast: CastSpell, val alternatives: List<GameAction>)

private data class UseRoot(val checkpoint: GameplayCheckpoint, val actions: List<Pair<String, GameAction>>)

private fun CastSpell?.isSlot(id: EntityId) = this?.cardId == id

private fun ownSlot(state: GameState, focal: EntityId, name: String): EntityId? =
    state.getHand(focal).singleOrNull { state.cardName(it) == name }

/** Record direct engine diagnostics separately from the choices in the ordinary trajectory. */
private class CastDiagnostics(private val runner: NativeGameplay, private val focal: EntityId, private val name: String) {
    val counts = sortedMapOf<String, Int>()
    var probes = 0
        private set
    var ns = 0L
        private set
    private var executableAt: Int? = null

    fun offers(prefix: Int, state: GameState, options: List<LegalAction>): CastSpell? {
        val id = ownSlot(state, focal, name) ?: return null
        val mark = System.nanoTime()
        val focalPriority = state.priorityPlayerId == focal
        counts.count(if (focalPriority) "FOCAL_HAND" else "OTHER_PRIORITY_HAND")
        val offered = plainCasts(state, options).firstOrNull { it.playerId == focal && it.cardId == id }
        if (offered != null) counts.count("OFFERED")
        val checked = runner.execute(state, offered ?: CastSpell(focal, id))
        probes++
        val error = checked.error
        val submitted = checked.events.filterIsInstance<SpellCastEvent>().any { it.spellEntityId == id }
        when {
            error != null -> counts.count("PROBE_REJECTED/$error")
            !submitted -> counts.count("PROBE_ACCEPTED_WITHOUT_CAST_EVENT")
            offered == null -> counts.count("NATIVE_CAST_WITHOUT_OFFER")
            else -> {
                counts.count("OFFERED_AND_EXECUTABLE")
                executableAt = prefix
            }
        }
        ns += System.nanoTime() - mark
        return offered.takeIf { error == null && submitted }
    }

    fun observe(at: Int, row: StepRecord, before: GameState) {
        val slotInHand = ownSlot(before, focal, name)
        if (before.pendingDecision != null && slotInHand != null) counts.count("PENDING_HAND")
        val action = row.submission
        if (executableAt == at - 1) {
            val spent = row.events.filterIsInstance<ManaSpentEvent>().filter { it.playerId == focal }.sumOf { it.total }
            counts.count(if ((action as? CastSpell).isSlot(checkNotNull(slotInHand))) "SELECTED_SLOT" else "BYPASSED/${action?.kind()}")
            if (action is CastSpell && action.cardId != slotInHand) counts.count("COMPETING_CAST/${before.cardName(action.cardId)}")
            if (spent > 0) {
                counts.count("BYPASS_OR_SELECT_WITH_MANA_SPEND")
                counts["MANA_SPENT_AT_EXECUTABLE_WINDOW"] = (counts["MANA_SPENT_AT_EXECUTABLE_WINDOW"] ?: 0) + spent
            }
            executableAt = null
        }
        if (action is CastSpell && action.playerId == focal && before.cardName(action.cardId) == name) {
            counts.count(if (row.outcome is Outcome.Rejected) "ATTEMPT_REJECTED" else "ATTEMPT_ACCEPTED")
        }
        for (event in row.events.filterIsInstance<ZoneChangeEvent>()) {
            if (event.entityName == name && event.toZone == Zone.BATTLEFIELD && event.ownerId == focal) counts.count("ENTERED")
        }
    }
}

private fun useOptions(state: GameState, offers: List<LegalAction>, focal: EntityId, slot: EntityId,
    scope: SacrificeRelationships, responseOnly: Boolean): List<Pair<String, GameAction>> {
    if (state.logicalZone(slot)?.zoneType != Zone.BATTLEFIELD || state.priorityPlayerId != focal ||
        state.stack.isNotEmpty()) return emptyList()
    val board = state.controlledBattlefield(focal)
    if (slot !in board) return emptyList()
    val quotes = sacrificeQuotes(state, offers, focal)
    // Select by physical involvement. A responder can benefit from spending a different creature.
    val response = quotes.firstOrNull { quote -> quote.payer.entityId != slot &&
        scope.responses(state, focal, quote, board).any { (ref, v) -> ref.entityId == slot && v == Verdict.MATCH } }
    val first = response ?: (if (responseOnly) null else quotes.firstOrNull {
        it.action.sourceId == slot || it.payer.entityId == slot
    }) ?: return emptyList()
    val samePayer = quotes.firstOrNull { it.payer == first.payer && it.action.sourceId != first.action.sourceId }
    val sameOutlet = quotes.firstOrNull { it.action.sourceId == first.action.sourceId &&
        it.action.abilityId == first.action.abilityId && it.payer != first.payer }
    return buildList {
        for ((index, completion) in first.completions().take(2).withIndex()) add("use-${index + 1}" to completion)
        samePayer?.let { add("other-outlet" to it.completions().first()) }
        sameOutlet?.let { add("other-payer" to it.completions().first()) }
        add("retain-after-entry" to PassPriority(focal))
    }.distinctBy { it.second }
}

private fun establish(runner: NativeGameplay, game: GameplayRequest, root: EstablishmentRoot, deck: String,
    condition: EvaluationPressure, seed: Long, policy: Long, scope: SacrificeRelationships,
    matches: Map<EvaluationObjective, Set<String>>): EstablishmentResult {
    val start = root.checkpoint.start
    val (focal, opponent) = start.players
    val prefix = root.checkpoint.submissions
    val systematic = GameplayMetrics()
    val ordinary = GameplayMetrics()
    val witnesses = mutableListOf<Triple<Long, Int, Trajectory>>()
    val responseOnly = root.checkpoint.state.cardName(root.slot) in
        matches[EvaluationObjective.OPPONENT_EXPLICIT_LIFE_LOSS].orEmpty()
    var use: UseRoot? = null

    fun lane(from: GameplayCheckpoint, label: String, suffix: Long, first: GameAction?, depth: Int,
        metrics: GameplayMetrics, captureUse: Boolean = false): EstablishmentPath {
        val fork = from.fork(suffix)
        val tracking = SacrificeConversionObserver(focal, scope)
        val attribution = EvaluationAttribution(focal, opponent, matches)
        val counts = sortedMapOf<String, Int>()
        val slotObjectives = mutableListOf<Realization>()
        val slotMoves = mutableListOf<EstablishmentMove>()
        if (first is ActivateAbility) tracking.offers(from.submissions + 1, from.state,
            runner.rootOffers(start.copy(state = from.state)), runner, verifyOpening = false)
        val limit = minOf(fork.submissions + depth, game.actions - 1)
        val result = runner.advance(fork, game.turns, Long.MAX_VALUE, metrics, firstSubmission = first,
            checkpointAfterSubmissions = limit,
            observeOffers = { state, options ->
                tracking.offers(fork.submissions + 1, state, options, runner, verifyOpening = false)
                if (captureUse && use == null && fork.submissions + 24 < game.actions) {
                    val actions = useOptions(state, options, focal, root.slot, scope, responseOnly)
                    if (actions.isNotEmpty()) use = UseRoot(fork.capturePriority(state, suffix, 0), actions)
                }
            },
            observeTransaction = { row, before, after ->
                attribution.observe(fork.submissions, row, before, after)
                val realized = attribution.realizedAt(fork.submissions)
                tracking.observe(fork.submissions, row, before, after, realized)
                slotObjectives += realized.filter { it.sourceId == root.slot }
                val cast = row.submission as? CastSpell
                if (cast.isSlot(root.slot)) {
                    counts.count(if (row.outcome is Outcome.Rejected) "SLOT_CAST_REJECTED" else "SLOT_CAST_ACCEPTED")
                    val paid = row.events.filterIsInstance<ManaSpentEvent>().filter { it.playerId == focal }.sumOf { it.total }
                    if (paid > 0) counts["SLOT_CAST_MANA"] = paid
                }
                for (event in row.events.filterIsInstance<ZoneChangeEvent>().filter { it.entityId == root.slot }) {
                    slotMoves += EstablishmentMove(fork.submissions, event.fromZone, event.toZone, event.wasSacrificed)
                    if (event.toZone == Zone.BATTLEFIELD) counts.count("SLOT_ENTERED")
                    if (event.isBattlefieldDeparture) counts.count("SLOT_LEFT")
                }
                val combat = row.events.filterIsInstance<DamageDealtEvent>().filter {
                    it.isCombatDamage && it.targetId == opponent && it.sourceId == root.slot &&
                        it.sourceLastKnown?.controllerId == focal
                }.sumOf { it.amount }
                if (combat > 0) counts["SLOT_COMBAT_DAMAGE"] = (counts["SLOT_COMBAT_DAMAGE"] ?: 0) + combat
                if (after.logicalZone(root.slot)?.zoneType == Zone.BATTLEFIELD &&
                    after.projectedState.getController(root.slot) == focal) {
                    val power = after.projectedState.getPower(root.slot)
                    if (power != null) counts["MAX_SLOT_POWER"] = maxOf(counts["MAX_SLOT_POWER"] ?: power, power)
                }
            })
        val episode = tracking.result(fork.submissions)
        val supporting = episode.instances.filter { it.selectedAt != null }
        val rows = result.steps.drop(from.submissions).mapNotNull(StepRecord::submission)
        witnesses += Triple(suffix, from.submissions, result)
        val end = result.state
        return EstablishmentPath(label, suffix, from.submissions, rows.size, result.stop, result.failure, stateDigest(end),
            rows, end.logicalZone(root.slot)?.zoneType, end.projectedState.getPower(root.slot),
            start.players.map(end::life), counts, supporting, slotObjectives, slotMoves)
    }

    val mark = System.nanoTime()
    val suffix = seed + 1_300_000
    val directed = buildList {
        add(lane(root.checkpoint, "cast-slot", suffix, root.cast, 144, systematic, captureUse = true))
        for ((index, choice) in root.alternatives.withIndex()) {
            add(lane(root.checkpoint, "alternative-${index + 1}", suffix, choice, 36, systematic))
        }
        use?.let { branch ->
            for ((label, action) in branch.actions) add(lane(branch.checkpoint, label, suffix, action, 24, systematic))
        }
    }
    val sampled = buildList {
        while (ordinary.submitted < systematic.submitted && size < 12) {
            add(lane(root.checkpoint, "ordinary", suffix + size, null,
                minOf(144, systematic.submitted - ordinary.submitted), ordinary))
        }
    }
    val ns = System.nanoTime() - mark
    val replayMark = System.nanoTime()
    for ((i, witness) in witnesses.withIndex()) {
        val (stream, after, path) = witness
        runner.trace(start, path, i, seed, policy, after, BranchLineage(i, stream)).replayed shouldBe true
    }
    return EstablishmentResult(deck, condition, seed, root.kind, prefix, stateDigest(root.checkpoint.state),
        root.checkpoint.state.turnNumber, root.slot, directed, sampled, systematic.submitted, ordinary.submitted,
        systematic.enumerationNs + ordinary.enumerationNs, ns, System.nanoTime() - replayMark)
}

class JudithEstablishmentStudyTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("explain the historical casting boundary and explore establishment and subsequent use") {
        if (System.getenv("MODEL_C_ESTABLISHMENT") != "1") return@test
        val directory = File(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c")
        val historic = Json.parseToJsonElement(directory.resolve("judith-construction-receipt.json").readText()).jsonObject
        val request = constructionRequest(historic.getValue("request"))
        val expectedGames = historic.getValue("games").jsonArray.associateBy {
            val row = it.jsonObject
            Triple(row.getValue("deck").jsonPrimitive.content, row.getValue("condition").jsonPrimitive.content,
                row.getValue("engineSeed").jsonPrimitive.long)
        }
        val started = System.nanoTime()
        val roots = mutableListOf<EstablishmentResult>()
        for (deck in request.decks) {
            val slotIndex = request.decks.first().library.indexOf("Goblin Piker")
            val name = deck.library[slotIndex]
            val cards = (listOf(deck.commander) + deck.library).distinct().map(catalog.registry::requireCard)
            val scope = SacrificeRelationships(cards)
            val creatureNames = cards.filter { it.isCreature }.map { it.name }.toSet()
            val matches = request.objectives.associateWith { objective ->
                historic.getValue("discovery").jsonArray.filter {
                    val row = it.jsonObject
                    row.getValue("deck").jsonPrimitive.content == deck.id &&
                        row.getValue("objective").jsonPrimitive.content == objective.name
                }.flatMap { it.jsonObject.getValue("findings").jsonArray }.filter {
                    it.jsonObject.getValue("verdict").jsonPrimitive.content == "MATCH"
                }.map { it.jsonObject.getValue("card").jsonPrimitive.content }.toSet()
            }
            for (condition in request.conditions) {
                val old = historic.getValue("rootSummary").jsonArray.map { it.jsonObject }.single {
                    it.getValue("deck").jsonPrimitive.content == deck.id &&
                        it.getValue("condition").jsonPrimitive.content == condition.pressure.name
                }
                val oldSeed = old.getValue("seed").jsonPrimitive.long
                val oldPrefix = old.getValue("prefix").jsonPrimitive.int
                val game = commanderGameplayRequest(deck, condition, request.turns, request.actions)
                val services = nativeResearchServices(gameplayDefinitions(catalog, game))
                val runner = commanderGameplay(game, services, CommanderPressure(condition, services))
                var historical: EstablishmentRoot? = null
                var early: Pair<Long, EstablishmentRoot>? = null
                for (seed in request.engineSeed until request.engineSeed + request.samples) {
                    val start = runner.start(seed)
                    val metrics = GameplayMetrics()
                    val policy = request.policySeed + seed - request.engineSeed
                    val cursor = runner.checkpoint(start, policy, metrics, retain = true)
                    val focal = start.players.first()
                    val diagnostics = CastDiagnostics(runner, focal, name)
                    val path = runner.advance(cursor, request.turns, Long.MAX_VALUE, metrics,
                        observeOffers = { state, options ->
                            val cast = diagnostics.offers(cursor.submissions, state, options)
                            if (cast != null && state.stack.isEmpty() && cursor.submissions + 144 < game.actions) {
                                fun root(kind: String): EstablishmentRoot {
                                    val other = plainCasts(state, options).firstOrNull {
                                        it.cardId != cast.cardId && state.cardName(it.cardId) in creatureNames
                                    }
                                    val land = options.mapNotNull { it.action as? PlayLand }.firstOrNull()
                                    return EstablishmentRoot(cursor.capturePriority(state, seed, 0), kind, cast.cardId,
                                        cast, listOfNotNull(other, land, PassPriority(focal)))
                                }
                                if (seed == oldSeed && cursor.submissions == oldPrefix) historical = root("historical")
                                if (deck == request.decks.last() && state.turnNumber in 6..20 &&
                                    state.turnNumber < (early?.second?.checkpoint?.state?.turnNumber ?: Int.MAX_VALUE)) {
                                    early = seed to root("earlier-offer")
                                }
                            }
                        },
                        observeTransaction = { row, before, _ -> diagnostics.observe(cursor.submissions, row, before) })
                    val expected = expectedGames.getValue(Triple(deck.id, condition.pressure.name, seed)).jsonObject
                    metrics.submitted shouldBe expected.getValue("attempts").jsonPrimitive.int
                    path.stop shouldBe expected.getValue("stop").jsonPrimitive.content
                    val digest = stateDigest(path.state)
                    expected["replayDigest"]?.jsonPrimitive?.contentOrNull?.let {
                        digest shouldBe it
                        runner.trace(start, path, 0, seed, policy).replayed shouldBe true
                    }
                    println("ESTABLISH_GAME " + establishmentJson.encodeToString(EstablishmentGame(deck.id,
                        condition.pressure, seed, metrics.submitted, path.stop, path.failure, digest,
                        diagnostics.counts, diagnostics.probes, diagnostics.ns)))
                }
                val captured = checkNotNull(historical)
                stateDigest(captured.checkpoint.state) shouldBe old.getValue("digest").jsonPrimitive.content
                for ((seed, root) in listOfNotNull(oldSeed to captured, early)) {
                    roots += establish(runner, game, root, deck.id, condition.pressure, seed,
                        request.policySeed + seed - request.engineSeed, scope, matches)
                }
            }
        }
        for (root in roots) println("ESTABLISH_ROOT " + establishmentJson.encodeToString(root))
        println("ESTABLISH_TIME " + (System.nanoTime() - started))
    }
})

private fun constructionRequest(request: JsonElement): CommanderEvaluationRequest =
    establishmentJson.decodeFromJsonElement(request)
