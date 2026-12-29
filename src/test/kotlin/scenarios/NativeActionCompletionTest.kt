package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.support.GameTestDriver
import com.wingedsheep.engine.support.TestCards
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.dsl.Effects
import com.wingedsheep.sdk.dsl.Triggers
import com.wingedsheep.sdk.dsl.card
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.model.Deck
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.GameObjectFilter
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.research.NativeSampling
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.random.Random

class NativeActionCompletionTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun game(vararg cards: CardDefinition) = GameTestDriver().apply {
        registerCards(TestCards.all + cards)
        initMirrorMatch(Deck.of("Plains" to 40))
        passPriorityUntil(Step.PRECOMBAT_MAIN)
    }

    for ((name, lands) in listOf("Generous Ent" to listOf("Forest"), "Igneous Pouncer" to listOf("Swamp", "Mountain"))) {
        test("enumerated $name typecycling preserves native variants and optional search choices") {
            val d = game(catalog.registry.requireCard(name))
            val player = d.player1
            val cycling = d.putCardInHand(player, name)
            val candidates = (lands + "Plains").associateWith { d.putCardOnTopOfLibrary(player, it) }
            d.giveColorlessMana(player, 2)
            val checkpoint = d.state
            val offers = d.legalActions(player).filter { it.affordable && (it.action as? TypecycleCard)?.cardId == cycling }
            offers.map { (it.action as TypecycleCard).variantIndex } shouldBe lands.indices.toList()
            for ((offer, land) in offers.zip(lands)) {
                d.replaceState(checkpoint)
                NativeSampling.action(checkpoint, offer, Random(2), expanded = true).action shouldBe null
                val submitted = checkNotNull(NativeSampling.action(checkpoint, offer, Random(2),
                    expanded = true, nativeActionCompletion = true).action)
                submitted shouldBe offer.action
                d.submitSuccess(submitted)
                d.getGraveyardCardNames(player).contains(name) shouldBe true
                d.bothPass().error shouldBe null
                val search = d.pendingDecision as SelectCardsDecision
                search.options shouldBe listOf(candidates.getValue(land))
                val responses = (0..15).map { seed ->
                    NativeSampling.decision(search, Random(seed), expanded = true).action as SubmitDecision
                }
                val empty = SubmitDecision(player, CardsSelectedResponse(search.id, emptyList()))
                val take = SubmitDecision(player, CardsSelectedResponse(search.id, search.options))
                responses.toSet() shouldBe setOf(empty, take)
                NativeSampling.decision(search, Random(5), expanded = true).action shouldBe responses[5]
                val searchState = d.state
                val refused = d.submitExpectFailure(SubmitDecision(player,
                    CardsSelectedResponse(search.id, listOf(candidates.getValue("Plains")))))
                (refused.outcome is Outcome.Rejected) shouldBe true
                d.submitSuccess(empty)
                (candidates.getValue(land) in d.state.getHand(player)) shouldBe false
                d.replaceState(searchState)
                d.submitSuccess(take)
                (candidates.getValue(land) in d.state.getHand(player)) shouldBe true
            }
        }
    }

    test("seeded native trigger order preserves both outcomes") {
        val set = card("Set life fixture") {
            typeLine = "Enchantment"
            triggeredAbility { trigger = Triggers.a(GameObjectFilter.Artifact).enters(); effect = Effects.SetLifeTotal(10) }
        }
        val gain = card("Gain life fixture") {
            typeLine = "Enchantment"
            triggeredAbility { trigger = Triggers.a(GameObjectFilter.Artifact).enters(); effect = Effects.GainLife(5) }
        }
        val entrant = card("Artifact fixture") {
            typeLine = "Artifact"
            manaCost = "{0}"
        }
        val d = game(set, gain, entrant)
        val player = d.player1
        d.replaceState(d.state.withManualTriggerOrdering(player, true))
        d.putPermanentOnBattlefield(player, set.name)
        d.putPermanentOnBattlefield(player, gain.name)
        val entering = d.putCardInHand(player, entrant.name)
        d.submitSuccess(CastSpell(player, entering))
        d.bothPass().error shouldBe null
        val prompt = d.pendingDecision as OrderTriggersDecision
        val boundary = d.state
        NativeSampling.decision(prompt, Random(0)).action shouldBe null
        val choices = (0..15).map { seed ->
            checkNotNull(NativeSampling.decision(prompt, Random(seed), nativeActionCompletion = true).action)
        }
        choices.toSet().size shouldBe 2
        NativeSampling.decision(prompt, Random(5), nativeActionCompletion = true).action shouldBe choices[5]
        choices.distinct().map { action ->
            d.replaceState(boundary)
            d.submitSuccess(action)
            repeat(2) { d.bothPass().error shouldBe null }
            d.getLifeTotal(player)
        }.toSet() shouldBe setOf(10, 15)
    }

    test("object ordering uses only the supplied permutation and refuses oversized prompts") {
        val items = List(3) { EntityId("object-$it") }
        val prompt = OrderObjectsDecision("order", EntityId("seat"), "Order", DecisionContext(), items)
        val responses = (0..15).map { seed ->
            val action = NativeSampling.decision(prompt, Random(seed), nativeActionCompletion = true).action as SubmitDecision
            action.playerId shouldBe prompt.playerId
            (action.response as OrderedResponse).orderedObjects.also { order -> order.sortedBy { it.value } shouldBe items }
        }
        (responses.distinct().size > 1) shouldBe true
        val oversized = prompt.copy(objects = List(101) { EntityId("object-$it") })
        NativeSampling.decision(oversized, Random(2), nativeActionCompletion = true).action shouldBe null
    }
})
