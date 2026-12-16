package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random
import kotlin.system.measureNanoTime

private const val releaseTurn = 10
private const val horizon = 40
private val substitutions = mapOf("Goblin Piker" to "Goblin Caves", "Goblin Fireslinger" to "Champion's Helm")
private enum class Dose(val spell: String?) { PASSIVE(null), TWO("Shock"), THREE("Lightning Bolt") }
private enum class DeckConfiguration { ORIGINAL, PROTECTION }
private data class Cell(val configuration: DeckConfiguration, val dose: Dose)

private fun Start.commander() = state.getZone(players.first(), Zone.COMMAND).single()
private fun Start.staged(name: String) = state.getZone(players.last(), Zone.EXILE).single { state.cardName(it) == name }

internal fun stagePressureCards(start: Start, placements: List<Pair<String, Zone>>): Start {
    val shell = start.players.last()
    var state = start.state
    for ((name, destination) in placements) {
        val id = (state.getHand(shell) + state.getZone(shell, Zone.LIBRARY)).first { state.cardName(it) == name }
        state = state.moveToZone(id, checkNotNull(state.logicalZone(id)), ZoneKey(shell, destination))
    }
    return start.copy(state = state)
}

private fun stage(start: Start) = stagePressureCards(start,
    listOf("Mountain" to Zone.BATTLEFIELD, "Shock" to Zone.EXILE, "Lightning Bolt" to Zone.EXILE))

internal fun passivePressureAction(offers: List<LegalAction>): GameAction =
    offers.single { it.action is PassPriority || it.action is DeclareAttackers || it.action is DeclareBlockers }.action

private fun Dose.release(start: Start, state: GameState): GameState {
    if (spell == null || state.gameOver || state.turnNumber < releaseTurn ||
        state.logicalZone(start.commander())?.zoneType != Zone.BATTLEFIELD) return state
    val resource = start.staged(spell)
    val stagedVisit = checkNotNull(start.state.objectRef(resource))
    if (!state.isCurrentObject(stagedVisit)) return state
    return state.moveToZone(resource, ZoneKey(start.players.last(), Zone.EXILE), ZoneKey(start.players.last(), Zone.HAND))
}

private fun Dose.choose(start: Start, state: GameState, offers: List<LegalAction>): GameAction? {
    if (state.priorityPlayerId != start.players.last()) return null
    val target = start.commander()
    val resource = spell?.let(start::staged)
    val removal = if (resource == null) null else offers.firstOrNull {
        (it.action as? CastSpell)?.cardId == resource && target in it.validTargets.orEmpty()
    }?.action as? CastSpell
    return removal?.copy(targets = listOf(ChosenTarget.Permanent(target))) ?:
        passivePressureAction(offers)
}

@Serializable
private data class PressureResult(
    val configuration: DeckConfiguration, val dose: Dose, val seed: Long, val policySeed: Long, val stop: String,
    val failure: String?, val lastChoice: String?, val pending: String?, val turn: Int, val work: Int, val accepted: Int,
    val focalWork: Int, val wallNs: Long, val enumNs: Long, val processNs: Long, val boundaryNs: Long,
    val cycles: Int, val multiSelections: Int, val lands: Int, val manaSpent: Int, val affordable: Int,
    val commanderCosts: List<Int>, val committed: Int, val tokens: Int, val tokenTurns: List<Int>,
    val activeProtection: List<String>, val issued: Boolean, val pressureTurn: Int?, val hit: Int?, val toughness: Int?,
    val killed: Boolean, val returnedAfterPressure: Boolean, val laterProduction: Boolean,
    val lossReason: String?, val opponentLife: Int, val combatDamage: Int, val otherDamage: Int
)

@Serializable
private data class PressureReplay(
    val configuration: DeckConfiguration, val dose: Dose, val seed: Long, val policySeed: Long,
    val digest: String, val replayNs: Long, val bytes: Int, val checkpoint: Int?, val suffixSeed: Long?,
    val eventExcerpt: List<String>, val rejectedSubmission: GameAction? = null
)

