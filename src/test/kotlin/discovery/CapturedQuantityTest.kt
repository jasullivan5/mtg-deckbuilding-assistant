package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.scripting.effects.*
import com.wingedsheep.sdk.scripting.filters.unified.TargetFilter
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.targets.TargetObject
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import com.wingedsheep.sdk.scripting.values.EntityNumericProperty
import dev.mtg.assistant.Catalog
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlinx.serialization.json.*

class CapturedQuantityTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun action(name: String) = PathwayExtractor().extract(listOf(card(name))).actions
        .single { it.quantityCaptures.isNotEmpty() }
    fun script(vararg effects: Effect): ActionEvidence {
        val base = card("Cloudshift")
        val changed = base.copy(script = base.script.copy(spellEffect = CompositeEffect(effects.toList())))
        return PathwayExtractor().extract(listOf(changed)).actions.single { it.path == "script.spell" }
    }
    fun save(amount: Int) = StoreNumberEffect("n", DynamicAmount.Fixed(amount))
    val draw = DrawCardsEffect(DynamicAmount.VariableReference("n"))

    test("exact native source files match the frozen printed cohort") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val engine = System.getenv("ARGENTUM_ENGINE_DIR")?.let(Path::of) ?: root.parent.resolve("argentum-engine")
        val receipt = reportJson.parseToJsonElement(Files.readString(root.resolve(
            "src/test/resources/regression/action-local-quantity-sources.json"))).jsonObject
        for ((name, entry) in receipt.getValue("cases").jsonObject) {
            val data = entry.jsonObject
            val source = Files.readString(engine.resolve(data.getValue("nativePath").jsonPrimitive.content)).replace("\r\n", "\n")
            MessageDigest.getInstance("SHA-256").digest(source.toByteArray()).joinToString("") { "%02x".format(it) } shouldBe
                data.getValue("nativeLfSha256").jsonPrimitive.content
            card(name).name shouldBe name
        }
    }

    test("Funeral draw and life loss share one capture of the filtered native result") {
        val action = action("The Kenriths' Royal Funeral")
        val capture = action.quantityCaptures.single()
        capture.subject shouldBe CapturedQuantitySubject.FILTERED_NATIVE_MOVEMENT_RESULT
        action.collectionStages.single { it.id == capture.collectionStageId }.membership shouldBe CollectionMembership.MATCHING
        action.collectionStages.single { it.id == capture.collectionInputStageId }.membership shouldBe CollectionMembership.NATIVE_MOVED_RESULT
        action.capturedQuantityUses.map { it.captureId } shouldBe listOf(capture.id, capture.id)
        capture.bounds shouldBe AmountBounds(0, null)
        val json = reportJson.encodeToJsonElement(ActionEvidence.serializer(), action).jsonObject
        reportJson.decodeFromJsonElement(ActionEvidence.serializer(), json) shouldBe action
        reportJson.decodeFromJsonElement(ActionEvidence.serializer(),
            JsonObject(json - setOf("quantityCaptures", "capturedQuantityUses"))).quantityCaptures shouldBe emptyList()
    }

    test("Stinging Study uses one selected member and a different action uses a chosen target") {
        val study = action("Stinging Study")
        val capture = study.quantityCaptures.single()
        capture.subject shouldBe CapturedQuantitySubject.SELECTED_COLLECTION_MEMBER
        study.collectionStages.single { it.id == capture.collectionStageId }.maximum shouldBe 1
        study.capturedQuantityUses.map { it.captureId } shouldBe listOf(capture.id, capture.id)
        for (name in listOf("Reanimate", "Spell Swindle", "Niambi, Esteemed Speaker")) {
            val other = action(name)
            other.quantityCaptures.single().targetIndex shouldBe 0
            other.capturedQuantityUses.single().captureId shouldBe other.quantityCaptures.single().id
        }
    }

    test("overwrite versions and zero are observable structurally while an earlier missing slot stays unresolved") {
        val action = script(draw, save(0), draw, save(3), draw)
        val (zero, three) = action.quantityCaptures
        zero.bounds shouldBe AmountBounds(0, 0)
        three.bounds shouldBe AmountBounds(3, 3)
        action.capturedQuantityUses.map { it.captureId } shouldBe listOf(null, zero.id, three.id)
        script(draw).capturedQuantityUses.single().captureId shouldBe null
    }

    test("a branch-local producer can feed a direct read but cannot bind a post-branch read") {
        val branch = ConditionalOnCollectionEffect("absent", CompositeEffect(listOf(save(2), draw)))
        val action = script(save(1), branch, draw)
        val local = action.quantityCaptures.last()
        local.prerequisites.isNotEmpty() shouldBe true
        action.capturedQuantityUses.map { it.captureId } shouldBe listOf(local.id, null)
    }

    test("a collection suffix never binds numeric storage and independent fixed quantities are not reads") {
        val slot = "members_count"
        val action = script(StoreNumberEffect(slot, DynamicAmount.Fixed(5)),
            DrawCardsEffect(DynamicAmount.VariableReference(slot)), DrawCardsEffect(5))
        action.quantityCaptures shouldBe emptyList()
        action.capturedQuantityUses shouldBe emptyList()
    }

    test("a multi-target requirement cannot supply an inferred positional or bare named target") {
        val group = TargetObject(filter = TargetFilter.Creature, count = 2, id = "group")
        val other = TargetObject(filter = TargetFilter.Creature, id = "other")
        fun capture(target: EffectTarget.SingleEntity) = captureQuantity(
            StoreNumberEffect("n", DynamicAmount.EntityProperty(target, EntityNumericProperty.Power)),
            "action", "effect", listOf(group, other), null, emptyList(), null, null)
        capture(EffectTarget.ContextTarget(1)).subject shouldBe CapturedQuantitySubject.UNKNOWN
        capture(EffectTarget.BoundVariable("group")).subject shouldBe CapturedQuantitySubject.UNKNOWN
        capture(EffectTarget.BoundVariable("other")).targetIndex shouldBe 1
    }
})
