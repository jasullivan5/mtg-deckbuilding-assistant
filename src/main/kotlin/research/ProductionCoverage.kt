package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.handlers.DynamicAmountEvaluator
import com.wingedsheep.engine.handlers.EffectContext
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.battlefield.SummoningSicknessComponent
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.identity.TokenComponent
import com.wingedsheep.engine.state.components.stack.ActivatedAbilityOnStackComponent
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.TriggerBinding
import com.wingedsheep.sdk.scripting.effects.CreateTokenEffect
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.values.Aggregation
import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.discovery.Verdict
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

internal data class ProductionChoice(val family: String, val choices: List<CoverageChoice>, val timingContext: String? = null) {
    fun signature() = (choices.map { it.source } + listOfNotNull(timingContext)).joinToString("|")
}

/** Model B admits actions. Native offers, available completions and execution bound the experiment. */
internal class ProductionCoverage(definitions: List<CardDefinition>, findings: List<ScopedFinding>,
    val amounts: DynamicAmountEvaluator, val complements: Set<String>? = null, private val payoffs: Set<String>? = null, private val focusCards: Set<String> = emptySet()) {
    private val matches = findings.filter { it.verdict == Verdict.MATCH }
    val producerCards = matches.map { it.card }.toSet()
    private val abilities = definitions.flatMap { card ->
        card.script.activatedAbilities.mapIndexedNotNull { index, ability ->
            val action = "${card.name}|front|script.activatedAbilities[$index]"
            (card.name to ability.id).takeIf { matches.any { it.action == action } }
        }
    }.toSet()
    private val attackProducers = if (payoffs == null) emptySet() else definitions.filter { card ->
        card.script.triggeredAbilities.withIndex().any { (index, ability) ->
            ability.binding == TriggerBinding.SELF && ability.trigger is EventPattern.AttackEvent &&
                matches.any { it.action == "${card.name}|front|script.triggeredAbilities[$index]" }
        }
    }.map { it.name }.toSet()
    val trackDependency get() = payoffs != null

    fun produces(state: GameState, activation: ActivateAbility) =
        (state.cardName(activation.sourceId) to activation.abilityId) in abilities

    fun isFocus(name: String) = name in focusCards

    fun isComplement(name: String) = name in complements.orEmpty()

    fun choices(state: GameState, offers: List<LegalAction>, focal: EntityId): List<ProductionChoice> = buildList {
        fun castChoice(cast: CastSpell) = CoverageChoice(state.cardName(cast.cardId), cast)
        val casts = plainCasts(state, offers, setOf(Zone.HAND, Zone.COMMAND)).filterNot { it.castFaceDown }
        val pass = CoverageChoice("pass", PassPriority(focal))
        fun damagePermanent(cast: CastSpell) = state.cardName(cast.cardId) in payoffs.orEmpty() &&
            state.getEntity(cast.cardId)?.get<CardComponent>()?.typeLine?.cardTypes?.any { it.isPermanent } == true
        for (cast in casts.distinctBy { it.cardId }) {
            val zone = state.logicalZone(cast.cardId)?.zoneType
            val family = when {
                isFocus(state.cardName(cast.cardId)) -> "FOCAL_CAST"
                zone == Zone.COMMAND -> "ESTABLISH_COMMAND"
                isComplement(state.cardName(cast.cardId)) -> "COMPLEMENT_CAST"
                state.cardName(cast.cardId) in producerCards -> "PRODUCER_CAST"
                damagePermanent(cast) -> "PAYOFF_CAST"
                else -> continue
            }
            val others = casts.filter { it.cardId != cast.cardId }
            val complementary = if (trackDependency && family == "ESTABLISH_COMMAND") others.firstOrNull {
                state.cardName(it.cardId) in producerCards || damagePermanent(it)
            } else null
            val choices = listOfNotNull(cast, others.firstOrNull(), complementary).distinct().map(::castChoice)
            add(ProductionChoice(family, choices + pass))
        }
        for (offer in offers) {
            val action = offer.action as? ActivateAbility ?: continue
            if (!produces(state, action) || !offer.affordable || offer.isManaAbility || offer.additionalCostInfo != null ||
                offer.hasXCost || offer.modalEnumeration != null || offer.requiresDamageDistribution ||
                state.logicalZone(action.sourceId)?.zoneType != Zone.BATTLEFIELD) continue
            val targets = NativeSampling.targets(state, offer)?.take(2).orEmpty()
            if (targets.isEmpty()) continue
            val alternatives = targets.map { CoverageChoice(state.cardName(action.sourceId), action.copy(targets = it)) }
            val context = complements?.let { "haste=${state.projectedState.hasKeyword(action.sourceId, Keyword.HASTE)};" +
                "sick=${state.getEntity(action.sourceId)?.has<SummoningSicknessComponent>() == true}" }
            add(ProductionChoice("PRODUCER_ACTIVATE", alternatives + listOfNotNull(casts.firstOrNull()?.let(::castChoice)) + pass, context))
        }
        for (offer in offers) {
            val attack = offer.action as? DeclareAttackers ?: continue
            // Mandatory attackers are fixed in both alternatives. Leave compound rules to ordinary play.
            if (!offer.loneAttackers.isNullOrEmpty()) continue
            val mandatory = offer.mandatoryAttackers.orEmpty()
            if (mandatory.any { offer.attackTargetsFor(it).size != 1 }) continue
            val required = mandatory.associateWith { offer.attackTargetsFor(it).single() }
            for (id in offer.validAttackers.orEmpty().filter {
                it !in mandatory && (isFocus(state.cardName(it)) || state.cardName(it) in attackProducers) && offer.attackTargetsFor(it).size == 1
            }.distinctBy(state::cardName)) {
                val family = if (isFocus(state.cardName(id))) "FOCAL_ATTACK" else "PRODUCER_ATTACK"
                add(ProductionChoice(family, listOf(
                    CoverageChoice(state.cardName(id), attack.copy(attackers = required + (id to offer.attackTargetsFor(id).single()))),
                    CoverageChoice("hold attacker", attack.copy(attackers = required)))))
            }
            val optionalToken = offer.validAttackers.orEmpty().firstOrNull {
                it !in mandatory && state.getEntity(it)?.has<TokenComponent>() == true && offer.attackTargetsFor(it).size == 1
            } ?: continue
            add(ProductionChoice("TOKEN_ATTACK", listOf(
                CoverageChoice("commit token", attack.copy(attackers = required + (optionalToken to offer.attackTargetsFor(optionalToken).single()))),
                CoverageChoice("retain token", attack.copy(attackers = required)))))
        }
    }
}

