const assert = require("node:assert/strict");
const fs = require("node:fs");
const counters = require("./commander-counters-plan.json");
const judith = require("./judith-opportunity-receipt.json").request;

const common = {
    samples: 3, turns: 30, actions: 1000, secondsPerCell: 60, replaysPerCell: 1, comparative: true,
    nativeActionCompletion: true, nativeManaPayment: true, countedSelfZonePayment: true,
    coverage: { rootsPerCell: 3, branchSubmissions: 384, opportunityDiscovery: true },
};
const requests = {
    rishkar: {
        ...common, decks: [{
            id: "amplification", commander: counters.commander,
            library: [...Array(counters.forests).fill("Forest"), ...counters.shared, ...counters.packages.amplification],
        }], objectives: ["PLUS_ONE_COUNTER_PLACEMENT"], conditions: counters.conditions.slice(0, 1),
        engineSeed: 840005, policySeed: 850005,
    },
    judith: {
        ...common, decks: judith.decks, objectives: judith.objectives, conditions: judith.conditions.slice(1),
        engineSeed: 475000, policySeed: 485000, turns: 32, actions: 1350,
    },
};

function read(path) {
    return JSON.parse(fs.readFileSync(path, "utf8"), (key, value, context) =>
        key === "suffixSeed" && typeof value === "number" ? context.source : value);
}

const ms = ns => Math.round(ns / 1e6);
const realizations = paths => [...new Set(paths.flatMap(path =>
    path.coverage.filter(key => key.startsWith("REALIZED_") || key.startsWith("LINKED/"))))].sort();
const endpoints = paths => paths.map(({ engineSeed, attempts, stop, failure, digest, coverage }) => ({
    engineSeed, attempts, stop, failure, digest, realized: realizations([{ coverage }]),
}));

function summarize(result) {
    assert.equal(result.cells.length, 1);
    const { coverage } = result.cells[0];
    const { broad, branches, reference, costs } = coverage;
    assert.equal(coverage.matchedBroadReproduced, result.request.samples);
    assert.equal(coverage.referenceAttempts,
        coverage.broadAttempts + coverage.diagnosticAttempts + coverage.branchAttempts);
    for (const path of branches) {
        assert.ok(path.prefixDigest && path.actions?.length);
        if (path.matchedWindow) {
            const { fromExclusive, throughInclusive, resources } = path.matchedWindow;
            assert.equal(fromExclusive, path.prefix);
            assert.ok(throughInclusive > fromExclusive);
            assert.ok(Number.isInteger(resources.opponentCombatDamage));
        }
    }
    return {
        applicationRevision: result.applicationRevision,
        engineRevision: result.engineRevision,
        engineImplementationSha256: result.engineImplementationSha256,
        request: result.request,
        eligibleContexts: coverage.eligibleContexts,
        submissions: {
            broad: coverage.broadAttempts, diagnostic: coverage.diagnosticAttempts,
            branch: coverage.branchAttempts, ordinary: coverage.referenceAttempts,
            branchReplay: coverage.branchReplayAttempts, unsharedBranchReplay: costs.unsharedBranchReplayAttempts,
        },
        milliseconds: {
            broad: ms(coverage.broadNs), discoveryWithinBroad: ms(coverage.discoveryNs),
            broadReplayWithinBroad: ms(costs.broadReplayNs),
            branch: ms(coverage.branchNs), branchReplay: ms(coverage.replayNs), ordinary: ms(coverage.referenceNs),
        },
        matchedBroadReproduced: coverage.matchedBroadReproduced,
        realizedCoverage: { guided: realizations([...broad, ...branches]), ordinary: realizations(reference) },
        broad: endpoints(broad),
        ordinary: endpoints(reference),
        branches: branches.map(path => ({
            ...endpoints([path])[0], family: path.family, opening: path.opening,
            policySeed: path.policySeed, suffixSeed: path.suffixSeed, prefix: path.prefix,
            prefixDigest: path.prefixDigest, prefixTurn: path.prefixTurn, endTurn: path.endTurn,
            action: path.actions?.[0], rejectedSubmissions: path.rejectedSubmissions,
            openingPayments: path.payments?.filter(payment => payment.selectedAt === path.prefix + 1)
                .map(({ sourceName, payerName, selectedAt, activationOutcome, triggers, objectiveEvents }) =>
                    ({ sourceName, payerName, selectedAt, activationOutcome, triggers, objectiveEvents })),
            window: path.matchedWindow && {
                ...path.matchedWindow, objectives: Object.fromEntries(Object.entries(path.matchedWindow.objectives)
                    .map(([objective, value]) => [objective, { ...value, examples: undefined }])),
            },
        })),
    };
}

const [mode, ...files] = process.argv.slice(2);
if (mode === "summarize") {
    assert.ok(files.length, "Supply one or more raw results.");
    process.stdout.write(JSON.stringify(files.map(path => summarize(read(path))), null, 2) + "\n");
} else {
    if (!requests[mode]) throw new Error("Use rishkar, judith, or summarize.");
    process.stdout.write(JSON.stringify(requests[mode], null, 2) + "\n");
}
