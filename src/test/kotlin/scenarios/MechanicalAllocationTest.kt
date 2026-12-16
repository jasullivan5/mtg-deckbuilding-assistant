package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.handlers.PredicateContext
import com.wingedsheep.engine.legalactions.EnumerationMode
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.battlefield.AttachedToComponent
import com.wingedsheep.engine.state.components.player.ManaPoolComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AbilityId
import com.wingedsheep.sdk.scripting.conditions.EntityMatches
import com.wingedsheep.sdk.scripting.filters.unified.Scope
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import dev.mtg.assistant.scenarioDriver
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.IdentityHashMap
import kotlin.random.Random
import kotlin.system.measureNanoTime

private const val studyTurns = 23
private const val pathCap = 1_050

private class EquipSignals(definitions: List<CardDefinition>, private val services: EngineServices) {
    private data class Binding(val root: ActionEvidence, val relation: AttachmentRelationship,
        val conditions: List<AttachmentDependency>, val routes: Set<AbilityId>)

    private val facts = PathwayExtractor().extract(definitions)
    private val bindings = facts.actions.filter { it.face == "front" && it.path == "script" }.mapNotNull { root ->
        val relation = root.attachment?.takeIf { it.support == Verdict.MATCH && it.equipRoutes.isNotEmpty() }
            ?: return@mapNotNull null
        val conditions = relation.dependencies.filter {
            it.verdict == Verdict.MATCH && it.conditionSupport == Verdict.MATCH && it.condition is EntityMatches &&
                it.recipientGroup?.scope == Scope.AttachedTo
        }
        if (conditions.isEmpty()) return@mapNotNull null
        val card = definitions.single { it.name == root.card }
        val routes = relation.equipRoutes.map {
            val index = it.actionId.substringAfterLast('[').substringBefore(']').toInt()
            card.script.activatedAbilities[index].id
        }.toSet()
        root.card to Binding(root, relation, conditions, routes)
    }.toMap()

    fun declarations() = bindings.values.flatMap { binding ->
        binding.conditions.map { dependency ->
            "${binding.root.card}|${dependency.path}|${dependency.kind}|${dependency.condition?.description}"
        }
    }

    fun alternatives(state: GameState, original: GameAction, offers: List<LegalAction>): List<ActivateAbility> {
        val originalEquip = original as? ActivateAbility
        return offers.flatMap { offer ->
            val activate = offer.action as? ActivateAbility ?: return@flatMap emptyList()
            if (!offer.affordable || offer.targetRequirements != null ||
                state.logicalZone(activate.sourceId)?.zoneType != Zone.BATTLEFIELD) return@flatMap emptyList()
            val binding = bindings[state.cardName(activate.sourceId)] ?: return@flatMap emptyList()
            if (activate.abilityId !in binding.routes || state.projectedState.hasLostAllAbilities(activate.sourceId))
                return@flatMap emptyList()
            val existing = state.getEntity(activate.sourceId)?.get<AttachedToComponent>()?.targetId
            fun signature(host: EntityId) = binding.conditions.map { dependency ->
                services.predicateEvaluator.matches(state, state.projectedState, host,
                    (dependency.condition as EntityMatches).filter,
                    PredicateContext(controllerId = activate.playerId, sourceId = activate.sourceId))
            }
            val originalHost = originalEquip?.takeIf { it.sourceId == activate.sourceId && it.abilityId == activate.abilityId }
                ?.targets?.singleOrNull()?.let { (it as? ChosenTarget.Permanent)?.entityId }
            val comparison = (originalHost ?: existing)?.let(::signature) ?: binding.conditions.map { false }
            offer.validTargets.orEmpty().distinct().mapNotNull { target ->
                if (target == existing || target == originalHost ||
                    state.logicalZone(target)?.zoneType != Zone.BATTLEFIELD || signature(target) == comparison) null
                else activate.copy(targets = listOf(ChosenTarget.Permanent(target)))
            }
        }
    }