@Serializable
internal data class ProductionCommitment(val at: Int, val mode: String, val source: String,
    val sourceVisit: ObjectRef?, val stackId: EntityId?, val mana: Int, val tapped: Boolean,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val turn: Int? = null)

@Serializable
internal data class ProductionBatch(val evidence: Realization, val nativeCountBeforeResolution: Int?)

@Serializable
internal data class ProducedTokenUse(val at: Int, val birth: Int, val token: ObjectRef, val kind: String, val amount: Int,
    val evidence: Realization? = null, @EncodeDefault(EncodeDefault.Mode.NEVER) val turn: Int? = null)

@Serializable
internal data class CapabilityMoment(val kind: String, val card: String, val at: Int, val turn: Int, val visit: ObjectRef?,
    val haste: Boolean? = null, val sick: Boolean? = null, val complements: List<String> = emptyList())

@Serializable
internal data class ProductionTiming(val moments: List<CapabilityMoment>, val inherited: List<CapabilityMoment>,
    val retainedTokens: Int)

@Serializable
internal data class OpponentContribution(val at: Int, val turn: Int, val kind: String, val amount: Int,
    val source: String?, val tokenBirth: Int?, val evidence: AttributionEvidence, val token: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val tokenVisit: ObjectRef? = null)

@Serializable
internal data class DependencyReceipt(val hits: List<OpponentContribution>, val opponentLoss: DisruptionTime?)

