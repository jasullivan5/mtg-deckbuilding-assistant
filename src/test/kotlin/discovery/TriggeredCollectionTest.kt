package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.dsl.Effects
import com.wingedsheep.sdk.dsl.Triggers
import com.wingedsheep.sdk.dsl.card
import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.Catalog
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class TriggeredCollectionTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun extract(name: String) = PathwayExtractor().extract(listOf(checkNotNull(catalog.card(name))))
    fun PathwayExtractor.collectionMoves() = eventOutcomes.filter { it.movement?.collection != null }

    test("retained native control hashes match the maintained definitions") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        for (fixture in listOf("triggered-collection-sources.json", "bounded-collection-sources.json")) {
            val receipt = reportJson.parseToJsonElement(Files.readString(root.resolve("src/test/resources/regression/$fixture"))).jsonObject
            for ((name, value) in receipt.getValue("cases").jsonObject) {
                val source = value.jsonObject
                val file = root.parent.resolve("argentum-engine").resolve(source.getValue("nativePath").jsonPrimitive.content)
                val bytes = Files.readString(file).replace("\r\n", "\n").toByteArray()
                MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } shouldBe
                    source.getValue("nativeLfSha256").jsonPrimitive.content
                catalog.card(name)?.name shouldBe name
            }
        }
    }

    test("required and optional one-member selections retain empty membership and original stage identity") {
        for ((name, optional) in listOf("Death's Oasis" to false, "Acolyte of Affliction" to true, "Brazen Upstart" to true)) {
            val walk = extract(name)
            val outcome = walk.collectionMoves().single { it.movement?.requestedZone == Zone.HAND }
            val movement = checkNotNull(outcome.movement)
            val binding = checkNotNull(movement.collection)
            val action = walk.actions.single { it.id == outcome.actionId }
            val input = action.collectionStages.single { it.id == binding.inputStageId }
            action.collectionUses.single { it.path == outcome.path }.producerId shouldBe input.id
            walk.facts.single { it.id == outcome.factId }.path shouldBe outcome.path
            movement.subject shouldBe MovementSubject.COLLECTION
            movement.requirementIndex shouldBe null
            input.minimum shouldBe 0
            input.maximum shouldBe 1
            outcome.optional shouldBe optional
            input.selection?.let { it is SelectionMode.ChooseUpTo } shouldBe optional
            outcome.confidence shouldBe Verdict.MATCH
            reportJson.decodeFromString<EventOutcome>(reportJson.encodeToString(EventOutcome.serializer(), outcome)) shouldBe outcome
        }
    }

    test("native result and retained original input have distinct consumer prerequisites") {
        val coat = extract("Cryptic Coat")
        val row = coat.collectionMoves().single()
        val binding = checkNotNull(row.movement?.collection)
        val root = coat.actions.single { it.id == row.actionId }
        val arriving = root.collectionStages.single { it.id == binding.movedResultStageId }
        arriving.inputId shouldBe binding.inputStageId
        arriving.membership shouldBe CollectionMembership.NATIVE_MOVED_RESULT
        val consumes = root.collectionUses.single { it.consumer == "INDEXED_OBJECT" }
        consumes.producerId shouldBe arriving.id
        consumes.requiredResultZone shouldBe Zone.BATTLEFIELD
        row.confidence shouldBe Verdict.UNKNOWN // Face-down mechanics are outside the movement projection.
        extract("Deathrender").actions.flatMap { it.collectionUses }.single { it.consumer == "INDEXED_OBJECT" }
            .requiredResultZone shouldBe null
        extract("Greasefang, Okiba Boss").collectionMoves().any { it.linkage == "UNRESOLVED_DEFERRED_LINK" && it.confidence == Verdict.MATCH } shouldBe false
    }

    test("an overwritten collection variable links only its local producer") {
        val native = card("Collection overwrite fixture") {
            typeLine = "Creature — Human"
            power = 1
            toughness = 1
            triggeredAbility {
                trigger = Triggers.self.enters()
                effect = Effects.Composite(listOf(
                    GatherCardsEffect(CardSource.TopOfLibrary(1), "again"),
                    MoveCollectionEffect("again", CardDestination.ToZone(Zone.GRAVEYARD)),
                    GatherCardsEffect(CardSource.Entity(EffectTarget.Self), "again"),
                    MoveCollectionEffect("again", CardDestination.ToZone(Zone.EXILE))
                ))
            }
        }
        val rows = PathwayExtractor().extract(listOf(native)).collectionMoves()
        rows.map { it.movement?.sourceZone } shouldBe listOf(Zone.LIBRARY, Zone.BATTLEFIELD)
        rows.map { it.movement?.collection?.inputStageId }.distinct().size shouldBe 2
    }

    test("bounded required, up-to, and filtered collections keep their distinct selection semantics") {
        val cases = listOf(
            Triple("Cavalier of Gales", Zone.LIBRARY, 2),
            Triple("Encroaching Dragonstorm", Zone.BATTLEFIELD, 2),
            Triple("Goblin Ringleader", Zone.HAND, 4))
        for ((name, destination, bound) in cases) {
            val walk = extract(name)
            val row = walk.collectionMoves().single { it.movement?.requestedZone == destination }
            val binding = checkNotNull(row.movement?.collection)
            binding.maximum shouldBe bound
            row.confidence shouldBe Verdict.MATCH
            val stage = walk.actions.single { it.id == row.actionId }.collectionStages.single { it.id == binding.inputStageId }
            stage.minimum shouldBe 0
            when (name) {
                "Cavalier of Gales" -> (stage.selection is SelectionMode.ChooseExactly) shouldBe true
                "Encroaching Dragonstorm" -> {
                    (stage.selection is SelectionMode.ChooseUpTo) shouldBe true
                    row.optional shouldBe true
                }
                else -> stage.membership shouldBe CollectionMembership.MATCHING
            }
            reportJson.decodeFromString<EventOutcome>(reportJson.encodeToString(EventOutcome.serializer(), row)) shouldBe row
        }
        extract("World Shaper").collectionMoves().none { it.movement?.requestedZone == Zone.BATTLEFIELD } shouldBe true
    }

    test("adjacent exact result filter is separate from a relative comparison of the whole result") {
        val glutton = extract("Graveyard Trespasser")
        val uses = glutton.actions.flatMap { it.collectionUses }.filter { it.consumer == "FILTER" && it.requiredResultZone != null }
        uses.size shouldBe 2
        uses.map { it.requiredResultZone }.distinct() shouldBe listOf(Zone.EXILE)
        val funeral = extract("The Kenriths' Royal Funeral")
        funeral.collectionMoves().single { it.movement?.requestedZone == Zone.EXILE }.confidence shouldBe Verdict.MATCH
        funeral.actions.flatMap { it.collectionUses }.single { it.consumer == "FILTER" }.requiredResultZone shouldBe null
    }
})
