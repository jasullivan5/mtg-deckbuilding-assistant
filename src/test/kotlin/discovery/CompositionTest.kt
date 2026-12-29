package dev.mtg.assistant

import com.wingedsheep.sdk.dsl.Costs
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.effects.PayOrSufferEffect
import dev.mtg.assistant.discovery.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

private fun focus(role: CompositionRole, objective: FocusedObjective) =
    CompositionTerm(role, CompositionComponent.Focused(objective))
private fun attr(role: CompositionRole, selector: AttributeSelector) =
    CompositionTerm(role, CompositionComponent.Attribute(selector))

class CompositionTest : FunSpec({
    val catalog by lazy { Catalog() }
    val control = reportJson.parseToJsonElement(
        requireNotNull(javaClass.getResourceAsStream("/regression/composed-discovery-controls.json"))
            .bufferedReader().use { it.readText() }).jsonObject
    val responseDelta = reportJson.parseToJsonElement(
        requireNotNull(javaClass.getResourceAsStream("/regression/triggered-outcome-composition-delta.json"))
            .bufferedReader().use { it.readText() }).jsonObject
    fun additions(key: String) = responseDelta.getValue(key).jsonArray.map { it.jsonPrimitive.content }.toSet()
    val kenrith = "Kenrith, the Returned King"
    val include = CompositionRole.INCLUDE
    val requireRole = CompositionRole.REQUIRE
    val exclude = CompositionRole.EXCLUDE
    val deaths = focus(include, FocusedObjective.DEATHS)
    val tokens = focus(include, FocusedObjective.TOKENS)
    val union by lazy { ComposedDiscovery(catalog, CompositionRequest(kenrith, listOf(deaths, tokens)), "test") }

    test("typed contract rejects invalid expressions and round trips legacy objective IDs") {
        val expression = CompositionRequest(kenrith, listOf(deaths, tokens, attr(requireRole, AttributeSelector.CREATURE)))
        val encoded = reportJson.encodeToString(expression)
        encoded.contains("\"objective\":\"own-nontoken-creature-deaths\"") shouldBe true
        reportJson.decodeFromString<CompositionRequest>(encoded) shouldBe expression
        val invalid = listOf(
            expression.copy(terms = listOf(attr(include, AttributeSelector.LAND))),
            expression.copy(terms = listOf(deaths, deaths.copy(role = requireRole))),
            expression.copy(terms = listOf(deaths.copy(role = requireRole))),
            expression.copy(terms = listOf(deaths, tokens, focus(requireRole, FocusedObjective.REANIMATION))),
            expression.copy(terms = listOf(deaths, tokens.copy(role = exclude), attr(exclude, AttributeSelector.CREATURE))),
            expression.copy(terms = listOf(deaths, attr(requireRole, AttributeSelector.CREATURE),
                attr(requireRole, AttributeSelector.LAND), tokens.copy(role = requireRole))),
            expression.copy(terms = listOf(focus(include, FocusedObjective.CHARACTERISTICS))),
            expression.copy(terms = listOf(focus(include, FocusedObjective.KEYWORDS))),
            expression.copy(terms = listOf(focus(include, FocusedObjective.CREATURE_STATE))),
            expression.copy(schemaVersion = 2), expression.copy(commander = " ")
        )
        invalid.forEach { shouldThrow<IllegalArgumentException> { it.validate() } }
        FocusedObjective.entries.filterNot { it.configurationRequired }.map { it.id }.toSet() shouldBe
            dev.mtg.assistant.explorer.objectives.map { it.id }.toSet()
    }

    test("objective-first composition round trips explicit null and preserves scoped mechanical findings") {
        val request = CompositionRequest(null, listOf(tokens, attr(requireRole, AttributeSelector.CREATURE)))
        val json = reportJson.encodeToString(request)
        json.contains("\"commander\":null") shouldBe true
        reportJson.decodeFromString<CompositionRequest>(json) shouldBe request
        shouldThrow<kotlinx.serialization.SerializationException> {
            reportJson.decodeFromString<CompositionRequest>(json.replace("\"commander\":null,", ""))
        }

        val discovery = ComposedDiscovery(catalog, request, "test")
        val global = discovery.report
        val scoped = ComposedDiscovery(catalog, request.copy(commander = "Krenko, Mob Boss"), "test").report
        global.summary.commander shouldBe null
        global.summary.allowedIdentity shouldBe null
        global.summary.commanderEligibleBeforeBasicLandExclusion shouldBe null
        global.summary.formatEligibleBeforeBasicLandExclusion shouldBe global.cards.count { it.commanderLegality == Verdict.MATCH }
        global.cards.all { it.deckEligibility == null && it.identityAuthoritative != null } shouldBe true
        global.cards.associate { it.card to it.scope }.getValue("Forest") shouldBe CompositionScope.BASIC_LAND

        val byIndex = global.cards.associateBy { it.index }
        scoped.cards.filter { it.scope == CompositionScope.ELIGIBLE }.forEach { card ->
            val unscoped = byIndex.getValue(card.index)
            unscoped.scope shouldBe CompositionScope.ELIGIBLE
            unscoped.identity shouldBe card.identity
            unscoped.components shouldBe card.components
            unscoped.status shouldBe card.status
        }
        val dissenter = global.cards.single { it.card == "Doomed Dissenter" }
        dissenter.colorIdentity shouldBe listOf("BLACK")
        dissenter.status shouldBe CompositionStatus.CONFIRMED
        scoped.cards[dissenter.index].scope shouldBe CompositionScope.IDENTITY_INELIGIBLE
        val detail = requireNotNull(discovery.card(dissenter.index))
        detail.eligibility.deck shouldBe null
        detail.focused.flatMap { it.results }.all { it.deckEligibility == null } shouldBe true
        reportJson.decodeFromString<CompositionSummary>(reportJson.encodeToString(global.summary)) shouldBe global.summary
    }

    test("Include Require and Exclude preserve unknown, unexamined and proven rejection") {
        val terms = listOf(deaths, attr(include, AttributeSelector.LAND), tokens.copy(role = requireRole),
            attr(exclude, AttributeSelector.POWER_4))
        fun decide(vararg verdicts: ComponentVerdict) = compositionStatus(terms,
            verdicts.mapIndexed { index, verdict -> ComponentEvidence(index, verdict, "fixture") })
        val m = ComponentVerdict.MATCH
        val n = ComponentVerdict.NO_MATCH
        val u = ComponentVerdict.UNKNOWN
        val x = ComponentVerdict.UNEXAMINED
        decide(m, n, m, n) shouldBe CompositionStatus.CONFIRMED
        decide(n, m, m, u) shouldBe CompositionStatus.CONFIRMED
        decide(m, u, m, x) shouldBe CompositionStatus.CONFIRMED
        decide(m, m, m, m) shouldBe CompositionStatus.EXCLUDED
        decide(m, n, u, n) shouldBe CompositionStatus.UNRESOLVED
        decide(m, n, x, n) shouldBe CompositionStatus.UNRESOLVED
        decide(n, u, m, n) shouldBe CompositionStatus.UNRESOLVED
        decide(n, x, m, n) shouldBe CompositionStatus.UNRESOLVED
        decide(n, n, m, n) shouldBe CompositionStatus.NOT_SELECTED
        decide(m, m, n, u) shouldBe CompositionStatus.NOT_SELECTED
    }

    test("full Kenrith union matches frozen independent membership and action references") {
        val report = union.report
        val stablePopulation = requireNotNull(javaClass.getResourceAsStream("/regression/composed-discovery-stable-inputs.json.gz"))
            .let { GZIPInputStream(it).bufferedReader(Charsets.UTF_8).use { reader -> reportJson.decodeFromString<List<String>>(reader.readText()) } }
        stablePopulation.toSet().size shouldBe control.getValue("unfilteredEligible").jsonPrimitive.int
        val stableNames = stablePopulation.toSet()
        val common = report.cards.filter { it.card in stableNames }
        common.map { it.card }.toSet() shouldBe stableNames
        common.all { it.scope in setOf(CompositionScope.ELIGIBLE, CompositionScope.BASIC_LAND) } shouldBe true
        report.summary.commanderEligibleBeforeBasicLandExclusion shouldBe discoveryPopulation(catalog, kenrith).eligible.size
        common.count { it.status == CompositionStatus.CONFIRMED } shouldBe
            control.getValue("unionCount").jsonPrimitive.int + additions("newUnionAdmissions").size
        val byName = report.cards.associateBy { it.card }
        val mesa = byName.getValue("Sacred Mesa")
        val upkeep = catalog.registry.requireCard(mesa.card).triggeredAbilities.single().effect as PayOrSufferEffect
        upkeep.cost shouldBe Costs.pay.Sacrifice(GameObjectFilter.Permanent.withSubtype("Pegasus"))
        mesa.components.map { it.verdict } shouldBe listOf(ComponentVerdict.UNKNOWN, ComponentVerdict.MATCH)
        mesa.components[0].paths.single { it.abilityPath.endsWith(".cost.atom") }.verdict shouldBe Verdict.UNKNOWN
        val both = common.filter { it.components.count { component -> component.verdict == ComponentVerdict.MATCH } == 2 }
        both.map { it.card } shouldBe (control.getValue("overlap").jsonArray.map { it.jsonPrimitive.content } +
            additions("newOverlap") - mesa.card).sorted()
        val addedDeaths = additions("newDeathAdmissions")
        addedDeaths.forEach { name ->
            val matching = byName.getValue(name).components[0].paths.filter { it.verdict == Verdict.MATCH }
            matching.isNotEmpty() shouldBe true
            matching.all { it.branch == Contribution.DEATH_TRIGGERED_OUTCOME &&
                it.operation in setOf("PLACE_COUNTERS", "DEAL_PLAYER_DAMAGE") } shouldBe true
        }
        val focused = control.getValue("focus").jsonObject
        listOf(FocusedObjective.DEATHS, FocusedObjective.TOKENS).forEachIndexed { index, objective ->
            val names = common.filter { it.components.getOrNull(index)?.verdict == ComponentVerdict.MATCH }
                .map { it.card }.filterNot { objective == FocusedObjective.DEATHS && it in addedDeaths }
            // The reviewed upkeep correction removes exactly one historical death match.
            val historicalNames = if (objective == FocusedObjective.DEATHS) (names + mesa.card).sorted() else names
            val digest = MessageDigest.getInstance("SHA-256").digest(historicalNames.joinToString("\n").toByteArray())
                .joinToString("") { "%02x".format(it) }
            val expected = focused.getValue(objective.id).jsonObject
            historicalNames.size shouldBe expected.getValue("count").jsonPrimitive.int
            digest shouldBe expected.getValue("namesSha256").jsonPrimitive.content
            control.getValue("controls").jsonObject.getValue(objective.id).jsonObject.forEach { (name, paths) ->
                val observed = byName.getValue(name).components.getOrNull(index)?.paths.orEmpty()
                val keys = setOf("face", "actionId", "abilityPath", "verdict", "branch")
                JsonArray(observed.map { row ->
                    JsonObject(reportJson.encodeToJsonElement(row).jsonObject.filterKeys { it in keys })
                }) shouldBe paths
            }
        }
        report.cards.map { it.identity.key }.distinct().size shouldBe report.cards.size
        report.cards.none { it.card == "Insectile Aberration" } shouldBe true
        byName.getValue("Forest").scope shouldBe CompositionScope.BASIC_LAND
        byName.getValue("Scute Swarm").components[1].verdict shouldBe ComponentVerdict.UNKNOWN
        byName.getValue("Walking Corpse").components[0].verdict shouldBe ComponentVerdict.UNEXAMINED
    }

    test("selected card retains original focus-specific branches and decisions") {
        val card = union.report.cards.single { it.card == "Doomed Dissenter" }
        val detail = checkNotNull(union.card(card.index))
        detail.focused.size shouldBe 2
        detail.focused.map { focus -> focus.results.single { it.verdict == Verdict.MATCH }.branch } shouldBe
            listOf(Contribution.DEATH_TRIGGERED_OUTCOME, Contribution.CREATE_CREATURE_TOKEN)
        detail.focused.forEach { focus ->
            val result = focus.results.single { it.verdict == Verdict.MATCH }
            focus.actions.any { it.id == result.actionId } shouldBe true
            result.decisions.isNotEmpty() shouldBe true
            result.sourceReferences.isNotEmpty() shouldBe true
        }
        reportJson.decodeFromString<ComposedCardDetail>(reportJson.encodeToString(detail)) shouldBe detail
    }

    test("native attribute evidence preserves types, alternate faces and variable power") {
        control.getValue("attribute").jsonObject.forEach { (selector, cases) ->
            cases.jsonObject.forEach { (name, expected) ->
                val evidence = evaluateAttribute(requireNotNull(catalog.card(name)), AttributeSelector.valueOf(selector))
                evidence.verdict.name shouldBe expected.jsonPrimitive.content
            }
        }
        evaluateAttribute(requireNotNull(catalog.card("Colossal Dreadmaw")), AttributeSelector.POWER_4).numericPower shouldBe 6
        evaluateAttribute(requireNotNull(catalog.card("Start // Finish")), AttributeSelector.LAND).verdict shouldBe ComponentVerdict.UNKNOWN
    }

    test("narrow Commander uses the same eligibility and keeps native assurance separate") {
        val expression = CompositionRequest("Krenko, Mob Boss", listOf(tokens, attr(include, AttributeSelector.CREATURE)))
        val report = ComposedDiscovery(catalog, expression, "test").report
        report.summary.allowedIdentity shouldBe listOf("RED")
        report.summary.commanderEligibleBeforeBasicLandExclusion shouldBe discoveryPopulation(catalog, "Krenko, Mob Boss").eligible.size
        report.cards.single { it.card == "Doomed Dissenter" }.let {
            it.scope shouldBe CompositionScope.IDENTITY_INELIGIBLE
            it.status shouldBe CompositionStatus.OUTSIDE_SCOPE
            it.components shouldBe emptyList()
        }
        report.cards.single { it.card == "Hill Giant" }.let {
            it.status shouldBe CompositionStatus.CONFIRMED
            it.components[0].verdict shouldBe ComponentVerdict.UNEXAMINED
            it.components[1].attribute?.verdict shouldBe ComponentVerdict.MATCH
        }
    }
})
