package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.core.Keyword
import dev.mtg.assistant.Catalog
import dev.mtg.assistant.EngineBuild
import dev.mtg.assistant.discovery.*
import dev.mtg.assistant.explorer.labNativeJson
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW

@Serializable
internal data class EvaluationDeck(val id: String, val commander: String, val library: List<String>) {
    init {
        require(id.isNotBlank() && id.length <= 80 && library.size == 99) {
            "Each deck needs a short nonblank id, one commander, and an ordered 99-card library."
        }
    }
}

@Serializable
internal data class CommanderEvaluationRequest(
    val decks: List<EvaluationDeck>,
    val objectives: List<EvaluationObjective>,
    val conditions: List<EvaluationCondition>,
    val engineSeed: Long,
    val policySeed: Long,
    val samples: Int = 4,
    val turns: Int = 32,
    val actions: Int = 1400,
    val secondsPerCell: Int = 15,
    val replaysPerCell: Int = 1,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val sacrificeConversion: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val nativeManaPayment: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val countedSelfZonePayment: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val comparative: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val coverage: CommanderCoverageRequest? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val nativeActionCompletion: Boolean = false
) {
    init {
        require(decks.size in 1..4 && decks.map { it.id }.distinct().size == decks.size) { "Supply 1–4 distinct deck ids." }
        require(objectives.isNotEmpty() && objectives.distinct().size == objectives.size) { "Supply distinct supported objectives." }
        require(coverage?.production != true || EvaluationObjective.CREATURE_TOKENS in objectives) {
            "Production coverage requires the creature-token objective."
        }
        require(coverage?.focusPackageCastsOnly != true || decks.all { it.id in coverage.focusPackages }) {
            "Package-cast coverage needs a focus package for each deck."
        }
        require((coverage?.focusCards.orEmpty().keys + coverage?.focusPackages.orEmpty().keys).all { id ->
            decks.any { it.id == id && it.library.containsAll(checkNotNull(coverage).focused(id)) }
        }) {
            "Each coverage focus must name a library card in its evaluated deck."
        }
        require(conditions.size in 1..3 && conditions.distinct().size == conditions.size) { "Supply 1–3 distinct conditions." }
        require(samples in 1..24 && turns in 1..40 && actions in 1..1800 && secondsPerCell in 1..60 &&
            replaysPerCell in 0..minOf(2, samples) && engineSeed <= Long.MAX_VALUE - samples &&
            policySeed <= Long.MAX_VALUE - samples) { "An evaluation budget or seed range is outside its supported bounds." }
        require(coverage == null || (engineSeed <= Long.MAX_VALUE - samples - 24 &&
            policySeed <= Long.MAX_VALUE - samples - 24)) { "Coverage seeds must also allow 24 additional ordinary starts." }
    }
}

@Serializable
internal data class ScopedFinding(
    val card: String, val identifier: String, val action: String, val path: String,
    val verdict: Verdict, val prerequisites: List<String>,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val counterPlacement: CounterPlacement? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val counterModifier: CounterPlacementModifier? = null
)

@Serializable
internal data class EvaluationDiscovery(
    val deck: String, val objective: EvaluationObjective, val findings: List<ScopedFinding>,
    val unsupported: Map<String, Int>
)

@Serializable
internal data class PressureObservation(
    val releasedAt: Int?, val castAt: Int?, val hitAt: Int?, val damage: Int?, val toughness: Int?,
    val fizzled: Boolean, val commanderDiedOnHit: Boolean, val returnedToCommand: Boolean,
    val commandCastsAfterHit: List<Int>, val earlierActivationResolvedAfterHit: Boolean
)

@Serializable
internal data class OptionCompletion(val attempt: Int, val prompt: String, val chosenIndex: Int?)

@Serializable
internal data class EscapeCompletion(val attempt: Int, val exiledCards: List<String>)

