package dev.mtg.assistant

import com.wingedsheep.engine.core.ActivateAbility
import com.wingedsheep.engine.core.CardsDrawnEvent
import com.wingedsheep.engine.core.CastSpell
import com.wingedsheep.engine.core.LifeChangedEvent
import com.wingedsheep.engine.core.PaymentStrategy
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.dsl.card
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.targets.TargetPlayer
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.discovery.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PlayerEventProductionTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun native(name: String) = checkNotNull(catalog.card(name)) { name }
    fun paths(definition: CardDefinition, kind: PlayerEventKind) =
        PathwayExtractor(inspectPlayerEvents = true).extract(listOf(definition)).playerEventPaths.filter { it.production.kind == kind }
    fun verdict(definition: CardDefinition, kind: PlayerEventKind, minimum: Int = 1) =
        any(paths(definition, kind).map { path -> all(path.decisions(minimum).map { it.verdict }) })
    val draw = PlayerEventKind.DRAW
    val gain = PlayerEventKind.GAIN_LIFE

    test("native spells, activated abilities and triggered outcomes preserve their operation and amount") {
        verdict(native("Divination"), draw, 2) shouldBe Verdict.MATCH
        verdict(native("Divination"), draw, 3) shouldBe Verdict.NO_MATCH
        verdict(native("Mind Spring"), draw, 2) shouldBe Verdict.UNKNOWN
        verdict(native("Faithless Looting"), draw, 2) shouldBe Verdict.MATCH
        verdict(native("Sign in Blood"), draw, 2) shouldBe Verdict.MATCH
        paths(native("Sign in Blood"), gain) shouldBe emptyList()
        verdict(native("Revitalize"), draw) shouldBe Verdict.MATCH
        verdict(native("Revitalize"), gain, 3) shouldBe Verdict.MATCH
        verdict(native("Healing Salve"), gain, 3) shouldBe Verdict.MATCH
        verdict(native("Healing Salve"), gain, 4) shouldBe Verdict.NO_MATCH
        paths(native("Healing Salve"), gain).single().path shouldBe "script.spellEffect.modes[0].effect"
        verdict(native("Elixir of Immortality"), gain, 5) shouldBe Verdict.MATCH
        paths(native("Demonic Tutor"), draw) shouldBe emptyList()
        paths(native("Vampire Nighthawk"), gain) shouldBe emptyList()
        paths(native("Phyrexian Arena"), draw).single().outcome?.kind shouldBe OutcomeKind.DRAW_CARDS
        verdict(native("Phyrexian Arena"), draw) shouldBe Verdict.MATCH
        verdict(native("Zulaport Cutthroat"), gain) shouldBe Verdict.MATCH
        val captured = paths(native("Wall of Hope"), gain).single()
        captured.production.bounds shouldBe AmountBounds(1, null)
        captured.outcome?.quantityEvidence?.checkpoint shouldBe QuantityCheckpoint.CAPTURED_EVENT
        verdict(native("Wall of Hope"), gain, 2) shouldBe Verdict.UNKNOWN
        val old = PathwayExtractor().extract(listOf(native("Phyrexian Arena")))
        old.playerEventPaths shouldBe emptyList()
        old.eventOutcomes.single { it.kind == OutcomeKind.DRAW_CARDS } shouldBe paths(native("Phyrexian Arena"), draw).single().outcome
    }

    test("one player and one instruction must meet the minimum") {
        val definition = card("Bounded draw control") {
            typeLine = "Sorcery"
            manaCost = "{U}"
            spell {
                effect = CompositeEffect(listOf(
                    DrawCardsEffect(4, EffectTarget.PlayerRef(Player.EachOpponent)),
                    DrawCardsEffect(1, EffectTarget.PlayerRef(Player.Each)),
                    GatedEffect(Gate.MayDecide(), DrawCardsEffect(1))))
            }
        }
        verdict(definition, draw) shouldBe Verdict.MATCH
        verdict(definition, draw, 2) shouldBe Verdict.NO_MATCH
        paths(definition, draw).map { it.production.recipientCompatibility } shouldBe listOf(Verdict.NO_MATCH, Verdict.MATCH, Verdict.MATCH)
        paths(definition, draw).last().production.optional shouldBe true
        val ambiguous = card("Unresolved draw control") {
            typeLine = "Sorcery"
            manaCost = "{X}{U}"
            spell {
                val player = target(TargetPlayer(count = 2))
                effect = DrawCardsEffect(DynamicAmount.XValue, player)
            }
        }
        verdict(ambiguous, draw) shouldBe Verdict.UNKNOWN

        val recorded = card("Captured draw control") {
            typeLine = "Sorcery"
            manaCost = "{U}"
            spell {
                effect = CompositeEffect(listOf(
                    StoreNumberEffect("amount", DynamicAmount.Fixed(2)),
                    DrawCardsEffect(DynamicAmount.VariableReference("amount"))))
            }
        }
        val captured = paths(recorded, draw).single().production
        captured.checkpoint shouldBe "STORE_NUMBER_EXECUTION"
        captured.bounds shouldBe AmountBounds(2, 2)
        verdict(recorded, draw, 2) shouldBe Verdict.MATCH
        verdict(recorded, draw, 3) shouldBe Verdict.NO_MATCH
    }

    test("configured identities are distinct and minima are bounded") {
        val defaultDraw = reportJson.decodeFromString<FocusedConfiguration>("""{"type":"player-event","event":"DRAW"}""")
        defaultDraw.key shouldBe FocusedConfiguration.PlayerEvent(draw, 1).key
        defaultDraw.key shouldBe "draw-cards:1"
        FocusedConfiguration.PlayerEvent(gain, 1).key shouldBe "gain-life:1"
        shouldThrow<IllegalArgumentException> { FocusedConfiguration.PlayerEvent(draw, 7) }
        shouldThrow<IllegalArgumentException> { FocusedConfiguration.PlayerEvent(gain, 0) }
    }

    test("Sign in Blood draws only for the chosen player and separately loses life") {
        val spell = native("Sign in Blood")
        for (targetSelf in listOf(true, false)) {
            val g = scenarioDriver(spell)
            val receiver = if (targetSelf) g.player1 else g.player2
            g.giveMana(g.player1, Color.BLACK, 2)
            val inHand = g.putCardInHand(g.player1, spell.name)
            g.submit(CastSpell(g.player1, inHand, listOf(ChosenTarget.Player(receiver)),
                paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
            val result = g.bothPass()
            result.error shouldBe null
            result.events.filterIsInstance<CardsDrawnEvent>().all { it.playerId == receiver } shouldBe true
            result.events.filterIsInstance<CardsDrawnEvent>().sumOf { it.count } shouldBe 2
            result.events.filterIsInstance<LifeChangedEvent>().single().let {
                it.playerId shouldBe receiver
                it.newLife - it.oldLife shouldBe -2
            }
        }
    }

    test("Revitalize and Elixir produce independent native gains after resolution") {
        val spell = native("Revitalize")
        val elixir = native("Elixir of Immortality")
        val g = scenarioDriver(spell, elixir)
        g.giveMana(g.player1, Color.WHITE, 2)
        g.castSpell(g.player1, g.putCardInHand(g.player1, spell.name)).error shouldBe null
        val resolution = g.bothPass()
        resolution.error shouldBe null
        resolution.events.filterIsInstance<CardsDrawnEvent>().sumOf { it.count } shouldBe 1
        g.getLifeTotal(g.player1) shouldBe 23
        g.getLifeTotal(g.player2) shouldBe 20

        val source = g.putPermanentOnBattlefield(g.player1, elixir.name)
        g.giveMana(g.player1, Color.WHITE, 2)
        g.submit(ActivateAbility(g.player1, source, elixir.script.activatedAbilities.single().id)).error shouldBe null
        g.getLifeTotal(g.player1) shouldBe 23
        g.bothPass().error shouldBe null
        g.getLifeTotal(g.player1) shouldBe 28
    }
})
