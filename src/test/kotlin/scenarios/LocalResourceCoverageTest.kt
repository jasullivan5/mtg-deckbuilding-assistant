package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.battlefield.TappedComponent
import com.wingedsheep.engine.state.components.player.ManaPoolComponent
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.explorer.labNativeJson
import dev.mtg.assistant.research.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.nio.file.Files
import java.nio.file.Path

private const val localDepth = 8
private const val castCap = 16

private data class SpendChoice(val mana: ActivateAbility, val damage: List<ActivateAbility>, val pass: PassPriority)
private data class LocalPath(val state: GameState, val rows: List<StepRecord> = emptyList()) {
    val events get() = rows.flatMap(StepRecord::events)
    val rejected get() = rows.lastOrNull()?.outcome is Outcome.Rejected
}

private class LocalNative(private val runner: NativeGameplay, private val start: Start) {
    var submissions = 0
        private set
    var enumerations = 0
        private set

    fun offers(state: GameState): List<LegalAction> {
        if (state.gameOver || state.pendingDecision != null || state.priorityPlayerId == null) return emptyList()
        enumerations++
        return runner.rootOffers(start.copy(state = state))
    }

    fun submit(path: LocalPath, action: GameAction): LocalPath {
        check(path.rows.size < localDepth)
        submissions++
        val state = path.state
        val result = runner.execute(state, action)
        val row = StepRecord(state.turnNumber, state.step, "Local native submission", null, null, 0.0, action,
            result.outcome, result.events)
        return LocalPath(result.state, path.rows + row)
    }

    fun settle(path: LocalPath): LocalPath {
        var current = path
        while (!current.rejected && current.rows.size < localDepth && current.state.stack.isNotEmpty() &&
            !current.state.gameOver && current.state.pendingDecision == null) {
            val actor = current.state.priorityPlayerId ?: break
            current = submit(current, PassPriority(actor))
        }
        return current
    }
}

private fun localSpend(state: GameState, offers: List<LegalAction>, resource: EntityId): SpendChoice? {
    val mana = offers.firstNotNullOfOrNull {
        (it.action as? ActivateAbility)?.takeIf { ability ->
            it.affordable && it.isManaAbility && !it.requiresManaColorChoice && ability.sourceId == resource
        }
    } ?: return null
    val pass = offers.firstNotNullOfOrNull { it.action as? PassPriority } ?: return null
    val damage = offers.flatMap { offer ->
        val action = offer.action as? ActivateAbility ?: return@flatMap emptyList()
        val cost = offer.additionalCostInfo ?: return@flatMap emptyList()
        if (!offer.affordable || state.cardName(action.sourceId) != "Goblin Bombardment" ||
            cost.sacrificeCount != 1 || resource !in cost.validSacrificeTargets
        ) return@flatMap emptyList()
        NativeSampling.targets(state, offer).orEmpty().map {
            action.copy(targets = it, costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(resource)))
        }
    }
    return SpendChoice(mana, damage, pass).takeIf { damage.isNotEmpty() }
}

private fun plainCasts(state: GameState, offers: List<LegalAction>): List<CastSpell> =
    offers.flatMap { offer ->
        val cast = offer.action as? CastSpell ?: return@flatMap emptyList()
        if (state.logicalZone(cast.cardId)?.zoneType != Zone.HAND || offer.additionalCostInfo != null ||
            offer.targetRequirements != null || offer.hasXCost || offer.modalEnumeration != null ||
            offer.hasConvoke || offer.hasDelve || offer.hasTapForGeneric || offer.hasHarmonize ||
            offer.tapForPower || offer.requiresForage || offer.requiresDamageDistribution || offer.maxAdditionalManaForCounters != null
        ) return@flatMap emptyList()
        NativeSampling.targets(state, offer).orEmpty().map { cast.copy(targets = it) }
    }.distinct()

