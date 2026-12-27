package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import kotlinx.serialization.Serializable

@Serializable
internal data class DisruptionTime(val at: Int, val turn: Int)

@Serializable
internal data class CapabilityLoss(val time: DisruptionTime, val visit: ObjectRef, val destination: ObjectRef?,
    val zone: Zone, val inBoltHitTransaction: Boolean, val retainedTokens: List<ObjectRef>,
    val remainingCreatures: Int, val remainingNonlands: List<String>)

@Serializable
internal data class DisruptionReceipt(
    val exposure: DisruptionTime? = null, val attempt: DisruptionTime? = null, val cast: DisruptionTime? = null,
    val target: ObjectRef? = null, val settlement: DisruptionTime? = null, val outcome: String? = null,
    val damage: Int? = null, val toughness: Int? = null, val detail: String? = null, val loss: CapabilityLoss? = null,
    val routed: DisruptionTime? = null, val zoneChoice: Boolean? = null
)

/** Observe the exact staged removal spell and the battlefield visit chosen as its native target. */
internal class CommanderDisruption(private val pressure: CommanderPressure, private val start: Start,
    inherited: DisruptionReceipt?) {
    private val focal = start.players.first()
    private val bolt = pressure.bolt(start)
    private val commander = pressure.commander(start)
    var evidence = inherited ?: DisruptionReceipt()
        private set

    fun development(offers: List<ProductionChoice>): List<ProductionChoice> =
        if (evidence.routed == null) offers else offers.map {
            if (it.family == "ESTABLISH_COMMAND") it.copy(family = "RECOVER_COMMAND") else it
        }

    fun alternatives(state: GameState, offers: List<LegalAction>, production: List<ProductionChoice>): ProductionChoice? {
        if (evidence.exposure == null || state.priorityPlayerId != focal) return null
        val inHand = evidence.attempt == null && state.logicalZone(bolt)?.zoneType == Zone.HAND
        val threatened = evidence.settlement == null && bolt in state.stack &&
            evidence.target?.let(state::isCurrentObject) == true
        if (!inHand && !threatened) return null
        val activation = production.asSequence().filter { it.family == "PRODUCER_ACTIVATE" }
            .map { it.choices.first() }.firstOrNull { (it.action as ActivateAbility).sourceId == commander }
        val cast = plainCasts(state, offers).firstOrNull()?.let { CoverageChoice(state.cardName(it.cardId), it) }
        val payment = sacrificeQuotes(state, offers, focal).firstOrNull()?.completions()?.firstOrNull()
            ?.let { CoverageChoice(state.cardName(it.sourceId), it) }
        val choices = listOfNotNull(activation, cast, payment).distinctBy { it.action }.take(2)
        if (choices.isEmpty()) return null
        return ProductionChoice(if (threatened) "THREAT_RESPONSE" else "EXPOSED_PRODUCER",
            choices + CoverageChoice("pass", PassPriority(focal)))
    }

    fun routing(state: GameState, question: PendingDecision): List<CoverageChoice> {
        val graveyard = evidence.loss?.destination ?: return emptyList()
        if (question.playerId != focal || state.commanderChoiceForDeath(graveyard) != question) return emptyList()
        return listOf(true, false).map { accept ->
            CoverageChoice(if (accept) "return to command" else "leave in graveyard",
                SubmitDecision(focal, YesNoResponse(question.id, accept)))
        }
    }

    fun observe(at: Int, row: StepRecord, before: GameState, after: GameState, attribution: EvaluationAttribution) {
        val whenObserved = DisruptionTime(at, row.turn)
        if (evidence.exposure == null && row.outcome !is Outcome.Rejected && pressure.canRelease(start, after)) {
            evidence = evidence.copy(exposure = DisruptionTime(at, after.turnNumber))
        }
        if (evidence.exposure == null) return
        val action = row.submission as? CastSpell
        val target = (action?.targets?.singleOrNull() as? ChosenTarget.Permanent)?.entityId
        if (action?.cardId == bolt && target == commander) {
            evidence = evidence.copy(attempt = evidence.attempt ?: whenObserved, target = before.objectRef(commander),
                detail = (row.outcome as? Outcome.Rejected)?.reason?.toString())
        }
        if (evidence.target == null) return
        if (row.events.any { it is SpellCastEvent && it.spellEntityId == bolt && it.casterId == start.players.last() })
            evidence = evidence.copy(cast = whenObserved)

        val hit = row.events.filterIsInstance<DamageDealtEvent>().singleOrNull {
            it.sourceId == bolt && it.targetId == commander && evidence.target?.let(before::isCurrentObject) == true
        }
        val moves = row.events.filterIsInstance<ZoneChangeEvent>()
        val lost = moves.firstOrNull { evidence.settlement == null && it.isBattlefieldDeparture && it.oldObject == evidence.target }
        if (evidence.loss == null && lost != null) {
            val remaining = after.controlledBattlefield(focal)
            evidence = evidence.copy(loss = CapabilityLoss(whenObserved, checkNotNull(lost.oldObject), lost.newObject,
                lost.toZone, hit != null, attribution.currentTokenEntries(after).map(TokenEntry::ref),
                remaining.count { after.projectedState.isCreature(it) },
                remaining.filterNot { after.projectedState.hasType(it, "LAND") }.map(after::cardName).sorted()))
        }
        val decision = before.pendingDecision
        val response = (row.submission as? SubmitDecision)?.response as? YesNoResponse
        if (response != null && decision != null && row.outcome !is Outcome.Rejected && routing(before, decision).isNotEmpty())
            evidence = evidence.copy(zoneChoice = response.choice)
        if (evidence.loss != null && moves.any { it.entityId == commander && it.toZone == Zone.COMMAND })
            evidence = evidence.copy(routed = evidence.routed ?: whenObserved)

        val fizzle = row.events.filterIsInstance<SpellFizzledEvent>().firstOrNull { it.spellEntityId == bolt }
        val result = when {
            hit != null -> if (lost != null) "HIT_LOST" else "HIT_STAYED"
            fizzle != null -> "FIZZLED"
            row.events.any { it is SpellCounteredEvent && it.spellEntityId == bolt } -> "COUNTERED"
            row.events.any { it is ResolvedEvent && it.entityId == bolt } -> "RESOLVED_WITHOUT_HIT"
            else -> null
        }
        if (result != null)
            evidence = evidence.copy(settlement = whenObserved, outcome = result, damage = hit?.amount,
                toughness = hit?.targetToughnessAtDamage, detail = fizzle?.reason)
    }
}
