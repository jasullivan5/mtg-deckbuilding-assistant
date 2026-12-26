const assert = require("node:assert/strict");
const fs = require("node:fs");

const [input, output, application, engine, baselinePath] = process.argv.slice(2);
assert.match(application, /^[a-f0-9]{40}$/);
assert.match(engine, /^[a-f0-9]{40}$/);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const lines = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, "")
    .replace(/\]\]><\/system-out>$/, ""));
const tagged = key => lines.filter(line => line.startsWith(key + " ")).map(line => line.slice(key.length + 1));
const [report] = tagged("CONVERSION_BROAD").map(JSON.parse);
const [broadNs] = tagged("CONVERSION_TIME").map(Number);
const roots = tagged("CONVERSION_ROOT").map(JSON.parse);
const constructionWindows = tagged("CONSTRUCTION_WINDOW").map(JSON.parse);
const construction = report.request.decks.length === 3;
assert.equal(report.engineRevision, engine);
assert.equal(report.request.decks.length, construction ? 3 : 1);
assert.equal(report.cells.length, construction ? 6 : 2);
const key = (deck, condition, seed) => JSON.stringify([deck, condition, seed]);
const windowByGame = new Map(constructionWindows.map(g => [key(g.deck, g.condition, g.seed), g.windows]));
const slotIndex = construction ? report.request.decks[0].library.indexOf("Goblin Piker") : -1;
if (construction) assert.ok(slotIndex >= 0);
const slots = new Map(report.request.decks.map(deck => [deck.id, deck.library[slotIndex]]));
function tally(xs, key) {
    const map = {};
    for (const x of xs) {
        const k = key(x);
        map[k] = (map[k] ?? 0) + 1;
    }
    return map;
}
const sum = (xs, f) => xs.reduce((a, x) => a + f(x), 0);
const occurrence = (xs, f) => xs.filter(f).length;
const selected = x => x.selectedAt != null;
const contributes = x => x.objectiveEvents?.length > 0;
const response = x => {
    const binding = x.responders ?? [];
    const values = Array.isArray(binding) ? binding.filter(x => typeof x === "string") : Object.values(binding);
    return values.includes("MATCH") ? "MATCH" : values.includes("UNKNOWN") ? "UNKNOWN" :
        values.length ? "NO_MATCH" : "ABSENT";
};

