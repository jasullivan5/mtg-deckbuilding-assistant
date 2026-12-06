package dev.mtg.assistant

import com.wingedsheep.engine.core.ActivateAbility
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class StatModificationTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun extraction(name: String) = PathwayExtractor().extract(listOf(card(name)))
    fun modifiers(name: String) = extraction(name).facts.filter { it.kind == FactKind.STAT_MODIFICATION }
    fun fact(name: String) = modifiers(name).single()
    fun change(name: String) = checkNotNull(fact(name).statModification)

    test("frozen native paths, source hashes and operation family boundaries") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val engine = System.getenv("ARGENTUM_ENGINE_DIR")?.let(Path::of) ?: root.parent.resolve("argentum-engine")
        val cases = reportJson.parseToJsonElement(Files.readString(root.resolve(
            "src/test/resources/regression/stat-modification-sources.json"))).jsonObject.getValue("cases").jsonObject
        for ((name, raw) in cases) {
            val source = raw.jsonObject
            val content = Files.readString(engine.resolve(source.getValue("nativePath").jsonPrimitive.content))
                .replace("\r\n", "\n")
            MessageDigest.getInstance("SHA-256").digest(content.toByteArray()).joinToString("") { "%02x".format(it) } shouldBe
                source.getValue("nativeLfSha256").jsonPrimitive.content
            val found = modifiers(name)
            if (name in setOf("Steel Overseer", "Turn to Frog")) found shouldBe emptyList()
            else {
                found.single().path.startsWith(source.getValue("declarationRoot").jsonPrimitive.content) shouldBe true
                extraction(name).actions.any { it.id == found.single().actionId } shouldBe true
            }
        }
        val original = fact("Giant Growth")
        val serialized = reportJson.encodeToJsonElement(MechanicalFact.serializer(), original).jsonObject
        reportJson.decodeFromJsonElement(MechanicalFact.serializer(), serialized) shouldBe original
        reportJson.decodeFromJsonElement(MechanicalFact.serializer(), JsonObject(serialized - "statModification"))
            .statModification shouldBe null
    }

    test("prospective objective questions can consume independent signed facts and native recipients") {
        val ourCreatures = FactConstraints(kind = FactKind.STAT_MODIFICATION, creature = true, sourceController = Controller.YOU)
        val opposingCreatures = ourCreatures.copy(sourceController = Controller.OPPONENT)
        fun powerIncrease(name: String) = all(listOf(fact(name).compatible(ourCreatures), change(name).power.increase))
        fun toughnessDecrease(name: String) = all(listOf(fact(name).compatible(opposingCreatures), change(name).toughness.decrease))

        powerIncrease("Giant Growth") shouldBe Verdict.MATCH
        change("Giant Growth").toughness.increase shouldBe Verdict.MATCH
        change("Giant Growth").duration shouldBe StatDuration.TURN_CLEANUP
        toughnessDecrease("Disfigure") shouldBe Verdict.MATCH
        change("Disfigure").power.decrease shouldBe Verdict.MATCH
        powerIncrease("Flowstone Giant") shouldBe Verdict.MATCH
        change("Flowstone Giant").toughness.decrease shouldBe Verdict.MATCH
        toughnessDecrease("Flowstone Giant") shouldBe Verdict.NO_MATCH
        powerIncrease("Castle Embereth") shouldBe Verdict.MATCH
        change("Castle Embereth").recipient shouldBe StatRecipient.BATTLEFIELD_GROUP
        change("Castle Embereth").toughness.bounds shouldBe AmountBounds(0, 0)
        change("Castle Embereth").toughness.increase shouldBe Verdict.NO_MATCH
        change("Castle Embereth").toughness.decrease shouldBe Verdict.NO_MATCH
        fact("Castle Embereth").compatible(opposingCreatures) shouldBe Verdict.NO_MATCH
        powerIncrease("Goblin Chieftain") shouldBe Verdict.UNKNOWN
        fact("Goblin Chieftain").objectFilter shouldBe GameObjectFilter.Creature.withSubtype("Goblin").youControl()
        change("Goblin Chieftain").power.increase shouldBe Verdict.MATCH
        change("Goblin Chieftain").duration shouldBe StatDuration.ONGOING
        change("Goblin Chieftain").excludesSource shouldBe true
        change("Goblin Chieftain").recipient shouldBe StatRecipient.BATTLEFIELD_GROUP
        // The delta answers a modification question while leaving a final threshold state unmeasured.
        change("Giant Growth").power.bounds shouldBe AmountBounds(3, 3)
    }

    test("directional possibility requires a witness beyond an unbounded endpoint") {
        val count = DynamicAmount.AggregateBattlefield(Player.You, GameObjectFilter.Creature)
        val might = change("Might of the Masses").power
        might.bounds shouldBe AmountBounds(0, null)
        might.bounds.positivePotential() shouldBe Verdict.UNKNOWN
        might.increase shouldBe Verdict.MATCH
        might.decrease shouldBe Verdict.NO_MATCH
        might.requiresNonemptyPopulation shouldBe true
        statDirection(DynamicAmount.Multiply(count, -1)).decrease shouldBe Verdict.MATCH
        statDirection(count.copy(player = Player.TargetOpponent)).increase shouldBe Verdict.UNKNOWN
        statDirection(DynamicAmount.XValue).increase shouldBe Verdict.UNKNOWN
        statDirection(DynamicAmount.Multiply(count, 0)).bounds shouldBe AmountBounds(0, 0)
    }

    test("Flowstone Giant changes the two axes independently and expires at native cleanup") {
        val giant = card("Flowstone Giant")
        val game = scenarioDriver(giant)
        val p = game.player1
        val source = game.putPermanentOnBattlefield(p, giant.name)
        val beforePower = game.state.projectedState.getPower(source)
        val beforeToughness = game.state.projectedState.getToughness(source)
        game.giveMana(p, Color.RED)
        game.submit(ActivateAbility(p, source, giant.script.activatedAbilities.single().id)).error shouldBe null
        game.resolvePendingActions()
        game.state.projectedState.getPower(source) shouldBe (checkNotNull(beforePower) + 2)
        game.state.projectedState.getToughness(source) shouldBe (checkNotNull(beforeToughness) - 2)
        game.passPriorityUntil(Step.PRECOMBAT_MAIN, game.player2)
        game.state.projectedState.getPower(source) shouldBe beforePower
        game.state.projectedState.getToughness(source) shouldBe beforeToughness
    }

    test("Might of the Masses uses the caster's population independently of the selected opponent creature") {
        val spell = card("Might of the Masses")
        val creature = card("Hill Giant")
        for (population in listOf(0, 2)) {
            val game = scenarioDriver(spell, creature)
            val p = game.player1
            val target = game.putPermanentOnBattlefield(game.player2, creature.name)
            repeat(population) { game.putPermanentOnBattlefield(p, creature.name) }
            val power = checkNotNull(game.state.projectedState.getPower(target))
            val toughness = checkNotNull(game.state.projectedState.getToughness(target))
            game.giveMana(p, Color.GREEN)
            game.castSpell(p, game.putCardInHand(p, spell.name), listOf(target)).error shouldBe null
            game.resolvePendingActions()
            game.state.projectedState.getPower(target) shouldBe (power + population)
            game.state.projectedState.getToughness(target) shouldBe (toughness + population)
        }
    }

    test("Goblin Chieftain affects other controlled Goblins while it remains active") {
        val chieftain = card("Goblin Chieftain")
        val goblin = card("Mogg Fanatic")
        val game = scenarioDriver(chieftain, goblin)
        val p = game.player1
        val own = game.putPermanentOnBattlefield(p, goblin.name)
        val opposing = game.putPermanentOnBattlefield(game.player2, goblin.name)
        game.giveMana(p, Color.RED, 3)
        val source = game.putCardInHand(p, chieftain.name)
        game.castSpell(p, source).error shouldBe null
        game.resolvePendingActions()
        game.state.projectedState.getPower(own) shouldBe 2
        game.state.projectedState.getPower(opposing) shouldBe 1
        game.state.projectedState.getPower(source) shouldBe 2
        game.passPriorityUntil(Step.PRECOMBAT_MAIN, game.player2)
        game.state.projectedState.getPower(own) shouldBe 2
    }
})
