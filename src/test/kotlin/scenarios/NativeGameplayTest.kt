package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.registry.CardRegistry
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.ZoneKey
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.core.Zone
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.research.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random
import io.kotest.core.spec.style.FunSpec
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe

class NativeGameplayTest : FunSpec({
    val catalog by lazy { Catalog() }
    fun request(burn: String, prepared: Boolean = true, actions: Int = 360, turns: Int = 1): GameplayRequest {
        val seat = listOf(burn, "Evolving Wilds", "Mogg Fanatic") + List(9) { "Mountain" }
        return GameplayRequest(listOf(seat, List(12) { "Mountain" }), actions = actions, turns = turns, prepared = prepared)
    }
    fun runner(request: GameplayRequest): NativeGameplay {
        val registry = CardRegistry().apply { register(request.decks.flatten().distinct().map { catalog.registry.requireCard(it) }) }
        return NativeGameplay(EngineServices(registry), request)
    }

    fun deckFixture(name: String): GameplayRequest {
        val path = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/$name.json")
        return Json.decodeFromString(Files.readString(path))
    }

    test("comparative expenditure counts accepted resource events in the supplied native window") {
        val player = com.wingedsheep.sdk.model.EntityId("focal")
        val opponent = com.wingedsheep.sdk.model.EntityId("opponent")
        val source = com.wingedsheep.sdk.model.EntityId("land")
        fun row(actor: com.wingedsheep.sdk.model.EntityId, amount: Int) = StepRecord(1, Step.PRECOMBAT_MAIN,
            "native resource fixture", null, null, 0.0, PassPriority(actor), Outcome.Done,
            listOf(ManaSpentEvent(actor, "recorded payment", red = amount)))
        val prefix = row(player, 5)
        val payment = row(player, 3)
        val opposingPayment = row(opponent, 1)
        val land = payment.copy(events = listOf(LandPlayedEvent(source, player, Zone.HAND)))
        val longerTail = row(player, 7)
        val records = listOf(prefix, payment, opposingPayment, land, longerTail)
        windowResources(player, records.drop(1).take(3)) shouldBe WindowResources(3, 0, 0, 1)
        windowResources(player, records.drop(1)) shouldBe WindowResources(10, 0, 0, 1)
    }

    test("paired incidence retains uncertainty when no sampled starts disagree") {
        val estimated = binaryPairDifference(24, 0, 0)
        estimated.rateDifference shouldBe 0.0
        val interval = checkNotNull(estimated.conservative95)
        check(interval.first() < 0.0 && interval.last() > 0.0)
        interval.first() shouldBe -interval.last()
        binaryPairDifference(0, 0, 0).conservative95 shouldBe null
    }

    test("native mana-source completion uses only offered auto-payment and decline") {
        val player = com.wingedsheep.sdk.model.EntityId("payer")
        val source = com.wingedsheep.sdk.model.EntityId("source")
        val question = SelectManaSourcesDecision("payment", player, "Pay", DecisionContext(),
            emptyList(), "{R}", listOf(source))
        fun answer(decision: SelectManaSourcesDecision, enabled: Boolean = true) =
            NativeSampling.decision(decision, Random(1), nativeManaPayment = enabled).action
        answer(question, enabled = false) shouldBe null
        answer(question) shouldBe SubmitDecision(player, ManaSourcesSelectedResponse("payment", autoPay = true))
        val noSuggestion = question.copy(autoPaySuggestion = emptyList())
        answer(noSuggestion) shouldBe null
        answer(noSuggestion.copy(autoPaySucceeds = true)) shouldBe
            SubmitDecision(player, ManaSourcesSelectedResponse("payment", autoPay = true))
        answer(noSuggestion.copy(requiredCost = "{0}")) shouldBe
            SubmitDecision(player, ManaSourcesSelectedResponse("payment", autoPay = true))
        answer(noSuggestion.copy(canDecline = true)) shouldBe
            SubmitDecision(player, ManaSourcesSelectedResponse("payment", declined = true))
    }

    test("shared replay verifies the same native records and rejects corrupt endpoints and fork boundaries") {
        val request = request("Shock", prepared = false, turns = 4)
        val native = runner(request)
        val start = native.start(617)
        val prefix = native.checkpoint(start, 3000, GameplayMetrics(), retain = true)
        native.advance(prefix, request.turns, Long.MAX_VALUE, GameplayMetrics(),
            checkpointAfterSubmissions = 6).stop shouldBe "DECISION_CHECKPOINT"
        val boundary = stateDigest(prefix.state)
        val outcomes = (4L..5L).map { seed ->
            val cursor = prefix.fork(seed)
            native.advance(cursor, request.turns, Long.MAX_VALUE, GameplayMetrics(), checkpointAfterSubmissions = 18)
        }
        val witnesses = outcomes.map { NativeReplayWitness(it, 6, boundary) }
        for ((index, outcome) in outcomes.withIndex()) native.trace(start, outcome, index, 617, 3000).replayed shouldBe true
        check(native.verifyReplayBatch(start, 617, witnesses) <= 30)
        shouldThrow<IllegalStateException> {
            native.verifyReplayBatch(start, 617, witnesses + witnesses.first().copy(checkpointDigest = stateDigest(start.state)))
        }
        shouldThrow<IllegalStateException> {
            val bad = outcomes.first().copy(state = start.state)
            native.verifyReplayBatch(start, 617, witnesses + NativeReplayWitness(bad, 6, boundary))
        }
        shouldThrow<IllegalStateException> {
            val good = outcomes.first()
            val corrupt = good.steps.toMutableList().apply { this[6] = this[6].copy(outcome = null) }
            native.verifyReplayBatch(start, 617, witnesses + NativeReplayWitness(good.copy(steps = corrupt), 6, boundary))
        }
    }

    test("native preferences keep both original and replacement submissions in reach") {
        val native = runner(request("Shock"))
        val start = native.start(617)
        val root = start.state
        val offers = native.rootOffers(start).filter { it.affordable }
        val sacrifice = offers.single { it.additionalCostType == "SacrificeSelf" && it.requiresTargets }
        val template = sacrifice.action as ActivateAbility
        val self = template.copy(targets = listOf(ChosenTarget.Permanent(template.sourceId)))
        val pass = offers.single { it.action is PassPriority }
        for ((preference, offer, original) in listOf(
            Triple(SamplingPreference.PAYMENT_AWARE_TARGET, sacrifice, self),
            Triple(SamplingPreference.PRIORITY_RETRY, pass, pass.action)
        )) {
            val candidates = (0..31).map { seed -> preference.retry(root, offer, Proposal(original), offers,
                Random(seed), GameplayMetrics())?.proposal?.action }
            candidates.any { it == null } shouldBe true
            candidates.any { it != null } shouldBe true
            candidates.filterNotNull().forEach { action ->
                (action != original) shouldBe true
                native.execute(root, action).error shouldBe null
                if (preference == SamplingPreference.PAYMENT_AWARE_TARGET) {
                    val replacement = action as ActivateAbility
                    replacement.sourceId shouldBe template.sourceId
                    (replacement.targets.single() != ChosenTarget.Permanent(template.sourceId)) shouldBe true
                }
            }
        }
        native.execute(root, self).error shouldBe null
    }

    test("guided native sequences replay and retain the replaced proposal") {
        val fixture = deckFixture("shock").copy(turns = 8, preference = SamplingPreference.PRIORITY_RETRY)
        val native = runner(fixture)
        val start = native.start(10_000)
        val metrics = GameplayMetrics()
        val trajectory = native.explore(start, 20_000, Long.MAX_VALUE, metrics, true)
        val again = native.explore(start, 20_000, Long.MAX_VALUE, GameplayMetrics(), true)
        trajectory.steps shouldBe again.steps
        val replacements = trajectory.steps.filter { it.originalProposal != null }
        (replacements.size > 0) shouldBe true
        metrics.preferenceChanges shouldBe replacements.size
        replacements.all { it.originalProposal is PassPriority && it.submission !is PassPriority } shouldBe true
        native.trace(start, trajectory, 0, 10_000, 20_000).replayed shouldBe true
    }

    test("native control branches isolate objects, emitted events and randomness") {
        for ((burn, expectedLife) in listOf("Shock" to 1, "Lightning Bolt" to 0)) {
            val runner = runner(request(burn))
            val start = runner.start(617)
            val before = stateDigest(start.state)
            val initial = enumerateControl(runner, start)
            initial.all { it.error == null } shouldBe true
            initial.any { it.action is PassPriority } shouldBe true
            initial.any { branch ->
                branch.action is CastSpell && branch.life.last() == expectedLife &&
                    branch.events.any { it is DamageDealtEvent && it.targetId == start.players.last() }
            } shouldBe true
            val search = initial.filter { it.response is SubmitDecision }
            search.size shouldBe 9
            search.any { it.rng != start.state.rng.state } shouldBe true
            search.map { it.finalStateSha256 }.distinct().size shouldBe search.size
            stateDigest(start.state) shouldBe before
            enumerateControl(runner, start) shouldBe initial
        }
    }

    test("independently initialized runs agree and recorded native submissions replay") {
        val runner = runner(request("Shock", prepared = false, turns = 3))
        fun trial(): Pair<Start, Trajectory> {
            val start = runner.start(10_000)
            return start to runner.explore(start, 20_000, Long.MAX_VALUE, GameplayMetrics(), true)
        }
        val (first, expected) = trial()
        val (second, actual) = trial()
        stateDigest(second.state) shouldBe stateDigest(first.state)
        actual.steps shouldBe expected.steps
        actual.stop shouldBe "TURN_LIMIT"
        runner.trace(second, actual, 0, 10_000, 20_000).replayed shouldBe true
        actual.steps.any { it.events.isNotEmpty() } shouldBe true
    }

    test("action and elapsed limits stop at transaction boundaries") {
        val runner = runner(request("Shock", actions = 1))
        val start = runner.start(617)
        val actions = runner.explore(start, 809, Long.MAX_VALUE, GameplayMetrics(), true)
        actions.stop shouldBe "ACTION_LIMIT"
        actions.steps.size shouldBe 1
        val time = runner.explore(start, 809, 0, GameplayMetrics(), true)
        time.stop shouldBe "TIME_LIMIT"
        time.steps.size shouldBe 0
        time.state shouldBe start.state
    }

    test("faster native offers preserve choices, responses, priority and random streams") {
        for ((baseline, efficient) in listOf(
            GameplayVariant.REFERENCE to GameplayVariant.EFFICIENCY,
            GameplayVariant.COVERAGE to GameplayVariant.COMBINED
        )) {
            val fixture = deckFixture("shock")
            val reference = runner(fixture.copy(variant = baseline))
            val fast = runner(fixture.copy(variant = efficient, auditOffers = true))
            val metrics = GameplayMetrics()
            for (sample in 0..3) {
                val engineSeed = fixture.engineSeed + sample
                val policySeed = fixture.policySeed + sample
                val root = reference.start(engineSeed)
                val fastRoot = fast.start(engineSeed)
                stateDigest(root.state) shouldBe stateDigest(fastRoot.state)
                val expected = reference.explore(root, policySeed, Long.MAX_VALUE, GameplayMetrics(), true)
                val actual = fast.explore(fastRoot, policySeed, Long.MAX_VALUE, metrics, true)
                actual.steps shouldBe expected.steps
                actual.stop shouldBe expected.stop
                actual.policyMarker shouldBe expected.policyMarker
                actual.state.rng shouldBe expected.state.rng
                stateDigest(actual.state) shouldBe stateDigest(expected.state)
                var referenceState = root.state
                var fastState = fastRoot.state
                for (step in actual.steps) {
                    val action = step.submission ?: break
                    referenceState = reference.execute(referenceState, action).state
                    fastState = fast.execute(fastState, action).state
                    fastState shouldBe referenceState
                }
            }
            (metrics.auditedStackWindows > 0) shouldBe true
            (metrics.nativeAutoPassWithAlternatives > 0) shouldBe true
        }
    }

    test("native trample prompt admits every full legal split including overassignment") {
        val fixture = deckFixture("shock")
        val baseline = runner(fixture)
        val start = baseline.start(fixture.engineSeed)
        val reference = baseline.explore(start, fixture.policySeed, Long.MAX_VALUE, GameplayMetrics(), true)
        reference.stop shouldBe "UNSUPPORTED_DECISION"
        val root = reference.state
        val decision = root.pendingDecision as CombatResolutionDecision
        val drain = decision.edges.single { it.isTrampleDrain }
        val blocker = decision.edges.single { it.sourceId == drain.sourceId && it.id != drain.id }
        val branches = baseline.combatChoices(root, decision)
        branches.map { (it.response as CombatResolutionResponse).edges.single { it.edgeId == drain.id }.amount } shouldBe
            listOf(0, 1, 2)
        val original = stateDigest(root)
        for ((overflow, action) in branches.withIndex()) {
            val result = baseline.execute(root, action)
            result.error shouldBe null
            result.state.life(drain.targetId) shouldBe root.life(drain.targetId) - overflow
            result.events.filterIsInstance<DamageDealtEvent>().single { it.targetId == blocker.targetId }.amount shouldBe 3 - overflow
            stateDigest(root) shouldBe original
        }
        val illegal = SubmitDecision(decision.playerId, CombatResolutionResponse(decision.id,
            listOf(DamageEdgeAmount(blocker.id, 0), DamageEdgeAmount(drain.id, 3))))
        (baseline.execute(root, illegal).outcome is Outcome.Rejected) shouldBe true
        combatProposals(decision.copy(firstStrike = true)) { true }.isEmpty() shouldBe true
        combatProposals(decision.copy(coChooserId = drain.targetId)) { true }.isEmpty() shouldBe true
        val sampled = (0..30).map { branches.pick(Random(it)) }.toSet()
        sampled shouldBe branches.toSet()

        val coverage = runner(fixture.copy(variant = GameplayVariant.COVERAGE))
        val actual = coverage.explore(start, fixture.policySeed, Long.MAX_VALUE, GameplayMetrics(), true)
        actual.steps.take(reference.steps.size - 1) shouldBe reference.steps.dropLast(1)
        (actual.steps[reference.steps.lastIndex].submission in branches) shouldBe true
        actual.stop shouldBe "TURN_LIMIT"
        coverage.trace(start, actual, 0, fixture.engineSeed, fixture.policySeed).replayed shouldBe true
    }

    test("ordinary two-blocker assignments preserve the two surviving-blocker alternatives") {
        val fixture = deckFixture("shock").copy(variant = GameplayVariant.COMBINED)
        val baseline = runner(fixture)
        val start = baseline.start(10_061)
        val reference = baseline.explore(start, 20_061, Long.MAX_VALUE, GameplayMetrics(), true)
        reference.stop shouldBe "UNSUPPORTED_DECISION"
        val root = reference.state
        val decision = root.pendingDecision as CombatResolutionDecision
        baseline.combatChoices(root, decision).isEmpty() shouldBe true
        decision.context.sourceName shouldBe "Raging Goblin"
        val native = runner(fixture.copy(variant = GameplayVariant.EXTENDED))
        val branches = native.combatChoices(root, decision)
        branches.size shouldBe 2
        val blockers = decision.edges.map { it.targetId }.toSet()
        blockers.size shouldBe 2
        val original = stateDigest(root)
        val surviving = branches.map { branch ->
            val result = native.execute(root, branch)
            result.error shouldBe null
            val target = result.events.filterIsInstance<DamageDealtEvent>()
                .single { it.sourceId == decision.context.sourceId }.targetId
            val alive = blockers.intersect(result.state.getBattlefield().toSet()).single()
            alive shouldBe (blockers - target).single()
            stateDigest(root) shouldBe original
            alive
        }
        surviving.toSet() shouldBe blockers
        val actual = native.explore(start, 20_061, Long.MAX_VALUE, GameplayMetrics(), true)
        actual.steps.take(reference.steps.size - 1) shouldBe reference.steps.dropLast(1)
        (actual.steps[reference.steps.lastIndex].submission in branches) shouldBe true
        native.trace(start, actual, 0, 10_061, 20_061).replayed shouldBe true
    }

    test("Impact Tremors observes the Instigator and its token as separate arrivals") {
        for (enchantment in listOf("Goblin Oriflamme", "Impact Tremors")) {
            for (creature in listOf("Goblin Piker", "Goblin Instigator")) {
                val fixture = GameplayRequest(listOf(listOf(enchantment, creature) + List(8) { "Mountain" },
                    List(10) { "Mountain" }))
                val native = runner(fixture)
                val start = native.start(617)
                val (player, opponent) = start.players
                var state = start.state.copy(activePlayerId = player, priorityPlayerId = player,
                    phase = Step.PRECOMBAT_MAIN.phase, step = Step.PRECOMBAT_MAIN)
                fun place(name: String, zone: Zone) = state.entities.keys.first {
                    state.cardName(it) == name && state.logicalZone(it)?.let { location ->
                        location in listOf(ZoneKey(player, Zone.HAND), ZoneKey(player, Zone.LIBRARY))
                    } == true
                }.also { id ->
                    val from = checkNotNull(state.logicalZone(id))
                    val to = ZoneKey(player, zone)
                    if (from != to) state = state.moveToZone(id, from, to)
                }
                repeat(2) { place("Mountain", Zone.BATTLEFIELD) }
                place(enchantment, Zone.BATTLEFIELD)
                val spell = place(creature, Zone.HAND)
                val events = mutableListOf<GameEvent>()
                fun submit(action: GameAction) {
                    val result = native.execute(state, action)
                    result.error shouldBe null
                    events.addAll(result.events)
                    state = result.state
                }
                submit(CastSpell(player, spell))
                repeat(24) {
                    val pending = state.pendingDecision
                    if (pending is OrderTriggersDecision) {
                        submit(SubmitDecision(pending.playerId, TriggerOrderResponse(pending.id, pending.triggers.indices.toList())))
                    } else if (state.stack.isNotEmpty() && pending == null) {
                        submit(PassPriority(checkNotNull(state.priorityPlayerId)))
                    }
                }
                state.pendingDecision shouldBe null
                state.stack.isEmpty() shouldBe true
                events.filterIsInstance<ZoneChangeEvent>().count {
                    it.entityName == "Goblin Token" && it.toZone == Zone.BATTLEFIELD
                } shouldBe if (creature == "Goblin Instigator") 1 else 0
                val damage = events.filterIsInstance<DamageDealtEvent>()
                    .filter { it.sourceName == "Impact Tremors" && it.targetId == opponent }
                val expected = if (enchantment != "Impact Tremors") 0 else if (creature == "Goblin Instigator") 2 else 1
                damage.map { it.amount } shouldBe List(expected) { 1 }
                state.life(opponent) shouldBe 20 - expected
            }
        }
    }

    test("continuation reproduces uninterrupted play, including observations, RNG and spent actions") {
        val path = Path.of(System.getProperty("assistant.projectRoot"), "docs/evidence/model-c/interaction-populations.json")
        val populations = Json.parseToJsonElement(Files.readString(path)).jsonObject
        val decks = listOf(populations.getValue("seat1").jsonObject.getValue("both"), populations.getValue("opponent"))
            .map { cards -> cards.jsonArray.map { it.jsonPrimitive.content } }
        for (actionLimit in listOf(230, 960)) {
            val fixture = GameplayRequest(decks, turns = 20, actions = actionLimit, recordTrajectories = true,
                variant = GameplayVariant.EXTENDED)
            val native = runner(fixture)
            val root = native.start(30_001)
            val baselineMetrics = GameplayMetrics()
            val expected = native.explore(root, 40_001, Long.MAX_VALUE, baselineMetrics, true)
            val continuationMetrics = GameplayMetrics()
            val cursor = native.checkpoint(root, 40_001, continuationMetrics, true, branchable = true)
            val prefix = native.advance(cursor, 8, Long.MAX_VALUE, continuationMetrics)
            prefix.stop shouldBe "TURN_LIMIT"
            val prefixLength = cursor.submissions
            val prefixDigest = stateDigest(prefix.state)
            native.explore(native.start(31_011), 41_011, Long.MAX_VALUE, GameplayMetrics(), true)
            val child = cursor.fork()
            val result = native.advance(child, 20, Long.MAX_VALUE, continuationMetrics)
            result.stop shouldBe expected.stop
            result.steps shouldBe expected.steps
            result.state shouldBe expected.state
            stateDigest(prefix.state) shouldBe prefixDigest
            stateDigest(result.state) shouldBe stateDigest(expected.state)
            result.state.rng shouldBe expected.state.rng
            child.random.nextLong() shouldBe expected.policyMarker
            result.pathCandidateLog10 shouldBe expected.pathCandidateLog10
            result.observation?.spells shouldBe expected.observation?.spells
            result.observation?.damageSources shouldBe expected.observation?.damageSources
            result.observation?.events shouldBe expected.observation?.events
            continuationMetrics.events shouldBe baselineMetrics.events
            continuationMetrics.submitted shouldBe baselineMetrics.submitted
            if (actionLimit == 230) {
                result.stop shouldBe "ACTION_LIMIT"
                child.submissions shouldBe 230
            }
            native.trace(root, result, 0, 30_001, 40_001, prefixLength).replayed shouldBe true
            stateDigest(cursor.state) shouldBe prefixDigest
            cursor.submissions shouldBe prefixLength
            cursor.observation?.submissions shouldBe prefixLength
            if (actionLimit == 960) {
                fun reseeded(): Trajectory {
                    val fork = cursor.fork(97_001)
                    return native.advance(fork, 20, Long.MAX_VALUE, GameplayMetrics())
                }
                val alternative = reseeded()
                val repeated = reseeded()
                alternative.steps.take(prefixLength) shouldBe prefix.steps
                alternative.steps shouldBe repeated.steps
                (alternative.steps != expected.steps) shouldBe true
                stateDigest(alternative.state) shouldBe stateDigest(repeated.state)
                stateDigest(cursor.state) shouldBe prefixDigest
                stateDigest(child.state) shouldBe stateDigest(expected.state)
                native.trace(root, alternative, 0, 30_001, 40_001, prefixLength,
                    BranchLineage(1, 97_001)).replayed shouldBe true
            }
        }
    }

    test("visible allocation preserves opportunities for checkpoints outside its criterion") {
        val counts = linkedMapOf(0 to 2, 1 to 3, 2 to 1, 3 to 0)
        val framed = ContinuationAllocation(ContinuationRule.VISIBLE_CREATURES, 7, groupSize = 4)
        val random = framed.copy(rule = ContinuationRule.RANDOM)
        for (rule in listOf(framed, random)) {
            val choices = (0L..31L).map { seed ->
                val picked = continuationChoices(rule, counts, 4, Random(seed))
                picked shouldBe continuationChoices(rule, counts, 4, Random(seed))
                picked.size shouldBe 2
                if (rule == framed) picked.any { counts.getValue(it) >= 2 } shouldBe true
                picked
            }
            choices.flatten().toSet() shouldBe counts.keys
        }
    }

    test("substituted token sorceries transfer only when Tremors can observe entry") {
        val quantities = mapOf("Dragon Fodder" to 2, "Krenko's Command" to 2, "Hordeling Outburst" to 3)
        for ((producer, quantity) in quantities) {
            val request = GameplayRequest(listOf(listOf(producer, "Impact Tremors") + List(10) { "Mountain" },
                List(12) { "Mountain" }))
            val native = runner(request)
            val start = native.start(617)
            val (player, opponent) = start.players
            var root = start.state.copy(activePlayerId = player, priorityPlayerId = player,
                phase = Step.PRECOMBAT_MAIN.phase, step = Step.PRECOMBAT_MAIN)
            fun place(name: String, zone: Zone) {
                val id = root.entities.keys.first { root.cardName(it) == name && root.logicalZone(it) in
                    listOf(ZoneKey(player, Zone.HAND), ZoneKey(player, Zone.LIBRARY)) }
                val from = checkNotNull(root.logicalZone(id))
                val to = ZoneKey(player, zone)
                if (from != to) root = root.moveToZone(id, from, to)
            }
            place(producer, Zone.HAND)
            place("Impact Tremors", Zone.HAND)
            repeat(2) { place("Mountain", Zone.BATTLEFIELD) }
            val spell = root.getHand(player).single { root.cardName(it) == producer }
            val offers = native.rootOffers(start.copy(state = root))
            offers.any { (it.action as? CastSpell)?.cardId == spell && it.affordable } shouldBe (quantity == 2)
            repeat(3) { place("Mountain", Zone.BATTLEFIELD) }
            val digest = stateDigest(root)
            val tremors = root.getHand(player).single { root.cardName(it) == "Impact Tremors" }
            for (order in listOf(listOf(tremors, spell), listOf(spell, tremors))) {
                var state = root
                val extract = EntryEvidenceRequest(producer, "Impact Tremors", "Goblin Token")
                val evidence = mutableListOf<GameEvent>()
                var submissions = 0
                fun submit(action: GameAction) {
                    val result = native.execute(state, action)
                    result.error shouldBe null
                    extract.collect(state.turnNumber, ++submissions, result.events)?.events?.let(evidence::addAll)
                    state = result.state
                }
                for (card in order) {
                    submit(CastSpell(player, card))
                    repeat(24) {
                        val pending = state.pendingDecision
                        if (pending is OrderTriggersDecision) {
                            submit(SubmitDecision(pending.playerId, TriggerOrderResponse(pending.id, pending.triggers.indices.toList())))
                        } else if (state.stack.isNotEmpty() && pending == null) {
                            submit(PassPriority(checkNotNull(state.priorityPlayerId)))
                        }
                    }
                    state.pendingDecision shouldBe null
                    state.stack.isEmpty() shouldBe true
                }
                val tokens = evidence.filterIsInstance<ZoneChangeEvent>().filter { it.entityName == "Goblin Token" }
                val triggers = evidence.filterIsInstance<AbilityTriggeredEvent>()
                val resolved = evidence.filterIsInstance<AbilityResolvedEvent>()
                val damage = evidence.filterIsInstance<DamageDealtEvent>().filter { it.targetId == opponent }
                val expected = if (order.first() == tremors) quantity else 0
                tokens.size shouldBe quantity
                triggers.size shouldBe expected
                triggers.map { it.abilityEntityId }.toSet().size shouldBe expected
                resolved.map { it.abilityEntityId }.toSet() shouldBe triggers.map { it.abilityEntityId }.toSet()
                damage.map { it.amount } shouldBe List(expected) { 1 }
                state.life(opponent) shouldBe 20 - expected
                stateDigest(root) shouldBe digest
                println("transfer control producer=$producer first=${root.cardName(order.first())} " +
                    "tokens=${tokens.map { it.entityId }} triggers=${triggers.map { it.abilityEntityId }} " +
                    "damage=${damage.sumOf { it.amount }} digest=${stateDigest(state)}")
            }
        }
    }

    test("an ongoing haste grant makes the newly cast producer's activation available this turn") {
        val producer = "Krenko, Mob Boss"
        val control = "Raid Bombardment"
        val grants = listOf("Fervor", "Mass Hysteria")
        val request = GameplayRequest(listOf(listOf(producer, control, "Goblin Piker", "Impact Tremors") + grants +
            List(8) { "Mountain" }, List(14) { "Mountain" }))
        val native = runner(request)
        val start = native.start(617)
        val (player, opponent) = start.players
        var root = start.state.copy(activePlayerId = player, priorityPlayerId = player,
            phase = Step.PRECOMBAT_MAIN.phase, step = Step.PRECOMBAT_MAIN)
        fun put(state: GameState, name: String, zone: Zone): GameState {
            val id = state.entities.keys.first { state.cardName(it) == name && state.logicalZone(it) in
                listOf(ZoneKey(player, Zone.HAND), ZoneKey(player, Zone.LIBRARY)) }
            val from = checkNotNull(state.logicalZone(id))
            val to = ZoneKey(player, zone)
            return if (from == to) state else state.moveToZone(id, from, to)
        }
        repeat(7) { root = put(root, "Mountain", Zone.BATTLEFIELD) }
        root = put(root, "Goblin Piker", Zone.BATTLEFIELD)
        root = put(root, "Impact Tremors", Zone.BATTLEFIELD)
        root = put(root, producer, Zone.HAND)
        val source = root.getHand(player).single { root.cardName(it) == producer }
        val shared = stateDigest(root)
        for (enabler in listOf(control) + grants) {
            var state = put(root, enabler, Zone.HAND)
            var submissions = 0
            fun submit(action: GameAction) {
                val next = native.execute(state, action)
                next.error shouldBe null
                submissions++
                state = next.state
            }
            fun resolve() {
                repeat(24) {
                    val pending = state.pendingDecision
                    if (pending is OrderTriggersDecision) {
                        submit(SubmitDecision(pending.playerId, TriggerOrderResponse(pending.id, pending.triggers.indices.toList())))
                    } else if (state.stack.isNotEmpty() && pending == null) {
                        submit(PassPriority(checkNotNull(state.priorityPlayerId)))
                    }
                }
                state.pendingDecision shouldBe null
                state.stack.isEmpty() shouldBe true
            }
            submit(CastSpell(player, state.getHand(player).single { state.cardName(it) == enabler }))
            resolve()
            submit(CastSpell(player, source))
            resolve()
            state.turnNumber shouldBe root.turnNumber
            state.projectedState.hasKeyword(source, Keyword.HASTE) shouldBe (enabler in grants)
            val lifeBefore = state.life(opponent)
            val offers = native.rootOffers(start.copy(state = state)).filter { it.affordable }
            val monitor = ProducerOffers()
            monitor.record(state, offers, EntryEvidenceRequest(producer, "Impact Tremors", "Goblin Token",
                includeProducerLifecycle = true, contextPermanent = enabler), submissions)
            val legal = offers.singleOrNull { (it.action as? ActivateAbility)?.sourceId == source }
            (legal != null) shouldBe (enabler in grants)
            if (legal != null) {
                val context = checkNotNull(monitor.activationContexts).single()
                context.sourceId shouldBe source
                context.haste shouldBe true
                context.permanents.map(state::cardName) shouldBe listOf(enabler)
                submit(legal.action)
                resolve()
            } else monitor.activationContexts shouldBe null
            val damage = lifeBefore - state.life(opponent)
            damage shouldBe if (legal == null) 0 else 2
            stateDigest(root) shouldBe shared
            println("enabler control permanent=$enabler turn=${state.turnNumber} source=$source " +
                "affordable=${legal != null} additionalDamage=$damage digest=${stateDigest(state)}")
        }
    }

    test("removing a tapped token producer changes its counted input without deleting the ability") {
        val producer = "Krenko, Mob Boss"
        val request = GameplayRequest(listOf(listOf(producer, "Goblin Piker", "Impact Tremors") + List(9) { "Mountain" },
            listOf("Lightning Bolt") + List(11) { "Mountain" }))
        val native = runner(request)
        val start = native.start(617)
        val (player, opponent) = start.players
        var root = start.state.copy(activePlayerId = player, priorityPlayerId = player,
            phase = Step.PRECOMBAT_MAIN.phase, step = Step.PRECOMBAT_MAIN)
        fun place(name: String, owner: com.wingedsheep.sdk.model.EntityId, zone: Zone) =
            root.entities.keys.first { root.cardName(it) == name && root.logicalZone(it) in
                listOf(ZoneKey(owner, Zone.HAND), ZoneKey(owner, Zone.LIBRARY)) }.also { id ->
                val from = checkNotNull(root.logicalZone(id))
                val to = ZoneKey(owner, zone)
                if (from != to) root = root.moveToZone(id, from, to)
            }
        val krenko = place(producer, player, Zone.BATTLEFIELD)
        place("Goblin Piker", player, Zone.BATTLEFIELD)
        place("Impact Tremors", player, Zone.BATTLEFIELD)
        place("Mountain", opponent, Zone.BATTLEFIELD)
        val bolt = place("Lightning Bolt", opponent, Zone.HAND)
        val activation = native.rootOffers(start.copy(state = root)).single {
            it.affordable && (it.action as? ActivateAbility)?.sourceId == krenko
        }.action
        val activated = native.execute(root, activation)
        activated.error shouldBe null
        val committed = activated.events.filterIsInstance<AbilityActivatedEvent>().single { it.sourceId == krenko }
        committed.costsTap shouldBe true
        val stackId = checkNotNull(committed.abilityEntityId)
        val parent = stateDigest(activated.state)
        val extract = EntryEvidenceRequest(producer, "Impact Tremors", "Goblin Token", includeProducerLifecycle = true)
        for (interrupt in listOf(false, true)) {
            var state = activated.state
            var submissions = 1
            val evidence = checkNotNull(extract.collect(state.turnNumber, submissions, activated.events, state.step)).events.toMutableList()
            fun submit(action: GameAction) {
                val result = native.execute(state, action)
                result.error shouldBe null
                extract.collect(state.turnNumber, ++submissions, result.events, result.state.step)?.events?.let(evidence::addAll)
                state = result.state
            }
            if (interrupt) {
                if (state.priorityPlayerId == player) submit(PassPriority(player))
                val position = start.copy(state = state)
                val probe = ProspectiveInterventionProbe(catalog.registry, opponent, Random(617),
                    setOf(CommitmentTiming.PENDING))
                probe.consider(state, opponent, native.rootOffers(position).filter { it.affordable }, emptyList(),
                    submissions, validate = { native.execute(state, it).error == null },
                    capture = { seed -> native.checkpoint(position, seed, GameplayMetrics(), true) })
                val choice = probe.selected.single().offer
                choice.timing shouldBe CommitmentTiming.PENDING
                choice.pending shouldBe listOf(stackId)
                choice.target shouldBe state.objectRef(krenko)
                choice.cast.cardId shouldBe bolt
                submit(choice.cast)
            }
            repeat(24) {
                val pending = state.pendingDecision
                if (pending is OrderTriggersDecision) {
                    submit(SubmitDecision(pending.playerId, TriggerOrderResponse(pending.id, pending.triggers.indices.toList())))
                } else if (state.stack.isNotEmpty() && pending == null) {
                    submit(PassPriority(checkNotNull(state.priorityPlayerId)))
                }
            }
            state.pendingDecision shouldBe null
            state.stack.isEmpty() shouldBe true
            val expected = if (interrupt) 1 else 2
            val entries = evidence.filterIsInstance<ZoneChangeEvent>().filter { it.entityName == "Goblin Token" }
            val resolution = evidence.filterIsInstance<AbilityResolvedEvent>().single { it.sourceName == producer }
            val triggers = evidence.filterIsInstance<AbilityTriggeredEvent>().filter { it.sourceName == "Impact Tremors" }
            resolution.abilityEntityId shouldBe stackId
            entries.size shouldBe expected
            triggers.mapNotNull { it.abilityEntityId }.toSet().size shouldBe expected
            state.life(opponent) shouldBe 20 - expected
            (krenko in state.controlledBattlefield(player)) shouldBe !interrupt
            stateDigest(activated.state) shouldBe parent
            println("diverse control removed=$interrupt stack=$stackId tokens=${entries.map { it.entityId }} " +
                "triggers=${triggers.map { it.abilityEntityId }} damage=${20 - state.life(opponent)} digest=${stateDigest(state)}")
        }
    }

    test("a named permanent continuation prefers a visible match and keeps an unrestricted slot") {
        val allocation = ContinuationAllocation(ContinuationRule.VISIBLE_PERMANENT, 11, visiblePermanent = "Impact Tremors")
        val public = (0..7).associateWith { if (it == 2) 1 else 0 }
        val selected = (0..31).map { continuationChoices(allocation, public, 8, Random(it)) }
        selected.all { it.size == 2 && 2 in it } shouldBe true
        selected.flatten().toSet() shouldBe public.keys
        val absent = public.mapValues { 0 }
        val random = allocation.copy(rule = ContinuationRule.RANDOM, visiblePermanent = null)
        continuationChoices(allocation, absent, 8, Random(11)) shouldBe continuationChoices(random, absent, 8, Random(11))
    }

    test("a decision probe preserves original native play and isolates explicit siblings") {
        val fixture = deckFixture("shock").copy(turns = 12, actions = 300, recordTrajectories = true,
            variant = GameplayVariant.EXTENDED)
        val native = runner(fixture)
        val start = native.start(10_000)
        val full = native.explore(start, 20_000, Long.MAX_VALUE, GameplayMetrics(), true)
        val root = native.checkpoint(start, 20_000, GameplayMetrics(), true, branchable = true)
        val probe = DecisionProbe(Random(30_000), 12)
        native.advance(root, 12, Long.MAX_VALUE, GameplayMetrics(), probe = probe).stop shouldBe "DECISION_CHECKPOINT"
        val choice = checkNotNull(probe.choice)
        val fingerprint = stateDigest(root.state)
        val prefix = root.submissions
        val original = root.fork()
        val restored = native.advance(original, 12, Long.MAX_VALUE, GameplayMetrics(), choice.original)
        restored.steps.map { Triple(it.submission, it.outcome, it.events) } shouldBe
            full.steps.map { Triple(it.submission, it.outcome, it.events) }
        stateDigest(restored.state) shouldBe stateDigest(full.state)
        original.random.nextLong() shouldBe full.policyMarker
        val alternatives = listOf(null, 40_000L).map { seed ->
            val sibling = root.fork(seed)
            val result = native.advance(sibling, 12, Long.MAX_VALUE, GameplayMetrics(), choice.alternative)
            result.steps.take(prefix) shouldBe root.records
            result.steps[prefix].submission shouldBe choice.alternative
            (sibling.submissions <= fixture.actions) shouldBe true
            native.trace(start, result, 0, 10_000, 20_000, prefix, BranchLineage(1, seed)).replayed shouldBe true
            result.steps[prefix]
        }
        alternatives.first() shouldBe alternatives.last()
        stateDigest(root.state) shouldBe fingerprint
        root.submissions shouldBe prefix
        root.observation?.submissions shouldBe prefix
    }

    test("different native submissions share an ordinary gameplay prefix and replay") {
        val fixture = deckFixture("shock").copy(turns = 12, recordTrajectories = true)
        val native = runner(fixture)
        val start = native.start(10_000)
        val prefix = native.checkpoint(start, 20_000, GameplayMetrics(), true, branchable = true)
        val paused = native.advance(prefix, 8, Long.MAX_VALUE, GameplayMetrics())
        paused.stop shouldBe "UNSUPPORTED_DECISION"
        val root = prefix.state
        val rootDigest = stateDigest(root)
        val submissions = prefix.submissions
        val pending = root.pendingDecision as CombatResolutionDecision
        val target = pending.edges.single { it.isTrampleDrain }.targetId
        val alternatives = native.combatChoices(root, pending)
        alternatives.size shouldBe 3
        val resultingLife = alternatives.map { action ->
            val immediate = native.execute(root, action)
            immediate.error shouldBe null
            val branch = prefix.fork()
            val result = native.advance(branch, 12, Long.MAX_VALUE, GameplayMetrics(), firstSubmission = action)
            result.steps.take(submissions) shouldBe paused.steps.dropLast(1)
            result.steps[submissions].submission shouldBe action
            result.steps[submissions].events shouldBe immediate.events
            stateDigest(prefix.state) shouldBe rootDigest
            prefix.submissions shouldBe submissions
            val trace = native.trace(start, result, 0, 10_000, 20_000, submissions)
            trace.replayed shouldBe true
            val assignment = (action.response as CombatResolutionResponse).edges.map { it.amount }
            val immediateLife = immediate.state.life(target)
            println("branch control root=$rootDigest turn=${root.turnNumber} submissions=$submissions " +
                "assignment=$assignment defenderLife=$immediateLife suffixLife=${result.state.life(target)} " +
                "stop=${result.stop} digest=${trace.finalStateSha256}")
            immediateLife
        }
        resultingLife shouldBe listOf(18, 17, 16)
    }
})
