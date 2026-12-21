package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.battlefield.TappedComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.research.*
import dev.mtg.assistant.scenarioDriver
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val tokenBySlot = linkedMapOf("Doomed Dissenter" to "Zombie Token", "Carrier Thrall" to "Eldrazi Scion Token",
    "Nested Shambler" to "Squirrel Token")

@Serializable
internal enum class TokenDose(val spell: String?) { PASSIVE(null), ONE("Geistflame"), TWO("Shock") }

internal fun stageTokenPressure(start: Start) = stagePressureCards(start,
    listOf("Mountain" to Zone.BATTLEFIELD, "Geistflame" to Zone.EXILE, "Shock" to Zone.EXILE))

internal fun TokenDose.parked(start: Start) = spell?.let { name ->
    start.state.getZone(start.players.last(), Zone.EXILE).single { start.state.cardName(it) == name }
}

private fun targets(start: Start, state: GameState, token: String) =
    state.controlledBattlefield(start.players.first()).filter { state.cardName(it) == token }

internal fun TokenDose.canRelease(start: Start, state: GameState, token: String): Boolean {
    val id = parked(start) ?: return false
    val visit = checkNotNull(start.state.objectRef(id))
    return !state.gameOver && state.isCurrentObject(visit) && targets(start, state, token).isNotEmpty()
}

internal fun TokenDose.choose(start: Start, state: GameState, offers: List<LegalAction>, token: String): GameAction? {
    if (state.priorityPlayerId != start.players.last()) return null
    val id = parked(start)
    if (id != null && state.logicalZone(id)?.zoneType == Zone.HAND) {
        val offered = offers.firstOrNull { (it.action as? CastSpell)?.cardId == id }
        val target = targets(start, state, token).firstOrNull { it in offered?.validTargets.orEmpty() }
        if (target != null) return (offered?.action as CastSpell).copy(targets = listOf(ChosenTarget.Permanent(target)))
    }
    return passivePressureAction(offers)
}

internal fun tokenPressurePopulation(candidate: String) = slotPopulation(candidate).let {
    it.copy(decks = listOf(it.decks.first(), List(26) { "Mountain" } + listOf("Geistflame", "Shock")))
}

internal fun TokenDose.release(start: Start, state: GameState, token: String) =
    if (!canRelease(start, state, token)) state else state.moveToZone(checkNotNull(parked(start)),
        ZoneKey(start.players.last(), Zone.EXILE), ZoneKey(start.players.last(), Zone.HAND))

@Serializable
private data class TargetAtCast(val id: String, val turn: Int, val toughness: Int?, val tapped: Boolean)

@Serializable
private data class TokenPressureRow(val dose: TokenDose, val replay: SlotRun, val releasedTurn: Int?,
    val releasedAfter: Int?, val castAt: Int?, val target: TargetAtCast?, val hit: Int, val killedByHit: Boolean, val sacrificedBeforeHit: Boolean,
    val laterSlotCasts: Int, val laterReplacements: Int, val latterTargetEvents: List<String>)

@Serializable
private data class TokenPressureBranch(val candidate: String, val seed: Long, val prefix: Int, val seedSuffix: Long,
    val intervention: String, val castAt: Int?, val hit: Int, val life: List<Int>, val stop: String, val digest: String)

class SacrificeSlotPressureTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = catalog.registry.requireCard(name)

    test("replay the Thrall auto-pay rejection and try the explicit native mana route") {
        val request = slotPopulation("Carrier Thrall")
        val services = EngineServices(CardRegistry().apply { register(gameplayDefinitions(catalog, request)) })
        val native = NativeGameplay(services, request, expandedCompletions = true)
        val start = native.start(292001)
        val path = native.explore(start, 302001, Long.MAX_VALUE, GameplayMetrics(), retain = true)
        path.failure shouldBe "Rejected: Not enough mana to auto-pay"
        native.trace(start, path, 1, 292001, 302001).replayed shouldBe true
        val last = path.steps.last().submission as CastSpell
        val prefix = path.steps.size - 1
        val root = native.checkpoint(start, 302001, GameplayMetrics(), retain = true)
        native.advance(root, request.turns, Long.MAX_VALUE, GameplayMetrics(), checkpointAfterSubmissions = prefix)
            .stop shouldBe "DECISION_CHECKPOINT"
        val state = root.state
        val digest = stateDigest(state)
        val offers = native.rootOffers(start.copy(state = state))
        val cast = offers.single { (it.action as? CastSpell)?.cardId == last.cardId }
        native.execute(state, last).error shouldBe "Not enough mana to auto-pay"
        val scions = offers.filter { offer ->
            val action = offer.action as? ActivateAbility
            action != null && offer.affordable && offer.isManaAbility && state.cardName(action.sourceId) == "Eldrazi Scion Token"
        }
        cast.affordable shouldBe true
        cast.autoTapPreview shouldBe null
        val scion = scions.single().action as ActivateAbility
        val activated = resolveIntervention(native, state, scion)
        val mana = activated.flatMap { it.events }.filterIsInstance<ManaAddedEvent>()
            .single { it.sourceId == scion.sourceId }.colorless
        mana shouldBe 1
        val paid = native.execute(activated.last().state, last)
        paid.error shouldBe null
        paid.events.filterIsInstance<ManaSpentEvent>().sumOf { it.colorless } shouldBe 1
        stateDigest(state) shouldBe digest
        val recovery = NativeGameplay(services, request, expandedCompletions = true, deferFailedAutoPay = true)
        val resumedStart = recovery.start(292001)
        val resumedMetrics = GameplayMetrics()
        val resumed = recovery.explore(resumedStart, 302001, Long.MAX_VALUE, resumedMetrics, retain = true)
        resumed.steps.take(path.steps.size) shouldBe path.steps
        resumedMetrics.deferredAutoPay shouldBe
            resumed.steps.count { it.outcome is Outcome.Rejected && it !== resumed.steps.last() }
        check(resumedMetrics.deferredAutoPay > 0)
        val next = resumed.steps[path.steps.size]
        next.submission?.playerId shouldBe last.playerId
        check(next.submission != last && next.outcome !is Outcome.Rejected)
        recovery.trace(resumedStart, resumed, 1, 292001, 302001).replayed shouldBe true
        val paused = recovery.checkpoint(resumedStart, 302001, GameplayMetrics(), retain = true)
        recovery.advance(paused, request.turns, Long.MAX_VALUE, GameplayMetrics(), checkpointAfterSubmissions = path.steps.size)
            .stop shouldBe "DECISION_CHECKPOINT"
        stateDigest(paused.state) shouldBe digest
        val fork = paused.fork(329001)
        fork.deferredOffers.single().action shouldBe cast.action
        val child = recovery.advance(fork, request.turns, Long.MAX_VALUE, GameplayMetrics())
        check(child.steps[path.steps.size].submission != last)
        paused.deferredOffers.single().action shouldBe cast.action
        stateDigest(paused.state) shouldBe digest
        println("TOKEN_PAYMENT_RESUMED prefix=$prefix next=${next.submission} " +
            "deferred=${resumedMetrics.deferredAutoPay} stop=${resumed.stop}")
        println("TOKEN_PAYMENT seed=292001 prefix=$prefix cast=${state.cardName(last.cardId)} affordable=${cast.affordable} " +
            "preview=${cast.autoTapPreview} scion=${scion.sourceId} explicitMana=$mana retry=accepted original=${last.paymentStrategy}")
    }

    for ((name, tokenName) in tokenBySlot) test("prepared one-power attacker tests immediate defense from $name") {
        val driver = scenarioDriver(card(name), card("Goblin Bombardment"), card("Raging Goblin"))
        val focal = checkNotNull(driver.activePlayer)
        val shell = driver.state.turnOrder.single { it != focal }
        val body = driver.putCreatureOnBattlefield(focal, name)
        val outlet = driver.putPermanentOnBattlefield(focal, "Goblin Bombardment")
        val attacker = driver.putCreatureOnBattlefield(shell, "Raging Goblin")
        val native = NativeGameplay(driver.services, slotPopulation(name))
        val activated = ActivateAbility(focal, outlet, card("Goblin Bombardment").script.activatedAbilities.single().id,
            listOf(ChosenTarget.Player(shell)), costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(body)))
        val acquired = resolveIntervention(native, driver.state, activated)
        val token = acquired.flatMap { it.events }.filterIsInstance<ZoneChangeEvent>()
            .single { it.toZone == Zone.BATTLEFIELD && it.entityName == tokenName }.entityId

        // Stage the opposing declare-attackers window while retaining the current tap state.
        var state = acquired.last().state.copy(activePlayerId = shell, priorityPlayerId = shell,
            step = Step.DECLARE_ATTACKERS, phase = Step.DECLARE_ATTACKERS.phase)
        fun submit(action: GameAction) {
            val result = native.execute(state, action)
            check(result.error == null) { "$action: ${result.error}" }
            state = result.state
        }
        fun pass() = submit(PassPriority(checkNotNull(state.priorityPlayerId)))
        submit(DeclareAttackers(shell, mapOf(attacker to focal)))
        repeat(8) { if (state.step != Step.DECLARE_BLOCKERS) pass() }
        state.step shouldBe Step.DECLARE_BLOCKERS
        val offers = native.rootOffers(Start(state, emptyList(), listOf(focal, shell)))
        val legal = offers.single { it.action is DeclareBlockers }.validBlockers.orEmpty()
        val blocks = token in legal
        blocks shouldBe (name != "Nested Shambler")
        submit(DeclareBlockers(focal, if (blocks) mapOf(token to listOf(attacker)) else emptyMap()))
        repeat(10) {
            if (state.step in setOf(Step.DECLARE_BLOCKERS, Step.COMBAT_DAMAGE)) pass()
        }
        state.life(focal) shouldBe if (blocks) 20 else 19
        val survived = token in state.getBattlefield()
        survived shouldBe (name != "Carrier Thrall")
        println("TOKEN_COMBAT $name blocks=$blocks life=${state.life(focal)} survived=$survived")
    }

    test("matched deck-origin token pressure and unopposed histories replay independently") {
        if (System.getenv("MODEL_C_TOKEN_PRESSURE") != "1") return@test
        var branchCount = 0
        for ((base, size) in listOf(300000L to 2, 301000L to 4, 302000L to 4)) {
            for ((candidate, token) in tokenBySlot.entries.let { if (base == 302000L) it.reversed() else it.toList() }) {
                val request = tokenPressurePopulation(candidate)
                val services = EngineServices(CardRegistry().apply { register(gameplayDefinitions(catalog, request)) })
                for (seed in base until base + size) {
                    val policy = seed + 10000
                    var unopposed: Trajectory? = null
                    for (dose in TokenDose.entries) {
                        var firstOffer: Int? = null
                        val native = NativeGameplay(services, request, experimentalStart = ::stageTokenPressure,
                            externalPriority = { start, state, offers ->
                                if (firstOffer == null && state.priorityPlayerId == start.players.first() &&
                                    offers.any { (it.action as? CastSpell)?.cardId?.let(state::cardName) == candidate })
                                    firstOffer = state.turnNumber
                                dose.choose(start, state, offers, token)
                            },
                            expandedCompletions = true, experimentalBoundary = { start, state ->
                                dose.release(start, state, token)
                            })
                        val start = native.start(seed)
                        val actor = start.players.first()
                        var firstHand: Int? = null
                        var releasedTurn: Int? = null
                        var releasedAfter: Int? = null
                        var transactions = 0
                        var target: TargetAtCast? = null
                        val tapped = mutableSetOf<EntityId>()
                        val parked = dose.parked(start)
                        fun hand(state: GameState) {
                            if (firstHand == null && state.getHand(actor).any { state.cardName(it) == candidate })
                                firstHand = state.turnNumber
                        }
                        hand(start.state)
                        val game = native.checkpoint(start, policy, GameplayMetrics(), retain = true, branchable = true)
                        val path = native.advance(game, request.turns, Long.MAX_VALUE, GameplayMetrics(),
                            observeTransaction = { row, _, state ->
                                transactions++
                                hand(state)
                                if (releasedTurn == null && dose.canRelease(start, state, token)) {
                                    releasedTurn = state.turnNumber
                                    releasedAfter = transactions
                                }
                                for (move in row.events.filterIsInstance<ZoneChangeEvent>()) {
                                    if (move.toZone == Zone.BATTLEFIELD && move.entityName == token &&
                                        state.getEntity(move.entityId)?.has<TappedComponent>() == true) tapped += move.entityId
                                }
                                val cast = row.submission as? CastSpell
                                if (cast != null && cast.cardId == parked) {
                                    val id = (cast.targets.single() as ChosenTarget.Permanent).entityId
                                    target = TargetAtCast(id.value, row.turn, state.projectedState.getToughness(id),
                                        state.getEntity(id)?.has<TappedComponent>() == true)
                                }
                            })
                        native.trace(start, path, (seed - base).toInt(), seed, policy).replayed shouldBe true
                        val castIndex = path.steps.indexOfFirst { it.outcome !is Outcome.Rejected &&
                            parked != null && (it.submission as? CastSpell)?.cardId == parked }.takeIf { it >= 0 }
                        val passive = unopposed
                        if (dose == TokenDose.PASSIVE) unopposed = path else releasedAfter?.let { boundary ->
                            path.steps.take(boundary).map { it.submission to it.events } shouldBe
                                checkNotNull(passive).steps.take(boundary).map { it.submission to it.events }
                        }
                        val receipt = slotEvidence(candidate, seed, start, path, firstHand, firstOffer, tapped)
                        val after = castIndex?.let { path.steps.drop(it) }.orEmpty()
                        val targetId = target?.id?.let(::EntityId)
                        val resolutionIndex = after.indexOfFirst { row -> row.events.any { event ->
                            when (event) {
                                is ResolvedEvent -> event.entityId == parked
                                is SpellFizzledEvent -> event.spellEntityId == parked
                                is SpellCounteredEvent -> event.spellEntityId == parked
                                else -> false
                            }
                        } }
                        val hitRow = after.firstOrNull { row -> row.events.filterIsInstance<DamageDealtEvent>()
                            .any { it.sourceId == parked && it.targetId == targetId } }
                        val hit = hitRow?.events?.filterIsInstance<DamageDealtEvent>()
                            ?.filter { it.sourceId == parked && it.targetId == targetId }?.sumOf { it.amount } ?: 0
                        val throughResolution = if (resolutionIndex < 0) after else after.take(resolutionIndex + 1)
                        val departures = throughResolution.flatMap { it.events }.filterIsInstance<ZoneChangeEvent>()
                            .filter { it.entityId == targetId && it.fromZone == Zone.BATTLEFIELD }
                        val row = TokenPressureRow(dose, receipt, releasedTurn, releasedAfter, castIndex?.plus(1), target, hit,
                            hitRow?.events?.filterIsInstance<ZoneChangeEvent>()?.any { it.entityId == targetId &&
                                it.fromZone == Zone.BATTLEFIELD && it.toZone == Zone.GRAVEYARD } == true,
                            hit == 0 && departures.any { it.wasSacrificed },
                            after.sumOf { step -> step.events.filterIsInstance<SpellCastEvent>()
                                .count { it.casterId == actor && it.cardName == candidate } },
                            receipt.deaths.filter { castIndex != null && (it.resolution ?: 0) > castIndex + 1 }.sumOf { it.tokens.size },
                            receipt.resourceEvents.filter { line -> castIndex != null &&
                                line.substringBefore(' ').toInt() > castIndex && target?.id?.let { id ->
                                    line.split(' ').contains(id) || line.endsWith("paid=$id")
                                } == true })
                        println("TOKEN_GAME " + Json.encodeToString(row))
                        if (base == 301000L && candidate == "Carrier Thrall" &&
                            castIndex != null && dose == TokenDose.ONE && branchCount < 1) {
                            val root = native.checkpoint(start, policy, GameplayMetrics(), retain = true, branchable = true)
                            native.advance(root, request.turns, Long.MAX_VALUE, GameplayMetrics(), checkpointAfterSubmissions = castIndex)
                                .stop shouldBe "DECISION_CHECKPOINT"
                            val digest = stateDigest(root.state)
                            val original = path.steps[castIndex].submission as CastSpell
                            val pass = PassPriority(checkNotNull(root.state.priorityPlayerId))
                            for ((ordinal, action) in listOf(original, pass).withIndex()) {
                                val fork = root.fork(615001)
                                val result = native.advance(fork, request.turns, Long.MAX_VALUE, GameplayMetrics(), firstSubmission = action)
                                result.steps.take(castIndex) shouldBe root.records
                                native.trace(start, result, ordinal, seed, policy, castIndex, BranchLineage(ordinal, 615001))
                                    .replayed shouldBe true
                                val branchCast = result.steps.indexOfFirst { (it.submission as? CastSpell)?.cardId == parked }
                                val branchHit = result.steps.flatMap { it.events }.filterIsInstance<DamageDealtEvent>()
                                    .filter { it.sourceId == parked }.sumOf { it.amount }
                                val receipt = TokenPressureBranch(candidate, seed, castIndex, 615001, action.kind(),
                                    branchCast.takeIf { it >= 0 }?.plus(1), branchHit,
                                    start.players.map(result.state::life), result.stop, stateDigest(result.state))
                                println("TOKEN_BRANCH " + Json.encodeToString(receipt))
                            }
                            stateDigest(root.state) shouldBe digest
                            branchCount++
                        }
                    }
                }
            }
        }
        branchCount shouldBe 1
    }
})
