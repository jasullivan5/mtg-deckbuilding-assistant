package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.combat.BlockedComponent
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.TokenComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import com.wingedsheep.sdk.scripting.effects.DealDamageEffect
import com.wingedsheep.sdk.scripting.effects.MoveToZoneEffect
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.EngineBuild
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.measureTimeMillis

private enum class ResponseKind { DIRECT_REMOVAL, SACRIFICE_BLOCKED_ATTACKER, GHAST_DEATH_MODE }

private data class ResponseChoice(
    val alternative: GameAction, val comparison: GameAction, val defender: EntityId, val creature: EntityId? = null
)

private fun choices(
    state: GameState, offers: List<LegalAction>, staged: Set<EntityId>, focal: EntityId, kind: ResponseKind
): Sequence<ResponseChoice> = sequence {
    if (state.priorityPlayerId != focal || state.stack.isNotEmpty()) return@sequence
    val pass = offers.firstNotNullOfOrNull { it.action as? PassPriority } ?: return@sequence
    for (offer in offers) {
        when (kind) {
            ResponseKind.DIRECT_REMOVAL -> {
                if (state.step != Step.PRECOMBAT_MAIN || state.activePlayerId != focal) continue
                val cast = offer.action as? CastSpell ?: continue
                val effect = state.getEntity(cast.cardId)?.get<CardComponent>()?.spellEffect
                if (effect !is DealDamageEffect && (effect as? MoveToZoneEffect)?.byDestruction != true) continue
                for (targets in NativeSampling.targets(state, offer).orEmpty()) {
                    val target = (targets.singleOrNull() as? ChosenTarget.Permanent)?.entityId ?: continue
                    if (target in staged) yield(ResponseChoice(cast.copy(targets = targets), pass, target))
                }
            }
            ResponseKind.GHAST_DEATH_MODE -> Unit
            ResponseKind.SACRIFICE_BLOCKED_ATTACKER -> {
                if (state.step != Step.DECLARE_BLOCKERS) continue
                if (offer.isManaAbility) continue
                val cost = offer.additionalCostInfo ?: continue
                if (cost.costType !in setOf("SacrificePermanent", "SacrificeSelf") ||
                    cost.sacrificeCount != 1 || cost.alsoRequired.isNotEmpty() || cost.countIsX) continue
                for (creature in cost.validSacrificeTargets) {
                    val defender = state.getEntity(creature)?.get<BlockedComponent>()?.blockerIds
                        ?.firstOrNull { it in staged } ?: continue
                    for (targets in NativeSampling.targets(state, offer).orEmpty()) {
                        val target = (targets.singleOrNull() as? ChosenTarget.Permanent)?.entityId
                        if (targets.isNotEmpty() && target != defender) continue
                        val action = when (val template = offer.action) {
                            is ActivateAbility -> template.copy(targets = targets, costPayment = if (cost.costType == "SacrificeSelf")
                                template.costPayment else (template.costPayment ?: AdditionalCostPayment()).copy(sacrificedPermanents = listOf(creature)))
                            is CastSpell -> template.copy(targets = targets,
                                additionalCostPayment = (template.additionalCostPayment ?: AdditionalCostPayment())
                                    .copy(sacrificedPermanents = listOf(creature)))
                            else -> continue
                        }
                        yield(ResponseChoice(action, pass, defender, creature))
                    }
                }
            }
        }
    }
}

@Serializable
private data class ResponseArm(
    val arm: String, val seed: Long?, val stop: String, val failure: String?, val submissions: Int, val turn: Int,
    val life: List<Int>, val defenderZone: String?, val defenderToughness: Int?, val creatureZone: String?, val cardZone: String?,
    val losses: List<String>, val resources: List<String>, val objectives: Map<EvaluationObjective, ObjectiveObservation>,
    val digest: String
)

@Serializable
private data class ResponseRoot(
    val kind: String, val engineSeed: Long, val policySeed: Long, val prefix: Int, val turn: Int, val step: String,
    val life: List<Int>, val defender: String, val creature: String?, val alternative: String, val affordable: List<String>,
    val nativeActions: List<GameAction>, val digest: String, val branches: List<ResponseArm>
)

