package dev.mtg.assistant

import com.wingedsheep.engine.core.ActivateAbility
import com.wingedsheep.engine.core.CastSpell
import com.wingedsheep.engine.core.ChooseColorDecision
import com.wingedsheep.engine.core.ColorChosenResponse
import com.wingedsheep.engine.core.PaymentStrategy
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.scripting.effects.ManaExpiry
import com.wingedsheep.sdk.scripting.effects.ManaRestriction
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ManaProductionTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun facts(name: String) = PathwayExtractor(inspectManaProduction = true).extract(listOf(card(name))).facts
        .filter { it.manaProduction != null }
    fun verdict(name: String, color: ManaColor = ManaColor.ANY, minimum: Int = 1) =
        any(facts(name).map { all(checkNotNull(it.manaProduction).decisions(it.confidence,
            FocusedConfiguration.Mana(color, minimum)).map { decision -> decision.verdict }) })

    test("native choices, bounds, branch, and output stay on one operation") {
        verdict("Sol Ring", ManaColor.COLORLESS, 2) shouldBe Verdict.MATCH
        verdict("Sol Ring", ManaColor.GREEN, 2) shouldBe Verdict.NO_MATCH
        verdict("Dark Ritual", ManaColor.BLACK, 3) shouldBe Verdict.MATCH
        verdict("Dark Ritual", ManaColor.BLACK, 4) shouldBe Verdict.NO_MATCH
        verdict("Birds of Paradise", ManaColor.GREEN) shouldBe Verdict.MATCH
        verdict("Birds of Paradise", ManaColor.COLORLESS) shouldBe Verdict.NO_MATCH
        verdict("Birds of Paradise", minimum = 2) shouldBe Verdict.NO_MATCH
        verdict("Firemind Vessel", minimum = 2) shouldBe Verdict.MATCH
        verdict("Firemind Vessel", ManaColor.GREEN, 2) shouldBe Verdict.NO_MATCH
        verdict("Dark Fortress", ManaColor.RED) shouldBe Verdict.MATCH
        verdict("Dark Fortress", ManaColor.GREEN) shouldBe Verdict.NO_MATCH
        verdict("Dark Fortress", minimum = 2) shouldBe Verdict.NO_MATCH
        facts("Dark Fortress").single { it.manaProduction?.choice == ManaChoice.ONE_COLOR }.path.contains("activatedAbilities[1]") shouldBe true
        verdict("Arcane Signet") shouldBe Verdict.UNKNOWN
        verdict("Arcane Signet", ManaColor.COLORLESS) shouldBe Verdict.NO_MATCH
        verdict("Mana Geyser", ManaColor.RED) shouldBe Verdict.UNKNOWN
        verdict("Black Market", ManaColor.BLACK) shouldBe Verdict.UNKNOWN
        verdict("Spectral Searchlight") shouldBe Verdict.UNKNOWN
        facts("Ancient Ziggurat").single().manaProduction?.restriction shouldBe ManaRestriction.CreatureSpellsOnly.description
        facts("Pitiless Plunderer") shouldBe emptyList()
        facts("Cultivate") shouldBe emptyList()
        facts("Foundry Inspector") shouldBe emptyList()
        facts("Abundant Growth") shouldBe emptyList()
        PathwayExtractor().extract(listOf(card("Sol Ring"))).facts.none { it.manaProduction != null } shouldBe true
    }

    test("native activation adds two colorless to the activating player's pool") {
        val ring = card("Sol Ring")
        val g = scenarioDriver(ring)
        val source = g.putPermanentOnBattlefield(g.player1, ring.name)
        g.submit(ActivateAbility(g.player1, source, ring.script.activatedAbilities.single().id)).error shouldBe null
        g.state.resourceManaPool(g.player1).colorless shouldBe 2
        g.state.resourceManaPool(g.player2).total shouldBe 0
        g.stackSize shouldBe 0
    }

    test("native ritual pays black before resolution then adds exactly three black") {
        val ritual = card("Dark Ritual")
        val g = scenarioDriver(ritual)
        val spell = g.putCardInHand(g.player1, ritual.name)
        g.giveMana(g.player1, Color.BLACK)
        g.submit(CastSpell(g.player1, spell, paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        g.state.resourceManaPool(g.player1).total shouldBe 0
        g.bothPass().error shouldBe null
        g.state.resourceManaPool(g.player1).black shouldBe 3
        g.state.resourceManaPool(g.player2).total shouldBe 0
    }

    test("a native cast trigger adds its mana on resolution for its controller") {
        val birgi = card("Birgi, God of Storytelling")
        val ornithopter = card("Ornithopter")
        verdict(birgi.name, ManaColor.RED) shouldBe Verdict.MATCH
        val g = scenarioDriver(birgi, ornithopter)
        g.putCreatureOnBattlefield(g.player1, birgi.name)
        val spell = g.putCardInHand(g.player1, ornithopter.name)
        g.submit(CastSpell(g.player1, spell, paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        g.stackSize shouldBe 2
        g.state.resourceManaPool(g.player1).total shouldBe 0
        g.state.resourceManaPool(g.player1).restrictedMana shouldBe emptyList()
        g.bothPass().error shouldBe null
        val kept = g.state.resourceManaPool(g.player1).restrictedMana.single()
        kept.color shouldBe Color.RED
        kept.expiry shouldBe ManaExpiry.KEPT_UNTIL_END_OF_TURN
        kept.restriction shouldBe ManaRestriction.AnySpend
        g.state.resourceManaPool(g.player2).total shouldBe 0
        g.state.resourceManaPool(g.player2).restrictedMana shouldBe emptyList()
        g.stackSize shouldBe 1
    }

    test("native colored choice keeps the spending restriction on the resulting unit") {
        val land = card("Ancient Ziggurat")
        val g = scenarioDriver(land)
        val source = g.putLandOnBattlefield(g.player1, land.name)
        g.submit(ActivateAbility(g.player1, source, land.script.activatedAbilities.single().id)).error shouldBe null
        val choice = checkNotNull(g.pendingDecision as? ChooseColorDecision)
        g.submitDecision(choice.playerId, ColorChosenResponse(choice.id, Color.GREEN)).error shouldBe null
        val pool = g.state.resourceManaPool(g.player1)
        pool.restrictedMana.single().restriction shouldBe ManaRestriction.CreatureSpellsOnly
        pool.restrictedMana.single().color shouldBe Color.GREEN
        g.state.resourceManaPool(g.player2).total shouldBe 0
    }
})
