const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { producerFor } = require("./production-batch.cjs");
const { complete, count, distribution, pairedStats, proportion, sum, terminalDifferenceInterval } = require("./krenko-reliability.cjs");

const read = file => JSON.parse(fs.readFileSync(file, "utf8"));
const plan = read(path.join(__dirname, "krenko-construction-plan.json"));
const population = read(path.join(__dirname, plan.population));
const original = population.decks.find(deck => deck.id === plan.anchor);
const { samples, turns, actions, secondsPerCell, replaysPerCell } = plan;
const focusPackages = Object.fromEntries(plan.constructions.map(deck => [deck.id, Object.values(deck.cards)]));
const decks = plan.constructions.map(({ id, cards }) => ({
    id, commander: original.commander, library: original.library.map(card => cards[card] ?? card),
}));
const requests = plan.seeds.map(engineSeed => ({ decks, conditions: population.conditions, objectives: population.objectives,
    samples, turns, actions, secondsPerCell, replaysPerCell, engineSeed, policySeed: engineSeed + plan.policyOffset,
    nativeManaPayment: true, countedSelfZonePayment: true, coverage: { ...plan.coverage, focusPackages },
}));
const include = component => ({ role: "INCLUDE", component });
const discover = {
    haste: { commander: original.commander, terms: [include({ type: "configured",
        configuration: { type: "keywords", capability: "HASTE", duration: "ONGOING" } })] },
    alternatives: { commander: original.commander, terms: [
        include({ type: "focused", objective: "create-creature-tokens" }),
        include({ type: "configured", configuration: { type: "player-event", event: "DAMAGE" } }),
    ] },
};

function prepare(directory) {
    fs.mkdirSync(directory, { recursive: true });
    const write = (name, value) => fs.writeFileSync(path.join(directory, name + ".request.json"),
        JSON.stringify(value, null, 2) + "\n");
    requests.forEach(request => write(String(request.engineSeed), request));
    Object.entries(discover).forEach(([name, request]) => write(name, request));
}

function candidates(directory) {
    return Object.fromEntries(Object.keys(discover).map((name, i) => {
        const report = read(path.join(directory, name + ".result.json"));
        const choices = focusPackages[decks[i].id].map(card => {
            const row = report.cards.find(row => row.card === card && row.deckEligibility === "MATCH" && row.scope === "ELIGIBLE");
            assert.ok(row, "Missing effective Commander eligibility for " + card);
            const components = row.components.filter(component => component.verdict === "MATCH");
            assert.ok(components.length > 0, "Missing objective match for " + card);
            return { card, identity: row.identity, colorIdentity: row.colorIdentity,
                eligibility: row.deckEligibility, components: components.map(({ termIndex, verdict, pathCount, paths }) => ({ termIndex, verdict, pathCount, paths })) };
        });
        return [name, { applicationRevision: report.summary.applicationRevision, engineRevision: report.summary.argentumCommit, choices }];
    }));
}

