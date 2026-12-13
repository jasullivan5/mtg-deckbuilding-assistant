package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import com.wingedsheep.sdk.scripting.AbilityTriggerCause
import com.wingedsheep.sdk.core.Zone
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
import kotlin.system.measureNanoTime

private const val horizon = 20
private const val submissionsPerPath = 960

@Serializable
private data class InteractionPopulations(val opponent: List<String>, val seat1: Map<String, List<String>>)

@Serializable
private data class Split(val path: String, val prefix: Int, val turn: Int, val family: String,
    val original: String, val alternative: String, val spine: Int?, val immediate: List<List<String>> = emptyList())

@Serializable
private data class Chain(val producer: String, val turn: Int, val at: Int, val tokens: List<String>,
    val triggers: List<String>, val damage: Int)

@Serializable
private data class Endpoint(val path: String, val stop: String, val failure: String?, val submissions: Int,
    val turn: Int, val life: List<Int>, val chains: List<Chain>, val loss: String?, val closingDamage: List<String>)

@Serializable
private data class RootRow(val seed: Long, val work: Int, val cumulativeWork: Int, val wallNs: Long, val cumulativeNs: Long,
    val enumerationNs: Long, val processingNs: Long, val probeNs: Long, val forkNs: Long, val windows: Int,
    val validations: Int, val splits: List<Split>, val ends: List<Endpoint>)

private data class Leaf(val label: String, val trajectory: Trajectory)

private fun immediateEffects(step: StepRecord): List<String> = step.events.mapNotNull {
    when (it) {
        is SpellCastEvent -> "spent ${it.totalManaSpent} to cast ${it.cardName}"
        is DamageDealtEvent -> "damage ${it.sourceName} -> ${it.targetId} for ${it.amount}"
        is ZoneChangeEvent -> if (it.toZone in listOf(Zone.BATTLEFIELD, Zone.GRAVEYARD, Zone.EXILE))
            "${it.entityName} ${it.fromZone}->${it.toZone}" else null
        else -> null
    }
}

private fun runner(catalog: Catalog, decks: List<List<String>>, expanded: Boolean = false): NativeGameplay {
    val request = GameplayRequest(decks, turns = horizon, actions = submissionsPerPath,
        variant = GameplayVariant.EXTENDED, recordTrajectories = true)
    val registry = CardRegistry().apply { register(gameplayDefinitions(catalog, request)) }
    return NativeGameplay(EngineServices(registry), request, expandedCompletions = expanded)
}

private fun GameState.label(action: GameAction): String {
    val actor = action.playerId.value
    return "$actor " + when (action) {
        is CastSpell -> "cast ${cardName(action.cardId)}"
        is ActivateAbility -> "activate ${cardName(action.sourceId)}"
        is DeclareAttackers -> "attack ${action.attackers.keys.map(::cardName).sorted()}"
        is DeclareBlockers -> "block ${action.blockers.keys.map(::cardName).sorted()}"
        else -> action.kind()
    }
}

private fun endpoint(start: Start, leaf: Leaf): Endpoint {
    val path = leaf.trajectory
    val opponent = start.players.last()
    val damageByTrigger = mutableMapOf<String, Int>()
    for (row in path.steps) {
        val damage = row.events.filterIsInstance<DamageDealtEvent>().filter { it.targetId == opponent && it.amount == 1 }
        val resolutions = row.events.filterIsInstance<AbilityResolvedEvent>().filter { it.sourceName == "Impact Tremors" }
        val resolution = resolutions.singleOrNull() ?: continue
        if (damage.singleOrNull()?.sourceId == resolution.sourceId) {
            resolution.abilityEntityId?.let { damageByTrigger[it.value] = 1 }
        }
    }
    val chains = path.steps.mapIndexedNotNull { index, row ->
        val producer = when {
            row.events.filterIsInstance<ResolvedEvent>().any { it.name == "Dragon Fodder" } -> "Dragon Fodder"
            row.events.filterIsInstance<AbilityResolvedEvent>().any { it.sourceName == "Goblin Instigator" } -> "Goblin Instigator"
            else -> return@mapIndexedNotNull null
        }
        val tokens = row.events.filterIsInstance<ZoneChangeEvent>()
            .filter { it.toZone == Zone.BATTLEFIELD && it.entityName == "Goblin Token" }.map { it.entityId.value }
        if (tokens.size != if (producer == "Dragon Fodder") 2 else 1) return@mapIndexedNotNull null
        val triggers = row.events.filterIsInstance<AbilityTriggeredEvent>()
            .filter { it.sourceName == "Impact Tremors" && it.triggerCause == AbilityTriggerCause.PERMANENT_ENTERING }
            .groupBy { it.sourceId }.values.map { batch -> batch.mapNotNull { it.abilityEntityId?.value } }
            .filter { batch -> batch.distinct().size == tokens.size && batch.all { it in damageByTrigger } }
        if (triggers.isEmpty()) return@mapIndexedNotNull null
        Chain(producer, row.turn, index + 1, tokens, triggers.flatten(), triggers.sumOf { it.size })
    }
    val closing = path.steps.lastOrNull { row -> row.events.any { it is PlayerLostEvent } }
    val loss = closing?.events?.filterIsInstance<PlayerLostEvent>()?.joinToString("+") {
        "${if (it.playerId == opponent) "opponent" else "focal"}/${it.reason}"
    }
    val closingDamage = closing?.events?.filterIsInstance<DamageDealtEvent>()?.filter { it.targetIsPlayer }
        ?.map { "${it.sourceName}/${if (it.isCombatDamage) "combat" else "effect"}" }?.distinct()?.sorted().orEmpty()
    return Endpoint(leaf.label, path.stop, path.failure, path.steps.count { it.submission != null }, path.state.turnNumber,
        start.players.map(path.state::life), chains, loss, closingDamage)
}