    fun observe(state: GameState, event: PermanentAttachedEvent): AttachmentResult? {
        val binding = bindings[event.attachmentName] ?: return null
        val source = state.objectRef(event.attachmentId)
        val host = state.objectRef(event.attachedToId)
        val conditions = if (source == null || host == null) emptyList() else binding.conditions.map {
            binding.relation.observePrerequisites(binding.root, it, state, services, source, host)
        }
        val gate = when {
            conditions.any { it.attachment.verdict == Verdict.MATCH && it.activeSource == Verdict.MATCH &&
                it.recipientMembership == Verdict.MATCH && it.hostCondition == Verdict.MATCH } -> Verdict.MATCH
            conditions.isEmpty() || conditions.any { it.hostCondition == null } -> Verdict.UNKNOWN
            else -> Verdict.NO_MATCH
        }
        val projected = state.projectedState
        val id = event.attachedToId
        return AttachmentResult(event.attachmentName, event.attachmentId.value, state.cardName(id), id.value,
            gate, projected.getPower(id), projected.getToughness(id),
            listOf(Keyword.HEXPROOF, Keyword.VIGILANCE).filter { projected.hasKeyword(id, it) }.map { it.name })
    }
}

@Serializable
private data class AttachmentResult(val equipment: String, val source: String, val host: String, val recipient: String,
    val gate: Verdict, val power: Int?, val toughness: Int?, val keywords: List<String>) {
    val conditionActive get() = gate == Verdict.MATCH
    fun key() = "$equipment → $host"
}

private enum class Allocation { FRESH, SUCCESSIVE, MECHANICAL }

@Serializable
private data class AllocationSplit(val path: String, val prefix: Int, val turn: Int, val family: String,
    val guided: Boolean, val contrastsGate: Boolean, val original: String, val alternate: String, val continuedChild: Int?)

@Serializable
private data class AllocationEnd(val path: String, val stop: String, val failure: String?, val turn: Int,
    val life: List<Int>, val loss: String?, val damage: List<String>, val attachments: List<AttachmentResult>,
    val submissions: Int, val digest: String)

@Serializable
private data class AllocationRoot(val seed: Long, val opening: List<String>, val work: Int, val wallNs: Long,
    val enumerateNs: Long, val processingNs: Long, val probeNs: Long, val forkNs: Long, val observeNs: Long,
    val windows: Int, val validations: Int, val opportunities: Int, val opportunityPairs: List<String>,
    val splits: List<AllocationSplit>, val ends: List<AllocationEnd>)

private fun describe(state: GameState, action: GameAction): String = when (action) {
    is ActivateAbility -> "${state.cardName(action.sourceId)} → " +
        action.targets.joinToString { (it as? ChosenTarget.Permanent)?.entityId?.let(state::cardName) ?: it.toString() }
    is CastSpell -> "${state.cardName(action.cardId)} cast"
    else -> action.kind()
}

private data class AllocationRun(val start: Start, val row: AllocationRoot, val trajectories: List<Trajectory>)


