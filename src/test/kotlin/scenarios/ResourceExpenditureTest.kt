package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.system.measureTimeMillis

private const val outletName = "Goblin Bombardment"
private const val dissenterName = "Doomed Dissenter"
private const val payoffName = "Zulaport Cutthroat"

private data class ResourceChoice(val prefix: Int, val outlet: EntityId, val dissenter: EntityId, val payoff: EntityId,
    val actions: List<GameAction>)

private fun resourceChoice(start: Start, state: GameState, offers: List<LegalAction>, prefix: Int): ResourceChoice? {
    val actor = start.players.first()
    val opponent = start.players.last()
    if (state.stack.isNotEmpty() || state.priorityPlayerId != actor) return null
    val pass = offers.firstNotNullOfOrNull { it.action as? PassPriority } ?: return null
    val controlled = state.controlledBattlefield(actor)
    if (controlled.count { state.cardName(it) == payoffName } != 1) return null
    for (offer in offers) {
        val action = offer.action as? ActivateAbility ?: continue
        if (state.cardName(action.sourceId) != outletName) continue
        val cost = offer.additionalCostInfo ?: continue
        if (cost.costType != "SacrificePermanent" || cost.sacrificeCount != 1 || opponent !in offer.validTargets.orEmpty()) continue
        val eligible = cost.validSacrificeTargets.filter { it in controlled }
        val dissenter = eligible.firstOrNull { state.cardName(it) == dissenterName } ?: continue
        val payoff = eligible.firstOrNull { state.cardName(it) == payoffName } ?: continue
        val sacrifices = listOf(dissenter, payoff).map {
            action.copy(targets = listOf(ChosenTarget.Player(opponent)),
                costPayment = (action.costPayment ?: AdditionalCostPayment()).copy(sacrificedPermanents = listOf(it)))
        }
        return ResourceChoice(prefix, action.sourceId, dissenter, payoff, sacrifices + pass)
    }
    return null
}

@Serializable
private data class BranchEvidence(
    val action: String, val paid: String?, val activation: String?, val newResources: List<String>, val preserved: List<String>,
    val isolatedLife: List<Int>, val isolatedEvents: List<String>, val isolatedSubmissions: Int, val suffixes: List<ResourceSuffix>
)

@Serializable
private data class ResourceSuffix(
    val policySeed: Long, val stop: String, val failure: String?, val submissions: Int, val turn: Int, val life: List<Int>,
    val winner: String?, val losses: List<String>, val preservedAtStop: List<String>, val linkedEvents: List<String>, val digest: String
)

@Serializable
private data class ResourceStudy(
    val seed: Long, val policySeed: Long, val turn: Int, val prefix: Int, val rootLife: List<Int>, val digest: String,
    val outlet: String, val dissenter: String, val cutthroat: String, val arms: List<BranchEvidence>
)

internal fun isolatedAbilityResolution(events: List<GameEvent>): AbilityResolvedEvent? {
    val resolution = events.filterIsInstance<AbilityResolvedEvent>().singleOrNull() ?: return null
    val id = resolution.abilityEntityId ?: return null
    return resolution.takeIf { events.filterIsInstance<ResolvedEvent>().all { it.entityId == id } }
}

