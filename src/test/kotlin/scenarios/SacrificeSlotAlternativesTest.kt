package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.battlefield.TappedComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.research.*
import dev.mtg.assistant.scenarioDriver
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val bombardment = "Goblin Bombardment"
private const val cutthroat = "Zulaport Cutthroat"
private val alternatives = listOf("Doomed Dissenter", "Carrier Thrall", "Nested Shambler")

internal fun slotPopulation(candidate: String) = GameplayRequest(
    listOf(List(8) { "Mountain" } + List(8) { "Swamp" } +
        listOf(bombardment, candidate, cutthroat).flatMap { name -> List(4) { name } },
        interventionPopulation("Both").decks.last()),
    turns = 24, actions = 1_100, variant = GameplayVariant.EXTENDED, recordTrajectories = true
)

@Serializable
internal data class SlotDeath(val submission: Int, val body: String, val sacrifice: Boolean,
    val trigger: String?, val resolution: Int?, val tokens: List<String>, val cutthroatTriggers: List<String>,
    val cutthroatResolutions: List<String>, val status: String)

@Serializable
internal data class SlotRun(val candidate: String, val seed: Long, val policySeed: Long, val firstHand: Int?,
    val firstOffer: Int?, val casts: List<String>, val paidMana: Int, val deaths: List<SlotDeath>,
    val bodyCombat: Int, val tokenCombat: Int, val tappedEntries: Int, val bombardmentPayments: Int,
    val tokenBombardmentPayments: Int, val tokenDeathDrains: Int, val outletDamage: Int, val scionMana: Int,
    val resourceEvents: List<String>, val stop: String,
    val failure: String?, val finalLife: List<Int>, val losses: List<String>, val submissions: Int, val digest: String)

private fun List<GameEvent>.createdFor(player: EntityId) = filterIsInstance<ZoneChangeEvent>().filter {
    it.fromZone == null && it.toZone == Zone.BATTLEFIELD && it.ownerId == player
}

