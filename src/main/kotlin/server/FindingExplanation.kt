package dev.mtg.assistant.explorer

import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.events.Recipient
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import dev.mtg.assistant.discovery.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

internal fun JsonElement?.obj() = this as? JsonObject
internal fun JsonObject?.text(key: String) = (this?.get(key) as? JsonPrimitive)?.contentOrNull
private fun JsonObject?.array(key: String) = (this?.get(key) as? JsonArray).orEmpty()

@Serializable data class PathwayExplanation(
    val summary: String, val requirements: List<String>, val unknowns: List<String> = emptyList(),
    val mechanic: String = "Other relationships", val outcome: String = ""
)

/** A bounded description of represented SDK records. This never accepts/rejects a pathway. */
private fun predicate(p: JsonObject): String = when (p.text("type")) {
    "IsCreature" -> "a creature"
    "IsArtifact" -> "an artifact"
    "IsLand" -> "a land"
    "IsEnchantment" -> "an enchantment"
    "IsPlaneswalker" -> "a planeswalker"
    "IsPermanent" -> "a permanent"
    "IsNontoken" -> "a nontoken permanent"
    "IsToken" -> "a token"
    "IsNoncreature" -> "a noncreature permanent"
    "Or", "And" -> p.array("predicates").joinToString(if (p.text("type") == "Or") " or " else " and ") {
        "(${it.obj()?.let(::predicate) ?: "an unresolved object"})"
    }
    "Not" -> "an object other than ${p["predicate"].obj()?.let(::predicate) ?: "an unresolved object"}"
    else -> "an object with an additional requirement the explanation cannot translate"
}

internal fun filterDescription(filter: JsonObject?): String {
    if (filter == null) return "an affected object whose type is unresolved"
    val predicates = filter.array("cardPredicates").mapNotNull { it.obj() }
    val simple = setOf("IsCreature", "IsArtifact", "IsLand", "IsEnchantment", "IsPlaneswalker", "IsPermanent", "IsNontoken", "NotColor")
    if (predicates.isNotEmpty() && predicates.all { it.text("type") in simple } && filter.array("anyOf").isEmpty()) {
        val kinds = predicates.mapNotNull { when (it.text("type")) {
            "IsCreature" -> "creature"; "IsArtifact" -> "artifact"; "IsLand" -> "land"
            "IsEnchantment" -> "enchantment"; "IsPlaneswalker" -> "planeswalker"; "IsPermanent" -> "permanent"; else -> null
        } }
        val modifiers = predicates.mapNotNull { when (it.text("type")) {
            "IsNontoken" -> "nontoken"
            "NotColor" -> it.text("color")?.lowercase()?.let { color -> "non$color" }
            else -> null
        } }
        val controller = when (filter["controllerPredicate"].obj().text("type")) {
            "ControlledByYou" -> " you control"; "ControlledByOpponent" -> " an opponent controls"
            null -> ""; else -> " subject to an additional controller restriction"
        }
        val phrase = (modifiers + kinds.ifEmpty { listOf("permanent") }).joinToString(" ")
        val state = if (filter.array("statePredicates").isNotEmpty()) " with additional state restrictions" else ""
        return "${if (phrase.firstOrNull() in listOf('a','e','i','o','u')) "an" else "a"} $phrase$controller$state"
    }
    val clauses = filter.array("cardPredicates").map { it.obj()?.let(::predicate) ?: "an unresolved object" } +
        filter.array("anyOf").takeIf { it.isNotEmpty() }?.let { branches ->
            listOf(branches.joinToString(" or ") { "(${filterDescription(it.obj())})" }) }.orEmpty()
    return clauses.joinToString(" and ").ifBlank { "a permanent" }
}

