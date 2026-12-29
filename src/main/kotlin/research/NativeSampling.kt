package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.identity.PlayerComponent
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import kotlin.math.ln
import kotlin.random.Random

/** Counts describe this proposal space. Only ActionProcessor can accept a submission. */
internal data class Proposal(val action: GameAction?, val logChoices: Double = 0.0)

internal object NativeSampling {
    fun action(state: GameState, offer: LegalAction, random: Random, expanded: Boolean = false,
        graveyardTargets: Boolean = false, countedEscape: Boolean = false, nativeManaColor: Boolean = false,
        countedSelfZonePayment: Boolean = false, nativeActionCompletion: Boolean = false): Proposal {
        val template = offer.action
        if (offer.hasXCost || offer.hasConvoke || offer.hasDelve || offer.hasTapForGeneric ||
            offer.hasHarmonize || offer.tapForPower || offer.requiresForage ||
            offer.requiresDamageDistribution || offer.modalEnumeration != null ||
            offer.maxAdditionalManaForCounters != null
        ) return Proposal(null)
        return when (template) {
            is PassPriority, is PlayLand -> Proposal(template)
            is CycleCard -> Proposal(template.takeIf { expanded })
            // The offer already names the variant, grant and payment strategy. Native execution
            // asks for any further cost choices and creates the actual search prompt on resolution.
            is TypecycleCard -> Proposal(template.takeIf { nativeActionCompletion })
            is CastSpell, is ActivateAbility -> {
                if (offer.targetRequirements != null) return Proposal(null)
                val commander = state.format.usesCommanders
                val colors = if (offer.requiresManaColorChoice) {
                    if (!commander || template !is ActivateAbility) return Proposal(null)
                    when (val listed = offer.availableManaColors) {
                        // Argentum leaves unrestricted colors unlisted. Let the chosen activation
                        // request its own native color decision after payment.
                        null -> if (nativeManaColor && offer.isManaAbility) emptyList() else return Proposal(null)
                        else -> listed.takeIf { it.isNotEmpty() } ?: return Proposal(null)
                    }
                } else emptyList()
                val cost = offer.additionalCostInfo
                val escape = template is CastSpell && countedEscape &&
                    template.alternativeCostType == AlternativeCostType.ESCAPE && template.escapeAbility?.additionalCost != null
                val selfZone = template is CastSpell && countedSelfZonePayment &&
                    template.alternativeCostType == AlternativeCostType.SELF_ZONE &&
                    state.logicalZone(template.cardId)?.zoneType == Zone.GRAVEYARD && cost?.costType == "ExileFromGraveyard"
                val exileCandidates = if (template is CastSpell && (escape || selfZone)) {
                    if (cost == null || cost.costType != "ExileFromGraveyard" || cost.alsoRequired.isNotEmpty() ||
                        cost.exileMinCount <= 0 || cost.exileMinCount != cost.exileMaxCount ||
                        cost.exileMinTotalWeight != 0 || cost.exileCardTypes.isNotEmpty() ||
                        cost.exileWeightPerTarget.isNotEmpty()
                    ) return Proposal(null)
                    cost.validExileTargets.filter { it != template.cardId }.distinct().takeIf {
                        it.size >= cost.exileMinCount && it.all { id -> state.logicalZone(id)?.zoneType == Zone.GRAVEYARD }
                    } ?: return Proposal(null)
                } else emptyList()
                val explicitSacrifice = commander || (expanded && template is ActivateAbility)
                val sacrifices = if (explicitSacrifice && cost?.costType == "SacrificePermanent") {
                    if (cost.sacrificeCount != 1 || cost.alsoRequired.isNotEmpty() || cost.countIsX ||
                        cost.sacrificeMinPowerIsX || cost.costAfterSacrifice.isNotEmpty()) return Proposal(null)
                    cost.validSacrificeTargets.takeIf { it.isNotEmpty() } ?: return Proposal(null)
                } else emptyList()
                val choices = targets(state, offer, graveyardTargets) ?: return Proposal(null)
                val target = choices.pick(random)
                val payer = sacrifices.takeIf { it.isNotEmpty() }?.pick(random)
                val color = colors.takeIf { it.isNotEmpty() }?.pick(random)
                val exileCount = if (exileCandidates.isEmpty()) 0 else checkNotNull(cost).exileMinCount
                val exiled = if (exileCandidates.size == exileCount) exileCandidates
                    else exileCandidates.shuffled(random).take(exileCount)
                val action = when (template) {
                    is CastSpell -> template.copy(targets = target, additionalCostPayment = when {
                        payer != null -> (template.additionalCostPayment ?: AdditionalCostPayment()).copy(sacrificedPermanents = listOf(payer))
                        exiled.isNotEmpty() -> (template.additionalCostPayment ?: AdditionalCostPayment()).copy(exiledCards = exiled)
                        else -> template.additionalCostPayment
                    })
                    is ActivateAbility -> template.copy(targets = target, manaColorChoice = color ?: template.manaColorChoice,
                        costPayment = payer?.let {
                            (template.costPayment ?: AdditionalCostPayment()).copy(sacrificedPermanents = listOf(it))
                        } ?: template.costPayment)
                    else -> error("Expected a cast or activation")
                }
                Proposal(action, ln(choices.size.toDouble()) + ln(sacrifices.size.coerceAtLeast(1).toDouble()) +
                    ln(colors.size.coerceAtLeast(1).toDouble()) + (1..exileCount).sumOf {
                        ln((exileCandidates.size - exileCount + it).toDouble() / it)
                    })
            }
            is DeclareAttackers -> {
                if (!offer.loneAttackers.isNullOrEmpty()) return Proposal(null)
                val attackers = linkedMapOf<EntityId, EntityId>()
                var logChoices = 0.0
                for (attacker in offer.validAttackers.orEmpty()) {
                    val defenders = offer.attackTargetsFor(attacker)
                    val choices = if (attacker in offer.mandatoryAttackers.orEmpty()) defenders else defenders + listOf(null)
                    if (choices.isEmpty()) return Proposal(null)
                    choices.pick(random)?.let { attackers[attacker] = it }
                    logChoices += ln(choices.size.toDouble())
                }
                Proposal(template.copy(attackers = attackers), logChoices)
            }
            is DeclareBlockers -> {
                if (offer.blockerMaxBlockCounts != null || offer.proposedBlockerAssignments != null)
                    return Proposal(null)
                val blockers = linkedMapOf<EntityId, List<EntityId>>()
                val choices = offer.blockableAttackers.orEmpty() + listOf(null)
                var logChoices = 0.0
                for (blocker in offer.validBlockers.orEmpty()) {
                    val required = offer.mandatoryBlockerAssignments?.get(blocker)
                    if (required != null) blockers[blocker] = required
                    else {
                        choices.pick(random)?.let { blockers[blocker] = listOf(it) }
                        logChoices += ln(choices.size.toDouble())
                    }
                }
                Proposal(template.copy(blockers = blockers), logChoices)
            }
            else -> Proposal(null)
        }
    }

