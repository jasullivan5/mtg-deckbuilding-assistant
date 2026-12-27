const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { producerFor } = require("./production-batch.cjs");

const read = file => JSON.parse(fs.readFileSync(file, "utf8"));
const plan = read(path.join(__dirname, "krenko-reliability-plan.json"));
const population = read(path.join(__dirname, plan.population));
const { samples, turns, actions, secondsPerCell, replaysPerCell, focusCards } = plan;
const common = { samples, turns, actions, secondsPerCell, replaysPerCell,
    objectives: population.objectives, conditions: population.conditions,
    decks: population.decks.filter(deck => plan.decks.includes(deck.id)), nativeManaPayment: true };
const runs = plan.batches.flatMap(({ engineSeed, policySeed, arms }) => arms.map(arm => ({
    id: engineSeed + "-" + arm, engineSeed, arm, request: { ...common, engineSeed, policySeed, coverage: {
        ...plan.coverage, allocation: arm.endsWith("breadth") ? "BREADTH" : "ADAPTIVE",
        focusCards: arm.startsWith("focused") ? focusCards : {},
    } },
})));
const audit = plan.completionAudit;
for (const on of [false, true]) runs.push({ id: on ? "mana-enabled" : "mana-original", request: {
    ...common, engineSeed: audit.engineSeed, policySeed: audit.policySeed, samples: audit.samples,
    decks: common.decks.filter(deck => deck.id === audit.deck),
    conditions: common.conditions.filter(cell => cell.pressure === audit.condition), nativeManaPayment: on,
    coverage: { ...plan.coverage, rootsPerCell: 2, branchSubmissions: 96 },
} });

const sum = values => values.reduce((total, value) => total + value, 0);
const count = (rows, predicate) => rows.filter(predicate).length;
const complete = row => ["TERMINAL", "TURN_LIMIT", "ACTION_LIMIT"].includes(row.stop);
const conditionName = cell => cell.condition.pressure;
const sortNumbers = values => [...values].sort((a, b) => a - b);
const round = value => Math.round(value * 10000) / 10000;

function summarize(directory) {
    const results = runs.map(run => {
        const report = read(path.join(directory, run.id + ".result.json"));
        for (const key of ["decks", "objectives", "engineSeed", "policySeed", "samples", "turns", "actions"])
            assert.deepEqual(report.request[key], run.request[key]);
        assert.deepEqual(report.request.conditions, run.request.conditions.map(condition => ({ earliestTurn: null, ...condition })));
        assert.equal(report.request.nativeManaPayment ?? false, run.request.nativeManaPayment);
        return { ...run, report };
    });
    const main = results.filter(run => run.arm);
    const primary = main.filter(run => run.arm === "focused-breadth");
    const { applicationRevision, engineRevision, engineImplementationSha256, policy } = main[0].report;
    for (const run of results) {
        assert.equal(run.report.applicationRevision, applicationRevision);
        assert.equal(run.report.engineRevision, engineRevision);
        assert.equal(run.report.engineImplementationSha256, engineImplementationSha256);
    }
    for (const run of main.filter(run => run.arm !== "focused-breadth")) {
        const reference = primary.find(other => run.engineSeed === other.engineSeed);
        run.report.cells.forEach((cell, i) => assert.deepEqual(
            cell.coverage.broad.map(row => row.digest), reference.report.cells[i].coverage.broad.map(row => row.digest)));
    }
    const evidence = main.map(run => ({ id: run.id, engineSeed: run.engineSeed, arm: run.arm,
        cells: run.report.cells.map(cell => summarizeCell(cell, run.request)) }));
    const ordinary = evidence.filter(run => run.arm === "focused-breadth");
    const paired = common.conditions.map(condition => {
        const samplesByBatch = ordinary.map(run => plan.decks.map(deck => run.cells.find(cell =>
            cell.deck === deck && cell.condition === condition.pressure).ordinary));
        const groups = samplesByBatch.map(([baseline, variant]) => {
            const bySeed = new Map(variant.map(row => [row.seed, row]));
            return baseline.filter(row => bySeed.has(row.seed)).map(row => [row, bySeed.get(row.seed)]);
        });
        return { condition: condition.pressure, batches: groups.map(group => pairedStats(group)),
            cumulative: groups.map((_, index) => pairedStats(groups.slice(0, index + 1).flat())),
            eachBatch: samplesByBatch.map(decks => decks.map(stats)),
            cumulativeByDeck: samplesByBatch.map((_, index) => plan.decks.map((_, i) =>
                stats(samplesByBatch.slice(0, index + 1).flatMap(decks => decks[i])))),
        };
    });
    const completionAudit = results.filter(run => !run.arm).map(run => {
        const cell = run.report.cells[0];
        return { id: run.id, policy: run.report.policy, games: cell.coverage.broad.map(row => observe(row, focusCards[cell.deck])) };
    });
    const [original, enabled] = completionAudit.map(run => run.games);
    for (const i of [0, 1, 3]) assert.equal(original[i].digest, enabled[i].digest);
    assert.equal(original[2].failure, "SelectManaSourcesDecision");
    assert.equal(original[4].failedSource, "Goblin Balloon Brigade");
    assert.ok(enabled[4].rejected.some(row => row.at === original[4].attempts));
    assert.ok(complete(enabled[2]) && complete(enabled[4]));
    return { applicationRevision, engineRevision, engineImplementationSha256, policy, plan, paired, completionAudit, evidence };
}

