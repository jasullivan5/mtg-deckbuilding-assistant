package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.player.ManaPoolComponent
import com.wingedsheep.engine.state.components.identity.TokenComponent
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import dev.mtg.assistant.runCli
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.measureTimeMillis

private data class ResourceUses(
    val resource: EntityId, val mana: ActivateAbility, val other: ActivateAbility, val pass: PassPriority
) {
    val actions get() = listOf(mana, other, pass)
}

private fun competingUses(
    runner: NativeGameplay, state: GameState, offers: List<LegalAction>, focal: EntityId
): ResourceUses? {
    if (state.priorityPlayerId != focal || state.stack.isNotEmpty()) return null
    val pass = offers.firstNotNullOfOrNull { it.action as? PassPriority } ?: return null
    val options = offers.mapNotNull { offer ->
        val activation = offer.action as? ActivateAbility ?: return@mapNotNull null
        val cost = offer.additionalCostInfo
        if (cost == null) {
            // The native mana enumerator may omit chooser metadata for a token that sacrifices itself.
            // Probe only that bounded offer shape and require exact cost evidence from native execution.
            if (!offer.isManaAbility || offer.requiresManaColorChoice ||
                state.getEntity(activation.sourceId)?.has<TokenComponent>() != true) return@mapNotNull null
            val result = runner.execute(state, activation)
            val sacrifice = result.events.filterIsInstance<ZoneChangeEvent>().singleOrNull {
                it.wasSacrificed && it.oldObject == state.objectRef(activation.sourceId) &&
                    it.lastKnown?.controllerId == focal
            }
            if (result.error != null || sacrifice == null) return@mapNotNull null
            return@mapNotNull offer to mapOf(sacrifice.entityId to listOf(activation))
        }
        if (cost.sacrificeCount != 1 || cost.alsoRequired.isNotEmpty() || cost.countIsX ||
            cost.costAfterSacrifice.isNotEmpty() || cost.sacrificeMinPowerIsX) return@mapNotNull null
        if (cost.costType !in setOf("SacrificePermanent", "SacrificeSelf")) return@mapNotNull null
        val targets = NativeSampling.targets(state, offer) ?: return@mapNotNull null
        offer to cost.validSacrificeTargets.filter { state.projectedState.getController(it) == focal }.associateWith { payer ->
            targets.take(8).map { chosen ->
                activation.copy(targets = chosen, costPayment = if (cost.costType == "SacrificeSelf") activation.costPayment
                    else (activation.costPayment ?: AdditionalCostPayment()).copy(sacrificedPermanents = listOf(payer)))
            }
        }
    }
    for ((manaOffer, mana) in options.filter { it.first.isManaAbility }) {
        // This study follows one fixed-output activation. Native color prompts remain supported by the evaluator.
        if (manaOffer.requiresManaColorChoice) continue
        for ((_, other) in options.filterNot { it.first.isManaAbility }) {
            for (resource in mana.keys.intersect(other.keys)) {
                val payment = mana.getValue(resource).firstOrNull { runner.execute(state, it).error == null } ?: continue
                val effect = other.getValue(resource).firstOrNull { runner.execute(state, it).error == null } ?: continue
                return ResourceUses(resource, payment, effect, pass)
            }
        }
    }
    return null
}

@Serializable
private data class UseOutcome(
    val choice: String, val seed: Long?, val stop: String, val failure: String?, val submissions: Int,
    val paidAt: Int?, val firstMana: Int, val manaSpentOn: String?, val laterConsumedAt: Int?,
    val attacks: Int, val combatDamage: Int, val life: List<Int>, val losses: List<String>,
    val retained: Boolean, val events: List<String>, val digest: String
)

@Serializable
private data class UsesRoot(
    val deck: String, val engineSeed: Long, val policySeed: Long, val prefix: Int, val turn: Int,
    val digest: String, val physicalResource: String, val manaSource: String, val otherSource: String,
    val original: GameAction, val proposals: List<GameAction>, val outcomes: List<UseOutcome>
)

private class UseObserver(private val root: GameplayCheckpoint, private val uses: ResourceUses) {
    private val resource = checkNotNull(root.state.objectRef(uses.resource))
    private val focal = root.start.players.first()
    private val shell = root.start.players.last()
    private val source = uses.mana.sourceId
    private val events = mutableListOf<String>()
    private val losses = mutableListOf<String>()
    private var paidAt: Int? = null
    private var laterConsumedAt: Int? = null
    private var firstMana = 0
    private var unambiguousMana = false
    private var spentOn: String? = null
    private var attacks = 0
    private var combatDamage = 0
    private var committed: EntityId? = null

