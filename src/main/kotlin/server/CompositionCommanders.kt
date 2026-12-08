package dev.mtg.assistant.explorer

import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.*
import kotlinx.serialization.Serializable

@Serializable internal data class CommanderCandidateRequest(
    val query: String = "", val offset: Int = 0, val focusedOnly: Boolean = false, val blocked: Boolean = false
) {
    fun validate() {
        require(offset in 0..100_000 && query.length <= 100 && query.none(Char::isISOControl)) {
            "Invalid commander filter or page offset."
        }
    }
}

@Serializable internal data class CompatiblePopulation(val evaluated: Int, val confirmed: Int, val unresolved: Int) {
    operator fun plus(other: CompatiblePopulation) =
        CompatiblePopulation(evaluated + other.evaluated, confirmed + other.confirmed, unresolved + other.unresolved)
}

@Serializable internal data class ComposedCommanderCandidate(
    val card: ComposedCard, val blockers: List<CommanderProblem>, val compatible: CompatiblePopulation?,
    val focusedMatch: Boolean
)

@Serializable internal data class CommanderCandidatePage(
    val runId: String, val applicationRevision: String, val argentumCommit: String,
    val selectable: Int, val blocked: Int, val unresolvedEligibilityOrIdentity: Int, val unsupportedConstruction: Int,
    val unresolvedCardIdentity: CompatiblePopulation, val total: Int, val previousOffset: Int?, val nextOffset: Int?,
    val candidates: List<ComposedCommanderCandidate>
)

internal class CompositionCommanders(private val report: CompositionReport, catalog: Catalog) {
    private val colors = listOf("WHITE", "BLUE", "BLACK", "RED", "GREEN")
    private fun mask(identity: List<String>): Int = identity.fold(0) { bits, color ->
        val index = colors.indexOf(color)
        check(index >= 0) { "Unsupported color identity: $color" }
        bits or (1 shl index)
    }

    private val candidates: Map<Int, ComposedCommanderCandidate>
    private val unresolvedIdentity: CompatiblePopulation

    init {
        check(report.summary.commander == null)
        val zero = CompatiblePopulation(0, 0, 0)
        val byMask = Array(1 shl colors.size) { zero }
        var unresolved = zero
        for (row in report.cards) {
            if (row.scope != CompositionScope.ELIGIBLE) continue
            val contribution = CompatiblePopulation(1, if (row.status == CompositionStatus.CONFIRMED) 1 else 0,
                if (row.status == CompositionStatus.UNRESOLVED) 1 else 0)
            if (row.identityAuthoritative == true) {
                val bits = mask(row.colorIdentity)
                byMask[bits] += contribution
            } else unresolved += contribution
        }
        unresolvedIdentity = unresolved
        val pools = Array(byMask.size) { allowed ->
            byMask.indices.filter { it and allowed == it }.fold(zero) { pool, bits -> pool + byMask[bits] }
        }
        candidates = buildMap {
            for (row in report.cards) {
                val card = checkNotNull(catalog.card(row.card))
                if (!isIntegratedCommanderCandidate(card)) continue
                val gate = inspectCatalogCommander(catalog, card.name, card, physicalFront = true)
                val compatible = if (gate.selectable) {
                    check(row.identityAuthoritative == true && row.colorIdentity == gate.colorIdentity)
                    pools[mask(gate.colorIdentity)]
                } else null
                val focused = row.components.any {
                    it.verdict == ComponentVerdict.MATCH &&
                        report.summary.request.terms[it.termIndex].component !is CompositionComponent.Attribute
                }
                put(row.index, ComposedCommanderCandidate(row, gate.blockers, compatible, focused))
            }
        }
    }

    private val selectable = candidates.values.count { it.compatible != null }
    private val unresolved = candidates.values.count { candidate ->
        candidate.blockers.any { it.code == CommanderBlocker.LEGALITY_UNRESOLVED || it.code == CommanderBlocker.IDENTITY_UNRESOLVED }
    }
    private val unsupported = candidates.values.count { candidate ->
        candidate.blockers.any { it.code == CommanderBlocker.UNSUPPORTED_CONSTRUCTION }
    }

    fun candidate(index: Int): ComposedCommanderCandidate? = candidates[index]

    fun page(runId: String, request: CommanderCandidateRequest): CommanderCandidatePage {
        val matches = candidates.values.filter {
            (it.compatible == null) == request.blocked && (!request.focusedOnly || it.focusedMatch) &&
                it.card.card.contains(request.query.trim(), ignoreCase = true)
        }
        val size = 20
        val rows = matches.drop(request.offset).take(size).map { candidate ->
            candidate.copy(card = candidate.card.copy(components = candidate.card.components.map { it.copy(paths = emptyList()) }))
        }
        return CommanderCandidatePage(runId, report.summary.applicationRevision, report.summary.argentumCommit,
            selectable, candidates.size - selectable, unresolved, unsupported, unresolvedIdentity,
            matches.size, (request.offset - size).coerceAtLeast(0).takeIf { request.offset > 0 },
            (request.offset + rows.size).takeIf { it < matches.size }, rows)
    }
}