/** Link isolated stack resolutions and follow physical resources until their first battlefield departure. */
private fun linkedResourceEvents(transactions: List<List<GameEvent>>, prefix: Int, actor: EntityId, opponent: EntityId,
    choice: ResourceChoice): List<String> {
    val watchedSources = setOf(choice.dissenter, choice.payoff)
    val tracked = watchedSources.toMutableSet()
    val committed = mutableMapOf<EntityId, AbilityTriggeredEvent>()
    val paidActivations = mutableMapOf<EntityId, Pair<EntityId, EntityId>>()
    return buildList {
        transactions.forEachIndexed { index, events ->
            val at = prefix + index + 1
            val payment = events.filterIsInstance<PermanentsSacrificedEvent>().singleOrNull { it.playerId == actor }
                ?.permanentIds?.singleOrNull()?.takeIf { it in tracked }
            val activation = events.filterIsInstance<AbilityActivatedEvent>().singleOrNull {
                it.controllerId == actor && it.sourceName == outletName
            }
            if (payment != null && activation != null) activation.abilityEntityId?.let {
                paidActivations[it] = activation.sourceId to payment
                add("$at paid $it using $payment")
            }
            val resolution = isolatedAbilityResolution(events)
            val id = resolution?.abilityEntityId
            if (resolution != null && id != null) {
                val trigger = committed[id]
                val paid = paidActivations[id]
                if (paid != null && resolution.sourceId == paid.first) {
                    for (hit in events.filterIsInstance<DamageDealtEvent>().filter { it.sourceId == paid.first }) {
                        add("$at outlet $id ${hit.sourceId}->${hit.targetId} ${hit.amount} paid=${paid.second}")
                    }
                }
                if (trigger != null && trigger.sourceId == resolution.sourceId && trigger.controllerId == actor) {
                    if (trigger.sourceId == choice.dissenter) {
                        val spawned = events.filterIsInstance<ZoneChangeEvent>().filter {
                            it.fromZone == null && it.toZone == Zone.BATTLEFIELD && it.ownerId == actor && it.entityName == "Zombie Token"
                        }
                        tracked.addAll(spawned.map { it.entityId })
                        spawned.forEach { add("$at replacement $id ${trigger.sourceId}->${it.entityId}") }
                    }
                    if (trigger.sourceId == choice.payoff) {
                        val loss = events.filterIsInstance<LifeChangedEvent>().singleOrNull {
                            it.playerId == opponent && it.reason == LifeChangeReason.LIFE_LOSS && it.oldLife - it.newLife == 1
                        }
                        val gain = events.filterIsInstance<LifeChangedEvent>().singleOrNull {
                            it.playerId == actor && it.reason == LifeChangeReason.LIFE_GAIN && it.newLife - it.oldLife == 1
                        }
                        if (loss != null && gain != null)
                            add("$at drain $id ${trigger.sourceId} ${loss.oldLife}->${loss.newLife} / ${gain.oldLife}->${gain.newLife}")
                    }
                }
            }
            for (event in events) when (event) {
                is AbilityTriggeredEvent -> if (event.sourceId in watchedSources) event.abilityEntityId?.let {
                    committed[it] = event
                    add("$at queued $it ${event.sourceId} ${event.sourceName}")
                }
                is AttackersDeclaredEvent -> event.attackers.filter { it in tracked }.forEach { add("$at attack $it") }
                is DamageDealtEvent -> if (event.isCombatDamage && event.sourceId in tracked && event.targetId == opponent)
                    add("$at combat ${event.sourceId} ${event.amount}")
                is ZoneChangeEvent -> if (event.fromZone == Zone.BATTLEFIELD && tracked.remove(event.entityId))
                    add("$at departed ${event.entityId} ${event.toZone} sacrificed=${event.wasSacrificed}")
                is PlayerLostEvent -> add("$at loss ${event.playerId} ${event.reason}")
                else -> Unit
            }
        }
    }
}