function observe(row, card, before = Infinity, after = 0) {
    const ledger = row.production;
    const moments = ledger.timing?.moments ?? [];
    const wholeRoot = before === Infinity && (row.sharedActions ?? []).length === 0;
    const has = (kind, key) => moments.some(moment => moment.card === card && moment.kind === kind &&
        moment.at <= before && moment.at >= after) || (wholeRoot && row.coverage.includes(key + "/" + card));
    const span = at => at <= before && at > after;
    const batchRows = ledger.batches.map(batch => batch.evidence);
    const births = (ledger.inheritedBatches ?? Object.values(ledger.inheritedBirths ?? {})).concat(batchRows);
    const made = batchRows.filter(batch => span(batch.submission));
    const hits = ledger.dependency.hits.filter(hit => span(hit.at));
    const linked = hit => hit.tokenVisit == null ? undefined : producerFor(births, hit.tokenBirth, hit.tokenVisit);
    const slotHits = hits.filter(hit => linked(hit) === card || hit.source === card);
    const total = kind => sum(hits.filter(hit => hit.kind === kind && hit.evidence !== "OBSERVATION_ONLY").map(hit => hit.amount));
    const end = ledger.dependency.opponentLoss;
    return { seed: row.engineSeed, digest: row.digest, attempts: row.attempts, stop: row.stop, failure: row.failure,
        failedSource: row.failedSource, endTurn: row.endTurn, rejected: row.rejectedSubmissions,
        hand: has("HAND", "IN_HAND"), offer: has("OFFER", "OFFERED_CAST"), cast: has("CAST", "CAST"),
        entry: has("ENTRY", "ESTABLISHED"), attackOffer: has("ATTACK_OFFER", "unused"),
        attack: has("ATTACK", "unused"),
        pressured: !!ledger.disruption?.cast, boltLoss: !!ledger.disruption?.loss,
        terminal: !!end && span(end.at),
        tokens: sum(made.map(row => row.amount)),
        primaryTokens: sum(made.filter(row => row.source === common.decks[0].commander).map(row => row.amount)),
        unknownTokens: sum(made.filter(row => row.source == null).map(row => row.amount)),
        combat: total("COMBAT"), noncombat: total("OPPONENT_NONCOMBAT_DAMAGE"),
        explicitLifeLoss: total("OPPONENT_EXPLICIT_LIFE_LOSS"),
        unresolvedObjective: sum(hits.filter(hit => hit.evidence === "OBSERVATION_ONLY").map(hit => hit.amount)),
        unknownOriginDamage: sum(hits.filter(hit => (hit.token || hit.tokenVisit != null) && linked(hit) == null).map(hit => hit.amount)),
        slotTokens: sum(made.filter(row => row.source === card).map(row => row.amount)),
        slotDamage: sum(slotHits.map(hit => hit.amount)),
        slotBatches: made.filter(row => row.source === card).map(({ submission, resolutionId, sourceId, tokens, amount, evidence }) =>
            ({ submission, resolutionId, sourceId, tokens, amount, evidence })),
        slotHits: slotHits.map(hit => ({ ...hit, producer: linked(hit) })),
        mana: row.manaSpent, sacrifices: row.sacrifices,
    };
}

