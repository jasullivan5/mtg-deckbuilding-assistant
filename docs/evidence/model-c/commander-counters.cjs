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

// The follow-up selects only from opening hands in a separate seed block. The
// package still occupies identical slots across arms, with native shuffling.
const scout = { ...requests[0], decks: [requests[0].decks[0]], conditions: [plan.conditions[0]],
    engineSeed: 841000, policySeed: 851000, samples: 8, turns: 1, actions: 1, replaysPerCell: 0 };
delete scout.coverage;
const coverageControl = { from: "Generous Ent", to: "Vastwood Gorger" };

function exposureRequest(directory) {
    const result = read(path.join(directory, "exposure-scout.result.json"));
    assert.deepEqual(result.request.decks, scout.decks);
    assert.equal(result.request.engineSeed, scout.engineSeed);
    assert.equal(result.request.actions, 1);
    const hands = result.cells[0].games.map(game => game.openingHand);
    assert.equal(hands.length, scout.samples);
    // Prioritize the number of starts with some package access, then evenness
    // across the three slots. Ties follow the frozen library order.
    const candidates = plan.shared.filter(card => card !== coverageControl.from).map(card => ({
        card, starts: hands.flatMap((hand, i) => hand.includes(card) ? [i] : []),
    })).filter(candidate => candidate.starts.length > 0);
    let selected;
    let best = -1;
    for (let i = 0; i < candidates.length; i++) for (let j = i + 1; j < candidates.length; j++)
        for (let k = j + 1; k < candidates.length; k++) {
            const slots = [candidates[i], candidates[j], candidates[k]];
            const coverage = new Set(slots.flatMap(slot => slot.starts)).size;
            const score = (scout.samples + 1) * coverage + Math.min(...slots.map(slot => slot.starts.length));
            if (score > best) {
                selected = slots;
                best = score;
            }
        }
    assert.ok(selected);
    const request = { ...requests[0], engineSeed: scout.engineSeed, policySeed: scout.policySeed, samples: scout.samples,
        decks: requests[0].decks.map(deck => {
            const library = deck.library.map(card => card === coverageControl.from ? coverageControl.to : card);
            selected.forEach((slot, index) => {
                const before = library.indexOf(slot.card);
                const after = library.indexOf(plan.packages[deck.id][index]);
                [library[before], library[after]] = [library[after], library[before]];
            });
            return { ...deck, library };
        }),
        coverage: { ...requests[0].coverage, branchSubmissions: 1728 },
    };
    return { selected, hands, request };
}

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
    assert.deepEqual(report.request.conditions, request.conditions.map(condition => ({ earliestTurn: null, ...condition })));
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
            const landmarks = (game.capabilities ?? []).filter(row => cards.includes(row.card) || row.card === plan.commander);
            return { seed: game.engineSeed, policy: game.policySeed, digest: coverage.broad[i].digest,
                stop: game.stop, failure: game.failure, attempts: game.attempts, terminal: game.lossReasons, life: game.life,
                manaSpent: game.manaSpent, banked: game.battlefieldPlusOneCounters, pressure: game.pressure, landmarks,
                openingPackage: game.openingHand.filter(card => plan.packages[cell.deck].includes(card)),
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

function largestPlacementWitness(report) {
    const cell = report.cells[0];
    const game = cell.games.reduce((largest, row) =>
        row.objectives[objective].observed > largest.objectives[objective].observed ? row : largest);
    assert.equal(game.replay?.replayed, true);
    const rows = game.replay.steps.filter(row => row.submission != null);
    const transactions = rows.flatMap((row, i) => {
        const additions = row.events.filter(event => event.type === "CountersAddedEvent" && event.counterType === "PLUS_ONE_PLUS_ONE");
        return additions.length ? [{ at: i + 1, turn: row.turn, additions,
            resolutions: row.events.filter(event => event.type === "AbilityResolvedEvent") }] : [];
    });
    const peak = transactions.reduce((largest, row) =>
        sum(row.additions.map(event => event.amount)) > sum(largest.additions.map(event => event.amount)) ? row : largest);
    const [resolution] = peak.resolutions;
    assert.equal(peak.resolutions.length, 1);
    function activates(row, id) {
        return row.events.some(event => event.type === "AbilityActivatedEvent" && event.abilityEntityId === id);
    }
    const action = rows.find(row => activates(row, resolution.abilityEntityId)).submission;
    const activations = rows.flatMap((row, i) => {
        if (row.submission.sourceId !== action.sourceId || row.submission.abilityId !== action.abilityId) return [];
        const accepted = row.events.filter(event => event.type === "AbilityActivatedEvent" && event.sourceId === action.sourceId &&
            event.abilityEntityId != null && !event.isManaAbility);
        assert.equal(accepted.length, 1);
        return [{ at: i + 1, abilityEntityId: accepted[0].abilityEntityId,
            manaSpentEvents: row.events.filter(event => event.type === "ManaSpentEvent") }];
    });
    const ids = new Set(activations.map(row => row.abilityEntityId));
    return { seed: game.engineSeed, deck: cell.deck, condition: cell.condition, stop: game.stop, life: game.life,
        objectiveQuantity: game.objectives[objective].observed, battlefieldQuantity: game.battlefieldPlusOneCounters, action,
        activations, resolutions: transactions.filter(row => row.resolutions.some(event => ids.has(event.abilityEntityId))) };
}

const [mode, directory, output] = process.argv.slice(2);
function writeRequest(name, request) {
    fs.writeFileSync(path.join(directory, name + ".request.json"), JSON.stringify(request, null, 2) + "\n");
}
if (mode === "prepare") {
    fs.mkdirSync(directory, { recursive: true });
    for (const request of requests) writeRequest(request.engineSeed, request);
    writeRequest("exposure-scout", scout);
} else if (mode === "exposure") {
    writeRequest("exposure", exposureRequest(directory).request);
} else if (mode === "summarize") {
    const batches = requests.map(request => capture(path.join(directory, request.engineSeed + ".result.json"), request));
    function format({ cells, ...batch }) {
        const cellsJson = cells.map(({ ordinary, branches, ...cell }) =>
            `{${JSON.stringify(cell).slice(1, -1)},\n"ordinary":[\n${ordinary.map(row => JSON.stringify(row)).join(",\n")}` +
            `\n],\n"branches":[\n${branches.map(row => JSON.stringify(row)).join(",\n")}\n]}`);
        return `{${JSON.stringify(batch).slice(1, -1)},\n"cells":[\n${cellsJson.join(",\n")}\n]}`;
    }
    const exposure = exposureRequest(directory);
    const conditional = capture(path.join(directory, "exposure.result.json"), exposure.request);
    for (const cell of conditional.cells) for (const game of cell.ordinary) {
        const index = game.seed - exposure.request.engineSeed;
        const expected = plan.packages[cell.deck].filter((_, slot) => exposure.selected[slot].starts.includes(index));
        assert.deepEqual([...game.openingPackage].sort(), expected.sort());
    }
    const selection = JSON.stringify({ slots: exposure.selected, scoutHands: exposure.hands, coverageControl });
    const combined = JSON.stringify(combine(batches), null, 2);
    const witness = largestPlacementWitness(read(path.join(directory, "exposure.result.json")));
    fs.writeFileSync(output, `{"combined":${combined},\n"batches":[\n${batches.map(format).join(",\n")}` +
        `\n],\n"exposureSelection":${selection},\n"exposure":${format(conditional)},` +
        `\n"largestPlacementWitness":${JSON.stringify(witness)}\n}\n`);
} else throw new Error("Use prepare <directory>, exposure <directory>, or summarize <directory> <receipt>.");
