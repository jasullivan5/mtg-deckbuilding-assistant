package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.player.ManaPoolComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path

@Serializable
internal data class JudithDeclaration(val card: String, val path: String, val kind: String, val verdict: Verdict,
    val prerequisites: List<String>)

private data class JudithCapabilities(val outlets: Set<String>, val sacrificeSpells: Set<String>,
    val responders: Set<String>, val selfSacrifices: Set<String>, val inputs: Set<String>, val tokenMatches: Set<String>)

internal fun declarations(card: CardDefinition): List<JudithDeclaration> {
    val walk = PathwayExtractor(inspectCardEntries = true).extract(listOf(card))
    val payments = deathProducers(card, walk).mapNotNull { producer ->
        val fact = producer.payment
        val route = when {
            producer.action.activatedIndex() != null && fact.costOrEffect == "ACTIVATION_COST" &&
                producer.ability().activateFromZone == Zone.BATTLEFIELD ->
                when {
                    producer.ability().isManaAbility -> "mana sacrifice"
                    fact.cardEntry?.sourceCreatureAtArrival != null -> "source-only sacrifice"
                    else -> "outlet"
                }
            fact.costOrEffect == "CASTING_COST" -> "sacrifice spell"
            else -> return@mapNotNull null
        }
        val verdict = if (route == "source-only sacrifice" && fact.cardEntry?.sourceCreatureAtArrival == Verdict.NO_MATCH)
            Verdict.NO_MATCH else fact.compatible(FactConstraints(creature = true, from = Zone.BATTLEFIELD,
            to = Zone.GRAVEYARD, sourceController = Controller.YOU))
        JudithDeclaration(card.name, fact.path, route, verdict, fact.prerequisites + fact.unresolved)
    }
    val responders = deathResponders(card, walk).map {
        JudithDeclaration(card.name, it.action.path, "death response", it.boundedEvent(), it.action.prerequisites)
    }
    return payments + responders + walk.unsupported.map {
        JudithDeclaration(card.name, it.path, "unsupported", Verdict.UNKNOWN, listOf(it.reason, it.nativeType))
    }
}

internal data class JudithPayment(val action: GameAction, val payer: EntityId)

internal fun judithPayments(state: GameState, offers: List<LegalAction>, focal: EntityId): List<JudithPayment> = buildList {
    for (offer in offers) {
        val action = offer.action
        if (action !is ActivateAbility && action !is CastSpell || !offer.affordable || offer.isManaAbility ||
            offer.targetRequirements != null || offer.modalEnumeration != null || offer.hasXCost) continue
        val cost = offer.additionalCostInfo ?: continue
        if (cost.sacrificeCount != 1 || cost.alsoRequired.isNotEmpty() || cost.countIsX ||
            cost.costAfterSacrifice.isNotEmpty() || cost.sacrificeMinPowerIsX ||
            cost.costType !in setOf("SacrificePermanent", "SacrificeSelf")) continue
        val targets = NativeSampling.targets(state, offer, graveyardTargets = true) ?: continue
        val preferred = targets.firstOrNull { it.singleOrNull() is ChosenTarget.Player &&
            (it.single() as ChosenTarget.Player).playerId != focal } ?: targets.first()
        for (payer in cost.validSacrificeTargets) {
            if (!state.projectedState.isCreature(payer) || state.projectedState.getController(payer) != focal) continue
            fun payment(existing: AdditionalCostPayment?) = (existing ?: AdditionalCostPayment())
                .copy(sacrificedPermanents = listOf(payer))
            val completed = when (action) {
                is ActivateAbility -> action.copy(targets = preferred, costPayment =
                    if (cost.costType == "SacrificeSelf") action.costPayment else payment(action.costPayment))
                is CastSpell -> action.copy(targets = preferred, additionalCostPayment = payment(action.additionalCostPayment))
            }
            add(JudithPayment(completed, payer))
        }
    }
}

@Serializable
private data class JudithGameEvidence(val deck: String, val condition: EvaluationPressure, val seed: Long, val policy: Long,
    val attempts: Int, val accepted: Int, val deferrals: Int, val stop: String, val failure: String?, val turn: Int,
    val life: List<Int>, val digest: String, val losses: List<String>, val windows: Map<String, Int>,
    val sacrifices: Int, val deaths: Int, val manaSpent: Int, val sacrificeMana: Int, val combat: CombatObservation,
    val candidateCasts: Int, val candidateActivations: Int,
    val objectives: Map<EvaluationObjective, ObjectiveObservation>, val elapsedNs: Long, val offerNs: Long, val replayNs: Long)

private data class JudithStudyRoot(val kind: String, val checkpoint: GameplayCheckpoint, val option: GameAction)

