package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.Catalog
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Research only. These routes refer to existing extraction evidence and never traverse authored cards.
internal enum class ConstructionMechanic { TOKEN, PLACEMENT, PLACEMENT_CHANGE, STAT, KEYWORD, ARRIVAL, DEPENDENCY }
internal enum class ConstructionDuration { TURN, ONGOING, COUNTERS, UNRESOLVED }

internal data class ConstructionPath(val card: String, val face: String, val action: String, val path: String)
internal data class ConstructionFinding(val route: ConstructionRoute, val decisions: List<Decision>) {
    val verdict = all(decisions.map { it.verdict })
}

internal data class ConstructionRoute(
    val mechanic: ConstructionMechanic,
    val path: ConstructionPath,
    val native: JsonElement,
    val prerequisites: List<String>,
    val context: List<Decision>,
    val creature: ((Boolean) -> Verdict)? = null,
    val positive: Verdict? = null,
    val counter: CounterType? = null,
    val stat: StatModification? = null,
    val keyword: KeywordOperation? = null,
    val duration: ConstructionDuration = ConstructionDuration.UNRESOLVED,
    val base: CreatureCharacteristicBase? = null,
    val tokenContext: Verdict? = null,
    val thresholdWitness: ((Int) -> CreatureStateWitness?)? = null,
    val dependency: CharacteristicDependency? = null
)

internal class ConstructionConstraint(val stage: String, val requiresCompatibleRoute: Boolean = false,
    val check: (ConstructionRoute) -> Decision)
internal data class ConstructionBranch(val mechanic: ConstructionMechanic, val constraints: List<ConstructionConstraint>,
    val relevant: (ConstructionRoute) -> Boolean = { true })
internal data class ConstructedQuestion(val key: String, val branches: List<ConstructionBranch>,
    val equivalent: FocusedConfiguration? = null) {
    fun evaluate(routes: List<ConstructionRoute>): List<ConstructionFinding> {
        val byMechanic = branches.associateBy { it.mechanic }
        return routes.mapNotNull { route ->
            val branch = byMechanic[route.mechanic]?.takeIf { it.relevant(route) } ?: return@mapNotNull null
            val decisions = buildList {
                addAll(route.context)
                for (constraint in branch.constraints) {
                    add(if (!constraint.requiresCompatibleRoute || all(map { it.verdict }) == Verdict.MATCH) constraint.check(route)
                    else decision(constraint.stage, Verdict.UNKNOWN, "A crossing witness requires a compatible underlying operation."))
                }
            }
            ConstructionFinding(route, decisions)
        }
    }
}

private fun decision(stage: String, verdict: Verdict, reason: String) = Decision(stage, verdict, "MECHANICAL", reason)
private fun supported(value: Boolean) = if (value) Verdict.MATCH else Verdict.NO_MATCH
private fun need(stage: String, reason: String, predicate: (ConstructionRoute) -> Verdict?): ConstructionConstraint =
    ConstructionConstraint(stage) { route -> decision(stage, predicate(route) ?: Verdict.UNKNOWN, reason) }
private fun creatures(artifact: Boolean = false) = need("recipient",
    if (artifact) "An artifact creature you control must satisfy the native recipient restrictions."
    else "A creature you control must satisfy the native recipient restrictions.") { it.creature?.invoke(artifact) }
private val positive = need("positive", "The operation can apply a positive quantity per recipient.") { it.positive }
private val growthCounter = need("counter", "A +1/+1 counter is required.") { it.counter?.let { counter -> supported(counter == CounterType.PLUS_ONE_PLUS_ONE) } }
private fun increase(characteristic: Characteristic) =
    need("increase", "The modifier can increase ${characteristic.name.lowercase()}.") { it.stat?.amount(characteristic)?.increase }