private fun ghastModes(state: GameState, row: StepRecord, staged: Set<EntityId>): ResponseChoice? {
    val pending = state.pendingDecision as? ChooseOptionDecision ?: return null
    if (pending.prompt != "Choose a mode for Shambling Ghast" || pending.options.size != 2) return null
    val death = row.events.filterIsInstance<ZoneChangeEvent>().singleOrNull {
        it.entityName == "Shambling Ghast" && it.isBattlefieldDeparture && it.toZone == Zone.GRAVEYARD
    } ?: return null
    val blocker = row.events.filterIsInstance<DamageDealtEvent>().firstOrNull {
        it.sourceId in staged && it.targetId == death.entityId && it.isCombatDamage &&
            it.sourceId?.let { id -> state.logicalZone(id)?.zoneType == Zone.BATTLEFIELD } == true
    }?.sourceId ?: return null
    val treasure = pending.options.indexOfFirst { it.contains("Create a Treasure") }
    val shrink = pending.options.indexOfFirst { it.contains("-1/-1") }
    if (treasure < 0 || shrink < 0) return null
    fun choose(index: Int) = SubmitDecision(pending.playerId, OptionChosenResponse(pending.id, index))
    return ResponseChoice(choose(treasure), choose(shrink), blocker, death.entityId)
}

private fun label(state: GameState, id: EntityId) = "${state.cardName(id)} (${id.value})"

private class ResponseObservations(
    private val root: GameplayCheckpoint, private val choice: ResponseChoice, matches: Map<EvaluationObjective, Set<String>>
) {
    private val focal = root.start.players.first()
    private val opponent = root.start.players.last()
    private val attribution = EvaluationAttribution(focal, opponent, matches)
    private val watched = listOfNotNull(choice.defender, choice.creature, (choice.alternative as? CastSpell)?.cardId,
        (choice.alternative as? ActivateAbility)?.sourceId).toSet()
    private val created = mutableMapOf<EntityId, com.wingedsheep.engine.state.ObjectRef>()
    private val spentTokens = mutableSetOf<EntityId>()
    private val signals = mutableListOf<String>()
    private val losses = mutableListOf<String>()

    fun observe(at: Int, row: StepRecord, before: GameState, after: GameState) {
        attribution.observe(at, row, before, after)
        val events = row.events
        val resolved = events.filter { it is ResolvedEvent || it is AbilityResolvedEvent }.singleOrNull()
        fun emit(value: String) { signals.add("$at $value") }
        for (event in events) when (event) {
            is ZoneChangeEvent -> {
                val ref = event.newObject
                if (event.fromZone == null && event.toZone == Zone.BATTLEFIELD && ref != null &&
                    after.isCurrentObject(ref) && after.getEntity(event.entityId)?.has<TokenComponent>() == true &&
                    after.projectedState.getController(event.entityId) == focal
                ) {
                    created[event.entityId] = ref
                    emit("created ${event.entityName} ${event.entityId.value} alongside ${(resolved as? AbilityResolvedEvent)?.let {
                        "${it.sourceName} ${it.abilityEntityId?.value}"
                    } ?: (resolved as? ResolvedEvent)?.name ?: "unbound resolution"}")
                }
                if (event.entityId in watched || (event.oldObject != null && event.oldObject == created[event.entityId])) {
                    emit("${event.entityName} ${event.entityId.value} ${event.fromZone}->${event.toZone} sacrificed=${event.wasSacrificed}")
                    if (event.oldObject != null && event.oldObject == created[event.entityId]) {
                        if (event.wasSacrificed) spentTokens += event.entityId
                        created.remove(event.entityId)
                    }
                }
            }
            is ManaAddedEvent -> if (event.sourceId in spentTokens && event.playerId == focal)
                emit("mana from ${event.sourceName} ${event.sourceId?.value}: ${event.total}")
            is SpellCastEvent -> if (event.casterId == focal) {
                val sources = event.spentManaSourceIds.intersect(spentTokens)
                if (sources.isNotEmpty()) emit("cast ${event.cardName} using mana from ${sources.joinToString { it.value }}")
            }
            is ManaSpentEvent -> if (row.submission == choice.alternative && event.playerId == focal)
                emit("spent ${event.total} mana on ${event.reason}")
            is AbilityTriggeredEvent -> if (event.sourceId in watched)
                emit("queued ${event.sourceName} ${event.abilityEntityId?.value}")
            is AbilityResolvedEvent -> if (event.sourceId in watched)
                emit("resolved ${event.sourceName} ${event.abilityEntityId?.value}")
            is DamageDealtEvent -> if (event.sourceId in watched || event.targetId in watched ||
                event.sourceId?.let { created[it]?.let(before::isCurrentObject) } == true)
                emit("damage ${event.sourceName} ${event.sourceId?.value}->${event.targetName} ${event.targetId.value} ${event.amount} combat=${event.isCombatDamage}")
            is PlayerLostEvent -> losses.add("${event.playerId.value}/${event.reason}")
            else -> Unit
        }
    }

    fun summarize(arm: String, seed: Long?, stop: String, failure: String?, submissions: Int, state: GameState) =
        ResponseArm(arm, seed, stop, failure, submissions, state.turnNumber, root.start.players.map(state::life),
            state.logicalZone(choice.defender)?.zoneType?.name, state.projectedState.getToughness(choice.defender),
            choice.creature?.let { state.logicalZone(it)?.zoneType?.name },
            (choice.alternative as? CastSpell)?.let { state.logicalZone(it.cardId)?.zoneType?.name },
            losses, signals, attribution.result(), stateDigest(state))
}

