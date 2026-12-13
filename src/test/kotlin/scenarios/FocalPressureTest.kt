package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.lang.management.ManagementFactory
import java.lang.management.MemoryType
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random
import kotlin.system.measureNanoTime

private const val bolt = "Lightning Bolt"
private const val counter = "Counterspell"
private const val shellCommander = "Niv-Mizzet, Parun"
private enum class Condition { PASSIVE, BOLT, COUNTER, FULL }

@Serializable
private data class FocalRun(
    val condition: Condition, val engineSeed: Long, val policySeed: Long, val stop: String, val failure: String?,
    val submissions: Int, val accepted: Int, val externalPasses: Int, val focalSubmissions: Int, val turn: Int,
    val affordableCastWindows: Int, val affordableActivationWindows: Int, val lands: Int, val spent: Int,
    val commandCastCosts: List<Int>, val commanderActivations: Int, val resolvedActivations: Int, val tokens: Int,
    val countered: Int, val killed: Int, val returnedToCommand: Int, val pressureCasts: Int,
    val finalLife: List<Int>, val events: Int, val earlyCastSequence: List<String>, val commanderEvents: List<String>,
    val pressureDiscards: List<String>, val pending: String?, val firstSpellTokens: List<String>,
    val wallNs: Long, val enumerationNs: Long, val processNs: Long, val decisionNs: Long, val peakHeapBytes: Long
)

@Serializable
private data class FocalWitness(
    val condition: Condition, val engineSeed: Long, val policySeed: Long, val prefix: Int?, val suffixSeed: Long?,
    val first: GameAction?, val finalDigest: String, val replayNs: Long, val bytes: Int
)

@Serializable
private data class FocalBranch(
    val prefixSubmissions: Int, val prefixNs: Long, val forkNs: Long, val alternativeChecks: Int,
    val alternativeSearchNs: Long, val arm: FocalRun
)

private fun position(start: Start): Start {
    var state = start.state
    val shell = start.players.last()
    fun place(name: String, count: Int, destination: Zone) {
        val owned = state.getZone(shell, Zone.HAND) + state.getZone(shell, Zone.LIBRARY)
        val ids = owned.filter { state.cardName(it) == name }.take(count)
        check(ids.size == count)
        for (id in ids) {
            val source = checkNotNull(state.logicalZone(id))
            val target = ZoneKey(shell, destination)
            if (source != target) state = state.moveToZone(id, source, target)
        }
    }
    place("Mountain", 2, Zone.BATTLEFIELD)
    place("Island", 2, Zone.BATTLEFIELD)
    place(bolt, 1, Zone.HAND)
    place(counter, 1, Zone.HAND)
    return start.copy(state = state)
}

private fun Condition.external(start: Start, state: GameState, offers: List<LegalAction>): GameAction? {
    if (state.priorityPlayerId != start.players.last() || this == Condition.FULL) return null
    val commander = start.state.getZone(start.players.first(), Zone.COMMAND).single()
    val cast = when (this) {
        Condition.BOLT -> bolt
        Condition.COUNTER -> counter
        else -> null
    }?.let { name ->
        offers.firstNotNullOfOrNull { offer ->
            val action = offer.action as? CastSpell
            if (action == null || state.cardName(action.cardId) != name || commander !in offer.validTargets.orEmpty()) {
                null
            } else {
                val target = if (this == Condition.BOLT) ChosenTarget.Permanent(commander) else ChosenTarget.Spell(commander)
                action.copy(targets = listOf(target))
            }
        }
    }
    return cast ?: offers.singleOrNull { it.action is PassPriority }?.action ?:
        offers.single { it.action is DeclareAttackers || it.action is DeclareBlockers }.action
}