internal fun slotEvidence(candidate: String, seed: Long, start: Start, path: Trajectory,
    firstHand: Int?, firstOffer: Int?, tappedOnEntry: Set<EntityId>): SlotRun {
    val (actor, opponent) = start.players
    val events = path.steps.map { it.events }
    val resolutions = events.mapIndexedNotNull { index, transaction ->
        isolatedAbilityResolution(transaction)?.let { checkNotNull(it.abilityEntityId) to (index to it) }
    }.toMap()
    val casts = path.steps.flatMap { step -> step.events.filterIsInstance<SpellCastEvent>()
        .filter { it.casterId == actor && it.cardName == candidate }.map { it to step.turn } }
    val bodies = casts.map { it.first.spellEntityId }.toSet()
    fun drained(trigger: AbilityTriggeredEvent): String? {
        val resolution = resolutions[trigger.abilityEntityId]?.takeIf { it.second.sourceId == trigger.sourceId } ?: return null
        val changes = events[resolution.first].filterIsInstance<LifeChangedEvent>()
        val gain = changes.any { it.playerId == actor && it.reason == LifeChangeReason.LIFE_GAIN && it.newLife - it.oldLife == 1 }
        val loss = changes.any { it.playerId == opponent && it.reason == LifeChangeReason.LIFE_LOSS && it.oldLife - it.newLife == 1 }
        return trigger.abilityEntityId?.value?.takeIf { gain && loss }
    }
    fun List<GameEvent>.deaths() = filterIsInstance<ZoneChangeEvent>().filter {
        it.fromZone == Zone.BATTLEFIELD && it.toZone == Zone.GRAVEYARD
    }
    fun List<GameEvent>.payoffs() = filterIsInstance<AbilityTriggeredEvent>().filter {
        it.controllerId == actor && it.sourceName == cutthroat
    }
    val deaths = events.flatMapIndexed { index, transaction ->
        val moves = transaction.deaths()
        val queued = transaction.filterIsInstance<AbilityTriggeredEvent>().filter { it.controllerId == actor }
        moves.filter { it.entityId in bodies }.map { move ->
            val own = queued.singleOrNull { it.sourceId == move.entityId }
            val resolution = resolutions[own?.abilityEntityId]?.takeIf { it.second.sourceId == move.entityId }
            val tokens = resolution?.let { events[it.first].createdFor(actor).map { birth -> birth.entityId.value } }.orEmpty()
            // A shared death transaction could give the payoff another cause.
            val payoffs = if (moves.size == 1) transaction.payoffs() else emptyList()
            val paidOut = payoffs.mapNotNull(::drained)
            val status = when {
                own == null -> "NO_MATCHED_TRIGGER"
                resolution == null -> "UNRESOLVED_OR_AMBIGUOUS"
                tokens.isEmpty() -> "RESOLVED_WITHOUT_TOKEN"
                else -> "PRODUCED"
            }
            SlotDeath(index + 1, move.entityId.value, move.wasSacrificed, own?.abilityEntityId?.value,
                resolution?.let { it.first + 1 }, tokens, payoffs.mapNotNull { it.abilityEntityId?.value }, paidOut, status)
        }
    }
    val tokenIds = deaths.flatMap { it.tokens }.map(::EntityId).toSet()
    val live = (bodies + tokenIds).toMutableSet()
    val paid = mutableMapOf<EntityId, Pair<EntityId, EntityId>>()
    val resourceEvents = mutableListOf<String>()
    var bodyCombat = 0
    var tokenCombat = 0
    var outletDamage = 0
    var mana = 0
    var tokenDeathDrains = 0
    for ((index, transaction) in events.withIndex()) {
        val sacrifice = transaction.filterIsInstance<PermanentsSacrificedEvent>().singleOrNull { it.playerId == actor }
            ?.permanentIds?.singleOrNull()?.takeIf { it in live }
        val outlet = transaction.filterIsInstance<AbilityActivatedEvent>().singleOrNull {
            it.sourceName == bombardment && it.controllerId == actor
        }
        if (sacrifice != null && outlet != null) outlet.abilityEntityId?.let {
            paid[it] = outlet.sourceId to sacrifice
            resourceEvents += "${index + 1} paid $it using $sacrifice"
        }
        val tokenDeath = transaction.deaths().singleOrNull()?.entityId?.takeIf { it in tokenIds && it in live }
        if (tokenDeath != null) {
            val linked = transaction.payoffs().mapNotNull(::drained)
            tokenDeathDrains += linked.size
            if (linked.isNotEmpty()) resourceEvents += "${index + 1} token death $tokenDeath linked drains $linked"
        }
        val resolution = isolatedAbilityResolution(transaction)
        val payment = resolution?.abilityEntityId?.let(paid::get)?.takeIf { it.first == resolution.sourceId }
        for (event in transaction) when (event) {
            is DamageDealtEvent -> {
                if (event.targetId == opponent && event.isCombatDamage && event.sourceId in live) {
                    if (event.sourceId in tokenIds) tokenCombat += event.amount else bodyCombat += event.amount
                    resourceEvents += "${index + 1} combat ${event.sourceId} ${event.amount}"
                }
                if (payment != null && event.sourceId == payment.first && event.targetId == opponent) {
                    outletDamage += event.amount
                    resourceEvents += "${index + 1} outlet ${checkNotNull(resolution).abilityEntityId} ${event.amount} paid=${payment.second}"
                }
            }
            is ManaAddedEvent -> if (event.playerId == actor && event.sourceId == sacrifice && sacrifice in tokenIds) {
                mana += event.colorless
                resourceEvents += "${index + 1} mana ${event.sourceId} ${event.colorless}"
            }
            is ZoneChangeEvent -> if (event.fromZone == Zone.BATTLEFIELD) live.remove(event.entityId)
            else -> Unit
        }
    }
    return SlotRun(candidate, seed, seed + 10000, firstHand, firstOffer,
        casts.map { (cast, turn) -> "${cast.spellEntityId}/$turn/${cast.totalManaSpent}" }, casts.sumOf { it.first.totalManaSpent },
        deaths, bodyCombat, tokenCombat, tokenIds.count { it in tappedOnEntry }, paid.size,
        paid.values.count { it.second in tokenIds }, tokenDeathDrains, outletDamage, mana,
        resourceEvents, path.stop, path.failure, start.players.map(path.state::life),
        events.flatten().filterIsInstance<PlayerLostEvent>().map { "${it.playerId}/${it.reason}" },
        path.steps.count { it.submission != null }, stateDigest(path.state))
}

class SacrificeSlotAlternativesTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = catalog.registry.requireCard(name)

    test("configured death discovery identifies fixed responses and exposes the dynamic candidate boundary") {
        val scope = discoveryPopulation(catalog, "Judith, the Scourge Diva")
        val configuration = FocusedConfiguration.Deaths(modes = setOf(DeathContributionMode.RESPONDS))
        val report = evaluateFocused(catalog, scope, (alternatives + listOf("Blisterpod", "Unlucky Witness")).map(::card), configuration.family.id,
            scopedEvidence = true, configuration = configuration)
        report.results.single { it.card == "Blisterpod" && it.operation == "CREATE_TOKEN" }.verdict shouldBe Verdict.MATCH
        report.results.none { it.card == "Unlucky Witness" && it.operation == "CREATE_TOKEN" } shouldBe true
        for (candidate in alternatives) {
            val row = report.results.single { it.card == candidate && it.operation == "CREATE_TOKEN" }
            row.verdict shouldBe if (candidate == "Nested Shambler") Verdict.UNKNOWN else Verdict.MATCH
            row.deckEligibility shouldBe Verdict.MATCH
            val outcome = checkNotNull(row.eventOutcome)
            println("SLOT_VERDICT ${row.card} ${row.verdict} ${row.decisions.filter { it.verdict != Verdict.MATCH }}")
            println("SLOT_BINDING " + Json.encodeToString(outcome))
        }
    }

    for (name in alternatives) test("native replacement from $name preserves or adds payment routes") {
        val driver = scenarioDriver(card(name), card(bombardment), card(cutthroat))
        val actor = checkNotNull(driver.activePlayer)
        val opponent = driver.state.turnOrder.single { it != actor }
        val body = driver.putCreatureOnBattlefield(actor, name)
        val outlet = driver.putPermanentOnBattlefield(actor, bombardment)
        driver.putCreatureOnBattlefield(actor, cutthroat)
        val followup = driver.putCardInHand(actor, cutthroat)
        driver.giveMana(actor, Color.BLACK, 1)
        val native = NativeGameplay(driver.services, slotPopulation(name), expandedCompletions = true)
        fun offer(start: Start, predicate: (GameAction) -> Boolean) = native.rootOffers(start).single { predicate(it.action) }
        fun activation(state: GameState, source: EntityId) =
            offer(Start(state, emptyList(), listOf(actor, opponent))) { (it as? ActivateAbility)?.sourceId == source }
        fun sacrifice(state: GameState, victim: EntityId): List<ExecutionResult> {
            val offered = activation(state, outlet)
            check(victim in checkNotNull(offered.additionalCostInfo).validSacrificeTargets)
            val action = (offered.action as ActivateAbility).copy(targets = listOf(ChosenTarget.Player(opponent)),
                costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(victim)))
            return resolveIntervention(native, state, action)
        }
        val acquired = sacrifice(driver.state, body)
        val token = acquired.flatMap { it.events.createdFor(actor) }.single()
        val settled = acquired.last().state
        settled.life(opponent) shouldBe 18
        settled.life(actor) shouldBe 21
        val reference = stateDigest(settled)
        val tapped = settled.getEntity(token.entityId)?.has<TappedComponent>() == true
        tapped shouldBe (name == "Nested Shambler")
        val chosen = sacrifice(settled, token.entityId).last().state
        chosen.life(opponent) shouldBe 16
        val nextCast = CastSpell(actor, followup, paymentStrategy = PaymentStrategy.FromPool)
        check(native.execute(settled, nextCast).error != null)
        val tokenAbility = native.rootOffers(Start(settled, emptyList(), listOf(actor, opponent)))
            .firstOrNull { it.isManaAbility && (it.action as? ActivateAbility)?.sourceId == token.entityId }
        if (name == "Carrier Thrall") {
            val manaAction = checkNotNull(tokenAbility).action
            val converted = resolveIntervention(native, settled, manaAction)
            converted.flatMap { it.events }.filterIsInstance<ManaAddedEvent>()
                .single { it.sourceId == token.entityId }.colorless shouldBe 1
            val after = converted.last().state
            after.life(opponent) shouldBe 17
            native.execute(after, nextCast).error shouldBe null
        } else tokenAbility shouldBe null
        stateDigest(settled) shouldBe reference
        println("SLOT_CONTROL $name token=${token.entityName} tapped=$tapped damageRoute=true manaRoute=${tokenAbility != null}")
    }

    test("compare independently initialized alternatives and replay each sampled path") {
        if (System.getenv("MODEL_C_SLOT_STUDY") != "1") return@test
        for ((base, size) in listOf(290000L to 4, 291000L to 12, 292000L to 12)) {
            val candidates = if (base == 292000L) alternatives.reversed() else alternatives
            for (candidate in candidates) {
                val request = slotPopulation(candidate)
                val services = EngineServices(CardRegistry().apply { register(gameplayDefinitions(catalog, request)) })
                for (seed in base until base + size) {
                    var firstHand: Int? = null
                    var firstOffer: Int? = null
                    val tapped = mutableSetOf<EntityId>()
                    val native = NativeGameplay(services, request, externalPriority = { start, state, offers ->
                        if (firstOffer == null && state.priorityPlayerId == start.players.first() &&
                            offers.any { (it.action as? CastSpell)?.cardId?.let(state::cardName) == candidate })
                            firstOffer = state.turnNumber
                        null
                    }, expandedCompletions = true)
                    val start = native.start(seed)
                    val actor = start.players.first()
                    fun viewHand(state: GameState) {
                        if (firstHand == null && state.getZone(actor, Zone.HAND).any { state.cardName(it) == candidate })
                            firstHand = state.turnNumber
                    }
                    viewHand(start.state)
                    val metrics = GameplayMetrics()
                    val path = native.advance(native.checkpoint(start, seed + 10000, metrics, retain = true),
                        request.turns, Long.MAX_VALUE, metrics, observeTransaction = { step, _, state ->
                            viewHand(state)
                            for (created in step.events.createdFor(actor)) {
                                if (state.getEntity(created.entityId)?.has<TappedComponent>() == true) tapped += created.entityId
                            }
                        })
                    native.trace(start, path, (seed - base).toInt(), seed, seed + 10000).replayed shouldBe true
                    println("SLOT_GAME " + Json.encodeToString(slotEvidence(candidate, seed, start, path, firstHand, firstOffer, tapped)))
                }
            }
        }
    }
})
