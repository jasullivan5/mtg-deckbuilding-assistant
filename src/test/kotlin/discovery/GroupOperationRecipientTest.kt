package dev.mtg.assistant

import com.wingedsheep.engine.core.ActivateAbility
import com.wingedsheep.engine.core.CountersAddedEvent
import com.wingedsheep.engine.core.DamageDealtEvent
import com.wingedsheep.engine.handlers.EffectContext
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.effects.AddCountersEffect
import com.wingedsheep.sdk.scripting.effects.ForEachEffect
import com.wingedsheep.sdk.scripting.effects.IterationSpace
import com.wingedsheep.sdk.scripting.filters.unified.GroupFilter
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class GroupOperationRecipientTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun extract(name: String) = PathwayExtractor().extract(listOf(card(name)))

    test("frozen native instructions retain distinct paths and execution relationships") {
        val root = Path.of(System.getProperty("assistant.projectRoot"))
        val engine = System.getenv("ARGENTUM_ENGINE_DIR")?.let(Path::of) ?: root.parent.resolve("argentum-engine")
        val receipt = reportJson.parseToJsonElement(Files.readString(root.resolve(
            "src/test/resources/regression/group-operation-recipient-sources.json"))).jsonObject
        for ((name, entry) in receipt.getValue("cases").jsonObject) {
            val source = entry.jsonObject
            val content = Files.readString(engine.resolve(source.getValue("nativePath").jsonPrimitive.content))
                .replace("\r\n", "\n")
            MessageDigest.getInstance("SHA-256").digest(content.toByteArray()).joinToString("") { "%02x".format(it) } shouldBe
                source.getValue("nativeLfSha256").jsonPrimitive.content
            val extracted = extract(name)
            if (!source.getValue("directGroupLoop").jsonPrimitive.boolean) {
                extracted.actions.flatMap { it.groupOperationRecipients } shouldBe emptyList()
                continue
            }
            val action = checkNotNull(extracted.actions.singleOrNull { it.groupOperationRecipients.isNotEmpty() }) { name }
            val group = action.groupOperationRecipients.single()
            val loop = source.getValue("loopPath").jsonPrimitive.content
            group.filterPath shouldBe "$loop.space.filter"
            group.recipientPath shouldBe "$loop.body.target"
            group.checkpoint shouldBe "PROJECTED_BATTLEFIELD_AT_ITERATION_ENTRY"
            group.excludesSource shouldBe (name == "Shrieking Mogg")
            group.execution shouldBe when (name) {
                "Pyroclasm" -> GroupOperationExecution.SIMULTANEOUS_DAMAGE
                "Wrath of God" -> GroupOperationExecution.GROUPED_GRAVEYARD_MOVEMENT
                else -> GroupOperationExecution.PER_MEMBER
            }
            group.factIds.all { id -> extracted.facts.any { it.id == id && it.path == group.operationPath } } shouldBe true
            val serialized = reportJson.encodeToJsonElement(ActionEvidence.serializer(), action).jsonObject
            reportJson.decodeFromJsonElement(ActionEvidence.serializer(), serialized) shouldBe action
            reportJson.decodeFromJsonElement(ActionEvidence.serializer(), JsonObject(serialized - "groupOperationRecipients"))
                .groupOperationRecipients shouldBe emptyList()
        }
    }

    test("self and correlated group references do not inherit membership just because they occur in a loop") {
        val target = EffectTarget.IterationEntity
        val group = GroupFilter(GameObjectFilter.Creature.youControl())
        val loop = ForEachEffect(IterationSpace.Group(group), AddCountersEffect(CounterType.PLUS_ONE_PLUS_ONE, 0, target))
        groupOperationRecipient(loop, "test", "effect")?.quantityPaths shouldBe listOf("effect.body.count")
        groupOperationRecipient(loop.copy(body = AddCountersEffect(CounterType.PLUS_ONE_PLUS_ONE, 1, EffectTarget.Self)),
            "test", "effect") shouldBe null
        groupOperationRecipient(loop.copy(space = IterationSpace.Group(group.copy(excludeTriggeringEntity = true))),
            "test", "effect") shouldBe null
        groupOperationRecipient(loop.copy(space = IterationSpace.Targets), "test", "effect") shouldBe null
    }

    test("configured death supports the bounded group without changing the predefined response decision") {
        val vampire = card("Cordial Vampire")
        val population = discoveryPopulation(catalog, "Kenrith, the Returned King")
        val configuration = FocusedConfiguration.Deaths(DeathToken.NONTOKEN, setOf(DeathContributionMode.RESPONDS))
        val extracted = FocusedExtraction.STANDARD.extract(listOf(vampire))
        val outcome = extracted.eventOutcomes.single()
        val group = extracted.actions.single { it.id == outcome.actionId }.groupOperationRecipients.single()
        group.id shouldBe outcome.groupCounterRecipient?.operationId
        deathResponses(listOf(outcome)).single().verdict shouldBe Verdict.UNKNOWN
        evaluateFocused(catalog, population, listOf(vampire), configuration.family.id, scopedEvidence = true,
            extracted = extracted, configuration = configuration).results.single().verdict shouldBe Verdict.MATCH
    }

    test("Cordial Vampire measures projected membership after the death and places separate counters") {
        val vampire = card("Cordial Vampire")
        val producer = card("Mogg Fanatic")
        val changers = card("Shields of Velis Vel")
        val blink = card("Cloudshift")
        val member = card("Child of Night")
        val nonmember = card("Hill Giant")
        val game = scenarioDriver(vampire, producer, changers, blink, member, nonmember)
        val p = game.player1
        val foe = game.player2
        val source = game.putPermanentOnBattlefield(p, vampire.name)
        val first = game.putPermanentOnBattlefield(p, member.name)
        val second = game.putPermanentOnBattlefield(p, member.name)
        val old = checkNotNull(game.state.objectRef(second))
        val otherController = game.putPermanentOnBattlefield(foe, member.name)
        val change = game.putPermanentOnBattlefield(p, nonmember.name)
        val dying = game.putPermanentOnBattlefield(p, producer.name)
        val loop = vampire.script.triggeredAbilities.single().effect as ForEachEffect
        fun membership() = checkNotNull(groupMembersAtEntry(game.state, loop, EffectContext(source, p),
            game.services.predicateEvaluator))
        membership().map { it.ref.entityId }.toSet() shouldBe setOf(source, first, second)
        game.submit(ActivateAbility(p, dying, producer.script.activatedAbilities.single().id,
            targets = listOf(ChosenTarget.Player(foe)))).error shouldBe null
        game.stackSize shouldBe 2
        val shields = game.putCardInHand(p, changers.name)
        game.giveMana(p, Color.WHITE)
        game.castSpell(p, shields, targets = listOf(p)).error shouldBe null
        game.bothPass().error shouldBe null
        val cloudshift = game.putCardInHand(p, blink.name)
        game.giveMana(p, Color.WHITE)
        game.castSpell(p, cloudshift, targets = listOf(second)).error shouldBe null
        game.bothPass().error shouldBe null
        val renewed = checkNotNull(game.state.objectRef(second))
        (renewed.generation > old.generation) shouldBe true
        val memberIds = setOf(source, first, second, change)
        val refs = membership()
        refs.map { it.ref }.toSet() shouldBe memberIds.map(game.state::objectRef).toSet()
        refs.all { it.controller == p && it.owner == p } shouldBe true
        refs.any { it.ref == old } shouldBe false
        val cursor = game.events.size
        game.bothPass().error shouldBe null
        val events = game.events.drop(cursor).filterIsInstance<CountersAddedEvent>()
            .filter { it.counterType == CounterType.PLUS_ONE_PLUS_ONE }
        events.associate { it.entityId to it.amount } shouldBe memberIds.associateWith { 1 }
        events.size shouldBe 4
        events.any { it.entityId == otherController } shouldBe false
        game.stackSize shouldBe 1
    }

    test("Shrieking Mogg excludes only the actual source, and a source-only population is empty") {
        val mogg = card("Shrieking Mogg")
        for (others in listOf(false, true)) {
            val game = scenarioDriver(mogg)
            val p = game.player1
            val peers = if (others) listOf(game.putPermanentOnBattlefield(p, mogg.name),
                game.putPermanentOnBattlefield(game.player2, mogg.name)) else emptyList()
            val land = game.putPermanentOnBattlefield(p, "Forest")
            val source = game.putCardInHand(p, mogg.name)
            game.giveMana(p, Color.RED, 2)
            game.castSpell(p, source).error shouldBe null
            game.bothPass().error shouldBe null
            game.stackSize shouldBe 1
            val loop = mogg.script.triggeredAbilities.single().effect as ForEachEffect
            val group = checkNotNull(groupMembersAtEntry(game.state, loop, EffectContext(source, p),
                game.services.predicateEvaluator))
            group.map { it.ref.entityId }.toSet() shouldBe peers.toSet()
            game.resolvePendingActions()
            game.isTapped(source) shouldBe false
            game.isTapped(land) shouldBe false
            peers.all(game::isTapped) shouldBe true
        }
    }

    test("Wrath of God groups distinct deaths while leaving a noncreature out") {
        val wrath = card("Wrath of God")
        val creature = card("Child of Night")
        val game = scenarioDriver(wrath, creature)
        val p = game.player1
        val own = game.putPermanentOnBattlefield(p, creature.name)
        val opposing = game.putPermanentOnBattlefield(game.player2, creature.name)
        val land = game.putPermanentOnBattlefield(p, "Forest")
        val spell = game.putCardInHand(p, wrath.name)
        game.giveMana(p, Color.WHITE, 4)
        game.castSpell(p, spell).error shouldBe null
        val loop = wrath.script.spellEffect as ForEachEffect
        (loop.space as IterationSpace.Group).noRegenerate shouldBe true
        val members = checkNotNull(groupMembersAtEntry(game.state, loop, EffectContext(spell, p), game.services.predicateEvaluator))
        members.associate { it.ref.entityId to it.controller } shouldBe mapOf(own to p, opposing to game.player2)
        game.resolvePendingActions()
        (own in game.getGraveyard(p)) shouldBe true
        (opposing in game.getGraveyard(game.player2)) shouldBe true
        (land in game.state.getBattlefield()) shouldBe true
    }

    test("Pyroclasm records damage separately and lethal damage only removes the smaller member") {
        val pyroclasm = card("Pyroclasm")
        val small = card("Viscera Seer")
        val large = card("Hill Giant")
        val game = scenarioDriver(pyroclasm, small, large)
        val p = game.player1
        val one = game.putPermanentOnBattlefield(p, small.name)
        val two = game.putPermanentOnBattlefield(game.player2, large.name)
        val land = game.putPermanentOnBattlefield(p, "Forest")
        val source = game.putCardInHand(p, pyroclasm.name)
        game.giveMana(p, Color.RED, 2)
        game.castSpell(p, source).error shouldBe null
        val loop = pyroclasm.script.spellEffect as ForEachEffect
        checkNotNull(groupMembersAtEntry(game.state, loop, EffectContext(source, p), game.services.predicateEvaluator))
            .map { it.ref.entityId }.toSet() shouldBe setOf(one, two)
        val cursor = game.events.size
        game.resolvePendingActions()
        val damage = game.events.drop(cursor).filterIsInstance<DamageDealtEvent>()
        damage.associate { it.targetId to it.amount } shouldBe mapOf(one to 2, two to 2)
        damage.size shouldBe 2
        damage.all { it.sourceId == source } shouldBe true
        (one in game.state.getBattlefield()) shouldBe false
        (two in game.state.getBattlefield()) shouldBe true
        (land in game.state.getBattlefield()) shouldBe true
    }
})