private fun family(native: NativeGameplay, signals: EquipSignals, allocation: Allocation, seed: Long, sample: Int): AllocationRun {
    val metrics = GameplayMetrics()
    val splits = mutableListOf<AllocationSplit>()
    val leaves = mutableListOf<Pair<String, Trajectory>>()
    val evidence = IdentityHashMap<StepRecord, List<AttachmentResult>>()
    val opportunities = sortedSetOf<String>()
    val allocationRandom = Random(seed + 20_000)
    var windows = 0
    var opportunityWindows = 0
    var validations = 0
    var observeNs = 0L
    var forkNs = 0L
    lateinit var start: Start
    lateinit var results: List<AllocationEnd>
    val wallNs = measureNanoTime {
        start = native.start(seed)
        val focal = start.players.first()
        val game = native.checkpoint(start, seed + 10_000, metrics, retain = true, branchable = allocation != Allocation.FRESH)
        fun explore(cursor: GameplayCheckpoint, path: String, depth: Int, firstTurn: Int, first: GameAction? = null) {
            var guided = false
            var selected = emptyList<ActivateAbility>()
            val probe = DecisionProbe(allocationRandom, 18, 4) { state, original, offers ->
                observeNs += measureNanoTime {
                    selected = if (original.playerId == focal) signals.alternatives(state, original, offers) else emptyList()
                    if (selected.isNotEmpty()) {
                        opportunityWindows++
                        opportunities += selected.map { describe(state, it) }
                    }
                }
                val reserved = allocation == Allocation.MECHANICAL && sample % 6 != 0
                guided = reserved && selected.isNotEmpty()
                when {
                    depth == 0 || state.turnNumber < firstTurn -> emptyList()
                    guided -> selected
                    reserved && state.turnNumber < 13 -> emptyList()
                    else -> null
                }
            }
            val result = native.advance(cursor, studyTurns, Long.MAX_VALUE, metrics, firstSubmission = first, probe = probe,
                observeTransaction = { step, _, state ->
                    for (event in step.events) {
                        if (event !is PermanentAttachedEvent || event.controllerId != focal) continue
                        observeNs += measureNanoTime {
                            signals.observe(state, event)?.let { evidence[step] = evidence[step].orEmpty() + it }
                        }
                    }
                })
            windows += probe.windows
            validations += probe.validations
            val choice = probe.choice
            if (choice == null) {
                leaves += path to result
                return
            }
            check(result.stop == "DECISION_CHECKPOINT")
            val boundary = cursor.state
            val prefix = cursor.submissions
            val spine = if (depth == 2) allocationRandom.nextInt(2) else null
            splits += AllocationSplit(path, prefix, boundary.turnNumber, choice.family, guided, choice.alternative in selected,
                describe(boundary, choice.original), describe(boundary, choice.alternative), spine)
            for ((index, action) in listOf(choice.original, choice.alternative).withIndex()) {
                lateinit var fork: GameplayCheckpoint
                forkNs += measureNanoTime { fork = cursor.fork() }
                explore(fork, "$path$index", if (index == spine) 1 else 0, boundary.turnNumber + 1, action)
            }
            check(cursor.state === boundary && cursor.submissions == prefix && cursor.records.size == prefix)
        }
        explore(game, "", if (allocation != Allocation.FRESH && sample % 2 == 0) 2 else 0, 4)
        results = leaves.map { (path, trajectory) ->
            val events = trajectory.steps.flatMap { it.events }
            AllocationEnd(path, trajectory.stop, trajectory.failure, trajectory.state.turnNumber, start.players.map(trajectory.state::life),
                events.filterIsInstance<PlayerLostEvent>().joinToString { "${it.playerId.value}/${it.reason}" }.ifEmpty { null },
                events.filterIsInstance<DamageDealtEvent>().filter { it.targetId == start.players.last() && it.targetIsPlayer }
                    .map { "${it.sourceName}/${if (it.isCombatDamage) "combat" else "effect"}" }.distinct().sorted(),
                trajectory.steps.flatMap { evidence[it].orEmpty() }.distinct(),
                trajectory.steps.count { it.submission != null }, stateDigest(trajectory.state))
        }
    }
    check(results.sumOf { it.submissions } == metrics.submitted + splits.sumOf { it.prefix })
    check(results.all { it.submissions <= pathCap })
    return AllocationRun(start, AllocationRoot(seed, start.state.getZone(start.players.first(), Zone.HAND).map(start.state::cardName),
        metrics.submitted, wallNs, metrics.enumerationNs, metrics.processNs, metrics.probeNs, forkNs, observeNs, windows, validations,
        opportunityWindows, opportunities.toList(), splits, results), leaves.map { it.second })
}

internal fun allocationDecks(initialPilot: Boolean): List<List<String>> {
    val focal = if (initialPilot) mapOf("Mountain" to 14, "Champion's Helm" to 2, "True-Faith Censer" to 2,
        "Goblin Piker" to 3, "Krenko, Mob Boss" to 2, "Prodigal Pyromancer" to 3, "Mogg Fanatic" to 2)
    else mapOf("Mountain" to 12, "Champion's Helm" to 3, "True-Faith Censer" to 3,
        "Goblin Piker" to 3, "Zurgo Bellstriker" to 2, "Monastery Swiftspear" to 3, "Mogg Fanatic" to 2)
    val opposing = if (initialPilot) mapOf("Mountain" to 15, "Shock" to 5, "Shatter" to 2, "Goblin Piker" to 4, "Hill Giant" to 3)
    else mapOf("Mountain" to 15, "Shock" to 3, "Shatter" to 1, "Raging Goblin" to 3, "Goblin Piker" to 4, "Hill Giant" to 3)
    return listOf(focal, opposing).map { deck -> deck.flatMap { (card, count) -> List(count) { card } } }
}

class MechanicalAllocationTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))

    for ((equipment, special) in listOf("Champion's Helm" to "Krenko, Mob Boss", "True-Faith Censer" to "Prodigal Pyromancer")) {
        test("$equipment allocation preserves both mechanically distinct native targets") {
            val definitions = listOf(equipment, special, "Goblin Piker", "Sword of the Animist").map(::card)
            val driver = scenarioDriver(*definitions.toTypedArray())
            val actor = driver.player1
            val signals = EquipSignals(definitions, driver.services)
            signals.declarations().single().substringBefore('|') shouldBe equipment
            val source = driver.putPermanentOnBattlefield(actor, equipment)
            val qualifying = driver.putCreatureOnBattlefield(actor, special)
            val ordinary = driver.putCreatureOnBattlefield(actor, "Goblin Piker")
            driver.giveColorlessMana(actor, 2)
            val base = driver.state
            val offers = driver.services.legalActionEnumerator.enumerate(base, actor, EnumerationMode.ACTIONS_ONLY)
                .filter { it.affordable }
            val processor = ActionProcessor(driver.services)
            val favored = signals.alternatives(base, PassPriority(actor), offers).single()
            favored.targets shouldBe listOf(ChosenTarget.Permanent(qualifying))
            val contrast = signals.alternatives(base, favored, offers).single()
            contrast.targets shouldBe listOf(ChosenTarget.Permanent(ordinary))
            for ((action, expected) in listOf(favored to true, contrast to false)) {
                val activation = processor.process(base, action).result
                activation.error shouldBe null
                val pool = checkNotNull(activation.state.getEntity(actor)?.get<ManaPoolComponent>())
                pool.total shouldBe if (equipment == "Champion's Helm") 1 else 0
                val pass1 = processor.process(activation.state, PassPriority(actor)).result
                pass1.error shouldBe null
                val resolution = processor.process(pass1.state, PassPriority(driver.player2)).result
                resolution.error shouldBe null
                val event = resolution.events.filterIsInstance<PermanentAttachedEvent>().single()
                event.attachmentId shouldBe source
                val actual = checkNotNull(signals.observe(resolution.state, event))
                actual.conditionActive shouldBe expected
                if (equipment == "Champion's Helm") {
                    ("HEXPROOF" in actual.keywords) shouldBe expected
                    actual.toughness shouldBe if (expected) 5 else 3
                } else {
                    ("VIGILANCE" in actual.keywords) shouldBe true
                    val originalPower = checkNotNull(base.projectedState.getPower(event.attachedToId))
                    checkNotNull(actual.power) - originalPower shouldBe if (expected) 2 else 1
                }
                println("MECHANICAL_CONTROL " + Json.encodeToString(actual))
            }
            base.getEntity(source)?.get<AttachedToComponent>() shouldBe null
            driver.state shouldBe base
        }
    }

    test("configured discovery retains both conditional source bindings") {
        val definitions = listOf(card("Champion's Helm"), card("True-Faith Censer"))
        val population = discoveryPopulation(catalog, "Kenrith, the Returned King")
        val hexproof = FocusedConfiguration.Keywords(Keyword.HEXPROOF, duration = ModificationDuration.ONGOING)
        val power = FocusedConfiguration.Characteristics(Characteristic.POWER, duration = ModificationDuration.ONGOING)
        for ((index, config) in listOf(hexproof, power).withIndex()) {
            val definition = definitions[index]
            val report = evaluateFocused(catalog, population, listOf(definition), config.family.id, scopedEvidence = true,
                configuration = config)
            val match = report.results.single { it.card == definition.name && it.abilityPath.endsWith(".ability") }
            match.verdict shouldBe Verdict.MATCH
            val binding = match.keywordOperation?.attachmentSourceId ?: match.statModification?.attachmentSourceId
            val root = report.actions.single { it.id == binding }
            checkNotNull(root.attachment).dependencies.single { it.path == match.abilityPath }.conditionSupport shouldBe Verdict.MATCH
        }
    }

    test("measure independent, successive and mechanically informed exploration") {
        val mode = System.getenv("MODEL_C_MECHANICAL_RUN") ?: return@test
        val request = GameplayRequest(allocationDecks(mode == "initial-pilot"), turns = studyTurns, actions = pathCap,
            variant = GameplayVariant.EXTENDED, recordTrajectories = true)
        val definitions = gameplayDefinitions(catalog, request)
        val services = EngineServices(CardRegistry().apply { register(definitions) })
        val native = NativeGameplay(services, request)
        lateinit var signals: EquipSignals
        val extractionNs = measureNanoTime { signals = EquipSignals(definitions, services) }
        println("MECHANICAL_FACTS $extractionNs " + Json.encodeToString(signals.declarations()))
        signals.declarations().size shouldBe 2
        val batches = when (mode) {
            "initial-pilot" -> listOf(260_000L to 3_500)
            "pilot" -> listOf(260_100L to 7_000)
            "main" -> listOf(261_000L to 16_000, 262_000L to 16_000)
            "guided-witness" -> listOf(262_000L to 1)
            else -> error("Unknown mechanical allocation run: $mode")
        }
        for ((batch, budget) in batches) {
            val order = when {
                mode == "guided-witness" -> listOf(Allocation.MECHANICAL)
                batch == 262_000L -> Allocation.entries.reversed()
                else -> Allocation.entries
            }
            for (allocation in order) {
                var work = 0
                var sample = if (mode == "guided-witness") 8 else 0
                var priority = 0
                var witness: AllocationRun? = null
                while (work < budget) {
                    val run = family(native, signals, allocation, batch + sample, sample)
                    check(run.row.work > 0)
                    work += run.row.work
                    sample++
                    println("MECHANICAL_ROOT $batch $allocation " + Json.encodeToString(run.row))
                    val original = run.row.ends.first().attachments.filter { it.conditionActive }.map { it.key() }.toSet()
                    val new = run.row.ends.drop(1).flatMap { it.attachments }.filter { it.conditionActive && it.key() !in original }
                    val score = when {
                        new.isNotEmpty() && run.row.splits.any { it.guided } -> 5
                        new.isNotEmpty() -> 4
                        run.row.splits.size == 2 -> 3
                        original.isNotEmpty() -> 2
                        else -> 1
                    }
                    if (score > priority) {
                        priority = score
                        witness = run
                    }
                }
                val representative = checkNotNull(witness)
                val seed = representative.row.seed
                val ordinary = native.explore(representative.start, seed + 10_000, Long.MAX_VALUE, GameplayMetrics(), true)
                fun nativeSteps(path: Trajectory) = path.steps.map { Triple(it.submission, it.outcome, it.events) }
                nativeSteps(representative.trajectories.first()) shouldBe nativeSteps(ordinary)
                stateDigest(ordinary.state) shouldBe representative.row.ends.first().digest
                representative.trajectories.zip(representative.row.ends).forEach { (trajectory, end) ->
                    var bytes = 0
                    val replayNs = measureNanoTime {
                        val trace = native.trace(representative.start, trajectory, (seed - batch).toInt(), seed, seed + 10_000)
                        trace.replayed shouldBe true
                        bytes = labNativeJson.encodeToString(trace).toByteArray().size
                    }
                    val splitIndices = representative.row.splits.filter { end.path.startsWith(it.path) }.map { it.prefix }.toSet()
                    val excerpt = trajectory.steps.mapIndexedNotNull { index, step ->
                        val response = mode == "guided-witness" && splitIndices.any { index in it..(it + 12) }
                        val events = step.events.filter { it is PermanentAttachedEvent || it is PlayerLostEvent ||
                            index in splitIndices && (it is ManaSpentEvent || it is AbilityActivatedEvent || it is SpellCastEvent) ||
                            response && (it is SpellCastEvent || it is AbilityFizzledEvent ||
                                it is AbilityResolvedEvent || it is ZoneChangeEvent) }
                        if (events.isEmpty() && index !in splitIndices) null else
                            "${index + 1} t${step.turn} ${step.submission}: ${events.joinToString()}"
                    }
                    println("MECHANICAL_REPLAY $batch $allocation $seed path=${end.path} bytes=$bytes ns=$replayNs " +
                        Json.encodeToString(excerpt))
                }
            }
        }
    }
})
