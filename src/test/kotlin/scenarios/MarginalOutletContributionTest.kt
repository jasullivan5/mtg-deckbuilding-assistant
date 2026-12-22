package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.battlefield.TappedComponent
import com.wingedsheep.engine.state.components.player.ManaPoolComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path

private const val continuationDepth = 72
private val marginalJson = Json(labNativeJson) { encodeDefaults = false }

private fun GameState.outlets(player: EntityId) =
    controlledBattlefield(player).filter { cardName(it) == "Goblin Bombardment" }

@Serializable
private data class OutletPosition(val turn: Int, val step: String, val priority: EntityId?, val life: List<Int>,
    val battlefield: List<List<EntityId>>, val hands: List<List<EntityId>>, val graveyards: List<List<EntityId>>,
    val tapped: List<EntityId>, val mana: List<Int>, val stack: List<EntityId>)

private fun GameState.position(players: List<EntityId>) = OutletPosition(turnNumber, step.name, priorityPlayerId,
    players.map(::life), players.map(::controlledBattlefield), players.map(::getHand),
    players.map { getZone(it, Zone.GRAVEYARD) }, getBattlefield().filter { getEntity(it)?.has<TappedComponent>() == true },
    players.map { getEntity(it)?.get<ManaPoolComponent>()?.total ?: 0 }, stack)

private data class RemovalStage(val opening: Start, val spell: EntityId, val plains: EntityId)

private fun stageRemoval(start: Start, services: EngineServices): RemovalStage {
    val shell = start.players.last()
    var state = start.state
    val staged = listOf("Disenchant", "Plains").map { name ->
        val (id, next) = state.newEntity()
        val components = CardEntityFactory.create(services.cardRegistry.requireCard(name), shell)
        state = next.withEntity(id, components).addToZone(ZoneKey(shell, Zone.HAND), id)
        id
    }
    // The existing Mountain supplies the generic half of Disenchant's cost.
    state = state.moveToZone(staged.last(), ZoneKey(shell, Zone.HAND), ZoneKey(shell, Zone.BATTLEFIELD))
    return RemovalStage(start.copy(state = state), staged.first(), staged.last())
}

private fun removalOffer(offers: List<LegalAction>, spell: EntityId, target: EntityId): CastSpell? {
    val offer = offers.firstOrNull { it.affordable && (it.action as? CastSpell)?.cardId == spell &&
        target in it.validTargets.orEmpty() }
    return (offer?.action as? CastSpell)?.copy(targets = listOf(ChosenTarget.Permanent(target)))
}

private fun preparedRunner(services: EngineServices, request: GameplayRequest, stage: RemovalStage,
    original: EntityId, pressured: Boolean): NativeGameplay {
    val shell = stage.opening.players.last()
    val afterTurn = stage.opening.state.turnNumber
    val visit = stage.opening.state.objectRef(original)
    return NativeGameplay(services, request, experimentalStart = { stage.opening }, expandedCompletions = true,
        deferFailedAutoPay = true, externalPriority = { _, state, offers ->
            if (state.priorityPlayerId != shell) null
            else if (pressured && state.turnNumber > afterTurn && visit != null && state.isCurrentObject(visit))
                removalOffer(offers, stage.spell, original) ?: passivePressureAction(offers)
            else passivePressureAction(offers)
        })
}

@Serializable
private data class WitnessOutletEffect(val activation: EntityId, val source: EntityId, val payer: EntityId,
    val target: EntityId, val opponentDamage: Int, val drainTrigger: EntityId?, val opponentDrain: Int, val focalGain: Int)