@Serializable
internal data class EvaluatedGame(
    val sample: Int, val engineSeed: Long, val policySeed: Long, val openingHand: List<String>,
    val stop: String, val failure: String?, val pendingLibraryCards: Int?, val turn: Int,
    val attempts: Int, val rejected: Int, val autoPayDeferrals: Int, val libraryReorders: List<Int>,
    val optionCompletions: List<OptionCompletion>, val escapeCompletions: List<EscapeCompletion>,
    val life: List<Int>, val lossReasons: Map<String, String>,
    val landsPlayed: Int, val manaSpent: Int, val sacrificeMana: Int, val controlledCreatureDeaths: Int,
    val controlledSacrifices: Int, val createdTokenCombatDamage: Int, val uncertainCreatureTokenEntries: Int,
    val firstAffordableCommander: Int?, val affordableObjectiveSpells: Map<String, Int>,
    val commandCosts: List<Int>, val pressure: PressureObservation,
    val objectives: Map<EvaluationObjective, ObjectiveObservation>, val replay: Trace?, val combat: CombatObservation? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val sacrificeConversion: SacrificeConversion? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val capabilities: List<CapabilityObservation> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val battlefieldPlusOneCounters: Int? = null
)

@Serializable
internal data class ObjectiveTotals(
    val observed: Int, val attributed: Int, val inferred: Int, val sourceOnly: Int, val linkedFromTokenProduction: Int
)

@Serializable
internal data class EvaluationCell(
    val deck: String, val condition: EvaluationCondition, val requested: Int, val notStarted: Int,
    val stops: Map<String, Int>, val opponentLosses: Int, val focalLosses: Int,
    val objectiveTotals: Map<EvaluationObjective, ObjectiveTotals>, val games: List<EvaluatedGame>,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val coverage: CommanderCoverageReport? = null,
    @kotlinx.serialization.Transient val work: ComparisonWork? = null
)

@Serializable
internal data class CommanderEvaluationReport(
    val schema: String, val applicationRevision: String, val engineRevision: String, val engineImplementationSha256: String,
    val policy: String, val request: CommanderEvaluationRequest,
    val discovery: List<EvaluationDiscovery>, val definitions: List<PhysicalDefinition>, val cells: List<EvaluationCell>,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val hasteDiscovery: Map<String, List<ResultEvidence>> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val comparison: CommanderComparison? = null
)

internal fun commanderEvaluationCommand(
    options: Map<String, String>, catalog: () -> Catalog, revision: String, output: Path, out: (String) -> Unit
) {
    require(options.keys == setOf("--request", "--output")) {
        "Use research commander-evaluate --request <evaluation.json> --output <new-report.json>."
    }
    val bytes = Files.newInputStream(Path.of(options.getValue("--request"))).use { it.readNBytes(65_537) }
    require(bytes.size <= 65_536) { "Commander evaluation request exceeds 64 KiB." }
    val request = Json.decodeFromString<CommanderEvaluationRequest>(bytes.toString(Charsets.UTF_8))
    val report = evaluateCommanderDecks(catalog(), request, revision)
    output.toAbsolutePath().parent?.let(Files::createDirectories)
    Files.writeString(output, labNativeJson.encodeToString(report) + "\n", CREATE_NEW)
    out("Wrote $output (${report.cells.size} cells, ${report.cells.sumOf { it.games.size }} starts)")
}

internal fun commanderGameplayRequest(deck: EvaluationDeck, condition: EvaluationCondition, turns: Int, actions: Int) =
    GameplayRequest(listOf(deck.library, CommanderPressure.shellLibrary(condition.pressure)), turns = turns, actions = actions,
        variant = GameplayVariant.EXTENDED, commanders = listOf(deck.commander, CommanderPressure.shellCommander))

internal fun commanderGameplay(request: GameplayRequest, services: EngineServices, pressure: CommanderPressure,
    nativeManaPayment: Boolean = false, countedSelfZonePayment: Boolean = false, twoTargetPrompts: Boolean = false,
    nativeActionCompletion: Boolean = false) =
    NativeGameplay(services, request, pressure::stage, pressure::choose, expandedCompletions = true,
        experimentalBoundary = pressure::release, deferFailedAutoPay = true, libraryReorderLimit = 100,
        graveyardTargets = true, optionDecisions = true, countedEscape = true, nativeManaColor = true,
        nativeManaPayment = nativeManaPayment, countedSelfZonePayment = countedSelfZonePayment,
        twoTargetPrompts = twoTargetPrompts, nativeActionCompletion = nativeActionCompletion)

internal data class CommanderOfferWindow(
    val deck: EvaluationDeck, val condition: EvaluationCondition, val seed: Long,
    val checkpoint: GameplayCheckpoint, val state: GameState, val offers: List<LegalAction>,
    val verifiedSacrificeQuotes: List<SacrificeQuote>
)