private fun duration(request: ConstructionDuration? = null) = need("duration", "The native duration must satisfy ${request ?: "any supported duration"}.") {
    if (it.duration == ConstructionDuration.UNRESOLVED) Verdict.UNKNOWN else supported(request == null || request == it.duration)
}
private fun grants(keyword: Keyword) = need("keyword", "The instruction must grant ${keyword.displayName}.") {
    it.keyword?.let { op -> all(listOf(supported(op.change == KeywordChange.GRANT),
        if (op.capability == null) Verdict.UNKNOWN else supported(op.nativeKeyword == keyword.name))) }
}
private fun fixedBasePower(minimum: Int) = need("base-power", "The same template has fixed base power of at least $minimum.") {
    it.base?.power?.let { power -> supported(power >= minimum) }
}
private val viableToken = need("base-toughness", "The template has a positive fixed base toughness.") {
    if ((it.base?.toughness ?: 0) > 0) Verdict.MATCH else Verdict.UNKNOWN
}
private val tokenContext = need("token-context", "The native timing and branch must permit token entry.") { it.tokenContext }
private fun witness(stage: String, minimum: Int, crossing: Boolean = false) = ConstructionConstraint(stage, requiresCompatibleRoute = crossing) { route ->
    val example = route.thresholdWitness?.invoke(minimum)
    decision(stage, when {
        example != null -> Verdict.MATCH
        route.mechanic == ConstructionMechanic.ARRIVAL && route.base?.power?.let { it < minimum } == true -> Verdict.NO_MATCH
        else -> Verdict.UNKNOWN
    },
        if (example == null) "No bounded same-creature witness establishes power $minimum."
        else "${example.example} supplies power ${example.startingValue}" +
            (example.assumedIncrease?.let { " before a fixed increase of $it." } ?: "."))
}
private fun requiredPower(minimum: Int) = need("required-power", "The native prerequisite entails power $minimum or greater.") {
    it.dependency?.let { dep -> supported(dep.characteristic == Characteristic.POWER && dep.minimum >= minimum) }
}
private fun branch(mechanic: ConstructionMechanic, vararg constraints: ConstructionConstraint) =
    ConstructionBranch(mechanic, constraints.toList())

internal val constructionQuestions = listOf(
    ConstructedQuestion("creature-tokens", listOf(branch(ConstructionMechanic.TOKEN, creatures(), positive)),
        FocusedConfiguration.Tokens(CreatedTokenType.CREATURE, CreatedTokenSubtype.ANY)),
    ConstructedQuestion("place-growth-counters", listOf(branch(ConstructionMechanic.PLACEMENT, growthCounter, creatures(), positive)),
        FocusedConfiguration.Counters(PlacementCounter.PLUS_ONE_PLUS_ONE, PlacementRecipient.CREATURE)),
    ConstructedQuestion("raise-power", listOf(
        branch(ConstructionMechanic.STAT, creatures(), increase(Characteristic.POWER), duration()),
        branch(ConstructionMechanic.PLACEMENT, growthCounter, creatures(), positive, duration()).copy(
            relevant = { it.counter in setOf(CounterType.PLUS_ONE_PLUS_ONE, CounterType.MINUS_ONE_MINUS_ONE) }),
        branch(ConstructionMechanic.PLACEMENT_CHANGE)
    ), FocusedConfiguration.Characteristics()),
    ConstructedQuestion("grant-flying", listOf(branch(ConstructionMechanic.KEYWORD, grants(Keyword.FLYING), creatures(), duration())),
        FocusedConfiguration.Keywords()),
    ConstructedQuestion("establish-power-4", listOf(
        branch(ConstructionMechanic.TOKEN, creatures(), positive, tokenContext, fixedBasePower(4), viableToken),
        branch(ConstructionMechanic.ARRIVAL, witness("entrant-power", 4)),
        branch(ConstructionMechanic.STAT, creatures(), increase(Characteristic.POWER), duration(), witness("crossing", 4, crossing = true)),
        branch(ConstructionMechanic.PLACEMENT, growthCounter, creatures(), positive, witness("crossing", 4, crossing = true))
            .copy(relevant = { it.counter == CounterType.PLUS_ONE_PLUS_ONE })
    ), FocusedConfiguration.CreatureState(modes = setOf(CharacteristicStateMode.CONTRIBUTES))),
    ConstructedQuestion("depend-on-power-4", listOf(branch(ConstructionMechanic.DEPENDENCY, creatures(), requiredPower(4))),
        FocusedConfiguration.CreatureState(modes = setOf(CharacteristicStateMode.DEPENDS))),
    ConstructedQuestion("create-base-power-4-tokens", listOf(branch(ConstructionMechanic.TOKEN, creatures(), positive, fixedBasePower(4)))),
    ConstructedQuestion("haste-for-artifact-creatures", listOf(branch(ConstructionMechanic.KEYWORD, grants(Keyword.HASTE), creatures(artifact = true), duration()))),
    ConstructedQuestion("temporary-artifact-toughness", listOf(
        branch(ConstructionMechanic.STAT, creatures(artifact = true), increase(Characteristic.TOUGHNESS), duration(ConstructionDuration.TURN))))
)

internal fun MechanicalFact.constructionPath() = ConstructionPath(card, face, actionId, path)
private fun CounterAction.constructionPath() = ConstructionPath(card, face, actionId, path)

