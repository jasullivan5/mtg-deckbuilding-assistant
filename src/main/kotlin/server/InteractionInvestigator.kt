package dev.mtg.assistant.explorer

import com.wingedsheep.engine.core.CardsDrawnEvent
import com.wingedsheep.engine.core.LifeChangedEvent
import com.wingedsheep.engine.core.ZoneChangeEvent
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.scripting.AbilityCost
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.discovery.*
import kotlinx.serialization.Serializable
import java.util.concurrent.TimeUnit

@Serializable internal data class InteractionProducerRequest(val producer: String)
@Serializable internal data class InteractionSearchRequest(
    val producer: String, val actionId: String,
    val conditions: DeathPairConditions = DeathPairConditions(),
    val category: Verdict = Verdict.MATCH, val name: String = "", val page: Int = 0
)

@Serializable internal data class InteractionAction(
    val id: String, val face: String, val path: String, val paymentPath: String,
    val description: String, val effect: String, val targets: List<String>, val requirements: List<String>
)
@Serializable internal data class InteractionProducerView(val card: String, val actions: List<InteractionAction>)
@Serializable internal data class InteractionCount(val cards: Int, val declarations: Int)
@Serializable internal data class InteractionOutcome(
    val id: String, val path: String, val explanation: String, val verdict: Verdict,
    val requirements: List<String>, val unresolved: List<String>
)
@Serializable internal data class InteractionRecording(
    val scenario: String, val application: String, val engine: String, val evidenceUrl: String,
    val conditions: DeathPairConditions, val producerPath: String, val responderPath: String,
    val resolution: Verdict?, val outcomes: List<String>
)
@Serializable internal data class InteractionPath(
    val actionId: String, val face: String, val path: String, val verdict: Verdict,
    val event: String, val binding: String, val zones: List<String>, val reasons: List<String>,
    val targets: List<String>, val witnesses: List<DeathPairConditions>, val requirements: List<String>,
    val outcomes: List<InteractionOutcome>, val recordings: List<InteractionRecording>
)
@Serializable internal data class InteractionCard(val card: String, val source: String, val paths: List<InteractionPath>)
@Serializable internal data class InteractionSearchResult(
    val application: String, val engine: String, val producer: String, val action: InteractionAction,
    val conditions: DeathPairConditions, val category: Verdict, val name: String, val physicalCards: Int,
    val evaluated: InteractionCount, val counts: Map<Verdict, InteractionCount>, val cardsWithRecordings: Int,
    val matchingFilter: Int, val page: Int, val pageSize: Int, val results: List<InteractionCard>,
    val elapsedMs: Long, val indexBuilt: Boolean
)

internal class InteractionInputError(val code: String, message: String) : IllegalArgumentException(message)

