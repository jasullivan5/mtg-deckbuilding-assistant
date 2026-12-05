package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.TriggerBinding
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.targets.TargetRequirement
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** This increment interprets triggered branches, not every possible event beneficiary.
 * Native replacement/prevention mechanisms are not represented by absence of these records. */
@Serializable data class EventContext(
    val trigger: EventPattern, val binding: TriggerBinding, val activeZones: Set<Zone>,
    val sourceIsCreature: Boolean, val nativeAbility: JsonElement,
    val confidence: Verdict, val requirements: List<String>
)
/** Operation-specific summary. Causal identity comes from the native event, action and path. */
@Serializable enum class OutcomeKind { DRAW_CARDS, CREATE_TOKEN, FORCED_SACRIFICE, LOSE_LIFE, GAIN_LIFE, DEAL_PLAYER_DAMAGE, PLACE_COUNTERS, MOVE_OBJECT }

@Serializable enum class EventRecipientRelation {
    TRIGGERING_OBJECT_OWNER, TRIGGERING_OBJECT_CONTROLLER_AT_RESOLUTION, TRIGGERING_OBJECT_LAST_CONTROLLER,
    PLAYER_ALTERNATIVE
}

@Serializable data class EventPlayerBinding(
    val target: EffectTarget, val iteration: Player? = null, val description: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val relation: EventRecipientRelation? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val requirement: TargetRequirement? = null
)
@Serializable data class EventOutcome(
    val id: String, val card: String, val face: String, val actionId: String, val path: String,
    val event: EventContext, val kind: OutcomeKind, val quantity: DynamicAmount,
    val recipient: String, val confidence: Verdict, val positiveQuantity: Verdict,
    val optional: Boolean, val prerequisites: List<String>, val native: JsonElement,
    val token: TokenCreation? = null, val factId: String? = null,
    val mechanism: String = "TRIGGERED_ABILITY", val linkage: String = "SAME_TRIGGER_BRANCH",
    val unresolved: List<String> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val playerBinding: EventPlayerBinding? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val counterPlacement: CounterPlacement? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val movement: TriggeredMovement? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val quantityEvidence: TriggeredQuantity? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val independentPopulationPrerequisite: IndependentPopulationPrerequisite? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val groupCounterRecipient: GroupCounterRecipient? = null
)

/** Only native references with an identified object and checkpoint. Other events bind their context differently. */
internal fun eventRelativeRecipient(event: EventContext, target: EffectTarget): EventRecipientRelation? {
    val zone = event.trigger as? EventPattern.ZoneChangeEvent ?: return null
    if (event.binding !in setOf(TriggerBinding.SELF, TriggerBinding.ANY, TriggerBinding.OTHER)) return null
    return when (target) {
        EffectTarget.PlayerRef(Player.OwnerOfTriggeringEntity) ->
            EventRecipientRelation.TRIGGERING_OBJECT_OWNER.takeIf { zone.to == Zone.GRAVEYARD || zone.from == Zone.BATTLEFIELD }
        EffectTarget.ControllerOfTriggeringEntity -> when {
            zone.to == Zone.BATTLEFIELD && zone.from != Zone.BATTLEFIELD -> EventRecipientRelation.TRIGGERING_OBJECT_CONTROLLER_AT_RESOLUTION
            zone.from == Zone.BATTLEFIELD && zone.to != null && zone.to != Zone.BATTLEFIELD -> EventRecipientRelation.TRIGGERING_OBJECT_LAST_CONTROLLER
            else -> null
        }
        else -> null
    }
}

/** An event intersection, not a game-state or trigger-frequency solver. Controller/owner
 * refer to the event object, relative to the ability controller; they are independent. */
data class ZoneEventRequirement(val from: Zone? = null, val to: Zone? = null,
    val creature: Boolean = true, val controller: Controller? = null,
    val token: TokenStatus? = null, val owner: Controller? = null)

fun eventIntersection(context: EventContext, requirement: ZoneEventRequirement): Verdict = eventIntersection(context, requirement, null)