@Serializable
private data class LocalEvidence(
    val name: String, val actions: List<GameAction>, val result: String, val digest: String,
    val damage: List<String>, val fizzles: List<String>, val sacrificed: Boolean, val retained: Boolean,
    val mana: Int, val casts: List<String>, val spending: List<String>, val resolutions: List<String>,
    val arrivals: List<String>, val deaths: List<String>
)

private fun evidence(name: String, path: LocalPath, root: GameState, resource: EntityId): LocalEvidence {
    val events = path.events
    val initial = checkNotNull(root.objectRef(resource))
    val spent = events.filterIsInstance<SpellCastEvent>().filter { resource in it.spentManaSourceIds }
    return LocalEvidence(name, path.rows.mapNotNull(StepRecord::submission),
        when {
            path.rejected -> path.rows.last().outcome.toString()
            path.state.gameOver -> "TERMINAL"
            path.state.pendingDecision != null -> "PENDING ${path.state.pendingDecision?.kind()}"
            path.state.stack.isNotEmpty() -> "STACK_OPEN"
            else -> "BOUNDARY"
        }, stateDigest(path.state), events.filterIsInstance<DamageDealtEvent>().map {
            "${it.sourceId}->${it.targetId} ${it.amount} ${it.targetName}"
        }, events.filterIsInstance<AbilityFizzledEvent>().map { it.reason } +
            events.filterIsInstance<SpellFizzledEvent>().map { it.reason },
        events.filterIsInstance<ZoneChangeEvent>().any { it.oldObject == initial && it.wasSacrificed },
        path.state.isCurrentObject(initial),
        events.filterIsInstance<ManaAddedEvent>().filter { it.sourceId == resource }.sumOf { it.total },
        events.filterIsInstance<SpellCastEvent>().map { "${it.cardName} ${it.spellEntityId}" },
        spent.map { "${it.cardName} ${it.spellEntityId}" },
        events.filterIsInstance<ResolvedEvent>().map { "${it.name} ${it.entityId}" },
        events.filterIsInstance<ZoneChangeEvent>().filter { it.toZone == Zone.BATTLEFIELD }
            .map { "${it.entityName} ${it.entityId}" },
        events.filterIsInstance<ZoneChangeEvent>().filter { it.isBattlefieldDeparture && it.toZone == Zone.GRAVEYARD }
            .map { "${it.entityName} ${it.entityId}" })
}

@Serializable
private data class CoverageRoot(
    val seed: Long, val policy: Long, val prefix: Int, val turn: Int, val step: Step, val resource: EntityId,
    val rootDigest: String, val unchangedDigest: String, val localSubmissions: Int, val enumerations: Int,
    val localNanos: Long, val sampledNanos: Long, val replayNanos: Long, val sampledSubmissions: Int,
    val sampledOfferWindows: Int, val targetOffers: Int, val castsBefore: Int, val castsAfter: Int,
    val affordableCastsBefore: Int, val affordableCastsAfter: Int, val castCandidatesOmitted: Int,
    val systematic: List<LocalEvidence>, val sampled: List<LocalEvidence>, val sampleStops: Map<String, Int>
)

private data class StudyRoot(val prefix: Int, val resource: EntityId, val start: Start, val uninterrupted: Trajectory)
private data class HistoricalRoot(val seed: Long, val policy: Long, val prefix: Int, val digest: String, val resource: EntityId,
    val originalDamage: ActivateAbility)