private fun observe(
    condition: Condition, start: Start, result: Trajectory, metrics: GameplayMetrics,
    engineSeed: Long, policySeed: Long, ns: Long, peak: Long, prefix: Int = 0
): FocalRun {
    val focal = start.players.first()
    val shell = start.players.last()
    val commander = start.state.getZone(focal, Zone.COMMAND).single()
    val rows = result.steps.drop(prefix)
    val events = rows.flatMap { it.events }
    val spells = events.filterIsInstance<SpellCastEvent>()
    val commandCasts = spells.filter { it.spellEntityId == commander && it.castFromZone == Zone.COMMAND }
    val resolved = events.filterIsInstance<AbilityResolvedEvent>().filter { it.sourceId == commander }
    val tokenRows = rows.filter { step -> step.events.any { it is AbilityResolvedEvent && it.sourceId == commander } }
    val movement = events.filterIsInstance<ZoneChangeEvent>().filter { it.entityId == commander }
    val discards = events.filterIsInstance<ZoneChangeEvent>().filter {
        it.ownerId == shell && it.entityName in setOf(bolt, counter) && it.fromZone == Zone.HAND && it.toZone == Zone.GRAVEYARD
    }.map { it.entityName }
    val pending = result.state.pendingDecision?.let {
        val range = if (it is SelectCardsDecision) " [${it.minSelections}..${it.maxSelections} from ${it.options.size}]" else ""
        "${it.playerId.value}: ${it.prompt}$range"
    }
    val firstSpell = if (prefix > 0) rows.first().submission as? CastSpell else null
    val firstSpellTokens = firstSpell?.let { spell ->
        rows.firstOrNull { row -> row.events.any { it is ResolvedEvent && it.entityId == spell.cardId } }?.events
            ?.filterIsInstance<ZoneChangeEvent>()
            ?.filter { it.toZone == Zone.BATTLEFIELD && it.ownerId == focal && it.entityName == "Goblin Token" }
            ?.map { it.entityId.value }
    }.orEmpty()
    val details = rows.flatMapIndexed { index, row ->
        row.events.mapNotNull { event ->
            val detail = when (event) {
                is SpellCastEvent -> if (event.spellEntityId == commander ||
                    (event.casterId == shell && event.cardName in setOf(bolt, counter))) {
                    "cast ${event.spellEntityId.value} ${event.cardName} from ${event.castFromZone} mana=${event.totalManaSpent} target=${event.targetNames}"
                } else null
                is ZoneChangeEvent -> if (event.entityId == commander) {
                    "zone ${event.entityId.value} ${event.fromZone}->${event.toZone}" + if (event.wasSacrificed) " sacrificed" else ""
                } else null
                is SpellCounteredEvent -> if (event.spellEntityId == commander) "countered ${commander.value}" else null
                is AbilityResolvedEvent -> if (event.sourceId == commander) "resolved ${event.abilityEntityId?.value}" else null
                is DamageDealtEvent -> if (event.targetId == commander) "damage ${event.sourceName} ${event.amount} to ${commander.value}" else null
                else -> null
            }
            detail?.let { "${prefix + index + 1} / turn ${row.turn}: $it" }
        }
    }
    val opportunities = result.observation?.producerOffers
    return FocalRun(condition, engineSeed, policySeed, result.stop, result.failure, metrics.submitted, metrics.accepted,
        rows.count { it.candidate == "Controlled external priority" && it.submission is PassPriority },
        rows.count { it.submission?.playerId == focal }, result.state.turnNumber,
        opportunities?.castWindows ?: 0, opportunities?.activationWindows ?: 0,
        events.filterIsInstance<LandPlayedEvent>().count { it.controllerId == focal },
        events.filterIsInstance<ManaSpentEvent>().filter { it.playerId == focal }.sumOf { it.total },
        commandCasts.map { it.totalManaSpent },
        events.filterIsInstance<AbilityActivatedEvent>().count { it.sourceId == commander }, resolved.size,
        tokenRows.flatMap { it.events }.filterIsInstance<ZoneChangeEvent>()
            .count { it.entityName == "Goblin Token" && it.ownerId == focal && it.toZone == Zone.BATTLEFIELD },
        events.filterIsInstance<SpellCounteredEvent>().count { it.spellEntityId == commander },
        movement.count { it.fromZone == Zone.BATTLEFIELD && it.toZone == Zone.GRAVEYARD },
        movement.count { it.toZone == Zone.COMMAND },
        spells.count { it.casterId == shell && it.cardName in setOf(bolt, counter) },
        start.players.map(result.state::life), events.size,
        spells.filter { it.casterId == focal }.take(8).map { "${it.cardName} (${it.totalManaSpent})" }, details,
        discards, pending, firstSpellTokens, ns, metrics.enumerationNs, metrics.processNs, metrics.decisionNs, peak)
}