/** Requires the exact native activation and a sole payer death before assigning a Cutthroat trigger. */
private fun outletEffects(rows: List<StepRecord>, focal: EntityId, opponent: EntityId): List<WitnessOutletEffect> {
    val resolutions = rows.mapNotNull { row ->
        isolatedAbilityResolution(row.events)?.let { checkNotNull(it.abilityEntityId) to row.events }
    }.toMap()
    return rows.mapNotNull { row ->
        val action = row.submission as? ActivateAbility ?: return@mapNotNull null
        val activation = row.events.filterIsInstance<AbilityActivatedEvent>().singleOrNull {
            it.sourceId == action.sourceId && it.sourceName == "Goblin Bombardment" && it.controllerId == focal
        } ?: return@mapNotNull null
        val id = activation.abilityEntityId ?: return@mapNotNull null
        val payer = row.events.filterIsInstance<PermanentsSacrificedEvent>().singleOrNull { it.playerId == focal }
            ?.permanentIds?.singleOrNull() ?: return@mapNotNull null
        val target = when (val choice = action.targets.singleOrNull()) {
            is ChosenTarget.Player -> choice.playerId
            is ChosenTarget.Permanent -> choice.entityId
            else -> return@mapNotNull null
        }
        val damage = resolutions[id].orEmpty().filterIsInstance<DamageDealtEvent>()
            .filter { it.sourceId == activation.sourceId && it.targetId == target && target == opponent }.sumOf { it.amount }
        val deaths = row.events.filterIsInstance<ZoneChangeEvent>().filter { it.isBattlefieldDeparture && it.toZone == Zone.GRAVEYARD }
        val drain = if (deaths.singleOrNull()?.entityId == payer) row.events.filterIsInstance<AbilityTriggeredEvent>()
            .singleOrNull { it.controllerId == focal && it.sourceName == "Zulaport Cutthroat" } else null
        val drainId = drain?.abilityEntityId
        val drainEvents = resolutions[drainId].orEmpty()
        val gain = drainEvents.filterIsInstance<LifeChangedEvent>().filter { it.playerId == focal &&
            it.reason == LifeChangeReason.LIFE_GAIN }.sumOf { it.newLife - it.oldLife }
        val loss = drainEvents.filterIsInstance<LifeChangedEvent>().filter { it.playerId == opponent &&
            it.reason == LifeChangeReason.LIFE_LOSS }.sumOf { it.oldLife - it.newLife }
        WitnessOutletEffect(id, activation.sourceId, payer, target, damage, drainId, loss, gain)
    }
}

@Serializable
private data class OutletMilestone(val at: Int, val events: List<GameEvent>)

private fun outletMilestones(rows: List<StepRecord>, tracked: Set<EntityId>): List<OutletMilestone> =
    rows.mapIndexedNotNull { index, row ->
        val events = row.events.filter { event ->
            when (event) {
                is SpellCastEvent -> event.cardName == "Goblin Bombardment" || event.spellEntityId in tracked
                is ZoneChangeEvent -> event.entityId in tracked || event.entityName in setOf("Goblin Bombardment", "Zulaport Cutthroat")
                is ManaAddedEvent -> event.sourceId in tracked
                is AbilityActivatedEvent -> event.sourceName == "Goblin Bombardment"
                is AbilityTriggeredEvent -> event.sourceName == "Zulaport Cutthroat"
                is AbilityResolvedEvent -> event.sourceName in setOf("Goblin Bombardment", "Zulaport Cutthroat")
                is ResolvedEvent -> event.entityId in tracked
                is SpellFizzledEvent -> event.spellEntityId in tracked
                is PermanentsSacrificedEvent, is DamageDealtEvent, is LifeChangedEvent, is PlayerLostEvent -> true
                else -> false
            }
        }
        events.takeIf { it.isNotEmpty() }?.let { OutletMilestone(index + 1, it) }
    }

@Serializable
private data class OutletForkEvidence(val name: String, val actions: List<GameAction>, val rejectedAt: List<Int>,
    val stop: String, val failure: String?, val digest: String, val position: OutletPosition,
    val effects: List<WitnessOutletEffect>, val milestones: List<OutletMilestone>)

private fun forkEvidence(name: String, rows: List<StepRecord>, state: GameState, players: List<EntityId>,
    stop: String, failure: String?, tracked: Set<EntityId>) = OutletForkEvidence(name, rows.mapNotNull(StepRecord::submission),
    rows.mapIndexedNotNull { index, row -> (index + 1).takeIf { row.outcome is Outcome.Rejected } },
    stop, failure, stateDigest(state), state.position(players), outletEffects(rows, players.first(), players.last()),
    outletMilestones(rows, tracked))

@Serializable
private data class InvestmentEvidence(val condition: String, val seed: Long, val opening: String, val prefix: Int,
    val rootDigest: String, val scionAfterOpening: Boolean?, val scionAtEnd: Boolean, val outletsAfterOpening: List<EntityId>?,
    val outletsAtEnd: List<EntityId>, val outletWindows: Int, val windowsAfterRemoval: Int,
    val paidWindowsAfterRemoval: Int, val originalRemovedAt: Int?, val additionalEnteredAt: Int?,
    val nativeAttempts: Int, val accepted: Int, val wallNs: Long, val enumerationNs: Long, val replayNs: Long,
    val observations: List<ContributionObservation>, val result: OutletForkEvidence)

