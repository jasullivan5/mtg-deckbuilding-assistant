package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.AlternativeCostType
import com.wingedsheep.engine.core.EngineServices
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.core.OrderedResponse
import com.wingedsheep.engine.core.ReorderLibraryDecision
import com.wingedsheep.engine.core.DecisionContext
import com.wingedsheep.engine.core.CastSpell
import com.wingedsheep.engine.core.SpellCastEvent
import com.wingedsheep.engine.core.SubmitDecision
import com.wingedsheep.engine.core.ZoneChangeEvent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import dev.mtg.assistant.runCli
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random

class CommanderEvaluationTest : FunSpec({
    val catalog by lazy { Catalog() }
    val demo by lazy {
        val path = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/commander-evaluation-request.json")
        Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(path))
    }

    test("one CLI request compares legal Commander decks and retains separately replayed cells") {
        val root = Files.createTempDirectory("commander-evaluation")
        try {
            val input = root.resolve("request.json")
            val output = root.resolve("report.json")
            val request = demo.copy(samples = 1)
            Files.writeString(input, Json.encodeToString(request))
            val args = arrayOf("research", "commander-evaluate", "--request", input.toString(), "--output", output.toString())
            val errors = mutableListOf<String>()
            runCli(args, { catalog }, {}, errors::add) shouldBe 0
            errors shouldBe emptyList()
            val report = labNativeJson.decodeFromString<CommanderEvaluationReport>(Files.readString(output))
            report.request shouldBe request
            report.cells.size shouldBe 6
            report.discovery.size shouldBe request.decks.size * request.objectives.size
            for (cell in report.cells) {
                cell.notStarted shouldBe 0
                cell.stops.values.sum() shouldBe 1
                val game = cell.games.single()
                game.openingHand.size shouldBe 7
                game.engineSeed shouldBe request.engineSeed
                game.policySeed shouldBe request.policySeed
                game.replay?.replayed shouldBe true
                game.objectives.keys shouldBe request.objectives.toSet()
                game.objectives.values.all {
                    it.linkedFromTokenProduction <= it.attributed + it.inferred &&
                        it.attributed + it.inferred + it.sourceOnly <= it.observed
                } shouldBe true
                if (cell.condition.pressure == EvaluationPressure.UNOPPOSED) game.pressure.releasedAt shouldBe null
            }
            for ((_, cells) in report.cells.groupBy { it.deck }) {
                cells.map { it.games.single().replay?.opening }.distinct().size shouldBe 1
            }
            val historical = Path.of(System.getProperty("assistant.projectRoot"),
                "docs/evidence/model-c/commander-evaluation-integrity-receipt.json")
            val original = Json.parseToJsonElement(Files.readString(historical)).jsonObject.getValue("cells").jsonArray
            for (cell in report.cells) {
                val expected = original.map { it.jsonObject }.single {
                    it.getValue("deck").jsonPrimitive.content == cell.deck &&
                        it.getValue("condition").jsonObject.getValue("pressure").jsonPrimitive.content == cell.condition.pressure.name
                }.getValue("games").jsonArray.first().jsonObject
                cell.games.single().replay?.finalStateSha256 shouldBe expected.getValue("replayDigest").jsonPrimitive.content
                cell.games.single().combat shouldBe null
            }
            val reference = report.cells.filter { it.deck == "krenko-reference" }.map { it.games.single() }
            check(reference[1].pressure.commanderDiedOnHit)
            val release = checkNotNull(reference[1].pressure.releasedAt)
            reference[0].replay!!.steps.take(release) shouldBe reference[1].replay!!.steps.take(release)
            check(reference[0].objectives.getValue(EvaluationObjective.CREATURE_TOKENS).inferred > 0)
            runCli(args, { error("Existing output must be refused before loading the catalog") }, {}, errors::add) shouldBe 2

            val invalidOutput = root.resolve("invalid.json")
            val invalid = request.decks.first().let { it.copy(library = it.library.dropLast(1) + "Swamp") }
            Files.writeString(input, Json.encodeToString(request.copy(decks = listOf(invalid))))
            runCli(arrayOf("research", "commander-evaluate", "--request", input.toString(), "--output", invalidOutput.toString()),
                { catalog }, {}, errors::add) shouldBe 2
            check(errors.last().contains("ineligible"))
            Files.exists(invalidOutput) shouldBe false
        } finally {
            Files.list(root).use { files -> files.forEach(Files::deleteIfExists) }
            Files.deleteIfExists(root)
        }
    }

    test("Commander reorder completion samples a long permutation while keeping the original research boundary") {
        val cards = List(70) { EntityId("card$it") }
        val pending = ReorderLibraryDecision("order", EntityId("actor"), "Order these cards", DecisionContext(), cards, emptyMap())
        NativeSampling.decision(pending, Random(1), expanded = true).action shouldBe null
        fun order(seed: Int): List<EntityId> {
            val action = NativeSampling.decision(pending, Random(seed), expanded = true, libraryReorderLimit = 100)
                .action as SubmitDecision
            return (action.response as OrderedResponse).orderedObjects
        }
        order(1).size shouldBe cards.size
        order(1).toSet() shouldBe cards.toSet()
        order(1) shouldBe order(1)
        check(order(1) != order(2))
        NativeSampling.decision(pending.copy(cards = cards + cards.first()), Random(1),
            expanded = true, libraryReorderLimit = 100).action shouldBe null
    }

    test("the sampled long Recruiter reordering and Unearth target execute and replay natively") {
        val request = demo.copy(decks = demo.decks.drop(1), conditions = demo.conditions.take(1), samples = 1,
            engineSeed = 312002, policySeed = 322002)
        val result = evaluateCommanderDecks(catalog, request, "coverage-test")
        val protection = result.cells.first().games.single()
        protection.libraryReorders.first() shouldBe 22
        protection.replay?.replayed shouldBe true
        val sacrifice = result.cells.last().games.single()
        val trace = checkNotNull(sacrifice.replay)
        val cast = trace.steps.first { row -> row.events.any { it is SpellCastEvent && it.cardName == "Unearth" } }
        val target = (cast.submission as CastSpell).targets.single() as ChosenTarget.Card
        target.zone shouldBe Zone.GRAVEYARD
        check(trace.steps.flatMap { it.events }.any {
            it is ZoneChangeEvent && it.entityId == target.cardId &&
                it.fromZone == Zone.GRAVEYARD && it.toZone == Zone.BATTLEFIELD
        })
        check(sacrifice.optionCompletions.isNotEmpty())
    }

    test("Squee self-zone offer can pay the four exiles at the observed rejected checkpoint") {
        val fixture = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/krenko-dependency-request.json")
        val study = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(fixture))
        val condition = study.conditions.first()
        val request = commanderGameplayRequest(study.decks.last(), condition, study.turns, study.actions)
        val services = EngineServices(CardRegistry().apply { register(gameplayDefinitions(catalog, request)) })
        val runner = commanderGameplay(request, services, CommanderPressure(condition, services), nativeManaPayment = true)
        val start = runner.start(771011)
        val metrics = GameplayMetrics()
        val checkpoint = runner.checkpoint(start, 781011, metrics, retain = true)
        val prefix = runner.advance(checkpoint, request.turns, Long.MAX_VALUE, metrics, checkpointAfterSubmissions = 853)
        prefix.stop shouldBe "DECISION_CHECKPOINT"
        val offer = services.legalActionEnumerator.enumerate(prefix.state, start.players.first()).single {
            val cast = it.action as? CastSpell
            it.affordable && cast != null && cast.alternativeCostType == AlternativeCostType.SELF_ZONE &&
                prefix.state.cardName(cast.cardId) == "Squee, Dubious Monarch"
        }
        val action = offer.action as CastSpell
        val cost = checkNotNull(offer.additionalCostInfo)
        cost.costType shouldBe "ExileFromGraveyard"
        cost.exileMinCount shouldBe 4
        cost.exileMaxCount shouldBe 4
        val unattached = runner.advance(checkpoint.fork(), request.turns, Long.MAX_VALUE, GameplayMetrics(),
            firstSubmission = action, checkpointAfterSubmissions = 854)
        unattached.stop shouldBe "REJECTED"
        stateDigest(unattached.state) shouldBe stateDigest(prefix.state)
        val enabled = commanderGameplay(request, services, CommanderPressure(condition, services),
            nativeManaPayment = true, countedSelfZonePayment = true)
        val verified = enabled.advance(checkpoint.fork(), request.turns, Long.MAX_VALUE, GameplayMetrics(),
            checkpointAfterSubmissions = 854)
        val transaction = verified.steps.last()
        val sampled = transaction.submission as CastSpell
        sampled.cardId shouldBe action.cardId
        val ids = checkNotNull(sampled.additionalCostPayment).exiledCards
        ids.size shouldBe 4
        ids.distinct().size shouldBe 4
        check(action.cardId !in ids && ids.all { it in cost.validExileTargets })
        val events = transaction.events
        val cast = events.filterIsInstance<SpellCastEvent>().single()
        cast.castFromZone shouldBe Zone.GRAVEYARD
        check(cast.totalManaSpent in 1..4)
        events.filterIsInstance<ZoneChangeEvent>().filter { it.fromZone == Zone.GRAVEYARD && it.toZone == Zone.EXILE }
            .map { it.entityId }.toSet() shouldBe ids.toSet()
        enabled.trace(start, verified, 0, 771011, 781011).replayed shouldBe true
    }

    test("Judith's historical rejected escape submits an explicit native four-card payment and replays") {
        // Reproduce the frozen pre-template prefix. Restoring Treasure changes this seeded history.
        val condition = demo.conditions.first()
        val request = commanderGameplayRequest(demo.decks.last(), condition, demo.turns, demo.actions)
        val services = EngineServices(CardRegistry().apply { register(gameplayDefinitions(catalog, request)) })
        val pressure = CommanderPressure(condition, services)
        val runner = NativeGameplay(services, request, pressure::stage, pressure::choose, expandedCompletions = true,
            deferFailedAutoPay = true, libraryReorderLimit = 100, graveyardTargets = true,
            optionDecisions = true, countedEscape = true)
        val start = runner.start(312005)
        val path = runner.explore(start, 322005, Long.MAX_VALUE, GameplayMetrics(), retain = true)
        val trace = runner.trace(start, path, 0, 312005, 322005)
        trace.replayed shouldBe true
        val transaction = trace.steps.first {
            (it.submission as? CastSpell)?.additionalCostPayment?.exiledCards?.size == 4
        }
        val cast = transaction.submission as CastSpell
        val ids = checkNotNull(cast.additionalCostPayment).exiledCards
        ids.distinct().size shouldBe 4
        check(cast.cardId !in ids)
        transaction.events.filterIsInstance<ZoneChangeEvent>()
            .filter { it.fromZone == Zone.GRAVEYARD && it.toZone == Zone.EXILE }.map { it.entityId }.toSet() shouldBe ids.toSet()
    }
})