private fun isolate(
    runner: NativeGameplay, root: GameplayCheckpoint, action: GameAction, kind: ResponseKind,
    report: ResponseObservations, defender: EntityId
): ResponseArm {
    var state = root.state
    var next = action
    repeat(12) { index ->
        val result = runner.execute(state, next)
        check(result.error == null)
        report.observe(root.submissions + index + 1,
            StepRecord(state.turnNumber, state.step, "Isolated authored response", null, null, 0.0, next,
                result.outcome, result.events), state, result.state)
        state = result.state
        val pendingTargets = state.pendingDecision as? ChooseTargetsDecision
        val requirement = pendingTargets?.targetRequirements?.singleOrNull()
        if (kind == ResponseKind.GHAST_DEATH_MODE && pendingTargets != null && requirement != null &&
            defender in pendingTargets.legalTargets[requirement.index].orEmpty()
        ) {
            next = SubmitDecision(pendingTargets.playerId, TargetsResponse(pendingTargets.id,
                mapOf(requirement.index to listOf(defender))))
            return@repeat
        }
        val boundary = when {
            state.gameOver -> "TERMINAL"
            state.pendingDecision != null -> "CHOICE_BOUNDARY"
            kind != ResponseKind.SACRIFICE_BLOCKED_ATTACKER && state.stack.isEmpty() -> "STACK_SETTLED"
            kind == ResponseKind.SACRIFICE_BLOCKED_ATTACKER && state.step != Step.DECLARE_BLOCKERS &&
                state.step != Step.FIRST_STRIKE_COMBAT_DAMAGE -> "COMBAT_DAMAGE_BOUNDARY"
            else -> null
        }
        if (boundary != null) return report.summarize("isolated", null, boundary, state.pendingDecision?.kind(), index + 1, state)
        next = PassPriority(checkNotNull(state.priorityPlayerId))
    }
    return report.summarize("isolated", null, "ISOLATION_LIMIT", null, 12, state)
}