class ResourceExpenditureTest : FunSpec({
    val catalog by lazy { Catalog() }
    val request = GameplayRequest(
        listOf(List(8) { "Mountain" } + List(8) { "Swamp" } +
            listOf(outletName, dissenterName, payoffName).flatMap { card -> List(4) { card } },
            interventionPopulation("Both").decks.last()),
        turns = 24, actions = 1_100, variant = GameplayVariant.EXTENDED, recordTrajectories = true
    )

    test("the native sacrifice cost and downstream mechanics have distinct discovery bindings") {
        val cards = listOf(outletName, dissenterName, payoffName).map(catalog.registry::requireCard)
        val extraction = PathwayExtractor().extract(cards)
        val cost = evaluateDeathGeneration(extraction.pathways).single { it.pathway.card.name == outletName && it.verdict == Verdict.MATCH }
        println("RESOURCE_COST ${cost.pathway.actionId} ${cost.pathway.path}")
        val outcomes = extraction.eventOutcomes
        check(outcomes.any { it.card == dissenterName && it.kind == OutcomeKind.CREATE_TOKEN })
        check(outcomes.any { it.card == payoffName && it.kind == OutcomeKind.LOSE_LIFE })
        check(outcomes.any { it.card == payoffName && it.kind == OutcomeKind.GAIN_LIFE })
        outcomes.forEach { println("RESOURCE_DECLARATION ${it.id}") }
    }

    test("sample native checkpoints and replay two sacrifices and passing as sibling interventions") {
        if (System.getenv("MODEL_C_RESOURCE_STUDY") != "1") return@test
        val services = EngineServices(CardRegistry().apply { register(gameplayDefinitions(catalog, request)) })
        val native = NativeGameplay(services, request, expandedCompletions = true)
        var scanned = 0
        var scannedSubmissions = 0
        var found = 0
        val baselineStops = sortedMapOf<String, Int>()
        val elapsed = measureTimeMillis {
            for (seed in 280000L until 280032L) {
                val policy = seed + 10000
                var prefix = 0
                var candidate: ResourceChoice? = null
                val screening = NativeGameplay(services, request, externalPriority = { start, state, offers ->
                    if (candidate == null) candidate = resourceChoice(start, state, offers, prefix)
                    null
                }, expandedCompletions = true)
                val start = screening.start(seed)
                val scan = screening.advance(screening.checkpoint(start, policy, GameplayMetrics(), retain = true),
                    request.turns, Long.MAX_VALUE, GameplayMetrics(), observeTransaction = { _, _, _ -> prefix++ })
                scanned++
                scannedSubmissions += prefix
                baselineStops.count(scan.stop)
                val choice = candidate ?: continue
                val root = native.checkpoint(start, policy, GameplayMetrics(), retain = true, branchable = true)
                val stopped = native.advance(root, request.turns, Long.MAX_VALUE, GameplayMetrics(),
                    checkpointAfterSubmissions = choice.prefix)
                stopped.stop shouldBe "DECISION_CHECKPOINT"
                val digest = stateDigest(root.state)
                root.records shouldBe scan.steps.take(choice.prefix)
                native.advance(root.fork(), request.turns, Long.MAX_VALUE, GameplayMetrics()).steps shouldBe scan.steps
                val offer = native.rootOffers(start.copy(state = root.state)).single {
                    (it.action as? ActivateAbility)?.sourceId == choice.outlet
                }
                val passive = NativeSampling.action(root.state, offer, Random(1)).action as ActivateAbility
                passive.costPayment?.sacrificedPermanents.orEmpty() shouldBe emptyList()
                val expanded = NativeSampling.action(root.state, offer, Random(1), expanded = true).action as ActivateAbility
                val sampledPayment = expanded.costPayment?.sacrificedPermanents.orEmpty().single()
                check(sampledPayment in checkNotNull(offer.additionalCostInfo).validSacrificeTargets)
                native.execute(root.state, expanded).error shouldBe null
                val (actor, opponent) = start.players
                val held = listOf(choice.dissenter, choice.payoff)
                fun remaining(state: GameState) = held.filter { it in state.controlledBattlefield(actor) &&
                    state.objectRef(it) == root.state.objectRef(it) }.map { it.value }
                val arms = choice.actions.mapIndexed { arm, action ->
                    val isolated = resolveIntervention(native, root.state, action)
                    val transactions = isolated.map { it.events }
                    val committed = transactions.first()
                    val paid = committed.filterIsInstance<PermanentsSacrificedEvent>().flatMap { it.permanentIds }
                    paid shouldBe listOfNotNull(held.getOrNull(arm))
                    if (arm < 2) {
                        val departures = committed.filterIsInstance<ZoneChangeEvent>().filter { it.fromZone == Zone.BATTLEFIELD }
                        departures.single().entityId shouldBe paid.single()
                        departures.single().wasSacrificed shouldBe true
                        departures.single().toZone shouldBe Zone.GRAVEYARD
                    }
                    val activation = committed.filterIsInstance<AbilityActivatedEvent>().singleOrNull()
                    val last = isolated.last().state
                    val linked = linkedResourceEvents(transactions, choice.prefix, actor, opponent, choice)
                    linked.count { " outlet " in it } shouldBe if (arm < 2) 1 else 0
                    linked.count { " drain " in it } shouldBe if (arm < 2) 1 else 0
                    val birth = transactions.flatten().filterIsInstance<ZoneChangeEvent>()
                        .filter { it.fromZone == null && it.toZone == Zone.BATTLEFIELD }
                    birth.size shouldBe if (arm == 0) 1 else 0
                    remaining(last) shouldBe held.filterIndexed { index, _ -> index != arm }.map { it.value }
                    val immediate = if (arm < 2) listOf(root.state.life(actor) + 1, root.state.life(opponent) - 2)
                        else start.players.map(root.state::life)
                    start.players.map(last::life) shouldBe immediate
                    val suffixes = listOf(606001L, 606002L).map { suffixSeed ->
                        val fork = root.fork(suffixSeed)
                        val result = native.advance(fork, request.turns, Long.MAX_VALUE, GameplayMetrics(), firstSubmission = action)
                        result.steps.take(choice.prefix) shouldBe root.records
                        result.steps[choice.prefix].events shouldBe committed
                        native.trace(start, result, 0, seed, policy, choice.prefix, BranchLineage(arm, suffixSeed)).replayed shouldBe true
                        val suffix = result.steps.drop(choice.prefix).map { it.events }
                        ResourceSuffix(suffixSeed, result.stop, result.failure, fork.submissions - choice.prefix,
                            result.state.turnNumber, start.players.map(result.state::life), result.state.winnerId?.value,
                            suffix.flatten().filterIsInstance<PlayerLostEvent>().map { "${it.playerId}/${it.reason}" },
                            remaining(result.state), linkedResourceEvents(suffix, choice.prefix, actor, opponent, choice), stateDigest(result.state))
                    }
                    stateDigest(root.state) shouldBe digest
                    BranchEvidence(listOf(dissenterName, payoffName, "Pass")[arm], paid.singleOrNull()?.value,
                        activation?.abilityEntityId?.value, birth.map { it.entityId.value }, remaining(last), immediate,
                        linked, isolated.size, suffixes)
                }
                println("RESOURCE_ROOT " + Json.encodeToString(ResourceStudy(seed, policy, root.state.turnNumber,
                    choice.prefix, start.players.map(root.state::life), digest, choice.outlet.value, choice.dissenter.value,
                    choice.payoff.value, arms)))
                found++
                if (found == 3) break
            }
        }
        check(found >= 2) { "Only $found eligible sampled starts out of $scanned" }
        println("RESOURCE_BUDGET starts=$scanned roots=$found screeningSubmissions=$scannedSubmissions stops=$baselineStops elapsedMs=$elapsed")
    }
})
