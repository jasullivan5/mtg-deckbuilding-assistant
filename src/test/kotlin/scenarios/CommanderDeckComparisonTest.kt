package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.core.Zone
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
import kotlin.system.measureNanoTime

private const val commanderName = "Krenko, Mob Boss"
private const val horizon = 40
private val packageSlots = mapOf(
    "Goblin Piker" to "Goblin Caves",
    "Goblin Fireslinger" to "Champion's Helm",
    "Goblin Balloon Brigade" to "Swiftfoot Boots",
    "Goblin Tunneler" to "Arcane Signet"
)
private fun Start.krenko() = state.getZone(players.first(), Zone.COMMAND).single()
private fun Start.bolt() = state.getZone(players.last(), Zone.EXILE).single()
private fun Start.released(state: GameState) = !state.isCurrentObject(checkNotNull(this.state.objectRef(bolt())))
private fun Start.release(state: GameState): GameState =
    if (!state.gameOver && state.turnNumber >= 10 && !released(state) &&
        krenko() in state.controlledBattlefield(players.first())
    ) state.moveToZone(bolt(), ZoneKey(players.last(), Zone.EXILE), ZoneKey(players.last(), Zone.HAND)) else state

private data class CommanderComparisonCell(val alternative: Boolean, val pressure: Boolean) {
    fun external(start: Start, state: GameState, offers: List<LegalAction>): GameAction? {
        if (state.priorityPlayerId != start.players.last()) return null
        val removal = if (pressure) offers.firstOrNull {
            (it.action as? CastSpell)?.cardId == start.bolt() && start.krenko() in it.validTargets.orEmpty()
        }?.action as? CastSpell else null
        return removal?.copy(targets = listOf(ChosenTarget.Permanent(start.krenko()))) ?: passivePressureAction(offers)
    }
}

@Serializable
private data class DeckComparisonRow(
    val batch: String, val seed: Long, val policySeed: Long, val alternative: Boolean, val pressure: Boolean,
    val branch: String?, val stop: String, val failure: String?, val turn: Int, val submissions: Int, val deferred: Int,
    val lands: Int, val manaSpent: Int, val comparedSlotsSeen: List<String>, val packageCasts: List<String>, val signetMana: Int,
    val firstAffordable: Int?, val firstActivation: Int?,
    val casts: List<Int>, val activations: Int, val released: Boolean, val protectedWait: Boolean, val castAt: Int?,
    val hitAt: Int?, val hit: Int?, val toughness: Int?, val killed: Boolean, val boltFizzled: Boolean, val sacrificedBeforeHit: Boolean,
    val returnedToCommand: Boolean, val recastAfterHit: Boolean, val life: List<Int>, val loss: String?, val focalLoss: String?,
    val closingAt: Int?, val combatDamage: Int, val tremorsDamage: Int, val sacrificeMana: Int,
    val digest: String?, val checkpoint: Int?, val suffix: Long?, val entries: List<EntryEvidence>
)

