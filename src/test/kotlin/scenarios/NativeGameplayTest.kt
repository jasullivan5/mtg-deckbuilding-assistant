package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.research.*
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
})