@Serializable
private data class PressureBranch(
    val prefix: Int, val prefixNs: Long, val offerSearchNs: Long, val offerChecks: Int, val forkNs: Long,
    val first: GameAction, val firstCastName: String?, val firstCastMana: Int?, val result: PressureResult
)

private fun observe(
    cell: Cell, seed: Long, opening: Start, path: Trajectory, metrics: GameplayMetrics, ns: Long, prefix: Int = 0
): PressureResult {
    val (focal, shell) = opening.players
    val commander = opening.commander()
    val resource = cell.dose.spell?.let(opening::staged)
    val rows = path.steps.drop(prefix)
    val events = rows.flatMap { it.events }
    val cast = rows.indexOfFirst { row -> row.events.any { it is SpellCastEvent && it.spellEntityId == resource } }
    val afterCast = if (cast < 0) emptyList() else rows.drop(cast)
    val hitRow = afterCast.firstOrNull { row -> row.events.any {
        it is DamageDealtEvent && it.targetId == commander && it.sourceId == resource
    } }
    val hit = hitRow?.events?.filterIsInstance<DamageDealtEvent>()?.first { it.targetId == commander && it.sourceId == resource }
    val produced = rows.filter { row -> row.events.any { it is AbilityResolvedEvent && it.sourceId == commander } }
    fun entryCount(row: StepRecord) = row.events.filterIsInstance<ZoneChangeEvent>().count {
        it.toZone == Zone.BATTLEFIELD && it.entityName == "Goblin Token" && it.ownerId == focal
    }
    val moves = afterCast.flatMap { it.events }.filterIsInstance<ZoneChangeEvent>().filter { it.entityId == commander }
    val damage = events.filterIsInstance<DamageDealtEvent>().filter { it.targetId == shell }
    val rejection = path.steps.lastOrNull()?.takeIf { it.outcome is Outcome.Rejected }
    return PressureResult(cell.configuration, cell.dose, seed, seed + 10000, path.stop, path.failure,
        rejection?.candidate, path.state.pendingDecision?.let { "${it.playerId.value}: ${it.prompt}" }, path.state.turnNumber,
        metrics.submitted, metrics.accepted, rows.count { it.submission?.playerId == focal }, ns, metrics.enumerationNs,
        metrics.processNs, metrics.experimentalBoundaryNs, rows.count { it.submission is CycleCard },
        rows.count { ((it.submission as? SubmitDecision)?.response as? CardsSelectedResponse)?.selectedCards.orEmpty().size > 1 },
        events.filterIsInstance<LandPlayedEvent>().count { it.controllerId == focal },
        events.filterIsInstance<ManaSpentEvent>().filter { it.playerId == focal }.sumOf { it.total },
        path.observation?.producerOffers?.castWindows ?: 0,
        events.filterIsInstance<SpellCastEvent>().filter { it.spellEntityId == commander && it.castFromZone == Zone.COMMAND }
            .map { it.totalManaSpent },
        events.filterIsInstance<AbilityActivatedEvent>().count { it.sourceId == commander },
        produced.sumOf(::entryCount), produced.filter { entryCount(it) > 0 }.map { it.turn },
        events.filterIsInstance<ZoneChangeEvent>().filter { it.entityName in substitutions.values && it.toZone == Zone.BATTLEFIELD }
            .map { it.entityName },
        resource?.let { !path.state.isCurrentObject(checkNotNull(opening.state.objectRef(it))) } ?: false,
        rows.getOrNull(cast)?.turn, hit?.amount, hit?.targetToughnessAtDamage,
        hitRow?.events?.filterIsInstance<ZoneChangeEvent>()?.any {
            it.entityId == commander && it.fromZone == Zone.BATTLEFIELD && it.toZone == Zone.GRAVEYARD
        } ?: false,
        moves.any { it.toZone == Zone.COMMAND },
        afterCast.any { it in produced && entryCount(it) > 0 },
        events.filterIsInstance<PlayerLostEvent>().firstOrNull { it.playerId == shell }?.reason?.name,
        path.state.life(shell), damage.filter { it.isCombatDamage }.sumOf { it.amount },
        damage.filterNot { it.isCombatDamage }.sumOf { it.amount })
}