private fun observe(
    cell: CommanderComparisonCell, batch: String, seed: Long, opening: Start, path: Trajectory, metrics: GameplayMetrics,
    protectedWait: Boolean, digest: String?, checkpoint: Int? = null, branch: String? = null, suffix: Long? = null
): DeckComparisonRow {
    val (focal, shell) = opening.players
    val id = opening.krenko()
    val bolt = opening.bolt()
    val events = path.steps.flatMap(StepRecord::events)
    val casts = events.filterIsInstance<SpellCastEvent>()
    val castIndex = path.steps.indexOfFirst { row -> row.events.any { it is SpellCastEvent && it.spellEntityId == bolt } }
    val hitIndex = path.steps.indexOfFirst { row -> row.events.any { it is DamageDealtEvent && it.sourceId == bolt && it.targetId == id } }
    val hitRow = path.steps.getOrNull(hitIndex)
    val hit = hitRow?.events?.filterIsInstance<DamageDealtEvent>()?.first { it.sourceId == bolt && it.targetId == id }
    val afterCast = if (castIndex >= 0) path.steps.drop(castIndex) else emptyList()
    val beforeHit = if (hitIndex >= 0) afterCast.take(hitIndex - castIndex) else afterCast
    val afterHit = if (hitIndex >= 0) path.steps.drop(hitIndex + 1) else emptyList()
    val damage = events.filterIsInstance<DamageDealtEvent>().filter { it.targetId == shell }
    val closing = path.steps.indexOfFirst { row -> row.events.any { it is PlayerLostEvent && it.playerId == shell } }
    val reason = events.filterIsInstance<PlayerLostEvent>().firstOrNull { it.playerId == shell }?.reason?.name
    val observation = checkNotNull(path.observation)
    // Preserve the whole transaction at each retained boundary so the attribution reader
    // can see competing resolutions and leave ambiguous production unassigned.
    val entryTransactions = observation.entryEvidence.orEmpty().map {
        it.copy(events = path.steps[it.submission - 1].events)
    }
    val slotNames = if (cell.alternative) packageSlots.values else packageSlots.keys
    val handAndDraws = opening.state.getHand(focal).map(opening.state::cardName) +
        events.filterIsInstance<CardsDrawnEvent>().filter { it.playerId == focal }.flatMap { it.cardIds }.map(opening.state::cardName)
    val sacrificeMana = path.steps.sumOf { row ->
        val paid = row.events.filterIsInstance<ZoneChangeEvent>().any { it.wasSacrificed && it.ownerId == focal }
        val action = row.submission as? ActivateAbility
        if (!paid || action?.playerId != focal) 0 else row.events.filterIsInstance<ManaAddedEvent>()
            .filter { it.playerId == focal && it.sourceId == action.sourceId }.sumOf { it.total }
    }
    return DeckComparisonRow(
        batch, seed, seed + 10000, cell.alternative, cell.pressure, branch, path.stop, path.failure, path.state.turnNumber,
        metrics.submitted, metrics.deferredAutoPay, events.filterIsInstance<LandPlayedEvent>().count { it.controllerId == focal },
        events.filterIsInstance<ManaSpentEvent>().filter { it.playerId == focal }.sumOf { it.total },
        handAndDraws.filter { it in slotNames }.distinct(),
        casts.filter { it.casterId == focal && it.cardName in slotNames }.map { "${it.cardName}:${it.totalManaSpent}" },
        events.filterIsInstance<ManaAddedEvent>().filter { it.playerId == focal && it.sourceName == "Arcane Signet" }.sumOf { it.total },
        observation.producerOffers?.firstCastTurn, observation.producerOffers?.firstActivationTurn,
        casts.filter { it.spellEntityId == id && it.castFromZone == Zone.COMMAND }.map { it.totalManaSpent },
        events.filterIsInstance<AbilityActivatedEvent>().count { it.sourceId == id },
        opening.released(path.state), protectedWait, castIndex.takeIf { it >= 0 }?.plus(1),
        hitIndex.takeIf { it >= 0 }?.plus(1), hit?.amount, hit?.targetToughnessAtDamage,
        hitRow?.events?.filterIsInstance<ZoneChangeEvent>()?.any { it.entityId == id && it.toZone == Zone.GRAVEYARD } ?: false,
        events.filterIsInstance<SpellFizzledEvent>().any { it.spellEntityId == bolt },
        beforeHit.any { row -> row.events.any { it is ZoneChangeEvent && it.entityId == id && it.wasSacrificed } },
        afterCast.any { row -> row.events.any { it is ZoneChangeEvent && it.entityId == id && it.toZone == Zone.COMMAND } },
        afterHit.any { row -> row.events.any { it is SpellCastEvent && it.spellEntityId == id && it.castFromZone == Zone.COMMAND } },
        opening.players.map(path.state::life), reason,
        events.filterIsInstance<PlayerLostEvent>().firstOrNull { it.playerId == focal }?.reason?.name,
        closing.takeIf { it >= 0 }?.plus(1),
        damage.filter { it.isCombatDamage }.sumOf { it.amount },
        damage.filter { it.sourceName == "Impact Tremors" }.sumOf { it.amount },
        sacrificeMana, digest, checkpoint, suffix, entryTransactions
    )
}

