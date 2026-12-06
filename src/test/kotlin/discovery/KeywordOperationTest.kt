package dev.mtg.assistant

import com.wingedsheep.engine.core.ActivateAbility
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.core.Step
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class KeywordOperationTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun extract(name: String) = PathwayExtractor().extract(listOf(card(name)))
    fun operations(name: String) = extract(name).actions.flatMap { it.keywordOperations }

    test("source hashes and native operation paths remain bound to their owning action") {
        val project = Path.of(System.getProperty("assistant.projectRoot"))
        val engine = System.getenv("ARGENTUM_ENGINE_DIR")?.let(Path::of) ?: project.parent.resolve("argentum-engine")
        val receipt = reportJson.parseToJsonElement(Files.readString(project.resolve(
            "src/test/resources/regression/native-keyword-operation-sources.json"))).jsonObject
        for ((name, raw) in receipt.getValue("cases").jsonObject) {
            val source = raw.jsonObject
            val native = Files.readString(engine.resolve(source.getValue("nativePath").jsonPrimitive.content)).replace("\r\n", "\n")
            val hash = MessageDigest.getInstance("SHA-256").digest(native.toByteArray()).joinToString("") { "%02x".format(it) }
            hash shouldBe source.getValue("nativeLfSha256").jsonPrimitive.content
            operations(name).any { it.path.startsWith(source.getValue("loopPath").jsonPrimitive.content) } shouldBe true
        }
    }

    test("grants, removals, native duration and group membership are independent") {
        val haste = operations("Expedite").single()
        haste.change shouldBe KeywordChange.GRANT
        haste.nativeKeyword shouldBe "HASTE"
        haste.recipient shouldBe KeywordRecipient.ANNOUNCED_TARGET
        haste.expiry shouldBe KeywordExpiry.TURN_CLEANUP
        haste.completeStructure() shouldBe true
        val removal = extract("Shadowspear").actions.single { it.keywordOperations.size == 2 }
        removal.keywordOperations.map { it.nativeKeyword }.toSet() shouldBe setOf("HEXPROOF", "INDESTRUCTIBLE")
        removal.keywordOperations.all { op ->
            op.change == KeywordChange.REMOVE && op.recipient == KeywordRecipient.BATTLEFIELD_GROUP &&
                op.completeStructure() && removal.groupOperationRecipients.any { it.id == op.groupRecipientId }
        } shouldBe true
        val spire = operations("Restless Spire").single()
        spire.nativeKeyword shouldBe "FIRST_STRIKE"
        spire.recipient shouldBe KeywordRecipient.SOURCE
        spire.ongoingConditionPath shouldBe "${spire.path}.condition"
        spire.completeStructure() shouldBe false
        val quick = operations("Quick Draw").filter { it.change == KeywordChange.REMOVE }
        quick.size shouldBe 2
        quick.all { it.recipient == KeywordRecipient.UNRESOLVED } shouldBe true
        val serialized = reportJson.encodeToJsonElement(ActionEvidence.serializer(), removal).jsonObject
        reportJson.decodeFromJsonElement(ActionEvidence.serializer(), serialized) shouldBe removal
        reportJson.decodeFromJsonElement(ActionEvidence.serializer(), JsonObject(serialized - "keywordOperations"))
            .keywordOperations shouldBe emptyList()
    }

    test("Expedite affects the announced creature, draws separately and expires at cleanup") {
        val spell = card("Expedite")
        val creature = card("Hill Giant")
        val game = scenarioDriver(spell, creature)
        val p = game.player1
        val foe = game.player2
        val chosen = game.putPermanentOnBattlefield(foe, creature.name)
        val untouched = game.putPermanentOnBattlefield(foe, creature.name)
        val hand = game.putCardInHand(p, spell.name)
        val before = game.getHand(p).size
        val ref = game.state.objectRef(chosen)
        game.giveMana(p, Color.RED)
        game.castSpell(p, hand, listOf(chosen)).error shouldBe null
        game.resolvePendingActions()
        game.getHand(p).size shouldBe before
        game.state.objectRef(chosen) shouldBe ref
        game.state.projectedState.hasKeyword(chosen, Keyword.HASTE) shouldBe true
        game.state.projectedState.hasKeyword(untouched, Keyword.HASTE) shouldBe false
        game.passPriorityUntil(Step.PRECOMBAT_MAIN, foe)
        game.state.projectedState.hasKeyword(chosen, Keyword.HASTE) shouldBe false
    }

    test("a renewed creature does not inherit the pending selection from Mighty Leap") {
        val leap = card("Mighty Leap")
        val blink = card("Cloudshift")
        val creature = card("Hill Giant")
        val game = scenarioDriver(leap, blink, creature)
        val p = game.player1
        val recipient = game.putPermanentOnBattlefield(p, creature.name)
        val original = checkNotNull(game.state.objectRef(recipient))
        game.giveMana(p, Color.WHITE, 3)
        val first = game.putCardInHand(p, leap.name)
        game.castSpell(p, first, listOf(recipient)).error shouldBe null
        val second = game.putCardInHand(p, blink.name)
        game.castSpell(p, second, listOf(recipient)).error shouldBe null
        game.resolvePendingActions()
        val renewed = checkNotNull(game.state.objectRef(recipient))
        (renewed.generation > original.generation) shouldBe true
        game.state.projectedState.hasKeyword(recipient, Keyword.FLYING) shouldBe false
    }

    test("Archangel Avacyn grants indestructible through its native entry trigger") {
        val avacyn = card("Archangel Avacyn")
        val creature = card("Hill Giant")
        val game = scenarioDriver(avacyn, creature)
        val p = game.player1
        val own = game.putPermanentOnBattlefield(p, creature.name)
        val opposing = game.putPermanentOnBattlefield(game.player2, creature.name)
        game.giveMana(p, Color.WHITE, 5)
        val cardInHand = game.putCardInHand(p, avacyn.name)
        game.castSpell(p, cardInHand).error shouldBe null
        game.bothPass().error shouldBe null
        game.stackSize shouldBe 1
        game.state.projectedState.hasKeyword(own, Keyword.INDESTRUCTIBLE) shouldBe false
        game.resolvePendingActions()
        listOf(own, cardInHand).forEach { game.state.projectedState.hasKeyword(it, Keyword.INDESTRUCTIBLE) shouldBe true }
        game.state.projectedState.hasKeyword(opposing, Keyword.INDESTRUCTIBLE) shouldBe false
    }

    test("Bitter Reunion's paid sacrifice gives haste only to creatures present at resolution") {
        val reunion = card("Bitter Reunion")
        val creature = card("Hill Giant")
        val game = scenarioDriver(reunion, creature)
        val p = game.player1
        val source = game.putPermanentOnBattlefield(p, reunion.name)
        val member = game.putPermanentOnBattlefield(p, creature.name)
        val opponent = game.putPermanentOnBattlefield(game.player2, creature.name)
        val land = game.putPermanentOnBattlefield(p, "Forest")
        game.giveColorlessMana(p, 1)
        game.submit(ActivateAbility(p, source, reunion.script.activatedAbilities.single().id)).error shouldBe null
        (source in game.getGraveyard(p)) shouldBe true
        game.resolvePendingActions()
        val late = game.putPermanentOnBattlefield(p, creature.name)
        game.state.projectedState.hasKeyword(member, Keyword.HASTE) shouldBe true
        listOf(opponent, late, land).forEach { game.state.projectedState.hasKeyword(it, Keyword.HASTE) shouldBe false }
    }

    test("Shadowspear removes an intrinsic keyword from an opposing noncreature until cleanup") {
        val spear = card("Shadowspear")
        val indestructible = card("Darksteel Ingot")
        val game = scenarioDriver(spear, indestructible)
        val p = game.player1
        val foe = game.player2
        val source = game.putPermanentOnBattlefield(p, spear.name)
        val own = game.putPermanentOnBattlefield(p, indestructible.name)
        val member = game.putPermanentOnBattlefield(foe, indestructible.name)
        game.state.projectedState.isCreature(member) shouldBe false
        game.state.projectedState.hasKeyword(member, Keyword.INDESTRUCTIBLE) shouldBe true
        game.giveColorlessMana(p, 1)
        game.submit(ActivateAbility(p, source, spear.script.activatedAbilities.first().id)).error shouldBe null
        game.resolvePendingActions()
        game.state.projectedState.hasKeyword(member, Keyword.INDESTRUCTIBLE) shouldBe false
        game.state.projectedState.hasKeyword(own, Keyword.INDESTRUCTIBLE) shouldBe true
        game.passPriorityUntil(Step.PRECOMBAT_MAIN, foe)
        game.state.projectedState.hasKeyword(member, Keyword.INDESTRUCTIBLE) shouldBe true
    }
})
