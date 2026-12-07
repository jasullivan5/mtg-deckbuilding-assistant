package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.events.Recipient
import com.wingedsheep.sdk.scripting.targets.EffectTarget

/** Query dimensions of one placement. Objective-specific duration and threshold requirements stay with the caller. */
internal class CounterPlacementEvidence(
    val placement: CounterPlacement,
    private val recipients: CreatureRecipientCompatibility,
    private val sourceTypes: Set<CardType>?,
    private val groupContext: Pair<GroupOperationRecipient, Verdict>?
) {
    val group get() = groupContext?.first
    val sourceBound get() = placement.target == EffectTarget.Self || placement.recipient.sourceCreature != null
    val scope get() = placement.recipient.scope()
    val excludedSource get() = placement.action.card.takeIf { group?.excludesSource == true }

    fun decisions(type: CounterType, kind: RecipientKind, controller: Controller?,
        typeStage: String = "counter-type", recipientStage: String = "counter-recipient",
        constraints: SubjectConstraints = SubjectConstraints()): List<Decision> = listOf(
        Decision(typeStage, if (placement.type == type) Verdict.MATCH else Verdict.NO_MATCH,
            "MECHANICAL", "${placement.type.printed} counter placement"),
        Decision(recipientStage, recipients.evaluate(scope, controller, sourceTypes.takeIf { sourceBound },
            sourceBound, excludedSource, kind, constraints), "MECHANICAL", group?.population ?: scope.filter.description),
        Decision("positive-placement", placement.quantity, "MECHANICAL", "Quantity per eligible recipient: ${placement.amount.description}"),
        Decision("placement-context", groupContext?.second ?: placement.context, "MECHANICAL",
            group?.let { "Each member qualifies at battlefield iteration entry: ${it.population}. Native action and branch requirements still apply." }
                ?: "Native ${placement.timing} and branch requirements apply")
    )
}

internal fun PathwayExtractor.placementEvidence(placement: CounterPlacement, recipients: CreatureRecipientCompatibility): CounterPlacementEvidence {
    val origin = placement.action
    return CounterPlacementEvidence(placement, recipients, counterSourceTypes[origin.card to origin.face],
        counterGroupContexts[origin.actionId to origin.path])
}

internal fun CounterPlacementModifier.supportedRecipient(recipients: CreatureRecipientCompatibility,
    kind: RecipientKind, controller: Controller?, sourceTypes: Set<CardType>?,
    constraints: SubjectConstraints = SubjectConstraints()): Verdict {
    fun compatible(pattern: Recipient): Verdict = when (pattern) {
        Recipient.Self -> recipients.evaluate(ObjectScope(actor = "YOU", printedSelfCreature = sourceCreature),
            controller, sourceTypes, sourceBound = true, kind = kind, constraints = constraints)
        is Recipient.Object -> recipients.evaluate(ObjectScope(pattern.filter), controller, kind = kind, constraints = constraints)
        is Recipient.AnyOf -> any(pattern.options.map(::compatible))
        is Recipient.Player, Recipient.AnotherPlayer -> Verdict.NO_MATCH
    }
    return (pattern as? EventPattern.CounterPlacementEvent)?.recipient?.let(::compatible) ?: Verdict.UNKNOWN
}