internal fun evaluateCommanderDecks(
    catalog: Catalog, request: CommanderEvaluationRequest, revision: String,
    observeFocalOffers: ((CommanderOfferWindow) -> Unit)? = null
): CommanderEvaluationReport {
    val gameplay = request.decks.flatMap { deck ->
        request.conditions.map { condition ->
            (deck to condition) to commanderGameplayRequest(deck, condition, request.turns, request.actions)
        }
    }.toMap()
    // Validate all configurations before spending any simulation budget.
    val definitions = gameplay.mapValues { (_, game) -> gameplayDefinitions(catalog, game) }
    val discovery = request.decks.flatMap { deck ->
        val population = discoveryPopulation(catalog, deck.commander)
        val cards = (listOf(deck.commander) + deck.library).distinct().map(catalog.registry::requireCard)
        request.objectives.map { objective ->
            val configured = objective.configuration()
            val evaluated = evaluateFocused(catalog, population, cards, configured.family.id,
                scopedEvidence = true, configuration = configured)
            EvaluationDiscovery(deck.id, objective, evaluated.results.map {
                ScopedFinding(it.card, it.identifier, it.actionId, it.abilityPath, it.verdict, it.prerequisites,
                    it.counterPlacement.takeIf { objective == EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT },
                    it.counterModifier.takeIf { objective == EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT })
            }, evaluated.unsupported.groupingBy { it.card }.eachCount().toSortedMap())
        }
    }
    val hasteDiscovery = if (request.coverage?.producerTiming == true) request.decks.associate { deck ->
        val cards = deck.library.distinct().map(catalog.registry::requireCard)
        val query = FocusedConfiguration.Keywords(capability = Keyword.HASTE, duration = ModificationDuration.ONGOING)
        val report = evaluateFocused(catalog, discoveryPopulation(catalog, deck.commander), cards, query.family.id,
            scopedEvidence = true, configuration = query)
        deck.id to report.results.filter { it.costOrEffect == "STATIC" && it.verdict != Verdict.NO_MATCH }
    } else emptyMap()
    val cells = request.decks.flatMap { deck ->
        val matches = discovery.filter { it.deck == deck.id }.associate { data ->
            data.objective to data.findings.filter { it.verdict == Verdict.MATCH }.map { it.card }.toSet()
        }
        val deckDefinitions = (listOf(deck.commander) + deck.library).distinct().map(catalog.registry::requireCard)
        val counterStudy = EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT in matches
        val relationships = if (request.sacrificeConversion || request.coverage != null)
            SacrificeRelationships(deckDefinitions)
        else null
        request.conditions.map { condition ->
            val key = deck to condition
            val services = nativeResearchServices(definitions.getValue(key))
            val pressure = CommanderPressure(condition, services)
            val runner = commanderGameplay(gameplay.getValue(key), services, pressure, request.nativeManaPayment,
                request.countedSelfZonePayment, twoTargetPrompts = counterStudy, nativeActionCompletion = request.nativeActionCompletion)
            val productionScope = request.coverage?.takeIf { it.production }?.let { config ->
                val findings = discovery.single { it.deck == deck.id && it.objective == EvaluationObjective.CREATURE_TOKENS }.findings
                val complements = hasteDiscovery[deck.id]?.filter {
                    it.verdict == Verdict.MATCH && it.deckEligibility == Verdict.MATCH && it.face == "front"
                }?.map { it.card }?.toSet()
                val payoffs = if (config.dependency) matches[EvaluationObjective.OPPONENT_NONCOMBAT_DAMAGE].orEmpty() else null
                ProductionCoverage(deckDefinitions, findings, services.dynamicAmountEvaluator, complements, payoffs, config.focused(deck.id))
            }
            val coverage = request.coverage?.let { config ->
                val modifiers = discovery.filter { it.deck == deck.id }.flatMap { it.findings }
                    .filter { it.verdict == Verdict.MATCH && it.counterModifier != null }.map { it.card }.toSet()
                CommanderCoverage(request, gameplay.getValue(key), runner, checkNotNull(relationships), matches, productionScope,
                    pressure.takeIf { config.disruption }, config.focused(deck.id), modifiers)
            }
            val broadMark = System.nanoTime()
            var diagnostics = 0
            val deadline = System.nanoTime() + request.secondsPerCell * 1_000_000_000L
            val games = mutableListOf<EvaluatedGame>()
            // Defer replay until this cell's sampling is done. Trace work is bounded by the selected
            // sample count and by the same submission limit, outside the sampling deadline.
            val witnesses = mutableListOf<Pair<Start, Trajectory>>()
            for (sample in 0 until request.samples) {
                if (System.nanoTime() >= deadline) break
                val opening = runner.start(request.engineSeed + sample)
                val metrics = GameplayMetrics()
                val checkpoint = runner.checkpoint(opening, request.policySeed + sample, metrics, retain = true)
                val (focal, opponent) = opening.players
                val attribution = EvaluationAttribution(focal, opponent, matches, retainTokenHits = productionScope != null,
                    services = services)
                val production = productionScope?.let {
                    ProductionObservation(focal, it, disruption = if (request.coverage?.disruption == true)
                        CommanderDisruption(pressure, opening, null) else null,
                        commander = if (it.trackDependency) pressure.commander(opening) else null)
                }
                val conversion = relationships?.let { SacrificeConversionObserver(focal, it) }
                val tracked = if (request.comparative) setOf(deck.commander) + request.coverage?.focused(deck.id).orEmpty() +
                    matches[EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT].orEmpty() else emptySet()
                val coverageObservation = if (coverage != null || request.comparative)
                    CoverageObservation(focal, tracked, request.coverage?.opportunityDiscovery == true) else null
                var observationNs = 0L
                val combat = if (condition.pressure.stagesDefenders) CombatObservationTracker(opening, pressure) else null
                val available = sortedMapOf<String, Int>()
                val matchedCards = matches.values.flatten().toSet()
                val libraryReorders = mutableListOf<Int>()
                val options = mutableListOf<OptionCompletion>()
                val escapes = mutableListOf<EscapeCompletion>()
                var release: Int? = null
                var commanderOffer: Int? = null
                val commander = pressure.commander(opening)
                val path = runner.advance(checkpoint, request.turns, deadline, metrics, observeOffers = { state, offers ->
                    combat?.offers(state, offers)
                    val observationMark = if (coverage != null) System.nanoTime() else 0L
                    val quotes = conversion?.offers(checkpoint.submissions + 1, state, offers, runner,
                        verifyOpening = request.sacrificeConversion)
                    if (coverage != null && coverageObservation != null && state.priorityPlayerId == focal) {
                        val potential = sacrificeQuotes(state, offers, focal)
                        coverageObservation.offers(checkpoint.submissions, state, offers, potential)
                        val productionChoices = production?.offers(checkpoint.submissions, state, offers).orEmpty()
                        observationNs += System.nanoTime() - observationMark
                        coverage.consider(request.engineSeed + sample, checkpoint, state, offers, potential, productionChoices) {
                            production?.snapshot(state, attribution)
                        }
                    } else if (request.comparative && state.priorityPlayerId == focal) {
                        coverageObservation?.offers(checkpoint.submissions, state, offers, emptyList())
                    } else if (coverage != null) {
                        observationNs += System.nanoTime() - observationMark
                    }
                    if (observeFocalOffers != null && state.priorityPlayerId == focal) {
                        observeFocalOffers(CommanderOfferWindow(deck, condition, request.engineSeed + sample,
                            checkpoint, state, offers, quotes.orEmpty()))
                    }
                    if (state.priorityPlayerId == focal) for (offer in offers) {
                        val cast = offer.action as? CastSpell ?: continue
                        if (cast.cardId == commander && commanderOffer == null) commanderOffer = state.turnNumber
                        val name = state.cardName(cast.cardId)
                        if (name in matchedCards) available.putIfAbsent(name, state.turnNumber)
                    }
                }, observeDecision = { state, question ->
                    if (counterStudy) coverage?.considerCounterTargets(request.engineSeed + sample, checkpoint, state)
                    val routing = production?.disruption?.routing(state, question).orEmpty()
                    if (routing.isNotEmpty()) coverage?.considerRouting(request.engineSeed + sample, checkpoint, state, routing) {
                        production?.snapshot(state, attribution)
                    }
                }, observeTransaction = { row, before, state ->
                    if (row.outcome !is Outcome.Rejected) {
                        val response = (row.submission as? SubmitDecision)?.response
                        val ordered = response as? OrderedResponse
                        if (row.candidate == "ReorderLibraryDecision" && ordered != null) {
                            libraryReorders.add(ordered.orderedObjects.size)
                        }
                        val pending = before.pendingDecision as? ChooseOptionDecision
                        if (pending != null && (response is OptionChosenResponse || response is CancelDecisionResponse)) {
                            options.add(OptionCompletion(checkpoint.submissions, pending.prompt, (response as? OptionChosenResponse)?.optionIndex))
                        }
                        val escape = row.submission as? CastSpell
                        if (escape?.alternativeCostType == AlternativeCostType.ESCAPE) {
                            val selected = escape.additionalCostPayment?.exiledCards.orEmpty().toSet()
                            val paid = row.events.filterIsInstance<ZoneChangeEvent>().filter {
                                it.entityId in selected && it.fromZone == Zone.GRAVEYARD && it.toZone == Zone.EXILE
                            }.map { it.entityName }
                            if (paid.isNotEmpty()) escapes.add(EscapeCompletion(checkpoint.submissions, paid))
                        }
                        if (release == null && pressure.canRelease(opening, state)) release = checkpoint.submissions
                    }
                    val observationMark = if (coverage != null) System.nanoTime() else 0L
                    attribution.observe(checkpoint.submissions, row, before, state)
                    production?.observe(checkpoint.submissions, row, before, state, attribution)
                    conversion?.observe(checkpoint.submissions, row, before, state, attribution.realizedAt(checkpoint.submissions))
                    coverageObservation?.observe(checkpoint.submissions, row, before, state)
                    if (coverage != null) observationNs += System.nanoTime() - observationMark
                    combat?.observe(checkpoint.submissions, row, state)
                })
                if (sample < request.replaysPerCell) witnesses.add(opening to path)
                val events = path.steps.flatMap(StepRecord::events)
                val commandCosts = events.filterIsInstance<SpellCastEvent>()
                    .filter { it.spellEntityId == commander && it.castFromZone == Zone.COMMAND }.map { it.totalManaSpent }
                val deaths = events.filterIsInstance<PlayerLostEvent>().associate { entry ->
                    val seat = if (entry.playerId == focal) "focal" else "opponent"
                    seat to entry.reason.name
                }
                val resources = windowResources(focal, path.steps)
                val objectives = attribution.result()
                val converted = conversion?.result(checkpoint.submissions)
                if (coverage != null && coverageObservation != null && converted != null) {
                    diagnostics += converted.probeAttempts
                    coverage.retainBroad(request.engineSeed + sample, request.policySeed + sample, path,
                        coverageObservation, converted, objectives, metrics, observationNs, broadMark, production?.result(path.state))
                }
                games += EvaluatedGame(sample, request.engineSeed + sample, request.policySeed + sample,
                    opening.state.getHand(focal).map(opening.state::cardName), path.stop, path.failure,
                    (path.state.pendingDecision as? ReorderLibraryDecision)?.cards?.size,
                    path.state.turnNumber, metrics.submitted, metrics.submitted - metrics.accepted, metrics.deferredAutoPay,
                    libraryReorders, options, escapes, opening.players.map(path.state::life), deaths,
                    resources.landsPlayed, resources.manaSpent, resources.sacrificeMana,
                    attribution.confirmedCreatureDeaths, attribution.ownSacrifices, attribution.tokenCombatDamage,
                    attribution.uncertainCreatureTokenEntries,
                    commanderOffer, available, commandCosts, observePressure(pressure, opening, path.steps, release),
                    objectives, null, combat?.result(path.state), converted.takeIf { request.sacrificeConversion },
                    coverageObservation?.capabilities.orEmpty(),
                    if (counterStudy) path.state.battlefieldPlusOneCounters(focal) else null)
            }
            val broadReplayMark = System.nanoTime()
            for ((index, witness) in witnesses.withIndex()) {
                val game = games[index]
                games[index] = game.copy(replay = runner.trace(witness.first, witness.second, game.sample, game.engineSeed, game.policySeed))
            }
            val broadReplayNs = System.nanoTime() - broadReplayMark
            val broadNs = System.nanoTime() - broadMark
            val explored = coverage?.finish(broadNs, diagnostics, broadReplayNs)
            val work = if (request.comparative) ComparisonWork(games.sumOf { it.attempts }, broadNs,
                witnesses.sumOf { (_, path) -> path.steps.count { it.submission != null } }, broadReplayNs,
                diagnostics + if (coverage == null) games.sumOf { it.sacrificeConversion?.probeAttempts ?: 0 } else 0,
                explored?.branchAttempts, explored?.referenceAttempts, explored?.matchedBroadReproduced,
                explored?.discoveryNs, explored?.branchNs, explored?.referenceNs, explored?.branchReplayAttempts,
                explored?.replayNs, explored?.costs) else null
            EvaluationCell(deck.id, condition, request.samples, request.samples - games.size,
                games.groupingBy { it.stop }.eachCount().toSortedMap(),
                games.count { "opponent" in it.lossReasons }, games.count { "focal" in it.lossReasons },
                request.objectives.associateWith { objective ->
                    val values = games.map { it.objectives.getValue(objective) }
                    ObjectiveTotals(values.sumOf { it.observed }, values.sumOf { it.attributed }, values.sumOf { it.inferred },
                        values.sumOf { it.sourceOnly },
                        values.sumOf { it.linkedFromTokenProduction })
                }, games, explored, work)
        }
    }
    return CommanderEvaluationReport("commander-evaluation-v3", revision, EngineBuild.revision, EngineBuild.implementationSha256,
        "extended-unframed/expanded/reorder-100/graveyard-target/options/counted-escape/defer-atomic-auto-pay/single-native-color" +
            (if (request.nativeManaPayment) "/native-payment-and-atomic-deferral" else "") +
            (if (request.countedSelfZonePayment) "/counted-self-zone" else "") +
            (if (EvaluationObjective.PLUS_ONE_COUNTER_PLACEMENT in request.objectives) "/bounded-counter-target-prompts" else "") +
            (if (request.nativeActionCompletion) "/native-typecycling-and-ordering" else ""),
        request, discovery,
        definitions.values.flatten().distinctBy { it.name }.map { physicalDefinition(it) }, cells, hasteDiscovery,
        if (request.comparative) commanderComparison(request, cells) else null)
}

