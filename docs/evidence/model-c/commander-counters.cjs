const fs = require("node:fs");
const path = require("node:path");
const assert = require("node:assert/strict");
const plan = require("./commander-counters-plan.json");

const objective = "PLUS_ONE_COUNTER_PLACEMENT";
const cards = Object.values(plan.packages).flat();
const read = file => JSON.parse(fs.readFileSync(file, "utf8"),
    (key, value, context) => key === "suffixSeed" && typeof value === "number" ? context.source : value);
const sum = values => values.reduce((total, n) => total + n, 0);
const requests = plan.seeds.map(seed => ({
    decks: Object.entries(plan.packages).map(([id, slot]) => ({
        id, commander: plan.commander, library: [...Array(plan.forests).fill("Forest"), ...plan.shared, ...slot],
    })),
    objectives: [objective], conditions: plan.conditions, engineSeed: seed, policySeed: seed + plan.policyOffset,
    samples: plan.samples, turns: plan.turns, actions: plan.actions, secondsPerCell: plan.secondsPerCell,
    replaysPerCell: plan.replaysPerCell, comparative: true, nativeManaPayment: true, countedSelfZonePayment: true,
    coverage: { ...plan.coverage, focusPackages: plan.packages },
}));

function compact(observation) {
    const { counters, observed, sources } = observation;
    const extra = sum(Object.values(counters.modifierExtra));
    assert.equal(observed, counters.baseQuantity + extra + counters.unresolvedQuantity);
    return {
        events: counters.events, placed: observed, boundRequests: counters.boundRequests, base: counters.baseQuantity,
        extra, unresolved: counters.unresolvedQuantity, uncertainRecipients: counters.uncertainRecipientEvents,
        sources, modifiers: counters.modifierExtra, opportunities: counters.targetOpportunities,
        dependentMana: counters.dependentMana, combat: counters.combatDamage, counteredCombat: counters.combatDamageFromCounteredCreatures,
    };
}

function capture(file, request) {
    const report = read(file);
    assert.deepEqual(report.request.decks, request.decks);
    for (const key of ["engineSeed", "policySeed", "samples", "turns", "actions"])
        assert.equal(report.request[key], request[key]);
    assert.deepEqual(report.request.conditions, request.conditions);
    assert.equal(report.cells.length, 4);
    const discovery = report.discovery.map(({ deck, findings, unsupported }) => ({
        deck, unsupported, findings: findings.filter(row => cards.includes(row.card) || row.card === plan.commander),
    }));
    for (const entry of discovery) for (const card of [plan.commander, ...plan.packages[entry.deck]]) {
        assert.ok(entry.findings.some(row => row.card === card && row.verdict === "MATCH" &&
            (entry.deck === "amplification" && card !== plan.commander ? row.counterModifier : row.counterPlacement)), card);
    }
    const cells = report.cells.map((cell, index) => {
        const { coverage } = cell;
        assert.equal(coverage.matchedBroadReproduced, cell.games.length);
        const ordinary = cell.games.map((game, i) => {
            if (i < plan.replaysPerCell) assert.equal(game.replay.replayed, true);
            const observation = game.objectives[objective];
            const landmarks = game.capabilities.filter(row => cards.includes(row.card) || row.card === plan.commander);
            return { seed: game.engineSeed, policy: game.policySeed, digest: coverage.broad[i].digest,
                stop: game.stop, failure: game.failure, attempts: game.attempts, terminal: game.lossReasons, life: game.life,
                manaSpent: game.manaSpent, banked: game.battlefieldPlusOneCounters, pressure: game.pressure, landmarks,
                ...compact(observation), modifierExamples: observation.examples.filter(row => row.placement.modifier) };
        });
        const branches = coverage.branches.map(lane => {
            const w = lane.matchedWindow;
            const meaningful = lane.family.startsWith("COUNTER_") || lane.family === "FOCAL_CAST";
            if (w) {
                assert.equal(w.fromExclusive, lane.prefix);
                assert.ok(w.throughInclusive - lane.prefix <= lane.attempts);
                assert.ok(w.resources.manaSpent <= lane.manaSpent);
                const siblings = coverage.branches.filter(other => other.engineSeed === lane.engineSeed && other.prefix === lane.prefix &&
                    other.prefixDigest === lane.prefixDigest && other.family === lane.family && other.suffixSeed === lane.suffixSeed &&
                    other.matchedWindow?.throughInclusive === w.throughInclusive &&
                    other.matchedWindow?.observedSiblings === w.observedSiblings);
                if (siblings.length === w.observedSiblings)
                    assert.equal(w.throughInclusive - lane.prefix, Math.min(...siblings.map(other => other.attempts)));
                const observed = w.objectives[objective];
                for (const event of [...observed.examples, ...observed.counters.targetOpportunities, ...observed.counters.dependentMana]) {
                    const at = event.at ?? event.submission;
                    assert.ok(at > w.fromExclusive && at <= w.throughInclusive);
                }
            }
            return { seed: lane.engineSeed, at: lane.prefix, turn: lane.prefixTurn, digest: lane.prefixDigest, suffix: lane.suffixSeed,
                attempts: lane.attempts, terminalDigest: lane.digest, family: lane.family, opening: lane.opening,
                action: lane.actions[0], stop: lane.stop, failure: lane.failure,
                window: w && { through: w.throughInclusive, siblings: w.observedSiblings, offered: w.offeredSiblings,
                    resources: w.resources, terminal: w.terminal, ...compact(w.objectives[objective]),
                    examples: meaningful ? w.objectives[objective].examples.slice(0, 4) : undefined } };
        });
        return { deck: cell.deck, condition: cell.condition.pressure, requested: cell.requested, ordinary, branches,
            eligibleContexts: coverage.eligibleContexts, work: report.comparison.cells[index].work };
    });
    return { seed: request.engineSeed, applicationRevision: report.applicationRevision, engineRevision: report.engineRevision,
        engineImplementationSha256: report.engineImplementationSha256, policy: report.policy,
        discovery, cells, pairs: report.comparison.pairs };
}