    // Use only enumerated zero/one targets with a supported native target representation.
    fun targets(state: GameState, offer: LegalAction, graveyardTargets: Boolean = false): List<List<ChosenTarget>>? {
        if (!offer.requiresTargets) return listOf(when (val action = offer.action) {
            is CastSpell -> action.targets
            is ActivateAbility -> action.targets
            else -> emptyList()
        })
        if (offer.targetCount != 1 || offer.minTargets !in 0..1) return null
        val options = offer.validTargets.orEmpty().map { id ->
            val zone = state.logicalZone(id)
            listOf(when {
                state.getEntity(id)?.get<PlayerComponent>() != null -> ChosenTarget.Player(id)
                zone?.zoneType == Zone.BATTLEFIELD -> ChosenTarget.Permanent(id)
                graveyardTargets && zone?.zoneType == Zone.GRAVEYARD -> ChosenTarget.Card(id, zone.ownerId, zone.zoneType)
                else -> return null
            })
        }
        return (if (offer.minTargets == 0) options + listOf(emptyList()) else options).takeIf { it.isNotEmpty() }
    }

    fun decision(decision: PendingDecision, random: Random, expanded: Boolean = false, libraryReorderLimit: Int = 12,
        optionDecisions: Boolean = false, nativeManaColor: Boolean = false, nativeManaPayment: Boolean = false,
        twoTargetPrompts: Boolean = false, nativeActionCompletion: Boolean = false): Proposal {
        fun <T> choose(options: List<T>, response: (T) -> DecisionResponse): Proposal =
            if (options.isEmpty()) Proposal(null) else Proposal(
                SubmitDecision(decision.playerId, response(options.pick(random))), ln(options.size.toDouble())
            )
        return when (decision) {
            is SelectManaSourcesDecision -> {
                if (!nativeManaPayment) return Proposal(null)
                val options = listOfNotNull(
                    ManaSourcesSelectedResponse(decision.id, autoPay = true).takeIf { decision.autoPayable },
                    ManaSourcesSelectedResponse(decision.id, declined = true).takeIf { decision.canDecline }
                )
                choose(options) { it }
            }
            is ChooseOptionDecision -> {
                if (!optionDecisions) return Proposal(null)
                val options = decision.options.indices.map { OptionChosenResponse(decision.id, it) } +
                    listOfNotNull(CancelDecisionResponse(decision.id).takeIf { decision.canCancel })
                choose(options) { it }
            }
            is ChooseColorDecision -> {
                if (!nativeManaColor || decision.minColors != 1 || decision.maxColors != 1) return Proposal(null)
                choose(decision.availableColors.sortedBy { it.ordinal }) { ColorChosenResponse(decision.id, it) }
            }
            is ReorderLibraryDecision -> if (expanded)
                sampleOrder(decision, decision.cards, libraryReorderLimit, random) { OrderedResponse(decision.id, it) }
            else Proposal(null)
            is OrderObjectsDecision -> if (nativeActionCompletion)
                sampleOrder(decision, decision.objects, 100, random) { OrderedResponse(decision.id, it) }
            else Proposal(null)
            is OrderTriggersDecision -> if (nativeActionCompletion)
                sampleOrder(decision, decision.triggers.indices.toList(), 100, random) { TriggerOrderResponse(decision.id, it) }
            else Proposal(null)
            is SearchLibraryDecision, is SelectCardsDecision -> {
                if (expanded && decision is SelectCardsDecision && !decision.isPlainSelection()) return Proposal(null)
                val selections = cardSelections(decision)
                if (selections == null) return if (expanded) sampleCardSelection(decision, random) else Proposal(null)
                choose(selections) { CardsSelectedResponse(decision.id, it) }
            }
            is YesNoDecision -> choose(listOf(false, true)) { YesNoResponse(decision.id, it) }
            is ChooseTargetsDecision -> choose(targetResponses(decision, twoTargetPrompts)) { it }
            else -> Proposal(null)
        }
    }