class SuccessiveBranchingTest : FunSpec({
    test("successive native decisions and fresh starts share work budgets") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val fixture = Json { ignoreUnknownKeys = true }.decodeFromString<InteractionPopulations>(
            Files.readString(root.resolve("docs/evidence/model-c/interaction-populations.json")))
        val catalog = Catalog()
        val native = runner(catalog, listOf(fixture.seat1.getValue("both"), fixture.opponent))
        val pilotOnly = System.getenv("MODEL_C_SUCCESSIVE_PILOT") == "1"
        val batches = if (pilotOnly) listOf(240_000L to 3_000) else
            listOf(240_000L to 3_000, 241_000L to 15_000, 242_000L to 15_000)

        for ((batch, budget) in batches) {
            val variantOrder = if (batch == 242_000L) listOf(true, false) else listOf(false, true)
            for (branching in variantOrder) {
                val variant = if (branching) "successive" else "fresh"
                var totalWork = 0
                var totalNs = 0L
                var index = 0
                var witnessPriority = 0
                var witness: (() -> Unit)? = null
                while (totalWork < budget) {
                    val sample = index++
                    val seed = batch + sample
                    val policy = seed + 10_000
                    val allocation = Random(seed + 20_000)
                    val metrics = GameplayMetrics()
                    val splits = mutableListOf<Split>()
                    val leaves = mutableListOf<Leaf>()
                    var forkNs = 0L
                    var windows = 0
                    var validations = 0
                    lateinit var start: Start
                    lateinit var results: List<Endpoint>
                    val wallNs = measureNanoTime {
                        start = native.start(seed)
                        val game = native.checkpoint(start, policy, metrics, retain = true, branchable = branching)
                        // Each selected family keeps the original leaf and at most two additional leaves.
                        fun explore(cursor: GameplayCheckpoint, label: String, depth: Int, firstTurn: Int,
                            first: GameAction? = null) {
                            val probe = if (depth > 0 && firstTurn <= 16) DecisionProbe(allocation, 16, firstTurn) else null
                            val result = native.advance(cursor, horizon, Long.MAX_VALUE, metrics,
                                firstSubmission = first, probe = probe)
                            windows += probe?.windows ?: 0
                            validations += probe?.validations ?: 0
                            val pair = probe?.choice
                            if (pair == null) {
                                leaves += Leaf(label, result)
                                return
                            }
                            result.stop shouldBe "DECISION_CHECKPOINT"
                            val spine = if (depth == 2) allocation.nextInt(2) else null
                            val prefix = cursor.submissions
                            val turn = cursor.state.turnNumber
                            splits += Split(label, prefix, turn, pair.family, cursor.state.label(pair.original),
                                cursor.state.label(pair.alternative), spine)
                            val parentState = cursor.state
                            listOf(pair.original, pair.alternative).forEachIndexed { choice, action ->
                                lateinit var fork: GameplayCheckpoint
                                forkNs += measureNanoTime { fork = cursor.fork() }
                                explore(fork, "$label$choice", if (choice == spine) 1 else 0, turn + 1, action)
                            }
                            check(cursor.state === parentState && cursor.submissions == prefix && cursor.records.size == prefix)
                        }
                        explore(game, "", if (branching && (seed - batch) % 2 == 0L) 2 else 0, 5)
                        results = leaves.map { endpoint(start, it) }
                        splits.replaceAll { split ->
                            split.copy(immediate = (0..1).map { choice ->
                                val witness = leaves.first { it.label.startsWith("${split.path}$choice") }
                                immediateEffects(witness.trajectory.steps[split.prefix])
                            })
                        }
                    }
                    val inherited = splits.sumOf { it.prefix }
                    check(results.sumOf { it.submissions } == metrics.submitted + inherited)
                    check(results.all { it.submissions <= submissionsPerPath })
                    totalWork += metrics.submitted
                    totalNs += wallNs
                    val row = RootRow(seed, metrics.submitted, totalWork, wallNs, totalNs, metrics.enumerationNs,
                        metrics.processNs, metrics.probeNs, forkNs, windows, validations, splits, results)
                    println("MODEL_C_SUCCESSIVE_ROOT $variant $batch " + Json.encodeToString(row))
                    val original = results.first()
                    val alternatives = results.drop(1)
                    val uniqueProducer = alternatives.any { row -> row.chains.any { chain ->
                        original.chains.none { it.producer == chain.producer }
                    } }
                    val improvement = alternatives.any { it.loss?.startsWith("opponent/") == true && it.loss != original.loss }
                    val priority = when {
                        splits.size == 2 && (uniqueProducer || improvement) -> 4
                        splits.size == 2 && alternatives.any { it.chains.isNotEmpty() } -> 3
                        splits.size == 2 -> 2
                        original.chains.isNotEmpty() || original.loss != null -> 1
                        else -> 0
                    }
                    if (priority > witnessPriority) {
                        witnessPriority = priority
                        witness = {
                            val ordinary = native.explore(start, policy, Long.MAX_VALUE, GameplayMetrics(), true)
                            fun nativeSteps(path: Trajectory) = path.steps.map { Triple(it.submission, it.outcome, it.events) }
                            nativeSteps(leaves.first().trajectory) shouldBe nativeSteps(ordinary)
                            stateDigest(leaves.first().trajectory.state) shouldBe stateDigest(ordinary.state)
                            for ((leaf, outcome) in leaves.zip(results)) {
                                var size = 0
                                val ns = measureNanoTime {
                                    val trace = native.trace(start, leaf.trajectory, sample, seed, policy)
                                    size = labNativeJson.encodeToString(trace).toByteArray().size
                                    trace.replayed shouldBe true
                                }
                                val trace = stateDigest(leaf.trajectory.state)
                                val excerpt = leaf.trajectory.steps.mapIndexedNotNull { i, step ->
                                    val split = splits.any { i == it.prefix }
                                    val events = step.events.mapNotNull {
                                        when (it) {
                                            is SpellCastEvent -> if (split || it.cardName in setOf("Impact Tremors", "Dragon Fodder",
                                                "Goblin Instigator")) "cast ${it.cardName} ${it.spellEntityId} mana=${it.totalManaSpent}" else null
                                            is AbilityTriggeredEvent -> if (it.sourceName == "Impact Tremors")
                                                "trigger ${it.sourceId} ${it.abilityEntityId}" else null
                                            is AbilityResolvedEvent -> if (it.sourceName == "Impact Tremors")
                                                "resolve ${it.sourceId} ${it.abilityEntityId}" else null
                                            is PlayerLostEvent -> "loss ${it.playerId} ${it.reason}"
                                            else -> null
                                        }
                                    }
                                    if (!split && events.isEmpty()) null else
                                        "${i + 1} t${step.turn} ${step.submission?.kind()} ${events.joinToString("; ")}"
                                }
                                println("MODEL_C_SUCCESSIVE_REPLAY $variant $batch " + buildJsonObject {
                                    put("seed", seed); put("path", leaf.label); put("digest", trace)
                                    put("replayNs", ns); put("bytes", size)
                                    put("excerpt", Json.encodeToJsonElement(excerpt)); put("end", Json.encodeToJsonElement(outcome))
                                })
                            }
                        }
                    }
                }
                witness?.invoke()
            }
        }
    }
})