const games = report.cells.flatMap(cell => cell.games.map(game => {
    const { replay, ...compact } = game;
    return { condition: cell.condition.pressure, ...compact, replayDigest: replay?.finalStateSha256 ?? null,
        ...(construction ? { deck: cell.deck,
            access: windowByGame.get(key(cell.deck, cell.condition.pressure, game.engineSeed)) ?? {} } : {}) };
}));
const summary = report.cells.map(cell => {
    const games = cell.games;
    assert.equal(games.length + (cell.notStarted ?? 0), report.request.samples);
    const instances = games.flatMap(g => g.sacrificeConversion.instances);
    const checked = instances.filter(x => x.verifiedAtOpening);
    const paid = instances.filter(selected);
    const objectives = paid.flatMap(x => x.objectiveEvents ?? []);
    const slot = slots.get(cell.deck);
    const access = games.map(game => windowByGame.get(key(cell.deck, cell.condition.pressure, game.engineSeed)) ?? {});
    assert.equal(sum(games, g => g.sacrificeConversion.probeAttempts), instances.length);
    for (const x of instances) assert.ok(x.end !== "OPEN");
    const flags = [...new Set(games.flatMap(g => Object.keys(g.sacrificeConversion.windows)))].sort();
    return {
        condition: cell.condition.pressure, games: games.length,
        ...(construction ? {
            deck: cell.deck, slot, notStarted: cell.notStarted ?? 0, observedObjectives: cell.objectiveTotals,
            access: Object.fromEntries([...new Set(access.flatMap(Object.keys))].sort().map(k => [k, {
                games: occurrence(access, g => g[k] > 0), windows: sum(access, g => g[k] ?? 0),
            }])),
            slotPaid: occurrence(paid, x => x.payerName === slot),
            slotOutletUsed: occurrence(paid, x => x.sourceName === slot),
            slotOutletContributions: occurrence(paid, x => x.sourceName === slot && contributes(x)),
            slotResponses: tally(paid.flatMap(x => x.triggers ?? []).filter(t => t.name === slot), t => t.outcome ?? "UNRESOLVED"),
            slotResponseAmount: sum(paid, x => {
                const ids = new Set((x.triggers ?? []).filter(t => t.name === slot).map(t => t.id));
                return sum((x.objectiveEvents ?? []).filter(e => ids.has(e.resolution)), e => e.amount);
            }),
            sacrificePayments: sum(games, g => g.controlledSacrifices),
            focalCombatDamage: sum(games, g => g.combat?.focalCombatDamageToOpponent ?? 0),
        } : {}),
        attempts: sum(games, g => g.attempts), stops: cell.stops,
        incomplete: games.filter(g => !["TERMINAL", "TURN_LIMIT"].includes(g.stop))
            .map(g => [g.engineSeed, g.stop, g.failure, g.attempts]),
        opponentLosses: cell.opponentLosses, focalLosses: cell.focalLosses,
        blocks: sum(games, g => g.combat?.windowsWithStagedBlock ?? 0),
        windows: Object.fromEntries(flags.map(k => [k, {
            games: occurrence(games, g => g.sacrificeConversion.windows[k] > 0),
            count: sum(games, g => g.sacrificeConversion.windows[k] ?? 0),
        }])),
        gamesWithVerified: occurrence(games, g => g.sacrificeConversion.instances.some(x => x.verifiedAtOpening)),
        gamesWithSelection: occurrence(games, g => g.sacrificeConversion.instances.some(selected)),
        gamesWithContribution: occurrence(games, g => g.sacrificeConversion.instances.some(contributes)),
        instances: instances.length, verified: checked.length,
        probeBoundaries: tally(instances.filter(x => !x.verifiedAtOpening), x => x.probeFailure ?? "UNRESOLVED"),
        persistent: occurrence(instances, x => (x.windows ?? 1) > 1),
        repeatedWindows: sum(instances, x => (x.windows ?? 1) - 1),
        recurringEpisodes: sum(games, g => {
            const episodes = g.sacrificeConversion.instances;
            return episodes.length - new Set(episodes.map(x => JSON.stringify([x.source, x.ability, x.payer]))).size;
        }),
        verifiedEnds: tally(checked, x => x.end),
        verifiedSelected: occurrence(checked, selected),
        rejected: sum(instances, x => x.rejected ?? 0),
        selections: paid.length, activationOutcome: tally(paid, x => x.activationOutcome ?? "UNRESOLVED"),
        contributing: occurrence(paid, contributes),
        verifiedContributing: occurrence(checked, contributes),
        responses: tally(instances, response),
        selectedResponses: tally(paid, response),
        downstreamPayments: sum(paid, x => x.downstreamPayments ?? 0),
        objectiveAmounts: Object.fromEntries([...new Set(objectives.map(x => x.objective))].map(k =>
            [k, sum(objectives.filter(x => x.objective === k), x => x.amount)])),
        objectiveEvidence: tally(objectives, x => x.evidence),
        linkedTriggers: tally(paid.flatMap(x => x.triggers ?? []), t => t.outcome ?? "UNRESOLVED"),
        deferredAnnouncements: sum(paid, x => occurrence(x.triggers ?? [], t => t.announcedAt > x.selectedAt)),
        answeredPrompts: tally(paid.flatMap(x => x.prompts ?? []).filter(p => p.answeredAt != null), p => p.kind),
        targetAnswersWithStackIdentity: sum(paid, x => occurrence(x.prompts ?? [], p => p.announcedTrigger != null)),
        observerNs: sum(games, g => g.sacrificeConversion.observerNs),
    };
});