@Serializable
private data class MarginalWitness(val seed: Long, val policy: Long, val prefix: Int, val original: EntityId,
    val added: EntityId, val payer: EntityId, val token: EntityId, val activationDigest: String, val frozenDigest: String,
    val originalRootDigest: String, val preparedActivationDigest: String, val preparedInvestmentDigest: String,
    val witnessRemoval: EntityId, val witnessPlains: EntityId, val investmentRemoval: EntityId, val investmentPlains: EntityId,
    val recoveryNs: Long, val witnessNs: Long, val witnessReplayNs: Long, val nativeAttempts: Int,
    val paths: List<OutletForkEvidence>)

class MarginalOutletContributionTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("replay a funded outlet and test its marginal contribution in matched forks") {
        if (System.getenv("MODEL_C_MARGINAL_OUTLET") != "1") return@test
        val recoveryMark = System.nanoTime()
        val receipt = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/adaptive-continuation-receipt.json")
        val old = Json.parseToJsonElement(Files.readString(receipt)).jsonObject.getValue("roots").jsonArray
            .map { it.jsonObject }.single { it.getValue("context").jsonPrimitive.content == "TIGHT_MAIN" }
        val recorded = old.getValue("rounds").jsonArray.map { it.jsonObject }
            .single { it.getValue("method").jsonPrimitive.content == "ADAPTIVE" }.getValue("paths").jsonArray
            .map { it.jsonObject }.single { it.getValue("seed").jsonPrimitive.long == 1402138L &&
                it.getValue("opening").jsonPrimitive.content == "ordinary" }
        val engineSeed = old.getValue("seed").jsonPrimitive.long
        val policy = old.getValue("policy").jsonPrimitive.long
        val prefix = old.getValue("prefix").jsonPrimitive.int
        val scion = labNativeJson.decodeFromJsonElement<EntityId>(old.getValue("token"))
        val exactActions = recorded.getValue("actions").jsonArray.map { labNativeJson.decodeFromJsonElement<GameAction>(it) }
        val recordedActivation = exactActions[40] as ActivateAbility
        val added = recordedActivation.sourceId
        val payer = checkNotNull(recordedActivation.costPayment).sacrificedPermanents.single()
        val target = recordedActivation.targets.single()
        val request = tokenPressurePopulation("Carrier Thrall")
        val services = nativeResearchServices(gameplayDefinitions(catalog, request) +
            listOf("Disenchant", "Plains").map(catalog.registry::requireCard))
        val natural = substitutionGameplay(services, request, TokenDose.PASSIVE, "Eldrazi Scion Token")
        val start = natural.start(engineSeed)
        val (focal, shell) = start.players
        val root = natural.checkpoint(start, policy, GameplayMetrics(), retain = true, branchable = true)
        val prefixPath = natural.advance(root, request.turns, Long.MAX_VALUE, GameplayMetrics(),
            checkpointAfterSubmissions = prefix)
        prefixPath.stop shouldBe "DECISION_CHECKPOINT"
        val rootDigest = stateDigest(root.state)
        rootDigest shouldBe old.getValue("digest").jsonPrimitive.content
        val original = root.state.outlets(focal).single()
        val tracked = setOf(original, added, payer, scion)
        val local = LocalNative(natural, start, 64)
        val beforeUse = exactActions.take(40).fold(LocalPath(root.state), local::submit)
        check(beforeUse.rows.none { it.outcome is Outcome.Rejected })
        val frozen = exactActions.drop(40).fold(beforeUse, local::submit)
        val frozenDigest = stateDigest(frozen.state)
        frozenDigest shouldBe recorded.getValue("digest").jsonPrimitive.content
        val recoveryNs = System.nanoTime() - recoveryMark
        val witnessMark = System.nanoTime()

        fun alternatives(native: NativeGameplay, position: Start) =
            bombardmentChoices(position.state, native.rootOffers(position), payer).filter { it.targets == listOf(target) }
        val later = start.copy(state = beforeUse.state)
        val available = alternatives(natural, later)
        available.map { it.sourceId }.toSet() shouldBe setOf(original, added)
        val actual = local.settle(local.submit(beforeUse, recordedActivation))
        val substituteAction = available.single { it.sourceId == original }
        val substitute = local.settle(local.submit(beforeUse, substituteAction))
        val lateRows = beforeUse.rows.size
        val actualEffect = outletEffects(actual.rows.drop(lateRows), focal, shell).single()
        val substituteEffect = outletEffects(substitute.rows.drop(lateRows), focal, shell).single()
        actualEffect.copy(source = original) shouldBe substituteEffect
        actualEffect.opponentDamage shouldBe 1
        actualEffect.opponentDrain shouldBe 1
        actualEffect.focalGain shouldBe 1
        actual.state.position(start.players) shouldBe substitute.state.position(start.players)
        alternatives(natural, later.copy(state = substitute.state)).isEmpty() shouldBe true