internal class ConstructionRoutes(private val catalog: Catalog) {
    private val recipients = catalog.creatureRecipients

    private fun creature(scope: ObjectScope, sourceBound: Boolean = false, sourceTypes: Set<CardType>? = null,
        excludedSource: String? = null): (Boolean) -> Verdict = { artifact ->
        val filter = scope.filter
        val constrained = if (artifact) scope.copy(filter = filter.copy(cardPredicates = filter.cardPredicates + CardPredicate.IsArtifact)) else scope
        recipients.evaluate(constrained, Controller.YOU, sourceTypes, sourceBound, excludedSource)
    }

    private fun crossing(path: ConstructionPath, scope: ObjectScope, increment: Int?, self: Boolean,
        excludes: Boolean): (Int) -> CreatureStateWitness? = { minimum ->
        if (increment == null || increment <= 0 || self && path.face != "front") null
        else recipients.characteristicWitness(scope, Characteristic.POWER, (minimum - increment) until minimum,
            exactSource = path.card.takeIf { self }, excludesSource = path.card.takeIf { excludes })?.copy(assumedIncrease = increment)
    }

    private fun arrival(fact: MechanicalFact): ConstructionRoute {
        val self = fact.binding == "Self"
        val native = fact.native as? JsonObject
        val target = (native?.get("target") as? JsonObject)?.get("type")
        val direct = native?.get("type") == JsonPrimitive("MoveToZone") && fact.movesOriginalCard &&
            (self || target in listOf(JsonPrimitive("ContextTarget"), JsonPrimitive("BoundVariable")))
        val compatible = fact.compatible(FactConstraints(kind = FactKind.MOVE_OBJECT, creature = true,
            token = TokenStatus.NONTOKEN, from = Zone.GRAVEYARD, to = Zone.BATTLEFIELD, controller = Controller.YOU))
        val context = listOf(
            decision("arrival", compatible, "The original creature card arrives under your control."),
            decision("direct-arrival", if (direct) Verdict.MATCH else Verdict.UNKNOWN, "Requires a bounded direct graveyard move."))
        val base = if (self && fact.face == "front") catalog.card(fact.card)?.fixedCreatureBase() else null
        return ConstructionRoute(ConstructionMechanic.ARRIVAL, fact.constructionPath(), fact.native, fact.prerequisites, context,
            thresholdWitness = { minimum ->
                when {
                    !direct || compatible != Verdict.MATCH -> null
                    self -> base?.power?.takeIf { it >= minimum && (base.toughness ?: 0) > 0 }
                        ?.let { CreatureStateWitness(fact.card, it) }
                    else -> recipients.characteristicWitness(ObjectScope(fact.objectFilter), Characteristic.POWER, minimum..Int.MAX_VALUE)
                }
            }, base = base)
    }