class CommanderDeckComparisonTest : FunSpec({
    test("compare full sized Krenko packages across identical passive and Bolt conditions") {
        val mode = System.getenv("MODEL_C_COMMANDER_COMPARISON") ?: "smoke"
        require(mode in listOf("smoke", "pilot", "main"))
        val catalog = Catalog()
        val fixture = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/commander-populations.json")
        val base = Json.decodeFromString<CommanderPopulations>(Files.readString(fixture)).decks.first()
        packageSlots.keys.all { base.count { card -> card == it } == 1 } shouldBe true
        val population = discoveryPopulation(catalog, commanderName)
        val candidates = (packageSlots.values + commanderName).map(catalog.registry::requireCard)
        val objectives = listOf(
            FocusedConfiguration.Characteristics(Characteristic.TOUGHNESS, recipient = ModificationRecipient.ANY),
            FocusedConfiguration.Keywords(Keyword.HEXPROOF, recipient = ModificationRecipient.ANY),
            FocusedConfiguration.Keywords(Keyword.HASTE, recipient = ModificationRecipient.ANY),
            FocusedConfiguration.Mana(ManaColor.RED),
            FocusedConfiguration.Tokens(CreatedTokenType.CREATURE, CreatedTokenSubtype.ANY)
        )
        for (objective in objectives) {
            val result = evaluateFocused(catalog, population, candidates, objective.family.id,
                scopedEvidence = true, configuration = objective)
            println("COMMANDER_DISCOVERY " + labNativeJson.encodeToString(result.results.map {
                listOf(objective.key, it.card, it.verdict.name, it.operation, it.abilityPath) + it.prerequisites
            }))
        }

        val cells = listOf(CommanderComparisonCell(false, false), CommanderComparisonCell(false, true), CommanderComparisonCell(true, false), CommanderComparisonCell(true, true))
        val runners = cells.associateWith { cell ->
            val deck = base.map { if (cell.alternative) packageSlots[it] ?: it else it }
            val request = GameplayRequest(listOf(deck, List(98) { "Mountain" } + "Lightning Bolt"),
                commanders = listOf(commanderName, "Niv-Mizzet, Parun"), turns = horizon, actions = 1800,
                variant = GameplayVariant.EXTENDED, recordTrajectories = true,
                entryEvidence = EntryEvidenceRequest(commanderName, "Impact Tremors", "Goblin Token", true))
            val registry = CardRegistry().apply { register(gameplayDefinitions(catalog, request)) }
            NativeGameplay(EngineServices(registry), request,
                experimentalStart = { stagePressureCards(it, listOf("Mountain" to Zone.BATTLEFIELD, "Lightning Bolt" to Zone.EXILE)) },
                externalPriority = cell::external, expandedCompletions = true,
                experimentalBoundary = if (cell.pressure) ({ start, state -> start.release(state) }) else null,
                deferFailedAutoPay = true)
        }
        val batches = when (mode) {
            "main" -> listOf(312000L to 8, 313000L to 8)
            "pilot" -> listOf(311000L to 4)
            else -> listOf(311000L to 1)
        }
        val replayed = mutableSetOf<CommanderComparisonCell>()
        fun retainTrace(trace: Trace, cell: CommanderComparisonCell, label: String = "ordinary") {
            if (mode == "smoke") return
            val output = Path.of(System.getProperty("assistant.projectRoot"), "generated/model-c-commander-comparison")
            Files.createDirectories(output)
            Files.writeString(output.resolve("${trace.engineSeed}-${cell.alternative}-${cell.pressure}-$label.json"),
                labNativeJson.encodeToString(trace))
        }
        var forked = false
        var replayedDeferral = false
        var replayedProtection = false
        for ((baseSeed, count) in batches) repeat(count) { offset ->
            val seed = baseSeed + offset
            val batch = baseSeed.toString()
            val starts = mutableMapOf<CommanderComparisonCell, Start>()
            val paths = mutableMapOf<CommanderComparisonCell, Pair<List<StepRecord>, Int?>>()
            for (cell in if (offset % 2 == 0) cells else cells.reversed()) {
                val native = runners.getValue(cell)
                val opening = native.start(seed)
                starts[cell] = opening
                val metrics = GameplayMetrics()
                val root = native.checkpoint(opening, seed + 10000, metrics, true)
                var protected = false
                var releaseAfter: Int? = null
                lateinit var path: Trajectory
                fun deadline() = System.nanoTime() + 15_000_000_000L
                val ns = measureNanoTime {
                    path = native.advance(root, horizon, deadline(), metrics, observeTransaction = { row, _, state ->
                        if (cell.pressure && row.outcome !is Outcome.Rejected && releaseAfter == null &&
                            opening.release(state) !== state) releaseAfter = root.submissions
                        if (state.priorityPlayerId == opening.players.last() && opening.bolt() in state.getHand(opening.players.last()) &&
                            opening.krenko() in state.controlledBattlefield(opening.players.first()) &&
                            state.projectedState.hasKeyword(opening.krenko(), Keyword.HEXPROOF)) protected = true
                    })
                }
                if (!cell.pressure) opening.released(path.state) shouldBe false
                paths[cell] = path.steps to releaseAfter
                val cellWitness = cell !in replayed && (offset == count - 1 ||
                    path.steps.any { row -> row.events.any { it is SpellCastEvent && it.spellEntityId == opening.bolt() } } ||
                    (!cell.pressure && path.stop == "TERMINAL"))
                val deferralWitness = !replayedDeferral && metrics.deferredAutoPay > 0
                val protectionWitness = !replayedProtection && protected
                val digest = if (cellWitness || deferralWitness || protectionWitness) {
                    replayed.add(cell)
                    replayedDeferral = replayedDeferral || deferralWitness
                    replayedProtection = replayedProtection || protectionWitness
                    native.trace(opening, path, offset, seed, seed + 10000).also { retainTrace(it, cell) }.finalStateSha256
                } else null
                val result = observe(cell, batch, seed, opening, path, metrics, protected, digest)
                println("COMMANDER_GAME " + labNativeJson.encodeToString(result))
                println("COMMANDER_TIME $batch $seed ${cell.alternative} ${cell.pressure} $ns ${metrics.enumerationNs} ${metrics.processNs} ${metrics.experimentalBoundaryNs}")
                val castAt = result.castAt
                if (mode == "main" && cell.pressure && !forked && castAt != null) {
                    forked = true
                    val prefix = castAt - 1
                    val prefixMetrics = GameplayMetrics()
                    val shared = native.checkpoint(opening, seed + 10000, prefixMetrics, true)
                    native.advance(shared, horizon, deadline(), prefixMetrics, checkpointAfterSubmissions = prefix)
                        .stop shouldBe "DECISION_CHECKPOINT"
                    shared.records shouldBe path.steps.take(prefix)
                    val unchanged = stateDigest(shared.state)
                    val suffix = 319001L
                    val actual = checkNotNull(path.steps[prefix].submission)
                    for ((index, action) in listOf(actual, PassPriority(actual.playerId)).withIndex()) {
                        val fork = shared.fork(suffix)
                        val suffixMetrics = GameplayMetrics()
                        val child = native.advance(fork, horizon, deadline(), suffixMetrics, firstSubmission = action)
                        child.steps.take(prefix) shouldBe shared.records
                        (child.steps[prefix].outcome is Outcome.Rejected) shouldBe false
                        fork.submissions shouldBe prefix + suffixMetrics.submitted
                        stateDigest(shared.state) shouldBe unchanged
                        val trace = native.trace(opening, child, offset, seed, seed + 10000, prefix, BranchLineage(index, suffix))
                        retainTrace(trace, cell, "branch-$index")
                        println("COMMANDER_BRANCH " + labNativeJson.encodeToString(observe(cell, batch, seed, opening, child,
                            suffixMetrics, false, trace.finalStateSha256, prefix, if (index == 0) "cast" else "pass", suffix)))
                    }
                }
            }
            for (alternative in listOf(false, true)) {
                val passive = CommanderComparisonCell(alternative, false)
                val pressure = CommanderComparisonCell(alternative, true)
                val (steps, release) = paths.getValue(pressure)
                stateDigest(starts.getValue(passive).state) shouldBe stateDigest(starts.getValue(pressure).state)
                paths.getValue(passive).first.take(release ?: steps.size) shouldBe steps.take(release ?: steps.size)
            }
            fun hand(cell: CommanderComparisonCell) = starts.getValue(cell).let { opening ->
                opening.state.getHand(opening.players.first()).map(opening.state::cardName)
            }
            hand(CommanderComparisonCell(false, false)).map { packageSlots[it] ?: it } shouldBe hand(CommanderComparisonCell(true, false))
        }
        if (mode == "main") forked shouldBe true
    }
})