function summarizeCell(cell, request) {
    const { coverage: c, deck } = cell;
    const card = focusCards[deck];
    assert.equal(c.broad.length + cell.notStarted, request.samples);
    assert.equal(c.referenceAttempts, c.broadAttempts + c.diagnosticAttempts + c.branchAttempts);
    const timedOut = c.broad.some(row => row.stop === "TIME_LIMIT");
    if (!timedOut) {
        assert.equal(c.matchedBroadReproduced, c.broad.length);
        const matched = c.reference.slice(0, c.broad.length);
        assert.deepEqual(c.broad.map(row => row.digest), matched.map(row => row.digest));
        assert.deepEqual(c.broad.map(row => row.production), matched.map(row => row.production));
    }
    assert.ok(c.branchAttempts <= request.coverage.branchSubmissions);
    const replays = cell.games.flatMap(game => game.replay ? [game.replay] : []);
    assert.equal(replays.length, request.replaysPerCell);
    for (const replay of replays) {
        assert.equal(replay.replayed, true);
        assert.equal(replay.finalStateSha256, c.broad.find(row => row.engineSeed === replay.engineSeed).digest);
    }
    const reportedWins = count(c.broad, row => row.production.dependency.opponentLoss != null);
    assert.equal(reportedWins, cell.opponentLosses);
    for (const row of c.broad.concat(c.branches, c.reference)) {
        const { dependency, opposingCombatDamage } = row.production;
        assert.equal(sum(dependency.hits.filter(hit => hit.kind === "COMBAT").map(hit => hit.amount)), opposingCombatDamage);
        assert.ok(dependency.hits.every(hit => hit.tokenBirth == null ||
            (hit.tokenBirth <= hit.at && hit.tokenVisit != null)));
    }
    const ordinary = c.broad.map(row => observe(row, card));
    const extra = c.reference.slice(request.samples).map(row => observe(row, card));
    const focal = c.branches.filter(row => row.family?.startsWith("FOCAL_") || row.opening === card ||
        row.production.dependency.hits.some(hit => hit.source === card) ||
        row.production.batches.some(batch => batch.evidence.source === card));
    const contextKey = row => [row.engineSeed, row.prefix, row.prefixDigest, row.suffixSeed, row.family].join("/");
    const contexts = Object.groupBy(c.branches, contextKey);
    const branches = [];
    for (const key of new Set(focal.map(contextKey))) {
        const rows = contexts[key];
        const commonSteps = Math.min(...rows.map(row => row.attempts));
        branches.push({ seed: rows[0].engineSeed, family: rows[0].family, root: rows[0].prefix,
            rootTurn: rows[0].prefixTurn, digest: rows[0].prefixDigest, suffix: rows[0].suffixSeed, commonSteps,
            lanes: rows.map(row => ({ opening: row.opening, action: row.actions[0],
                window: observe(row, card, row.prefix + commonSteps, row.prefix),
                outcome: observe(row, card, Infinity, row.prefix),
            })),
        });
    }
    const slotSequences = new Set();
    for (const context of branches) for (const { opening, outcome } of context.lanes) {
        if (opening !== card && outcome.slotHits.length === 0 && outcome.slotTokens === 0) continue;
        const sequence = [context.family, opening,
            outcome.entry ? "ENTRY" : null, outcome.attack ? "ATTACK" : null,
            outcome.slotTokens ? "PRODUCTION" : null,
            ...new Set(outcome.slotHits.map(hit => (hit.producer == null ? "DIRECT_" : "LINKED_TOKEN_") + hit.kind)),
            outcome.terminal ? "TERMINAL" : null,
        ].filter(Boolean);
        slotSequences.add(sequence.join("/"));
    }
    return { deck, card, condition: conditionName(cell), ordinary, extra, branches,
        slotSequences: [...slotSequences].sort(),
        notStarted: cell.notStarted, matchedBroadReproduced: c.matchedBroadReproduced,
        allRoots: new Set(c.branches.map(contextKey)).size,
        rootSeeds: [...new Set(c.branches.map(row => row.engineSeed))].sort((a, b) => a - b),
        inspection: { generalPaths: c.branches.length, ordinaryCoverageKeys: c.reference.flatMap(row => row.coverage)
            .filter(key => key.endsWith("/" + card)).filter((key, index, keys) => keys.indexOf(key) === index),
        },
        eligible: c.eligibleContexts,
        stops: Object.fromEntries(Object.entries(Object.groupBy(c.branches, row => row.stop)).map(([key, rows]) => [key, rows.length])),
        branchCoverageKeys: [...new Set(c.branches.flatMap(row => row.coverage))].sort(),
        costs: { broad: c.broadAttempts, diagnostics: c.diagnosticAttempts, branch: c.branchAttempts,
            reference: c.referenceAttempts, replay: c.branchReplayAttempts,
            broadReplayAttempts: sum(replays.map(replay => count(replay.steps, step => step.submission != null))),
            broadNs: c.broadNs, discoveryNs: c.discoveryNs, branchNs: c.branchNs,
            referenceNs: c.referenceNs, replayNs: c.replayNs, branchEnumerationNs: c.branchEnumerationNs,
            referenceEnumerationNs: c.referenceEnumerationNs, ...c.costs,
        },
    };
}