private fun costDescriptions(node: JsonObject?): List<String> = when (node.text("type")) {
    null -> emptyList()
    "CostComposite" -> node.array("costs").flatMap { costDescriptions(it.obj()) }
    "CostAtomWrapper" -> costDescriptions(node?.get("atom").obj())
    "AtomMana" -> listOf("Pay ${node.text("cost") ?: "the represented mana cost"}.")
    "CostTap" -> listOf("Tap this source; it must be untapped. A creature normally needs haste or to have been under your control since your turn began.")
    "AtomSacrifice", "Sacrifice", "AtomSacrificeAll" -> emptyList() // Described by the exact result, not a second cost evaluator.
    else -> listOf("Additional costs are retained in the detailed ability record; this explanation does not translate them.")
}

fun mechanic(result: ResultEvidence): String = when {
    result.deathContribution?.mode == DeathContributionMode.GENERATES -> "Causes qualifying deaths"
    result.deathContribution?.mode == DeathContributionMode.RESPONDS -> "Responds to qualifying deaths"
    result.deathContribution?.mode == DeathContributionMode.SUPPLIES -> "Supplies creature inputs"
    result.branch == Contribution.CREATURE_CHARACTERISTIC_STATE -> "Creature characteristic state"
    result.branch == Contribution.KEYWORD_MODIFICATION -> "Keyword modification"
    result.branch == Contribution.CHARACTERISTIC_MODIFICATION -> "Direct power or toughness modification"
    result.branch == Contribution.COUNTER_PLACEMENT -> "Places +1/+1 counters"
    result.branch == Contribution.COUNTER_MODIFICATION -> "Modifies +1/+1 counter placement"
    result.branch==Contribution.STATE_BENEFICIARY -> if(result.verdict==Verdict.MATCH) "Depends on death history" else "Death history check"
    result.branch==Contribution.INTRINSIC_CREATURE_INPUT -> when(result.verdict) {
        Verdict.MATCH->"Supplies creature inputs";Verdict.UNKNOWN->"Creature input needs investigation";else->"Nonqualifying self-return check"
    }
    result.branch == Contribution.DEATH_TRIGGERED_OUTCOME -> when(result.verdict) { Verdict.MATCH->"Responds to deaths";Verdict.UNKNOWN->"Death response needs investigation";else->"Nonqualifying event response" }
    result.branch == Contribution.DEATH_ENHANCED_REMOVAL -> "Benefits from a creature dying"
    result.branch == Contribution.REANIMATE_OWN_CREATURE -> "Return from the graveyard"
    result.branch == Contribution.CREATE_CREATURE_TOKEN -> "Create creature tokens"
    result.branch == Contribution.CREATE_TOKEN -> "Create tokens"
    result.operation == "SACRIFICE" -> "Sacrifice"
    result.operation == "MILL" -> "Mill"
    result.operation == "DISCARD" -> "Discard"
    result.operation == "DESTROY" -> "Destruction"
    result.operation == "DAMAGE_POTENTIALLY_LETHAL" -> "Damage"
    result.operation == "TOUGHNESS_REDUCTION" -> "Reduce toughness"
    result.operation == "MOVE_TO_GRAVEYARD" -> "Move to the graveyard"
    else -> "Other relationships"
}

fun explain(result: ResultEvidence, action: ActionEvidence? = null, configuration: FocusedConfiguration? = null): PathwayExplanation {
    if (result.deathContribution == null) {
        val explanation = describePathway(result, action, configuration)
        val subject = when (configuration) {
            is FocusedConfiguration.Counters -> configuration.recipientSubject
            is FocusedConfiguration.Characteristics -> configuration.subject
            is FocusedConfiguration.Keywords -> configuration.subject
            else -> return explanation
        }
        if (subject == SubjectConstraints()) return explanation
        val artifact = configuration is FocusedConfiguration.Counters && configuration.recipient == PlacementRecipient.ARTIFACT
        return explanation.copy(requirements = explanation.requirements +
            "Requested recipient restriction: ${subject.label(artifact)}.")
    }
    val death = result.deathContribution
    val explanation = describePathway(result, action, configuration)
    return explanation.copy(
        summary = "${mechanic(result)} · ${explanation.summary}",
        requirements = (explanation.requirements + listOfNotNull(
            "A ${death.token.subjectLabel} must move from battlefield to graveyard.".takeIf { result.eventOutcome == null }) +
            if (death.mode == DeathContributionMode.SUPPLIES)
                listOf("This ability supplies a creature. A later death needs a separate legal operation and actual graveyard arrival.") else emptyList()).distinct(),
        unknowns = (explanation.unknowns + result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.reason }).distinct())
}

