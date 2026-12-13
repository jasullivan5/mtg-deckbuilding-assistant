package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.identity.CommanderComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Format
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.research.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random

@Serializable
internal data class CommanderPopulations(
    val commanders: List<String>, val basicLands: List<Map<String, Int>>, val singletons: List<List<String>>
) {
    val decks get() = basicLands.zip(singletons).map { (basics, spells) ->
        basics.flatMap { (name, count) -> List(count) { name } } + spells
    }
}

class CommanderGameplayTest : FunSpec({
    val catalog by lazy { Catalog() }
    val fixture by lazy {
        val path = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/commander-populations.json")
        Json.decodeFromString<CommanderPopulations>(Files.readString(path))
    }
    val pod by lazy { GameplayRequest(fixture.decks + fixture.decks, turns = 16, actions = 1600,
        variant = GameplayVariant.EXTENDED, commanders = fixture.commanders + fixture.commanders) }
    val native by lazy {
        val registry = CardRegistry().apply { register(gameplayDefinitions(catalog, pod)) }
        NativeGameplay(EngineServices(registry), pod)
    }

    test("Commander workloads enforce effective legality, identity and singleton") {
        gameplayDefinitions(catalog, pod).isNotEmpty() shouldBe true
        fun substitute(name: String) = pod.copy(decks = listOf(pod.decks.first().drop(1) + name) + pod.decks.drop(1))
        shouldThrow<IllegalArgumentException> { gameplayDefinitions(catalog, substitute("Swamp")) }
        shouldThrow<IllegalArgumentException> { gameplayDefinitions(catalog, substitute("Shock")) }
        shouldThrow<IllegalArgumentException> { gameplayDefinitions(catalog, substitute(pod.commanders.first())) }
    }

    test("seeded four-seat Commander opens with native command zones and the unchanged policy replays") {
        val start = native.start(181000)
        start.state.format shouldBe Format.Commander()
        start.players.size shouldBe 4
        for ((index, seat) in start.players.withIndex()) {
            start.state.life(seat) shouldBe 40
            start.state.getHand(seat).size shouldBe 7
            start.state.getZone(seat, Zone.LIBRARY).size shouldBe 92
            val command = start.state.getZone(seat, Zone.COMMAND).single()
            start.state.cardName(command) shouldBe pod.commanders[index]
            start.state.getEntity(command)?.get<CommanderComponent>()?.ownerId shouldBe seat
        }
        val cursor = native.checkpoint(start, 191000, GameplayMetrics(), true, branchable = true)
        native.advance(cursor, 4, Long.MAX_VALUE, GameplayMetrics()).stop shouldBe "TURN_LIMIT"
        val fork = native.advance(cursor.fork(), pod.turns, Long.MAX_VALUE, GameplayMetrics())
        val continuous = native.explore(start, 191000, Long.MAX_VALUE, GameplayMetrics(), true)
        fork.steps shouldBe continuous.steps
        stateDigest(fork.state) shouldBe stateDigest(continuous.state)
        native.trace(start, fork, 0, 181000, 191000, cursor.submissions).replayed shouldBe true
        val active = fork.steps.flatMap { it.events }.filterIsInstance<TurnChangedEvent>().map { it.activePlayerId }
        active.toSet() shouldBe start.players.toSet()
    }

    test("native pod kills a commander, offers its owner the zone choice, and charges tax on the recast") {
        val start = native.start(181000)
        val (owner, opponent) = start.players
        var state = start.state.copy(activePlayerId = owner, priorityPlayerId = owner,
            phase = Step.PRECOMBAT_MAIN.phase, step = Step.PRECOMBAT_MAIN)
        val commander = state.getZone(owner, Zone.COMMAND).single()
        fun place(player: EntityId, name: String, destination: Zone, count: Int = 1): List<EntityId> {
            val cards = (state.getHand(player) + state.getZone(player, Zone.LIBRARY)).filter { state.cardName(it) == name }.take(count)
            cards.size shouldBe count
            for (card in cards) {
                val from = checkNotNull(state.logicalZone(card))
                val to = ZoneKey(player, destination)
                if (from != to) state = state.moveToZone(card, from, to)
            }
            return cards
        }
        place(owner, "Mountain", Zone.BATTLEFIELD, 6)
        place(opponent, "Mountain", Zone.BATTLEFIELD)
        val bolt = place(opponent, "Lightning Bolt", Zone.HAND).single()
        // Two offers that stopped in the pilot, completed independently from the tax control.
        val base = state
        val tower = place(opponent, "Command Tower", Zone.BATTLEFIELD).single()
        val creature = place(opponent, "Doomed Dissenter", Zone.BATTLEFIELD).single()
        val rites = place(opponent, "Village Rites", Zone.HAND).single()
        state = state.copy(activePlayerId = opponent, priorityPlayerId = opponent)
        val offers = native.rootOffers(start.copy(state = state)).filter { it.affordable }
        val mana = offers.single { (it.action as? ActivateAbility)?.sourceId == tower }
        val tap = NativeSampling.action(state, mana, Random(1)).action as ActivateAbility
        (tap.manaColorChoice in setOf(Color.BLACK, Color.RED)) shouldBe true
        native.execute(state, tap).error shouldBe null
        val sacrifice = offers.single { (it.action as? CastSpell)?.cardId == rites }
        val payment = NativeSampling.action(state, sacrifice, Random(2)).action as CastSpell
        payment.additionalCostPayment?.sacrificedPermanents shouldBe listOf(creature)
        native.execute(state, payment).error shouldBe null
        state = base
        val sledder = place(owner, "Goblin Sledder", Zone.BATTLEFIELD).single()
        val preset = native.rootOffers(start.copy(state = state)).single { (it.action as? ActivateAbility)?.sourceId == sledder }
        preset.requiresTargets shouldBe false
        val pump = NativeSampling.action(state, preset, Random(3)).action as ActivateAbility
        pump.targets shouldBe listOf(ChosenTarget.Permanent(sledder))
        pump.costPayment?.sacrificedPermanents shouldBe listOf(sledder)
        native.execute(state, pump).error shouldBe null
        state = base
        val events = mutableListOf<GameEvent>()
        fun execute(action: GameAction) {
            val result = native.execute(state, action)
            result.error shouldBe null
            events += result.events
            state = result.state
        }
        fun until(condition: () -> Boolean) {
            repeat(240) {
                if (condition()) return
                when (val prompt = state.pendingDecision) {
                    null -> execute(PassPriority(checkNotNull(state.priorityPlayerId)))
                    is YesNoDecision -> {
                        prompt.playerId shouldBe owner
                        execute(SubmitDecision(owner, YesNoResponse(prompt.id, true)))
                    }
                    else -> execute(checkNotNull(NativeSampling.decision(prompt, Random(0)).action) {
                        "Unsupported prompt in prepared tax control: $prompt"
                    })
                }
            }
            error("Native priority did not reach the control boundary")
        }
        fun castCommander() {
            val offer = native.rootOffers(start.copy(state = state)).single {
                it.affordable && (it.action as? CastSpell)?.cardId == commander
            }
            execute(offer.action)
            until { state.stack.isEmpty() && state.pendingDecision == null }
            (commander in state.getBattlefield()) shouldBe true
        }
        castCommander()
        until { state.priorityPlayerId == opponent }
        execute(CastSpell(opponent, bolt, targets = listOf(ChosenTarget.Permanent(commander))))
        until { commander in state.getZone(owner, Zone.COMMAND) }
        val turn = state.turnNumber
        until { state.turnNumber > turn && state.step == Step.PRECOMBAT_MAIN &&
            state.activePlayerId == owner && state.priorityPlayerId == owner }
        castCommander()
        val casts = events.filterIsInstance<SpellCastEvent>().filter { it.spellEntityId == commander }
        casts.map { it.castFromZone } shouldBe listOf(Zone.COMMAND, Zone.COMMAND)
        casts.map { it.totalManaSpent } shouldBe listOf(4, 6)
        state.getEntity(commander)?.get<CommanderComponent>()?.castsFromCommandZone shouldBe 2
        val transfers = events.filterIsInstance<ZoneChangeEvent>().filter { it.entityId == commander }
            .map { "${it.fromZone}->${it.toZone}" }
        transfers shouldBe listOf("COMMAND->STACK", "STACK->BATTLEFIELD", "BATTLEFIELD->GRAVEYARD",
            "GRAVEYARD->COMMAND", "COMMAND->STACK", "STACK->BATTLEFIELD")
        println("MODEL_C_COMMAND_TAX id=${commander.value} mana=${casts.map { it.totalManaSpent }} zones=$transfers")
    }
})