function observe(row, focus, end = Infinity, start = 0) {
    const ledger = row.production;
    const moment = ledger.timing.moments;
    const history = ledger.timing.inherited.concat(moment);
    const within = at => at > start && at <= end;
    const commander = original.commander;
    const first = (kind, card) => moment.find(m => m.kind === kind && m.card === card && m.at >= start && m.at <= end);
    const firstClock = m => m == null ? null : { at: m.at, turn: m.turn };
    const born = ledger.batches.map(b => b.evidence);
    const births = born.concat(ledger.inheritedBatches ?? []);
    const created = born.filter(b => within(b.submission));
    const hits = ledger.dependency.hits.filter(h => within(h.at)).map(h => ({ ...h,
        producer: h.tokenVisit == null ? undefined : producerFor(births, h.tokenBirth, h.tokenVisit),
    }));
    const packageHits = hits.filter(h => focus.includes(h.producer) || focus.includes(h.source));
    const primary = created.filter(b => b.source === commander);
    const independent = created.filter(b => b.source != null && b.source !== commander);
    const lost = ledger.disruption?.loss;
    const mark = (kind, fallback, card) => !!first(kind, card) ||
        (!row.family && row.coverage.includes(fallback + "/" + card));
    const cards = focus.map(card => ({ card, hand: mark("HAND", "IN_HAND", card), offer: mark("OFFER", "OFFERED_CAST", card),
        cast: mark("CAST", "CAST", card), entry: mark("ENTRY", "ESTABLISHED", card), attack: !!first("ATTACK", card),
        firstEntry: firstClock(first("ENTRY", card)),
        tokens: sum(created.filter(b => b.source === card).map(b => b.amount)),
        damage: sum(packageHits.filter(h => h.producer === card || h.source === card).map(h => h.amount)),
    }));
    const ready = first("READY", commander);
    const earlyReady = moment.find(m => m.card === commander && m.kind === "READY" && m.haste && m.sick && m.at >= start && m.at <= end);
    const earlyActivation = moment.find(m => m.card === commander && m.kind === "ACTIVATE" && m.haste && m.sick && within(m.at));
    const sourceAmount = (source, rows = hits) => sum(rows.filter(h => h.producer === source).map(h => h.amount));
    const total = kind => sum(hits.filter(h => h.kind === kind && h.evidence !== "OBSERVATION_ONLY").map(h => h.amount));
    const terminal = ledger.dependency.opponentLoss;
    const activationAt = new Map(ledger.commitments.filter(c => c.mode === "ACTIVATE" && c.source === commander && c.stackId != null)
        .map(c => [c.stackId, c.at]));
    const afterLoss = lost ? primary.filter(b => b.submission > lost.time.at) : [];
    const retainedHit = h => lost?.retainedTokens.some(token =>
        token.entityId === h.tokenVisit?.entityId && token.generation === h.tokenVisit?.generation);
    return { seed: row.engineSeed, policy: row.policySeed, digest: row.digest, stop: row.stop, failure: row.failure, rejected: row.rejectedSubmissions,
        attempts: row.attempts, endTurn: row.endTurn, cards, hand: cards.some(c => c.hand), offer: cards.some(c => c.offer),
        cast: cards.some(c => c.cast), entry: cards.some(c => c.entry),
        terminal: !!terminal && within(terminal.at), terminalAt: terminal,
        terminalKinds: row.coverage.filter(key => key.startsWith("TERMINAL/")),
        commanderEntry: !!first("ENTRY", commander), firstCommanderEntry: firstClock(first("ENTRY", commander)),
        commanderReady: !!ready, firstCommanderReady: firstClock(ready),
        commanderActivated: !!first("ACTIVATE", commander), firstCommanderActivation: firstClock(first("ACTIVATE", commander)),
        earlyReady, earlyActivation, early: !!earlyActivation,
        earlyResponse: earlyActivation != null && ledger.disruption?.cast?.at < earlyActivation.at &&
            (ledger.disruption?.settlement == null || earlyActivation.at < ledger.disruption.settlement.at),
        firstPrimaryProduction: firstClock(primary.length && { at: primary[0].submission, turn: primary[0].turn } || null),
        commanderProduced: primary.length > 0, primaryTokens: sum(primary.map(b => b.amount)),
        independentProduced: independent.length > 0,
        independentTokens: sum(independent.map(b => b.amount)), unknownTokens: sum(created.filter(b => b.source == null).map(b => b.amount)),
        tokens: sum(created.map(b => b.amount)), primaryDamage: sourceAmount(commander),
        independentDamage: sum(hits.filter(h => h.producer != null && h.producer !== commander).map(h => h.amount)),
        combat: total("COMBAT"), noncombat: total("OPPONENT_NONCOMBAT_DAMAGE"), lifeLoss: total("OPPONENT_EXPLICIT_LIFE_LOSS"),
        unknownDamage: sum(hits.filter(h => h.evidence === "OBSERVATION_ONLY" ||
            ((h.token || h.tokenVisit != null) && h.producer == null)).map(h => h.amount)),
        slotTokens: sum(created.filter(b => focus.includes(b.source)).map(b => b.amount)),
        slotDamage: sum(packageHits.map(h => h.amount)),
        packageDamage: packageHits.length > 0, packageProduction: created.some(b => focus.includes(b.source)),
        packageHits, packageBatches: created.filter(b => focus.includes(b.source)),
        packageCommitments: ledger.commitments.filter(c => within(c.at) && focus.includes(c.source)),
        nativeCost: row.manaSpent, sacrifices: row.sacrifices,
        bolt: ledger.disruption?.cast, lost, pressureLoss: !!lost, boltKilled: lost?.inBoltHitTransaction === true,
        postLossPrimary: sum(afterLoss.map(b => b.amount)),
        postLossQueuedPrimary: sum(afterLoss.filter(b => activationAt.get(b.resolutionId) < lost?.time.at).map(b => b.amount)),
        postLossRecoveryPrimary: sum(afterLoss.filter(b => activationAt.get(b.resolutionId) > lost?.time.at).map(b => b.amount)),
        postLossRetainedDamage: lost ? sum(hits.filter(h => h.at > lost.time.at && retainedHit(h)).map(h => h.amount)) : 0,
        postLossIndependent: lost ? sum(independent.filter(b => b.submission > lost.time.at).map(b => b.amount)) : 0,
        postLossDamage: lost ? sum(hits.filter(h => h.at > lost.time.at).map(h => h.amount)) : 0,
        terminalAfterLoss: terminal != null && lost != null && terminal.at > lost.time.at,
        terminalNoCommander: terminal != null && within(terminal.at) && !history.some(m => m.card === commander && m.kind === "ENTRY" && m.at <= terminal.at),
        terminalWithPrimaryDamage: terminal != null && within(terminal.at) && sourceAmount(commander) > 0,
    };
}