    /** Reply with a seeded permutation of the prompt's own options, without inspecting game state. */
    private fun <T> sampleOrder(decision: PendingDecision, items: List<T>, limit: Int, random: Random,
        response: (List<T>) -> DecisionResponse): Proposal {
        if (items.size > limit || items.distinct().size != items.size) return Proposal(null)
        val order = if (items.size < 2) items else items.shuffled(random)
        return Proposal(SubmitDecision(decision.playerId, response(order)), (2..items.size).sumOf { ln(it.toDouble()) })
    }

    fun targetResponses(decision: ChooseTargetsDecision, twoTargetPrompts: Boolean = false): List<TargetsResponse> {
        val requirement = decision.targetRequirements.singleOrNull() ?: return emptyList()
        if (twoTargetPrompts && requirement.maxTargets == 2) {
            if (requirement.minTargets !in 0..2 || requirement.totalCap != null || requirement.distinctCategories != null ||
                requirement.sameOwner || requirement.sameNumericProperty != null || requirement.selectionGroups != null ||
                requirement.exclusiveGroups != null || requirement.differentNames || requirement.differentControllers ||
                requirement.legalTargetsByPrefix != null) return emptyList()
            val eligible = decision.legalTargets[requirement.index].orEmpty().distinct()
            if (eligible.size > 64) return emptyList()
            return buildList {
                if (requirement.minTargets == 0) add(emptyList())
                if (requirement.minTargets <= 1) eligible.forEach { add(listOf(it)) }
                for (i in eligible.indices) for (j in i + 1 until eligible.size) add(listOf(eligible[i], eligible[j]))
            }.map { TargetsResponse(decision.id, mapOf(requirement.index to it)) }
        }
        if (requirement.maxTargets != 1 || requirement.minTargets !in 0..1 ||
            requirement.totalCap != null || requirement.distinctCategories != null
        ) return emptyList()
        val targets = decision.legalTargets[requirement.index].orEmpty().map(::listOf)
        val selections = if (requirement.minTargets == 0) targets + listOf(emptyList()) else targets
        return selections.map { TargetsResponse(decision.id, mapOf(requirement.index to it)) }
    }

