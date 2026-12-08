package dev.mtg.assistant.explorer

import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.*
import kotlinx.serialization.Serializable
import java.util.UUID
import java.util.concurrent.TimeUnit

@Serializable internal data class CompositionRunSummary(val runId: String, val durationMs: Long, val report: CompositionSummary,
    val extractionMs: Long)
@Serializable internal data class CompositionPageRequest(val status: CompositionStatus, val offset: Int = 0, val query: String = "") {
    fun validate() {
        require(offset in 0..100_000 && query.length <= 100 && query.none(Char::isISOControl)) { "Invalid result offset or card filter." }
    }
}
@Serializable internal data class CompositionPage(val runId: String, val total: Int, val offset: Int,
    val previousOffset: Int?, val nextOffset: Int?, val cards: List<ComposedCard>)
@Serializable internal data class CompositionInspector(val detail: ComposedCardDetail, val explanations: List<List<PathwayExplanation>>)

internal class StoredComposition(private val discovery: ComposedDiscovery, durationMs: Long, catalog: Catalog) {
    val id: String = UUID.randomUUID().toString()
    val report get() = discovery.report
    val summary = CompositionRunSummary(id, durationMs, report.summary, TimeUnit.NANOSECONDS.toMillis(discovery.extractionNanos))

    val commanders by lazy { CompositionCommanders(report, catalog) }

    fun page(request: CompositionPageRequest): CompositionPage {
        val cards = report.cards.filter { it.status == request.status && it.card.contains(request.query.trim(), ignoreCase = true) }
        val page = cards.drop(request.offset).take(20).map { card ->
            card.copy(components = card.components.map { component ->
                component.copy(paths = component.paths.sortedBy { if (it.verdict == Verdict.MATCH) 0 else 1 }.take(3))
            })
        }
        val next = (request.offset + page.size).takeIf { it < cards.size }
        val previous = (request.offset - 20).coerceAtLeast(0).takeIf { request.offset > 0 }
        return CompositionPage(id, cards.size, request.offset, previous, next, page)
    }

    fun card(index: Int): CompositionInspector? = discovery.card(index)?.let { detail ->
        CompositionInspector(detail, detail.focused.map { objective ->
            val actions = objective.actions.associateBy { it.id }
            objective.results.map { explain(it, actions[it.actionId], objective.configuration) }
        })
    }
}