const incidences = ["hand", "offer", "cast", "entry", "commanderEntry", "commanderReady", "commanderActivated",
    "early", "earlyResponse", "commanderProduced", "independentProduced", "packageProduction", "packageDamage", "pressureLoss", "boltKilled", "terminal",
    "terminalNoCommander", "terminalWithPrimaryDamage", "terminalAfterLoss"];
const magnitudes = ["tokens", "primaryTokens", "independentTokens", "unknownTokens", "combat", "noncombat", "lifeLoss",
    "unknownDamage", "primaryDamage", "independentDamage", "slotTokens", "slotDamage", "nativeCost", "sacrifices",
    "postLossPrimary", "postLossQueuedPrimary", "postLossRecoveryPrimary", "postLossRetainedDamage", "postLossIndependent", "postLossDamage"];
const clocks = ["firstCommanderEntry", "firstCommanderReady", "firstCommanderActivation", "firstPrimaryProduction", "terminalAt"];

function stats(rows) {
    return { starts: rows.length, interrupted: count(rows, row => !complete(row)),
        incidence: Object.fromEntries(incidences.map(key => [key, proportion(rows, key)])),
        magnitude: Object.fromEntries(magnitudes.map(key => [key, distribution(rows.map(row => row[key]))])),
        timing: Object.fromEntries(clocks.map(key => {
            const reached = rows.map(row => row[key]).filter(Boolean);
            return [key, reached.length ? { reached: reached.length, turns: distribution(reached.map(c => c.turn)),
                submissions: distribution(reached.map(c => c.at)) } : null];
        })),
    };
}

function pair(left, right) {
    const ordered = new Map(right.map(row => [row.seed, row]));
    const pairs = left.filter(row => ordered.has(row.seed)).map(row => [row, ordered.get(row.seed)]);
    const metrics = pairedStats(pairs, incidences.concat(magnitudes));
    return { ...metrics, conservativeIncidence: Object.fromEntries(incidences.map(key => {
        const { higher, lower } = metrics.differences[key];
        return [key, terminalDifferenceInterval(pairs.length, higher, lower)];
    })) };
}

