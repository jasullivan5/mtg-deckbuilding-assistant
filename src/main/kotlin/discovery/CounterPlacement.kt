package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.events.Recipient
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.targets.TargetRequirement
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.json.JsonElement

const val COUNTER_OBJECTIVE = "place-plus-one-counters"

@Serializable enum class PlacementTiming { RESOLUTION, ENTRY }
enum class PlacementOrigin { EFFECT, COST, TURN_BASED, UNKNOWN }

@Serializable sealed interface CounterTransformation {
    @Serializable @SerialName("ADDITIVE") data class Additive(val delta: Int) : CounterTransformation
    @Serializable @SerialName("MULTIPLICATIVE") data class Multiplicative(val factor: Int) : CounterTransformation {
        init { require(factor == 2) { "Only native doubling is supported" } }
    }
}

@Serializable data class CounterAction(
    val card: String, val face: String, val actionId: String, val path: String,
    val native: JsonElement, val description: String, val prerequisites: List<String>,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val classAvailability: ClassAvailability? = null
)

@Serializable data class CounterRecipient(
    val filter: GameObjectFilter = GameObjectFilter.Any,
    val controller: String = "ANY",
    val sourceCreature: Boolean? = null,
    val battlefield: Boolean = true,
    val unresolved: String? = null
) {
    internal fun scope() = ObjectScope(
        filter, actor = controller, printedSelfCreature = sourceCreature,
        battlefield = battlefield, unresolved = unresolved
    )
    fun compatible(requirement: Requirements) = scope().compatible(requirement)
    internal fun artifactCompatibility(requirement: Requirements, sourceTypes: Set<CardType>? = null) =
        scope().artifactCompatibility(requirement.controller, sourceTypes)
}

@Serializable data class CounterPlacement(
    val action: CounterAction, val type: CounterType, val amount: DynamicAmount,
    val timing: PlacementTiming, val recipient: CounterRecipient, val target: EffectTarget?,
    val targets: List<TargetRequirement>, val optional: Boolean,
    val quantity: Verdict, val context: Verdict
)

@Serializable data class CounterPlacementModifier(
    val action: CounterAction, val pattern: EventPattern, val delta: Int?,
    val placedByYou: Boolean, val activeZones: Set<Zone>, val sourceCreature: Boolean,
    val effectsOnly: Boolean = false,
    // Historical reports encoded only delta. Their unresolved doublers stay unresolved on read.
    val transformation: CounterTransformation? = delta?.let { CounterTransformation.Additive(it) },
    @EncodeDefault(EncodeDefault.Mode.NEVER) val placedByOpponent: Boolean = false
) {
    fun recipientCompatibility(requirement: Requirements): Verdict = recipientCompatibility(requirement, false, null)

    internal fun recipientCompatibility(requirement: Requirements, artifact: Boolean, sourceTypes: Set<CardType>?): Verdict {
        fun check(recipient: CounterRecipient, self: Boolean = false) = if (artifact)
            recipient.artifactCompatibility(requirement, sourceTypes.takeIf { self })
        else recipient.compatible(requirement)
        fun compatible(recipient: Recipient): Verdict = when (recipient) {
            Recipient.Self -> check(CounterRecipient(controller = "YOU", sourceCreature = sourceCreature), self = true)
            is Recipient.Object -> check(CounterRecipient(filter = recipient.filter))
            is Recipient.AnyOf -> any(recipient.options.map(::compatible))
            is Recipient.Player, Recipient.AnotherPlayer -> Verdict.NO_MATCH
        }
        return (pattern as? EventPattern.CounterPlacementEvent)?.recipient?.let(::compatible) ?: Verdict.UNKNOWN
    }
}

/** Omitted origin permits any compatible opportunity. UNKNOWN means a specific placement has unresolved origin. */
data class CounterQuestion(
    val type: CounterType,
    val recipient: Requirements,
    val amount: Int? = null,
    val placer: Controller? = null,
    val sourceZone: Zone? = null,
    val sourceIsEntering: Boolean = false,
    val origin: PlacementOrigin? = null,
    val currentClassLevel: Int? = null
)

