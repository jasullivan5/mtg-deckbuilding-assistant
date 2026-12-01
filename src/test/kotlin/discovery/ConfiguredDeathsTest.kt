package dev.mtg.assistant

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.engine.core.CastSpell
import com.wingedsheep.engine.core.PaymentStrategy
import com.wingedsheep.engine.core.ZoneChangeEvent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.TriggerBinding
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import dev.mtg.assistant.discovery.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class ConfiguredDeathsTest : FunSpec({
    val commander = "Kenrith, the Returned King"
    val catalog by lazy { Catalog() }
    val population by lazy { discoveryPopulation(catalog, commander) }
    val frozen by lazy {
        checkNotNull(javaClass.getResourceAsStream("/regression/configured-death-sources.json")).bufferedReader().use {
            val receipt = reportJson.parseToJsonElement(it.readText()).jsonObject
            receipt.getValue("cases").jsonObject + receipt.getValue("supplementalCases").jsonObject
        }
    }
    val cohort by lazy { population.eligible.filter { it.name in frozen || it.name in setOf("Murderous Rider", "Wolfbat") } }
    val extraction by lazy { FocusedExtraction.STANDARD.extract(cohort) }
    val generates = DeathContributionMode.GENERATES
    val responds = DeathContributionMode.RESPONDS
    val supplies = DeathContributionMode.SUPPLIES
    fun rows(token: DeathToken, vararg modes: DeathContributionMode): List<ResultEvidence> {
        val configuration = if (modes.isEmpty()) FocusedConfiguration.Deaths(token)
        else FocusedConfiguration.Deaths(token, modes.toSet())
        return evaluateFocused(catalog, population, cohort, configuration.family.id,
            scopedEvidence = true, extracted = extraction, configuration = configuration).results
    }

    test("frozen source hashes refer to the maintained native definitions") {
        val engine = Path.of(System.getProperty("assistant.projectRoot")).parent.resolve("argentum-engine")
        frozen.values.forEach { case ->
            val source = case.jsonObject
            val native = Files.readString(engine.resolve(source.getValue("nativePath").jsonPrimitive.content)).replace("\r\n", "\n")
            MessageDigest.getInstance("SHA-256").digest(native.toByteArray()).joinToString("") { "%02x".format(it) } shouldBe
                source.getValue("nativeLfSha256").jsonPrimitive.content
        }
    }

    test("typed death objectives round trip and use canonical mode sets without aliasing legacy death") {
        fun term(config: FocusedConfiguration.Deaths) = CompositionTerm(CompositionRole.INCLUDE, CompositionComponent.Configured(config))
        val first = FocusedConfiguration.Deaths(DeathToken.NONTOKEN, linkedSetOf(generates, responds))
        val reordered = first.copy(modes = linkedSetOf(responds, generates))
        first.key shouldBe reordered.key
        val expression = CompositionRequest(commander, listOf(term(first),
            CompositionTerm(CompositionRole.REQUIRE, CompositionComponent.Focused(FocusedObjective.DEATHS))))
        expression.validate()
        reportJson.decodeFromString<CompositionRequest>(reportJson.encodeToString(expression)) shouldBe expression
        shouldThrow<IllegalArgumentException> { expression.copy(terms = listOf(term(first), term(reordered))).validate() }
        shouldThrow<IllegalArgumentException> { first.copy(modes = emptySet()) }
    }

    test("generation supports ordinary compatible destruction and preserves opposing and self restrictions") {
        val token = rows(DeathToken.TOKEN, generates)
        token.any { it.card == "Viscera Seer" && it.operation == "SACRIFICE" && it.verdict == Verdict.MATCH } shouldBe true
        token.any { it.card == "Go for the Throat" && it.operation == "DESTROY" && it.verdict == Verdict.MATCH } shouldBe true
        token.filter { it.card == "Mogg Fanatic" && it.operation == "SACRIFICE" }.single().verdict shouldBe Verdict.NO_MATCH
        token.filter { it.card == "Dictate of Erebos" && it.operation == "SACRIFICE" }.single().verdict shouldBe Verdict.NO_MATCH
        token.single { it.card == "Murderous Rider" && it.operation == "DESTROY" }.let {
            it.verdict shouldBe Verdict.MATCH
            it.face shouldBe "front.cardFaces[0]:Swift End"
        }
        rows(DeathToken.NONTOKEN, generates).single {
            it.card == "Mogg Fanatic" && it.operation == "SACRIFICE"
        }.verdict shouldBe Verdict.MATCH
    }

    test("response preserves token filters, independent trigger operations, and historical separation") {
        val token = rows(DeathToken.TOKEN, responds)
        val nontoken = rows(DeathToken.NONTOKEN, responds)
        token.none { it.card == "Grim Haruspex" && it.verdict == Verdict.MATCH } shouldBe true
        nontoken.any { it.card == "Grim Haruspex" && it.verdict == Verdict.MATCH && it.eventOutcome?.event?.binding == TriggerBinding.OTHER } shouldBe true
        token.none { it.card == "Doomed Dissenter" && it.verdict == Verdict.MATCH } shouldBe true
        nontoken.any { it.card == "Doomed Dissenter" && it.verdict == Verdict.MATCH && it.eventOutcome?.event?.binding == TriggerBinding.SELF } shouldBe true
        token.filter { it.card == "Zulaport Cutthroat" && it.verdict == Verdict.MATCH }.map { it.operation }.toSet() shouldBe
            setOf("LOSE_LIFE", "GAIN_LIFE")
        token.any { it.card == "Nadier's Nightblade" && it.verdict == Verdict.MATCH } shouldBe true
        nontoken.none { it.card == "Nadier's Nightblade" && it.verdict == Verdict.MATCH } shouldBe true
        nontoken.none { it.card == "Tragic Slip" } shouldBe true
    }

    test("multiple modes expose independent rows, with no double counting of intrinsic original returns") {
        val all = rows(DeathToken.ANY)
        all shouldBe rows(DeathToken.ANY, generates) + rows(DeathToken.ANY, responds) + rows(DeathToken.ANY, supplies)
        fun matches(name: String) = all.filter { it.card == name && it.verdict == Verdict.MATCH }
        matches("Doomed Dissenter").mapNotNull { it.deathContribution?.mode }.toSet() shouldBe setOf(responds, supplies)
        matches("Liliana, Dreadhorde General").mapNotNull { it.deathContribution?.mode }.toSet() shouldBe setOf(generates, responds, supplies)
        matches("Reassembling Skeleton").single().branch shouldBe Contribution.INTRINSIC_CREATURE_INPUT
        matches("Reanimate").single().branch shouldBe Contribution.REANIMATE_OWN_CREATURE
        all.none { it.card == "Walking Corpse" } shouldBe true
        reportJson.decodeFromString<ResultEvidence>(reportJson.encodeToString(matches("Reanimate").single())) shouldBe
            matches("Reanimate").single()
    }

    test("one subject must satisfy each conjunction and a complete controller branch") {
        val creature = GameObjectFilter.Creature
        val token = creature.copy(cardPredicates = creature.cardPredicates + CardPredicate.IsToken)
        val nontoken = creature.copy(cardPredicates = creature.cardPredicates + CardPredicate.IsNontoken)
        val contradictory = token.copy(cardPredicates = token.cardPredicates + CardPredicate.IsNontoken)
        fun evaluate(filter: GameObjectFilter, status: DeathToken) = configuredDeathTrigger(
            EventContext(EventPattern.ZoneChangeEvent(from = Zone.BATTLEFIELD, to = Zone.GRAVEYARD, filter = filter),
                TriggerBinding.ANY, setOf(Zone.BATTLEFIELD), true, JsonNull, Verdict.MATCH, emptyList()), status).verdict
        evaluate(contradictory, DeathToken.ANY) shouldBe Verdict.NO_MATCH
        val split = GameObjectFilter(anyOf = listOf(token.opponentControls(), nontoken.youControl()))
        evaluate(split, DeathToken.TOKEN) shouldBe Verdict.NO_MATCH
        evaluate(split, DeathToken.NONTOKEN) shouldBe Verdict.MATCH
        evaluate(split, DeathToken.ANY) shouldBe Verdict.MATCH
    }

    test("native destruction can generate the death of our own creature") {
        val removal = catalog.card("Go for the Throat")!!
        val creature = catalog.card("Walking Corpse")!!
        val game = scenarioDriver(removal, creature)
        val player = game.player1
        val target = game.putCreatureOnBattlefield(player, creature.name)
        val spell = game.putCardInHand(player, removal.name)
        game.giveMana(player, Color.BLACK, 2)
        val mark = game.events.size
        game.submit(CastSpell(player, spell, listOf(ChosenTarget.Permanent(target)),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        game.resolvePendingActions()
        val departure = game.events.drop(mark).filterIsInstance<ZoneChangeEvent>().single { it.entityId == target }
        departure.fromZone shouldBe Zone.BATTLEFIELD
        departure.toZone shouldBe Zone.GRAVEYARD
        departure.lastKnown?.controllerId shouldBe player
        departure.lastKnown?.wasToken shouldBe false
        (departure.oldObject != departure.newObject) shouldBe true
    }

    test("existing finality evidence keeps intrinsic original input supply unresolved") {
        val wolfbat = rows(DeathToken.NONTOKEN, supplies).single { it.card == "Wolfbat" }
        wolfbat.verdict shouldBe Verdict.UNKNOWN
        wolfbat.selfReturn?.limits?.any { it.kind == "DEATH_REPLACEMENT" } shouldBe true
    }
})