private fun observePressure(
    pressure: CommanderPressure, opening: Start, rows: List<StepRecord>, release: Int?
): PressureObservation {
    val commander = pressure.commander(opening)
    val bolt = pressure.bolt(opening)
    val cast = rows.indexOfFirst { row -> row.events.any { it is SpellCastEvent && it.spellEntityId == bolt } }
    val damage = rows.indexOfFirst { row -> row.events.any { it is DamageDealtEvent && it.sourceId == bolt && it.targetId == commander } }
    val hitRow = rows.getOrNull(damage)
    val hit = hitRow?.events?.filterIsInstance<DamageDealtEvent>()?.first { it.sourceId == bolt && it.targetId == commander }
    val killed = hitRow?.events?.any { it is ZoneChangeEvent && it.entityId == commander && it.toZone == Zone.GRAVEYARD } == true
    val afterHit = if (killed) rows.drop(damage + 1).flatMap(StepRecord::events) else emptyList()
    val earlier = if (killed) rows.take(damage).flatMap(StepRecord::events).filterIsInstance<AbilityActivatedEvent>()
        .filter { it.sourceId == commander }.mapNotNull { it.abilityEntityId }.toSet() else emptySet()
    return PressureObservation(release, cast.takeIf { it >= 0 }?.plus(1), damage.takeIf { it >= 0 }?.plus(1),
        hit?.amount, hit?.targetToughnessAtDamage, rows.any { row ->
            row.events.any { it is SpellFizzledEvent && it.spellEntityId == bolt }
        }, killed,
        killed && (hitRow?.events.orEmpty() + afterHit).any {
            it is ZoneChangeEvent && it.entityId == commander && it.toZone == Zone.COMMAND
        },
        afterHit.filterIsInstance<SpellCastEvent>().filter { it.spellEntityId == commander && it.castFromZone == Zone.COMMAND }
            .map { it.totalManaSpent },
        afterHit.filterIsInstance<AbilityResolvedEvent>().any { it.sourceId == commander && it.abilityEntityId in earlier })
}
