package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ObjectRef
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.discovery.Verdict
import kotlinx.serialization.Serializable
import kotlinx.serialization.EncodeDefault
import kotlin.random.Random

@Serializable
internal enum class CoverageAllocation { ADAPTIVE, BREADTH }

@Serializable
internal data class CommanderCoverageRequest(val branchSubmissions: Int = 1920, val rootsPerCell: Int = 12,
    val allocation: CoverageAllocation = CoverageAllocation.ADAPTIVE,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val production: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val producerTiming: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val disruption: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val dependency: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val focusCards: Map<String, String> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val focusPackages: Map<String, List<String>> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val focusPackageCastsOnly: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val opportunityDiscovery: Boolean = false) {
    fun focused(deck: String) = focusPackages[deck]?.toSet() ?: setOfNotNull(focusCards[deck])
    init {
        require(rootsPerCell in 2..24 && branchSubmissions in (48 * rootsPerCell)..6000) {
            "Coverage requires 2–24 roots and a cell budget from 48 submissions per root through 6000 total."
        }
        require(!producerTiming || production) { "Producer timing requires production coverage." }
        require(!disruption || producerTiming) { "Disruption coverage requires producer timing." }
        require(!dependency || producerTiming) { "Dependency coverage requires producer timing." }
        require(!focusPackageCastsOnly || (focusPackages.isNotEmpty() && !production)) {
            "Package-cast coverage needs focus packages and uses no production coverage."
        }
        require(!opportunityDiscovery || (!production && !focusPackageCastsOnly && focusPackages.isEmpty() && focusCards.isEmpty())) {
            "Opportunity discovery uses its own root screen."
        }
        require(focusCards.keys.intersect(focusPackages.keys).isEmpty() &&
            focusPackages.values.all { it.size in 2..5 && it.distinct().size == it.size }) {
            "Supply two to five distinct cards per package, or one card through focusCards."
        }
    }
}

@Serializable
internal data class CoverageSlice(val phase: String, val endpoints: Int, val submissions: Int, val elapsedNs: Long)

@Serializable
internal data class CoverageCosts(
    val broadEnumerationNs: Long, val broadObservationNs: Long, val diagnosticNs: Long,
    val branchObservationNs: Long, val referenceObservationNs: Long, val broadReplayNs: Long,
    val unsharedBranchReplayAttempts: Int
)

@Serializable
internal data class CoveragePath(
    val engineSeed: Long, val policySeed: Long, val suffixSeed: Long?, val family: String?,
    val prefix: Int, val prefixDigest: String?, val attempts: Int, val stop: String, val failure: String?,
    val digest: String, val coverage: Set<String>, val manaSpent: Int, val sacrifices: Int,
    val actions: List<GameAction> = emptyList(), val payments: List<SacrificeOpportunity> = emptyList(),
    val opening: String? = null, val sharedActions: List<GameAction> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val production: ProductionReceipt? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val prefixTurn: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val endTurn: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val failedSource: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val rejectedSubmissions: List<RejectedSubmission> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val matchedWindow: MatchedBranchWindow? = null
)

@Serializable
internal data class RejectedSubmission(val at: Int, val candidate: String, val reason: String)

@Serializable
internal data class CommanderCoverageReport(
    val broad: List<CoveragePath>, val branches: List<CoveragePath>, val reference: List<CoveragePath>,
    val eligibleContexts: Map<String, Int>, val broadAttempts: Int, val diagnosticAttempts: Int,
    val branchAttempts: Int, val referenceAttempts: Int, val broadNs: Long, val discoveryNs: Long,
    val branchNs: Long, val referenceNs: Long, val replayNs: Long, val branchReplayAttempts: Int,
    val branchEnumerationNs: Long, val referenceEnumerationNs: Long, val matchedBroadReproduced: Int,
    val allocationBursts: Map<String, Int>, val progress: List<CoverageSlice> = emptyList(),
    val costs: CoverageCosts? = null
)

internal data class CoverageChoice(val source: String, val action: GameAction)
private data class CoverageRoot(val family: String, val seed: Long, val checkpoint: GameplayCheckpoint,
    val choices: List<CoverageChoice>, val offers: List<LegalAction> = emptyList(), val origin: ProductionOrigin? = null)

private class EstablishmentExposure {
    val seeds = mutableSetOf<Long>()
    var representative: CoverageRoot? = null
}

private fun targetName(state: GameState, focal: EntityId, choice: ChosenTarget): String = when (choice) {
    is ChosenTarget.Player -> if (choice.playerId == focal) "focal" else "opponent"
    is ChosenTarget.Permanent -> state.cardName(choice.entityId)
    is ChosenTarget.Card -> state.cardName(choice.cardId)
    is ChosenTarget.Spell -> state.cardName(choice.spellEntityId)
}

