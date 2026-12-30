package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.sdk.model.EntityId
import kotlinx.serialization.Serializable
import kotlinx.serialization.EncodeDefault
import kotlin.math.pow

@Serializable
internal enum class CapabilityStage { HAND, PLAIN_CAST_OFFER, CAST, ESTABLISHED, ACTIVATED, ATTACKED }

@Serializable
internal data class CapabilityObservation(val card: String, val stage: CapabilityStage, val at: Int, val turn: Int)

@Serializable
internal data class WindowResources(val manaSpent: Int, val sacrifices: Int, val sacrificeMana: Int, val landsPlayed: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val opponentCombatDamage: Int? = null)

/** Rejections advance the submission clock while contributing no expenditure. */
internal fun windowResources(focal: EntityId, rows: Iterable<StepRecord>, includeCombat: Boolean = false): WindowResources {
    var mana = 0
    var sacrifices = 0
    var sacrificeMana = 0
    var lands = 0
    var combat = 0
    for (row in rows) {
        if (row.outcome is Outcome.Rejected) continue
        val paid = row.events.count { it is ZoneChangeEvent && it.wasSacrificed && it.lastKnown?.controllerId == focal }
        sacrifices += paid
        val source = (row.submission as? ActivateAbility)?.sourceId
        for (event in row.events) when (event) {
            is ManaSpentEvent -> if (event.playerId == focal) mana += event.total
            is LandPlayedEvent -> if (event.controllerId == focal) lands++
            is ManaAddedEvent -> if (paid > 0 && source != null && event.playerId == focal && event.sourceId == source)
                sacrificeMana += event.total
            is DamageDealtEvent -> if (includeCombat && event.isCombatDamage && event.targetIsPlayer &&
                event.targetId != focal && event.sourceLastKnown?.controllerId == focal) combat += event.amount
            else -> Unit
        }
    }
    return WindowResources(mana, sacrifices, sacrificeMana, lands, combat.takeIf { includeCombat })
}

@Serializable
internal data class MatchedBranchWindow(
    val fromExclusive: Int, val throughInclusive: Int, val observedSiblings: Int, val offeredSiblings: Int,
    val resources: WindowResources, val objectives: Map<EvaluationObjective, ObjectiveObservation>,
    val terminal: Map<String, String>, val sacrificeOutcomes: List<SacrificeOutcome>
)

@Serializable
internal data class EvaluationDistribution(val total: Long, val median: Double?, val maximum: Int?, val withoutLargest: Long)

private fun distribution(values: List<Int>): EvaluationDistribution {
    val sorted = values.sorted()
    val total = sorted.sumOf(Int::toLong)
    val largest = sorted.lastOrNull()
    val median = if (largest == null) null else (sorted[(sorted.size - 1) / 2].toDouble() + sorted[sorted.size / 2]) / 2
    return EvaluationDistribution(total, median, largest, total - (largest ?: 0))
}

@Serializable
internal data class CapabilitySummary(val games: Int, val firstTurn: EvaluationDistribution, val firstSubmission: EvaluationDistribution)

@Serializable
internal data class ComparisonWork(val broadSubmissions: Int, val broadNs: Long, val broadReplaySubmissions: Int, val broadReplayNs: Long,
    val diagnosticSubmissions: Int, val branchSubmissions: Int?, val referenceSubmissions: Int?,
    val matchedReferenceStarts: Int?, val discoveryNs: Long?, val branchNs: Long?, val referenceNs: Long?,
    val branchReplaySubmissions: Int?, val branchReplayNs: Long?, val detail: CoverageCosts?)

@Serializable
internal data class ComparisonCell(val cell: Int, val deck: String, val condition: EvaluationCondition,
    val requested: Int, val started: Int, val interrupted: Int, val stops: Map<String, Int>,
    val opponentLosses: Int, val focalLosses: Int, val capabilities: Map<String, Map<CapabilityStage, CapabilitySummary>>,
    val objectiveAmounts: Map<EvaluationObjective, EvaluationDistribution>, val objectiveEvidence: Map<EvaluationObjective, ObjectiveTotals>,
    val objectiveSources: Map<EvaluationObjective, Map<String, Int>>, val resources: Map<String, EvaluationDistribution>,
    val sacrifice: SacrificeSummary?, val production: ProducerSummary?,
    val boltCasts: Int?, val deathsOnBoltHit: Int?, val commandRecastsAfterHit: Int?,
    val conditionalFamilies: Map<String, Int>, val conditionalStops: Map<String, Int>,
    val matchedWindowBranches: Int, val work: ComparisonWork)

@Serializable
internal data class SacrificeSummary(val gamesWithQuotes: Int, val gamesWithVerifiedOpening: Int, val gamesWithPayments: Int,
    val gamesWithLinkedOutcomes: Int, val quotedEpisodes: Int, val verifiedEpisodes: Int, val selectedEpisodes: Int,
    val activationOutcomes: Map<String, Int>, val unresolvedTriggers: Int, val uncertainOutletPaths: List<String>)

