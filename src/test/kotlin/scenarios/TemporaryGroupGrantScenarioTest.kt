package dev.mtg.assistant

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.engine.support.GameTestDriver
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.effects.GrantActivatedAbilityToGroupEffect
import dev.mtg.assistant.discovery.*
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TemporaryGroupGrantScenarioTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun card(name: String) = checkNotNull(catalog.card(name)) { "Missing native scenario card: $name" }
    fun driver(vararg names: String) = scenarioDriver(*names.map(::card).toTypedArray())
    fun extract(name: String) = PathwayExtractor().extract(listOf(card(name))).actions
    fun grant(name: String) = extract(name).flatMap { it.temporaryGrants }.single()
    fun TemporaryGrant.ability() = (effect as GrantActivatedAbilityToGroupEffect).ability
    fun GameTestDriver.ref(id: EntityId) = checkNotNull(state.objectRef(id))
    fun GameTestDriver.priority(player: EntityId) {
        if (priorityPlayer != player) passPriority(checkNotNull(priorityPlayer)).error shouldBe null
        priorityPlayer shouldBe player
    }
    fun GameTestDriver.cast(name: String, target: EntityId? = null, player: EntityId = player1): EntityId {
        priority(player)
        Color.entries.forEach { giveMana(player,it,10) }
        val spell = putCardInHand(player,name)
        submit(CastSpell(player,spell,target?.let { listOf(ChosenTarget.Permanent(it)) }.orEmpty(),
            paymentStrategy=PaymentStrategy.FromPool)).error shouldBe null
        return spell
    }
    fun GameTestDriver.resolve(grant: TemporaryGrant, verdict: Verdict = Verdict.MATCH): TemporaryGrantObservation {
        val before = state
        val stack = ref(state.stack.last())
        val mark = events.size
        bothPass().error shouldBe null
        val slice = events.drop(mark)
        val seen = grant.observeCreation(before,state,slice,stack,services)
        withClue(seen.reason) { seen.verdict shouldBe verdict }
        if (verdict == Verdict.MATCH) {
            grant.copy(path=grant.path+".effects[0]").observeCreation(before,state,slice,stack,services).verdict shouldBe Verdict.UNKNOWN
            grant.copy(card="Unrelated").observeCreation(before,state,slice,stack,services).verdict shouldBe Verdict.UNKNOWN
            grant.observeCreation(before,state,emptyList(),stack,services).verdict shouldBe Verdict.UNKNOWN
        }
        return seen
    }
    fun GameTestDriver.activate(grant: TemporaryGrant, member: TemporaryGroupMember, controller: EntityId,
        target: EntityId? = null, verdict: Verdict = Verdict.MATCH): TemporaryGrantObservation {
        priority(controller)
        val recipient = member.instance.recipient.entityId
        val action = ActivateAbility(controller,recipient,grant.ability().id,
            target?.let { listOf(ChosenTarget.Permanent(it)) }.orEmpty(),paymentStrategy=PaymentStrategy.FromPool)
        val before = state
        val result = submit(action)
        result.error shouldBe null
        isTapped(recipient) shouldBe true
        val seen = grant.observeActivation(before,state,result.events,member.instance,action,services)
        withClue(seen.reason) { seen.verdict shouldBe verdict }
        grant.observeActivation(before,state,result.events,member.instance,action.copy(playerId=getOpponent(controller)),services)
            .verdict shouldBe Verdict.UNKNOWN
        return seen
    }
    fun GameTestDriver.expire(grant: TemporaryGrant, members: List<TemporaryGroupMember>) {
        passPriorityUntil(Step.END)
        val before = state
        val mark = events.size
        bothPass().error shouldBe null
        if (state.step == Step.CLEANUP && pendingDecision != null) autoResolveDecision()
        for (member in members) {
            val expiry = grant.observeExpiry(before,state,events.drop(mark),member.instance)
            withClue(expiry.reason) { expiry.verdict shouldBe Verdict.MATCH }
            grant.observeAvailability(state,member.instance).verdict shouldBe Verdict.NO_MATCH
        }
    }

    test("Gruesome Slaughter snapshots a mixed group, activates each recipient and expires at cleanup") {
        val plan = grant("Gruesome Slaughter")
        val game = driver(plan.card,"Memnite","Palladium Myr","Hill Giant","Ancient Brontodon","Cryptolith Rite")
        val a = game.putCreatureOnBattlefield(game.player1,"Memnite")
        val b = game.putCreatureOnBattlefield(game.player1,"Palladium Myr")
        game.putCreatureOnBattlefield(game.player1,"Hill Giant")
        game.putCreatureOnBattlefield(game.player2,"Memnite")
        val victim = game.putCreatureOnBattlefield(game.player2,"Ancient Brontodon")
        val rite = game.putPermanentOnBattlefield(game.player1,"Cryptolith Rite")
        listOf(a,b).forEach(game::removeSummoningSickness)
        val spell = game.cast(plan.card)
        val casting = game.ref(spell)
        val mark = game.events.size
        val created = checkNotNull(game.resolve(plan).groupCreation)
        created.origin shouldBe casting
        created.members.map { it.instance.recipient.entityId }.toSet() shouldBe setOf(a,b)
        created.members.map { it.beforeCount to it.afterCount } shouldBe listOf(0 to 1,0 to 1)
        game.events.drop(mark).filterIsInstance<DamageDealtEvent>() shouldBe emptyList()
        val later = game.cast("Memnite")
        game.bothPass().error shouldBe null
        game.state.grantedActivatedAbilities.none { it.entityId == later && it.ability.id == plan.ability().id } shouldBe true
        val ongoing = extract("Cryptolith Rite").flatMap { it.grantedAbilities }.single()
        ongoing.observeAvailability(game.state,game.ref(rite),game.ref(later),game.services).verdict shouldBe Verdict.MATCH
        val damageStart = game.events.size
        for (member in created.members) {
            game.activate(plan,member,game.player1,victim)
            game.bothPass().error shouldBe null
        }
        game.events.drop(damageStart).filterIsInstance<DamageDealtEvent>().associate { it.sourceId to it.amount } shouldBe mapOf(a to 1,b to 2)
        game.expire(plan,created.members)
        game.priority(game.player1)
        (game.submit(ActivateAbility(game.player1,a,plan.ability().id,listOf(ChosenTarget.Permanent(victim)))).error != null) shouldBe true
    }

    test("a completed direct grant has an observable empty recipient set") {
        val plan = grant("Gruesome Slaughter")
        val game = driver(plan.card,"Hill Giant","Memnite")
        game.putCreatureOnBattlefield(game.player1,"Hill Giant")
        game.putCreatureOnBattlefield(game.player2,"Memnite")
        game.cast(plan.card)
        checkNotNull(game.resolve(plan).groupCreation).members shouldBe emptyList()
        game.state.grantedActivatedAbilities shouldBe emptyList()
    }

    test("the group remains bound after a color and control change, and renewal preserves only the stack obligation") {
        val plan = grant("Gruesome Slaughter")
        val game = driver(plan.card,"Palladium Myr","Blind Seer","Flash Conscription","Cloudshift","Ancient Brontodon")
        val host = game.putCreatureOnBattlefield(game.player1,"Palladium Myr")
        val old = game.ref(host)
        val seer = game.putCreatureOnBattlefield(game.player1,"Blind Seer")
        val victim = game.putCreatureOnBattlefield(game.player1,"Ancient Brontodon")
        game.removeSummoningSickness(host)
        game.cast(plan.card)
        val member = checkNotNull(game.resolve(plan).groupCreation).members.single()
        game.submit(ActivateAbility(game.player1,seer,card("Blind Seer").script.activatedAbilities.single().id,
            listOf(ChosenTarget.Permanent(host)),paymentStrategy=PaymentStrategy.FromPool)).error shouldBe null
        game.bothPass().error shouldBe null
        val color = checkNotNull(game.pendingDecision as? ChooseColorDecision)
        game.submitDecision(color.playerId,ColorChosenResponse(color.id,Color.BLUE)).error shouldBe null
        game.state.projectedState.getColors(host) shouldBe setOf(Color.BLUE.name)
        plan.observeAvailability(game.state,member.instance).verdict shouldBe Verdict.MATCH
        game.cast("Flash Conscription",host,game.player2)
        game.bothPass().error shouldBe null
        plan.observeAvailability(game.state,member.instance).recipientController shouldBe game.player2
        member.controllerAtResolution shouldBe game.player1
        val activation = game.activate(plan,member,game.player2,victim)
        game.cast("Cloudshift",host,game.player2)
        game.bothPass().error shouldBe null
        game.state.isCurrentObject(old) shouldBe false
        game.state.grantedActivatedAbilities.none { it.entityId == host && it.ability.id == plan.ability().id } shouldBe true
        plan.observeAvailability(game.state,member.instance).verdict shouldBe Verdict.NO_MATCH
        plan.observePersistence(game.state,activation).verdict shouldBe Verdict.MATCH
        game.resolvePendingActions()
        plan.observePersistence(game.state,activation).verdict shouldBe Verdict.NO_MATCH
    }

    test("magecraft resolves on its current Spirit group and equal later entries leave supplier attribution unknown") {
        val plan = grant("Lorehold Apprentice")
        val game = driver(plan.card,"Kami of Ancient Law","Lantern Kami","Run Wild","Hill Giant")
        game.putCreatureOnBattlefield(game.player1,plan.card)
        val a = game.putCreatureOnBattlefield(game.player1,"Kami of Ancient Law")
        val b = game.putCreatureOnBattlefield(game.player1,"Lantern Kami")
        val unrelated = game.putCreatureOnBattlefield(game.player1,"Hill Giant")
        listOf(a,b).forEach(game::removeSummoningSickness)
        game.cast("Run Wild",unrelated)
        val first = checkNotNull(game.resolve(plan).groupCreation)
        first.members.map { it.instance.recipient.entityId }.toSet() shouldBe setOf(a,b)
        val oldSingle = game.resolve(grant("Run Wild"))
        oldSingle.instance?.recipient shouldBe game.ref(unrelated)
        oldSingle.groupCreation shouldBe null
        val firstMember = first.members.single { it.instance.recipient.entityId == a }
        game.activate(plan,firstMember,game.player1)
        val mark = game.events.size
        game.bothPass().error shouldBe null
        game.events.drop(mark).filterIsInstance<DamageDealtEvent>().single().let {
            it.sourceId shouldBe a
            it.targetId shouldBe game.player2
            it.amount shouldBe 1
        }
        val later = game.cast("Lantern Kami")
        game.bothPass().error shouldBe null
        game.state.grantedActivatedAbilities.none { it.entityId == later && it.ability.id == plan.ability().id } shouldBe true
        game.cast("Run Wild",unrelated)
        val second = checkNotNull(game.resolve(plan).groupCreation)
        second.members.associate { it.instance.recipient.entityId to (it.beforeCount to it.afterCount) } shouldBe
            mapOf(a to (1 to 2),b to (1 to 2),later to (0 to 1))
        game.bothPass().error shouldBe null
        game.activate(plan,second.members.single { it.instance.recipient.entityId == b },game.player1,verdict=Verdict.UNKNOWN)
        game.bothPass().error shouldBe null
        game.state.grantedActivatedAbilities.count { it.entityId == b && it.ability.id == plan.ability().id } shouldBe 2
    }

    test("Sorin's actual loyalty grant expires independently of the control it enabled") {
        val plan = grant("Sorin, Vampire Lord")
        val game = driver(plan.card,"Doubling Season","Vampire Nighthawk","Hill Giant")
        repeat(2) { game.putPermanentOnBattlefield(game.player1,"Doubling Season") }
        val vampire = game.putCreatureOnBattlefield(game.player1,"Vampire Nighthawk")
        game.removeSummoningSickness(vampire)
        val victim = game.putCreatureOnBattlefield(game.player2,"Hill Giant")
        val sorin = game.cast(plan.card)
        game.bothPass().error shouldBe null
        game.submit(ActivateAbility(game.player1,sorin,card(plan.card).script.activatedAbilities[2].id)).error shouldBe null
        val member = checkNotNull(game.resolve(plan).groupCreation).members.single()
        member.instance.recipient shouldBe game.ref(vampire)
        game.state.projectedState.getController(victim) shouldBe game.player2
        game.activate(plan,member,game.player1,victim)
        game.bothPass().error shouldBe null
        game.state.projectedState.getController(victim) shouldBe game.player1
        game.expire(plan,listOf(member))
        game.state.projectedState.getController(victim) shouldBe game.player1
    }

    test("Shade's Breath executes earlier changes while exact intermediate membership remains unknown") {
        val plan = grant("Shade's Breath")
        val game = driver(plan.card,"Memnite","Hill Giant")
        val own = game.putCreatureOnBattlefield(game.player1,"Memnite")
        val other = game.putCreatureOnBattlefield(game.player2,"Hill Giant")
        game.state.projectedState.getColors(own) shouldBe emptySet<String>()
        game.cast(plan.card)
        game.resolve(plan,Verdict.UNKNOWN).groupCreation shouldBe null
        game.state.projectedState.getColors(own) shouldBe setOf(Color.BLACK.name)
        game.state.projectedState.hasSubtype(own,"Shade") shouldBe true
        game.state.projectedState.hasSubtype(other,"Shade") shouldBe false
        game.state.grantedActivatedAbilities.filter { it.ability.id == plan.ability().id }.map { it.entityId } shouldBe listOf(own)
    }

    test("Firja's native chapter II adds Angel entries while exact chapter attribution stays unknown") {
        val plan = grant("Firja's Retribution")
        val game = driver(plan.card,"Youthful Valkyrie")
        game.cast(plan.card)
        game.resolvePendingActions()
        val angel = game.tokenIds(game.player1).single()
        game.passPriorityUntil(Step.PRECOMBAT_MAIN,game.player2)
        game.passPriorityUntil(Step.PRECOMBAT_MAIN,game.player1)
        game.resolve(plan,Verdict.UNKNOWN).groupCreation shouldBe null
        game.state.grantedActivatedAbilities.filter { it.ability.id == plan.ability().id }.map { it.entityId } shouldBe listOf(angel)
        val late = game.cast("Youthful Valkyrie")
        game.resolvePendingActions()
        game.state.grantedActivatedAbilities.none { it.entityId == late && it.ability.id == plan.ability().id } shouldBe true
    }
})
