package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.dsl.card
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.targets.AnyTarget
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.explain
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class OpponentPlayerEventTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun native(name: String) = checkNotNull(catalog.card(name)) { name }
    fun paths(card: CardDefinition, kind: PlayerEventKind) =
        PathwayExtractor(inspectPlayerEvents = true).extract(listOf(card)).playerEventPaths.filter { it.production.kind == kind }
    fun verdict(card: CardDefinition, kind: PlayerEventKind, minimum: Int = 1) =
        any(paths(card, kind).map { all(it.decisions(minimum).map(Decision::verdict)) })
    val damage = PlayerEventKind.DAMAGE
    val loss = PlayerEventKind.LOSE_LIFE

    test("native opponent alternatives, amounts and sources remain separate") {
        verdict(native("Lightning Bolt"), damage, 3) shouldBe Verdict.MATCH
        verdict(native("Lightning Bolt"), damage, 4) shouldBe Verdict.NO_MATCH
        verdict(native("Lava Spike"), damage, 3) shouldBe Verdict.MATCH
        verdict(native("Prodigal Sorcerer"), damage) shouldBe Verdict.MATCH
        verdict(native("Impact Tremors"), damage, 2) shouldBe Verdict.NO_MATCH
        verdict(native("Guttersnipe"), damage, 2) shouldBe Verdict.MATCH
        verdict(native("Flame Slash"), damage) shouldBe Verdict.NO_MATCH
        paths(native("Hill Giant"), damage) shouldBe emptyList()
        paths(native("Lightning Bolt"), loss) shouldBe emptyList()

        val ignition = paths(native("Chandra's Ignition"), damage).single {
            it.production.recipientCompatibility == Verdict.MATCH
        }
        ignition.production.damageSource?.compatibility shouldBe Verdict.MATCH
        ignition.production.damageSource?.description?.startsWith("the permanent selected") shouldBe true
        all(ignition.decisions(1).map(Decision::verdict)) shouldBe Verdict.UNKNOWN
        val fireball = paths(native("Fireball"), damage)
        fireball.any { all(it.decisions(1).map(Decision::verdict)) == Verdict.MATCH } shouldBe false
    }

    test("explicit opponent loss keeps controller gain and life setting out of its pathways") {
        verdict(native("Sign in Blood"), loss, 2) shouldBe Verdict.MATCH
        verdict(native("Phyrexian Arena"), loss) shouldBe Verdict.NO_MATCH
        verdict(native("Blood Artist"), loss) shouldBe Verdict.MATCH
        verdict(native("Zulaport Cutthroat"), loss) shouldBe Verdict.MATCH
        verdict(native("Zulaport Cutthroat"), loss, 2) shouldBe Verdict.NO_MATCH
        verdict(native("Zulaport Cutthroat"), PlayerEventKind.GAIN_LIFE) shouldBe Verdict.MATCH
        paths(native("Blood Artist"), damage) shouldBe emptyList()
        paths(native("Ad Nauseam"), loss).any { all(it.decisions(1).map(Decision::verdict)) == Verdict.MATCH } shouldBe false
        paths(native("Necropotence"), loss) shouldBe emptyList()
        paths(native("Tree of Perdition"), loss) shouldBe emptyList()
        val bond = paths(native("Sanguine Bond"), loss).single()
        bond.production.bounds shouldBe AmountBounds(1, null)
        bond.production.checkpoint shouldBe "CAPTURED_EVENT"
        verdict(native("Sanguine Bond"), loss) shouldBe Verdict.MATCH
        verdict(native("Sanguine Bond"), loss, 2) shouldBe Verdict.UNKNOWN
    }

    test("one opponent, source and quantity must agree on the same instruction") {
        val authored = card("Opponent operation control") {
            typeLine = "Sorcery"
            manaCost = "{R}"
            spell {
                effect = CompositeEffect(listOf(
                    DealDamageEffect(4, EffectTarget.Controller),
                    DealDamageEffect(1, EffectTarget.PlayerRef(Player.EachOpponent)),
                    DealDamageEffect(1, EffectTarget.PlayerRef(Player.EachOpponent))))
            }
        }
        verdict(authored, damage) shouldBe Verdict.MATCH
        verdict(authored, damage, 2) shouldBe Verdict.NO_MATCH

        val restricted = card("Unresolved player target control") {
            typeLine = "Instant"
            manaCost = "{R}"
            spell {
                val target = target(AnyTarget(filter = GameObjectFilter.Creature))
                effect = DealDamageEffect(3, target)
            }
        }
        verdict(restricted, damage, 3) shouldBe Verdict.UNKNOWN
        val stored = card("Captured damage amount control") {
            typeLine = "Instant"
            manaCost = "{R}"
            spell {
                effect = CompositeEffect(listOf(
                    StoreNumberEffect("damage", DynamicAmount.Fixed(3)),
                    DealDamageEffect(DynamicAmount.VariableReference("damage"), EffectTarget.PlayerRef(Player.EachOpponent))))
            }
        }
        verdict(stored, damage, 3) shouldBe Verdict.MATCH
        verdict(stored, damage, 4) shouldBe Verdict.NO_MATCH
        FocusedConfiguration.PlayerEvent(damage, 3).key shouldBe "deal-noncombat-player-damage:3"
        FocusedConfiguration.PlayerEvent(loss, 3).key shouldBe "cause-opponent-life-loss:3"
    }

    test("damage explanations distinguish the preventable and unpreventable Arrow Storm branches") {
        val card = native("Arrow Storm")
        val configuration = FocusedConfiguration.PlayerEvent(damage)
        val report = evaluateFocused(catalog, discoveryPopulation(catalog, null), listOf(card), PLAYER_DAMAGE_OBJECTIVE,
            scopedEvidence = true, configuration = configuration)
        val byAmount = report.results.associateBy { it.playerEvent?.bounds?.lower }
        val raid = explain(byAmount.getValue(5L), configuration = configuration).requirements
        val ordinary = explain(byAmount.getValue(4L), configuration = configuration).requirements
        raid.contains("The authored damage instruction cannot be prevented.") shouldBe true
        raid.contains("Native prevention and replacement can change the actual damage.") shouldBe false
        ordinary.contains("Native prevention and replacement can change the actual damage.") shouldBe true
    }

    test("Lightning Bolt can damage an opponent, its caster, or a creature from the spell itself") {
        val bolt = native("Lightning Bolt")
        val giant = native("Hill Giant")
        for (recipient in listOf("opponent", "self", "creature")) {
            val g = scenarioDriver(bolt, giant)
            val creature = g.putCreatureOnBattlefield(g.player2, giant.name)
            val spell = g.putCardInHand(g.player1, bolt.name)
            val target = when (recipient) {
                "opponent" -> ChosenTarget.Player(g.player2)
                "self" -> ChosenTarget.Player(g.player1)
                else -> ChosenTarget.Permanent(creature)
            }
            g.giveMana(g.player1, Color.RED)
            g.submit(CastSpell(g.player1, spell, listOf(target), paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
            val result = g.bothPass()
            result.error shouldBe null
            result.events.filterIsInstance<DamageDealtEvent>().single().let {
                it.sourceId shouldBe spell
                it.amount shouldBe 3
                it.isCombatDamage shouldBe false
                it.targetIsPlayer shouldBe (recipient != "creature")
            }
            g.getLifeTotal(g.player2) shouldBe if (recipient == "opponent") 17 else 20
            g.getLifeTotal(g.player1) shouldBe if (recipient == "self") 17 else 20
        }
    }

    test("Earthquake evaluates the same X independently for each player and creature") {
        val card = native("Earthquake")
        val giant = native("Hill Giant")
        val g = scenarioDriver(card, giant)
        val creature = g.putCreatureOnBattlefield(g.player2, giant.name)
        g.giveMana(g.player1, Color.RED, 3)
        val spell = g.putCardInHand(g.player1, card.name)
        g.submit(CastSpell(g.player1, spell, xValue = 2, paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        val result = g.bothPass()
        result.error shouldBe null
        val damage = result.events.filterIsInstance<DamageDealtEvent>()
        damage.associate { it.targetId to it.amount } shouldBe mapOf(g.player1 to 2, g.player2 to 2, creature to 2)
        damage.filter { it.targetIsPlayer }.size shouldBe 2
        damage.all { it.sourceId == spell && !it.isCombatDamage } shouldBe true
    }

    test("Healing Salve prevents Bolt and Ignition takes its source from the chosen creature") {
        val bolt = native("Lightning Bolt")
        val salve = native("Healing Salve")
        val g = scenarioDriver(bolt, salve)
        val target = ChosenTarget.Player(g.player2)
        g.giveMana(g.player1, Color.RED)
        g.giveMana(g.player2, Color.WHITE)
        g.submit(CastSpell(g.player1, g.putCardInHand(g.player1, bolt.name), listOf(target),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        if (g.priorityPlayer != g.player2) g.passPriority(g.player1).error shouldBe null
        g.submit(CastSpell(g.player2, g.putCardInHand(g.player2, salve.name),
            chosenModes = listOf(1), modeTargetsOrdered = listOf(listOf(target)),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        g.bothPass().error shouldBe null
        val prevented = g.bothPass()
        prevented.error shouldBe null
        prevented.events.filterIsInstance<DamageDealtEvent>() shouldBe emptyList()
        g.getLifeTotal(g.player2) shouldBe 20

        val ignition = native("Chandra's Ignition")
        val giant = native("Hill Giant")
        val h = scenarioDriver(ignition, giant)
        val creature = h.putCreatureOnBattlefield(h.player1, giant.name)
        h.giveMana(h.player1, Color.RED, 5)
        h.submit(CastSpell(h.player1, h.putCardInHand(h.player1, ignition.name), listOf(ChosenTarget.Permanent(creature)),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        val resolved = h.bothPass()
        resolved.error shouldBe null
        resolved.events.filterIsInstance<DamageDealtEvent>().single { it.targetId == h.player2 }.let {
            it.sourceId shouldBe creature
            it.amount shouldBe 3
            it.isCombatDamage shouldBe false
        }
    }
})