@Serializable
internal data class ProducerSummary(val gamesWithProduction: Int, val quantityBySource: Map<String, Int>,
    val unresolvedQuantity: Int, val recordedUses: Map<String, Int>, val trackedDepartures: Int?,
    val reestablishments: Int?, val commanderTokensAfterDeparture: Int?)

@Serializable
internal data class BinaryPairDifference(val rightOnly: Int, val leftOnly: Int, val rateDifference: Double?,
    val conservative95: List<Double>?)

@Serializable
internal data class EvaluationPair(val leftCell: Int, val rightCell: Int, val dimension: String,
    val pairedStarts: Int, val completePairs: Int, val opponentLoss: BinaryPairDifference,
    val completePairOpponentLossDifference: Int, val interruptedOpponentLossDifferenceBounds: List<Int>,
    val objectiveOccurrence: Map<EvaluationObjective, BinaryPairDifference>,
    val objectiveAmountDifference: Map<EvaluationObjective, EvaluationDistribution>,
    val resourceDifference: Map<String, EvaluationDistribution>)

@Serializable
internal data class CommanderComparison(val cells: List<ComparisonCell>, val pairs: List<EvaluationPair>)

private val completedStops = setOf("TERMINAL", "TURN_LIMIT", "ACTION_LIMIT")
private fun EvaluatedGame.closed() = "opponent" in lossReasons
private fun EvaluatedGame.complete() = stop in completedStops
private fun Boolean.count() = if (this) 1 else 0
private fun EvaluatedGame.resourceCounts() = buildMap {
    put("manaSpent", manaSpent)
    put("sacrifices", controlledSacrifices)
    put("sacrificeMana", sacrificeMana)
    put("landsPlayed", landsPlayed)
    put("tokenCombatDamage", createdTokenCombatDamage)
    objectives[EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT]?.counters?.let { counters ->
        put("counterPlacementEvents", counters.events)
        put("fixedPlacementTargetPrompts", counters.targetOpportunities.size)
        put("counterDependentMana", counters.dependentMana.sumOf { it.amount })
        put("focalCombatDamage", counters.combatDamage)
        put("combatDamageFromCounteredCreatures", counters.combatDamageFromCounteredCreatures)
        battlefieldPlusOneCounters?.let { put("battlefieldPlusOneCounters", it) }
    }
}

internal fun binaryPairDifference(n: Int, rightOnly: Int, leftOnly: Int): BinaryPairDifference {
    if (n == 0) return BinaryPairDifference(0, 0, null, null)
    // Four exact binomial tails bound both discordance rates jointly at 95%.
    fun lower(k: Int): Double {
        if (k == 0) return 0.0
        var low = 0.0
        var high = 1.0
        repeat(40) {
            val p = (low + high) / 2
            var choose = 1.0
            var tail = 0.0
            for (successes in 0..n) {
                if (successes >= k) tail += choose * p.pow(successes) * (1 - p).pow(n - successes)
                choose *= (n - successes).toDouble() / (successes + 1)
            }
            if (tail < 0.0125) low = p else high = p
        }
        return (low + high) / 2
    }
    return BinaryPairDifference(rightOnly, leftOnly, (rightOnly - leftOnly).toDouble() / n,
        listOf(lower(rightOnly) + lower(n - leftOnly) - 1, 1 - lower(n - rightOnly) - lower(leftOnly)))
}

private fun comparisonPair(left: EvaluationCell, right: EvaluationCell, i: Int, j: Int): EvaluationPair {
    val rightBySeed = right.games.associateBy { it.engineSeed to it.policySeed }
    val pairs = left.games.mapNotNull { a -> rightBySeed[a.engineSeed to a.policySeed]?.let { a to it } }
    val complete = pairs.filter { (a, b) -> a.complete() && b.complete() }
    fun binary(predicate: (EvaluatedGame) -> Boolean) = binaryPairDifference(pairs.size,
        pairs.count { (a, b) -> !predicate(a) && predicate(b) }, pairs.count { (a, b) -> predicate(a) && !predicate(b) })
    return EvaluationPair(i, j, if (left.condition == right.condition) "CONSTRUCTION" else "CONDITION",
        pairs.size, complete.size, binary(EvaluatedGame::closed), complete.sumOf { (a, b) -> b.closed().count() - a.closed().count() },
        listOf(pairs.sumOf { (a, b) -> b.closed().count() - (a.closed() || !a.complete()).count() },
            pairs.sumOf { (a, b) -> (b.closed() || !b.complete()).count() - a.closed().count() }),
        left.objectiveTotals.keys.associateWith { key -> binary { it.objectives.getValue(key).observed > 0 } },
        left.objectiveTotals.keys.associateWith { key -> distribution(pairs.map { (a, b) ->
            b.objectives.getValue(key).observed - a.objectives.getValue(key).observed }) },
        pairs.firstOrNull()?.first?.resourceCounts().orEmpty().keys.associateWith { key -> distribution(pairs.map { (a, b) ->
            b.resourceCounts().getValue(key) - a.resourceCounts().getValue(key) }) })
}