function proportion(rows, key) {
    const n = rows.length;
    const k = count(rows, row => row[key]);
    const p = k / n;
    const z = 1.96;
    const scale = 1 + z * z / n;
    const center = (p + z * z / (2 * n)) / scale;
    const half = z * Math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / scale;
    return { n: k, rate: round(p), wilson95: [round(Math.max(0, center - half)), round(Math.min(1, center + half))] };
}

function distribution(values) {
    const sorted = sortNumbers(values);
    const n = sorted.length;
    return { total: sum(sorted), median: (sorted[(n - 1) >> 1] + sorted[n >> 1]) / 2,
        maximum: sorted.at(-1), withoutLargest: sum(sorted.slice(0, -1)) };
}

function stats(rows) {
    return { starts: rows.length, incomplete: count(rows, row => !complete(row)),
        sameGameFunnel: { castWithOffer: count(rows, row => row.offer && row.cast),
            entryWithOffer: count(rows, row => row.offer && row.entry),
            castWithoutPlainOffer: count(rows, row => !row.offer && row.cast),
            attackWithOffer: count(rows, row => row.attackOffer && row.attack) },
        incidence: Object.fromEntries(["hand", "offer", "cast", "entry", "attackOffer", "attack", "terminal", "slotProduction", "slotContribution"]
            .map(key => [key, proportion(rows.map(row => ({ ...row, slotProduction: row.slotTokens > 0,
                slotContribution: row.slotDamage > 0 })), key)])),
        magnitudes: Object.fromEntries(["tokens", "primaryTokens", "combat", "noncombat", "explicitLifeLoss", "unresolvedObjective", "unknownTokens", "unknownOriginDamage", "slotTokens", "slotDamage", "mana"]
            .map(key => [key, distribution(rows.map(row => row[key]))])),
    };
}

