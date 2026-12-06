package dev.mtg.assistant

import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Keyword
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.explain
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class KeywordModificationTest : FunSpec({
    val catalog by lazy { Catalog() }
    val commander = "Kenrith, the Returned King"
    val population by lazy { discoveryPopulation(catalog, commander) }
    fun card(name: String) = checkNotNull(catalog.card(name)) { name }
    val controls = setOf("Expedite", "Bitter Reunion", "Archangel Avacyn", "Mighty Leap", "Shadowspear", "Restless Spire",
        "Quick Draw", "Levitation", "Winged Sliver", "Goblin Chieftain", "Gravity Sphere", "Radjan Spirit",
        "Starforged Sword", "Short Circuit", "Air Elemental")
    val cohort by lazy { population.eligible.filter { it.name in controls } }
    val extraction by lazy { PathwayExtractor(inspectKeywordRecipients = true).extract(cohort) }
    val defaults = FocusedConfiguration.Keywords()
    fun report(configuration: FocusedConfiguration.Keywords = defaults) =
        evaluateFocused(catalog, population, cohort, KEYWORD_OBJECTIVE, scopedEvidence = true,
            extracted = extraction, configuration = configuration)
    fun verdict(configuration: FocusedConfiguration.Keywords, name: String) =
        any(report(configuration).results.filter { it.card == name }.map { it.verdict })
    fun term(configuration: FocusedConfiguration.Keywords, role: CompositionRole = CompositionRole.INCLUDE) =
        CompositionTerm(role, CompositionComponent.Configured(configuration))

    test("keyword choices and canonical configuration preserve exact identities") {
        reportJson.decodeFromString<FocusedConfiguration>("""{"type":"keywords"}""") shouldBe defaults
        val other = listOf(defaults.copy(capability = Keyword.HASTE), defaults.copy(modification = KeywordChange.REMOVE),
            defaults.copy(duration = ModificationDuration.ONGOING), defaults.copy(recipient = ModificationRecipient.OPPOSING))
        (other + defaults).map { it.key }.distinct().size shouldBe 5
        objectiveKeywords shouldContain Keyword.HEXPROOF
        (Keyword.WARD in objectiveKeywords) shouldBe false
        shouldThrow<IllegalArgumentException> {
            reportJson.decodeFromString<FocusedConfiguration>("""{"type":"keywords","capability":"WARD"}""")
        }
        shouldThrow<IllegalArgumentException> {
            reportJson.decodeFromString<FocusedConfiguration>("""{"type":"keywords","capability":"CANT_BE_BLOCKED"}""")
        }
        val request = CompositionRequest(commander, listOf(term(defaults), term(other[1], CompositionRole.EXCLUDE)))
        reportJson.decodeFromString<CompositionRequest>(reportJson.encodeToString(request)) shouldBe request
        request.validate()
        shouldThrow<IllegalArgumentException> {
            request.copy(terms = listOf(term(defaults), term(defaults.copy(), CompositionRole.REQUIRE))).validate()
        }
    }

    test("temporary and ongoing grants retain different checkpoints and bounded recipients") {
        cohort.map { it.name }.toSet() shouldBe controls
        val permanent = defaults.copy(duration = ModificationDuration.ONGOING)
        val turn = defaults.copy(duration = ModificationDuration.END_OF_TURN)
        verdict(turn, "Mighty Leap") shouldBe Verdict.MATCH
        verdict(permanent, "Mighty Leap") shouldBe Verdict.NO_MATCH
        verdict(turn, "Levitation") shouldBe Verdict.NO_MATCH
        verdict(permanent, "Levitation") shouldBe Verdict.MATCH
        verdict(permanent.copy(recipient = ModificationRecipient.OPPOSING), "Levitation") shouldBe Verdict.NO_MATCH
        verdict(permanent.copy(recipient = ModificationRecipient.OPPOSING), "Winged Sliver") shouldBe Verdict.MATCH
        val haste = permanent.copy(capability = Keyword.HASTE)
        val chief = report(haste).results.single { it.card == "Goblin Chieftain" && it.verdict == Verdict.MATCH }
        chief.keywordOperation?.applicationCheckpoint shouldBe KeywordCheckpoint.STATIC_WHILE_ACTIVE
        chief.affectedScope shouldContain "Goblin"
        chief.affectedScope shouldContain "except the source"
        report().results.none { it.card == "Air Elemental" } shouldBe true
        val expedite = turn.copy(capability = Keyword.HASTE, recipient = ModificationRecipient.OPPOSING)
        verdict(expedite, "Expedite") shouldBe Verdict.MATCH
        verdict(expedite, "Bitter Reunion") shouldBe Verdict.NO_MATCH
        val reunion = report(expedite.copy(recipient = ModificationRecipient.CONTROLLED))
            .results.single { it.card == "Bitter Reunion" && it.verdict == Verdict.MATCH }
        explain(reunion).requirements.joinToString().lowercase() shouldContain "sacrifice"
        verdict(turn.copy(capability = Keyword.INDESTRUCTIBLE), "Archangel Avacyn") shouldBe Verdict.MATCH
    }

    test("removal and independent keyword paths cannot borrow identity or duration") {
        val remove = defaults.copy(modification = KeywordChange.REMOVE, recipient = ModificationRecipient.OPPOSING)
        verdict(remove.copy(duration = ModificationDuration.ONGOING), "Gravity Sphere") shouldBe Verdict.MATCH
        verdict(remove.copy(duration = ModificationDuration.END_OF_TURN), "Radjan Spirit") shouldBe Verdict.MATCH
        verdict(remove, "Starforged Sword") shouldBe Verdict.UNKNOWN
        verdict(remove, "Short Circuit") shouldBe Verdict.UNKNOWN
        val hexproof = remove.copy(capability = Keyword.HEXPROOF, duration = ModificationDuration.END_OF_TURN)
        verdict(hexproof, "Shadowspear") shouldBe Verdict.MATCH
        verdict(hexproof.copy(recipient = ModificationRecipient.CONTROLLED), "Shadowspear") shouldBe Verdict.NO_MATCH
        verdict(remove.copy(capability = Keyword.LIFELINK, duration = ModificationDuration.ONGOING), "Shadowspear") shouldBe Verdict.NO_MATCH
        val row = report(hexproof).results.single { it.card == "Shadowspear" && it.verdict == Verdict.MATCH }
        row.nativeOperation.jsonObject.getValue("keyword").jsonPrimitive.content shouldBe "HEXPROOF"
        row.keywordOperation?.change shouldBe KeywordChange.REMOVE
        explain(row).requirements.joinToString() shouldContain "needs to have hexproof"
'        verdict(hexproof.copy(recipient = ModificationRecipient.ANY), "Quick Draw") shouldBe Verdict.NO_MATCH
        verdict(hexproof.copy(capability = Keyword.FIRST_STRIKE, recipient = ModificationRecipient.ANY), "Quick Draw") shouldBe Verdict.UNKNOWN'
        val spire = report(defaults.copy(capability = Keyword.FIRST_STRIKE)).results.single { it.card == "Restless Spire" }
        spire.verdict shouldBe Verdict.UNKNOWN
        spire.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.stage }.toSet() shouldBe
            setOf("keyword-recipient", "keyword-active-condition")
    }

    test("the additional controls retain exact native source hashes") {
        val project = Path.of(System.getProperty("assistant.projectRoot"))
        val engine = System.getenv("ARGENTUM_ENGINE_DIR")?.let(Path::of) ?: project.parent.resolve("argentum-engine")
        val receipt = reportJson.parseToJsonElement(Files.readString(project.resolve(
            "src/test/resources/regression/configured-keyword-sources.json"))).jsonObject
        for (raw in receipt.getValue("controls").jsonArray) {
            val source = raw.jsonObject
            val native = Files.readString(engine.resolve(source.getValue("nativeSource").jsonPrimitive.content)).replace("\r\n", "\n")
            val hash = MessageDigest.getInstance("SHA-256").digest(native.toByteArray()).joinToString("") { "%02x".format(it) }
            hash shouldBe source.getValue("nativeSha256").jsonPrimitive.content
        }
    }

    test("an ongoing grant follows later entrants under its controller and expires with its source") {
        val levitation = card("Levitation")
        val creature = card("Hill Giant")
        val disenchant = card("Disenchant")
        val game = scenarioDriver(levitation, creature, disenchant)
        val me = game.player1
        val own = game.putPermanentOnBattlefield(me, creature.name)
        val foe = game.putPermanentOnBattlefield(game.player2, creature.name)
        game.state.projectedState.hasKeyword(own, Keyword.FLYING) shouldBe false
        val source = game.putPermanentOnBattlefield(me, levitation.name)
        val late = game.putPermanentOnBattlefield(me, creature.name)
        listOf(own, late).forEach { game.state.projectedState.hasKeyword(it, Keyword.FLYING) shouldBe true }
        game.state.projectedState.hasKeyword(foe, Keyword.FLYING) shouldBe false

        game.giveMana(me, Color.WHITE, 2)
        game.castSpell(me, game.putCardInHand(me, disenchant.name), listOf(source)).error shouldBe null
        game.resolvePendingActions()
        listOf(own, late).forEach { game.state.projectedState.hasKeyword(it, Keyword.FLYING) shouldBe false }
    }

    test("ongoing removal suppresses intrinsic flying for both controllers while the source is active") {
        val sphere = card("Gravity Sphere")
        val flyer = card("Air Elemental")
        val game = scenarioDriver(sphere, flyer)
        val mine = game.putPermanentOnBattlefield(game.player1, flyer.name)
        val yours = game.putPermanentOnBattlefield(game.player2, flyer.name)
        listOf(mine, yours).forEach { game.state.projectedState.hasKeyword(it, Keyword.FLYING) shouldBe true }
        game.putPermanentOnBattlefield(game.player1, sphere.name)
        listOf(mine, yours).forEach { game.state.projectedState.hasKeyword(it, Keyword.FLYING) shouldBe false }
    }
})
