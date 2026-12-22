package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.components.player.ManaPoolComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private enum class Context { AVAILABLE, OUTLET, MANA, COMPETING, MAIN_CAST, TIGHT_MAIN, FUNDED_MAIN, PRESSURE }

@Serializable
private data class ContextGame(
    val dose: TokenDose, val slot: SlotRun, val opportunities: Map<Context, Int>,
    val resourcesByContext: Map<Context, List<EntityId>>, val scionPaidCasts: List<String>,
    val releasedAt: Int?, val pressureCastAt: Int?, val pressureTarget: EntityId?, val pressureDamage: Int,
    val pressureKilled: Boolean, val targetSacrificedBeforeContact: Boolean,
    val deferredPayments: Int, val scanNs: Long, val opportunityNs: Long, val enumerationNs: Long, val replayNs: Long
)

private data class SubstitutionRoot(val context: Context, val token: EntityId, val game: GameplayCheckpoint)
private val trackedContexts = listOf(Context.PRESSURE, Context.TIGHT_MAIN, Context.FUNDED_MAIN, Context.OUTLET)

internal fun substitutionGameplay(services: EngineServices, request: GameplayRequest, dose: TokenDose, tokenName: String) =
    NativeGameplay(services, request, experimentalStart = ::stageTokenPressure,
        externalPriority = { start, state, offers -> dose.choose(start, state, offers, tokenName) },
        experimentalBoundary = { start, state -> dose.release(start, state, tokenName) },
        expandedCompletions = true, deferFailedAutoPay = true)

class ContextualCardSubstitutionTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("matched substitution histories and bounded local decision coverage") {
        val mode = System.getenv("MODEL_C_SUBSTITUTION")
        if (mode !in listOf("pilot", "1")) return@test
        val seeds = if (mode == "pilot") 300000L..300001L else 402000L..402011L
        for ((candidate, tokenName) in listOf("Carrier Thrall" to "Eldrazi Scion Token",
            "Doomed Dissenter" to "Zombie Token")) {
            val request = tokenPressurePopulation(candidate)
            val services = nativeResearchServices(gameplayDefinitions(catalog, request))
            val passivePrefixes = mutableMapOf<Long, List<StepRecord>>()
            for (dose in listOf(TokenDose.PASSIVE, TokenDose.ONE)) {
                val runner = substitutionGameplay(services, request, dose, tokenName)
                val selected = linkedMapOf<Long, List<SubstitutionRoot>>()
                for (seed in seeds) {
                    val policy = seed + 10_000
                    val scanStarted = System.nanoTime()
                    val start = runner.start(seed)
                    val actor = start.players.first()
                    val pressureSpell = dose.parked(start)
                    val cursor = runner.checkpoint(start, policy, GameplayMetrics(), retain = true, branchable = true)
                    val metrics = GameplayMetrics()
                    val opportunities = linkedMapOf<Context, Int>()
                    val resourceIds = linkedMapOf<Context, MutableSet<EntityId>>()
                    val roots = linkedMapOf<Context, SubstitutionRoot>()
                    val scions = mutableSetOf<EntityId>()
                    val spent = mutableListOf<String>()
                    var pressureCastAt: Int? = null
                    var pressureTarget: EntityId? = null
                    var pressureDamage = 0
                    var pressureKilled = false
                    var spentBeforeContact = false
                    var pressureClosed = false
                    var opportunityNs = 0L
                    var releaseAt: Int? = null
                    val path = runner.advance(cursor, request.turns, Long.MAX_VALUE, metrics,
                        observeOffers = { state, offers ->
                            if (state.priorityPlayerId == actor) {
                                val mark = System.nanoTime()
                                val tokens = state.controlledBattlefield(actor).filter { state.cardName(it) == tokenName }
                                if (tokens.isNotEmpty()) {
                                    val ownMain = state.activePlayerId == actor && state.stack.isEmpty() &&
                                        state.step in listOf(Step.PRECOMBAT_MAIN, Step.POSTCOMBAT_MAIN)
                                    val cast = ownMain && plainCasts(state, offers).isNotEmpty()
                                    val landMana = offers.mapNotNull { offer ->
                                        val action = offer.action as? ActivateAbility
                                        action?.sourceId?.let(state::cardName)?.takeIf {
                                            offer.isManaAbility && it in listOf("Swamp", "Mountain")
                                        }
                                    }
                                    val pool = state.getEntity(actor)?.get<ManaPoolComponent>()
                                    val tight = ownMain && landMana.size == 1 && pool?.total == 0 &&
                                        state.getHand(actor).any {
                                            when (state.cardName(it)) {
                                                candidate, "Zulaport Cutthroat" -> landMana.single() == "Swamp"
                                                "Goblin Bombardment" -> landMana.single() == "Mountain"
                                                else -> false
                                            }
                                        }
                                    val here = linkedMapOf<Context, MutableSet<EntityId>>()
                                    for (token in tokens) {
                                        val mana = resourceMana(offers, token) != null
                                        val outlet = bombardmentChoices(state, offers, token).isNotEmpty()
                                        val pressured = token == pressureTarget && pressureSpell != null && pressureSpell in state.stack
                                        fun mark(context: Context) { here.getOrPut(context) { linkedSetOf() }.add(token) }
                                        mark(Context.AVAILABLE)
                                        if (mana) mark(Context.MANA)
                                        if (outlet) mark(Context.OUTLET)
                                        if (mana && outlet) mark(Context.COMPETING)
                                        if (cast && mana) mark(Context.MAIN_CAST)
                                        if (cast && landMana.size >= 2) mark(Context.FUNDED_MAIN)
                                        if (tight && (mana || tokenName == "Zombie Token")) mark(Context.TIGHT_MAIN)
                                        if (pressured) mark(Context.PRESSURE)
                                    }
                                    for ((context, resources) in here) {
                                        opportunities.count(context)
                                        resourceIds.getOrPut(context) { linkedSetOf() }.addAll(resources)
                                        if (mode == "1" && context in trackedContexts && context !in roots &&
                                            cursor.submissions + 12 < request.actions) {
                                            roots[context] = SubstitutionRoot(context, resources.first(),
                                                cursor.capturePriority(state, seed, previousHorizon = 0))
                                        }
                                    }
                                }
                                opportunityNs += System.nanoTime() - mark
                            }
                        },
                        observeTransaction = { row, _, state ->
                            if (row.outcome !is Outcome.Rejected && releaseAt == null && dose.canRelease(start, state, tokenName)) {
                                releaseAt = cursor.submissions
                            }
                            val cast = row.submission as? CastSpell
                            if (cast != null && cast.cardId == pressureSpell && row.outcome !is Outcome.Rejected) {
                                pressureCastAt = cursor.submissions
                                pressureTarget = (cast.targets.single() as ChosenTarget.Permanent).entityId
                            }
                            val moves = row.events.filterIsInstance<ZoneChangeEvent>()
                            moves.filter { it.toZone == Zone.BATTLEFIELD && it.entityName == "Eldrazi Scion Token" &&
                                it.ownerId == actor }.forEach { scions += it.entityId }
                            for (event in row.events.filterIsInstance<SpellCastEvent>()) {
                                val sources = event.spentManaSourceIds.filter { it in scions }
                                if (sources.isNotEmpty()) spent += "${cursor.submissions} ${event.spellEntityId} ${event.cardName} $sources"
                            }
                            if (pressureTarget != null && !pressureClosed) {
                                val hit = row.events.filterIsInstance<DamageDealtEvent>()
                                    .filter { it.sourceId == pressureSpell && it.targetId == pressureTarget }.sumOf { it.amount }
                                pressureDamage += hit
                                val death = moves.firstOrNull { it.entityId == pressureTarget && it.isBattlefieldDeparture &&
                                    it.toZone == Zone.GRAVEYARD }
                                if (hit > 0 && death != null) pressureKilled = true
                                if (pressureDamage == 0 && death?.wasSacrificed == true) spentBeforeContact = true
                                pressureClosed = row.events.any {
                                    when (it) {
                                        is ResolvedEvent -> it.entityId == pressureSpell
                                        is SpellFizzledEvent -> it.spellEntityId == pressureSpell
                                        is SpellCounteredEvent -> it.spellEntityId == pressureSpell
                                        else -> false
                                    }
                                }
                            }
                        })
                    val scanNs = System.nanoTime() - scanStarted
                    if (dose == TokenDose.PASSIVE) passivePrefixes[seed] = path.steps
                    else {
                        val passive = passivePrefixes.getValue(seed)
                        val prefix = releaseAt ?: path.steps.size
                        path.steps.take(prefix) shouldBe passive.take(prefix)
                        if (releaseAt == null) path.steps shouldBe passive
                    }
                    val replayStarted = System.nanoTime()
                    runner.trace(start, path, (seed - seeds.first).toInt(), seed, policy).replayed shouldBe true
                    val replayNs = System.nanoTime() - replayStarted
                    val slot = slotEvidence(candidate, seed, start, path, null, null, emptySet())
                    println("SUB_GAME " + Json.encodeToString(ContextGame(dose, slot, opportunities,
                        resourceIds.mapValues { it.value.toList() }, spent, releaseAt, pressureCastAt, pressureTarget, pressureDamage,
                        pressureKilled, spentBeforeContact, metrics.deferredAutoPay, scanNs, opportunityNs,
                        metrics.enumerationNs, replayNs)))
                    selected[seed] = roots.values.toList()
                }
                val usedSeeds = mutableSetOf<Long>()
                for (context in trackedContexts) {
                    val selection = selected.entries.firstNotNullOfOrNull { (seed, roots) ->
                        if (seed in usedSeeds) null else roots.firstOrNull { it.context == context }?.let { seed to it }
                    } ?: continue
                    val (seed, root) = selection
                    usedSeeds += seed
                    compareSubstitutionDecisions(candidate, dose, seed, context.name, root.game, root.token, runner, request)
                }
            }
        }
    }
})
