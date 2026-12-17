package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.research.*
import dev.mtg.assistant.scenarioDriver
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class CommanderResistanceTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("a native paired block trades creatures while the other blocker survives") {
        val driver = scenarioDriver(*listOf("Grizzly Bears", "Goblin Piker", "Horned Turtle").map(catalog.registry::requireCard).toTypedArray())
        val focal = checkNotNull(driver.activePlayer)
        val shell = driver.getOpponent(focal)
        val attackers = List(2) { driver.putCreatureOnBattlefield(focal, "Grizzly Bears").also(driver::removeSummoningSickness) }
        val turtle = driver.putCreatureOnBattlefield(shell, "Horned Turtle")
        val piker = driver.putCreatureOnBattlefield(shell, "Goblin Piker")
        driver.passPriorityUntil(Step.DECLARE_ATTACKERS)
        driver.declareAttackers(focal, attackers, shell).error shouldBe null
        driver.passPriorityUntil(Step.DECLARE_BLOCKERS)
        val boundary = driver.state
        val processor = ActionProcessor(driver.services, computeUndo = false)
        val offer = driver.services.legalActionEnumerator.enumerate(boundary, shell).single { it.action is DeclareBlockers }
        val selected = chooseResistanceBlocks(offer, listOf(turtle, piker)) { processor.process(boundary, it).result.error == null }
        selected.blockers.keys shouldBe setOf(turtle, piker)
        selected.blockers.values.flatten().toSet() shouldBe attackers.toSet()

        fun damage(declaration: DeclareBlockers): List<DamageDealtEvent> {
            val declared = processor.process(boundary, declaration).result
            declared.error shouldBe null
            var state = declared.state
            return buildList {
                repeat(12) {
                    val pass = processor.process(state, PassPriority(checkNotNull(state.priorityPlayerId))).result
                    pass.error shouldBe null
                    state = pass.state
                    addAll(pass.events.filterIsInstance<DamageDealtEvent>().filter { it.isCombatDamage })
                    if (isNotEmpty()) return@buildList
                }
            }
        }

        damage(offer.action as DeclareBlockers).filter { it.targetId == shell }.sumOf { it.amount } shouldBe 4
        damage(selected).filter { it.targetId == shell }.sumOf { it.amount } shouldBe 0
        driver.state shouldBe boundary
        driver.declareBlockers(shell, selected.blockers).error shouldBe null
        driver.passPriorityUntil(Step.POSTCOMBAT_MAIN)
        driver.state.logicalZone(piker)?.zoneType shouldBe Zone.GRAVEYARD
        driver.state.logicalZone(selected.blockers.getValue(piker).single())?.zoneType shouldBe Zone.GRAVEYARD
        driver.state.logicalZone(turtle)?.zoneType shouldBe Zone.BATTLEFIELD
    }

    test("matched shell starts preserve native history through deployment and replay both conditions") {
        val path = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/commander-resistance-request.json")
        val request = Json.decodeFromString<CommanderEvaluationRequest>(Files.readString(path)).copy(samples = 2)
        val report = evaluateCommanderDecks(catalog, request, "resistance-test")
        for ((_, cells) in report.cells.groupBy { it.deck }) {
            val (passive, resisting) = cells
            passive.notStarted shouldBe 0
            resisting.notStarted shouldBe 0
            passive.games.zip(resisting.games).forEach { (control, resistance) ->
                val blocked = checkNotNull(resistance.combat)
                val reference = checkNotNull(control.combat)
                val passiveReplay = checkNotNull(control.replay)
                val resistanceReplay = checkNotNull(resistance.replay)
                reference.defendersDeployed shouldBe 0
                reference.stagedBlockAssignments shouldBe 0
                blocked.defendersDeployed shouldBe 2
                blocked.stagedDefenderDeaths + blocked.stagedDefendersOnBattlefieldAtStop shouldBe 2
                passiveReplay.replayed shouldBe true
                resistanceReplay.replayed shouldBe true
                passiveReplay.opening shouldBe resistanceReplay.opening
                val release = checkNotNull(blocked.deployedAt)
                passiveReplay.steps.take(release) shouldBe resistanceReplay.steps.take(release)
                blocked.windowsWithStagedBlock shouldBe resistanceReplay.steps.flatMap { it.events }
                    .filterIsInstance<BlockersDeclaredEvent>().count { it.blockers.isNotEmpty() }
            }
        }
        check(report.cells.flatMap { it.games }.any { (it.combat?.windowsWithStagedBlock ?: 0) > 1 })
    }
})
