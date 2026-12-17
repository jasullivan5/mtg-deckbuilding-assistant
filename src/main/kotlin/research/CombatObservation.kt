package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.sdk.core.Zone
import kotlinx.serialization.Serializable

@Serializable
internal data class CombatBlockWitness(
    val submission: Int, val turn: Int, val assignments: Map<String, List<String>>
)

@Serializable
internal data class CombatExchangeWitness(
    val submission: Int, val turn: Int, val attackerDamaged: String, val blocker: String,
    val damage: Int, val diedInTransaction: Boolean
)

@Serializable
internal data class CombatObservation(
    val deployedAt: Int?, val deployedTurn: Int?, val defendersDeployed: Int,
    val focalAttackDeclarations: Int, val focalAttackers: Int, val blockWindows: Int,
    val windowsWithStagedDefenderListed: Int, val windowsWithStagedBlock: Int,
    val stagedBlockAssignments: Int, val focalCombatDamageToOpponent: Int,
    val unresolvedCombatDamageToOpponent: Int, val stagedCombatDamageToFocalPermanents: Int,
    val focalDeathsInStagedHitTransactions: Int, val stagedDefenderDeaths: Int,
    val stagedDefendersOnBattlefieldAtStop: Int, val firstBlock: CombatBlockWitness?,
    val exchange: CombatExchangeWitness?
)

internal class CombatObservationTracker(private val start: Start, private val pressure: CommanderPressure) {
    private val focal = start.players.first()
    private val opponent = start.players.last()
    private val staged = pressure.defenders(start).toSet()
    private var deployedAt: Int? = null
    private var deployedTurn: Int? = null
    private var deployedCount = 0
    private var attacks = 0
    private var attackers = 0
    private var windows = 0
    private var listed = 0
    private var blocks = 0
    private var assignments = 0
    private var focalDamage = 0
    private var unresolvedDamage = 0
    private var opposingDamage = 0
    private var hitDeaths = 0
    private var defenderDeaths = 0
    private var firstBlock: CombatBlockWitness? = null
    private var exchange: CombatExchangeWitness? = null

    fun offers(state: GameState, offers: List<LegalAction>) {
        if (state.priorityPlayerId != opponent) return
        val offer = offers.singleOrNull { it.action is DeclareBlockers } ?: return
        windows++
        if (offer.validBlockers.orEmpty().any { it in staged }) listed++
    }

    fun observe(submission: Int, row: StepRecord, state: GameState) {
        if (row.outcome is Outcome.Rejected) return
        if (deployedAt == null) {
            val deployable = pressure.deployable(start, state)
            if (deployable.isNotEmpty()) {
                deployedAt = submission
                deployedTurn = state.turnNumber
                deployedCount = deployable.size
            }
        }
        val deaths = row.events.filterIsInstance<ZoneChangeEvent>().filter {
            it.isBattlefieldDeparture && it.toZone == Zone.GRAVEYARD
        }
        defenderDeaths += deaths.count { it.entityId in staged && it.lastKnown?.controllerId == opponent }
        for (event in row.events) when (event) {
            is AttackersDeclaredEvent -> if (event.attackingPlayerId == focal && event.attackersAgainstPlayer.isNotEmpty()) {
                attacks++
                attackers += event.attackersAgainstPlayer.size
            }
            is BlockersDeclaredEvent -> if (event.blockingPlayerId == opponent) {
                val stagedBlocks = event.blockers.filter { (id, targets) -> id in staged && targets.isNotEmpty() }
                if (stagedBlocks.isNotEmpty()) {
                    blocks++
                    assignments += stagedBlocks.values.sumOf { it.size }
                    if (firstBlock == null) firstBlock = CombatBlockWitness(submission, row.turn, stagedBlocks.map { (id, targets) ->
                        "${event.blockerNames[id]} (${id.value})" to targets.map { "${event.attackerNames[it]} (${it.value})" }
                    }.toMap())
                }
            }
            is DamageDealtEvent -> if (event.isCombatDamage && event.targetId == opponent) {
                when (event.sourceLastKnown?.controllerId) {
                    focal -> focalDamage += event.amount
                    null -> unresolvedDamage += event.amount
                }
            }
            else -> Unit
        }
        val stagedHits = row.events.filterIsInstance<DamageDealtEvent>().filter {
            it.isCombatDamage && it.sourceId in staged && it.sourceLastKnown?.controllerId == opponent &&
                it.targetLastKnown?.controllerId == focal
        }
        opposingDamage += stagedHits.sumOf { it.amount }
        val targets = stagedHits.mapNotNull { hit -> hit.targetLastKnown?.battlefieldEntryTimestamp?.let { hit.targetId to it } }.toSet()
        val deadTargets = deaths.filter {
            it.lastKnown?.controllerId == focal && (it.entityId to it.lastKnown?.battlefieldEntryTimestamp) in targets
        }.map { it.entityId }.toSet()
        hitDeaths += deadTargets.size
        for (hit in stagedHits) {
            val died = hit.targetId in deadTargets
            if (exchange == null || (died && exchange?.diedInTransaction == false)) {
                exchange = CombatExchangeWitness(submission, row.turn, "${hit.targetName} (${hit.targetId.value})",
                    "${hit.sourceName} (${hit.sourceId?.value})", hit.amount, died)
            }
        }
    }

    fun result(state: GameState) = CombatObservation(deployedAt, deployedTurn, deployedCount, attacks, attackers,
        windows, listed, blocks, assignments, focalDamage, unresolvedDamage, opposingDamage, hitDeaths, defenderDeaths,
        state.controlledBattlefield(opponent).count { it in staged }, firstBlock, exchange)
}