    private fun SelectCardsDecision.supportsSimpleSelections(): Boolean =
        !ordered && selectionLimits == null && conditionalMinimums.isEmpty() &&
            maxTotalManaValue == null && minTotalManaValue == null && maxTotalPower == null &&
            minTotalPower == null && minDistinctCardTypes == null && selectionGroups == null

    private fun SelectCardsDecision.isPlainSelection(): Boolean =
        supportsSimpleSelections() && !onePerCardType && !onePerColor && !onePerCardName &&
            !onePerBasicLandType && !onePerPower && !onePerManaValue

    private fun sampleCardSelection(decision: PendingDecision, random: Random): Proposal {
        val (options, minimum, maximum) = when (decision) {
            is SearchLibraryDecision -> Triple(decision.options, decision.minSelections, decision.maxSelections)
            is SelectCardsDecision -> Triple(decision.options, decision.minSelections, decision.maxSelections)
            else -> return Proposal(null)
        }
        val cap = minOf(options.size, maximum)
        if (options.size > 128 || options.distinct().size != options.size || minimum !in 0..cap) return Proposal(null)
        val count = if (minimum == cap) minimum else random.nextInt(minimum, cap + 1)
        val picks = when (count) {
            0 -> emptyList()
            options.size -> options
            else -> options.shuffled(random).take(count)
        }
        // Log the supported subset space without materializing it.
        var binomial = 1.0
        var combinations = if (minimum == 0) 1.0 else 0.0
        for (size in 1..cap) {
            binomial *= (options.size - size + 1).toDouble() / size
            if (size >= minimum) combinations += binomial
        }
        return Proposal(SubmitDecision(decision.playerId, CardsSelectedResponse(decision.id, picks)), ln(combinations))
    }

    fun cardSelections(decision: PendingDecision): List<List<EntityId>>? {
        val (options, min, max) = when (decision) {
            is SearchLibraryDecision -> Triple(decision.options, decision.minSelections, decision.maxSelections)
            is SelectCardsDecision -> {
                if (!decision.supportsSimpleSelections()) return null
                Triple(decision.options, decision.minSelections, decision.maxSelections)
            }
            else -> return null
        }
        if (min < 0 || max < min || max > 1) return null
        return buildList {
            if (min == 0) add(emptyList())
            if (max == 1) options.forEach { add(listOf(it)) }
        }
    }
}

internal fun <T> List<T>.pick(random: Random): T = if (size == 1) single() else this[random.nextInt(size)]

internal fun plainCasts(state: GameState, offers: List<LegalAction>, zones: Set<Zone> = setOf(Zone.HAND)): List<CastSpell> =
    offers.flatMap { offer ->
        val cast = offer.action as? CastSpell ?: return@flatMap emptyList()
        if (state.logicalZone(cast.cardId)?.zoneType !in zones || offer.additionalCostInfo != null ||
            offer.targetRequirements != null || offer.hasXCost || offer.modalEnumeration != null ||
            offer.hasConvoke || offer.hasDelve || offer.hasTapForGeneric || offer.hasHarmonize ||
            offer.tapForPower || offer.requiresForage || offer.requiresDamageDistribution || offer.maxAdditionalManaForCounters != null
        ) return@flatMap emptyList()
        NativeSampling.targets(state, offer).orEmpty().map { cast.copy(targets = it) }
    }.distinct()