        val witnessStage = stageRemoval(later.copy(events = emptyList()), services)
        val prepared = preparedRunner(services, request, witnessStage, original, false)
        val prepLocal = LocalNative(prepared, witnessStage.opening, 24)
        val common = LocalPath(witnessStage.opening.state)
        val equalPassive = prepLocal.settle(prepLocal.submit(common, substituteAction))
        var opponentPriority = common
        repeat(5) {
            if (opponentPriority.state.priorityPlayerId != shell)
                opponentPriority = prepLocal.submit(opponentPriority, PassPriority(checkNotNull(opponentPriority.state.priorityPlayerId)))
        }
        opponentPriority.state.priorityPlayerId shouldBe shell
        val disenchant = checkNotNull(removalOffer(prepLocal.offers(opponentPriority.state), witnessStage.spell, original))
        val onStack = prepLocal.submit(opponentPriority, disenchant)
        check(!onStack.rejected)
        val destroyed = prepLocal.settle(onStack)
        destroyed.state.outlets(focal) shouldBe listOf(added)
        destroyed.events.filterIsInstance<ZoneChangeEvent>().any { it.entityId == original &&
            it.isBattlefieldDeparture && it.toZone == Zone.GRAVEYARD } shouldBe true
        var afterRemoval = destroyed
        if (afterRemoval.state.priorityPlayerId != focal) {
            afterRemoval = prepLocal.submit(afterRemoval, PassPriority(checkNotNull(afterRemoval.state.priorityPlayerId)))
        }
        afterRemoval.state.priorityPlayerId shouldBe focal
        val unavailable = prepLocal.submit(afterRemoval, substituteAction)
        unavailable.rejected shouldBe true
        val survives = alternatives(prepared, witnessStage.opening.copy(state = afterRemoval.state)).single()
        survives.sourceId shouldBe added
        val resilient = prepLocal.settle(prepLocal.submit(afterRemoval, survives))
        val resilientEffect = outletEffects(resilient.rows, focal, shell).single()
        listOf(resilientEffect.opponentDamage, resilientEffect.opponentDrain, resilientEffect.focalGain) shouldBe listOf(1, 1, 1)

        var response = onStack
        if (response.state.priorityPlayerId != focal) response = prepLocal.submit(response, PassPriority(shell))
        val liveOriginal = alternatives(prepared, witnessStage.opening.copy(state = response.state)).single { it.sourceId == original }
        val responded = prepLocal.settle(prepLocal.submit(response, liveOriginal))
        outletEffects(responded.rows, focal, shell).single().opponentDamage shouldBe 1
        responded.state.outlets(focal) shouldBe listOf(added)
        val witnessNs = System.nanoTime() - witnessMark
        val replayMark = System.nanoTime()
        val branches = buildList {
            for ((label, path) in listOf("frozen" to frozen, "new source" to actual, "original substitute" to substitute)) {
                natural.trace(start, prefixPath.copy(state = path.state, steps = root.records + path.rows), 0,
                    engineSeed, policy, prefix).replayed shouldBe true
                add(forkEvidence(label, path.rows.drop(lateRows), path.state, start.players, "SETTLED", null, tracked))
            }
            for ((label, path) in listOf("prepared passive original" to equalPassive, "original after removal" to unavailable,
                "added after removal" to resilient, "original in response" to responded)) {
                val failure = (path.rows.lastOrNull()?.outcome as? Outcome.Rejected)?.reason?.message
                val stop = if (path.rejected) "REJECTED" else "SETTLED"
                prepared.trace(witnessStage.opening, prefixPath.copy(state = path.state, steps = path.rows, stop = stop),
                    0, engineSeed, policy).replayed shouldBe true
                add(forkEvidence(label, path.rows, path.state, start.players, stop, failure, tracked + witnessStage.spell))
            }
        }
        val witnessReplayNs = System.nanoTime() - replayMark
        val investmentStage = stageRemoval(start.copy(state = root.state, events = emptyList()), services)
        println("MARGINAL_WITNESS " + marginalJson.encodeToString(MarginalWitness(engineSeed, policy, prefix, original,
            added, payer, scion, stateDigest(beforeUse.state), frozenDigest, rootDigest, stateDigest(witnessStage.opening.state),
            stateDigest(investmentStage.opening.state), witnessStage.spell, witnessStage.plains, investmentStage.spell,
            investmentStage.plains, recoveryNs, witnessNs, witnessReplayNs, local.submissions + prepLocal.submissions, branches)))

