package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.player.ManaPoolComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.research.StepRecord
import kotlinx.serialization.Serializable

@Serializable
internal data class ContributionObservation(val at: Int, val chain: String, val stage: Int, val detail: String)

private data class PaidOutlet(val source: EntityId, val payer: EntityId, val target: EntityId, val chain: String,
    val depth: Int)
private data class LinkedDeath(val source: EntityId, val chain: String, val depth: Int)

/** Follow only the original replacement, a spell paid by it, and directly linked stack objects. */
internal class ContinuationContribution(
    private val token: ObjectRef, private val pressure: EntityId?,
    private val focal: EntityId, private val opponent: EntityId
) {
    val observations = mutableListOf<ContributionObservation>()
    private var producedMana = false
    private var pressureSurvived = false
    private var pressurePending = pressure != null
    private val paidSpells = mutableSetOf<EntityId>()
    private val newOutlets = mutableMapOf<EntityId, ObjectRef>()
    private val usedOutlets = mutableSetOf<ObjectRef>()
    private val activations = mutableMapOf<EntityId, PaidOutlet>()
    private val replenishments = mutableMapOf<EntityId, LinkedDeath>()
    private val drains = mutableMapOf<EntityId, LinkedDeath>()

    fun frontier(state: GameState): String? = when {
        state.stack.any { it in paidSpells || it in activations || it in replenishments || it in drains ||
            (pressurePending && it == pressure) } -> "linked stack"
        newOutlets.values.any { it !in usedOutlets && state.isCurrentObject(it) } -> "new outlet"
        pressureSurvived && state.isCurrentObject(token) -> "retained replacement"
        producedMana && state.getEntity(focal)?.get<ManaPoolComponent>()?.manaBySource?.containsKey(token.entityId) == true ->
            "floating source mana"
        else -> null
    }

    fun observe(at: Int, row: StepRecord, before: GameState, after: GameState) {
        if (row.outcome is Outcome.Rejected) return
        val events = row.events
        val moves = events.filterIsInstance<ZoneChangeEvent>()
        val deaths = moves.filter { it.isBattlefieldDeparture && it.toZone == Zone.GRAVEYARD }
        val damage = events.filterIsInstance<DamageDealtEvent>()
        val triggers = events.filterIsInstance<AbilityTriggeredEvent>().filter { it.controllerId == focal }
        val tokenDeath = deaths.singleOrNull { it.oldObject == token }
        val tokenId = token.entityId
        fun record(chain: String, depth: Int, detail: String) {
            observations += ContributionObservation(at, chain, depth, detail)
        }

        if (pressurePending && pressure != null) {
            val hit = damage.singleOrNull { it.sourceId == pressure && it.targetId == tokenId }
            if (hit != null && before.isCurrentObject(token)) {
                pressureSurvived = after.isCurrentObject(token)
                record(if (pressureSurvived) "pressure survival" else "pressure kill", 1,
                    "$pressure -> $tokenId, ${hit.amount} damage")
            }
            if (events.any { it is SpellFizzledEvent && it.spellEntityId == pressure }) {
                record("pressure fizzle", 1, "$pressure aimed at $tokenId")
            }
            pressurePending = pressure in after.stack
        }

        val mana = events.filterIsInstance<ManaAddedEvent>().singleOrNull { it.sourceId == tokenId &&
            it.playerId == focal && it.colorless == 1 }
        if (tokenDeath?.wasSacrificed == true && mana != null) {
            producedMana = true
            record("Scion mana", 1, "$tokenId produced one colorless")
        }
        for (cast in events.filterIsInstance<SpellCastEvent>()) {
            if (producedMana && cast.casterId == focal && tokenId in cast.spentManaSourceIds &&
                cast.cardName == "Goblin Bombardment") {
                paidSpells += cast.spellEntityId
                record("Scion-paid outlet cast", 2, "$tokenId -> ${cast.spellEntityId}; sources ${cast.spentManaSourceIds}")
            }
        }
        for (arrival in moves.filter { it.toZone == Zone.BATTLEFIELD && it.entityId in paidSpells }) {
            if (events.any { it is ResolvedEvent && it.entityId == arrival.entityId }) {
                newOutlets[arrival.entityId] = checkNotNull(after.objectRef(arrival.entityId))
                record("Scion-paid outlet established", 3, "${arrival.entityId} entered")
            }
        }

        val used = events.filterIsInstance<AbilityActivatedEvent>()
            .singleOrNull { it.sourceName == "Goblin Bombardment" && it.controllerId == focal }
        val usedId = used?.abilityEntityId
        val action = row.submission as? ActivateAbility
        val payer = events.filterIsInstance<PermanentsSacrificedEvent>().singleOrNull { it.playerId == focal }
            ?.permanentIds?.singleOrNull()
        val target = when (val choice = action?.targets?.singleOrNull()) {
            is ChosenTarget.Player -> choice.playerId
            is ChosenTarget.Permanent -> choice.entityId
            else -> null
        }
        if (used != null && usedId != null && used.sourceId == action?.sourceId && payer != null && target != null) {
            val newOutlet = newOutlets[used.sourceId]?.takeIf(before::isCurrentObject)
            val paidWithToken = payer == tokenId && tokenDeath?.wasSacrificed == true
            if (newOutlet != null || paidWithToken) {
                val chain = when {
                    newOutlet != null -> "Scion-paid outlet"
                    pressureSurvived -> "retained Zombie"
                    else -> "replacement outlet"
                }
                val depth = if (newOutlet != null) 4 else if (pressureSurvived) 2 else 1
                if (newOutlet != null) usedOutlets += newOutlet
                activations[usedId] = PaidOutlet(used.sourceId, payer, target, chain, depth)
                record("$chain activation", depth, "$payer paid $usedId from ${used.sourceId}, targeting $target")
                if (deaths.size == 1 && deaths.single().entityId == payer) {
                    for (trigger in triggers.filter { it.sourceName == "Zulaport Cutthroat" }) {
                        trigger.abilityEntityId?.let { drains[it] = LinkedDeath(trigger.sourceId, chain, depth + 1) }
                    }
                }
            }
        }

        val resolution = isolatedAbilityResolution(events)
        if (resolution != null) {
            val id = checkNotNull(resolution.abilityEntityId)
            val payment = activations.remove(id)?.takeIf { it.source == resolution.sourceId }
            val hit = payment?.let { paid -> damage.singleOrNull { it.sourceId == paid.source && it.targetId == paid.target } }
            if (payment != null && hit != null) {
                val kill = deaths.singleOrNull { it.entityId == hit.targetId }
                val effect = when {
                    hit.targetId == opponent -> "opponent damage"
                    hit.targetId == focal -> "focal damage"
                    kill != null -> "creature kill"
                    else -> "creature damage"
                }
                record("${payment.chain} $effect", payment.depth + 1, "$id -> ${hit.targetId}, ${hit.amount} damage")
                if (kill != null && deaths.size == 1 && kill.entityName in setOf("Doomed Dissenter", "Carrier Thrall")) {
                    val trigger = triggers.singleOrNull { it.sourceId == kill.entityId }
                    trigger?.abilityEntityId?.let {
                        replenishments[it] = LinkedDeath(kill.entityId, payment.chain, payment.depth + 2)
                    }
                }
            }
            val replenish = replenishments.remove(id)?.takeIf { it.source == resolution.sourceId }
            if (replenish != null) {
                val birth = moves.singleOrNull { it.fromZone == null && it.toZone == Zone.BATTLEFIELD &&
                    it.ownerId == focal && it.entityName in setOf("Zombie Token", "Eldrazi Scion Token") }
                if (birth != null) record("${replenish.chain} replacement", replenish.depth, "$id -> ${birth.entityId}")
            }
            val drain = drains.remove(id)?.takeIf { it.source == resolution.sourceId }
            val life = events.filterIsInstance<LifeChangedEvent>()
            if (drain != null && life.any { it.playerId == focal && it.reason == LifeChangeReason.LIFE_GAIN &&
                    it.newLife - it.oldLife == 1 } && life.any { it.playerId == opponent &&
                    it.reason == LifeChangeReason.LIFE_LOSS && it.oldLife - it.newLife == 1 }) {
                record("${drain.chain} drain", drain.depth, "$id from ${drain.source}, focal +1 / opponent -1")
            }
        }
        val vanished = (before.stack - after.stack.toSet()).singleOrNull()
        val fizzled = events.filterIsInstance<AbilityFizzledEvent>().singleOrNull()
        val fizzledPayment = activations[vanished]?.takeIf { it.source == fizzled?.sourceId }
        if (fizzledPayment != null) {
            activations.remove(vanished)
            record("${fizzledPayment.chain} fizzle", fizzledPayment.depth + 1,
                "$vanished aimed at ${fizzledPayment.target}; ${fizzled?.reason}")
        }
    }
}