class LocalResourceCoverageTest : FunSpec({
    val catalog by lazy { Catalog() }
    val request = slotPopulation("Carrier Thrall")
    val runner by lazy {
        NativeGameplay(nativeResearchServices(gameplayDefinitions(catalog, request)), request,
            expandedCompletions = true, deferFailedAutoPay = true)
    }

    fun explore(seed: Long, policy: Long, select: ((Start, GameState, List<LegalAction>, Int) -> Unit)? = null): Pair<Start, Trajectory> {
        val start = runner.start(seed)
        val c = runner.checkpoint(start, policy, GameplayMetrics(), retain = true, branchable = true)
        val path = runner.advance(c, request.turns, Long.MAX_VALUE, GameplayMetrics(),
            observeOffers = { state, offers -> select?.invoke(start, state, offers, c.submissions) })
        return start to path
    }

    test("systematic local coverage and matched native sampling retain identical roots and source-linked outcomes") {
        if (System.getenv("MODEL_C_LOCAL_RESOURCE") != "1") return@test
        val fixture = Path.of(System.getProperty("assistant.projectRoot"),
            "docs/evidence/model-c/competing-resource-uses-receipt.json")
        val prior = Json.parseToJsonElement(Files.readString(fixture)).jsonObject.getValue("competingRoots").jsonArray
        val historical = prior.map { entry ->
            val o = entry.jsonObject
            val proposals = o.getValue("proposals").jsonArray
            HistoricalRoot(o.getValue("engineSeed").jsonPrimitive.long, o.getValue("policySeed").jsonPrimitive.long,
                o.getValue("prefix").jsonPrimitive.int, o.getValue("digest").jsonPrimitive.content,
                (labNativeJson.decodeFromJsonElement<GameAction>(proposals[0]) as ActivateAbility).sourceId,
                labNativeJson.decodeFromJsonElement<GameAction>(proposals[1]) as ActivateAbility)
        }.filter { it.seed in listOf(362020L, 362021L) }
        historical.size shouldBe 2

        fun compare(seed: Long, policy: Long, selected: StudyRoot, frozen: HistoricalRoot? = null) {
            val (prefix, resource, start, uninterrupted) = selected
            val root = runner.checkpoint(start, policy, GameplayMetrics(), retain = true, branchable = true)
            val prefixPath = runner.advance(root, request.turns, Long.MAX_VALUE, GameplayMetrics(),
                checkpointAfterSubmissions = prefix)
            prefixPath.stop shouldBe "DECISION_CHECKPOINT"
            val digest = stateDigest(root.state)
            if (frozen != null) digest shouldBe frozen.digest
            val unchanged = runner.advance(root.fork(), request.turns, Long.MAX_VALUE, GameplayMetrics())
            unchanged.steps shouldBe uninterrupted.steps
            stateDigest(unchanged.state) shouldBe stateDigest(uninterrupted.state)
            val local = LocalNative(runner, start)
            val path = LocalPath(root.state)
            val localStart = System.nanoTime()
            val offers = local.offers(root.state)
            val choices = checkNotNull(localSpend(root.state, offers, resource))
            val referenceDamage = frozen?.originalDamage ?: choices.damage.first()
            check(referenceDamage in choices.damage)
            val mana = local.submit(path, choices.mana)
            check(!mana.rejected && mana.events.filterIsInstance<ManaAddedEvent>().single { it.sourceId == resource }.total == 1)
            val before = plainCasts(root.state, offers)
            val afterOffers = local.offers(mana.state)
            val after = plainCasts(mana.state, afterOffers)
            val union = (before + after).distinct()
            val systematic = buildList {
                add("mana" to mana)
                add("pass" to local.submit(path, choices.pass))
                choices.damage.forEach { action -> add("damage" to local.settle(local.submit(path, action))) }
                for (cast in union.take(castCap)) {
                    add("retained-cast" to local.settle(local.submit(path, cast)))
                    add("mana-cast" to local.settle(local.submit(mana, cast)))
                }
            }
            val localNanos = System.nanoTime() - localStart
            val sampleStart = System.nanoTime()
            var used = 0
            var trials = 0
            val sampled = mutableListOf<Pair<String, LocalPath>>()
            val sampleReplays = mutableListOf<Triple<Int, Long, Trajectory>>()
            val stops = sortedMapOf<String, Int>()
            val baseline = listOf("mana" to choices.mana, "damage" to referenceDamage, "pass" to choices.pass)
            while (used < local.submissions) {
                val (label, action) = baseline[trials % baseline.size]
                val available = minOf(localDepth, local.submissions - used)
                val suffix = 476000L + trials
                val branch = root.fork(suffix)
                val result = runner.advance(branch, request.turns, Long.MAX_VALUE, GameplayMetrics(), firstSubmission = action,
                    checkpointAfterSubmissions = prefix + available)
                result.steps.take(prefix) shouldBe root.records
                val rows = result.steps.drop(prefix)
                val submitted = rows.count { it.submission != null }
                check(submitted > 0)
                used += submitted
                trials++
                stops.count(result.stop)
                sampled += label to LocalPath(result.state, rows)
                if (trials <= baseline.size) sampleReplays += Triple(trials, suffix, result)
            }
            val sampledNanos = System.nanoTime() - sampleStart
            val replayStart = System.nanoTime()
            for ((trial, suffix, result) in sampleReplays) {
                runner.trace(start, result, trial, seed, policy, prefix, BranchLineage(trial, suffix)).replayed shouldBe true
            }
            // Each local leaf retains its full native action history, including failed and self-invalidating paths.
            systematic.forEachIndexed { i, (_, leaf) ->
                val result = prefixPath.copy(stop = "LOCAL_BOUNDARY", state = leaf.state, steps = root.records + leaf.rows)
                runner.trace(start, result, i, seed, policy, prefix, BranchLineage(i, null)).replayed shouldBe true
            }
            stateDigest(root.state) shouldBe digest
            runner.trace(start, unchanged, 0, seed, policy, prefix).replayed shouldBe true
            val replayNanos = System.nanoTime() - replayStart
            println("LOCAL_ROOT " + Json.encodeToString(CoverageRoot(seed, policy, prefix, root.state.turnNumber, root.state.step,
                resource, digest, stateDigest(unchanged.state), local.submissions, local.enumerations, localNanos, sampledNanos,
                replayNanos, used, sampled.sumOf { (_, leaf) -> leaf.rows.count { it.offers != null } },
                choices.damage.size, before.size, after.size, plainCasts(root.state, offers.filter { it.affordable }).size,
                plainCasts(mana.state, afterOffers.filter { it.affordable }).size, (union.size - castCap).coerceAtLeast(0),
                systematic.map { (label, leaf) -> evidence(label, leaf, root.state, resource) },
                sampled.map { (label, leaf) -> evidence(label, leaf, root.state, resource) }, stops)))
        }

        for (frozen in historical) {
            val (start, scan) = explore(frozen.seed, frozen.policy)
            compare(frozen.seed, frozen.policy, StudyRoot(frozen.prefix, frozen.resource, start, scan), frozen)
        }
        var screened = 0
        var screenedSubmissions = 0
        var screeningProbes = 0
        var found = false
        var screeningNanos = 0L
        for (seed in 382000L..382023L) {
            val policy = seed + 10_000
            var root: Pair<Int, EntityId>? = null
            val scanStarted = System.nanoTime()
            val (start, scan) = explore(seed, policy) { opening, state, offers, prefix ->
                if (root == null && state.stack.isEmpty() && state.priorityPlayerId == state.activePlayerId &&
                    state.priorityPlayerId == opening.players.first() &&
                    state.step in listOf(Step.PRECOMBAT_MAIN, Step.POSTCOMBAT_MAIN)) {
                    val actor = checkNotNull(state.priorityPlayerId)
                    for (id in state.controlledBattlefield(actor).filter { state.cardName(it) == "Eldrazi Scion Token" }.take(2)) {
                        val option = localSpend(state, offers, id) ?: continue
                        val probe = LocalNative(runner, opening)
                        val minted = probe.submit(LocalPath(state), option.mana)
                        if (!minted.rejected && minted.events.filterIsInstance<ManaAddedEvent>().any { it.sourceId == id } &&
                            plainCasts(minted.state, probe.offers(minted.state)).take(castCap).any { cast ->
                                probe.submit(minted, cast).events.filterIsInstance<SpellCastEvent>()
                                    .any { id in it.spentManaSourceIds }
                            }
                        ) root = prefix to id
                        screeningProbes += probe.submissions
                        if (root != null) break
                    }
                }
            }
            screeningNanos += System.nanoTime() - scanStarted
            screened++
            screenedSubmissions += scan.steps.count { it.submission != null }
            println("LOCAL_SCAN $seed ${scan.stop} ${scan.failure} ${root?.first}")
            if (root != null) {
                val (p, id) = checkNotNull(root)
                compare(seed, policy, StudyRoot(p, id, start, scan))
                found = true
                break
            }
        }
        println("LOCAL_BUDGET starts=$screened screeningSubmissions=$screenedSubmissions probes=$screeningProbes screeningNanos=$screeningNanos found=$found")
    }

    test("prepared extra land separates mana substitution from enabling the natural cast") {
        if (System.getenv("MODEL_C_LOCAL_RESOURCE") != "1") return@test
        val seed = 382004L
        val policy = 392004L
        val start = runner.start(seed)
        val cursor = runner.checkpoint(start, policy, GameplayMetrics(), retain = true)
        val natural = runner.advance(cursor, request.turns, Long.MAX_VALUE, GameplayMetrics(), checkpointAfterSubmissions = 244).state
        val actor = start.players.first()
        val scion = EntityId("e60")
        val naturalDigest = stateDigest(natural)
        val library = ZoneKey(actor, Zone.LIBRARY)
        val land = natural.getZone(library).first { natural.cardName(it) == "Mountain" }
        // Artificial provisioning. The same prepared state is the immutable root of both controls.
        val prepared = natural.moveToZone(land, library, ZoneKey(actor, Zone.BATTLEFIELD))
        val preparedDigest = stateDigest(prepared)
        val local = LocalNative(runner, start)
        val offers = local.offers(prepared)
        val spend = checkNotNull(localSpend(prepared, offers, scion))
        val spell = plainCasts(prepared, offers).single { it.cardId == EntityId("e28") }
        val root = LocalPath(prepared)
        val retained = local.settle(local.submit(root, spell))
        val consumed = local.settle(local.submit(local.submit(root, spend.mana), spell))
        val retainedReceipt = evidence("retained-cast", retained, prepared, scion)
        val consumedReceipt = evidence("mana-cast", consumed, prepared, scion)
        val establishedCard = "Goblin Bombardment e28"
        retainedReceipt.arrivals shouldBe listOf(establishedCard)
        consumedReceipt.arrivals shouldBe listOf(establishedCard)
        retainedReceipt.retained shouldBe true
        consumedReceipt.sacrificed shouldBe true
        retainedReceipt.spending shouldBe emptyList()
        consumedReceipt.spending shouldBe listOf(establishedCard)
        val taps = listOf(retained, consumed).map { leaf ->
            leaf.events.filterIsInstance<TappedEvent>().map { it.entityId.value }
        }
        taps.first().size - taps.last().size shouldBe 1
        retained.state.getEntity(land)?.has<TappedComponent>() shouldBe true
        consumed.state.getEntity(land)?.has<TappedComponent>() shouldBe false
        // Re-execute the exact submissions from the same prepared state to confirm isolated native replay.
        for (leaf in listOf(retained, consumed)) {
            val replay = leaf.rows.mapNotNull(StepRecord::submission).fold(root, local::submit)
            replay.rows shouldBe leaf.rows
            stateDigest(replay.state) shouldBe stateDigest(leaf.state)
        }
        stateDigest(natural) shouldBe naturalDigest
        stateDigest(prepared) shouldBe preparedDigest
        val pool = prepared.getEntity(actor)?.get<ManaPoolComponent>()
        println("LOCAL_PREPARED $seed/$policy prefix=244 addedMountain=${land.value} root=$preparedDigest redInPool=${pool?.red} taps=$taps " +
            Json.encodeToString(listOf(retainedReceipt, consumedReceipt)))
    }
})
