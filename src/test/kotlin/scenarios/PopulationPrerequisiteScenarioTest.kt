package dev.mtg.assistant

import com.wingedsheep.engine.core.ActivateAbility
import com.wingedsheep.engine.core.CastSpell
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.engine.state.components.stack.TriggeredAbilityOnStackComponent
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import com.wingedsheep.sdk.core.Color
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PopulationPrerequisiteScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))

    test("a separate Lesson is required at detection and remains required at resolution for draw and life gain") {
        val lesson = card("Environmental Sciences")
        val seer = card("Viscera Seer")
        val crypt = card("Tormod's Crypt")
        for (name in listOf("Dragonfly Swarm", "Walltop Sentries")) {
            val source = card(name)
            for ((ownLesson, removeLesson) in listOf(false to false, true to true, true to false)) {
                val driver = scenarioDriver(source, lesson, seer, crypt)
                val victim = driver.putCreatureOnBattlefield(driver.player1, source.name)
                val outlet = driver.putCreatureOnBattlefield(driver.player1, seer.name)
                val graveyardHate = driver.putPermanentOnBattlefield(driver.player2, crypt.name)
                driver.putCardInGraveyard(if (ownLesson) driver.player1 else driver.player2, lesson.name)
                driver.submit(ActivateAbility(driver.player1, outlet, seer.script.activatedAbilities.single().id,
                    costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(victim)))).error shouldBe null
                val top = checkNotNull(driver.state.getTopOfStack())
                (driver.state.getEntity(top)?.get<TriggeredAbilityOnStackComponent>()?.sourceId == victim) shouldBe ownLesson
                if (removeLesson) {
                    if (driver.priorityPlayer != driver.player2)
                        driver.passPriority(checkNotNull(driver.priorityPlayer)).error shouldBe null
                    driver.submit(ActivateAbility(driver.player2, graveyardHate, crypt.script.activatedAbilities.single().id,
                        listOf(ChosenTarget.Player(driver.player1)))).error shouldBe null
                    driver.bothPass().error shouldBe null
                    driver.state.getTopOfStack() shouldBe top
                }
                val hand = driver.getHand(driver.player1).size
                driver.resolvePendingActions()
                val resolves = ownLesson && !removeLesson
                driver.getHand(driver.player1).size - hand shouldBe if (resolves && name == "Dragonfly Swarm") 1 else 0
                driver.getLifeTotal(driver.player1) shouldBe if (resolves && name == "Walltop Sentries") 22 else 20
            }
        }
    }

    test("Scute Swarm's actual landfall selects the appropriate token branch at five and six lands") {
        val swarm = card("Scute Swarm")
        val bounce = card("Boomerang")
        for ((existing, removeLand, token) in listOf(
            Triple(4, false, "Insect"), Triple(5, false, swarm.name), Triple(5, true, "Insect")
        )) {
            val driver = scenarioDriver(swarm, bounce)
            driver.putCreatureOnBattlefield(driver.player1, swarm.name)
            repeat(existing) { driver.putPermanentOnBattlefield(driver.player1, "Forest") }
            val land = driver.putCardInHand(driver.player1, "Forest")
            driver.playLand(driver.player1, land).error shouldBe null
            if (removeLand) {
                if (driver.priorityPlayer != driver.player2)
                    driver.passPriority(checkNotNull(driver.priorityPlayer)).error shouldBe null
                driver.giveMana(driver.player2, Color.BLUE, 2)
                driver.submit(CastSpell(driver.player2, driver.putCardInHand(driver.player2, bounce.name),
                    listOf(ChosenTarget.Permanent(land)))).error shouldBe null
            }
            driver.resolvePendingActions()
            val id = driver.tokenIds(driver.player1).single()
            driver.state.getEntity(id)?.get<com.wingedsheep.engine.state.components.identity.CardComponent>()
                ?.name?.removeSuffix(" Token") shouldBe token
        }
    }
})