const rootSummary = roots.map(({ local, sampled, isolated, ...r }) => {
    const summarize = paths => {
        const episodes = paths.flatMap(path => path.receipt.instances).filter(selected);
        return {
            paths: paths.length, pathLengthSum: sum(paths, p => p.attempts),
            selected: episodes.length, stops: tally(paths, p => p.stop),
            outcomes: [...new Set(episodes.flatMap(x => (x.objectiveEvents ?? []).map(e => e.objective)))].sort(),
            fizzle: occurrence(episodes, x => x.activationOutcome === "FIZZLED"),
            contributing: occurrence(episodes, contributes),
            downstream: sum(episodes, x => x.downstreamPayments ?? 0),
            targets: [...new Set(episodes.map(x => JSON.stringify([x.source, x.payer, x.target ?? null])))].length,
            triggerTargets: [...new Set(episodes.flatMap(x => (x.triggers ?? [])
                .filter(t => t.targets.length > 0).map(t => JSON.stringify([x.payer, t.source, t.targets]))))].length,
            probes: sum(paths, p => p.receipt.probeAttempts),
        };
    };
    return { ...r, local: summarize(local), sampled: summarize(sampled), isolated: isolated && summarize(isolated) };
});
let comparison;
if (baselinePath) {
    const baseline = JSON.parse(fs.readFileSync(baselinePath, "utf8"));
    assert.deepEqual(report.request, baseline.request);
    assert.equal(report.engineRevision, baseline.engine);
    assert.equal(report.policy, baseline.policy);
    assert.deepEqual(rootSummary.map(r => [r.condition, r.seed, r.kind, r.prefix, r.digest]),
        baseline.rootSummary.map(r => [r.condition, r.seed, r.kind, r.prefix, r.digest]));
    function pathPlay(paths) {
        return paths.map(({ attempts, actions, stop, digest }) => ({ attempts, actions, stop, digest }));
    }
    for (const [index, root] of roots.entries()) {
        assert.equal(root.localAttempts, root.sampledAttempts);
        if (root.isolated) assert.deepEqual(pathPlay(root.isolated), pathPlay(baseline.roots[index].local));
    }
    function gamePlay({ objectives, sacrificeConversion, ...rest }) {
        return { ...rest, observed: Object.fromEntries(Object.entries(objectives).map(([k, v]) => [k, v.observed])) };
    }
    function episodePlay({ triggerIds, graveyardVisit, prompts, triggers, objectiveEvents, downstreamPayments, resourceUses, ...rest }) {
        return rest;
    }
    assert.equal(games.length, baseline.games.length);
    comparison = games.map((game, i) => {
        const old = baseline.games[i];
        assert.deepEqual(gamePlay(game), gamePlay(old));
        assert.deepEqual(game.sacrificeConversion.windows, old.sacrificeConversion.windows);
        const episodes = game.sacrificeConversion.instances;
        const past = old.sacrificeConversion.instances;
        assert.deepEqual(episodes.map(episodePlay), past.map(episodePlay));
        return {
            condition: game.condition, seed: game.engineSeed,
            newlyContributing: occurrence(episodes, (x, j) => contributes(x) && !contributes(past[j])),
            lostContribution: occurrence(past, (x, j) => contributes(x) && !contributes(episodes[j])),
        };
    });
}
const { request, definitions, discovery, policy } = report;
const candidateEvidence = construction ? {
    eligibility: tagged("CONSTRUCTION_CANDIDATE").map(JSON.parse),
    objective: tagged("CONSTRUCTION_PAYOFF").map(JSON.parse),
    relationships: tagged("CONSTRUCTION_RELATIONSHIP").map(JSON.parse),
} : undefined;
const receipt = JSON.stringify({ application, engine, broadNs, request, definitions, discovery, policy,
    candidateEvidence, summary, rootSummary, comparison }, null, 2)
    .slice(0, -2) + ',\n  "games": [\n' + games.map(row => "    " + JSON.stringify(row)).join(",\n") +
    '\n  ],\n  "roots": [\n' + roots.map(row => "    " + JSON.stringify(row)).join(",\n") + "\n  ]\n}\n";
assert.equal(JSON.parse(receipt).games.length, games.length);
fs.writeFileSync(output, receipt);
for (const row of summary) console.log(JSON.stringify(row));
for (const row of rootSummary) console.log(JSON.stringify(row));
