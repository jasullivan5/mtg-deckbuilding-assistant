package dev.mtg.assistant

import com.wingedsheep.engine.core.ActivateAbility
import com.wingedsheep.engine.core.ActionProcessor
import com.wingedsheep.engine.core.CastSpell
import com.wingedsheep.engine.core.DamageDealtEvent
import com.wingedsheep.engine.core.GameEvent
import com.wingedsheep.engine.core.PassPriority
import com.wingedsheep.engine.core.PaymentStrategy
import com.wingedsheep.engine.core.SpellFizzledEvent
import com.wingedsheep.engine.state.components.identity.ControllerComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.engine.support.GameTestDriver
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.conditions.EntityMatches
import com.wingedsheep.sdk.scripting.filters.unified.Scope
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import dev.mtg.assistant.discovery.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class AttachmentContributionScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name))
    fun root(name: String): ActionEvidence = PathwayExtractor().extract(listOf(card(name))).actions.single { it.path == "script" }
    fun GameTestDriver.priority(player: EntityId) {
        if (priorityPlayer != player) passPriority(checkNotNull(priorityPlayer)).error shouldBe null
        priorityPlayer shouldBe player
    }

    for ((land, present) in listOf("Mountain" to true, "Forest" to false, "Blood Crypt" to false)) {
        test("Caves can enchant $land but its toughness contribution follows the host condition") {
            val d = scenarioDriver(card("Goblin Caves"), card("Goblin Piker"), card("Hill Giant"),
                card(land), card("Stone Rain"), card("Sea's Claim"))
            val me = d.player1
            val them = d.player2
            val host = d.putLandOnBattlefield(them, land)
            val mine = d.putCreatureOnBattlefield(me, "Goblin Piker")
            val theirs = d.putCreatureOnBattlefield(them, "Goblin Piker")
            val other = d.putCreatureOnBattlefield(me, "Hill Giant")
            val action = root("Goblin Caves")
            val relation = checkNotNull(action.attachment)
            val stat = relation.dependencies.single()
            val spell = d.putCardInHand(me, "Goblin Caves")
            val before = checkNotNull(d.state.objectRef(spell))
            val myGoblin = checkNotNull(d.state.objectRef(mine))
            relation.observePrerequisites(action, stat, d.state, d.services, before, myGoblin)
                .attachment.verdict shouldBe Verdict.NO_MATCH

            d.giveMana(me, Color.RED, 3)
            d.submit(CastSpell(me, spell, listOf(ChosenTarget.Permanent(host)), paymentStrategy = PaymentStrategy.FromPool))
                .error shouldBe null
            d.resolvePendingActions()
            val attachment = checkNotNull(d.state.objectRef(spell))
            val current = relation.observePrerequisites(action, stat, d.state, d.services, attachment, myGoblin)
            current.attachment.verdict shouldBe Verdict.MATCH
            current.attachment.host shouldBe d.state.objectRef(host)
            current.attachment.hostController shouldBe them
            current.hostCondition shouldBe if (present) Verdict.MATCH else Verdict.NO_MATCH
            current.recipientMembership shouldBe Verdict.MATCH
            relation.observePrerequisites(action, stat, d.state, d.services, attachment, checkNotNull(d.state.objectRef(other)))
                .recipientMembership shouldBe Verdict.NO_MATCH
            val toughness = if (present) 3 else 1
            d.state.projectedState.getToughness(mine) shouldBe toughness
            d.state.projectedState.getToughness(theirs) shouldBe toughness
            d.state.projectedState.getToughness(other) shouldBe 3

            if (present) {
                d.priority(me)
                d.giveMana(me, Color.BLUE, 1)
                d.submit(CastSpell(me, d.putCardInHand(me, "Sea's Claim"), listOf(ChosenTarget.Permanent(host)),
                    paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
                d.resolvePendingActions()
                val changed = relation.observePrerequisites(action, stat, d.state, d.services, attachment, myGoblin)
                changed.attachment.host shouldBe current.attachment.host
                changed.attachment.verdict shouldBe Verdict.MATCH
                changed.hostCondition shouldBe Verdict.NO_MATCH
                d.state.projectedState.getToughness(mine) shouldBe 1
                println("ATTACHMENT_CONTEXT caves retainedHost=true changedToIsland=true gate=${changed.hostCondition} toughness=1")
            }
            d.priority(me)
            d.giveMana(me, Color.RED, 3)
            d.submit(CastSpell(me, d.putCardInHand(me, "Stone Rain"), listOf(ChosenTarget.Permanent(host)),
                paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
            d.resolvePendingActions()
            relation.observePrerequisites(action, stat, d.state, d.services, attachment, myGoblin)
                .attachment.verdict shouldBe Verdict.NO_MATCH
            d.state.projectedState.getToughness(mine) shouldBe 1
            d.state.projectedState.getToughness(theirs) shouldBe 1
            println("ATTACHMENT_CONTEXT caves host=$land gate=${current.hostCondition} toughness=$toughness after=1")
        }
    }

    test("Helm equip, ongoing toughness and targeting protection have separate native prerequisites") {
        val d = scenarioDriver(card("Champion's Helm"), card("Krenko, Mob Boss"), card("Goblin Piker"),
            card("Shock"), card("Shatter"), card("Switcheroo"))
        val me = d.player1
        val them = d.player2
        val legendary = d.putCreatureOnBattlefield(me, "Krenko, Mob Boss")
        val ordinary = d.putCreatureOnBattlefield(me, "Goblin Piker")
        val opposing = d.putCreatureOnBattlefield(them, "Goblin Piker")
        val helm = d.putCardInHand(me, "Champion's Helm")
        val action = root("Champion's Helm")
        val relation = checkNotNull(action.attachment)
        val (stats, keyword) = relation.dependencies
        val equip = card("Champion's Helm").script.activatedAbilities.single()

        d.giveColorlessMana(me, 3)
        d.submit(CastSpell(me, helm, paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.resolvePendingActions()
        val source = checkNotNull(d.state.objectRef(helm))
        fun observe(dependency: AttachmentDependency, recipient: EntityId) =
            relation.observePrerequisites(action, dependency, d.state, d.services, source, checkNotNull(d.state.objectRef(recipient)))
        fun equipAction(host: EntityId) = ActivateAbility(me, helm, equip.id, listOf(ChosenTarget.Permanent(host)))
        observe(stats, legendary).attachment.verdict shouldBe Verdict.NO_MATCH
        d.state.projectedState.getToughness(legendary) shouldBe 3
        d.priority(me)
        (d.submit(equipAction(legendary)).error != null) shouldBe true
        d.giveColorlessMana(me, 1)
        (d.submit(equipAction(opposing)).error != null) shouldBe true
        d.submit(equipAction(ordinary)).error shouldBe null
        d.resolvePendingActions()
        observe(stats, ordinary).recipientMembership shouldBe Verdict.MATCH
        observe(keyword, ordinary).hostCondition shouldBe Verdict.NO_MATCH
        d.state.projectedState.getToughness(ordinary) shouldBe 3
        d.state.projectedState.hasKeyword(ordinary, Keyword.HEXPROOF) shouldBe false

        d.priority(me)
        d.giveColorlessMana(me, 1)
        d.submit(equipAction(legendary)).error shouldBe null
        d.resolvePendingActions()
        observe(stats, ordinary).recipientMembership shouldBe Verdict.NO_MATCH
        observe(keyword, legendary).hostCondition shouldBe Verdict.MATCH
        d.state.projectedState.getToughness(legendary) shouldBe 5
        d.state.projectedState.hasKeyword(legendary, Keyword.HEXPROOF) shouldBe true
        val processor = ActionProcessor(d.services)
        val opposingShock = d.putCardInHand(them, "Shock")
        d.giveMana(them, Color.RED, 1)
        d.priority(me)
        val responseWindow = processor.process(d.state, PassPriority(me)).result
        responseWindow.error shouldBe null
        processor.process(responseWindow.state, CastSpell(them, opposingShock,
            listOf(ChosenTarget.Permanent(legendary)))).result.error.orEmpty().contains("hexproof") shouldBe true

        d.priority(me)
        d.giveMana(me, Color.BLUE, 5)
        d.submit(CastSpell(me, d.putCardInHand(me, "Switcheroo"),
            listOf(ChosenTarget.Permanent(legendary), ChosenTarget.Permanent(opposing)),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.resolvePendingActions()
        observe(stats, legendary).attachment.hostController shouldBe them
        observe(keyword, legendary).hostCondition shouldBe Verdict.MATCH
        d.state.projectedState.hasKeyword(legendary, Keyword.HEXPROOF) shouldBe true
        val shock = d.putCardInHand(me, "Shock")
        d.priority(me)
        d.giveMana(me, Color.RED, 1)
        // Native defect diagnostic on an immutable branch. Rules require rejection here just as above.
        val boundary = d.state
        val offered = d.services.legalActionEnumerator.enumerate(boundary, me)
            .single { (it.action as? CastSpell)?.cardId == shock }
        val announced = processor.process(boundary, CastSpell(me, shock, listOf(ChosenTarget.Permanent(legendary)))).result
        var fizzled = false
        if (announced.error == null) {
            var state = announced.state
            val events = mutableListOf<GameEvent>()
            repeat(2) {
                val passed = processor.process(state, PassPriority(checkNotNull(state.priorityPlayerId))).result
                passed.error shouldBe null
                state = passed.state
                events.addAll(passed.events)
            }
            fizzled = events.any { it is SpellFizzledEvent }
            fizzled shouldBe true
            events.filterIsInstance<DamageDealtEvent>().none { it.targetId == legendary } shouldBe true
        } else {
            announced.error.orEmpty().contains("hexproof") shouldBe true
        }
        val stored = boundary.getEntity(legendary)?.get<ControllerComponent>()?.playerId
        println("ATTACHMENT_CONTEXT transferredHost storedController=$stored projectedController=$them caster=$me " +
            "listedTarget=${legendary in offered.validTargets.orEmpty()} announcementAccepted=${announced.error == null} fizzled=$fizzled")
        d.state shouldBe boundary

        d.priority(them)
        d.giveMana(them, Color.RED, 2)
        d.submit(CastSpell(them, d.putCardInHand(them, "Shatter"), listOf(ChosenTarget.Permanent(helm)),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        d.resolvePendingActions()
        observe(keyword, legendary).attachment.verdict shouldBe Verdict.NO_MATCH
        d.state.projectedState.hasKeyword(legendary, Keyword.HEXPROOF) shouldBe false
        d.state.projectedState.getToughness(legendary) shouldBe 3
        d.priority(me)
        d.giveMana(me, Color.RED, 1)
        d.submit(CastSpell(me, shock, listOf(ChosenTarget.Permanent(legendary)),
            paymentStrategy = PaymentStrategy.FromPool)).error shouldBe null
        println("ATTACHMENT_CONTEXT helm equip={1} plainToughness=3 legendaryToughness=5 originalOpposingShockRejected=true " +
            "changedController=true after=3 opposingShockAcceptedAfterRemoval=true")
    }

    test("configured queries keep recipient, gate and operation tied to the same declaration") {
        val names = listOf("Goblin Caves", "Goblin Shrine", "Champion's Helm", "Sword of the Animist", "Blackblade Reforged",
            "Holy Strength", "Flight", "Goblin Piker")
        val candidates = names.map(::card)
        val pop = discoveryPopulation(catalog, "Kenrith, the Returned King")
        fun report(config: FocusedConfiguration) =
            evaluateFocused(catalog, pop, candidates, config.family.id, scopedEvidence = true, configuration = config)
        val toughness = report(FocusedConfiguration.Characteristics(Characteristic.TOUGHNESS, recipient = ModificationRecipient.OPPOSING,
            duration = ModificationDuration.ONGOING))
        val caves = toughness.results.single { it.card == "Goblin Caves" }
        caves.verdict shouldBe Verdict.MATCH
        caves.abilityPath shouldBe "script.staticAbilities[0].ability"
        val rootId = caves.statModification?.attachmentSourceId
        val attachment = checkNotNull(toughness.actions.single { it.id == rootId }.attachment)
        val dependency = attachment.dependencies.single()
        dependency.recipientGroup?.scope shouldBe Scope.Battlefield
        (dependency.condition as EntityMatches).entity shouldBe EffectTarget.EnchantedPermanent
        dependency.conditionSupport shouldBe Verdict.MATCH
        toughness.results.single { it.card == "Goblin Shrine" }.verdict shouldBe Verdict.NO_MATCH
        toughness.results.single { it.card == "Holy Strength" }.verdict shouldBe Verdict.MATCH
        toughness.results.single { it.card == "Sword of the Animist" }.verdict shouldBe Verdict.MATCH
        toughness.results.single { it.card == "Champion's Helm" }.statModification?.recipient shouldBe StatRecipient.ATTACHED_HOST
        toughness.results.none { it.card == "Goblin Piker" || it.card == "Blackblade Reforged" } shouldBe true
        root("Blackblade Reforged").attachment?.dependencies?.single()?.verdict shouldBe Verdict.UNKNOWN

        val hexproof = report(FocusedConfiguration.Keywords(Keyword.HEXPROOF, duration = ModificationDuration.ONGOING))
        val helm = hexproof.results.single { it.card == "Champion's Helm" }
        helm.verdict shouldBe Verdict.MATCH
        helm.keywordOperation?.ongoingConditionPath shouldBe "script.staticAbilities[1].condition"
        val equipped = checkNotNull(hexproof.actions.single { it.id == helm.keywordOperation?.attachmentSourceId }.attachment)
        equipped.equipRoutes.single().manaCost shouldBe "{1}"
        equipped.dependencies.single { it.path == helm.abilityPath }.conditionSupport shouldBe Verdict.MATCH
        hexproof.results.single { it.card == "Flight" }.verdict shouldBe Verdict.NO_MATCH
        report(FocusedConfiguration.Keywords(Keyword.FLYING, duration = ModificationDuration.ONGOING))
            .results.single { it.card == "Flight" }.verdict shouldBe Verdict.MATCH
        report(FocusedConfiguration.Keywords(Keyword.HEXPROOF, duration = ModificationDuration.END_OF_TURN))
            .results.single { it.card == "Champion's Helm" }.verdict shouldBe Verdict.NO_MATCH
    }
})
