package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.event.TriggerContext
import com.wingedsheep.engine.state.ComponentContainer
import com.wingedsheep.engine.state.components.identity.ControllerComponent
import com.wingedsheep.engine.state.components.identity.TokenComponent
import com.wingedsheep.engine.state.components.stack.EntitySnapshot
import com.wingedsheep.engine.state.components.stack.TriggeredAbilityOnStackComponent
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AbilityTriggerCause
import com.wingedsheep.sdk.scripting.effects.DealDamageEffect
import com.wingedsheep.sdk.scripting.effects.GainLifeEffect
import com.wingedsheep.sdk.scripting.effects.LoseLifeEffect
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.research.*
import dev.mtg.assistant.scenarioDriver
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private fun evaluationRow(vararg events: GameEvent) =
    StepRecord(1, Step.PRECOMBAT_MAIN, "observation control", null, null, 0.0, null, Outcome.Done, events.toList())

class EvaluationAttributionTest : FunSpec({
    val catalog by lazy { Catalog() }
    val tokens = EvaluationObjective.CREATURE_TOKENS
    val damage = EvaluationObjective.OPPONENT_NONCOMBAT_DAMAGE
    val lifeLoss = EvaluationObjective.OPPONENT_EXPLICIT_LIFE_LOSS

    test("native life-loss cause can contradict an apparently matching resolution") {
        val driver = scenarioDriver()
        val (focal, opponent) = driver.state.turnOrder
        val source = EntityId("source")
        val id = EntityId("resolution")
        val effect = LoseLifeEffect(1, EffectTarget.PlayerRef(Player.EachOpponent))
        val component = TriggeredAbilityOnStackComponent(source, "Synthetic source", focal, effect, "")
        val before = driver.state.withEntity(id, ComponentContainer.of(component)).pushToStack(id)
        val evaluator = EvaluationAttribution(focal, opponent, mapOf(lifeLoss to setOf("Synthetic source")))
        evaluator.observe(1, evaluationRow(
            LifeChangedEvent(opponent, 20, 19, LifeChangeReason.LIFE_LOSS, causeControllerId = opponent),
            AbilityResolvedEvent(source, "Synthetic source", focal, "", id)
        ), before, driver.state)
        val observation = evaluator.result().getValue(lifeLoss)
        observation.observed shouldBe 1
        observation.inferred shouldBe 0
        observation.examples.single().evidence shouldBe AttributionEvidence.OBSERVATION_ONLY
    }

    test("token observation separates control from ownership, ordinary entry and ambiguous control") {
        val driver = scenarioDriver(catalog.registry.requireCard("Goblin Piker"))
        val (focal, opponent) = driver.state.turnOrder
        val borrowed = driver.putCreatureOnBattlefield(opponent, "Goblin Piker")
        val givenAway = driver.putCreatureOnBattlefield(focal, "Goblin Piker")
        val ordinary = driver.putCreatureOnBattlefield(focal, "Goblin Piker")
        val ambiguous = driver.putCreatureOnBattlefield(focal, "Goblin Piker")
        driver.addComponent(borrowed, TokenComponent)
        driver.addComponent(borrowed, ControllerComponent(focal))
        driver.addComponent(givenAway, TokenComponent)
        driver.addComponent(givenAway, ControllerComponent(opponent))
        driver.addComponent(ambiguous, TokenComponent)
        val state = driver.state
        fun birth(id: EntityId, owner: EntityId, from: Zone? = null) =
            ZoneChangeEvent(id, state.cardName(id), from, Zone.BATTLEFIELD, owner, newObject = state.objectRef(id))
        val evaluator = EvaluationAttribution(focal, opponent, mapOf(tokens to setOf("Goblin Piker")))
        evaluator.observe(1, evaluationRow(birth(borrowed, opponent), birth(givenAway, focal),
            birth(ordinary, focal, Zone.GRAVEYARD), birth(ambiguous, focal),
            ControlChangedEvent(ambiguous, "Goblin Piker", opponent, focal)), state, state)
        val observation = evaluator.result().getValue(tokens)
        observation.observed shouldBe 1
        observation.inferred shouldBe 0
        observation.examples.single().tokens shouldBe listOf(borrowed)
        evaluator.uncertainCreatureTokenEntries shouldBe 1
    }

    test("an unrelated ability on a matching card cannot attribute life loss and payments stay outside the objective") {
        val driver = scenarioDriver(catalog.registry.requireCard("Blood Artist"))
        val (focal, opponent) = driver.state.turnOrder
        val source = driver.putCreatureOnBattlefield(focal, "Blood Artist")
        val id = EntityId("life-control")
        val evaluator = EvaluationAttribution(focal, opponent, mapOf(lifeLoss to setOf("Blood Artist")))
        val effects = listOf(GainLifeEffect(1), LoseLifeEffect(1, EffectTarget.PlayerRef(Player.You)),
            LoseLifeEffect(1, EffectTarget.PlayerRef(Player.EachOpponent)))
        for ((index, effect) in effects.withIndex()) {
            val component = TriggeredAbilityOnStackComponent(source, "Blood Artist", focal, effect, "")
            val before = driver.state.withEntity(id, ComponentContainer.of(component)).pushToStack(id)
            evaluator.observe(index + 1, evaluationRow(
                LifeChangedEvent(opponent, 20, 19, LifeChangeReason.LIFE_LOSS),
                LifeChangedEvent(opponent, 19, 18, LifeChangeReason.PAYMENT),
                LifeChangedEvent(opponent, 18, 17, LifeChangeReason.DAMAGE),
                AbilityResolvedEvent(source, "Blood Artist", focal, "", id)), before, driver.state)
        }
        val observation = evaluator.result().getValue(lifeLoss)
        observation.observed shouldBe 3
        observation.attributed shouldBe 0
        observation.inferred shouldBe 1
        observation.examples.map { it.evidence } shouldBe listOf(
            AttributionEvidence.OBSERVATION_ONLY, AttributionEvidence.OBSERVATION_ONLY,
            AttributionEvidence.RESOLUTION_INFERENCE
        )
    }

    test("combat receipts keep distinct token visits with the same production submission") {
        val driver = scenarioDriver(catalog.registry.requireCard("Goblin Piker"))
        val (focal, opponent) = driver.state.turnOrder
        val first = driver.putCreatureOnBattlefield(focal, "Goblin Piker")
        val second = driver.putCreatureOnBattlefield(focal, "Goblin Piker")
        val firstVisit = checkNotNull(driver.state.objectRef(first))
        val secondVisit = checkNotNull(driver.state.objectRef(second))
        val receipt = EvaluationAttribution(focal, opponent, mapOf(tokens to emptySet()), retainTokenHits = true)
        receipt.inheritTokenEntries(listOf(TokenEntry(firstVisit, 10, 7), TokenEntry(secondVisit, 11, 7)))
        fun hit(id: EntityId, time: Long) = DamageDealtEvent(id, opponent, 1, true, "Goblin", targetIsPlayer = true,
            sourceLastKnown = EntitySnapshot(id, controllerId = focal, wasToken = true, battlefieldEntryTimestamp = time))
        val state = driver.state
        receipt.observe(9, evaluationRow(hit(first, 10), hit(second, 11), hit(second, 15)), state, state)
        receipt.tokenHits shouldBe listOf(ObservedTokenHit(firstVisit, 7, 1), ObservedTokenHit(secondVisit, 7, 1))
        receipt.tokenCombatDamage shouldBe 2
    }

    test("same-transaction counts cannot substitute for the native token identity of the triggering object") {
        val driver = scenarioDriver(catalog.registry.requireCard("Goblin Piker"), catalog.registry.requireCard("Impact Tremors"))
        val (focal, opponent) = driver.state.turnOrder
        val token = driver.putCreatureOnBattlefield(focal, "Goblin Piker")
        driver.addComponent(token, TokenComponent)
        val unrelated = driver.putCreatureOnBattlefield(focal, "Goblin Piker")
        val payoff = driver.putPermanentOnBattlefield(focal, "Impact Tremors")
        val state = driver.state
        val evaluator = EvaluationAttribution(focal, opponent, mapOf(damage to emptySet()))
        val tokenRef = checkNotNull(state.objectRef(token))
        val ids = listOf(EntityId("unrelated-trigger"), EntityId("token-trigger"), EntityId("wrong-effect"))
        evaluator.observe(1, evaluationRow(
            ZoneChangeEvent(token, "Goblin Piker", null, Zone.BATTLEFIELD, focal, newObject = tokenRef),
            *ids.map { AbilityTriggeredEvent(payoff, "Impact Tremors", focal, "", it, AbilityTriggerCause.PERMANENT_ENTERING) }
                .toTypedArray()), state, state)
        for ((index, subject) in listOf(checkNotNull(state.objectRef(unrelated)), tokenRef, tokenRef).withIndex()) {
            val effect = if (index == 2) GainLifeEffect(1) else DealDamageEffect(1, EffectTarget.PlayerRef(Player.EachOpponent))
            val ability = TriggeredAbilityOnStackComponent(payoff, "Impact Tremors", focal, effect, "",
                triggerContext = TriggerContext(triggeringObject = subject))
            val before = state.withEntity(ids[index], ComponentContainer.of(ability)).pushToStack(ids[index])
            evaluator.observe(index + 2, evaluationRow(
                DamageDealtEvent(payoff, opponent, 1, false, "Impact Tremors", targetIsPlayer = true,
                    sourceLastKnown = EntitySnapshot(payoff, controllerId = focal)),
                DamageDealtEvent(payoff, opponent, 9, true, "Impact Tremors", targetIsPlayer = true,
                    sourceLastKnown = EntitySnapshot(payoff, controllerId = focal)),
                DamageDealtEvent(payoff, opponent, 9, false, "Impact Tremors", targetIsPlayer = true,
                    sourceLastKnown = EntitySnapshot(payoff, controllerId = opponent)),
                AbilityResolvedEvent(payoff, "Impact Tremors", focal, "", ids[index])), before, state)
        }
        val observed = evaluator.result().getValue(damage)
        observed.observed shouldBe 3
        observed.attributed shouldBe 2
        observed.sourceOnly shouldBe 1
        observed.linkedFromTokenProduction shouldBe 1
        observed.examples.map { it.linkedToken } shouldBe listOf(null, tokenRef, null)
        observed.examples.map { it.sourceCardHasStructuralMatch } shouldBe listOf(false, false, false)
        observed.examples.map { it.nativeEffect } shouldBe listOf("DealDamageEffect", "DealDamageEffect", null)
    }
})
