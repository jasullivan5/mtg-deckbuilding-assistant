package dev.mtg.assistant

import com.wingedsheep.sdk.dsl.Conditions
import com.wingedsheep.sdk.scripting.ActivationRestriction
import com.wingedsheep.sdk.scripting.effects.MoveToZoneEffect
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.discovery.Verdict
import dev.mtg.assistant.extensions.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files

class CatalogReconciliationTest : FunSpec({
    val catalog by lazy { Catalog() }

    test("catalog registers one native root per reviewed physical card and keeps its historical assurance") {
        retiredExtensions.forEach { extension ->
            val old = extension.definition
            val native = catalog.registry.requireCard(old.name)
            val source = Json.parseToJsonElement(Files.readString(TestFiles.root.resolve(
                "src/test/resources/cards/${TestFiles.slug(old.name)}-source.json"
            ))).jsonObject
            fun field(key: String) = source.getValue(key).jsonPrimitive.content

            native.oracleId shouldBe field("oracle_id")
            native.metadata.scryfallId shouldBe field("id")
            native.setCode?.lowercase() shouldBe field("set")
            native.metadata.collectorNumber shouldBe field("collector_number")
            native.metadata.releaseDate shouldBe field("released_at")
            native.oracleText shouldBe field("oracle_text")
            native.manaCost.toString() shouldBe field("mana_cost")
            native.typeLine.toString() shouldBe field("type_line")
            native.creatureStats shouldBe old.creatureStats
            catalog.registry.getCardsByName(old.name).size shouldBe 1
            catalog.cards.count { it.oracleId == native.oracleId } shouldBe 1
            catalog.provenance(native.name).origin shouldBe "UPSTREAM_ARGENTUM"
            val eligibility = catalog.eligibility.resolve(native)
            eligibility.identity shouldBe source.getValue("color_identity").jsonArray.map { it.jsonPrimitive.content }.sorted()
            eligibility.commanderLegality shouldBe Verdict.MATCH

            val assurance = checkNotNull(catalog.translationAssurance(native.name))
            assurance.evidence shouldBe checkNotNull(extension.review.assuranceEvidence)
            assurance.evidenceCurrent shouldBe false
            assurance.sourceFidelity shouldBe FidelityState.UNREVIEWED
            assurance.engineExecution shouldBe ExecutionState.NOT_TESTED
            assurance.qualification shouldBe if (native.name == Tatterkite.name) QualificationState.BLOCKED
                else QualificationState.PROVISIONAL
        }
        Extensions.all.none { added -> retiredExtensions.any { retired -> added.definition.name == retired.definition.name } } shouldBe true
    }

    test("retired definitions still collide on native name and Oracle identity") {
        for (extension in retiredExtensions) {
            val native = catalog.registry.requireCard(extension.definition.name)
            shouldThrow<IllegalArgumentException> { Extensions.validate(listOf(native), listOf(extension)) }
            shouldThrow<IllegalArgumentException> {
                Extensions.validate(listOf(native.copy(name = "Different name")), listOf(extension))
            }
        }
    }

    test("unchanged spell and ability structures match the retained extensions on the current SDK") {
        for (old in listOf(SavageConception, ParadiseMantle, Momentum, ExperimentTwelve, Tatterkite)) {
            val native = catalog.registry.requireCard(old.name)
            native.script shouldBe old.script
            native.equipCost shouldBe old.equipCost
        }
        val sword = catalog.registry.requireCard(SwordOfTruthAndJustice.name)
        sword.triggeredAbilities.single().effect shouldBe SwordOfTruthAndJustice.triggeredAbilities.single().effect
    }

    test("Magus keeps tap for colorless and checks exactly seven cards only as a draw activation restriction") {
        val (mana, draw) = catalog.registry.requireCard(MagusOfTheLibrary.name).activatedAbilities
        val (oldMana, oldDraw) = MagusOfTheLibrary.activatedAbilities
        mana shouldBe oldMana
        draw.cost shouldBe oldDraw.cost
        draw.effect shouldBe oldDraw.effect
        draw.restrictions shouldBe listOf(ActivationRestriction.All(listOf(
            ActivationRestriction.OnlyIfCondition(Conditions.CardsInHandAtLeast(7)),
            ActivationRestriction.OnlyIfCondition(Conditions.CardsInHandAtMost(7))
        )))
    }

    test("Mortal Wound destroys the damaged object captured by its attached damage trigger") {
        val trigger = catalog.registry.requireCard(MortalWound.name).triggeredAbilities.single()
        trigger.trigger shouldBe MortalWound.triggeredAbilities.single().trigger
        val effect = trigger.effect as MoveToZoneEffect
        effect.byDestruction shouldBe true
        effect.target shouldBe EffectTarget.TriggeringEntity
    }

    test("native Ley Weaver gives the target player the optional search and shuffle") {
        val native = catalog.registry.requireCard(LeyWeaver.name)
        native.activatedAbilities.single() shouldBe LeyWeaver.activatedAbilities.single()
        ReliabilityChecks.ley(native)
        ReliabilityChecks.ley(native, accept = true)
        ReliabilityChecks.ley(native, accept = true, absent = true)
    }

    test("native Sword and Tatterkite preserve the bounded counter prohibition and continuation") {
        val sword = catalog.registry.requireCard(SwordOfTruthAndJustice.name)
        ReliabilityChecks.sword(sword)
        ReliabilityChecks.sword(sword, noCreatures = true)
        ReliabilityChecks.sword(sword, counterBlocked = true)
        ReliabilityChecks.kite(catalog.registry.requireCard(Tatterkite.name))
    }
})