@Serializable
internal data class ProductionReceipt(val offeredWindows: Map<String, Int>,
    val commitments: List<ProductionCommitment>, val batches: List<ProductionBatch>, val uses: List<ProducedTokenUse>,
    val establishedFromCommand: List<Int>, val unresolvedActivations: List<EntityId>, val opposingCombatDamage: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val inheritedBirths: Map<Int, Realization> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val timing: ProductionTiming? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val disruption: DisruptionReceipt? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val dependency: DependencyReceipt? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val inheritedBatches: List<Realization> = emptyList())

internal data class ProductionOrigin(val entries: List<TokenEntry>, val evidence: List<Realization>,
    val moments: List<CapabilityMoment> = emptyList(), val disruption: DisruptionReceipt? = null)

internal class ProductionObservation(private val focal: EntityId, private val scope: ProductionCoverage,
    private val origin: ProductionOrigin? = null, val disruption: CommanderDisruption? = null,
    private val commander: EntityId? = null) {
    private val offered = sortedMapOf<String, Int>()
    private val commitments = mutableListOf<ProductionCommitment>()
    private val batches = mutableListOf<ProductionBatch>()
    private val uses = mutableListOf<ProducedTokenUse>()
    private val births = mutableMapOf<ObjectRef, Int>()
    private val inherited = origin?.entries.orEmpty().associate { it.ref to it.submission }
    private val commandCasts = mutableSetOf<EntityId>()
    private val commandEntries = mutableListOf<Int>()
    private val openActivations = mutableSetOf<EntityId>()
    private val moments = linkedMapOf<CapabilityMoment, CapabilityMoment>()
    private val contributions = mutableListOf<OpponentContribution>()
    private var opponentLoss: DisruptionTime? = null
    private var combat = 0

    private fun mark(kind: String, card: String, at: Int, turn: Int, visit: ObjectRef?,
        haste: Boolean? = null, sick: Boolean? = null, complements: List<String> = emptyList()) {
        val moment = CapabilityMoment(kind, card, at, turn, visit, haste, sick, complements)
        val perTurn = kind == "READY"
        moments.putIfAbsent(moment.copy(at = 0, turn = if (perTurn) turn else 0), moment)
    }

    fun offers(at: Int, state: GameState, offers: List<LegalAction>): List<ProductionChoice> {
        val native = scope.choices(state, offers, focal)
        val base = disruption?.development(native) ?: native
        val response = disruption?.alternatives(state, offers, base)
        return (base + listOfNotNull(response)).also { choices ->
            choices.map { "${it.family}/${it.choices.first().source}" }.distinct().forEach { offered.count(it) }
            if (scope.complements != null) {
                val turn = state.turnNumber
                for (id in state.getHand(focal)) {
                    val name = state.cardName(id)
                    if (scope.isComplement(name) || scope.isFocus(name)) mark("HAND", name, at, turn, state.objectRef(id))
                }
                for ((family, alternatives) in choices) {
                    val primary = alternatives.first()
                    when (family) {
                        "ESTABLISH_COMMAND", "RECOVER_COMMAND", "COMPLEMENT_CAST", "FOCAL_CAST" -> {
                            val id = (primary.action as CastSpell).cardId
                            mark("OFFER", primary.source, at, turn, state.objectRef(id))
                        }
                        "FOCAL_ATTACK" -> {
                            val commit = primary.action as DeclareAttackers
                            val hold = alternatives.last().action as DeclareAttackers
                            val id = (commit.attackers.keys - hold.attackers.keys).single()
                            mark("ATTACK_OFFER", primary.source, at, turn, state.objectRef(id))
                        }
                        "PRODUCER_ACTIVATE" -> {
                            val id = (primary.action as ActivateAbility).sourceId
                            val active = state.controlledBattlefield(focal).map(state::cardName).filter(scope::isComplement).distinct().sorted()
                            mark("READY", primary.source, at, turn, state.objectRef(id),
                                state.projectedState.hasKeyword(id, Keyword.HASTE),
                                state.getEntity(id)?.has<SummoningSicknessComponent>() == true, active)
                        }
                    }
                }
            }
        }
    }

    fun observe(at: Int, row: StepRecord, before: GameState, after: GameState, attribution: EvaluationAttribution) {
        disruption?.observe(at, row, before, after, attribution)
        val moves = row.events.filterIsInstance<ZoneChangeEvent>()
        val timingTurn = row.turn.takeIf { scope.complements != null }
        val activation = row.submission as? ActivateAbility
        val mana = row.events.filterIsInstance<ManaSpentEvent>().filter { it.playerId == focal }.sumOf { it.total }
        if (timingTurn != null) {
            for (attack in row.events.filterIsInstance<AttackersDeclaredEvent>().filter { it.attackingPlayerId == focal }) {
                for (id in attack.attackers.filter { scope.isFocus(before.cardName(it)) })
                    mark("ATTACK", before.cardName(id), at, timingTurn, before.objectRef(id))
            }
        }
        if (activation?.playerId == focal && scope.produces(before, activation)) {
            for (event in row.events.filterIsInstance<AbilityActivatedEvent>().filter { it.sourceId == activation.sourceId && it.controllerId == focal }) {
                val id = event.abilityEntityId
                id?.let(openActivations::add)
                commitments += ProductionCommitment(at, "ACTIVATE", event.sourceName, before.objectRef(event.sourceId), id, mana, event.costsTap, timingTurn)
                if (timingTurn != null) mark("ACTIVATE", event.sourceName, at, timingTurn, before.objectRef(event.sourceId),
                    before.projectedState.hasKeyword(event.sourceId, Keyword.HASTE),
                    before.getEntity(event.sourceId)?.has<SummoningSicknessComponent>() == true)
            }
        }
        for (event in row.events.filterIsInstance<SpellCastEvent>().filter { it.casterId == focal }) {
            val command = event.castFromZone == Zone.COMMAND
            if (command) commandCasts += event.spellEntityId
            if (command || event.cardName in scope.producerCards)
                commitments += ProductionCommitment(at, if (command) "COMMAND" else "CAST", event.cardName,
                    before.objectRef(event.spellEntityId), event.spellEntityId, event.totalManaSpent, false, timingTurn)
            if (timingTurn != null && (command || scope.isComplement(event.cardName) || scope.isFocus(event.cardName)))
                mark("CAST", event.cardName, at, timingTurn, before.objectRef(event.spellEntityId))
        }
        for (move in moves) {
            val command = move.fromZone == Zone.STACK && commandCasts.remove(move.entityId)
            if (move.toZone == Zone.BATTLEFIELD && after.projectedState.getController(move.entityId) == focal) {
                if (command) commandEntries += at
                if (timingTurn != null && (command || move.entityId == commander || scope.isComplement(move.entityName) || scope.isFocus(move.entityName)))
                    mark("ENTRY", move.entityName, at, timingTurn, move.newObject)
            }
            val departing = move.oldObject
            if (timingTurn != null && move.isBattlefieldDeparture && departing != null) {
                val birth = births[departing] ?: inherited[departing]
                if (birth != null) uses += ProducedTokenUse(at, birth, departing, if (move.wasSacrificed) "SPENT" else "LEFT", 1, turn = timingTurn)
            }
        }
        for (event in row.events) when (event) {
            is AbilityResolvedEvent -> openActivations.remove(event.abilityEntityId)
            is AbilityCounteredEvent -> openActivations.remove(event.abilityEntityId)
            else -> Unit
        }
        for (effect in attribution.realizedAt(at)) {
            if (scope.trackDependency && effect.objective != EvaluationObjective.CREATURE_TOKENS)
                contributions += OpponentContribution(at, row.turn, effect.objective.name, effect.amount,
                    effect.source, effect.linkedProductionAt, effect.evidence, tokenVisit = effect.linkedToken)
            if (effect.objective == EvaluationObjective.CREATURE_TOKENS) {
                val onStack = effect.resolutionId?.let(before::getEntity)?.get<ActivatedAbilityOnStackComponent>()
                val count = (onStack?.effect as? CreateTokenEffect)?.count
                val filter = when (count) {
                    is DynamicAmount.Count -> count.filter.takeIf { count.zone == Zone.BATTLEFIELD && count.player == Player.You }
                    is DynamicAmount.AggregateBattlefield -> count.filter.takeIf {
                        count.player == Player.You && count.aggregation == Aggregation.COUNT && !count.excludeTriggeringEntity
                    }
                    else -> null
                }
                // Type and subtype reads need only the resolving controller and the projected board.
                // Other predicates can depend on bindings that this receipt does not reconstruct.
                val comparable = filter != null && filter.anyOf.isEmpty() && filter.statePredicates.isEmpty() &&
                    filter.controllerPredicate == null &&
                    filter.cardPredicates.all { it == CardPredicate.IsCreature || it is CardPredicate.HasSubtype }
                val nativeInput = if (comparable && count != null)
                    scope.amounts.evaluate(before, count, EffectContext(effect.sourceId, focal)) else null
                batches += ProductionBatch(effect, nativeInput)
                for (move in moves) if (move.entityId in effect.tokens && move.fromZone == null && move.toZone == Zone.BATTLEFIELD)
                    move.newObject?.let { births[it] = at }
            } else if (effect.linkedToken != null && effect.linkedProductionAt != null) {
                uses += ProducedTokenUse(at, effect.linkedProductionAt, effect.linkedToken, "ENTRY", effect.amount, effect, timingTurn)
            }
        }
        for (event in row.events.filterIsInstance<AttackersDeclaredEvent>().filter { it.attackingPlayerId == focal }) {
            for (attacker in event.attackers) {
                val visit = before.objectRef(attacker) ?: continue
                val birth = births[visit] ?: inherited[visit] ?: continue
                uses += ProducedTokenUse(at, birth, visit, "ATTACK", 1, turn = timingTurn)
            }
        }
        for (hit in attribution.tokenHits) uses += ProducedTokenUse(at, hit.birth, hit.token, "COMBAT", hit.damage, turn = timingTurn)
        for (hit in row.events.filterIsInstance<DamageDealtEvent>()) {
            val source = hit.sourceLastKnown
            if (hit.isCombatDamage && hit.targetIsPlayer && hit.targetId in before.getOpponents(focal) &&
                source?.controllerId == focal) {
                combat += hit.amount
                if (scope.trackDependency) {
                    val token = attribution.tokenHit(hit)
                    contributions += OpponentContribution(at, row.turn, "COMBAT", hit.amount, hit.sourceName, token?.birth,
                        AttributionEvidence.EVENT_SOURCE, source.wasToken, token?.token)
                }
            }
        }
        if (scope.trackDependency && row.events.any { it is PlayerLostEvent && it.playerId != focal })
            opponentLoss = DisruptionTime(at, row.turn)
    }

    fun produced(ref: ObjectRef?) = ref in births

    fun snapshot(state: GameState, attribution: EvaluationAttribution): ProductionOrigin {
        val entries = attribution.currentTokenEntries(state)
        val retained = entries.groupBy({ it.submission }, { it.ref.entityId })
        val evidence = origin?.evidence.orEmpty() + batches.map { it.evidence }
        return ProductionOrigin(entries, evidence.filter { batch ->
            retained[batch.submission]?.any { it in batch.tokens } == true
        },
            moments.values.toList(), disruption?.evidence)
    }

    fun result(state: GameState) = ProductionReceipt(offered, commitments, batches, uses, commandEntries, openActivations.toList(), combat,
        origin?.evidence.orEmpty().groupBy { it.submission }.mapNotNull { (at, rows) ->
            rows.singleOrNull()?.let { at to it }
        }.toMap(), scope.complements?.let {
            ProductionTiming(moments.values.toList(), origin?.moments.orEmpty(),
                (births.keys + inherited.keys).count(state::isCurrentObject))
        }, disruption?.evidence, if (scope.trackDependency) DependencyReceipt(contributions, opponentLoss) else null, origin?.evidence.orEmpty())
}