/** Used in all arms. Exact episode receipts are retained for the conditional paths. */
internal class CoverageObservation(private val focal: EntityId, private val tracked: Set<String> = emptySet(),
    private val opportunityDiscovery: Boolean = false) {
    private val casting = mutableSetOf<EntityId>()
    val established = linkedSetOf<ObjectRef>()
    var paidDeath: Pair<ObjectRef, ObjectRef>? = null
        private set
    private val keys = sortedSetOf<String>()
    private val targets = mutableMapOf<Int, String>()
    private val rejected = mutableListOf<RejectedSubmission>()
    private var mana = 0
    private var sacrifices = 0

    private val milestones = linkedMapOf<Pair<String, CapabilityStage>, CapabilityObservation>()
    private val trackedCasts = mutableSetOf<EntityId>()
    val capabilities get() = milestones.values.toList()

    private fun mark(card: String, stage: CapabilityStage, at: Int, turn: Int) {
        if (card in tracked) milestones.putIfAbsent(card to stage, CapabilityObservation(card, stage, at, turn))
    }

    fun offers(at: Int, state: GameState, offers: List<LegalAction>, quotes: List<SacrificeQuote>) {
        if (tracked.isNotEmpty()) {
            for (id in state.getHand(focal)) mark(state.cardName(id), CapabilityStage.HAND, at, state.turnNumber)
            for (cast in plainCasts(state, offers, setOf(Zone.HAND, Zone.COMMAND)))
                mark(state.cardName(cast.cardId), CapabilityStage.PLAIN_CAST_OFFER, at, state.turnNumber)
        }
        for (id in state.getHand(focal)) {
            if (state.getEntity(id)?.get<CardComponent>()?.typeLine?.cardTypes?.any { it.isPermanent } == true)
                keys += "IN_HAND/${state.cardName(id)}"
        }
        for (cast in plainCasts(state, offers)) keys += "OFFERED_CAST/${state.cardName(cast.cardId)}"
        for ((payer, choices) in quotes.groupBy(SacrificeQuote::payer)) {
            val sources = choices.map { state.cardName(it.action.sourceId) }.distinct().sorted()
            if (sources.size > 1) keys += "COMPETING_OUTLETS/${state.cardName(payer.entityId)}|${sources.joinToString(",")}"
        }
    }

    fun observe(at: Int, row: StepRecord, before: GameState, after: GameState) {
        if (row.outcome is Outcome.Rejected) {
            rejected += RejectedSubmission(at, row.candidate, row.outcome.reason.toString())
            return
        }
        if (tracked.isNotEmpty()) for (event in row.events) when (event) {
            is SpellCastEvent -> if (event.casterId == focal && event.cardName in tracked) {
                trackedCasts += event.spellEntityId
                mark(event.cardName, CapabilityStage.CAST, at, row.turn)
            }
            is AbilityActivatedEvent -> if (event.controllerId == focal) mark(event.sourceName, CapabilityStage.ACTIVATED, at, row.turn)
            is AttackersDeclaredEvent -> if (event.attackingPlayerId == focal) for (id in event.attackers)
                mark(before.cardName(id), CapabilityStage.ATTACKED, at, row.turn)
            else -> Unit
        }
        val cast = row.submission as? CastSpell
        if (cast?.playerId == focal && row.events.any { it is SpellCastEvent && it.spellEntityId == cast.cardId }) {
            casting += cast.cardId
            keys += "CAST/${before.cardName(cast.cardId)}"
        }
        val activation = row.submission as? ActivateAbility
        if (activation?.playerId == focal && activation.targets.isNotEmpty())
            targets[at] = activation.targets.joinToString(",") { targetName(before, focal, it) }
        for (move in row.events.filterIsInstance<ZoneChangeEvent>()) {
            if (move.fromZone == Zone.STACK && trackedCasts.remove(move.entityId) && move.toZone == Zone.BATTLEFIELD &&
                after.projectedState.getController(move.entityId) == focal)
                mark(move.entityName, CapabilityStage.ESTABLISHED, at, row.turn)
            if (move.fromZone == Zone.STACK && casting.remove(move.entityId) && move.toZone == Zone.BATTLEFIELD &&
                after.projectedState.getController(move.entityId) == focal) {
                keys += "ESTABLISHED/${move.entityName}"
                move.newObject?.let(established::add)
            }
            if (!move.wasSacrificed || move.lastKnown?.controllerId != focal) continue
            sacrifices++
            val old = move.oldObject
            val new = move.newObject
            if (activation?.playerId == focal &&
                activation.costPayment?.sacrificedPermanents?.singleOrNull() == move.entityId &&
                move.toZone == Zone.GRAVEYARD && old != null && new != null) paidDeath = old to new
        }
        mana += row.events.filterIsInstance<ManaSpentEvent>().filter { it.playerId == focal }.sumOf { it.total }
        for (lost in row.events.filterIsInstance<PlayerLostEvent>())
            keys += "TERMINAL/${if (lost.playerId == focal) "focal" else "opponent"}/${lost.reason}"
    }

    fun finish(seed: Long, policy: Long, suffix: Long?, family: String?, prefix: Int, prefixDigest: String?,
        path: Trajectory, conversion: SacrificeConversion, attribution: Map<EvaluationObjective, ObjectiveObservation>,
        opening: String? = null, sharedActions: List<GameAction> = emptyList(),
        production: ProductionReceipt? = null, prefixTurn: Int? = null, matchedWindow: MatchedBranchWindow? = null,
        endpoint: WindowResources? = null, recordTurn: Boolean = false): CoveragePath {
        val paid = conversion.instances.filter { it.selectedAt != null }
        for (episode in conversion.instances) {
            val pair = "${episode.sourceName}|${episode.payerName}"
            keys += "QUOTED/$pair"
            if (Verdict.MATCH in episode.responders.values) keys += "COMPATIBLE/$pair"
        }
        for (episode in paid) {
            val pair = "${episode.sourceName}|${episode.payerName}"
            keys += "PAYMENT/$pair|${targets[episode.selectedAt] ?: "untargeted"}"
            keys += "ACTIVATION/${episode.activationOutcome ?: "UNRESOLVED"}/$pair"
            for (trigger in episode.triggers) keys += "RESPONSE/$pair|${trigger.name}|${trigger.outcome}"
            for (event in episode.objectiveEvents) {
                val responder = episode.triggers.firstOrNull { it.id == event.resolution }?.name ?: episode.sourceName
                keys += "LINKED/${event.objective}/$pair|$responder"
            }
            if (episode.downstreamPayments > 0) keys += "TOKEN_REUSED/$pair"
        }
        for ((objective, observation) in attribution) for (source in observation.sources.keys)
            keys += "OBJECTIVE/$objective/$source"
        if (opportunityDiscovery) {
            val measured = matchedWindow?.objectives ?: attribution
            val counters = measured[EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT]?.counters
            counters?.modifierExtra?.keys?.forEach { keys += "REALIZED_MODIFIER/$it" }
            counters?.dependentMana?.forEach { keys += "REALIZED_GRANT/${it.provider}|${it.creature}" }
        }
        val actions = path.steps.drop(prefix).mapNotNull(StepRecord::submission)
        val failedSource = if (production?.disruption != null && path.stop == "REJECTED") {
            val action = path.steps.lastOrNull()?.submission
            when (action) {
                is ActivateAbility -> path.state.cardName(action.sourceId)
                is CastSpell -> path.state.cardName(action.cardId)
                else -> null
            }
        } else null
        return CoveragePath(seed, policy, suffix, family, prefix, prefixDigest, actions.size, path.stop, path.failure,
            stateDigest(path.state), keys.toSet(), endpoint?.manaSpent ?: mana, endpoint?.sacrifices ?: sacrifices,
            if (family != null) actions else emptyList(), if (family != null) paid else emptyList(), opening, sharedActions, production,
            prefixTurn, path.state.turnNumber.takeIf { recordTurn || production?.timing != null }, failedSource, rejected, matchedWindow)
    }
}