// Bonferroni over the four exact binomial tails for positive and negative discordance.
function terminalDifferenceInterval(n, positive, negative) {
    function lower(k) {
        if (k === 0) return 0;
        let left = 0;
        let right = 1;
        for (let i = 0; i < 40; i++) {
            const p = (left + right) / 2;
            let choose = 1;
            let tail = 0;
            for (let successes = 0; successes <= n; successes++) {
                if (successes >= k) tail += choose * p ** successes * (1 - p) ** (n - successes);
                choose *= (n - successes) / (successes + 1);
            }
            if (tail < 0.0125) left = p;
            else right = p;
        }
        return (left + right) / 2;
    }
    return [round(lower(positive) + lower(n - negative) - 1),
        round(1 - lower(n - positive) - lower(negative))];
}

function pairedStats(pairs, keys = ["hand", "offer", "entry", "terminal", "tokens", "combat", "noncombat", "slotDamage"]) {
    const n = pairs.length;
    const completePairs = pairs.filter(pair => pair.every(complete));
    function pairedMean(key) {
        const differences = pairs.map(([baseline, variant]) => Number(variant[key]) - Number(baseline[key]));
        let random = 16917;
        const draws = sortNumbers(Array.from({ length: 4096 }, () => {
            let total = 0;
            for (let j = 0; j < n; j++) {
                random = (Math.imul(1664525, random) + 1013904223) >>> 0;
                total += differences[Math.floor(random / 4294967296 * n)];
            }
            return total / n;
        }));
        return { mean: round(sum(differences) / n), percentile95: [round(draws[102]), round(draws[3993])],
            lower: count(differences, value => value < 0), higher: count(differences, value => value > 0) };
    }
    const terminal = pairedMean("terminal");
    return { pairs: n, completePairs: completePairs.length,
        terminalConservative95: terminalDifferenceInterval(n, terminal.higher, terminal.lower),
        differences: Object.fromEntries(keys.map(key => [key, key === "terminal" ? terminal : pairedMean(key)])),
        completeTerminalDelta: sum(completePairs.map(([b, v]) => Number(v.terminal) - Number(b.terminal))),
        interruptBoundsTerminalDelta: [
            sum(pairs.map(([b, v]) => Number(v.terminal) - Number(b.terminal || !complete(b)))),
            sum(pairs.map(([b, v]) => Number(v.terminal || !complete(v)) - Number(b.terminal))),
        ],
    };
}

// Two batches may share a native submission. A token must identify the matching batch.
const sameClock = [{ submission: 7, tokens: ["a", "b"], source: "one" },
    { submission: 7, tokens: ["c"], source: "two" }];
assert.equal(producerFor(sameClock, 7, { entityId: "c" }), "two");
assert.equal(producerFor(sameClock, 7, { entityId: "b" }), "one");
assert.equal(producerFor(sameClock, 7), undefined);
assert.equal(producerFor(sameClock, 7, { entityId: "missing" }), undefined);

module.exports = { complete, count, distribution, pairedStats, proportion, sum, terminalDifferenceInterval };

if (require.main === module) {
    const [mode, directory, output] = process.argv.slice(2);
    if (mode === "prepare") {
        fs.mkdirSync(directory, { recursive: true });
        for (const run of runs) fs.writeFileSync(path.join(directory, run.id + ".request.json"),
            JSON.stringify(run.request, null, 2) + "\n");
    } else if (mode === "summarize") {
        fs.writeFileSync(output, JSON.stringify(summarize(directory)) + "\n");
    } else {
        throw new Error("Use prepare <directory> or summarize <directory> <receipt>.");
    }
}