class FocalPressureTest : FunSpec({
    test("matched focal environments preserve native pressure, replay and focal alternatives") {
        val catalog = Catalog()
        val file = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/commander-populations.json")
        val populations = Json.decodeFromString<CommanderPopulations>(Files.readString(file))
        val shell = List(49) { "Mountain" } + List(48) { "Island" } + listOf(bolt, counter)
        val turns = 32
        val request = GameplayRequest(populations.decks, commanders = populations.commanders, turns = turns, actions = 1600,
            variant = GameplayVariant.EXTENDED, recordTrajectories = true,
            entryEvidence = EntryEvidenceRequest("Krenko, Mob Boss", "Impact Tremors", "Goblin Token", includeProducerLifecycle = true))
        val environment = request.copy(decks = listOf(request.decks.first(), shell),
            commanders = listOf(request.commanders.first(), shellCommander))
        val native = Condition.entries.associateWith { condition ->
            val config = if (condition == Condition.FULL) request else environment
            val registry = CardRegistry().apply { register(gameplayDefinitions(catalog, config)) }
            if (condition == Condition.FULL) NativeGameplay(EngineServices(registry), config)
            else NativeGameplay(EngineServices(registry), config, ::position, condition::external)
        }
        val heap = ManagementFactory.getMemoryPoolMXBeans().filter { it.type == MemoryType.HEAP }
        val witnessed = mutableSetOf<Condition>()
        var branchReference: Pair<Long, Trajectory>? = null

        fun verifyTrace(condition: Condition, opening: Start, result: Trajectory, seed: Long, policy: Long,
            prefix: Int? = null, suffix: Long? = null, ordinal: Int = 0, first: GameAction? = null) {
            lateinit var trace: Trace
            var bytes = 0
            val ns = measureNanoTime {
                trace = native.getValue(condition).trace(opening, result, 0, seed, policy, prefix,
                    suffix?.let { BranchLineage(ordinal, it) })
                bytes = labNativeJson.encodeToString(Trace.serializer(), trace).encodeToByteArray().size
            }
            trace.replayed shouldBe true
            val witness = FocalWitness(condition, seed, policy, prefix, suffix, first, trace.finalStateSha256, ns, bytes)
            println("MODEL_C_FOCAL_WITNESS " + labNativeJson.encodeToString(FocalWitness.serializer(), witness))
        }

        for ((base, count) in listOf(210000L to 4, 211000L to 8, 212000L to 8)) {
            repeat(count) { index ->
                val seed = base + index
                val policy = seed + 10000
                val paths = mutableMapOf<Condition, Trajectory>()
                val openings = mutableMapOf<Condition, Start>()
                for (condition in List(Condition.entries.size) { Condition.entries[(it + index) % Condition.entries.size] }) {
                    val runner = native.getValue(condition)
                    val metrics = GameplayMetrics()
                    lateinit var start: Start
                    lateinit var result: Trajectory
                    heap.forEach { it.resetPeakUsage() }
                    val ns = measureNanoTime {
                        start = runner.start(seed)
                        result = runner.explore(start, policy, System.nanoTime() + 10_000_000_000L, metrics, true)
                    }
                    // The comparison uses the deck-origin focal hand in both settings. Their native draws may diverge.
                    start.state.getHand(start.players.first()).size shouldBe 7
                    start.state.getZone(start.players.first(), Zone.LIBRARY).size shouldBe 92
                    val row = observe(condition, start, result, metrics, seed, policy, ns, heap.sumOf { it.peakUsage.used })
                    if (condition != Condition.FULL) {
                        check(row.pressureCasts <= 1)
                        if (condition == Condition.PASSIVE) row.pressureCasts shouldBe 0
                    }
                    paths[condition] = result
                    openings[condition] = start
                    println("MODEL_C_FOCAL_RUN " + labNativeJson.encodeToString(FocalRun.serializer(), row))
                    if (base > 210000 && (condition == Condition.FULL || condition == Condition.PASSIVE ||
                            row.pressureCasts > 0) && witnessed.add(condition)) {
                        verifyTrace(condition, start, result, seed, policy)
                    }
                    if (base > 210000 && condition == Condition.PASSIVE && row.commandCastCosts.isNotEmpty() && branchReference == null) {
                        branchReference = seed to result
                    }
                }
                val baseline = paths.getValue(Condition.PASSIVE)
                for (condition in listOf(Condition.BOLT, Condition.COUNTER)) {
                    val alternative = paths.getValue(condition)
                    val difference = alternative.steps.zip(baseline.steps).indexOfFirst { (a, b) -> a != b }
                    stateDigest(openings.getValue(condition).state) shouldBe stateDigest(openings.getValue(Condition.PASSIVE).state)
                    if (difference >= 0) {
                        (alternative.steps[difference].submission is CastSpell) shouldBe true
                        (baseline.steps[difference].submission is PassPriority) shouldBe true
                    } else {
                        alternative.steps shouldBe baseline.steps
                        stateDigest(alternative.state) shouldBe stateDigest(baseline.state)
                    }
                }
            }
        }

        witnessed shouldBe Condition.entries.toSet()
        val (seed, reference) = checkNotNull(branchReference) { "Main sample never cast the focal commander" }
        val policy = seed + 10000
        val condition = Condition.BOLT
        val runner = native.getValue(condition)
        val start = runner.start(seed)
        val commander = start.state.getZone(start.players.first(), Zone.COMMAND).single()
        val prefix = reference.steps.indexOfFirst { (it.submission as? CastSpell)?.cardId == commander }
        val root = runner.checkpoint(start, policy, GameplayMetrics(), true, branchable = true)
        val prefixNs = measureNanoTime {
            runner.advance(root, turns, System.nanoTime() + 10_000_000_000L, GameplayMetrics(),
                checkpointAfterSubmissions = prefix).stop shouldBe "DECISION_CHECKPOINT"
        }
        root.records shouldBe reference.steps.take(prefix)
        val digest = stateDigest(root.state)
        val original = checkNotNull(reference.steps[prefix].submission)
        var checks = 0
        lateinit var alternative: GameAction
        val searchNs = measureNanoTime {
            val offers = runner.rootOffers(start.copy(state = root.state)).filter { it.affordable }
            val random = Random(239002)
            alternative = offers.filter { it.action is CastSpell && it.action != original }
                .filter { (it.action as CastSpell).cardId != commander }.take(4).firstNotNullOfOrNull {
                    val action = NativeSampling.action(root.state, it, random).action ?: return@firstNotNullOfOrNull null
                    checks++
                    action.takeIf { runner.execute(root.state, it).error == null }
                } ?: offers.single { it.action is PassPriority }.action
        }
        for ((ordinal, action) in listOf(original, alternative).withIndex()) {
            val suffixSeed = 239001L
            lateinit var child: GameplayCheckpoint
            val forkNs = measureNanoTime { child = root.fork(suffixSeed) }
            val metrics = GameplayMetrics()
            lateinit var result: Trajectory
            val ns = measureNanoTime {
                result = runner.advance(child, turns, System.nanoTime() + 10_000_000_000L, metrics, action)
            }
            result.steps.take(prefix) shouldBe root.records
            result.steps[prefix].submission shouldBe action
            (result.steps[prefix].outcome is Outcome.Rejected) shouldBe false
            child.submissions shouldBe prefix + metrics.submitted
            stateDigest(root.state) shouldBe digest
            verifyTrace(condition, start, result, seed, policy, prefix, suffixSeed, ordinal, action)
            val branch = FocalBranch(prefix, prefixNs, forkNs, checks, searchNs,
                observe(condition, start, result, metrics, seed, policy, ns, 0, prefix))
            println("MODEL_C_FOCAL_BRANCH " + labNativeJson.encodeToString(FocalBranch.serializer(), branch))
        }
    }
})