class ExplorationDecisionCoverageTest : FunSpec({
    test("native Recruiter honors distinct sampled reorder alternatives") {
        val cards = listOf("Goblin Recruiter", "Goblin Motivator", "Goblin Piker") + List(11) { "Mountain" }
        val native = runner(Catalog(), listOf(cards, List(14) { "Mountain" }), expanded = true)
        val start = native.start(243_000)
        val (player, _) = start.players
        var state = start.state.copy(activePlayerId = player, priorityPlayerId = player,
            step = Step.PRECOMBAT_MAIN, phase = Step.PRECOMBAT_MAIN.phase)
        val cardsByName = state.entities.keys.filter { state.logicalZone(it)?.ownerId == player }.groupBy(state::cardName)
        fun put(id: EntityId, zone: Zone) {
            val from = checkNotNull(state.logicalZone(id))
            val to = ZoneKey(player, zone)
            if (from != to) state = state.moveToZone(id, from, to)
        }
        val recruiter = cardsByName.getValue("Goblin Recruiter").single()
        put(recruiter, Zone.HAND)
        val options = listOf("Goblin Motivator", "Goblin Piker").map { cardsByName.getValue(it).single() }
        options.forEach { put(it, Zone.LIBRARY) }
        cardsByName.getValue("Mountain").take(2).forEach { put(it, Zone.BATTLEFIELD) }
        val cast = native.execute(state, CastSpell(player, recruiter))
        cast.error shouldBe null
        state = cast.state
        repeat(10) {
            if (state.pendingDecision == null) {
                val pass = native.execute(state, PassPriority(checkNotNull(state.priorityPlayerId)))
                pass.error shouldBe null
                state = pass.state
            }
        }
        val select = checkNotNull(state.pendingDecision)
        val choose = native.execute(state, SubmitDecision(player, CardsSelectedResponse(select.id, options)))
        choose.error shouldBe null
        val root = choose.state
        val pending = root.pendingDecision as ReorderLibraryDecision
        val digest = stateDigest(root)
        NativeSampling.decision(pending, Random(1)).action shouldBe null
        NativeSampling.decision(pending.copy(cards = List(13) { EntityId("large$it") }),
            Random(1), expanded = true).action shouldBe null
        val orders = (0..20).map {
            NativeSampling.decision(pending, Random(it), expanded = true).action as SubmitDecision
        }.distinct()
        orders.size shouldBe 2
        val digests = orders.map { submission ->
            val order = (submission.response as OrderedResponse).orderedObjects
            val processed = native.execute(root, submission)
            processed.error shouldBe null
            processed.state.getZone(player, Zone.LIBRARY).take(2) shouldBe order
            processed.events.filterIsInstance<LibraryReorderedEvent>().size shouldBe 1
            println("MODEL_C_COVERAGE_REORDER order=${order.map(root::cardName)} digest=${stateDigest(processed.state)}")
            stateDigest(processed.state)
        }
        digests.distinct().size shouldBe 2
        stateDigest(root) shouldBe digest
    }

    test("sacrifice mana requires a native activation before the advertised cast") {
        val deck = listOf("Skirk Prospector", "Goblin Piker", "Goblin Motivator") + List(11) { "Mountain" }
        val native = runner(Catalog(), listOf(deck, List(14) { "Mountain" }))
        val start = native.start(243_001)
        val player = start.players.first()
        var state = start.state.copy(activePlayerId = player, priorityPlayerId = player,
            step = Step.PRECOMBAT_MAIN, phase = Step.PRECOMBAT_MAIN.phase)
        fun put(name: String, zone: Zone): EntityId {
            val id = state.entities.keys.single { state.cardName(it) == name }
            val from = checkNotNull(state.logicalZone(id))
            val to = ZoneKey(player, zone)
            if (from != to) state = state.moveToZone(id, from, to)
            return id
        }
        val prospector = put("Skirk Prospector", Zone.BATTLEFIELD)
        val piker = put("Goblin Piker", Zone.BATTLEFIELD)
        val motivator = put("Goblin Motivator", Zone.HAND)
        val offers = native.rootOffers(start.copy(state = state))
        val cast = offers.single { (it.action as? CastSpell)?.cardId == motivator }
        cast.affordable shouldBe true
        cast.autoTapPreview shouldBe null
        val sampled = NativeSampling.action(state, cast, Random(7)).action
        sampled shouldBe cast.action
        val rejected = native.execute(state, cast.action)
        rejected.error shouldBe "Not enough mana to auto-pay"
        val mana = offers.single { it.isManaAbility && (it.action as? ActivateAbility)?.sourceId == prospector }
        mana.affordable shouldBe true
        val activation = (mana.action as ActivateAbility).copy(costPayment =
            AdditionalCostPayment(sacrificedPermanents = listOf(piker)))
        val activated = native.execute(state, activation)
        activated.error shouldBe null
        activated.state.logicalZone(piker)?.zoneType shouldBe Zone.GRAVEYARD
        val paid = native.execute(activated.state, cast.action)
        paid.error shouldBe null
        paid.events.filterIsInstance<SpellCastEvent>().single().totalManaSpent shouldBe 1
        println("MODEL_C_COVERAGE_PAYMENT affordable=${cast.affordable} preview=${cast.autoTapPreview} " +
            "error=${rejected.error} sacrificed=${piker.value} paid=${motivator.value} digest=${stateDigest(paid.state)}")
    }
})
