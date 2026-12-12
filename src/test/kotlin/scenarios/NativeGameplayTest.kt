package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.research.*
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class NativeGameplayTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun request(burn: String, prepared: Boolean = true, actions: Int = 360, turns: Int = 1): GameplayRequest {
        val seat = listOf(burn, "Evolving Wilds", "Mogg Fanatic") + List(9) { "Mountain" }
        return GameplayRequest(listOf(seat, List(12) { "Mountain" }), actions = actions, turns = turns, prepared = prepared)
    }
    fun runner(request: GameplayRequest): NativeGameplay {
        val registry = CardRegistry().apply { register(request.decks.flatten().distinct().map { catalog.registry.requireCard(it) }) }
        return NativeGameplay(EngineServices(registry), request)
    }

    fun deckFixture(name: String): GameplayRequest {
        val path = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/$name.json")
        return Json.decodeFromString(Files.readString(path))
    }

    test("native control branches isolate objects, emitted events and randomness") {
        for ((burn, expectedLife) in listOf("Shock" to 1, "Lightning Bolt" to 0)) {
            val runner = runner(request(burn))
            val start = runner.start(617)
            val before = stateDigest(start.state)
            val initial = enumerateControl(runner, start)
            initial.all { it.error == null } shouldBe true
            initial.any { it.action is PassPriority } shouldBe true
            initial.any { branch ->
                branch.action is CastSpell && branch.life.last() == expectedLife &&
                    branch.events.any { it is DamageDealtEvent && it.targetId == start.players.last() }
            } shouldBe true
            val search = initial.filter { it.response is SubmitDecision }
            search.size shouldBe 9
            search.any { it.rng != start.state.rng.state } shouldBe true
            search.map { it.finalStateSha256 }.distinct().size shouldBe search.size
            stateDigest(start.state) shouldBe before
            enumerateControl(runner, start) shouldBe initial
        }
    }

    test("independently initialized runs agree and recorded native submissions replay") {
        val runner = runner(request("Shock", prepared = false, turns = 3))
        fun trial(): Pair<Start, Trajectory> {
            val start = runner.start(10_000)
            return start to runner.explore(start, 20_000, Long.MAX_VALUE, GameplayMetrics(), true)
        }
        val (first, expected) = trial()
        val (second, actual) = trial()
        stateDigest(second.state) shouldBe stateDigest(first.state)
        actual.steps shouldBe expected.steps
        actual.stop shouldBe "TURN_LIMIT"
        runner.trace(second, actual, 0, 10_000, 20_000).replayed shouldBe true
        actual.steps.any { it.events.isNotEmpty() } shouldBe true
    }

    test("action and elapsed limits stop at transaction boundaries") {
        val runner = runner(request("Shock", actions = 1))
        val start = runner.start(617)
        val actions = runner.explore(start, 809, Long.MAX_VALUE, GameplayMetrics(), true)
        actions.stop shouldBe "ACTION_LIMIT"
        actions.steps.size shouldBe 1
        val time = runner.explore(start, 809, 0, GameplayMetrics(), true)
        time.stop shouldBe "TIME_LIMIT"
        time.steps.size shouldBe 0
        time.state shouldBe start.state
    }

    test("faster native offers preserve choices, responses, priority and random streams") {
        for ((baseline, efficient) in listOf(
            GameplayVariant.REFERENCE to GameplayVariant.EFFICIENCY,
            GameplayVariant.COVERAGE to GameplayVariant.COMBINED
        )) {
            val fixture = deckFixture("shock")
            val reference = runner(fixture.copy(variant = baseline))
            val fast = runner(fixture.copy(variant = efficient, auditOffers = true))
            val metrics = GameplayMetrics()
            for (sample in 0..3) {
                val engineSeed = fixture.engineSeed + sample
                val policySeed = fixture.policySeed + sample
                val root = reference.start(engineSeed)
                val fastRoot = fast.start(engineSeed)
                stateDigest(root.state) shouldBe stateDigest(fastRoot.state)
                val expected = reference.explore(root, policySeed, Long.MAX_VALUE, GameplayMetrics(), true)
                val actual = fast.explore(fastRoot, policySeed, Long.MAX_VALUE, metrics, true)
                actual.steps shouldBe expected.steps
                actual.stop shouldBe expected.stop
                actual.policyMarker shouldBe expected.policyMarker
                actual.state.rng shouldBe expected.state.rng
                stateDigest(actual.state) shouldBe stateDigest(expected.state)
                var referenceState = root.state
                var fastState = fastRoot.state
                for (step in actual.steps) {
                    val action = step.submission ?: break
                    referenceState = reference.execute(referenceState, action).state
                    fastState = fast.execute(fastState, action).state
                    fastState shouldBe referenceState
                }
            }
            (metrics.auditedStackWindows > 0) shouldBe true
            (metrics.nativeAutoPassWithAlternatives > 0) shouldBe true
        }
    }

    test("native trample prompt admits every full legal split including overassignment") {
        val fixture = deckFixture("shock")
        val baseline = runner(fixture)
        val start = baseline.start(fixture.engineSeed)
        val reference = baseline.explore(start, fixture.policySeed, Long.MAX_VALUE, GameplayMetrics(), true)
        reference.stop shouldBe "UNSUPPORTED_DECISION"
        val root = reference.state
        val decision = root.pendingDecision as CombatResolutionDecision
        val drain = decision.edges.single { it.isTrampleDrain }
        val blocker = decision.edges.single { it.sourceId == drain.sourceId && it.id != drain.id }
        val branches = baseline.combatChoices(root, decision)
        branches.map { (it.response as CombatResolutionResponse).edges.single { it.edgeId == drain.id }.amount } shouldBe
            listOf(0, 1, 2)
        val original = stateDigest(root)
        for ((overflow, action) in branches.withIndex()) {
            val result = baseline.execute(root, action)
            result.error shouldBe null
            result.state.life(drain.targetId) shouldBe root.life(drain.targetId) - overflow
            result.events.filterIsInstance<DamageDealtEvent>().single { it.targetId == blocker.targetId }.amount shouldBe 3 - overflow
            stateDigest(root) shouldBe original
        }
        val illegal = SubmitDecision(decision.playerId, CombatResolutionResponse(decision.id,
            listOf(DamageEdgeAmount(blocker.id, 0), DamageEdgeAmount(drain.id, 3))))
        (baseline.execute(root, illegal).outcome is Outcome.Rejected) shouldBe true
        combatProposals(decision.copy(firstStrike = true)) { true }.isEmpty() shouldBe true
        combatProposals(decision.copy(coChooserId = drain.targetId)) { true }.isEmpty() shouldBe true
        val sampled = (0..30).map { branches.pick(Random(it)) }.toSet()
        sampled shouldBe branches.toSet()

        val coverage = runner(fixture.copy(variant = GameplayVariant.COVERAGE))
        val actual = coverage.explore(start, fixture.policySeed, Long.MAX_VALUE, GameplayMetrics(), true)
        actual.steps.take(reference.steps.size - 1) shouldBe reference.steps.dropLast(1)
        (actual.steps[reference.steps.lastIndex].submission in branches) shouldBe true
        actual.stop shouldBe "TURN_LIMIT"
        coverage.trace(start, actual, 0, fixture.engineSeed, fixture.policySeed).replayed shouldBe true
    }
})
