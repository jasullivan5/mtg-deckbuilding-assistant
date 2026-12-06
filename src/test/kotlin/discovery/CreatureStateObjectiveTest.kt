package dev.mtg.assistant

import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.conditions.Exists
import com.wingedsheep.sdk.scripting.references.Player
import dev.mtg.assistant.discovery.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class CreatureStateObjectiveTest : FunSpec({
    val catalog by lazy { Catalog() }
    val commander = "Kenrith, the Returned King"
    val population by lazy { discoveryPopulation(catalog, commander) }
    val cohortNames = setOf("Call of the Herd", "Raise the Alarm", "Rampaging Baloths", "Reanimate", "Bloodghast",
        "Giant Growth", "Travel Preparations", "Flamewake Phoenix", "Garruk's Uprising", "Garruk's Packleader",
        "Temur Battle Rage", "Craw Wurm", "Hunted Horror", "Might of the Masses", "Steel Overseer", "Goblin Chieftain")
    val cohort by lazy { population.eligible.filter { it.name in cohortNames } }
    val extraction by lazy { FocusedExtraction.COUNTERS.extract(cohort, inspectCharacteristicStates = true) }
    fun card(name: String) = checkNotNull(catalog.card(name))
    val defaults = FocusedConfiguration.CreatureState()
    fun report(threshold: Int, mode: CharacteristicStateMode, stat: Characteristic = Characteristic.POWER) =
        evaluateFocused(catalog, population, cohort, CREATURE_STATE_OBJECTIVE, scopedEvidence = true, extracted = extraction,
            configuration = FocusedConfiguration.CreatureState(stat, threshold, setOf(mode))).results.groupBy { it.card }
    val contributes = CharacteristicStateMode.CONTRIBUTES
    val depends = CharacteristicStateMode.DEPENDS
    fun verdict(rows: Map<String, List<ResultEvidence>>, name: String) = any(rows.getValue(name).map { it.verdict })

    test("thresholds and contribution modes validate and have stable canonical identity") {
        reportJson.decodeFromString<FocusedConfiguration>("""{"type":"creature-state"}""") shouldBe defaults
        val reversed = defaults.copy(modes = linkedSetOf(depends, contributes))
        reversed.key shouldBe defaults.key
        val variants = listOf(defaults.copy(threshold = 6), defaults.copy(characteristic = Characteristic.TOUGHNESS),
            defaults.copy(modes = setOf(depends)), defaults.copy(modes = setOf(contributes)))
        (variants + defaults).map { it.key }.distinct().size shouldBe 5
        for (value in listOf(0, 13)) shouldThrow<IllegalArgumentException> { defaults.copy(threshold = value) }
        shouldThrow<IllegalArgumentException> { defaults.copy(modes = emptySet()) }
        val request = CompositionRequest(commander, listOf(CompositionTerm(CompositionRole.INCLUDE, CompositionComponent.Configured(defaults))))
        reportJson.decodeFromString<CompositionRequest>(reportJson.encodeToString(request)) shouldBe request
    }

    test("one token or returning creature must have a sufficient fixed characteristic under your control") {
        cohort.map { it.name }.toSet() shouldBe cohortNames
        val three = report(3, contributes)
        val four = report(4, contributes)
        val six = report(6, contributes)
        verdict(three, "Call of the Herd") shouldBe Verdict.MATCH
        verdict(four, "Call of the Herd") shouldBe Verdict.NO_MATCH
        verdict(four, "Raise the Alarm") shouldBe Verdict.NO_MATCH
        verdict(four, "Rampaging Baloths") shouldBe Verdict.MATCH
        verdict(six, "Rampaging Baloths") shouldBe Verdict.NO_MATCH
        verdict(three, "Hunted Horror") shouldBe Verdict.NO_MATCH
        verdict(four, "Reanimate") shouldBe Verdict.MATCH
        verdict(six, "Reanimate") shouldBe Verdict.MATCH
        verdict(four, "Bloodghast") shouldBe Verdict.NO_MATCH
        four["Craw Wurm"] shouldBe null
        verdict(report(3, contributes, Characteristic.TOUGHNESS), "Call of the Herd") shouldBe Verdict.MATCH
    }

    test("fixed boosts and counters witness the same creature crossing from below the threshold") {
        val four = report(4, contributes)
        for (name in listOf("Giant Growth", "Travel Preparations", "Steel Overseer", "Goblin Chieftain")) {
            val row = four.getValue(name).first { it.verdict == Verdict.MATCH }
            val witness = checkNotNull(row.creatureState?.witness)
            (witness.startingValue < 4) shouldBe true
            (witness.startingValue + checkNotNull(witness.assumedIncrease) >= 4) shouldBe true
            if (name == "Goblin Chieftain") (witness.example != name) shouldBe true
        }
        verdict(four, "Might of the Masses") shouldBe Verdict.UNKNOWN
        val six = report(6, contributes)
        verdict(six, "Giant Growth") shouldBe Verdict.MATCH
    }

    test("existence and entrant checks preserve different checkpoints and native minimum implication") {
        val three = report(3, depends)
        val four = report(4, depends)
        val six = report(6, depends)
        verdict(three, "Garruk's Packleader") shouldBe Verdict.MATCH
        verdict(four, "Garruk's Packleader") shouldBe Verdict.NO_MATCH
        verdict(four, "Flamewake Phoenix") shouldBe Verdict.MATCH
        verdict(six, "Flamewake Phoenix") shouldBe Verdict.NO_MATCH
        val rally = four.getValue("Garruk's Uprising").filter { it.verdict == Verdict.MATCH }
        rally.map { it.creatureState?.checkpoint }.toSet() shouldBe setOf("TRIGGER_AND_RESOLUTION", "TRIGGER_DETECTION")
        rally.map { it.creatureState?.route }.toSet() shouldBe setOf(CreatureStateRoute.EXISTING_CREATURE, CreatureStateRoute.ENTERING_CREATURE)
        val battle = four.getValue("Temur Battle Rage").single { it.verdict == Verdict.MATCH }
        battle.creatureState?.outcomePath.orEmpty() shouldContain ".then"
        battle.creatureState?.checkpoint shouldBe "RESOLUTION_INSTRUCTION"
        verdict(report(4, depends, Characteristic.TOUGHNESS), "Flamewake Phoenix") shouldBe Verdict.NO_MATCH
        val opposing = checkNotNull(existentialCharacteristicDependency(
            Exists(Player.AnOpponent, Zone.BATTLEFIELD, GameObjectFilter.Creature.toughnessAtLeast(5)),
            "action", "condition", "outcome", PopulationCheckpoint.ACTIVATION, emptyList(), Verdict.MATCH))
        catalog.creatureRecipients.evaluate(opposing.scope, Controller.YOU) shouldBe Verdict.NO_MATCH
    }

    test("source receipt hashes preserve the cohort's frozen native definitions") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val engine = System.getenv("ARGENTUM_ENGINE_DIR")?.let(Path::of) ?: root.parent.resolve("argentum-engine")
        val receipt = reportJson.parseToJsonElement(Files.readString(root.resolve(
            "src/test/resources/regression/characteristic-state-sources.json"))).jsonObject
        for (control in receipt.getValue("controls").jsonArray) {
            val data = control.jsonObject
            val source = Files.readString(engine.resolve(data.getValue("nativeSource").jsonPrimitive.content)).replace("\r\n", "\n")
            val hash = MessageDigest.getInstance("SHA-256").digest(source.toByteArray()).joinToString("") { "%02x".format(it) }
            hash shouldBe data.getValue("nativeSha256").jsonPrimitive.content
        }
    }

    test("native pump observes the same controlled creature crossing power four") {
        val elf = card("Llanowar Elves")
        val growth = card("Giant Growth")
        val game = scenarioDriver(elf, growth)
        val me = game.player1
        val target = game.putPermanentOnBattlefield(me, elf.name)
        val original = game.state.objectRef(target)
        game.state.projectedState.getPower(target) shouldBe 1
        game.giveMana(me, Color.GREEN)
        game.castSpell(me, game.putCardInHand(me, growth.name), listOf(target)).error shouldBe null
        game.resolvePendingActions()
        game.state.objectRef(target) shouldBe original
        game.state.projectedState.getPower(target) shouldBe 4
    }

    for (entrant in listOf(false, true)) test("native Uprising threshold uses its exact checkpoint (entrant=$entrant)") {
        val uprising = card("Garruk's Uprising")
        val wurm = card("Craw Wurm")
        val murder = card("Murder")
        val game = scenarioDriver(uprising, wurm, murder)
        val me = game.player1
        val startingHand = game.getHand(me).size
        val target = if (entrant) {
            game.putPermanentOnBattlefield(me, uprising.name)
            game.giveMana(me, Color.GREEN, 6)
            game.putCardInHand(me, wurm.name).also { game.castSpell(me, it).error shouldBe null }
        } else {
            game.giveMana(me, Color.GREEN, 3)
            val held = game.putPermanentOnBattlefield(me, wurm.name)
            game.castSpell(me, game.putCardInHand(me, uprising.name)).error shouldBe null
            held
        }
        game.bothPass().error shouldBe null
        game.stackSize shouldBe 1
        game.state.projectedState.getPower(target) shouldBe 6
        game.giveMana(me, Color.BLACK, 3)
        game.castSpell(me, game.putCardInHand(me, murder.name), listOf(target)).error shouldBe null
        game.resolvePendingActions()
        (target in game.getGraveyard(me)) shouldBe true
        game.getHand(me).size shouldBe startingHand + if (entrant) 1 else 0
    }
})