class CommanderResistanceResponseTest : FunSpec({
    val catalog by lazy { Catalog() }
    val fixture by lazy {
        val path = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/commander-resistance-request.json")
        Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(path))
    }
    val condition by lazy { fixture.conditions.single { it.pressure == EvaluationPressure.COMBAT_RESISTANCE } }
    val request by lazy { commanderGameplayRequest(fixture.decks.single { it.id == "judith-sacrifice" }, condition, 40, 1800) }
    val definitions by lazy { gameplayDefinitions(catalog, request) }

    test("registering native predefined tokens restores the exact Shambling Ghast Treasure resolution") {
        fun attempt(services: EngineServices): Triple<StepRecord, GameState, Trace> {
            val runner = commanderGameplay(request, services, CommanderPressure(condition, services))
            val start = runner.start(342001)
            val metrics = GameplayMetrics()
            val cursor = runner.checkpoint(start, 352001, metrics, retain = true)
            val path = runner.advance(cursor, request.turns, Long.MAX_VALUE, metrics, checkpointAfterSubmissions = 192)
            path.steps[189].events.filterIsInstance<DecisionSubmittedEvent>().single().description
                ?.contains("Create a Treasure token") shouldBe true
            val row = path.steps.last()
            val resolution = row.events.filterIsInstance<AbilityResolvedEvent>().single()
            resolution.sourceName shouldBe "Shambling Ghast"
            resolution.abilityEntityId?.value shouldBe "e205"
            return Triple(row, path.state, runner.trace(start, path, 0, 342001, 352001))
        }
        val legacy = EngineServices(CardRegistry().apply { register(definitions) })
        legacy.cardRegistry.getCard("Treasure") shouldBe null
        val (missing, oldState, oldReplay) = attempt(legacy)
        val physicalMutavault = catalog.registry.requireCard("Mutavault")
        val fixed = commanderEvaluationServices(definitions + physicalMutavault)
        fixed.cardRegistry.getCard("Mutavault") shouldBe physicalMutavault
        val (restored, newState, newReplay) = attempt(fixed)
        oldReplay.steps.dropLast(1) shouldBe newReplay.steps.dropLast(1)
        missing.events.filterIsInstance<ZoneChangeEvent>() shouldBe emptyList()
        val treasure = restored.events.filterIsInstance<ZoneChangeEvent>().single()
        treasure.entityName shouldBe "Treasure"
        treasure.fromZone shouldBe null
        treasure.toZone shouldBe Zone.BATTLEFIELD
        oldState.getBattlefield().none { oldState.cardName(it) == "Treasure" } shouldBe true
        newState.getBattlefield().filter { newState.cardName(it) == "Treasure" } shouldBe listOf(treasure.entityId)
        newState.getEntity(treasure.entityId)?.has<TokenComponent>() shouldBe true
        val runner = commanderGameplay(request, fixed, CommanderPressure(condition, fixed))
        val start = runner.start(342001)
        val offer = runner.rootOffers(start.copy(state = newState)).single {
            (it.action as? ActivateAbility)?.sourceId == treasure.entityId && it.isManaAbility
        }
        NativeSampling.action(newState, offer, kotlin.random.Random(1)).action shouldBe null
        val activation = checkNotNull(NativeSampling.action(newState, offer, kotlin.random.Random(1), nativeManaColor = true).action)
        val committed = runner.execute(newState, activation)
        committed.error shouldBe null
        val payment = committed.events.filterIsInstance<ZoneChangeEvent>().single { it.entityId == treasure.entityId }
        payment.oldObject shouldBe treasure.newObject
        payment.wasSacrificed shouldBe true
        val decision = committed.state.pendingDecision as ChooseColorDecision
        val response = checkNotNull(NativeSampling.decision(decision, kotlin.random.Random(1), nativeManaColor = true).action)
        val paid = runner.execute(committed.state, response)
        paid.error shouldBe null
        val output = paid.events.filterIsInstance<ManaAddedEvent>().single()
        output.sourceId shouldBe treasure.entityId
        output.total shouldBe 1
        println("RESISTANCE_TREASURE_ACTIVATION ${treasure.entityId.value} choices=${decision.availableColors} added=${output.total}")
        val ghast = catalog.registry.requireCard("Shambling Ghast")
        val production = treasureProduction(PathwayExtractor().extract(listOf(ghast))).single()
        check(production.outcomes.any { it.card == ghast.name && it.kind == OutcomeKind.CREATE_TOKEN })
        println("RESISTANCE_TREASURE_FACT ${production.fact.id}")
        println("RESISTANCE_TREASURE ${treasure.entityId.value} old=${oldReplay.finalStateSha256} restored=${newReplay.finalStateSha256}")
    }

    test("sample and replay alternative native responses under the same resisting shell") {
        if (System.getenv("MODEL_C_RESISTANCE_RESPONSES") != "1") return@test
        val services = commanderEvaluationServices(definitions)
        val pressure = CommanderPressure(condition, services)
        val runner = commanderGameplay(request, services, pressure)
        val objectives = fixture.objectives.associateWith { objective ->
            val config = objective.configuration()
            evaluateFocused(catalog, discoveryPopulation(catalog, "Judith, the Scourge Diva"),
                (request.decks.first() + request.commanders.first()).distinct().map(catalog.registry::requireCard),
                config.family.id, scopedEvidence = true, configuration = config).results
                .filter { it.verdict == Verdict.MATCH }.map { it.card }.toSet()
        }
        val found = mutableSetOf<ResponseKind>()
        var screeningSubmissions = 0
        val elapsed = measureTimeMillis {
            for (seed in 342000L..342007L) {
                val policy = seed + 10_000
                val metrics = GameplayMetrics()
                val start = runner.start(seed)
                val cursor = runner.checkpoint(start, policy, metrics, retain = true, branchable = true)
                val focal = start.players.first()
                val defenders = pressure.defenders(start).toSet()
                data class Selected(val choice: ResponseChoice, val prefix: Int, val digest: String, val offers: List<String>)
                val selected = mutableMapOf<ResponseKind, Selected>()
                val scan = runner.advance(cursor, request.turns, Long.MAX_VALUE, metrics, observeOffers = { state, offers ->
                    for (kind in ResponseKind.entries.filter { it != ResponseKind.GHAST_DEATH_MODE }) {
                        if (kind in found || kind in selected) continue
                        val pick = choices(state, offers, defenders, focal, kind).take(12).firstOrNull {
                            runner.execute(state, it.alternative).error == null
                        } ?: continue
                        selected[kind] = Selected(pick, cursor.submissions, stateDigest(state), offers.map { it.description })
                    }
                }, observeTransaction = { row, _, state ->
                    val kind = ResponseKind.GHAST_DEATH_MODE
                    if (kind !in found && kind !in selected) {
                        val pick = ghastModes(state, row, defenders)
                        if (pick != null && listOf(pick.alternative, pick.comparison).all { runner.execute(state, it).error == null }) {
                            val options = (state.pendingDecision as ChooseOptionDecision).options
                            selected[kind] = Selected(pick, cursor.submissions, stateDigest(state), options)
                        }
                    }
                })
                screeningSubmissions += cursor.submissions
                println("RESISTANCE_SCAN $seed ${cursor.submissions} ${scan.stop} ${scan.failure} ${selected.keys}")
                for ((kind, selection) in selected) {
                    val (choice, prefix, digest, offers) = selection
                    val root = runner.checkpoint(start, policy, GameplayMetrics(), retain = true, branchable = true)
                    runner.advance(root, request.turns, Long.MAX_VALUE, GameplayMetrics(), checkpointAfterSubmissions = prefix)
                        .stop shouldBe "DECISION_CHECKPOINT"
                    stateDigest(root.state) shouldBe digest
                    root.records shouldBe scan.steps.take(prefix)
                    val original = root.fork()
                    val originalObservation = ResponseObservations(root, choice, objectives)
                    val unchanged = runner.advance(original, request.turns, Long.MAX_VALUE, GameplayMetrics(),
                        observeTransaction = { row, before, after -> originalObservation.observe(original.submissions, row, before, after) })
                    unchanged.steps shouldBe scan.steps
                    stateDigest(unchanged.state) shouldBe stateDigest(scan.state)
                    runner.trace(start, unchanged, 0, seed, policy, prefix).replayed shouldBe true
                    val first = checkNotNull(unchanged.steps[prefix].submission)
                    val armNames = if (kind == ResponseKind.GHAST_DEATH_MODE) listOf("treasure", "shrink") else listOf("expend", "pass")
                    val actions = listOf(choice.alternative, choice.comparison)
                    val arms = armNames.zip(actions).flatMapIndexed { ordinal, (arm, action) ->
                        val immediate = isolate(runner, root, action, kind, ResponseObservations(root, choice, objectives), choice.defender)
                        listOf(immediate.copy(arm = "$arm-isolated")) + listOf(452001L, 452002L).map { suffixSeed ->
                            val fork = root.fork(suffixSeed)
                            val observation = ResponseObservations(root, choice, objectives)
                            val result = runner.advance(fork, request.turns, Long.MAX_VALUE, GameplayMetrics(), firstSubmission = action,
                                observeTransaction = { row, before, after -> observation.observe(fork.submissions, row, before, after) })
                            result.steps.take(prefix) shouldBe root.records
                            check(result.steps[prefix].outcome !is Outcome.Rejected)
                            val replay = runner.trace(start, result, 0, seed, policy, prefix, BranchLineage(ordinal, suffixSeed))
                            replay.replayed shouldBe true
                            observation.summarize(arm, suffixSeed, result.stop, result.failure, fork.submissions - prefix, result.state)
                        }
                    }
                    stateDigest(root.state) shouldBe digest
                    val reference = originalObservation.summarize("unchanged", policy,
                        unchanged.stop, unchanged.failure, unchanged.steps.drop(prefix).count { it.submission != null }, unchanged.state)
                    val selectedAction = choice.alternative
                    val description = when (selectedAction) {
                        is CastSpell -> label(root.state, selectedAction.cardId)
                        is ActivateAbility -> label(root.state, selectedAction.sourceId)
                        is SubmitDecision -> "Shambling Ghast death-trigger modes"
                        else -> error("Expected a spell, ability, or native mode")
                    }
                    println("RESISTANCE_ROOT " + Json.encodeToString(ResponseRoot(kind.name, seed, policy, prefix, root.state.turnNumber,
                        root.state.step.name, start.players.map(root.state::life), label(root.state, choice.defender),
                        choice.creature?.let { label(root.state, it) }, description, offers, listOf(first, choice.alternative, choice.comparison),
                        digest, listOf(reference) + arms)))
                    found += kind
                }
                if (found.size == ResponseKind.entries.size) break
            }
        }
        check(ResponseKind.DIRECT_REMOVAL in found && ResponseKind.GHAST_DEATH_MODE in found)
        println("RESISTANCE_BUDGET roots=$found screeningSubmissions=$screeningSubmissions elapsedMs=$elapsed engine=${EngineBuild.revision}")
    }
})