private fun capabilityWindows(state: GameState, offers: List<LegalAction>, focal: EntityId,
    capability: JudithCapabilities, payments: List<JudithPayment>): List<String> = buildList {
    val boardIds = state.controlledBattlefield(focal)
    val board = boardIds.map(state::cardName)
    val visible = (state.getHand(focal) + state.getZone(focal, Zone.COMMAND)).map(state::cardName)
    val spells = offers.mapNotNull { (it.action as? CastSpell)?.cardId?.let(state::cardName) }
    val bodies = boardIds.count(state.projectedState::isCreature)
    val outlet = board.any { it in capability.outlets }
    val visibleOutlet = visible.any { it in capability.outlets }
    val castOutlet = spells.any { it in capability.outlets }
    val spellPayment = payments.any { it.action is CastSpell }
    val activationPayment = payments.any { it.action is ActivateAbility }
    val responder = board.any { it in capability.responders }
    add("FOCAL")
    if (bodies > 0) add("CREATURE_ESTABLISHED")
    if (visible.any { it in capability.inputs }) add("INPUT_VISIBLE")
    if (spells.any { it in capability.inputs }) add("INPUT_OFFER")
    if (visibleOutlet) add("OUTLET_VISIBLE")
    if (visible.any { it in capability.sacrificeSpells }) add("SACRIFICE_SPELL_VISIBLE")
    if (castOutlet) add("OUTLET_CAST_OFFER")
    if (outlet) add("OUTLET_ESTABLISHED")
    if (board.any { it in capability.selfSacrifices }) add("SELF_SACRIFICE_ESTABLISHED")
    if (visible.any { it in capability.responders }) add("RESPONDER_VISIBLE")
    if (spells.any { it in capability.responders }) add("RESPONDER_CAST_OFFER")
    if (responder) add("RESPONDER_ESTABLISHED")
    if ((state.getEntity(focal)?.get<ManaPoolComponent>()?.total ?: 0) > 0 ||
        offers.any { it.isManaAbility }) add("MANA_ROUTE")
    if (offers.any { it.action is PlayLand }) add("LAND_OFFER")
    if (activationPayment) add("ACTIVATION_PAIR")
    if (spellPayment) add("SPELL_PAIR")
    if (payments.isNotEmpty() && responder) add("PAIR_WITH_RESPONDER")
    if (outlet && bodies == 0) add("OUTLET_WITHOUT_BODY")
    if (outlet && bodies > 0 && !activationPayment) add("OUTLET_BODY_WITHOUT_PAIR")
    if (bodies > 0 && !outlet && !visibleOutlet && !castOutlet && payments.isEmpty()) {
        add("BODY_WITHOUT_OUTLET_ACCESS")
        if (state.activePlayerId == focal && state.stack.isEmpty() &&
            state.step in listOf(Step.PRECOMBAT_MAIN, Step.POSTCOMBAT_MAIN)) add("MAIN_BODY_WITHOUT_OUTLET_ACCESS")
    }
    if (bodies > 0 && !outlet && visibleOutlet && !castOutlet && !spellPayment) add("VISIBLE_OUTLET_WITHOUT_CAST")
    if (bodies > 0 && !outlet && spellPayment) add("SPELL_WITHOUT_STANDING_OUTLET")
}

class JudithCapabilityStudyTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("measure complementary capability windows in the established Judith Commander population") {
        val mode = System.getenv("MODEL_C_JUDITH_CAPABILITIES")
        if (mode !in setOf("pilot", "1")) return@test
        val pilot = mode == "pilot"
        val fixtureFile = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/commander-resistance-request.json")
        val fixture = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(fixtureFile))
        val original = fixture.decks.single { it.id == "judith-sacrifice" }
        val modified = original.copy(id = "judith-phyrexian-ghoul",
            library = original.library.map { if (it == "Goblin Piker") "Phyrexian Ghoul" else it })
        val scope = discoveryPopulation(catalog, original.commander)
        val decks = if (pilot) listOf(original) else listOf(original, modified)
        val candidates = listOf("Goblin Piker", "Spawning Pit", "Phyrexian Ghoul").map(catalog.registry::requireCard)
        val firstSeed = if (pilot) 472000L else 473000L
        val size = if (pilot) 4 else 8
        for (card in candidates) {
            val row = checkNotNull(scope.byName[card.name])
            println("JUDITH_CANDIDATE " + labNativeJson.encodeToString(row))
        }
        scope.byName.getValue("Phyrexian Ghoul").deck shouldBe Verdict.MATCH
        declarations(catalog.registry.requireCard("Phyrexian Ghoul")).any {
            it.kind == "outlet" && it.verdict == Verdict.MATCH
        } shouldBe true
        for (deck in decks) {
            val definitions = (listOf(deck.commander) + deck.library).distinct().map(catalog.registry::requireCard)
            val structural = definitions.flatMap(::declarations)
            val matches = fixture.objectives.associateWith { objective ->
                val config = objective.configuration()
                evaluateFocused(catalog, scope, definitions, config.family.id, scopedEvidence = true, configuration = config)
                    .results.filter { it.verdict == Verdict.MATCH }.map { it.card }.toSet()
            }
            fun cards(kind: String) = structural.filter { it.kind == kind && it.verdict == Verdict.MATCH }.map { it.card }.toSet()
            val capability = JudithCapabilities(cards("outlet"), cards("sacrifice spell"), cards("death response"),
                cards("source-only sacrifice"), definitions.filter { it.isCreature }.map { it.name }.toSet(), matches.getValue(EvaluationObjective.CREATURE_TOKENS))
            println("JUDITH_STRUCTURE " + labNativeJson.encodeToString(mapOf(deck.id to structural)))
            for (condition in fixture.conditions) {
                val request = commanderGameplayRequest(deck, condition, 32, 1350)
                val services = nativeResearchServices(gameplayDefinitions(catalog, request))
                val pressure = CommanderPressure(condition, services)
                val native = commanderGameplay(request, services, pressure)
                val selected = mutableSetOf<String>()
                for (seed in firstSeed until firstSeed + size) {
                    val policy = seed + 10_000
                    val started = System.nanoTime()
                    val start = native.start(seed)
                    val metrics = GameplayMetrics()
                    val cursor = native.checkpoint(start, policy, metrics, retain = true, branchable = true)
                    val (focal, opponent) = start.players
                    val attribution = EvaluationAttribution(focal, opponent, matches)
                    val combat = CombatObservationTracker(start, pressure)
                    val roots = linkedMapOf<String, JudithStudyRoot>()
                    val windows = linkedMapOf<String, Int>()
                    var sacrificeMana = 0
                    val path = native.advance(cursor, request.turns, Long.MAX_VALUE, metrics,
                        observeOffers = { state, offers ->
                            combat.offers(state, offers)
                            if (state.priorityPlayerId == focal) {
                                val payments = judithPayments(state, offers, focal)
                                val flags = capabilityWindows(state, offers, focal, capability, payments)
                                flags.forEach(windows::count)
                                if (!pilot && state.turnNumber >= 6 && state.stack.isEmpty() && cursor.submissions + 42 < request.actions) {
                                    fun candidate(kind: String, option: GameAction?) {
                                        if (kind in selected || kind in roots || option == null) return
                                        roots[kind] = JudithStudyRoot(kind, cursor.capturePriority(state, seed, 0), option)
                                    }
                                    val casts = plainCasts(state, offers)
                                    if (deck == original) {
                                        if ("OUTLET_WITHOUT_BODY" in flags) candidate("input first", casts.firstOrNull {
                                            state.cardName(it.cardId) in capability.inputs + capability.tokenMatches
                                        })
                                        if ("CREATURE_ESTABLISHED" in flags && "OUTLET_ESTABLISHED" !in flags &&
                                            payments.isEmpty()) candidate("outlet first", casts.firstOrNull {
                                            state.cardName(it.cardId) in capability.outlets
                                        })
                                        if ("SPELL_WITHOUT_STANDING_OUTLET" in flags) candidate("sacrifice spell substitute",
                                            payments.firstOrNull { it.action is CastSpell }?.action)
                                    } else if ("CREATURE_ESTABLISHED" in flags && payments.isEmpty()) {
                                        candidate("Ghoul first", casts.firstOrNull {
                                            state.cardName(it.cardId) == "Phyrexian Ghoul"
                                        })
                                    }
                                }
                            }
                        },
                        observeTransaction = { row, before, after ->
                            attribution.observe(cursor.submissions, row, before, after)
                            combat.observe(cursor.submissions, row, after)
                            if (row.events.any { it is ZoneChangeEvent && it.wasSacrificed && it.lastKnown?.controllerId == focal }) {
                                val source = (row.submission as? ActivateAbility)?.sourceId
                                sacrificeMana += row.events.filterIsInstance<ManaAddedEvent>()
                                    .filter { it.sourceId == source && it.playerId == focal }.sumOf { it.total }
                            }
                        })
                    val elapsed = System.nanoTime() - started
                    val replayMark = System.nanoTime()
                    native.trace(start, path, 0, seed, policy).replayed shouldBe true
                    val replay = System.nanoTime() - replayMark
                    val events = path.steps.flatMap { it.events }
                    val mana = events.filterIsInstance<ManaSpentEvent>().filter { it.playerId == focal }.sumOf { it.total }
                    val losses = events.filterIsInstance<PlayerLostEvent>().map { "${it.playerId}/${it.reason}" }
                    println("JUDITH_GAME " + labNativeJson.encodeToString(JudithGameEvidence(deck.id, condition.pressure,
                        seed, policy, metrics.submitted, metrics.accepted, metrics.deferredAutoPay, path.stop, path.failure,
                        path.state.turnNumber, start.players.map(path.state::life), stateDigest(path.state), losses, windows,
                        attribution.ownSacrifices, attribution.confirmedCreatureDeaths, mana, sacrificeMana,
                        combat.result(path.state),
                        events.filterIsInstance<SpellCastEvent>().count { it.casterId == focal && it.cardName == "Phyrexian Ghoul" },
                        events.filterIsInstance<AbilityActivatedEvent>().count {
                            it.controllerId == focal && it.sourceName == "Phyrexian Ghoul"
                        }, attribution.result(), elapsed, metrics.enumerationNs, replay)))
                    for ((kind, root) in roots) {
                        selected += kind
                        examineJudithRoot(root.kind, root.checkpoint, root.option, native, request, condition.pressure,
                            seed, policy, matches)
                    }
                }
            }
        }
    }
})