function collect(cell) {
    const c = cell.coverage;
    const focus = focusPackages[cell.deck];
    assert.equal(c.broad.length + cell.notStarted, samples);
    if (!c.broad.some(row => row.stop === "TIME_LIMIT")) {
        assert.equal(c.matchedBroadReproduced, c.broad.length);
        const matched = c.reference.slice(0, c.broad.length);
        assert.deepEqual(matched.map(row => row.digest), c.broad.map(row => row.digest));
        assert.deepEqual(matched.map(row => row.production), c.broad.map(row => row.production));
    }
    assert.equal(c.referenceAttempts, c.broadAttempts + c.diagnosticAttempts + c.branchAttempts);
    assert.ok(c.branchAttempts <= plan.coverage.branchSubmissions);
    for (const row of c.broad.concat(c.branches, c.reference)) {
        const production = row.production;
        assert.equal(sum(production.dependency.hits.filter(h => h.kind === "COMBAT").map(h => h.amount)), production.opposingCombatDamage);
        assert.ok(production.dependency.hits.every(h => h.tokenBirth == null || (h.tokenVisit != null && h.at >= h.tokenBirth)));
    }
    const ordinary = c.broad.map(row => observe(row, focus));
    assert.equal(count(ordinary, row => row.terminal), cell.opponentLosses);
    assert.ok(cell.games.filter(game => game.replay).every(game => game.replay.replayed &&
        game.replay.finalStateSha256 === c.broad.find(row => row.engineSeed === game.engineSeed).digest));
    const roots = Object.values(Object.groupBy(c.branches, row =>
        [row.engineSeed, row.prefix, row.prefixDigest, row.suffixSeed, row.family].join("/")));
    const branches = roots.map(rows => {
        const [root] = rows;
        const common = Math.min(...rows.map(row => row.attempts));
        return { seed: root.engineSeed, family: root.family, at: root.prefix, turn: root.prefixTurn,
            digest: root.prefixDigest, suffix: root.suffixSeed, common, sharedSubmissions: (root.sharedActions ?? []).length,
            lanes: rows.map(row => ({ opening: row.opening, action: row.actions[0],
                result: observe(row, focus, Infinity, row.prefix), window: observe(row, focus, row.prefix + common, row.prefix),
            })),
        };
    });
    return { deck: cell.deck, condition: cell.condition.pressure, ordinary, notStarted: cell.notStarted, branches,
        extra: c.reference.slice(samples).map(row => observe(row, focus)), cost: {
            broad: c.broadAttempts, diagnostics: c.diagnosticAttempts, branch: c.branchAttempts, reference: c.referenceAttempts,
            replay: c.branchReplayAttempts, broadNs: c.broadNs, branchNs: c.branchNs, discoveryNs: c.discoveryNs,
            replayNs: c.replayNs, referenceNs: c.referenceNs, branchEnumerationNs: c.branchEnumerationNs,
            referenceEnumerationNs: c.referenceEnumerationNs, ...c.costs,
        } };
}

function summarize(directory) {
    const prospective = candidates(directory);
    const reports = requests.map(request => {
        const report = read(path.join(directory, request.engineSeed + ".result.json"));
        for (const key of ["engineSeed", "policySeed", "decks", "samples", "turns", "actions", "objectives"])
            assert.deepEqual(report.request[key], request[key]);
        assert.deepEqual(report.request.conditions, request.conditions.map(condition => ({ earliestTurn: null, ...condition })));
        assert.deepEqual(report.request.coverage.focusPackages, focusPackages);
        assert.ok(report.request.nativeManaPayment && report.request.countedSelfZonePayment);
        return report;
    });
    const { applicationRevision, engineRevision, engineImplementationSha256, policy } = reports[0];
    assert.ok(reports.every(r => r.applicationRevision === applicationRevision &&
        r.engineRevision === engineRevision && r.engineImplementationSha256 === engineImplementationSha256 && r.policy === policy));
    assert.ok(Object.values(prospective).every(r => r.applicationRevision === applicationRevision && r.engineRevision === engineRevision));
    const evidence = reports.map(report => ({ engineSeed: report.request.engineSeed, cells: report.cells.map(collect) }));
    const samplesFor = (run, deck, condition) => run.cells.find(cell => cell.deck === deck && cell.condition === condition).ordinary;
    const byCondition = population.conditions.map(({ pressure }) => {
        const batches = evidence.map(run => decks.map(deck => samplesFor(run, deck.id, pressure)));
        const [first, second] = decks.map((_, index) => batches.flatMap(batch => batch[index]));
        return { condition: pressure, batches: batches.map(([left, right]) => ({ left: stats(left), right: stats(right), paired: pair(left, right) })),
            left: stats(first), right: stats(second), paired: pair(first, second) };
    });
    const byPressure = decks.map(deck => ({ deck: deck.id, comparison: pair(...population.conditions.map(({ pressure }) =>
        evidence.flatMap(run => samplesFor(run, deck.id, pressure)))) }));
    return { applicationRevision, engineRevision, engineImplementationSha256, policy, plan, prospective, evidence, byCondition, byPressure };
}

const [mode, directory, output] = process.argv.slice(2);
if (mode === "prepare") prepare(directory);
else if (mode === "validate") console.log(JSON.stringify(candidates(directory)));
else if (mode === "summarize") fs.writeFileSync(output, JSON.stringify(summarize(directory)) + "\n");
else throw new Error("Use prepare, validate or summarize with the results directory.");