private class CoverageTrail(private val runner: NativeGameplay, start: Start, scope: SacrificeRelationships,
    matches: Map<EvaluationObjective, Set<String>>, productionScope: ProductionCoverage?, origin: ProductionOrigin? = null,
    pressure: CommanderPressure? = null,
    opportunityDiscovery: Boolean = false,
    private val time: (Long) -> Unit) {
    val focal = start.players.first()
    val effect = EvaluationAttribution(focal, start.players.last(), matches, retainTokenHits = productionScope != null,
        services = runner.services).also {
        if (origin != null) it.inheritTokenEntries(origin.entries)
    }
    val conversion = SacrificeConversionObserver(focal, scope)
    val observation = CoverageObservation(focal, opportunityDiscovery = opportunityDiscovery)
    val production = productionScope?.let {
        ProductionObservation(focal, it, origin, pressure?.let { CommanderDisruption(it, start, origin?.disruption) },
            if (it.trackDependency) start.state.getZone(focal, Zone.COMMAND).singleOrNull() else null)
    }

    fun offers(at: Int, state: GameState, offers: List<LegalAction>): List<ProductionChoice> {
        val mark = System.nanoTime()
        conversion.offers(at, state, offers, runner, verifyOpening = false)
        if (state.priorityPlayerId == focal) observation.offers(at - 1, state, offers, sacrificeQuotes(state, offers, focal))
        val productionChoices = if (state.priorityPlayerId == focal) production?.offers(at - 1, state, offers).orEmpty() else emptyList()
        time(System.nanoTime() - mark)
        return productionChoices
    }

    fun observe(at: Int, row: StepRecord, before: GameState, after: GameState) {
        val mark = System.nanoTime()
        observation.observe(at, row, before, after)
        effect.observe(at, row, before, after)
        production?.observe(at, row, before, after, effect)
        conversion.observe(at, row, before, after, effect.realizedAt(at))
        time(System.nanoTime() - mark)
    }
}

/** Shared work stays in the ancestor. A child reconstructs its observers from immutable native frames. */
private sealed interface CoverageFrame {
    fun apply(trail: CoverageTrail)

    data class Offers(val at: Int, val state: GameState, val offered: List<LegalAction>) : CoverageFrame {
        override fun apply(trail: CoverageTrail) {
            trail.offers(at, state, offered)
        }
    }

    data class Transaction(val at: Int, val row: StepRecord, val before: GameState, val after: GameState) : CoverageFrame {
        override fun apply(trail: CoverageTrail) = trail.observe(at, row, before, after)
    }
}

private class CoverageLane(val root: CoverageRoot, val choice: CoverageChoice, val suffix: Long,
    var checkpoint: GameplayCheckpoint, val trail: CoverageTrail, val frames: MutableList<CoverageFrame>) {
    var result: Trajectory? = null
    val depth get() = checkpoint.submissions - root.checkpoint.submissions
}