internal fun eventIntersection(context: EventContext, requirement: ZoneEventRequirement, subject: CreatureEventWitness?): Verdict {
    if (context.trigger is EventPattern.AnyOf) return any(context.trigger.events.map { eventIntersection(context.copy(trigger=it), requirement, subject) })
    val event=context.trigger as? EventPattern.ZoneChangeEvent ?: return if (potentialUninterpretedDeath(context.trigger)) Verdict.UNKNOWN else Verdict.NO_MATCH
    fun zone(actual: Zone?, required: Zone?) = if(required==null || actual==null || actual==required) Verdict.MATCH else Verdict.NO_MATCH
    val zones=all(listOf(zone(event.from,requirement.from),zone(event.to,requirement.to),
        if(requirement.to!=null && event.excludeTo==requirement.to) Verdict.NO_MATCH else Verdict.MATCH))
    if(zones==Verdict.NO_MATCH) return zones
    // SELF is controlled by the source's controller, not an arbitrarily chosen opponent.
    if(context.binding==TriggerBinding.SELF && requirement.controller==Controller.OPPONENT) return Verdict.NO_MATCH
    val actor=if(context.binding==TriggerBinding.SELF) "YOU" else requirement.controller?.name ?: "ANY"
    // Reuse the correlated filter evaluator. Its owner alternatives preserve OR/AND and
    // owner versus controller; the event witness has the requested controller.
    val witness=MechanicalFact("event","", "", "", "",FactKind.OTHER_OPERATION,"EVENT","EVENT",
        event.filter,sourceZone=if(event.from==Zone.BATTLEFIELD || event.to==Zone.BATTLEFIELD || requirement.from==Zone.BATTLEFIELD || requirement.to==Zone.BATTLEFIELD) Zone.BATTLEFIELD else null,
        sourcePlayer=actor,native=context.nativeAbility)
    val filter=witness.compatible(FactConstraints(creature=requirement.creature,token=requirement.token,owner=requirement.owner),subject)
    return all(listOf(zones,filter,context.confidence,
        if(context.binding==TriggerBinding.SELF && requirement.creature && !context.sourceIsCreature) Verdict.UNKNOWN else Verdict.MATCH,
        if(event.excludeSacrifice || event.requireCraftMaterial || event.requireEmergeSacrifice) Verdict.UNKNOWN else Verdict.MATCH))
}

data class EvaluatedEventOutcome(val outcome: EventOutcome,val decisions: List<Decision>) {
    val verdict get()=all(decisions.map { it.verdict })
}
fun eventOperationDecisions(o: EventOutcome, requirement: ZoneEventRequirement): List<Decision> =
    operationDecisions(o, Decision("qualifying-event", eventIntersection(o.event, requirement), "MECHANICAL",
        "Intersection with $requirement; native binding=${o.event.binding}; trigger=${o.event.trigger}"))

private fun operationDecisions(o: EventOutcome, event: Decision, establishedQuantity: Boolean = true,
    conditionalBranch: Boolean = false, groupCounter: GroupCounterRecipient? = null): List<Decision> = listOf(
        event,
        Decision("same-ability-outcome",if (conditionalBranch) Verdict.MATCH else groupCounter?.context ?: o.confidence,"MECHANICAL",
            "${o.actionId} / ${o.path}; ${o.linkage}; unsupported conditions remain unresolved"),
        Decision("outcome-recipient",if (groupCounter != null || o.recipient != "UNKNOWN") Verdict.MATCH else Verdict.UNKNOWN,
            "MECHANICAL",groupCounter?.let {
                "Each eligible battlefield member at resolution: ${it.population}. The group can be empty."
            } ?: "Native outcome receiver=${o.recipient}; not a strategic value judgment"),
        Decision("positive-outcome-quantity",
            o.quantityEvidence?.positivePotential?.takeIf { establishedQuantity && o.positiveQuantity == Verdict.UNKNOWN }
                ?: o.positiveQuantity,"MECHANICAL",o.movement?.collection?.let {
            "The collection can have up to ${it.maximum} eligible member(s). It must contain an actual member for movement."
        } ?: "Positive native quantity required: ${o.quantity}")
)