fun counterPlacementDecisions(fact: CounterPlacement, type: CounterType, recipient: Requirements,
                              artifact: Boolean = false, sourceTypes: Set<CardType>? = null): List<Decision> =
    listOf(
        Decision("counter-type", if (fact.type == type) Verdict.MATCH else Verdict.NO_MATCH, "MECHANICAL", fact.type.printed),
        Decision("counter-recipient",
            if (artifact) fact.recipient.artifactCompatibility(recipient, sourceTypes) else fact.recipient.compatible(recipient),
            "MECHANICAL", if (artifact) "Artifact recipient under your control. Native filter: ${fact.recipient.filter.description}" else fact.recipient.filter.description),
        Decision("positive-placement", fact.quantity, "MECHANICAL", "Quantity per eligible recipient: ${fact.amount.description}"),
        Decision("placement-context", fact.context, "MECHANICAL", "Native ${fact.timing} and branch requirements apply")
    )

fun counterModifierDecisions(fact: CounterPlacementModifier, question: CounterQuestion,
                             artifact: Boolean = false, sourceTypes: Set<CardType>? = null): List<Decision> =
    counterModifierDecisions(fact, question, fact.recipientCompatibility(question.recipient, artifact, sourceTypes), artifact)

internal fun counterModifierDecisions(fact: CounterPlacementModifier, question: CounterQuestion,
                                      recipientVerdict: Verdict, artifact: Boolean = false): List<Decision> {
    val event = fact.pattern as? EventPattern.CounterPlacementEvent
    val counterType = when {
        event == null -> Verdict.UNKNOWN
        event.counterType == null || event.counterType == question.type -> Verdict.MATCH
        else -> Verdict.NO_MATCH
    }
    val active = when {
        Zone.BATTLEFIELD !in fact.activeZones -> Verdict.NO_MATCH
        question.sourceIsEntering && fact.action.classAvailability != null -> Verdict.NO_MATCH
        question.sourceIsEntering -> if (event?.recipient == Recipient.Self) Verdict.MATCH else Verdict.NO_MATCH
        question.sourceZone != null && question.sourceZone !in fact.activeZones -> Verdict.NO_MATCH
        else -> Verdict.MATCH
    }
    val decisions = listOf(
        Decision("modified-counter-type", counterType, "MECHANICAL", fact.pattern.description),
        Decision("modified-recipient", recipientVerdict, "MECHANICAL",
            (if (artifact) "Artifact recipient under your control. Native pattern: " else "") +
                (event?.recipient?.description ?: "Uninterpreted placement pattern")),
        Decision("positive-original-placement", if (question.amount != null && question.amount <= 0) Verdict.NO_MATCH else Verdict.MATCH,
            "MECHANICAL", "Requires a separate placement of one or more counters"),
        Decision("modifier-source", active, "MECHANICAL", "Source active zones: ${fact.activeZones}"),
        Decision("placing-player", if (fact.placedByYou && question.placer == Controller.OPPONENT || fact.placedByOpponent && question.placer == Controller.YOU) Verdict.NO_MATCH else Verdict.MATCH,
            "MECHANICAL", when { fact.placedByYou -> "The modifier's controller must place the counters"; fact.placedByOpponent -> "An opponent of the modifier's controller must place the counters"; else -> "Any player may place the counters" }),
        Decision("placement-change", when (fact.transformation) {
            null -> Verdict.UNKNOWN
            CounterTransformation.Additive(0) -> Verdict.NO_MATCH
            else -> Verdict.MATCH
        },
            "MECHANICAL", fact.action.description)
    ) + listOfNotNull(fact.action.classAvailability?.let {
        Decision("class-level", it.atLevel(question.currentClassLevel), "MECHANICAL",
            "Source requires Class level ${it.minimumLevel} or higher.")
    })
    if (!fact.effectsOnly) return decisions
    val origin = when (question.origin) {
        null, PlacementOrigin.EFFECT -> Verdict.MATCH
        PlacementOrigin.COST, PlacementOrigin.TURN_BASED -> Verdict.NO_MATCH
        PlacementOrigin.UNKNOWN -> Verdict.UNKNOWN
    }
    return decisions + Decision("placement-origin", origin, "MECHANICAL",
        "Only effects can supply this placement. Placement costs and turn-based placements are excluded.")
}

/** One isolated replacement on a positive placement. The caller supplies any required concrete origin. */
fun isolatedCounterModification(fact: CounterPlacementModifier, question: CounterQuestion): Int? {
    val count = question.amount ?: return null
    if (fact.effectsOnly && question.origin == null) return null
    if (fact.action.classAvailability != null && question.currentClassLevel == null) return null
    if (all(counterModifierDecisions(fact, question).map { it.verdict }) != Verdict.MATCH) return null
    val amount = when (val change = fact.transformation) {
        null -> return null
        is CounterTransformation.Additive -> count.toLong() + change.delta
        is CounterTransformation.Multiplicative -> count.toLong() * change.factor
    }
    return amount.coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
}