        val options = natural.rootOffers(start.copy(state = root.state))
        val burn = bombardmentChoices(root.state, options, scion).single { it.targets == listOf(target) }
        val openings = linkedMapOf("ordinary" to emptyList(), "pass" to listOf(PassPriority(focal)),
            "outlet" to listOf(burn), "fund outlet" to exactActions.take(2))
        for (condition in listOf("natural passive", "prepared passive", "prepared Disenchant")) {
            val preparedCondition = condition != "natural passive"
            val runner = if (!preparedCondition) natural else preparedRunner(services, request, investmentStage, original,
                condition == "prepared Disenchant")
            val base = if (!preparedCondition) root else runner.checkpoint(investmentStage.opening, policy,
                GameplayMetrics(), retain = true, branchable = true).also { it.stop = "DECISION_CHECKPOINT" }
            for (suffix in listOf(1402007L, 1402138L, 1402269L)) {
                for ((label, moves) in openings) {
                    val mark = System.nanoTime()
                    val metrics = GameplayMetrics()
                    val tokenRef = checkNotNull(base.state.objectRef(scion))
                    val originalRef = checkNotNull(base.state.objectRef(original))
                    val contribution = ContinuationContribution(tokenRef, null, focal, shell)
                    var cursor = base.fork(suffix)
                    var removalAt: Int? = null
                    var addedAt: Int? = null
                    var windows = 0
                    var windowsAfterRemoval = 0
                    var paidWindowsAfterRemoval = 0
                    fun advance(depth: Int, action: GameAction? = null) = runner.advance(cursor, request.turns, Long.MAX_VALUE,
                        metrics, firstSubmission = action, checkpointAfterSubmissions = base.submissions + depth,
                        observeTransaction = { row, before, after ->
                            val at = cursor.submissions - base.submissions
                            contribution.observe(at, row, before, after)
                            for (event in row.events.filterIsInstance<ZoneChangeEvent>()) {
                                if (removalAt == null && event.oldObject == originalRef && event.isBattlefieldDeparture) removalAt = at
                                if (addedAt == null && event.entityId == added && event.toZone == Zone.BATTLEFIELD) addedAt = at
                            }
                        },
                        observeOffers = { state, offers ->
                            val outlet = state.priorityPlayerId == focal && offers.any { offer ->
                                val activation = offer.action as? ActivateAbility
                                activation != null && state.cardName(activation.sourceId) == "Goblin Bombardment" &&
                                    offer.additionalCostInfo?.validSacrificeTargets.orEmpty().isNotEmpty() &&
                                    !offer.validTargets.isNullOrEmpty()
                            }
                            if (outlet) windows++
                            if (state.priorityPlayerId == focal && removalAt != null) {
                                windowsAfterRemoval++
                                if (outlet) paidWindowsAfterRemoval++
                            }
                        })
                    moves.forEachIndexed { index, action ->
                        val segment = advance(index + 1, action)
                        segment.stop shouldBe "DECISION_CHECKPOINT"
                        cursor = cursor.fork()
                    }
                    val afterOpening = cursor.state.takeIf { moves.isNotEmpty() }
                    val path = advance(continuationDepth)
                    val wallNs = System.nanoTime() - mark
                    val replayStart = System.nanoTime()
                    runner.trace(base.start, path, 0, engineSeed, policy, base.submissions, BranchLineage(0, suffix)).replayed shouldBe true
                    val replayNs = System.nanoTime() - replayStart
                    val rows = path.steps.drop(base.submissions)
                    println("MARGINAL_LANE " + marginalJson.encodeToString(InvestmentEvidence(condition, suffix, label,
                        base.submissions, stateDigest(base.state), afterOpening?.isCurrentObject(tokenRef),
                        path.state.isCurrentObject(tokenRef), afterOpening?.outlets(focal), path.state.outlets(focal), windows,
                        windowsAfterRemoval, paidWindowsAfterRemoval, removalAt, addedAt, metrics.submitted, metrics.accepted,
                        wallNs, metrics.enumerationNs, replayNs, contribution.observations, forkEvidence(label, rows, path.state,
                            start.players, path.stop, path.failure, tracked + investmentStage.spell))))
                }
            }
        }
        stateDigest(root.state) shouldBe rootDigest
    }
})
