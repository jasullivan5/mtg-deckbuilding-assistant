package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.engine.state.components.stack.TargetsComponent
import com.wingedsheep.engine.support.GameTestDriver
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TriggeredQuantityScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun outcome(name: String, kind: OutcomeKind) = PathwayExtractor().extract(listOf(card(name)))
        .eventOutcomes.single { it.kind == kind && it.quantityEvidence != null }

    fun GameTestDriver.cast(name: String, target: EntityId? = null): EntityId {
        val spell = putCardInHand(player1, name)
        castSpell(player1, spell, listOfNotNull(target)).error shouldBe null
        return spell
    }

    fun GameTestDriver.top(): ObjectRef = checkNotNull(state.objectRef(checkNotNull(state.getTopOfStack())))
    fun GameTestDriver.chooseTriggerPlayer() {
        (pendingDecision as? ChooseTargetsDecision)?.let { choice ->
            submitTargetSelection(choice.playerId, listOf(player2)).error shouldBe null
        }
        state.getEntity(top().entityId)?.get<TargetsComponent>()?.targets shouldBe listOf(ChosenTarget.Player(player2))
    }

    test("Fireblade Charger uses departure power and keeps the renewed generation separate") {
        val charger = card("Fireblade Charger")
        val seer = card("Viscera Seer")
        val growth = card("Giant Growth")
        val grave = card("Brought Back")
        val evidence = outcome(charger.name, OutcomeKind.DEAL_PLAYER_DAMAGE)
        for (renew in listOf(false, true)) {
            val driver = scenarioDriver(charger, seer, growth, grave)
            val subject = driver.putCreatureOnBattlefield(driver.player1, charger.name)
            val outlet = driver.putCreatureOnBattlefield(driver.player1, seer.name)
            val original = checkNotNull(driver.state.objectRef(subject))
            driver.giveMana(driver.player1, Color.GREEN)
            driver.cast(growth.name, subject)
            driver.resolvePendingActions()
            driver.submit(ActivateAbility(driver.player1, outlet, seer.script.activatedAbilities.single().id,
                costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(subject)))).error shouldBe null
            driver.chooseTriggerPlayer()
            val trigger = driver.top()
            if (renew) {
                driver.giveMana(driver.player1, Color.WHITE, 2)
                driver.castSpellWithTargets(driver.player1, driver.putCardInHand(driver.player1, grave.name),
                    listOf(ChosenTarget.Card(subject, driver.player1, Zone.GRAVEYARD))).error shouldBe null
                driver.bothPass().error shouldBe null
                driver.state.getBattlefield().contains(subject) shouldBe true
                driver.state.isCurrentObject(original) shouldBe false
            }
            val observed = checkNotNull(evidence.observeQuantity(driver.state, trigger))
            observed.subject shouldBe original
            observed.checkpoint shouldBe QuantityCheckpoint.DEPARTING_BATTLEFIELD_OBJECT
            observed.amount shouldBe 4
            evidence.observeQuantity(driver.state, trigger.copy(generation = trigger.generation + 100)) shouldBe null
            val mark = driver.events.size
            driver.bothPass().error shouldBe null
            driver.events.drop(mark).filterIsInstance<DamageDealtEvent>().single().amount shouldBe observed.amount
            driver.getLifeTotal(driver.player2) shouldBe 16
            println("TRIGGERED_QUANTITY_NATIVE " + reportJson.encodeToString(TriggeredQuantityObservation.serializer(), observed))
        }
    }

    test("a zero-power departure resolves without dealing damage") {
        val charger = card("Fireblade Charger")
        val darkblast = card("Darkblast")
        val driver = scenarioDriver(charger, darkblast)
        val subject = driver.putCreatureOnBattlefield(driver.player1, charger.name)
        driver.giveMana(driver.player1, Color.BLACK)
        driver.cast(darkblast.name, subject)
        driver.bothPass().error shouldBe null
        driver.chooseTriggerPlayer()
        val evidence = outcome(charger.name, OutcomeKind.DEAL_PLAYER_DAMAGE)
        evidence.observeQuantity(driver.state, driver.top())?.amount shouldBe 0
        val mark = driver.events.size
        driver.bothPass().error shouldBe null
        driver.events.drop(mark).filterIsInstance<DamageDealtEvent>().size shouldBe 0
        driver.getLifeTotal(driver.player2) shouldBe 20
    }

    test("Boulderbranch Golem reads a changed live source power during its entry trigger") {
        val golem = card("Boulderbranch Golem")
        val growth = card("Giant Growth")
        val driver = scenarioDriver(golem, growth)
        driver.giveMana(driver.player1, Color.GREEN, 8)
        val source = driver.cast(golem.name)
        driver.bothPass().error shouldBe null
        val trigger = driver.top()
        val evidence = outcome(golem.name, OutcomeKind.GAIN_LIFE)
        evidence.observeQuantity(driver.state, trigger)?.amount shouldBe 6
        driver.cast(growth.name, source)
        evidence.observeQuantity(driver.state, trigger) shouldBe null
        driver.bothPass().error shouldBe null
        val observed = checkNotNull(evidence.observeQuantity(driver.state, trigger))
        observed.subject shouldBe driver.state.objectRef(source)
        observed.checkpoint shouldBe QuantityCheckpoint.CURRENT_PROJECTED
        observed.amount shouldBe 9
        driver.bothPass().error shouldBe null
        driver.getLifeTotal(driver.player1) shouldBe 29
    }

    test("Righteous Valkyrie measures the entering creature rather than the ability source") {
        val source = card("Righteous Valkyrie")
        val newcomer = card("Youthful Valkyrie")
        val driver = scenarioDriver(source, newcomer)
        val granter = driver.putCreatureOnBattlefield(driver.player1, source.name)
        driver.giveMana(driver.player1, Color.WHITE, 2)
        val entrant = driver.cast(newcomer.name)
        driver.bothPass().error shouldBe null
        val evidence = outcome(source.name, OutcomeKind.GAIN_LIFE)
        val observed = checkNotNull(evidence.observeQuantity(driver.state, driver.top()))
        observed.subject shouldBe driver.state.objectRef(entrant)
        (observed.subject != driver.state.objectRef(granter)) shouldBe true
        observed.amount shouldBe 3
        driver.bothPass().error shouldBe null
        driver.getLifeTotal(driver.player1) shouldBe 23
    }

    test("Wall of Hope and Sanguine Bond consume the exact native damage and life gain captures") {
        val wall = card("Wall of Hope")
        val bond = card("Sanguine Bond")
        val shock = card("Shock")
        val driver = scenarioDriver(wall, bond, shock)
        val creature = driver.putCreatureOnBattlefield(driver.player1, wall.name)
        driver.putPermanentOnBattlefield(driver.player1, bond.name)
        driver.giveMana(driver.player1, Color.RED)
        driver.cast(shock.name, creature)
        driver.bothPass().error shouldBe null
        val damage = outcome(wall.name, OutcomeKind.GAIN_LIFE)
        val loss = outcome(bond.name, OutcomeKind.LOSE_LIFE)
        loss.observeQuantity(driver.state, driver.top()) shouldBe null
        damage.observeQuantity(driver.state, driver.top())?.amount shouldBe 2
        driver.bothPass().error shouldBe null
        driver.getLifeTotal(driver.player1) shouldBe 22
        driver.chooseTriggerPlayer()
        val observed = checkNotNull(loss.observeQuantity(driver.state, driver.top()))
        observed.checkpoint shouldBe QuantityCheckpoint.CAPTURED_EVENT
        observed.amount shouldBe 2
        driver.bothPass().error shouldBe null
        driver.getLifeTotal(driver.player2) shouldBe 18
    }

    test("Broodhatch Nantuko can use captured damage to make tokens after the source dies") {
        val creature = card("Broodhatch Nantuko")
        val shock = card("Shock")
        val driver = scenarioDriver(creature, shock)
        val source = driver.putCreatureOnBattlefield(driver.player1, creature.name)
        driver.giveMana(driver.player1, Color.RED)
        driver.cast(shock.name, source)
        driver.resolvePendingActions(accept = true)
        driver.state.getGraveyard(driver.player1).contains(source) shouldBe true
        driver.tokenIds(driver.player1).size shouldBe 2
    }

    test("All Will Be One consumes the native counter placement amount") {
        val enchantment = card("All Will Be One")
        val counters = card("Earthen Arms")
        val driver = scenarioDriver(enchantment, counters)
        driver.putPermanentOnBattlefield(driver.player1, enchantment.name)
        val target = driver.putCreatureOnBattlefield(driver.player1, "Hill Giant")
        driver.giveMana(driver.player1, Color.GREEN, 2)
        driver.cast(counters.name, target)
        driver.bothPass().error shouldBe null
        driver.chooseTriggerPlayer()
        val evidence = outcome(enchantment.name, OutcomeKind.DEAL_PLAYER_DAMAGE)
        evidence.quantityEvidence?.measure shouldBe QuantityMeasure.COUNTERS_PLACED
        evidence.observeQuantity(driver.state, driver.top())?.amount shouldBe 2
        driver.bothPass().error shouldBe null
        driver.getLifeTotal(driver.player2) shouldBe 18
    }
})
