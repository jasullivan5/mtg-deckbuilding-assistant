package dev.mtg.assistant.discovery

import dev.mtg.assistant.Catalog
import kotlinx.serialization.Serializable
import java.nio.file.Files
import java.nio.file.Path
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.AbilityCost

@Serializable data class NativeDeathTrace(val scenario: String, val payment: DeathPaymentObservation,
    val trigger: DeathTriggerObservation, val resolution: DeathResolutionObservation? = null)

@Serializable data class NativeDeathReceipt(val application: String, val engine: String, val traces: List<NativeDeathTrace>)

@Serializable data class DeathPairReport(
    val application: String, val engine: String, val producer: String, val responder: String,
    val conditions: DeathPairConditions, val verdict: Verdict, val relationships: List<DeathInteraction>,
    val retainedObservationApplication: String? = null, val retainedObservations: List<NativeDeathTrace> = emptyList(),
    val boundary: String = "Conditional structural compatibility for an explicitly selected pair and two-player context. A native receipt is a separate observed transaction."
)

fun deathPairReport(catalog: Catalog, application: String, producer: String, responder: String,
    conditions: DeathPairConditions = DeathPairConditions(), action: String? = null, receipt: NativeDeathReceipt? = null): DeathPairReport {
    require(producer != responder) { "Select two distinct card definitions" }
    val first = requireNotNull(catalog.card(producer)) { "Unknown producing card: $producer" }
    val second = requireNotNull(catalog.card(responder)) { "Unknown responding card: $responder" }
    require(first.name != second.name) { "Select two distinct card definitions" }
    val payments = deathProducers(first,PathwayExtractor(inspectCardEntries=true).extract(listOf(first)))
        .filter { action == null || it.action.path == action || it.action.id == action }
    if (action != null) require(payments.isNotEmpty()) { "No sacrifice fact at the selected producer action" }
    val responses = deathResponders(second,PathwayExtractor(inspectCardEntries=true).extract(listOf(second)))
    val relationships = payments.flatMap { p -> responses.map { evaluateDeathInteraction(p,it,conditions) } }
    val verdict = if (relationships.isEmpty()) Verdict.UNKNOWN else any(relationships.map { it.verdict })
    val ids = relationships.map { it.producer.payment.id to it.responder.action.id }.toSet()
    require(receipt == null || receipt.engine == ARGENTUM_SHA) { "Supplied native receipt uses a different engine revision" }
    val traces = receipt?.traces.orEmpty().filter { trace ->
        val actual = trace.trigger.conditions
        (trace.payment.producerFactId to trace.trigger.responderActionId) in ids &&
            (actual == null || (actual.responderController == conditions.responderController &&
                conditions.subject in setOf(DeathSubject.ANY,actual.subject) &&
                conditions.token in setOf(DeathToken.ANY,actual.token) &&
                conditions.owner in setOf(DeathOwner.ANY,actual.owner)))
    }
    return DeathPairReport(application,ARGENTUM_SHA,producer,responder,conditions,verdict,relationships,
        receipt?.application?.takeIf { traces.isNotEmpty() },traces)
}

internal fun deathPairCommand(options: Map<String,String>, catalog: Catalog, revision: String): DeathPairReport {
    require(options.keys.all { it in setOf("--producer","--responder","--controller","--subject","--token","--owner",
        "--action","--observations","--output") }) { "Unknown death-interaction option" }
    fun required(key: String) = requireNotNull(options[key]) { "$key required" }
    val conditions = DeathPairConditions(
        DeathResponderController.valueOf(options["--controller"]?.uppercase() ?: "SAME"),
        DeathSubject.valueOf(options["--subject"]?.uppercase() ?: "ANY"),
        DeathToken.valueOf(options["--token"]?.uppercase() ?: "ANY"),
        DeathOwner.valueOf(options["--owner"]?.uppercase() ?: "ANY"))
    val receipt = options["--observations"]?.let { reportJson.decodeFromString<NativeDeathReceipt>(Files.readString(Path.of(it))) }
    return deathPairReport(catalog,revision,required("--producer"),required("--responder"),conditions,options["--action"],receipt)
}

@Serializable data class DeathDeclarationPopulation(val cards: Int, val actions: Int,
    val declarations: Int, val verdicts: Map<String,Int>, val supportedShapes: Map<String,Int>)

@Serializable data class DeathPopulationCensus(val application: String, val engine: String, val physicalCards: Int,
    val producers: DeathDeclarationPopulation, val responders: DeathDeclarationPopulation,
    val responderRestrictions: Map<String,Int>, val linkedOutcomeKinds: Map<String,Int>)

fun deathPopulationCensus(catalog: Catalog, revision: String): DeathPopulationCensus {
    val cards = physicalCards(catalog.cards)
    val pay = PopulationCounts()
    val response = PopulationCounts()
    val outcomes = sortedMapOf<String,Int>()
    val restrictions = sortedMapOf<String,Int>()
    val walk = PathwayExtractor(inspectCardEntries=true)
    for (card in cards) {
        walk.extract(listOf(card))
        for (p in deathProducers(card,walk)) {
            val verdict = p.supportedPayment()
            pay.add(p.action,verdict,
                if (verdict != Verdict.MATCH) "${p.payment.costOrEffect}:${p.payment.path.substringAfterLast('.')}"
                else if (p.ability().cost == AbilityCost.SacrificeSelf) "SELF" else "CHOSEN_CONTROLLED_PERMANENT")
        }
        for (r in deathResponders(card,walk)) {
            val verdict = all(listOf(r.boundedEvent(), eventIntersection(r.event,ZoneEventRequirement(Zone.BATTLEFIELD,Zone.GRAVEYARD))))
            val shape = if (verdict == Verdict.MATCH) "${r.event.binding}:${r.event.trigger.javaClass.simpleName}"
                else r.event.trigger.javaClass.simpleName
            response.add(r.action,verdict,shape)
            if (verdict == Verdict.MATCH) {
                for (controller in Controller.entries) for (token in TokenStatus.entries) {
                    val requirement = ZoneEventRequirement(Zone.BATTLEFIELD,Zone.GRAVEYARD,controller=controller,token=token)
                    val intersection = eventIntersection(r.event,requirement)
                    restrictions.merge("${controller.name}:${token.name}:${intersection.name}",1,Int::plus)
                }
                for (o in r.outcomes) outcomes.merge(o.kind.name,1,Int::plus)
            }
        }
    }
    return DeathPopulationCensus(revision,ARGENTUM_SHA,cards.size,pay.result(),response.result(),restrictions,outcomes)
}

private class PopulationCounts {
    private val cards = mutableSetOf<String>()
    private val actions = mutableSetOf<String>()
    private val verdicts = sortedMapOf<String,Int>()
    private val shapes = sortedMapOf<String,Int>()
    fun add(action: ActionEvidence, verdict: Verdict, shape: String) {
        cards += action.card
        actions += action.id
        verdicts.merge(verdict.name,1,Int::plus)
        shapes.merge("${verdict.name}:$shape",1,Int::plus)
    }
    fun result() = DeathDeclarationPopulation(cards.size,actions.size,verdicts.values.sum(),verdicts,shapes)
}