private val deathEvent = ZoneEventRequirement(Zone.BATTLEFIELD, Zone.GRAVEYARD, true, Controller.YOU, TokenStatus.NONTOKEN)

fun deathResponses(outcomes: List<EventOutcome>): List<EvaluatedEventOutcome> = outcomes.map { o ->
    val decisions = operationDecisions(o, Decision("qualifying-death-event", eventIntersection(o.event, deathEvent), "MECHANICAL",
        "Intersection with our nontoken creature's battlefield-to-graveyard event; native binding=${o.event.binding}; trigger=${o.event.trigger}"),
        establishedQuantity = false)
    val legacyPolicy = if ((o.kind == OutcomeKind.DRAW_CARDS || o.kind == OutcomeKind.CREATE_TOKEN) && o.recipient == "OPPONENT")
        listOf(Decision("legacy-draw-token-recipient", Verdict.NO_MATCH, "POLICY", "The historical draw and token response policy excludes opponent-only recipients."))
    else emptyList()
    EvaluatedEventOutcome(o, decisions + legacyPolicy)
}

internal fun potentialUninterpretedDeath(event: EventPattern): Boolean = when(event) {
    is EventPattern.CreaturesYouControlDiedEvent, is EventPattern.CreatureDealtDamageBySourceDiesEvent,
    is EventPattern.CardsPutIntoGraveyardEvent, is EventPattern.PermanentsSacrificedEvent,
    is EventPattern.ExploitedEvent, is EventPattern.DestroyEvent -> true
    is EventPattern.AnyOf -> event.events.any { potentialUninterpretedDeath(it) || potentiallyDeathZone(it) }
    else -> false
}
internal fun potentiallyDeathZone(event: EventPattern): Boolean = (event as? EventPattern.ZoneChangeEvent)?.let {
    (it.from==null || it.from==Zone.BATTLEFIELD) && (it.to==null || it.to==Zone.GRAVEYARD) && it.excludeTo!=Zone.GRAVEYARD
} == true

/** Project only potentially overlapping zone events; other events remain inspectable in
 * shared records, not spurious death-objective negatives. */
