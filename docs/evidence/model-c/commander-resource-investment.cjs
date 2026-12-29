const fs = require("node:fs");
const assert = require("node:assert/strict");
const plan = require("./commander-counters-plan.json");

const objective = "PLUS_ONE_COUNTER_PLACEMENT";
const request = {
    decks: Object.entries(plan.packages).map(([id, slot]) => ({
        id, commander: plan.commander, library: [...Array(plan.forests).fill("Forest"), ...plan.shared, ...slot],
    })),
    objectives: [objective], conditions: plan.conditions, engineSeed: 840000, policySeed: 850000,
    samples: 4, turns: 26, actions: 800, secondsPerCell: 60, replaysPerCell: 1,
    comparative: true, nativeManaPayment: true, countedSelfZonePayment: true,
    coverage: { rootsPerCell: 3, branchSubmissions: 192, focusPackages: plan.packages },
};

function outcomes(observation) {
    const { counters, observed } = observation;
    const attributedExtra = Object.values(counters.modifierExtra).reduce((total, value) => total + value, 0);
    assert.equal(observed, counters.baseQuantity + attributedExtra + counters.unresolvedQuantity);
    return {
        countersAdded: observed, placements: counters.events, attributedExtra, unresolvedCounters: counters.unresolvedQuantity,
        counterDependentMana: counters.dependentMana, combat: counters.combatDamage,
        combatFromCounteredCreatures: counters.combatDamageFromCounteredCreatures,
    };
}

function summarize(file) {
    const result = JSON.parse(fs.readFileSync(file, "utf8"), (key, value, context) =>
        key === "suffixSeed" && typeof value === "number" ? context.source : value);
    for (const key of ["decks", "engineSeed", "policySeed", "samples", "turns", "actions", "objectives"])
        assert.deepEqual(result.request[key], request[key]);
    assert.equal(result.cells.length, 4);
    return {
        applicationRevision: result.applicationRevision, engineRevision: result.engineRevision,
        engineImplementationSha256: result.engineImplementationSha256, policy: result.policy,
        discovery: result.discovery.map(({ deck, findings }) => {
            const wanted = [plan.commander, ...plan.packages[deck]];
            return { deck, cards: wanted.map(card => {
                const row = findings.find(item => item.card === card);
                assert.equal(row?.verdict, "MATCH", card);
                assert.ok(card !== plan.commander && deck === "amplification" ? row.counterModifier : row.counterPlacement);
                return card;
            }) };
        }),
        cells: result.cells.map(cell => {
            const { coverage, games, deck, condition } = cell;
            assert.equal(games.length, request.samples);
            assert.equal(coverage.matchedBroadReproduced, games.length);
            assert.ok(coverage.branchAttempts <= request.coverage.branchSubmissions);
            assert.equal(games[0].replay.replayed, true);
            const roots = new Set(coverage.branches.map(branch => [branch.engineSeed, branch.prefix, branch.family].join("/")));
            assert.ok(roots.size <= request.coverage.rootsPerCell);
            return { deck, condition,
                work: {
                    broad: coverage.broadAttempts, branches: coverage.branchAttempts, reference: coverage.referenceAttempts,
                    branchReplay: coverage.branchReplayAttempts,
                },
                starts: games.map((game, i) => ({
                    seed: game.engineSeed, policySeed: game.policySeed, attempts: game.attempts, stop: game.stop,
                    failure: game.failure, finalDigest: coverage.broad[i].digest, life: game.life, losses: game.lossReasons,
                    packageLandmarks: (game.capabilities ?? []).filter(row => plan.packages[deck].includes(row.card)),
                    pressure: game.pressure, manaSpentReceipt: game.manaSpent, banked: game.battlefieldPlusOneCounters,
                    ...outcomes(game.objectives[objective]),
                })),
                windows: coverage.branches.map(branch => {
                    const window = branch.matchedWindow;
                    if (window) {
                        assert.equal(window.fromExclusive, branch.prefix);
                        assert.ok(window.throughInclusive - branch.prefix <= branch.attempts);
                    }
                    return { seed: branch.engineSeed, family: branch.family, turn: branch.prefixTurn,
                        prefix: branch.prefix, prefixDigest: branch.prefixDigest, suffixSeed: branch.suffixSeed,
                        opening: branch.opening, stop: branch.stop, attempts: branch.attempts, endDigest: branch.digest,
                        window: window && { through: window.throughInclusive, observedSiblings: window.observedSiblings,
                            offeredSiblings: window.offeredSiblings, manaSpentReceipt: window.resources.manaSpent,
                            landsPlayed: window.resources.landsPlayed, terminal: window.terminal,
                            ...outcomes(window.objectives[objective]) },
                    };
                }),
            };
        }),
    };
}

if (process.argv[2] === "request") {
    process.stdout.write(JSON.stringify(request, null, 2) + "\n");
} else if (process.argv[2] === "summarize") {
    process.stdout.write(JSON.stringify(summarize(process.argv[3]), null, 2) + "\n");
} else {
    throw new Error("Use request or summarize <evaluation result>.");
}
