package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.dsl.Effects
import com.wingedsheep.sdk.dsl.Triggers
import com.wingedsheep.sdk.dsl.card
import com.wingedsheep.sdk.scripting.filters.unified.TargetFilter
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.targets.TargetObject
import dev.mtg.assistant.Catalog
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class TriggeredMovementTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun extract(name: String) = PathwayExtractor().extract(listOf(checkNotNull(catalog.card(name))))
    fun PathwayExtractor.movements() = eventOutcomes.filter { it.kind == OutcomeKind.MOVE_OBJECT }

    test("frozen native controls preserve source hashes and catalog identities") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val source = reportJson.parseToJsonElement(Files.readString(root.resolve(
            "src/test/resources/regression/triggered-movement-sources.json"))).jsonObject
        for ((name, entry) in source.getValue("cases").jsonObject) {
            val row = entry.jsonObject
            val path = root.parent.resolve("argentum-engine").resolve(row.getValue("nativePath").jsonPrimitive.content)
            val hash = MessageDigest.getInstance("SHA-256").digest(Files.readString(path).replace("\r\n", "\n").toByteArray())
                .joinToString("") { "%02x".format(it) }
            hash shouldBe row.getValue("nativeLfSha256").jsonPrimitive.content
            catalog.card(name)?.name shouldBe name
        }
    }

    test("one native trigger, exact movement fact, and distinct subject relations") {
        for ((name, subject, checkpoint) in listOf(
            Triple("Luminous Broodmoth", MovementSubject.EVENT_OBJECT, MovementCheckpoint.EVENT_ARRIVAL),
            Triple("Rancor", MovementSubject.ORIGINAL_SOURCE, MovementCheckpoint.EVENT_ARRIVAL),
            Triple("Aether Adept", MovementSubject.CHOSEN_TARGET, MovementCheckpoint.TARGET_ANNOUNCEMENT),
            Triple("Cunning Evasion", MovementSubject.EVENT_OBJECT, MovementCheckpoint.CAPTURED_OBJECT)
        )) {
            val walk = extract(name)
            val outcome = walk.movements().single()
            val movement = checkNotNull(outcome.movement)
            outcome.confidence shouldBe Verdict.MATCH
            movement.subject shouldBe subject
            movement.checkpoint shouldBe checkpoint
            movement.player shouldBe MovementDestinationPlayer.OWNER
            movement.requirementIndex shouldBe 0.takeIf { name == "Aether Adept" }
            movement.requiresOriginalCard shouldBe (checkpoint == MovementCheckpoint.EVENT_ARRIVAL)
            outcome.optional shouldBe (name == "Cunning Evasion")
            walk.facts.single { it.id == outcome.factId }.path shouldBe outcome.path
            reportJson.decodeFromString<EventOutcome>(reportJson.encodeToString(EventOutcome.serializer(), outcome)) shouldBe outcome
        }
        val broodmoth = checkNotNull(extract("Luminous Broodmoth").movements().single().movement)
        broodmoth.sourceZone shouldBe Zone.GRAVEYARD
        broodmoth.requestedZone shouldBe Zone.BATTLEFIELD
    }

    test("payment, attachment and delayed continuation retain their own uncertainty") {
        for (name in listOf("Angelic Renewal", "Demonic Vigor", "Liesa, Forgotten Archangel")) {
            val row = extract(name).movements().single()
            row.confidence shouldBe Verdict.UNKNOWN
            row.movement?.subject shouldBe MovementSubject.EVENT_OBJECT
            if (name == "Angelic Renewal") row.optional shouldBe true
            if (name == "Liesa, Forgotten Archangel") row.linkage shouldBe "UNRESOLVED_DEFERRED_LINK"
        }
    }

    test("a token death cannot supply the specific original card while the general death response remains eligible") {
        val name = "The Cauldron of Eternity"
        val outcomes = extract(name).movements()
        val eligibility = mapOf(name to EligibilityEvidence(name, Verdict.MATCH, Verdict.MATCH, listOf("W"), "test population"))
        fun withToken(token: DeathToken) = deathResponseResults(catalog, outcomes, eligibility, emptyList(),
            FocusedConfiguration.Deaths(modes = setOf(DeathContributionMode.RESPONDS), token = token)).single()
        withToken(DeathToken.TOKEN).decisions.single { it.stage == "movement-original-card" }.verdict shouldBe Verdict.NO_MATCH
        withToken(DeathToken.ANY).verdict shouldBe Verdict.MATCH
        deathResponseResults(catalog, outcomes, eligibility, emptyList()) shouldBe emptyList()
        val moth = "Luminous Broodmoth"
        deathResponseResults(catalog, extract(moth).movements(), mapOf(moth to eligibility.getValue(name).copy(card = moth)),
            emptyList(), FocusedConfiguration.Deaths()).single().verdict shouldBe Verdict.UNKNOWN
    }

    test("incompatible native source zone remains a negative") {
        val definition = card("Incompatible movement control") {
            typeLine = "Creature — Human"
            power = 1
            toughness = 1
            triggeredAbility {
                trigger = Triggers.self.dies()
                effect = Effects.Move(EffectTarget.Self, Zone.HAND, fromZone = Zone.BATTLEFIELD)
            }
        }
        PathwayExtractor().extract(listOf(definition)).movements().single().confidence shouldBe Verdict.NO_MATCH
    }

    test("an announcement can choose no object in a bounded zero-to-one target group") {
        val definition = card("Optional movement target") {
            typeLine = "Creature — Human"
            power = 1
            toughness = 1
            triggeredAbility {
                trigger = Triggers.self.enters()
                val chosen = target(TargetObject(filter = TargetFilter.Creature, minCount = 0))
                effect = Effects.ReturnToHand(chosen)
            }
        }
        val row = PathwayExtractor().extract(listOf(definition)).movements().single()
        row.confidence shouldBe Verdict.MATCH
        row.optional shouldBe true
        row.movement?.requirementIndex shouldBe 0
    }

    test("ordered movement references the existing link and owns a separate instruction path") {
        val definition = card("Ordered movement control") {
            typeLine = "Creature — Human"
            power = 1
            toughness = 1
            triggeredAbility {
                trigger = Triggers.self.enters()
                val chosen = target(TargetFilter.Creature)
                effect = Effects.Composite(listOf(
                    Effects.Move(chosen, Zone.EXILE, fromZone = Zone.BATTLEFIELD),
                    Effects.Move(chosen, Zone.BATTLEFIELD, fromZone = Zone.EXILE, controllerOverride = EffectTarget.Controller)
                ))
            }
        }
        val walk = PathwayExtractor().extract(listOf(definition))
        val (exile, arrival) = walk.movements()
        exile.path.endsWith("effects[0]") shouldBe true
        arrival.path.endsWith("effects[1]") shouldBe true
        exile.confidence shouldBe Verdict.MATCH
        arrival.confidence shouldBe Verdict.MATCH
        arrival.movement?.checkpoint shouldBe MovementCheckpoint.EARLIER_MOVEMENT
        arrival.movement?.linkedMovementId shouldBe walk.linkedMovements.single().id
        arrival.movement?.player shouldBe MovementDestinationPlayer.ABILITY_CONTROLLER
    }
})
