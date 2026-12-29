const assert = require("node:assert/strict");
const fs = require("node:fs");
const plan = require("./commander-counters-plan.json");
const objective = "PLUS_ONE_COUNTER_PLACEMENT";

const common = {
    decks: Object.entries(plan.packages).map(([id, cards]) => ({
        id, commander: plan.commander, library: [...Array(plan.forests).fill("Forest"), ...plan.shared, ...cards],
    })),
    conditions: plan.conditions, objectives: [objective], nativeActionCompletion: true, nativeManaPayment: true,
    countedSelfZonePayment: true, comparative: true, secondsPerCell: 60, turns: 30, actions: 1000, replaysPerCell: 1,
};
const pilot = { ...common, conditions: plan.conditions.slice(0, 1), engineSeed: 840000, policySeed: 850000, samples: 4,
    coverage: { rootsPerCell: 2, branchSubmissions: 192, focusPackages: plan.packages } };
const study = { ...common, engineSeed: 840004, policySeed: 850004, samples: 8,
    coverage: { rootsPerCell: 4, branchSubmissions: 432, focusPackages: plan.packages, focusPackageCastsOnly: true } };

const sum = values => values.reduce((total, value) => total + value, 0);
const read = file => JSON.parse(fs.readFileSync(file, "utf8"), (key, value, context) =>
    key === "suffixSeed" && typeof value === "number" ? context.source : value);

function realized(observation) {
    const c = observation.counters;
    const namedExtra = sum(Object.values(c.modifierExtra));
    assert.equal(observation.observed, c.baseQuantity + namedExtra + c.unresolvedQuantity);
    return { added: observation.observed, namedExtra, unresolved: c.unresolvedQuantity,
        dependentMana: sum(c.dependentMana.map(mana => mana.amount)), combat: c.combatDamage,
        counteredCombat: c.combatDamageFromCounteredCreatures, placements: observation.sources,
        modifierExamples: observation.examples.filter(example => example.placement?.modifier) };
}