/** The cache keeps only candidate declarations. Each request evaluates a single producer. */
internal class InteractionInvestigator(
    private val catalog: Catalog, private val revision: String,
    private val receipt: NativeDeathReceipt? = loadInteractionReceipt()
) {
    private data class ResponderIndex(val cards: Int, val byCard: Map<String, List<DeathResponder>>)

    private val index = lazy {
        val cards = physicalCards(catalog.cards)
        val walk = PathwayExtractor(inspectCardEntries = true)
        val candidates = cards.asSequence().filter(CardDefinition::hasRootTriggers)
            .flatMap { deathResponders(it, walk.extract(listOf(it))).asSequence() }
            .sortedWith(compareBy({ it.action.card }, { it.action.id }))
            .groupBy { it.action.card }
        ResponderIndex(cards.size, candidates)
    }
    private val recordings = receipt?.takeIf { it.engine == ARGENTUM_SHA }?.traces.orEmpty()
        .filter { it.payment.verdict == Verdict.MATCH && it.trigger.verdict == Verdict.MATCH &&
            it.trigger.conditions != null && it.payment.departure != null && it.trigger.stack != null }
        .groupBy { it.payment.producerFactId to it.trigger.responderActionId }

    private fun producers(name: String): Pair<String, List<DeathProducer>> {
        val card = catalog.card(name.trim())
            ?: throw InteractionInputError("PRODUCER_NOT_FOUND", "Choose a card by its exact catalog name.")
        val actions = deathProducers(card, PathwayExtractor(inspectCardEntries = true).extract(listOf(card)))
            .filter { it.supportedPayment() == Verdict.MATCH }
            .sortedBy { it.action.id }
        if (actions.isEmpty()) throw InteractionInputError("UNSUPPORTED_PRODUCER",
            "${card.name} has no supported sacrifice payment for this investigation.")
        return card.name to actions
    }

    fun producer(name: String): InteractionProducerView {
        val (card, actions) = producers(name)
        return InteractionProducerView(card, actions.map(DeathProducer::view))
    }

    fun search(request: InteractionSearchRequest): InteractionSearchResult {
        val start = System.nanoTime()
        val (name, actions) = producers(request.producer)
        val producer = actions.singleOrNull { it.action.id == request.actionId }
            ?: throw InteractionInputError("ACTION_NOT_FOUND", "Choose a supported sacrifice ability on $name.")
        val cold = !index.isInitialized()
        val population = index.value
        val byCard = population.byCard.filterKeys { it != name }.mapValues { (_, responders) ->
            responders.map { evaluateDeathInteraction(producer, it, request.conditions) }
        }
        val counts = Verdict.entries.associateWith { verdict ->
            val countsByCard = byCard.values.map { paths -> paths.count { it.verdict == verdict } }
            InteractionCount(countsByCard.count { it > 0 }, countsByCard.sum())
        }
        val withRecordings = byCard.values.count { paths -> paths.any { matchingRecordings(it).isNotEmpty() } }
        val matches = byCard.asSequence().filter { (card, paths) ->
            card.contains(request.name.trim(), ignoreCase = true) && paths.any { it.verdict == request.category }
        }.toList()
        val pageSize = 12
        val page = matches.drop(request.page * pageSize).take(pageSize).map { (card, paths) ->
            InteractionCard(card, catalog.provenance(card).source, paths.map { result ->
                val detailed = if (result.verdict == Verdict.NO_MATCH)
                    evaluateDeathInteraction(producer, result.responder, request.conditions, explain = true) else result
                detailed.view()
            })
        }
        return InteractionSearchResult(revision, ARGENTUM_SHA, name, producer.view(), request.conditions,
            request.category, request.name.trim(), population.cards, InteractionCount(byCard.size, byCard.values.sumOf { it.size }),
            counts, withRecordings, matches.size, request.page, pageSize, page,
            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), cold)
    }

    private fun matchingRecordings(result: DeathInteraction): List<NativeDeathTrace> =
        if (result.verdict != Verdict.MATCH) emptyList()
        else recordings[result.producer.payment.id to result.responder.action.id].orEmpty()
            .filter { it.trigger.conditions in result.witnesses }

    private fun DeathInteraction.view(): InteractionPath {
        val rule = responder.ability()
        val context = responder.event
        val requirements = buildList {
            add("The selected creature must actually reach a graveyard from the battlefield. A replacement can change its destination.")
            add("The responder's ability must be active at detection. A self-death trigger can use last-known information about the departing source.")
            if (rule.triggerRestriction != null) add("A native trigger-time restriction must be satisfied.")
            if (rule.interveningIf != null) add("An intervening condition must hold at detection and resolution.")
            if (rule.triggersOnce || rule.perTurnTriggerCap != null) add("The native trigger allowance must remain available.")
            if (rule.effectOncePerTurn) add("This operation is limited to once each turn.")
            add("Targets, choices, and successful resolution are separate requirements.")
        }
        val reasons = when (verdict) {
            Verdict.MATCH -> listOf("At least one object, controller, token and ownership assignment satisfies both declarations.")
            Verdict.NO_MATCH -> decisions.filter { it.stage == "exclusion" }.map { it.reason }
                .ifEmpty { listOf("The selected assignments fail the native sacrifice or trigger requirements.") }
            Verdict.UNKNOWN -> listOf(if (context.trigger is com.wingedsheep.sdk.scripting.EventPattern.ZoneChangeEvent)
                "The trigger's zone, condition, filter, or source identity needs further interpretation."
            else "This native event is outside the interpreted battlefield-to-graveyard trigger family.")
        }
        val recorded = matchingRecordings(this).distinctBy { it.scenario to it.trigger.conditions }.map { trace ->
            val historical = checkNotNull(receipt)
            InteractionRecording(trace.scenario, historical.application, historical.engine,
                "https://github.com/jasullivan5/mtg-deckbuilding-assistant/blob/3e181ef8ce68ccef1875fe781a005c7b721f5e0d/docs/evidence/cross-card-death-native.json",
                checkNotNull(trace.trigger.conditions), producer.payment.path, responder.action.path, trace.resolution?.verdict,
                trace.resolution?.outcomes.orEmpty().mapNotNull { event -> when (event) {
                    is ZoneChangeEvent -> "${event.entityName} entered the battlefield."
                    is CardsDrawnEvent -> "${event.count} card(s) drawn."
                    is LifeChangedEvent -> "Recorded life change: ${event.oldLife} → ${event.newLife}."
                    else -> null
                } })
        }
        return InteractionPath(responder.action.id, responder.action.face, responder.action.path, verdict, incomingEvent(context),
            context.binding.name, context.activeZones.map { it.displayName }.sorted(), reasons, rule.allTargetRequirements.map { it.description },
            witnesses, requirements, responder.outcomes.map {
                InteractionOutcome(it.id, it.path, producedOutcome(it), it.confidence, it.prerequisites, it.unresolved)
            }, recorded)
    }
}

private fun DeathProducer.view(): InteractionAction {
    val rule = ability()
    val subject = if (rule.cost == AbilityCost.SacrificeSelf) "Sacrifice this permanent"
        else "Sacrifice one ${payment.objectFilter.description.removePrefix("a ").removePrefix("an ")} you control"
            .replace(" you control you control", " you control")
    return InteractionAction(action.id, action.face, action.path, payment.path, "$subject as an activation cost.",
        rule.effect.description, rule.targetRequirements.map { it.description }, action.prerequisites + payment.prerequisites)
}

// The responder projection accepts only root triggered paths. Skip scripts that cannot have one.
private fun CardDefinition.hasRootTriggers(): Boolean = script.triggeredAbilities.isNotEmpty() ||
    backFace?.hasRootTriggers() == true || flipSide?.hasRootTriggers() == true ||
    cardFaces.any { it.script.triggeredAbilities.isNotEmpty() }

private fun loadInteractionReceipt(): NativeDeathReceipt? = InteractionInvestigator::class.java
    .getResourceAsStream("/retained-evidence/cross-card-death-native.json")
    ?.bufferedReader()?.use { reportJson.decodeFromString<NativeDeathReceipt>(it.readText()) }