internal class CommanderCoverage(
    private val request: CommanderEvaluationRequest, private val game: GameplayRequest, private val runner: NativeGameplay,
    private val scope: SacrificeRelationships, private val matches: Map<EvaluationObjective, Set<String>>,
    private val productionScope: ProductionCoverage?, private val disruptionPressure: CommanderPressure? = null,
    private val focusedCards: Set<String> = emptySet(),
    modifierCards: Set<String> = emptySet()
) {
    private val config = checkNotNull(request.coverage)
    private val counterStudy = EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT in matches
    private val opportunities = MechanicalOpportunities(runner.services, scope, modifierCards).takeIf { config.opportunityDiscovery }
    private val random = Random(request.policySeed xor 719_363L)
    private val roots = linkedMapOf<Pair<Long, String>, CoverageRoot>()
    private val contexts = linkedMapOf<Pair<Long, String>, MutableSet<String>>()
    private val exposure = linkedMapOf<Pair<String, String>, EstablishmentExposure>()
    private val discovery = sortedMapOf<String, Int>()
    private var discoveryNs = 0L
    private val broad = mutableListOf<CoveragePath>()
    private val progress = mutableListOf<CoverageSlice>()
    private var broadWork = 0
    private var broadEnumerationNs = 0L
    private var broadObservationNs = 0L
    private var diagnosticNs = 0L

    private fun admit(seed: Long, family: String, signature: String, focalCard: String? = null, root: () -> CoverageRoot) {
        val key = seed to listOfNotNull(family, focalCard).joinToString("/")
        val unique = contexts.getOrPut(key) { linkedSetOf() }
        if (unique.size >= 64 || !unique.add(signature)) return
        discovery.count(family)
        if (random.nextInt(unique.size) == 0) roots[key] = root()
    }

    fun considerRouting(seed: Long, cursor: GameplayCheckpoint, state: GameState, choices: List<CoverageChoice>,
        origin: () -> ProductionOrigin?) {
        if (choices.isEmpty() || cursor.submissions + 24 >= game.actions) return
        val mark = System.nanoTime()
        admit(seed, "COMMAND_ROUTING", "native zone choice") {
            CoverageRoot("COMMAND_ROUTING", seed, cursor.capturePriority(state, seed, 0), choices, origin = origin())
        }
        discoveryNs += System.nanoTime() - mark
    }

    fun considerCounterTargets(seed: Long, cursor: GameplayCheckpoint, state: GameState) {
        if (config.focusPackageCastsOnly || cursor.submissions + 24 >= game.actions) return
        if (opportunities != null) {
            val mark = System.nanoTime()
            screen(seed, cursor, state, "PLACEMENT_ROLES") { opportunities.placement(state, cursor.start.players.first()) }
            discoveryNs += System.nanoTime() - mark
            return
        }
        val (decision, trigger) = state.counterTargetPrompt(cursor.start.players.first()) ?: return
        val mark = System.nanoTime()
        val responses = NativeSampling.targetResponses(decision, twoTargetPrompts = true)
        val choices = responses.groupBy { it.selectedTargets.values.sumOf { targets -> targets.size } }
            .map { (size, options) ->
                CoverageChoice("$size targets", SubmitDecision(decision.playerId, options.first()))
            }
        if (choices.size >= 2) admit(seed, "COUNTER_TARGETS", "${trigger.sourceName}/${decision.id}") {
            CoverageRoot("COUNTER_TARGETS", seed, cursor.capturePriority(state, seed, 0), choices)
        }
        discoveryNs += System.nanoTime() - mark
    }

    private fun screen(seed: Long, cursor: GameplayCheckpoint, state: GameState, family: String,
        offers: List<LegalAction> = emptyList(), choices: () -> List<CoverageChoice>) {
        if (seed to family in roots) return
        val offered = choices()
        if (offered.size >= 2) admit(seed, family, family) {
            CoverageRoot(family, seed, cursor.capturePriority(state, seed, 0), offered, offers)
        }
    }

    private fun paymentChoices(state: GameState, focal: EntityId, quotes: List<SacrificeQuote>,
        first: SacrificeQuote): List<CoverageChoice> {
        val chosen = first.completions()
        val otherOutlet = quotes.firstOrNull { it.payer == first.payer && it.action.sourceId != first.action.sourceId }
        val otherPayer = quotes.firstOrNull { it.action.sourceId == first.action.sourceId &&
            it.action.abilityId == first.action.abilityId && it.payer != first.payer }
        return (chosen.take(2) + listOfNotNull(otherOutlet?.completions()?.first(), otherPayer?.completions()?.first()))
            .distinct().take(3).map { CoverageChoice(state.cardName(it.sourceId), it) } + CoverageChoice("pass", PassPriority(focal))
    }

    fun consider(seed: Long, cursor: GameplayCheckpoint, state: GameState, offers: List<LegalAction>,
        quotes: List<SacrificeQuote>, productionChoices: List<ProductionChoice>, origin: () -> ProductionOrigin?) {
        val focal = cursor.start.players.first()
        if (state.priorityPlayerId != focal || (state.turnNumber < 4 && !config.producerTiming && !counterStudy) ||
            cursor.submissions + 24 >= game.actions) return
        val mark = System.nanoTime()
        if (opportunities != null) {
            if (state.stack.isEmpty()) {
                if (counterStudy) screen(seed, cursor, state, "GRANT_USE") { opportunities.mana(state, focal, offers) }
                screen(seed, cursor, state, "SACRIFICE_RESPONSE", offers) { opportunities.sacrifice(state, focal, quotes) }
            }
            discoveryNs += System.nanoTime() - mark
            return
        }
        fun root(family: String, choices: List<CoverageChoice>) =
            CoverageRoot(family, seed, cursor.capturePriority(state, seed, 0), choices, offers, origin())
        fun admit(family: String, signature: String, proposed: List<CoverageChoice>) {
            val card = proposed.first().source.takeIf { family.startsWith("FOCAL_") && config.focusPackages.isNotEmpty() }
            admit(seed, family, signature, card) { root(family, proposed) }
        }
        fun reserve(family: String, choices: List<CoverageChoice>) {
            val record = exposure.getOrPut(family to choices.first().source, ::EstablishmentExposure)
            if (record.seeds.add(seed) && random.nextInt(record.seeds.size) == 0) {
                record.representative = root(family, choices)
            }
        }
        val focalCasts = if (productionScope == null && focusedCards.isNotEmpty()) {
            val zones = if (counterStudy) setOf(Zone.HAND, Zone.COMMAND) else setOf(Zone.HAND)
            val casts = plainCasts(state, offers, zones).filterNot { it.castFaceDown }
            casts.filter { state.cardName(it.cardId) in focusedCards }.distinctBy { it.cardId }.map { cast ->
                val other = casts.filter { it.cardId != cast.cardId }
                val alternative = if (counterStudy)
                    other.firstOrNull { state.cardName(it.cardId) in matches[EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT].orEmpty() }
                        ?: other.firstOrNull()
                else other.firstOrNull()
                val alternatives = listOfNotNull(cast, alternative)
                    .map { CoverageChoice(state.cardName(it.cardId), it) }
                ProductionChoice("FOCAL_CAST", alternatives + CoverageChoice("pass", PassPriority(focal)))
            }
        } else emptyList()
        for (option in productionChoices + focalCasts) {
            if (state.turnNumber < 4 && option.family !in setOf("COMPLEMENT_CAST", "FOCAL_CAST", "FOCAL_ATTACK")) continue
            // In this arm each card gets one eligible context per seed, at its first offer.
            val signature = if (config.focusPackageCastsOnly) option.choices.first().source else option.signature()
            admit(option.family, signature, option.choices)
            if (option.family == "COMPLEMENT_CAST" || (config.dependency && option.family in setOf("PRODUCER_CAST", "PAYOFF_CAST")))
                reserve(option.family, option.choices)
        }
        if (config.focusPackageCastsOnly) {
            discoveryNs += System.nanoTime() - mark
            return
        }
        if (counterStudy && state.stack.isEmpty()) {
            val activation = offers.asSequence().filter { it.isManaAbility && !it.requiresTargets &&
                !it.requiresManaColorChoice && it.additionalCostInfo == null }.mapNotNull { it.action as? ActivateAbility }
                .firstOrNull { state.counterManaGrant(it, runner.services) != null }
            if (activation != null) {
                val source = state.cardName(activation.sourceId)
                admit("COUNTER_MANA", source, listOf(CoverageChoice(source, activation), CoverageChoice("pass", PassPriority(focal))))
            }
        }
        val casts = if (state.stack.isNotEmpty() || state.turnNumber < 4) emptyList() else plainCasts(state, offers).filter {
            !it.castFaceDown && state.getEntity(it.cardId)?.get<CardComponent>()?.typeLine?.cardTypes?.any { t -> t.isPermanent } == true
        }.distinctBy { state.cardName(it.cardId) }
        if (casts.isNotEmpty()) {
            // Mechanically different capability declarations receive separate strata. Card names are never priorities.
            val groups = casts.groupBy {
                val name = state.cardName(it.cardId)
                when (name) {
                    in scope.outlets -> "OUTLET"
                    in scope.deathResponseCards -> "RESPONSE"
                    else -> "PERMANENT"
                }
            }
            for ((role, group) in groups) for (primary in group) {
                val alternative = casts.firstOrNull { it.cardId != primary.cardId }
                val choices = listOfNotNull(primary, alternative).map { CoverageChoice(state.cardName(it.cardId), it) } +
                    CoverageChoice("pass", PassPriority(focal))
                val family = "ESTABLISH_$role"
                admit(family, choices.joinToString("|") { it.source }, choices)
                reserve(family, choices)
            }
        }
        if (quotes.isNotEmpty() && state.stack.isEmpty() && state.turnNumber >= 4) {
            val grouped = quotes.groupBy { state.cardName(it.action.sourceId) }
            val first = grouped.values.minBy { it.size }.first()
            val choices = paymentChoices(state, focal, quotes, first)
            admit("PAYMENT", quotes.map { "${state.cardName(it.action.sourceId)}|${state.cardName(it.payer.entityId)}" }
                .distinct().sorted().joinToString(";"), choices)
        }
        discoveryNs += System.nanoTime() - mark
    }

    fun retainBroad(seed: Long, policy: Long, path: Trajectory, observation: CoverageObservation,
        conversion: SacrificeConversion, attribution: Map<EvaluationObjective, ObjectiveObservation>,
        metrics: GameplayMetrics, observationNs: Long, started: Long, production: ProductionReceipt?) {
        broad += observation.finish(seed, policy, null, null, 0, null, path, conversion, attribution, production = production)
        broadWork += metrics.submitted + conversion.probeAttempts
        broadEnumerationNs += metrics.enumerationNs
        broadObservationNs += observationNs
        diagnosticNs += conversion.probeNs
        progress += CoverageSlice("BROAD", broad.size, broadWork, System.nanoTime() - started)
    }

    fun finish(broadNs: Long, diagnostics: Int, broadReplayNs: Long): CommanderCoverageReport {
        val started = System.nanoTime()
        val breadthMode = config.allocation == CoverageAllocation.BREADTH
        val laneCap = if (breadthMode) 36 else 144
        val rootCap = if (breadthMode) (config.rootsPerCell + config.rootsPerCell / 2).coerceAtMost(config.branchSubmissions / 48)
            else config.rootsPerCell
        val families = roots.values.groupBy { it.family }
        val coveredFamilies = buildSet {
            if (config.disruption) addAll(listOf("THREAT_RESPONSE", "EXPOSED_PRODUCER", "COMMAND_ROUTING", "RECOVER_COMMAND"))
            if (config.dependency) addAll(listOf("PRODUCER_CAST", "PRODUCER_ATTACK", "PAYOFF_CAST"))
        }
        val grouped = if (coveredFamilies.isNotEmpty()) families.entries.sortedByDescending { it.key in coveredFamilies }
            .map { it.value } else families.values
        val focusFamilies = setOf("FOCAL_CAST", "FOCAL_ATTACK", "COUNTER_TARGETS", "COUNTER_MANA")
        val focused = families.filterKeys { it in focusFamilies }.values.flatten()
            .groupBy { it.family to it.choices.first().source }.values.map { it.shuffled(random).iterator() }
        val general = if (config.focusPackages.isEmpty()) grouped else grouped.map { group ->
            group.filter { it.family !in focusFamilies }
        }
        val selected = general.map { it.shuffled(random).iterator() }
        val chosen = buildList {
            val distinct = mutableSetOf<Triple<Long, Int, Pair<String, String>>>()
            fun admit(root: CoverageRoot) {
                val identity = Triple(root.seed, root.checkpoint.submissions, root.family to root.choices.first().source)
                if (size < rootCap && distinct.add(identity)) add(root)
            }
            // Draw from distinct game/family opportunities without changing ordinary proposals.
            val focusCap = if (config.focusPackages.isEmpty() || config.focusPackageCastsOnly) rootCap
                else rootCap - maxOf(1, rootCap / 4)
            while (size < focusCap && focused.any { it.hasNext() }) {
                for (group in focused) if (size < focusCap && group.hasNext()) admit(group.next())
            }
            // Reserve part of the budget for less frequently offered sources in each establishment family.
            val rare = exposure.values.mapNotNull { record -> record.representative?.let { it to record.seeds.size } }
                .groupBy { it.first.family }.values.map { group -> group.shuffled(random).sortedBy { it.second }.iterator() }
            val reserved = config.rootsPerCell / 3
            while (size < reserved && rare.any { it.hasNext() }) {
                for (group in rare) if (size < reserved && group.hasNext()) admit(group.next().first)
            }
            while (size < rootCap && selected.any { it.hasNext() }) {
                for (group in selected) if (size < rootCap && group.hasNext()) admit(group.next())
            }
        }
        val branches = mutableListOf<CoveragePath>()
        val branchMetrics = GameplayMetrics()
        val allocation = sortedMapOf<String, Int>()
        val replay = linkedMapOf<Long, Pair<Start, MutableList<NativeReplayWitness>>>()
        var unsharedReplayAttempts = 0
        var branchObservationNs = 0L
        for (root in chosen) {
            val rootMark = branchMetrics.submitted
            val budget = config.branchSubmissions / chosen.size
            val policy = request.policySeed + root.seed - request.engineSeed
            val suffix = random.nextLong()
            val lanes = mutableListOf<CoverageLane>()
            val downstream = linkedMapOf<String, Pair<CoverageRoot, List<CoverageFrame>>>()
            val used = mutableSetOf<String>()

            fun enqueue(site: CoverageRoot, frames: List<CoverageFrame>) {
                for (choice in site.choices) {
                    val trail = CoverageTrail(runner, site.checkpoint.start, scope, matches, productionScope, root.origin, disruptionPressure,
                        config.opportunityDiscovery) {
                        branchObservationNs += it
                    }
                    val history = frames.toMutableList()
                    if ((productionScope != null || choice.action is ActivateAbility) && site.offers.isNotEmpty())
                        history += CoverageFrame.Offers(site.checkpoint.submissions + 1, site.checkpoint.state, site.offers)
                    history.forEach { it.apply(trail) }
                    lanes += CoverageLane(site, choice, suffix, site.checkpoint.fork(suffix), trail, history)
                }
            }
            enqueue(root, emptyList())
            var bursts = 0
            while (branchMetrics.submitted - rootMark < budget) {
                val live = lanes.filter { lane -> (lane.result == null || lane.result?.stop == "DECISION_CHECKPOINT") &&
                    lane.depth < laneCap && lane.checkpoint.submissions + 1 < game.actions }
                if (live.isEmpty()) break
                val pending = live.filter { lane -> lane.result == null || lane.checkpoint.state.pendingDecision != null ||
                    lane.checkpoint.state.stack.isNotEmpty() || lane.trail.observation.established.any(lane.checkpoint.state::isCurrentObject) }
                // Regular breadth bursts prevent a live stack or a surviving permanent from taking every continuation.
                val breadth = breadthMode || bursts++ % 3 == 0
                val pool = if (breadth || pending.isEmpty()) live else pending
                val lane = pool.minBy { it.depth }
                allocation.count(when {
                    lane.result == null -> "OPENING"
                    breadth -> "BREADTH"
                    pending.isEmpty() -> "FALLBACK"
                    lane.checkpoint.state.pendingDecision != null || lane.checkpoint.state.stack.isNotEmpty() -> "UNRESOLVED"
                    else -> "ESTABLISHED"
                })
                val cursor = if (lane.result == null) lane.checkpoint else lane.checkpoint.fork()
                val count = minOf(12, laneCap - lane.depth, budget - (branchMetrics.submitted - rootMark),
                    game.actions - cursor.submissions - 1)
                fun capture(family: String, state: GameState, choices: List<CoverageChoice>) {
                    if (config.focusPackageCastsOnly || config.opportunityDiscovery || choices.size < 2 || family in used || family in downstream ||
                        cursor.submissions + 12 >= game.actions) return
                    downstream[family] = CoverageRoot(family, root.seed,
                        cursor.capturePriority(state, suffix, 0), choices) to lane.frames.toList()
                }
                lane.result = runner.advance(cursor, game.turns, Long.MAX_VALUE, branchMetrics,
                    firstSubmission = lane.choice.action.takeIf { lane.result == null },
                    checkpointAfterSubmissions = cursor.submissions + count,
                    observeOffers = { state, offers ->
                        val frame = CoverageFrame.Offers(cursor.submissions + 1, state, offers)
                        val productionChoices = lane.trail.offers(frame.at, state, offers)
                        lane.frames += frame
                        val newComplement = productionScope != null && lane.trail.observation.established.any {
                            state.isCurrentObject(it) && productionScope.isComplement(state.cardName(it.entityId))
                        }
                        for ((family, choices) in productionChoices) when (family) {
                            "PRODUCER_ACTIVATE" -> {
                                val source = (choices.first().action as ActivateAbility).sourceId
                                if (state.objectRef(source) in lane.trail.observation.established)
                                    capture("AFTER_PRODUCER_ENTRY", state, choices)
                                else if (newComplement)
                                    capture("AFTER_COMPLEMENT", state, choices)
                            }
                            "ESTABLISH_COMMAND" -> {
                                if (newComplement) capture("COMMAND_AFTER_COMPLEMENT", state, choices)
                            }
                            "THREAT_RESPONSE", "EXPOSED_PRODUCER", "RECOVER_COMMAND" -> capture(family, state, choices)
                            "PRODUCER_ATTACK", "FOCAL_ATTACK" -> {
                                val commit = choices.first().action as DeclareAttackers
                                val retain = choices.last().action as DeclareAttackers
                                val source = (commit.attackers.keys - retain.attackers.keys).single()
                                if (state.objectRef(source) in lane.trail.observation.established)
                                    capture("AFTER_PRODUCER_ATTACK", state, choices)
                            }
                            "TOKEN_ATTACK" -> {
                                val committed = choices.first().action as DeclareAttackers
                                val retained = choices.last().action as DeclareAttackers
                                val added = (committed.attackers.keys - retained.attackers.keys).single()
                                if (lane.trail.production?.produced(state.objectRef(added)) == true)
                                    capture("AFTER_PRODUCTION", state, choices)
                            }
                        }
                        if (!config.focusPackageCastsOnly && !config.opportunityDiscovery && state.priorityPlayerId == lane.trail.focal && state.stack.isEmpty() &&
                            lane.trail.observation.established.isNotEmpty() && "AFTER_ENTRY" !in used) {
                            val focal = lane.trail.focal
                            val bodies = state.controlledBattlefield(focal)
                            val added = lane.trail.observation.established.filter(state::isCurrentObject).toSet()
                            val quotes = sacrificeQuotes(state, offers, focal)
                            val linked = quotes.firstOrNull { q -> scope.responses(state, focal, q, bodies).any {
                                (ref, verdict) -> ref in added && q.payer != ref && verdict == Verdict.MATCH
                            } } ?: quotes.firstOrNull { q -> q.payer in added ||
                                added.any { it.entityId == q.action.sourceId } }
                            if (linked != null) capture("AFTER_ENTRY", state, paymentChoices(state, focal, quotes, linked))
                        }
                    },
                    observeDecision = { state, decision ->
                        val routing = lane.trail.production?.disruption?.routing(state, decision).orEmpty()
                        if (routing.isNotEmpty()) capture("COMMAND_ROUTING", state, routing)
                        val death = lane.trail.observation.paidDeath
                        if (death != null && decision.playerId == lane.trail.focal) {
                            val answers = when (decision) {
                                is ChooseTargetsDecision -> if (state.targetsForDeath(death.first, death.second) == decision)
                                    NativeSampling.targetResponses(decision).take(3) else emptyList()
                                is YesNoDecision -> if (state.commanderChoiceForDeath(death.second) == decision)
                                    listOf(YesNoResponse(decision.id, false), YesNoResponse(decision.id, true)) else emptyList()
                                else -> emptyList()
                            }
                            capture("DEFERRED_DECISION", state, answers.map { CoverageChoice(decision.kind(), SubmitDecision(decision.playerId, it)) })
                        }
                    },
                    observeTransaction = { row, before, after ->
                        val frame = CoverageFrame.Transaction(cursor.submissions, row, before, after)
                        frame.apply(lane.trail)
                        lane.frames += frame
                    })
                lane.checkpoint = cursor
                for ((family, entry) in downstream) {
                    used += family
                    enqueue(entry.first, entry.second)
                }
                downstream.clear()
            }
            for (lane in lanes) {
                val path = lane.result ?: continue
                val prefix = lane.root.checkpoint.submissions
                val boundary = stateDigest(lane.root.checkpoint.state)
                replay.getOrPut(root.seed) { lane.root.checkpoint.start to mutableListOf() }.second
                    .add(NativeReplayWitness(path, prefix, boundary))
                unsharedReplayAttempts += path.steps.count { it.submission != null }
                val conversion = lane.trail.conversion.result(lane.checkpoint.submissions)
                val suffixRows = if (request.comparative) path.steps.filter { it.submission != null }.drop(prefix) else emptyList()
                val siblings = if (request.comparative) lanes.filter { it.root === lane.root && it.result != null } else emptyList()
                val matchedWindow = if (siblings.size >= 2) {
                    val common = siblings.minOf { it.depth }
                    val window = (prefix + 1)..(prefix + common)
                    val rows = suffixRows.take(common)
                    check(rows.size == common)
                    MatchedBranchWindow(prefix, window.last, siblings.size, lane.root.choices.size,
                        windowResources(lane.trail.focal, rows, includeCombat = config.opportunityDiscovery), lane.trail.effect.result(window),
                        rows.flatMap(StepRecord::events).filterIsInstance<PlayerLostEvent>().associate {
                            (if (it.playerId == lane.trail.focal) "focal" else "opponent") to it.reason.name
                        }, conversion.instances.flatMap { it.objectiveEvents }.filter { it.at in window }.distinct())
                } else null
                branches += lane.trail.observation.finish(root.seed, policy, suffix, lane.root.family, prefix,
                    boundary, path, conversion,
                    lane.trail.effect.result(), lane.choice.source,
                    lane.root.checkpoint.records.drop(root.checkpoint.submissions).mapNotNull(StepRecord::submission),
                    lane.trail.production?.result(path.state), lane.root.checkpoint.state.turnNumber.takeIf { config.producerTiming || request.comparative },
                    matchedWindow, if (request.comparative) windowResources(lane.trail.focal, suffixRows) else null,
                    recordTurn = request.comparative)
            }
            progress += CoverageSlice("BRANCH", branches.size, broadWork + branchMetrics.submitted,
                broadNs - broadReplayNs + System.nanoTime() - started)
        }
        val branchNs = System.nanoTime() - started
        val broadAttempts = broad.sumOf { it.attempts }
        val referenceStarted = System.nanoTime()
        val reference = mutableListOf<CoveragePath>()
        val ordinary = GameplayMetrics()
        val target = broadAttempts + diagnostics + branchMetrics.submitted
        var matched = 0
        var referenceObservationNs = 0L
        while (ordinary.submitted < target && reference.size < request.samples + 24) {
            val index = reference.size
            val seed = request.engineSeed + index
            val policy = request.policySeed + index
            val start = runner.start(seed)
            val trail = CoverageTrail(runner, start, scope, matches, productionScope, pressure = disruptionPressure,
                opportunityDiscovery = config.opportunityDiscovery) { referenceObservationNs += it }
            val cursor = runner.checkpoint(start, policy, ordinary, retain = true)
            val remaining = target - ordinary.submitted
            val path = runner.advance(cursor, game.turns, Long.MAX_VALUE, ordinary,
                checkpointAfterSubmissions = remaining.takeIf { it < game.actions },
                observeOffers = { state, offers -> trail.offers(cursor.submissions + 1, state, offers) },
                observeTransaction = { row, before, after -> trail.observe(cursor.submissions, row, before, after) })
            val row = trail.observation.finish(seed, policy, null, null, 0, null, path,
                trail.conversion.result(cursor.submissions), trail.effect.result(), production = trail.production?.result(path.state))
            if (index < broad.size && row.digest == broad[index].digest && row.attempts == broad[index].attempts) matched++
            reference += row
            progress += CoverageSlice("REFERENCE", reference.size, ordinary.submitted, System.nanoTime() - referenceStarted)
        }
        val referenceNs = System.nanoTime() - referenceStarted
        val replayStarted = System.nanoTime()
        val replayAttempts = replay.entries.sumOf { (seed, batch) -> runner.verifyReplayBatch(batch.first, seed, batch.second) }
        val replayNs = System.nanoTime() - replayStarted
        return CommanderCoverageReport(broad, branches, reference, discovery, broadAttempts, diagnostics,
            branchMetrics.submitted, ordinary.submitted, broadNs, discoveryNs, branchNs, referenceNs,
            replayNs, replayAttempts, branchMetrics.enumerationNs, ordinary.enumerationNs, matched, allocation, progress,
            CoverageCosts(broadEnumerationNs, broadObservationNs, diagnosticNs, branchObservationNs,
                referenceObservationNs, broadReplayNs, unsharedReplayAttempts))
    }
}