internal fun deathResponseResults(catalog: dev.mtg.assistant.Catalog, outcomes: List<EventOutcome>,
    eligibility: Map<String,EligibilityEvidence>, unsupported: List<Unsupported>,
    configuration: FocusedConfiguration.Deaths? = null): List<ResultEvidence> =
    // Legacy movement-as-removal is already handled by its own pathway and policy.
    (if (configuration == null) deathResponses(outcomes.filter { it.kind != OutcomeKind.MOVE_OBJECT }) else outcomes.map { outcome ->
        val move = outcome.movement
        val movesDyingObject = move?.checkpoint == MovementCheckpoint.EVENT_ARRIVAL && move.requiresOriginalCard &&
            outcome.event.movementEventArrival() == move.sourceZone &&
            (move.subject == MovementSubject.EVENT_OBJECT || outcome.event.binding == TriggerBinding.SELF)
        val originalCard = if (movesDyingObject && configuration.token == DeathToken.TOKEN)
            listOf(Decision("movement-original-card", Verdict.NO_MATCH, "MECHANICAL",
                "The instruction moves the original card from this death. A token that left the battlefield cannot make this move."))
            else emptyList()
        val prerequisite = outcome.independentPopulationPrerequisite
        val event = if (prerequisite == null) outcome.event else outcome.event.copy(confidence = Verdict.MATCH)
        val populationDecision = prerequisite?.let {
            Decision("independent-population-prerequisite", Verdict.MATCH, "MECHANICAL",
                "A separate ${it.subtype} card can satisfy ${it.conditionPath} in the controller's graveyard at trigger detection and again at resolution.")
        }
        EvaluatedEventOutcome(outcome, operationDecisions(outcome, configuredDeathTrigger(event, configuration.token),
            conditionalBranch = prerequisite != null, groupCounter = outcome.groupCounterRecipient) + listOfNotNull(populationDecision) + originalCard)
    }).filter { row ->
        potentiallyDeathZone(row.outcome.event.trigger) || potentialUninterpretedDeath(row.outcome.event.trigger)
    }.map { row ->
        val o=row.outcome; val card=catalog.card(o.card)!!; val e=eligibility.getValue(o.card)
        val provenance=catalog.provenance(o.card)
        val source=if(provenance.origin=="UPSTREAM_ARGENTUM") DefinitionSources.paths[o.card] else null
        val partial=o.confidence==Verdict.UNKNOWN || unsupported.any { it.actionId==o.actionId }
        ResultEvidence(card=o.card,identifier=card.oracleId ?: "${card.setCode}:${card.metadata.collectorNumber}:${card.name}",face=o.face,
            actionId=o.actionId,abilityPath=o.path,branch=Contribution.DEATH_TRIGGERED_OUTCOME,verdict=row.verdict,
            operation=o.kind.name,costOrEffect="EFFECT",affectedScope=o.event.trigger.description,
            prerequisites=o.prerequisites+o.event.requirements+listOf(
                if (configuration == null) "The qualifying nontoken creature must actually die; death replacements, trigger suppression, legal targets and resolution can prevent this outcome"
                else "The qualifying ${configuration.token.subjectLabel} must actually die. Replacement effects, trigger restrictions and legal resolution still apply.",
                "Binding=${o.event.binding}; source face ${o.face}, native active-zone rules ${o.event.activeZones} and last-known information must permit triggering"),
            dependency=o.event.trigger.description,nativeOperation=o.native,decisions=row.decisions,
            sourceReferences=listOfNotNull(source?.let { "$ARGENTUM_REPOSITORY_URL/blob/$ARGENTUM_SHA/$it" },if(provenance.origin=="APPLICATION_EXTENSION") provenance.source else null),
            commanderLegality=e.format,deckEligibility=e.deck,
            interpretation=if(partial) "PARTIAL_ACTION_SUPPORTED_OUTCOME_NOT_GAMEPLAY_VERIFIED" else "STRUCTURAL_POTENTIAL_NOT_GAMEPLAY_VERIFIED",
            contributionClassification=Contribution.DEATH_TRIGGERED_OUTCOME.takeIf { row.verdict==Verdict.MATCH },
            provenance=provenance,enablingRelationship="DEATH_TRIGGERS_OUTCOME",
            mechanicalCompatibility=all(row.decisions.filter { it.basis == "MECHANICAL" }.map { it.verdict }),
            policyAcceptance=all(row.decisions.filter { it.basis == "POLICY" }.map { it.verdict }),
            mechanicalCapability="DEATH_TRIGGERED_${o.kind}".takeIf { row.verdict==Verdict.MATCH },localSupport=if(partial || row.verdict==Verdict.UNKNOWN) SupportStatus.PARTIALLY_SUPPORTED else SupportStatus.SUPPORTED,
            controllerCompatibility=eventIntersection(o.event,ZoneEventRequirement(Zone.BATTLEFIELD,Zone.GRAVEYARD,controller=Controller.YOU)),
            nontokenCompatibility=eventIntersection(o.event,ZoneEventRequirement(Zone.BATTLEFIELD,Zone.GRAVEYARD,token=TokenStatus.NONTOKEN)),
            circumstances=Circumstances("TRIGGERED",if(o.optional) Verdict.NO_MATCH else Verdict.MATCH,false,o.linkage!="SAME_TRIGGER_BRANCH",o.prerequisites,false,
                listOf("Binding=${o.event.binding}"),"Per matching native event and retained turn caps/conditions; not guaranteed repeatability"),eventOutcome=o)
    }