    fun observe(at: Int, action: GameAction?, before: GameState, native: List<GameEvent>) {
        val first = at == root.submissions + 1
        val departure = native.filterIsInstance<ZoneChangeEvent>().firstOrNull { it.oldObject == resource }
        if (departure?.wasSacrificed == true) {
            if (first) paidAt = at else laterConsumedAt = at
            events += "$at ${departure.entityName} ${resource.entityId} was sacrificed"
        } else if (departure != null) {
            events += "$at ${departure.entityName} ${resource.entityId} left for ${departure.toZone}"
        }
        for (event in native) when (event) {
            is ManaAddedEvent -> if (event.playerId == focal && event.sourceId == source) {
                if (first && action == uses.mana && departure?.wasSacrificed == true) {
                    firstMana += event.total
                    unambiguousMana = before.getEntity(focal)?.get<ManaPoolComponent>()?.manaBySource?.get(source) == null
                    events += "$at ${event.total} mana from ${event.sourceName} $source after consuming ${resource.entityId}"
                } else unambiguousMana = false
            }
            is SpellCastEvent -> if (unambiguousMana && event.casterId == focal && source in event.spentManaSourceIds) {
                spentOn = "$at ${event.cardName} ${event.spellEntityId} from $source"
                unambiguousMana = false
            }
            is AbilityActivatedEvent -> if (first && action == uses.other && event.sourceId == uses.other.sourceId) {
                committed = event.abilityEntityId
                events += "$at activated ${event.sourceName} ${event.abilityEntityId}"
            }
            is AbilityResolvedEvent -> if (event.abilityEntityId != null && event.abilityEntityId == committed) {
                events += "$at resolved ${event.sourceName} ${event.abilityEntityId} with " +
                    native.filter { it !is AbilityResolvedEvent && it !is PriorityChangedEvent }.joinToString { it.kind() }
                events += native.filterIsInstance<DamageDealtEvent>().filter { it.sourceId == uses.other.sourceId }
                    .map { "$at ${it.amount} damage to ${it.targetName} ${it.targetId}" }
            }
            is AbilityTriggeredEvent -> if (departure != null && event.controllerId == focal)
                events += "$at trigger ${event.sourceName} ${event.abilityEntityId}"
            is AttackersDeclaredEvent -> if (resource.entityId in event.attackers && before.isCurrentObject(resource)) attacks++
            is DamageDealtEvent -> if (event.isCombatDamage && event.targetId == shell && event.sourceLastKnown?.objectRef == resource)
                combatDamage += event.amount
            is PlayerLostEvent -> losses += "${event.playerId}/${event.reason}"
            else -> Unit
        }
        // A mana unit may expire or pay an activation instead of a spell.
        if (native.any { it is StepChangedEvent } || native.any { it is ManaSpentEvent } &&
            native.none { it is SpellCastEvent }) unambiguousMana = false
    }

    fun finish(choice: String, seed: Long?, stop: String, failure: String?, count: Int, state: GameState) =
        UseOutcome(choice, seed, stop, failure, count, paidAt, firstMana, spentOn, laterConsumedAt, attacks, combatDamage,
            root.start.players.map(state::life), losses, state.isCurrentObject(resource), events, stateDigest(state))
}

class CompetingResourceUsesTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("native-gameplay registers native token templates on its normal CLI path") {
        val request = GameplayRequest(listOf(
            listOf("Strike It Rich", "Mountain", "Evolving Wilds", "Mogg Fanatic") + List(8) { "Mountain" },
            List(12) { "Mountain" }), engineSeed = 1000, policySeed = 2000, samples = 8,
            traces = 8, turns = 2, actions = 90, prepared = true)
        val output = Files.createTempDirectory("native-token-cli")
        try {
            val input = output.resolve("input.json")
            val report = output.resolve("result.json")
            Files.writeString(input, Json.encodeToString(request))
            runCli(arrayOf("research", "native-gameplay", "--request", input.toString(), "--output", report.toString()),
                { catalog }, {}, { error(it) }) shouldBe 0
            val traces = Json.parseToJsonElement(Files.readString(report)).jsonObject.getValue("traces").jsonArray
                .map { labNativeJson.decodeFromJsonElement<Trace>(it) }
            check(traces.any { trace -> trace.replayed && trace.steps.any { row ->
                row.events.filterIsInstance<ResolvedEvent>().any { it.name == "Strike It Rich" } &&
                    row.events.filterIsInstance<ZoneChangeEvent>().any {
                        it.entityName == "Treasure" && it.fromZone == null && it.toZone == Zone.BATTLEFIELD
                    }
            } })
        } finally {
            Files.deleteIfExists(output.resolve("result.json"))
            Files.deleteIfExists(output.resolve("input.json"))
            Files.deleteIfExists(output)
        }
    }

    test("sample competing native expenditures without changing the ordinary trajectory") {
        if (System.getenv("MODEL_C_COMPETING_RESOURCES") != "1") return@test
        val input = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/commander-resistance-request.json")
        val fixture = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(input))
        val pressure = fixture.conditions.single { it.pressure == EvaluationPressure.COMBAT_RESISTANCE }
        val populations = fixture.decks.asReversed().map {
            it.id to commanderGameplayRequest(it, pressure, 40, 1800)
        } + ("carrier-thrall-slot" to slotPopulation("Carrier Thrall"))
        var roots = 0
        var starts = 0
        var screening = 0
        val stops = sortedMapOf<String, Int>()
        val elapsed = measureTimeMillis {
            study@ for ((deck, request) in populations) {
                val services = nativeResearchServices(gameplayDefinitions(catalog, request))
                val runner = if (request.commanders.isEmpty()) NativeGameplay(services, request, expandedCompletions = true,
                    deferFailedAutoPay = true) else commanderGameplay(request, services, CommanderPressure(pressure, services))
                val seeds = if (request.commanders.isEmpty()) 362012L..362023L else 362000L..362011L
                for (engineSeed in seeds) {
                    val policySeed = engineSeed + 10_000
                    val start = runner.start(engineSeed)
                    val metrics = GameplayMetrics()
                    val cursor = runner.checkpoint(start, policySeed, metrics, retain = true, branchable = true)
                    var selected: ResourceUses? = null
                    var prefix = 0
                    var digest: String? = null
                    val scan = runner.advance(cursor, request.turns, Long.MAX_VALUE, metrics, observeOffers = { state, offers ->
                        if (selected == null) competingUses(runner, state, offers, start.players.first())?.let {
                            selected = it
                            prefix = cursor.submissions
                            digest = stateDigest(state)
                        }
                    })
                    starts++
                    screening += cursor.submissions
                    stops.count(scan.stop)
                    println("USE_SCAN $deck $engineSeed ${cursor.submissions} ${scan.stop} ${scan.failure} ${selected != null}")
                    val uses = selected ?: continue
                    val root = runner.checkpoint(start, policySeed, GameplayMetrics(), retain = true, branchable = true)
                    runner.advance(root, request.turns, Long.MAX_VALUE, GameplayMetrics(), checkpointAfterSubmissions = prefix)
                        .stop shouldBe "DECISION_CHECKPOINT"
                    val rootDigest = stateDigest(root.state)
                    rootDigest shouldBe digest
                    root.records shouldBe scan.steps.take(prefix)
                    fun continueWith(choice: String, suffix: Long?, first: GameAction?): Pair<Trajectory, UseOutcome> {
                        val fork = root.fork(suffix)
                        val observer = UseObserver(root, uses)
                        val path = runner.advance(fork, request.turns, Long.MAX_VALUE, GameplayMetrics(), firstSubmission = first,
                            observeTransaction = { row, before, _ -> observer.observe(fork.submissions, row.submission, before, row.events) })
                        path.steps.take(prefix) shouldBe root.records
                        check(path.steps[prefix].outcome !is Outcome.Rejected)
                        runner.trace(start, path, 0, engineSeed, policySeed, prefix, BranchLineage(0, suffix)).replayed shouldBe true
                        return path to observer.finish(choice, suffix, path.stop, path.failure, fork.submissions - prefix, path.state)
                    }
                    val (unchanged, reference) = continueWith("unchanged", null, null)
                    unchanged.steps shouldBe scan.steps
                    stateDigest(unchanged.state) shouldBe stateDigest(scan.state)
                    val outcomes = mutableListOf(reference)
                    for ((index, action) in uses.actions.withIndex()) {
                        val label = listOf("mana", "nonmana", "pass")[index]
                        val observer = UseObserver(root, uses)
                        val isolated = resolveIntervention(runner, root.state, action, stopOnDecision = true)
                        var before = root.state
                        isolated.forEachIndexed { i, result ->
                            observer.observe(prefix + i + 1, if (i == 0) action else null, before, result.events)
                            before = result.state
                        }
                        val boundary = before.pendingDecision?.kind()
                        val control = observer.finish("$label-isolated", null, if (boundary == null) "STACK_SETTLED" else "DECISION",
                            boundary, isolated.size, before)
                        (control.paidAt != null) shouldBe (index != 2)
                        if (index != 2) control.retained shouldBe false
                        outcomes += control
                        for (suffix in 462001L..462004L) outcomes += continueWith(label, suffix, action).second
                    }
                    stateDigest(root.state) shouldBe rootDigest
                    fun name(id: EntityId) = "${root.state.cardName(id)} ${id.value}"
                    println("USE_ROOT " + Json.encodeToString(UsesRoot(deck, engineSeed, policySeed, prefix, root.state.turnNumber,
                        rootDigest, name(uses.resource), name(uses.mana.sourceId), name(uses.other.sourceId),
                        checkNotNull(unchanged.steps[prefix].submission), uses.actions, outcomes)))
                    roots++
                    if (roots == 3) break@study
                }
            }
        }
        println("USE_BUDGET starts=$starts roots=$roots screeningSubmissions=$screening stops=$stops elapsedMs=$elapsed")
    }
})
