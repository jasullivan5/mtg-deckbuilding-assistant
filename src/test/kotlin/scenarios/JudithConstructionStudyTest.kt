package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.CastSpell
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import dev.mtg.assistant.resolvePendingActions
import dev.mtg.assistant.scenarioDriver
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

private const val PIKER = "Goblin Piker"
private const val GHOUL = "Phyrexian Ghoul"
private const val BLOODWITCH = "Vengeful Bloodwitch"

private val constructionJson = Json(labNativeJson) { encodeDefaults = false }

@Serializable
private data class ConstructionWindowCounts(val deck: String, val condition: EvaluationPressure, val seed: Long,
    val windows: Map<String, Int>)

private data class ConstructionGame(val deck: String, val condition: EvaluationPressure, val seed: Long)
private data class ConstructionCell(val deck: String, val condition: EvaluationPressure)

class JudithConstructionStudyTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("Bloodwitch executes a controlled creature death response for its own death and another payer") {
        val cards = listOf(BLOODWITCH, PIKER, "Goblin Bombardment", "Forest").map(catalog.registry::requireCard)
        for (payBloodwitch in listOf(false, true)) {
            val driver = scenarioDriver(*cards.toTypedArray())
            val (focal, opponent) = driver.state.turnOrder
            driver.putPermanentOnBattlefield(focal, "Goblin Bombardment")
            val witch = driver.putCreatureOnBattlefield(focal, BLOODWITCH)
            val piker = driver.putCreatureOnBattlefield(focal, PIKER)
            val start = Start(driver.state, emptyList(), listOf(focal, opponent))
            val runner = NativeGameplay(nativeResearchServices(cards), GameplayRequest(List(2) { List(7) { "Forest" } }))
            val payer = if (payBloodwitch) witch else piker
            val quote = sacrificeQuotes(start.state, runner.rootOffers(start), focal).single { it.payer.entityId == payer }
            val payment = quote.completions().single { it.targets == listOf(ChosenTarget.Player(opponent)) }
            driver.submit(payment).error shouldBe null
            driver.resolvePendingActions()
            driver.getLifeTotal(opponent) shouldBe 18
            driver.getLifeTotal(focal) shouldBe 21
            (witch in driver.state.getBattlefield(focal)) shouldBe !payBloodwitch
        }
    }

    test("compare fresh Judith construction samples and matched native continuations") {
        if (System.getenv("MODEL_C_JUDITH_CONSTRUCTION") != "1") return@test
        val fixtureFile = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/commander-resistance-request.json")
        val fixture = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(fixtureFile))
        val baseline = fixture.decks.single { it.id == "judith-sacrifice" }
        baseline.library.count { it == PIKER } shouldBe 1
        fun substitute(id: String, card: String) = baseline.copy(id = id,
            library = baseline.library.map { if (it == PIKER) card else it })
        val decks = listOf(baseline, substitute("judith-phyrexian-ghoul", GHOUL), substitute("judith-vengeful-bloodwitch", BLOODWITCH))
        val slots = decks.map { it.id }.zip(listOf(PIKER, GHOUL, BLOODWITCH)).toMap()
        val population = discoveryPopulation(catalog, baseline.commander)
        val candidate = catalog.registry.requireCard(BLOODWITCH)
        for (name in slots.values) {
            val row = population.byName.getValue(name)
            row.format shouldBe Verdict.MATCH
            row.deck shouldBe Verdict.MATCH
            println("CONSTRUCTION_CANDIDATE " + constructionJson.encodeToString(row))
        }
        val loss = EvaluationObjective.OPPONENT_EXPLICIT_LIFE_LOSS.configuration()
        val finding = evaluateFocused(catalog, population, listOf(candidate), loss.family.id, scopedEvidence = true, configuration = loss)
            .results.first { it.verdict == Verdict.MATCH }
        println("CONSTRUCTION_PAYOFF " + constructionJson.encodeToString(ScopedFinding(finding.card, finding.identifier,
            finding.actionId, finding.abilityPath, finding.verdict, finding.prerequisites)))
        val outlet = catalog.registry.requireCard("Goblin Bombardment")
        val producer = deathProducers(outlet, PathwayExtractor(inspectCardEntries = true).extract(listOf(outlet)))
            .single { it.supportedPayment() == Verdict.MATCH }
        val responder = deathResponders(candidate, PathwayExtractor(inspectCardEntries = true).extract(listOf(candidate))).single()
        for ((subject, token) in listOf(DeathSubject.RESPONDER to DeathToken.NONTOKEN,
            DeathSubject.OTHER to DeathToken.NONTOKEN, DeathSubject.OTHER to DeathToken.TOKEN)) {
            val matched = evaluateDeathInteraction(producer, responder, DeathPairConditions(subject = subject,
                token = token, owner = DeathOwner.PAYER))
            matched.verdict shouldBe Verdict.MATCH
            println("CONSTRUCTION_RELATIONSHIP " + constructionJson.encodeToString(matched))
        }
        val request = fixture.copy(decks = decks, engineSeed = 486000, policySeed = 496000,
            samples = 16, turns = 32, actions = 1350, secondsPerCell = 60, replaysPerCell = 1, sacrificeConversion = true)
        val definitions = decks.associate { deck -> deck.id to
            (listOf(deck.commander) + deck.library).distinct().map(catalog.registry::requireCard) }
        val scopes = definitions.mapValues { SacrificeRelationships(it.value) }
        val responders = definitions.mapValues { (_, cards) -> cards.flatMap(::declarations)
            .filter { it.kind == "death response" && it.verdict == Verdict.MATCH }.map { it.card }.toSet() }
        val counts = linkedMapOf<ConstructionGame, MutableMap<String, Int>>()
        val roots = linkedMapOf<ConstructionCell, OpportunitySite>()
        val started = System.nanoTime()
        val report = evaluateCommanderDecks(catalog, request, "construction-study") { window ->
            val (deck, condition, seed, cursor, state, offers, quotes) = window
            val focal = cursor.start.players.first()
            val slot = slots.getValue(deck.id)
            val scope = scopes.getValue(deck.id)
            val board = state.controlledBattlefield(focal)
            val occupants = board.filter { state.cardName(it) == slot }.toSet()
            val flags = counts.getOrPut(ConstructionGame(deck.id, condition.pressure, seed)) { sortedMapOf() }
            flags.count("FOCAL")
            if (state.getHand(focal).any { state.cardName(it) == slot }) flags.count("SLOT_IN_HAND")
            val slotOffers = offers.filter { it.affordable && (it.action as? CastSpell)?.cardId?.let(state::cardName) == slot }
            if (slotOffers.isNotEmpty()) flags.count("SLOT_CAST_OFFER")
            if (occupants.isNotEmpty()) flags.count("SLOT_ESTABLISHED")
            if (board.any { state.cardName(it) in responders.getValue(deck.id) }) flags.count("RESPONDER_ESTABLISHED")
            if (quotes.any { it.payer.entityId in occupants }) flags.count("SLOT_VERIFIED_PAYER")
            if (quotes.any { it.action.sourceId in occupants }) flags.count("SLOT_VERIFIED_OUTLET")
            val matched = quotes.associateWith { scope.responses(state, focal, it, board) }
            if (matched.values.any { Verdict.MATCH in it.values }) flags.count("VERIFIED_WITH_COMPATIBLE_RESPONSE")
            if (matched.values.any { bindings -> bindings.any { (id, verdict) -> id.entityId in occupants && verdict == Verdict.MATCH } })
                flags.count("VERIFIED_WITH_SLOT_RESPONSE")
            if (matched.values.any { bindings -> bindings.any { (id, v) -> id.entityId in occupants && v == Verdict.MATCH } &&
                    bindings.any { (id, v) -> id.entityId !in occupants && v == Verdict.MATCH } })
                flags.count("VERIFIED_WITH_SLOT_AND_OTHER_RESPONSE")
            val key = ConstructionCell(deck.id, condition.pressure)
            if (roots[key]?.kind != "competing payment" && state.turnNumber in 6..29 && state.stack.isEmpty() &&
                cursor.submissions + 12 < request.actions) {
                val options = quotes.filter { q -> when (slot) {
                    GHOUL -> q.action.sourceId in occupants
                    BLOODWITCH -> q.payer.entityId in occupants &&
                        matched.getValue(q).any { (id, verdict) -> id.entityId in occupants && verdict == Verdict.MATCH }
                    else -> q.payer.entityId in occupants
                } }
                val competing = options.firstOrNull { q -> quotes.any { other ->
                    if (slot == GHOUL) other.payer == q.payer && other.action.sourceId != q.action.sourceId
                    else other.payer != q.payer && other.action.sourceId == q.action.sourceId &&
                        other.action.abilityId == q.action.abilityId
                } }
                val quote = competing ?: options.firstOrNull()
                val previous = roots[key]
                if (quote != null && (competing != null || previous == null || previous.cast != null)) {
                    roots[key] = OpportunitySite(condition, seed,
                        if (competing != null) "competing payment" else "slot payment",
                        cursor.capturePriority(state, seed, 0), quote, deck.id, slot)
                } else if (quote == null && (previous == null || previous.kind == "cast offer")) {
                    val cast = plainCasts(state, slotOffers).firstOrNull()
                    val complement = if (slot == GHOUL) board.any(state.projectedState::isCreature)
                    else board.any { state.cardName(it) in scope.outlets } || quotes.isNotEmpty()
                    if (cast != null && (previous == null || complement)) {
                        roots[key] = OpportunitySite(condition, seed, if (complement) "cast with complement" else "cast offer",
                            cursor.capturePriority(state, seed, 0), null, deck.id, slot, cast, slotIsOutlet = slot == GHOUL)
                    }
                }
            }
        }
        println("CONVERSION_TIME " + (System.nanoTime() - started))
        println("CONVERSION_BROAD " + constructionJson.encodeToString(report))
        for ((game, flags) in counts) println("CONSTRUCTION_WINDOW " + constructionJson.encodeToString(
            ConstructionWindowCounts(game.deck, game.condition, game.seed, flags)))
        for ((cell, site) in roots) {
            val deck = decks.single { it.id == cell.deck }
            val gameplay = commanderGameplayRequest(deck, site.condition, request.turns, request.actions)
            val services = nativeResearchServices(gameplayDefinitions(catalog, gameplay))
            val runner = commanderGameplay(gameplay, services, CommanderPressure(site.condition, services))
            val matches = report.discovery.filter { it.deck == cell.deck }.associate { data ->
                data.objective to data.findings.filter { it.verdict == Verdict.MATCH }.map { it.card }.toSet()
            }
            compareOpportunity(site, runner, gameplay, request.policySeed + site.seed - request.engineSeed,
                scopes.getValue(cell.deck), matches, initialTargetsInNativeOrder = true)
        }
    }
})
