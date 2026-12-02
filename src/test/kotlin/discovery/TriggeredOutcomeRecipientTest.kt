package dev.mtg.assistant

import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.dsl.Effects
import com.wingedsheep.sdk.dsl.Triggers
import com.wingedsheep.sdk.dsl.card
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class TriggeredOutcomeRecipientTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun outcomes(name: String) = PathwayExtractor().extract(listOf(checkNotNull(catalog.card(name)))).eventOutcomes
    val ourDeath = ZoneEventRequirement(Zone.BATTLEFIELD, Zone.GRAVEYARD, controller = Controller.YOU)

    test("freeze authoritative source controls and verify native definition hashes") {
        val engine = Path.of(System.getProperty("assistant.projectRoot")).parent.resolve("argentum-engine")
        val receipt = checkNotNull(javaClass.getResourceAsStream("/regression/triggered-outcome-recipient-sources.json"))
            .bufferedReader().use { reportJson.parseToJsonElement(it.readText()).jsonObject }
        receipt.getValue("cases").jsonObject.values.forEach {
            val source = it.jsonObject
            val native = Files.readString(engine.resolve(source.getValue("nativePath").jsonPrimitive.content)).replace("\r\n", "\n")
            MessageDigest.getInstance("SHA-256").digest(native.toByteArray()).joinToString("") { "%02x".format(it) } shouldBe
                source.getValue("nativeLfSha256").jsonPrimitive.content
        }
    }

    test("a departure binds last control while an entry follows its own controller checkpoint") {
        val death = outcomes("Archfiend of the Dross").single { it.kind == OutcomeKind.LOSE_LIFE }
        death.playerBinding?.relation shouldBe EventRecipientRelation.TRIGGERING_OBJECT_LAST_CONTROLLER
        death.quantity shouldBe DynamicAmount.Fixed(2)
        eventOperationDecisions(death, ourDeath).first().verdict shouldBe Verdict.NO_MATCH
        all(eventOperationDecisions(death, ourDeath.copy(controller = Controller.OPPONENT)).map { it.verdict }) shouldBe Verdict.MATCH
        val entry = outcomes("Blood Seeker").single()
        entry.playerBinding?.relation shouldBe EventRecipientRelation.TRIGGERING_OBJECT_CONTROLLER_AT_RESOLUTION
        entry.optional shouldBe true
        all(eventOperationDecisions(entry, ZoneEventRequirement(to = Zone.BATTLEFIELD, controller = Controller.OPPONENT)).map { it.verdict }) shouldBe Verdict.MATCH
        outcomes("Rampaging Ferocidon").single { it.kind == OutcomeKind.DEAL_PLAYER_DAMAGE }.playerBinding?.relation shouldBe
            EventRecipientRelation.TRIGGERING_OBJECT_CONTROLLER_AT_RESOLUTION
    }

    test("known owner evidence retains the separate life gain and does not solve the trigger guard") {
        val rows = outcomes("Bloodchief Ascension").filter { it.kind in setOf(OutcomeKind.LOSE_LIFE, OutcomeKind.GAIN_LIFE) }
        val loss = rows.single { it.kind == OutcomeKind.LOSE_LIFE }
        val gain = rows.single { it.kind == OutcomeKind.GAIN_LIFE }
        loss.playerBinding?.relation shouldBe EventRecipientRelation.TRIGGERING_OBJECT_OWNER
        gain.playerBinding?.relation shouldBe null
        gain.recipient shouldBe "YOU"
        loss.actionId shouldBe gain.actionId
        (loss.path != gain.path) shouldBe true
        rows.all { it.optional && it.confidence == Verdict.UNKNOWN } shouldBe true
    }

    test("a native any-target declaration supports the player alternative and keeps dynamic amount uncertainty") {
        val rows = outcomes("Fear of Lost Teeth")
        val damage = rows.single { it.kind == OutcomeKind.DEAL_PLAYER_DAMAGE }
        damage.playerBinding?.relation shouldBe EventRecipientRelation.PLAYER_ALTERNATIVE
        (damage.playerBinding?.requirement is com.wingedsheep.sdk.scripting.targets.AnyTarget) shouldBe true
        deathResponses(rows).map { it.verdict } shouldBe listOf(Verdict.MATCH, Verdict.MATCH)
        val dynamic = outcomes("Fireblade Charger").single()
        dynamic.playerBinding?.relation shouldBe EventRecipientRelation.PLAYER_ALTERNATIVE
        dynamic.positiveQuantity shouldBe Verdict.UNKNOWN
        reportJson.decodeFromString<EventOutcome>(reportJson.encodeToString(damage)) shouldBe damage
    }

    test("counter outcomes reuse exact placement and preserve source versus chosen object") {
        val market = outcomes("Black Market").single()
        market.kind shouldBe OutcomeKind.PLACE_COUNTERS
        market.counterPlacement?.type shouldBe CounterType.CHARGE
        market.counterPlacement?.target shouldBe EffectTarget.Self
        market.counterPlacement?.amount shouldBe DynamicAmount.Fixed(1)
        all(eventOperationDecisions(market, ourDeath).map { it.verdict }) shouldBe Verdict.MATCH
        val aspirant = outcomes("Luminarch Aspirant").single()
        aspirant.counterPlacement?.targets?.size shouldBe 1
        aspirant.confidence shouldBe Verdict.MATCH
        all(eventOperationDecisions(aspirant, ourDeath).map { it.verdict }) shouldBe Verdict.NO_MATCH
        outcomes("Cordial Vampire").single().confidence shouldBe Verdict.UNKNOWN
        outcomes("Blade of the Bloodchief").filter { it.kind == OutcomeKind.PLACE_COUNTERS }.size shouldBe 2
        outcomes("Blade of the Bloodchief").all { it.confidence == Verdict.UNKNOWN } shouldBe true
    }

    test("a counter on an already departed source and a zero amount cannot supply a supported response") {
        val fixture = card("Counter checkpoint fixture") {
            typeLine = "Creature — Human"
            manaCost = "{1}"
            power = 1
            toughness = 1
            triggeredAbility {
                trigger = Triggers.self.dies()
                effect = Effects.AddCounters(CounterType.PLUS_ONE_PLUS_ONE, 1, EffectTarget.Self)
            }
        }
        val row = PathwayExtractor().extract(listOf(fixture)).eventOutcomes.single()
        row.confidence shouldBe Verdict.NO_MATCH
        deathResponses(listOf(row, row.copy(confidence = Verdict.MATCH, quantity = DynamicAmount.Fixed(0),
            positiveQuantity = Verdict.NO_MATCH))).map { it.verdict } shouldBe listOf(Verdict.NO_MATCH, Verdict.NO_MATCH)
    }
})