function summarize(file, request) {
    const result = read(file);
    assert.match(result.applicationRevision, /^[0-9a-f]{40}$/);
    assert.equal(result.engineRevision, "c9d40dbc163fb1ea486805b0c542027c98c2f7e4");
    assert.equal(result.cells.length, request.decks.length * request.conditions.length);
    for (const key of Object.keys(request).filter(key => key !== "conditions" && key !== "coverage")) {
        assert.deepEqual(result.request[key], request[key]);
    }
    assert.deepEqual(result.request.conditions, request.conditions.map(cond => ({ earliestTurn: null, ...cond })));
    for (const key of Object.keys(request.coverage)) assert.deepEqual(result.request.coverage[key], request.coverage[key]);
    const cells = result.cells.map(cell => {
        const paths = cell.coverage;
        const cards = plan.packages[cell.deck];
        const established = path => cards.filter(card => path.coverage.includes("ESTABLISHED/" + card));
        const pairs = row => established(row).map(card => row.engineSeed + "/" + card);
        const broadPairs = new Set(paths.broad.flatMap(pairs));
        const targetedPairs = new Set([...paths.broad, ...paths.branches].flatMap(pairs));
        const referencePairs = new Set(paths.reference.flatMap(pairs));
        assert.equal(cell.games.length, request.samples);
        assert.equal(paths.matchedBroadReproduced, request.samples);
        assert.ok(paths.branchAttempts <= request.coverage.branchSubmissions);
        assert.equal(paths.referenceAttempts, paths.broadAttempts + paths.diagnosticAttempts + paths.branchAttempts);
        assert.equal(cell.games[0].replay.replayed, true);
        if (request.coverage.focusPackageCastsOnly) {
            assert.ok(paths.branches.every(branch => branch.family === "FOCAL_CAST"));
            assert.ok(Object.keys(paths.eligibleContexts).every(family => family === "FOCAL_CAST"));
            const roots = new Map();
            for (const branch of paths.branches) {
                const key = [branch.engineSeed, branch.prefix, branch.suffixSeed].join("/");
                if (!roots.has(key)) roots.set(key, branch);
            }
            assert.ok(roots.size <= request.coverage.rootsPerCell);
            for (const root of roots.values()) {
                const game = cell.games.find(row => row.engineSeed === root.engineSeed);
                const first = game.capabilities.find(row => row.card === root.opening && row.stage === "PLAIN_CAST_OFFER");
                assert.ok(cards.includes(root.opening));
                assert.equal(root.prefix, first.at);
            }
        }
        return { deck: cell.deck, condition: cell.condition.pressure,
            work: { broad: paths.broadAttempts, diagnostic: paths.diagnosticAttempts, branch: paths.branchAttempts,
                reference: paths.referenceAttempts, branchReplay: paths.branchReplayAttempts,
                broadMs: Math.round((paths.broadNs - paths.costs.broadReplayNs) / 1e6),
                discoveryMs: Math.round(paths.discoveryNs / 1e6), branchMs: Math.round(paths.branchNs / 1e6),
                referenceMs: Math.round(paths.referenceNs / 1e6), branchReplayMs: Math.round(paths.replayNs / 1e6),
                broadReplayMs: Math.round(paths.costs.broadReplayNs / 1e6) },
            eligible: paths.eligibleContexts,
            coverage: { broad: [...broadPairs].sort(), targeted: [...targetedPairs].sort(), ordinary: [...referencePairs].sort() },
            broad: cell.games.map((game, i) => {
                const observation = game.objectives[objective];
                const milestones = (game.capabilities ?? []).filter(item => cards.includes(item.card));
                const firstEstablishment = milestones.find(item => item.stage === "ESTABLISHED");
                return { seed: game.engineSeed, digest: paths.broad[i].digest, stop: game.stop, reason: game.failure,
                    attempts: game.attempts, rejected: game.rejected, life: game.life, loss: game.lossReasons,
                    milestones, pressure: game.pressure, manaSpent: game.manaSpent, banked: game.battlefieldPlusOneCounters,
                    fixedTargetPromptsAfterEstablishing: firstEstablishment &&
                        observation.counters.targetOpportunities.filter(prompt => prompt.at > firstEstablishment.at).length,
                    ...realized(observation) };
            }),
            branches: paths.branches.map(branch => {
                const w = branch.matchedWindow;
                if (w) {
                    assert.equal(w.fromExclusive, branch.prefix);
                    assert.ok(w.throughInclusive - branch.prefix <= branch.attempts);
                }
                return { seed: branch.engineSeed, family: branch.family, prefix: branch.prefix, prefixTurn: branch.prefixTurn,
                    prefixDigest: branch.prefixDigest, suffix: branch.suffixSeed, opening: branch.opening,
                    digest: branch.digest, attempts: branch.attempts, stop: branch.stop, reason: branch.failure,
                    established: established(branch), rejects: branch.rejectedSubmissions ?? [],
                    window: w && { through: w.throughInclusive, siblings: w.observedSiblings, offered: w.offeredSiblings,
                        manaSpent: w.resources.manaSpent, terminal: w.terminal, ...realized(w.objectives[objective]) } };
            }),
            reference: paths.reference.map(path => ({ seed: path.engineSeed, digest: path.digest,
                attempts: path.attempts, stop: path.stop, reason: path.failure, established: established(path) })),
        };
    });
    return { application: result.applicationRevision, engine: result.engineRevision, implementation: result.engineImplementationSha256,
        policy: result.policy, seed: request.engineSeed, samples: request.samples, turns: request.turns,
        actions: request.actions, coverage: request.coverage, cells };
}

const [mode, first, second] = process.argv.slice(2);
const output = mode === "pilot" ? pilot : mode === "study" ? study :
    mode === "summarize" ? { pilot: summarize(first, pilot), study: summarize(second, study) } :
    assert.fail("Use pilot, study or summarize <pilot-result> <study-result>.");
process.stdout.write(JSON.stringify(output, null, 2) + "\n");