class PressureResponseTest : FunSpec({
    test("expanded selection samples legal sizes without changing the reference completion") {
        val options = List(8) { EntityId("card$it") }
        val decision = SelectCardsDecision("selection", EntityId("player"), "Choose cards", DecisionContext(),
            options, minSelections = 2, maxSelections = 4)
        NativeSampling.decision(decision, Random(1)).action shouldBe null
        val samples = (0..32).map { seed ->
            val action = NativeSampling.decision(decision, Random(seed), expanded = true).action as SubmitDecision
            (action.response as CardsSelectedResponse).selectedCards
        }
        samples.map { it.size }.toSet() shouldBe setOf(2, 3, 4)
        samples.all { picks -> picks.distinct() == picks && options.containsAll(picks) } shouldBe true
        NativeSampling.decision(decision.copy(ordered = true), Random(1), expanded = true).action shouldBe null
        NativeSampling.decision(decision.copy(onePerCardName = true), Random(1), expanded = true).action shouldBe null
    }

    test("matched full-deck configurations exercise progression, severity, and native closing") {
        val catalog = Catalog()
        val file = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/commander-populations.json")
        val populations = Json.decodeFromString<CommanderPopulations>(Files.readString(file))
        val commander = populations.commanders.first()
        val population = discoveryPopulation(catalog, commander)
        val candidates = substitutions.values.map { catalog.registry.requireCard(it) }
        val objectives = listOf(
            FocusedConfiguration.Characteristics(Characteristic.TOUGHNESS, recipient = ModificationRecipient.ANY),
            FocusedConfiguration.Keywords(Keyword.HEXPROOF, recipient = ModificationRecipient.ANY)
        )
        for (objective in objectives) {
            val result = evaluateFocused(catalog, population, candidates, objective.family.id,
                scopedEvidence = true, configuration = objective)
            println("MODEL_C_RESPONSE_DISCOVERY " + labNativeJson.encodeToString(result.results.map {
                listOf(it.card, it.verdict.name, it.operation, it.abilityPath) + it.prerequisites
            }))
        }
        val cells = DeckConfiguration.entries.flatMap { configuration -> Dose.entries.map { Cell(configuration, it) } }
        fun buildRunner(cell: Cell, expanded: Boolean = true): NativeGameplay {
            val cards = populations.decks.first().map {
                if (cell.configuration == DeckConfiguration.PROTECTION) substitutions[it] ?: it else it
            }
            val shell = List(97) { "Mountain" } + listOf("Shock", "Lightning Bolt")
            val request = GameplayRequest(listOf(cards, shell), commanders = listOf(commander, "Niv-Mizzet, Parun"),
                turns = horizon, actions = 1800, variant = GameplayVariant.EXTENDED, recordTrajectories = true,
                entryEvidence = EntryEvidenceRequest(commander, "Impact Tremors", "Goblin Token", includeProducerLifecycle = true))
            val registry = CardRegistry().apply { register(gameplayDefinitions(catalog, request)) }
            return NativeGameplay(EngineServices(registry), request, ::stage, cell.dose::choose, expandedCompletions = expanded,
                experimentalBoundary = cell.dose::release)
        }
        val runners = cells.associateWith { buildRunner(it) }
        val witnessed = mutableSetOf<Cell>()
        var branch: Pair<Long, Trajectory>? = null
        var rejected: Triple<Cell, Long, Trajectory>? = null
        var legacyComparison: Pair<Long, Trajectory>? = null
        var rejectionRetained = false
        var committedWitness = false
        fun replay(cell: Cell, start: Start, path: Trajectory, seed: Long, prefix: Int? = null, ordinal: Int = 0) {
            val suffix = prefix?.let { 249001L }
            lateinit var trace: Trace
            var bytes = 0
            val elapsed = measureNanoTime {
                trace = runners.getValue(cell).trace(start, path, 0, seed, seed + 10000, prefix,
                    suffix?.let { BranchLineage(ordinal, it) })
                bytes = labNativeJson.encodeToString(Trace.serializer(), trace).encodeToByteArray().size
            }
            val id = start.commander()
            val excerpt = path.steps.drop(prefix ?: 0).flatMap { row ->
                row.events.mapNotNull {
                    val text = when (it) {
                        is SpellCastEvent -> if (it.spellEntityId == id || it.cardName in substitutions.values ||
                            it.casterId == start.players.last()) "cast ${it.cardName} mana=${it.totalManaSpent} targets=${it.targetNames}" else null
                        is DamageDealtEvent -> if (it.targetId == id) "hit ${it.sourceName} ${it.amount} vs ${it.targetToughnessAtDamage}" else null
                        is ZoneChangeEvent -> if (it.entityId == id) "${it.fromZone}->${it.toZone}" +
                            if (it.wasSacrificed) " sacrificed" else "" else null
                        is AbilityActivatedEvent -> if (it.sourceId == id) "activated ${it.abilityEntityId}" else null
                        is AbilityResolvedEvent -> if (it.sourceId == id) "resolved ${it.abilityEntityId}" else null
                        is PlayerLostEvent -> "lost ${it.playerId} ${it.reason}"
                        else -> null
                    }
                    text?.let { detail -> "turn ${row.turn} $detail" }
                }
            }
            val witness = PressureReplay(cell.configuration, cell.dose, seed, seed + 10000, trace.finalStateSha256,
                elapsed, bytes, prefix, suffix, excerpt, path.steps.lastOrNull()?.takeIf { it.outcome is Outcome.Rejected }?.submission)
            println("MODEL_C_RESPONSE_REPLAY " + labNativeJson.encodeToString(PressureReplay.serializer(), witness))
        }
        for ((base, count) in listOf(230000L to 4, 231000L to 6, 232000L to 6)) {
            repeat(count) { offset ->
                val seed = base + offset
                val openings = mutableMapOf<Cell, Start>()
                for (cell in List(cells.size) { cells[(it + offset) % cells.size] }) {
                    val runner = runners.getValue(cell)
                    val metrics = GameplayMetrics()
                    lateinit var start: Start
                    lateinit var path: Trajectory
                    val ns = measureNanoTime {
                        start = runner.start(seed)
                        path = runner.explore(start, seed + 10000, System.nanoTime() + 10_000_000_000L, metrics, true)
                    }
                    openings[cell] = start
                    val row = observe(cell, seed, start, path, metrics, ns)
                    if (cell.dose == Dose.PASSIVE) row.issued shouldBe false
                    if (row.pressureTurn != null) check(row.issued && row.pressureTurn >= releaseTurn)
                    println("MODEL_C_RESPONSE_RUN " + labNativeJson.encodeToString(PressureResult.serializer(), row))
                    if (base > 230000 && (row.pressureTurn != null || (cell.dose == Dose.PASSIVE && row.lossReason != null)) &&
                        witnessed.add(cell)) replay(cell, start, path, seed)
                    if (base > 230000 && path.stop == "REJECTED" && !rejectionRetained) {
                        replay(cell, start, path, seed)
                        rejectionRetained = true
                        rejected = Triple(cell, seed, path)
                    }
                    if (base > 230000 && row.killed && row.laterProduction && !committedWitness) {
                        replay(cell, start, path, seed)
                        committedWitness = true
                    }
                    if (base > 230000 && cell == Cell(DeckConfiguration.ORIGINAL, Dose.PASSIVE) && row.cycles > 0 &&
                        legacyComparison == null) {
                        legacyComparison = seed to path
                    }
                    if (base > 230000 && cell == Cell(DeckConfiguration.PROTECTION, Dose.THREE) &&
                        row.commanderCosts.isNotEmpty() && branch == null) branch = seed to path
                }
                for (configuration in DeckConfiguration.entries) {
                    val digests = Dose.entries.map { stateDigest(openings.getValue(Cell(configuration, it)).state) }
                    digests.distinct().size shouldBe 1
                }
                val original = openings.getValue(Cell(DeckConfiguration.ORIGINAL, Dose.PASSIVE))
                val updated = openings.getValue(Cell(DeckConfiguration.PROTECTION, Dose.PASSIVE))
                fun hand(start: Start) = start.state.getHand(start.players.first()).map(start.state::cardName)
                hand(original).map { substitutions[it] ?: it } shouldBe hand(updated)
            }
        }
        legacyComparison?.let { (sample, expandedPath) ->
            val ordinary = buildRunner(Cell(DeckConfiguration.ORIGINAL, Dose.PASSIVE), expanded = false)
            val metrics = GameplayMetrics()
            val legacy = ordinary.explore(ordinary.start(sample), sample + 10000, System.nanoTime() + 10_000_000_000L, metrics, true)
            val prefix = legacy.steps.zip(expandedPath.steps).takeWhile { (old, new) -> old == new }
            check(prefix.isNotEmpty())
            println("MODEL_C_RESPONSE_COVERAGE " + labNativeJson.encodeToString(mapOf(
                "seed" to sample.toString(), "legacyStop" to legacy.stop, "legacyReason" to legacy.failure.orEmpty(),
                "legacyTurn" to legacy.state.turnNumber.toString(), "expandedStop" to expandedPath.stop,
                "expandedTurn" to expandedPath.state.turnNumber.toString(), "equalNativeSteps" to prefix.size.toString()
            )))
        }
        rejected?.let { (cell, sample, path) ->
            val runner = runners.getValue(cell)
            val start = runner.start(sample)
            val action = checkNotNull(path.steps.last().submission)
            val cursor = runner.checkpoint(start, sample + 10000, GameplayMetrics(), true, branchable = true)
            lateinit var offered: List<LegalAction>
            val diagnosticNs = measureNanoTime {
                runner.advance(cursor, horizon, Long.MAX_VALUE, GameplayMetrics(),
                    checkpointAfterSubmissions = path.steps.lastIndex).stop shouldBe "DECISION_CHECKPOINT"
                cursor.records shouldBe path.steps.dropLast(1)
                offered = runner.rootOffers(start.copy(state = cursor.state))
                runner.execute(cursor.state, action).outcome shouldBe path.steps.last().outcome
            }
            val cast = action as? CastSpell
            val matching = offered.filter { (it.action as? CastSpell)?.cardId == cast?.cardId && cast != null }
            println("MODEL_C_RESPONSE_PAYMENT " + labNativeJson.encodeToString(mapOf(
                "seed" to sample.toString(), "prefix" to cursor.submissions.toString(),
                "turn" to cursor.state.turnNumber.toString(), "diagnosticNs" to diagnosticNs.toString(),
                "card" to (cast?.let { cursor.state.cardName(it.cardId) } ?: action.kind()),
                "offer" to matching.joinToString { "${it.affordable} cost=${it.manaCostString} preview=${it.autoTapPreview}" },
                "manaOffers" to offered.filter { it.affordable && it.isManaAbility }.joinToString {
                    val source = (it.action as? ActivateAbility)?.sourceId
                    "${source?.let(cursor.state::cardName)} ${it.description}"
                }
            )))
        }
        // A prepared control isolates the native toughness contribution absent from the sampled hits.
        val control = runners.getValue(Cell(DeckConfiguration.PROTECTION, Dose.THREE))
        val controlStart = control.start(232001)
        val (controller, shell) = controlStart.players
        val commanderId = controlStart.commander()
        var prepared = controlStart.state.copy(turnNumber = releaseTurn, activePlayerId = controller,
            priorityPlayerId = controller, phase = Step.PRECOMBAT_MAIN.phase, step = Step.PRECOMBAT_MAIN)
        val owned = prepared.getHand(controller) + prepared.getZone(controller, Zone.LIBRARY)
        val caves = owned.single { prepared.cardName(it) == "Goblin Caves" }
        val mountains = owned.filter { prepared.cardName(it) == "Mountain" }.take(3)
        for ((id, zone) in mountains.map { it to Zone.BATTLEFIELD } +
            listOf(caves to Zone.HAND, commanderId to Zone.BATTLEFIELD)) {
            val from = checkNotNull(prepared.logicalZone(id))
            val to = ZoneKey(controller, zone)
            if (from != to) prepared = prepared.moveToZone(id, from, to)
        }
        for (protect in listOf(false, true)) {
            var state = prepared
            val events = mutableListOf<GameEvent>()
            var work = 0
            fun submit(action: GameAction) {
                val execution = control.execute(state, action)
                execution.error shouldBe null
                events.addAll(execution.events)
                state = execution.state
                work++
            }
            fun pass() = submit(PassPriority(checkNotNull(state.priorityPlayerId)))
            if (protect) {
                val offer = control.rootOffers(controlStart.copy(state = state)).single {
                    it.affordable && (it.action as? CastSpell)?.cardId == caves
                }
                submit((offer.action as CastSpell).copy(targets = listOf(ChosenTarget.Permanent(mountains.first()))))
                repeat(2) { pass() }
                state.logicalZone(caves)?.zoneType shouldBe Zone.BATTLEFIELD
            }
            state = Dose.THREE.release(controlStart, state)
            if (state.priorityPlayerId != shell) pass()
            val removal = Dose.THREE.choose(controlStart, state, control.rootOffers(controlStart.copy(state = state))
                .filter { it.affordable }) as CastSpell
            submit(removal)
            repeat(2) { pass() }
            val hit = events.filterIsInstance<DamageDealtEvent>().single { it.targetId == commanderId }
            hit.targetToughnessAtDamage shouldBe if (protect) 5 else 3
            (state.logicalZone(commanderId)?.zoneType == Zone.BATTLEFIELD) shouldBe protect
            println("MODEL_C_RESPONSE_CONTROL " + labNativeJson.encodeToString(mapOf(
                "caves" to protect.toString(), "damage" to hit.amount.toString(), "toughness" to hit.targetToughnessAtDamage.toString(),
                "commanderZone" to state.logicalZone(commanderId)?.zoneType.toString(), "nativeSubmissions" to work.toString()
            )))
        }
        val (seed, parent) = checkNotNull(branch)
        val cell = Cell(DeckConfiguration.PROTECTION, Dose.THREE)
        val runner = runners.getValue(cell)
        val opening = runner.start(seed)
        val root = runner.checkpoint(opening, seed + 10000, GameplayMetrics(), true, branchable = true)
        val index = parent.steps.indexOfFirst { (it.submission as? CastSpell)?.cardId == opening.commander() }
        val prefixNs = measureNanoTime {
            runner.advance(root, horizon, Long.MAX_VALUE, GameplayMetrics(), checkpointAfterSubmissions = index)
                .stop shouldBe "DECISION_CHECKPOINT"
        }
        root.records shouldBe parent.steps.take(index)
        val rootDigest = stateDigest(root.state)
        val actual = checkNotNull(parent.steps[index].submission)
        var checks = 0
        lateinit var alternative: GameAction
        val searchNs = measureNanoTime {
            val offers = runner.rootOffers(opening.copy(state = root.state)).filter { it.affordable }
            val random = Random(249002)
            alternative = offers.filter { (it.action as? CastSpell)?.let { cast -> cast.cardId != opening.commander() } == true }
                .take(4).firstNotNullOfOrNull {
                    val action = NativeSampling.action(root.state, it, random, expanded = true).action ?: return@firstNotNullOfOrNull null
                    checks++
                    action.takeIf { runner.execute(root.state, it).error == null }
                } ?: offers.single { it.action is PassPriority }.action
        }
        for ((ordinal, action) in listOf(actual, alternative).withIndex()) {
            lateinit var child: GameplayCheckpoint
            val forkNs = measureNanoTime { child = root.fork(249001) }
            val metrics = GameplayMetrics()
            lateinit var path: Trajectory
            val ns = measureNanoTime {
                path = runner.advance(child, horizon, System.nanoTime() + 10_000_000_000L, metrics, action)
            }
            path.steps.take(index) shouldBe root.records
            child.submissions shouldBe index + metrics.submitted
            (path.steps[index].outcome is Outcome.Rejected) shouldBe false
            stateDigest(root.state) shouldBe rootDigest
            replay(cell, opening, path, seed, index, ordinal)
            val cast = path.steps[index].events.filterIsInstance<SpellCastEvent>().firstOrNull()
            val result = PressureBranch(index, prefixNs, searchNs, checks, forkNs, action, cast?.cardName,
                cast?.totalManaSpent, observe(cell, seed, opening, path, metrics, ns, index))
            println("MODEL_C_RESPONSE_BRANCH " + labNativeJson.encodeToString(PressureBranch.serializer(), result))
        }
    }
})