private fun describePathway(result: ResultEvidence, action: ActionEvidence?, configuration: FocusedConfiguration?): PathwayExplanation {
    result.playerEvent?.let { effect ->
        val draw = effect.kind == PlayerEventKind.DRAW
        val amount = effect.amount.description
        val operation = when {
            effect.kind == PlayerEventKind.DAMAGE ->
                if (effect.amount is com.wingedsheep.sdk.scripting.values.DynamicAmount.Fixed) "Deal $amount noncombat damage"
                else "Deal noncombat damage equal to $amount"
            effect.kind == PlayerEventKind.LOSE_LIFE ->
                if (effect.amount is com.wingedsheep.sdk.scripting.values.DynamicAmount.Fixed) "Lose $amount life"
                else "Lose life equal to $amount"
            effect.amount is com.wingedsheep.sdk.scripting.values.DynamicAmount.Fixed ->
                if (draw) "Draw $amount ${if (amount == "1") "card" else "cards"}" else "Gain $amount life"
            draw -> "Draw cards equal to $amount"
            else -> "Gain life equal to $amount"
        }
        val restriction = when (effect.kind) {
            PlayerEventKind.DRAW -> "Cards must be available to draw. Native draw restrictions and replacements can change the result."
            PlayerEventKind.GAIN_LIFE -> "Native life-gain restrictions and replacements can change the result."
            PlayerEventKind.DAMAGE ->
                if (result.nativeOperation.obj()?.get("cantBePrevented") == JsonPrimitive(true))
                    "Native replacement effects can change the actual damage."
                else "Native prevention and replacement can change the actual damage."
            PlayerEventKind.LOSE_LIFE -> "Native life-loss restrictions and replacement can change the actual loss."
        }
        val requirements = listOf("Recipient: ${effect.binding.description}.",
            "Quantity checkpoint: ${effect.checkpoint.lowercase().replace('_', ' ')}.", restriction) +
            listOfNotNull(effect.damageSource?.let { "Damage source: ${it.description}." })
        return PathwayExplanation(
            operation,
            (result.prerequisites + costDescriptions(action?.native.obj()?.get("cost").obj()) + requirements).distinct(),
            result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.reason },
            when (effect.kind) {
                PlayerEventKind.DRAW -> "Card draw"
                PlayerEventKind.GAIN_LIFE -> "Life gain"
                PlayerEventKind.DAMAGE -> "Noncombat damage"
                PlayerEventKind.LOSE_LIFE -> "Explicit life loss"
            }
        )
    }
    result.manaProduction?.let { mana ->
        val actionText = when (result.circumstances?.actionKind) {
            "ACTIVATED" -> "Activated ability"
            "TRIGGERED", "STATE_TRIGGERED" -> "Triggered ability"
            "SPELL" -> "Resolving spell"
            else -> "Native action"
        }
        val choice = when (mana.choice) {
            ManaChoice.FIXED -> "Output type: ${mana.colorDescription}."
            ManaChoice.ONE_COLOR -> "Choose one color for the whole output: ${mana.colorDescription}."
            ManaChoice.DISTRIBUTED -> "Distribute the total among ${mana.colorDescription}."
            ManaChoice.DISTINCT_COLORS -> "Each unit must use a different color among ${mana.colorDescription}."
            ManaChoice.UNRESOLVED -> "Output colors: ${mana.colorDescription}."
        }
        val recipient = when (mana.receiver) {
            "YOU" -> "your mana pool"
            "OPPONENT", "OPPONENTS" -> "an opposing mana pool"
            else -> "the native recipient’s mana pool"
        }
        return PathwayExplanation(
            "$actionText · Add ${mana.amountDescription} mana to $recipient",
            (result.prerequisites + costDescriptions(action?.native.obj()?.get("cost").obj()) + listOf(choice,
                "Legal timing, targets and costs apply before this gross output can be produced.") +
                listOfNotNull(mana.restriction, "The recipient chooses the color.".takeIf { mana.chooser == "RECIPIENT" },
                    "Mana expiry: ${mana.expiry?.lowercase()?.replace('_', ' ')}.".takeIf { mana.expiry != null && mana.expiry != "END_OF_TURN" }) +
                mana.spendingRiders).distinct(),
            result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.reason }, "Mana production"
        )
    }
    val configuredCounter = configuration as? FocusedConfiguration.Counters
    val characteristic = configuration as? FocusedConfiguration.Characteristics
    val death = result.deathContribution
    val deathSubject = death?.token?.subjectLabel ?: "nontoken creature you control"
    val recipientType = if (configuredCounter?.recipient == PlacementRecipient.ARTIFACT) "an artifact" else "a creature"
    result.creatureState?.let { state ->
        val characteristic = state.characteristic.name.lowercase()
        val witness = state.witness
        val summary = when (state.route) {
            CreatureStateRoute.TOKEN -> if (witness != null)
                "The token template has base $characteristic ${witness.startingValue}." else "The token's base $characteristic remains unresolved."
            CreatureStateRoute.GRAVEYARD_ARRIVAL -> if (witness != null)
                "Can bring a creature with printed $characteristic ${witness.startingValue} onto your battlefield."
                else "The move needs a qualifying creature card."
            CreatureStateRoute.STAT_INCREASE, CreatureStateRoute.COUNTER_PLACEMENT -> if (witness != null)
                "Can raise the same creature's $characteristic from ${witness.startingValue} to ${witness.startingValue.toLong() + (witness.assumedIncrease ?: 0)}."
                else "This modification needs a supported starting value and increase to establish the threshold."
            CreatureStateRoute.EXISTING_CREATURE -> "Requires a creature you control with $characteristic ${state.requiredMinimum} or greater."
            CreatureStateRoute.ENTERING_CREATURE -> "Requires the entering creature you control to have $characteristic ${state.requiredMinimum} or greater."
        }
        val timing = when (state.checkpoint) {
            "BATTLEFIELD_ENTRY" -> "Check the resulting creature at battlefield entry."
            "RESOLUTION_INSTRUCTION" -> "Check the recipient and amount as the instruction resolves."
            "WHEN_STATIC_BONUS_STARTS_APPLYING" -> "The creature crosses the threshold when the ongoing bonus starts applying."
            "ACTIVATION" -> "The requirement is checked when activating the ability."
            "TRIGGER_DETECTION" -> "The requirement is checked when the ability would trigger."
            "TRIGGER_AND_RESOLUTION" -> "The requirement is checked when the ability would trigger and again at resolution."
            else -> "Use the native checkpoint in the action evidence."
        }
        val example = witness?.let {
            when (state.route) {
                CreatureStateRoute.STAT_INCREASE, CreatureStateRoute.COUNTER_PLACEMENT ->
                    "Example · ${it.example} starts at its printed $characteristic. The same legal creature receives +${it.assumedIncrease}."
                CreatureStateRoute.GRAVEYARD_ARRIVAL -> "Example · ${it.example} enters with its printed characteristic."
                else -> null
            }
        }
        val group = action?.groupOperationRecipients?.singleOrNull { it.operationPath == result.abilityPath }
            .takeIf { state.route == CreatureStateRoute.COUNTER_PLACEMENT }
        return PathwayExplanation(summary, listOf(timing) + listOfNotNull(example, group?.counterPopulation()) + result.prerequisites +
            listOf("Native scope · ${result.affectedScope}."),
            result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.reason },
            mechanic(result), if (state.mode == CharacteristicStateMode.DEPENDS)
                "The minimum is a prerequisite for this mechanic." else
                "The printed example assumes native conditions hold and no other effect changes the relevant characteristic.")
    }
    result.keywordOperation?.let { operation ->
        val grant = operation.change == KeywordChange.GRANT
        val capability = (operation.capability ?: operation.nativeKeyword).lowercase()
        val verb = if (grant) "Can grant" else "Can remove"
        val relation = if (grant) "to" else "from"
        val ongoing = operation.applicationCheckpoint == KeywordCheckpoint.STATIC_WHILE_ACTIVE
        val timing = when {
            ongoing -> "while the static ability is active"
            operation.expiry == KeywordExpiry.TURN_CLEANUP -> "until end of turn"
            else -> "for the native duration"
        }
        val subject = when (operation.recipient) {
            KeywordRecipient.ANNOUNCED_TARGET -> "a chosen creature that meets the recipient restrictions"
            KeywordRecipient.BATTLEFIELD_GROUP -> "each qualifying creature"
            else -> result.affectedScope
        }
        val requirements = result.prerequisites + listOfNotNull(
            "Eligible recipients · ${result.affectedScope}.".takeIf {
                operation.recipient in setOf(KeywordRecipient.ANNOUNCED_TARGET, KeywordRecipient.BATTLEFIELD_GROUP)
            },
            "The recipient needs to have $capability for removing it to change its abilities.".takeUnless { grant })
        return PathwayExplanation("$verb $capability $relation $subject $timing.", requirements,
            result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.reason }, mechanic(result),
            if (ongoing) "A continuous change for qualifying creatures." else "The change is applied as the instruction resolves.")
    }
    result.statModification?.let { stat ->
        fun signed(amount: StatDirection): String? {
            val fixed = amount.bounds.lower?.takeIf { it == amount.bounds.upper } ?: return null
            return if (fixed >= 0) "+$fixed" else "$fixed"
        }
        val fixedPower = signed(stat.power)
        val fixedToughness = signed(stat.toughness)
        val change = if (fixedPower != null && fixedToughness != null) "$fixedPower/$fixedToughness"
            else "a variable power or toughness adjustment"
        val recipient = when (stat.recipient) {
            StatRecipient.SOURCE -> "The source"
            StatRecipient.ANNOUNCED_TARGET -> "A qualifying chosen creature"
            StatRecipient.ATTACHED_HOST -> "The qualifying attached creature"
            StatRecipient.BATTLEFIELD_GROUP -> "Each qualifying permanent"
            StatRecipient.UNRESOLVED -> "The native recipient"
        }
        val timing = when (stat.duration) {
            StatDuration.TURN_CLEANUP -> "until end of turn"
            StatDuration.ONGOING -> "while the static ability remains active"
            StatDuration.OTHER -> "for the duration specified by the ability"
        }
        val prerequisites = result.prerequisites + action?.prerequisites.orEmpty() + listOfNotNull(
            "Eligible recipients must match “${result.affectedScope}”.".takeUnless { stat.recipient == StatRecipient.SOURCE },
            "The source is excluded.".takeIf { stat.excludesSource },
            "The population used to calculate this amount must be nonempty for the requested change.".takeIf {
                (if (characteristic?.characteristic == Characteristic.TOUGHNESS) stat.toughness else stat.power).requiresNonemptyPopulation
            })
        return PathwayExplanation("$recipient can receive $change $timing.", prerequisites.distinct(),
            result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.reason }, mechanic(result), change)
    }
    result.counterPlacement?.let { fact ->
        val summary = if (fact.timing == PlacementTiming.ENTRY)
            "This placement happens as the permanent enters the battlefield. ${fact.action.description}."
        else "${fact.action.description.replace("context target 0", "the chosen target")}."
        val choices = fact.targets.map { "Native target selection: ${it.description}." }
        val group = action?.groupOperationRecipients?.singleOrNull { it.operationPath == result.abilityPath }
        val groupSummary = group?.let { "Can place ${fact.amount.description} ${fact.type.printed} counter on each qualifying permanent." }
        val groupRequirements = group?.let { listOf(it.counterPopulation()) + costDescriptions(action.native.obj()?.get("cost").obj()) }.orEmpty()
        if (characteristic != null) return PathwayExplanation(
            groupSummary ?: summary,
            fact.action.prerequisites + choices + costDescriptions(action?.native.obj()?.get("cost").obj()) + listOf(
                "Eligible recipients must match “${fact.recipient.filter.description}”.",
                "A qualifying creature must receive the counters. Counters can remain on that object across turns. Replacement effects and cancellation can affect the stat change.") +
                listOfNotNull(group?.counterPopulation()),
            result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.reason },
            "Places ${fact.type.printed} counters", "Quantity per recipient: ${fact.amount.description}")
        return PathwayExplanation(groupSummary ?: summary, fact.action.prerequisites + choices + groupRequirements +
            "The qualifying recipient is $recipientType you control at the placement checkpoint.",
            result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.reason },
            configuredCounter?.let { "Places ${it.counter.native.printed} counters" } ?: mechanic(result),
            "Quantity per recipient: ${fact.amount.description}")
    }
    result.counterModifier?.let { fact ->
        val pattern = fact.pattern as? EventPattern.CounterPlacementEvent
        val filter = (pattern?.recipient as? Recipient.Object)?.filter
        val scope = if (pattern != null && filter != null && filter.cardPredicates == listOf(CardPredicate.IsCreature) &&
            filter.statePredicates.isEmpty() && filter.anyOf.isEmpty() &&
            filter.controllerPredicate == ControllerPredicate.ControlledByYou)
            "Applies when ${pattern.counterType?.printed ?: "any"} counters would be placed on a creature you control."
        else "Native applicability: ${fact.pattern.description}."
        val change = when (val transform = fact.transformation) {
            null -> "The native change is retained for inspection."
            is CounterTransformation.Multiplicative -> "It multiplies the number placed by ${transform.factor}."
            is CounterTransformation.Additive -> when {
                transform.delta > 0 -> "It adds ${transform.delta} to the number placed."
                transform.delta < 0 -> "It subtracts ${-transform.delta.toLong()} from the number placed, to a minimum of zero."
                else -> "Its signed change is zero."
            }
        }
        return PathwayExplanation("This replacement changes an impending placement. $change",
            fact.action.prerequisites + listOf(scope,
                "Active source zones: ${fact.activeZones.joinToString { it.displayName }}.",
                when { fact.placedByYou -> "The modifier's controller must place the counters."; fact.placedByOpponent -> "An opponent of the modifier's controller must place the counters."; else -> "Any player can place the counters." }) +
                listOfNotNull("Only placements from effects qualify. Placement costs and turn-based placements are excluded.".takeIf { fact.effectsOnly }),
            result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.reason },
            configuredCounter?.let { "Modifies ${it.counter.native.printed} counter placement" } ?: mechanic(result),
            if (characteristic == null) "Another operation must initiate the placement."
            else "A separate qualifying placement must occur. The resulting counters can remain on that object across turns.")
    }
    result.conditionalCost?.let { cost ->
        val timing = if (cost.checkpoint == PaymentCheckpoint.CASTING) "casting" else "activation"
        val requirement = cost.isolatedManaWhenTrue?.let { if (it.symbols.isEmpty()) "{0}" else it.toString() }
        return PathwayExplanation(
            "The turn's creature-death history changes the mana requirement at $timing.",
            result.prerequisites + "A creature must already have died this turn.",
            if (requirement == null) listOf("The resulting mana requirement is unresolved.") else emptyList(),
            mechanic(result),
            requirement?.let { "Printed mana: ${cost.baseMana}. With this reduction alone: $it." }.orEmpty()
        )
    }
    result.stateDependency?.let { return stateDependencyExplanation(result,it) }
    result.selfReturn?.let { return selfReturnExplanation(result,it) }
    result.eventOutcome?.let { return eventOutcomeExplanation(result,it) }
    if (result.operation == "UNRESOLVED_OUTCOME")
        return PathwayExplanation("A native trigger was found. Its resulting operation remains unresolved.",
            result.prerequisites, result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { it.reason },
            mechanic(result), if (result.verdict == Verdict.NO_MATCH) "This event does not satisfy the trigger." else "Needs investigation")
    result.stateEntry?.let { return stateEntryExplanation(result, action, it) }
    val native = result.nativeOperation.obj()
    val filter = native?.get("filter").obj()
    val affected = filterDescription(filter)
    val isSacrifice = result.operation == "SACRIFICE"
    val sacrificeSelf = native.text("type") == "SacrificeSelf"
    val excludesSource = native?.get("excludeSelf")?.jsonPrimitive?.booleanOrNull == true ||
        native?.get("excludeSource")?.jsonPrimitive?.booleanOrNull == true ||
        result.circumstances?.objectRestrictions?.contains("EXCLUDES_SOURCE") == true
    val relationship = when {
        result.branch == Contribution.DEATH_ENHANCED_REMOVAL -> "This ability can benefit when a creature dies. Inspect the ability to see which death and effect are connected."
        isSacrifice -> "This ability ${if (result.costOrEffect.endsWith("COST")) "sacrifices ${if (sacrificeSelf) "this source" else affected} as a cost" else "instructs a player to sacrifice ${if (sacrificeSelf) "this source" else affected}"}. ${if (excludesSource) "The source itself cannot be sacrificed for this instruction. " else ""}A sacrificed $deathSubject can contribute to your creature-dies objective if it reaches the graveyard."
        result.branch == Contribution.REANIMATE_OWN_CREATURE -> "This ability moves a card from your graveyard onto your battlefield. This is being checked for returning an original creature card."
        result.branch == Contribution.CREATE_CREATURE_TOKEN -> "This ability creates tokens. This is being checked for creating at least one creature token under your control."
        result.branch == Contribution.CREATE_TOKEN -> "This ability creates tokens. The configured properties must hold for the same token entering under your control."
        result.operation == "DESTROY" -> "This ability destroys an affected permanent. This is being checked for causing a $deathSubject to die."
        result.operation == "DAMAGE_POTENTIALLY_LETHAL" -> "This ability deals damage. Damage could cause a creature to die only if it is lethal in the actual game."
        result.operation == "TOUGHNESS_REDUCTION" -> "This ability reduces toughness. A creature could die if its toughness becomes zero or less in the actual game."
        result.operation == "MOVE_TO_GRAVEYARD" -> "This ability moves an object to the graveyard. It contributes a creature death only if that object is a creature on the battlefield immediately beforehand."
        else -> "An operation was retained for this objective, but this explanation cannot describe its precise relationship. Inspect the evidence before drawing a conclusion."
    }
    val requirements = mutableListOf<String>()
    requirements += costDescriptions(action?.native.obj()?.get("cost").obj())
    if (isSacrifice) {
        requirements += if (sacrificeSelf) "The source must be available to sacrifice." else
            "The sacrifice must use: $affected${if (excludesSource) ", excluding this source" else ""}. Other filter restrictions remain in the evidence."
        if (result.branch == Contribution.DIRECT_DEATH_GENERATOR) requirements += if (death == null)
            "For your objective, the sacrificed object would have to be a nontoken creature you control. A token or an ordinary noncreature permanent does not meet it."
        else "The sacrifice must use a $deathSubject that satisfies this instruction's native restrictions."
        if (!excludesSource && native.text("type") in setOf("Sacrifice", "AtomSacrifice"))
            requirements += "The represented sacrifice does not exclude this source; if it satisfies all restrictions, it can be chosen."
        if (result.circumstances?.mandatory == Verdict.MATCH) requirements += "This is a required sacrifice when the represented effect resolves, rather than a repeatable sacrifice cost."
    }
    val timing = result.circumstances?.timingAndConditions.orEmpty()
    if (action?.native.obj()?.get("trigger").obj().text("type") == "ZoneChangeEvent" &&
        action?.native.obj()?.get("trigger").obj().text("to") == "Battlefield" && timing.any { "binding=SELF;" in it })
        requirements += "The ability triggers when this source enters the battlefield."
    requirements += "All timing, targets, choices and resources for this particular ability must be legal. Exact restrictions are retained in the ability evidence."
    if (result.branch == Contribution.DIRECT_DEATH_GENERATOR || result.branch == Contribution.DEATH_ENHANCED_REMOVAL)
        requirements += "The creature must reach the graveyard to die. Replacement effects or other game-state rules can change the outcome."
    if (result.branch == Contribution.REANIMATE_OWN_CREATURE)
        requirements += "The original object must be a creature card in your graveyard and the represented movement must put it onto your battlefield."
    if (result.branch == Contribution.CREATE_CREATURE_TOKEN)
        requirements += "The created objects must include at least one creature token under your control when the ability resolves."
    if (configuration is FocusedConfiguration.Tokens && configuration.key != FocusedObjective.TOKENS.id) {
        requirements += result.prerequisites
        requirements += result.decisions.filter { it.stage == "created-token-type" || it.stage == "created-token-subtype" }.map { it.reason }
    }
    val unknowns = mutableListOf<String>()
    if (result.verdict == Verdict.UNKNOWN) {
        unknowns += "The application has not established that this ability meets the objective."
        if (isSacrifice && (filter?.get("cardPredicates") as? JsonArray).orEmpty().any { it.obj().text("type") == "IsLand" })
            unknowns += "An ordinary land is not a creature. The sacrificed land must also be a nontoken creature you control, inherently or through a type-changing effect. Discovery has not resolved that overlap."
        unknowns += result.decisions.filter { it.verdict == Verdict.UNKNOWN }.map { decision ->
            when (decision.stage) {
                "potential-creature-death" -> "Whether the affected object can be a creature under the recorded restrictions remains unresolved."
                "controller-YOU" -> "Whether the affected object can be under your control remains unresolved."
                "token-NONTOKEN" -> "Whether the affected object can be nontoken remains unresolved."
                else -> "An additional requirement could not be established. Its exact decision is retained in the ability evidence."
            }
        }.distinct()
    }
    if (result.localSupport == SupportStatus.PARTIALLY_SUPPORTED || result.interpretation.startsWith("PARTIAL"))
        unknowns += "Only part of this ability has been understood. Other instructions may matter; inspect what the application could not read."
    unknowns += "This finding is not a played-out game, a full card verification, or a judgment that the card belongs in your deck."
    val outcome = when (result.verdict) {
        Verdict.MATCH -> "Can contribute if these conditions hold"
        Verdict.UNKNOWN -> "Needs investigation"
        Verdict.NO_MATCH -> listOfNotNull(
            "This ability was excluded by this objective's selection rules. This does not mean the card cannot contribute in a game."
                .takeIf { result.decisions.any { it.verdict == Verdict.NO_MATCH && it.basis == "POLICY" } },
            "The affected objects or other recorded requirements do not satisfy this objective for this ability."
                .takeIf { result.decisions.any { it.verdict == Verdict.NO_MATCH && it.basis != "POLICY" } }
        ).joinToString(" ").ifBlank { "This ability did not meet the objective." } + " Other abilities on this card may differ."
    }
    return PathwayExplanation(relationship, requirements.distinct(), unknowns, mechanic(result), outcome)
}

private fun GroupOperationRecipient.counterPopulation() =
    "Determine the group at the start of battlefield iteration: $population." +
        if (excludesSource) " The group excludes the source." else ""