    fun extract(extracted: PathwayExtractor): List<ConstructionRoute> = buildList {
        val sourceTypes = extracted.counterSourceTypes
        for (fact in extracted.facts) {
            val path = fact.constructionPath()
            val stat = fact.statModification
            val token = fact.tokenCreation
            when {
                token != null -> add(ConstructionRoute(ConstructionMechanic.TOKEN, path, fact.native, fact.prerequisites,
                    emptyList(), creature = { artifact ->
                        val compatible = fact.compatible(FactConstraints(kind = FactKind.CREATE_TOKEN, createdCreature = true,
                            controller = Controller.YOU))
                        if (artifact) all(listOf(compatible, extracted.tokenSubjects[fact.id]?.types
                            ?.let { supported(CardType.ARTIFACT in it) } ?: Verdict.UNKNOWN)) else compatible
                    }, positive = token.positiveQuantity, base = extracted.creatureStateTokenBases[fact.id],
                    tokenContext = extracted.creatureStateTokenContexts[fact.id]))
                stat != null -> {
                    val self = stat.recipient == StatRecipient.SOURCE
                    val scope = fact.statRecipientScope()
                    val bounds = stat.power.bounds
                    val fixed = bounds.lower?.takeIf { it == bounds.upper && it in 1..Int.MAX_VALUE.toLong() }
                        ?.toInt()?.takeUnless { self && stat.duration == StatDuration.ONGOING }
                    add(ConstructionRoute(ConstructionMechanic.STAT, path, fact.native, fact.prerequisites,
                        listOf(decision("modification-context", fact.confidence, "The native action and branch must apply.")),
                        creature(scope, self, sourceTypes[fact.card to fact.face].takeIf { self }, fact.card.takeIf { stat.excludesSource }),
                        stat = stat, duration = when (stat.duration) {
                            StatDuration.TURN_CLEANUP -> ConstructionDuration.TURN
                            StatDuration.ONGOING -> ConstructionDuration.ONGOING
                            StatDuration.OTHER -> ConstructionDuration.UNRESOLVED
                        }, thresholdWitness = crossing(path, scope, fixed, self, stat.excludesSource)))
                }
                fact.kind == FactKind.MOVE_OBJECT && fact.sourceZone == Zone.GRAVEYARD && fact.destinationZone == Zone.BATTLEFIELD ->
                    add(arrival(fact))
            }
        }
        for (placement in extracted.counterPlacements) {
            val origin = placement.action
            val path = origin.constructionPath()
            val group = extracted.counterGroupContexts[origin.actionId to origin.path]
            val self = placement.target == EffectTarget.Self || placement.recipient.sourceCreature != null
            val exclude = group?.first?.excludesSource == true
            val scope = placement.recipient.scope()
            val increase = (placement.amount as? DynamicAmount.Fixed)?.amount.takeIf { placement.timing == PlacementTiming.RESOLUTION }
            add(ConstructionRoute(ConstructionMechanic.PLACEMENT, path, origin.native, origin.prerequisites,
                listOf(decision("placement-context", group?.second ?: placement.context,
                    group?.first?.population ?: "Native placement conditions and choices apply.")),
                creature(scope, self, sourceTypes[origin.card to origin.face].takeIf { self }, origin.card.takeIf { exclude }),
                placement.quantity, placement.type, duration = ConstructionDuration.COUNTERS,
                thresholdWitness = crossing(path, scope, increase, self, exclude)))
        }
        for (modifier in extracted.counterModifiers) {
            val origin = modifier.action
            add(ConstructionRoute(ConstructionMechanic.PLACEMENT_CHANGE, origin.constructionPath(), origin.native,
                origin.prerequisites, FocusedConfiguration.Characteristics().modifierDecisions(modifier, recipients,
                    sourceTypes[origin.card to origin.face])))
        }
        for (action in extracted.actions) for (operation in action.keywordOperations) {
            val binding = extracted.keywordRecipients[action.id to operation.path] ?: continue
            val native = nativeAt(action, operation.path)
            add(ConstructionRoute(ConstructionMechanic.KEYWORD,
                ConstructionPath(action.card, action.face, action.id, operation.path), native ?: JsonNull, binding.prerequisites,
                listOf(decision("activation", binding.activationSupport, "Native activation restrictions apply."),
                    decision("branch", operation.branchSupport, "Native branch prerequisites apply."),
                    decision("ongoing-condition", if (operation.ongoingConditionPath == null) Verdict.MATCH else Verdict.UNKNOWN,
                        operation.ongoingConditionPath ?: "No separate ongoing condition."),
                    decision("native-path", if (native == null) Verdict.UNKNOWN else Verdict.MATCH, operation.path)),
                creature = { artifact ->
                    val self = operation.recipient == KeywordRecipient.SOURCE
                    creature(binding.scope, self, sourceTypes[action.card to action.face].takeIf { artifact && self },
                        excludedSource = action.card.takeIf { binding.excludesSource })(artifact)
                },
                keyword = operation, duration = when {
                    operation.applicationCheckpoint == KeywordCheckpoint.STATIC_WHILE_ACTIVE -> ConstructionDuration.ONGOING
                    operation.expiry == KeywordExpiry.TURN_CLEANUP -> ConstructionDuration.TURN
                    else -> ConstructionDuration.UNRESOLVED
                }))
        }
        val actions = extracted.actions.associateBy { it.id }
        for (dependency in extracted.characteristicDependencies) {
            val action = actions[dependency.actionId] ?: continue
            val native = nativeAt(action, dependency.path)
            add(ConstructionRoute(ConstructionMechanic.DEPENDENCY, ConstructionPath(action.card, action.face, action.id, dependency.path),
                native ?: JsonNull, dependency.prerequisites +
                    listOfNotNull("The source cannot satisfy the requirement.".takeIf { dependency.excludesSource }),
                listOf(decision("dependency-context", dependency.support, "The native timing and subject must establish the dependency."),
                    decision("native-path", if (native == null) Verdict.UNKNOWN else Verdict.MATCH, dependency.path)),
                creature(dependency.scope, excludedSource = action.card.takeIf { dependency.excludesSource }),
                dependency = dependency))
        }
    }
}