const metrics = {
    placed: row => row.placed, events: row => row.events, base: row => row.base, extra: row => row.extra,
    unresolved: row => row.unresolved, banked: row => row.banked, opportunities: row => row.opportunities.length,
    dependentMana: row => sum(row.dependentMana.map(event => event.amount)), combat: row => row.combat,
    counteredCombat: row => row.counteredCombat, manaSpent: row => row.manaSpent,
    opponentLoss: row => Number("opponent" in row.terminal), focalLoss: row => Number("focal" in row.terminal),
};
const complete = row => ["TERMINAL", "TURN_LIMIT", "ACTION_LIMIT"].includes(row.stop);

function combine(batches) {
    const cells = batches[0].cells.map(({ deck, condition }, index) => {
        const grouped = batches.map(batch => batch.cells[index]);
        const ordinary = grouped.flatMap(cell => cell.ordinary);
        return { deck, condition, ordinary, requested: sum(grouped.map(cell => cell.requested)) };
    });
    const totals = cells.map(({ ordinary, ...cell }) => ({
        ...cell, started: ordinary.length, complete: ordinary.filter(complete).length,
        metrics: Object.fromEntries(Object.entries(metrics).map(([key, measure]) => [key,
            { total: sum(ordinary.map(measure)), games: ordinary.filter(row => measure(row) > 0).length }])),
    }));
    const pairs = [];
    for (let left = 0; left < cells.length; left++) for (let right = left + 1; right < cells.length; right++) {
        const a = cells[left], b = cells[right];
        if (a.deck !== b.deck && a.condition !== b.condition) continue;
        const bySeed = new Map(b.ordinary.map(row => [`${row.seed}/${row.policy}`, row]));
        const paired = a.ordinary.flatMap(row => {
            const other = bySeed.get(`${row.seed}/${row.policy}`);
            return other ? [[row, other]] : [];
        });
        assert.equal(bySeed.size, b.ordinary.length);
        const compared = paired.filter(([x, y]) => complete(x) && complete(y));
        pairs.push({ left, right, paired: paired.length, complete: compared.length,
            rightMinusLeftComplete: Object.fromEntries(Object.entries(metrics).map(([key, measure]) => {
                const deltas = compared.map(([x, y]) => measure(y) - measure(x));
                return [key, { total: sum(deltas), positive: deltas.filter(x => x > 0).length,
                    negative: deltas.filter(x => x < 0).length }];
            })) });
    }
    return { totals, pairs };
}

const [mode, directory, output] = process.argv.slice(2);
if (mode === "prepare") {
    fs.mkdirSync(directory, { recursive: true });
    for (const request of requests) fs.writeFileSync(path.join(directory, request.engineSeed + ".request.json"),
        JSON.stringify(request, null, 2) + "\n");
} else if (mode === "summarize") {
    const batches = requests.map(request => capture(path.join(directory, request.engineSeed + ".result.json"), request));
    fs.writeFileSync(output, JSON.stringify({ combined: combine(batches), batches }) + "\n");
} else throw new Error("Use prepare <directory> or summarize <directory> <receipt>.");