private fun sacrificeSummary(conversions: List<SacrificeConversion>): SacrificeSummary {
    val episodes = conversions.flatMap { it.instances }
    val paid = episodes.filter { it.selectedAt != null }
    return SacrificeSummary(conversions.count { it.instances.isNotEmpty() },
        conversions.count { it.instances.any(SacrificeOpportunity::verifiedAtOpening) },
        conversions.count { it.instances.any { row -> row.selectedAt != null } },
        conversions.count { it.instances.any { row -> row.objectiveEvents.isNotEmpty() } }, episodes.size,
        episodes.count(SacrificeOpportunity::verifiedAtOpening), paid.size,
        paid.groupingBy { it.activationOutcome ?: "UNRESOLVED" }.eachCount(),
        paid.flatMap { it.triggers }.count { it.outcome == "UNRESOLVED" },
        conversions.flatMap { it.uncertainOutletPaths }.distinct().sorted())
}

private fun producerSummary(paths: List<CoveragePath>, deck: EvaluationDeck, disruption: Boolean): ProducerSummary {
    val receipts = paths.mapNotNull { it.production }
    val batches = receipts.flatMap { it.batches }.map { it.evidence }
    return ProducerSummary(receipts.count { it.batches.isNotEmpty() },
        batches.filter { it.source != null }.groupBy { checkNotNull(it.source) }.mapValues { (_, rows) -> rows.sumOf { it.amount } },
        batches.filter { it.source == null }.sumOf { it.amount }, receipts.flatMap { it.uses }.groupingBy { it.kind }.eachCount(),
        receipts.count { it.disruption?.loss != null }.takeIf { disruption },
        receipts.sumOf { row -> row.disruption?.loss?.time?.at?.let { lost -> row.establishedFromCommand.count { it > lost } } ?: 0 }
            .takeIf { disruption },
        receipts.sumOf { row -> row.disruption?.loss?.time?.at?.let { lost -> row.batches.map { it.evidence }
            .filter { it.source == deck.commander && it.submission > lost }.sumOf { it.amount } } ?: 0 }.takeIf { disruption })
}

internal fun commanderComparison(request: CommanderEvaluationRequest, cells: List<EvaluationCell>): CommanderComparison {
    val summaries = cells.mapIndexed { index, cell ->
        val games = cell.games
        val deck = request.decks.single { it.id == cell.deck }
        val tracked = setOf(deck.commander) + request.coverage?.focused(deck.id).orEmpty()
        val branches = cell.coverage?.branches.orEmpty()
        val bolt = cell.condition.pressure == EvaluationPressure.COMMANDER_BOLT
        ComparisonCell(index, cell.deck, cell.condition, cell.requested, games.size, games.count { !it.complete() },
            cell.stops, cell.opponentLosses, cell.focalLosses, tracked.associateWith { card ->
                CapabilityStage.entries.associateWith { stage ->
                    val seen = games.mapNotNull { game -> game.capabilities.firstOrNull { it.card == card && it.stage == stage } }
                    CapabilitySummary(seen.size, distribution(seen.map { it.turn }), distribution(seen.map { it.at }))
                }
            }, request.objectives.associateWith { key -> distribution(games.map { it.objectives.getValue(key).observed }) },
            cell.objectiveTotals, request.objectives.associateWith { key -> games.flatMap { it.objectives.getValue(key).sources.entries }
                .groupBy { it.key }.mapValues { (_, rows) -> rows.sumOf { it.value } } },
            games.firstOrNull()?.resourceCounts().orEmpty().keys.associateWith { key -> distribution(games.map { it.resourceCounts().getValue(key) }) },
            if (request.sacrificeConversion) sacrificeSummary(games.mapNotNull { it.sacrificeConversion }) else null,
            if (request.coverage?.production == true) producerSummary(cell.coverage?.broad.orEmpty(), deck,
                request.coverage.disruption && bolt) else null,
            games.count { it.pressure.castAt != null }.takeIf { bolt }, games.count { it.pressure.commanderDiedOnHit }.takeIf { bolt },
            games.count { it.pressure.commandCastsAfterHit.isNotEmpty() }.takeIf { bolt },
            branches.groupingBy { checkNotNull(it.family) }.eachCount(), branches.groupingBy { it.stop }.eachCount(),
            branches.count { it.matchedWindow != null }, checkNotNull(cell.work))
    }
    val pairs = buildList {
        for (i in cells.indices) for (j in i + 1 until cells.size) {
            val left = cells[i]
            val right = cells[j]
            if (left.deck == right.deck || left.condition == right.condition) add(comparisonPair(left, right, i, j))
        }
    }
    return CommanderComparison(summaries, pairs)
}
