const assert = require("node:assert/strict");
const fs = require("node:fs");
const plan = require("./commander-counters-plan.json");

const request = {
    decks: Object.entries(plan.packages).map(([id, cards]) => ({
        id, commander: plan.commander,
        library: [...Array(plan.forests).fill("Forest"), ...plan.shared, ...cards],
    })),
    objectives: ["PLUS_ONE_COUNTER_PLACEMENT"], conditions: plan.conditions, comparative: true,
    nativeManaPayment: true, countedSelfZonePayment: true, engineSeed: 840000, policySeed: 850000,
    samples: 4, turns: 26, actions: 800, secondsPerCell: 60, replaysPerCell: 2,
};

const complete = new Set(["TURN_LIMIT", "ACTION_LIMIT", "TERMINAL"]);
const received = file => JSON.parse(fs.readFileSync(file, "utf8"));
const submitted = game => game.replay.steps.filter(step => step.submission);
const result = game => ({
    stop: game.stop, reason: game.failure, turn: game.turn, submitted: game.attempts,
    accepted: game.attempts - game.rejected, complete: complete.has(game.stop),
    replayed: game.replay?.replayed ?? false, replayDigest: game.replay?.finalStateSha256,
});

function summarize(beforeFile, afterFile) {
    const before = received(beforeFile), after = received(afterFile);
    for (const field of ["applicationRevision", "engineRevision", "engineImplementationSha256"]) {
        assert.equal(before[field], after[field]);
    }
    assert.equal(before.engineRevision, "bcd946eae55c5a082d5930d759bf581129e8ee0a");
    assert.equal(before.request.nativeActionCompletion ?? false, false);
    assert.equal(after.request.nativeActionCompletion, true);
    const { nativeActionCompletion, ...matched } = after.request;
    assert.deepEqual(matched, before.request);
    for (const key of ["decks", "objectives", "engineSeed", "policySeed", "samples", "turns", "actions", "secondsPerCell", "replaysPerCell"]) {
        assert.deepEqual(matched[key], request[key]);
    }
    assert.deepEqual(matched.conditions, request.conditions.map(condition => ({ earliestTurn: null, ...condition })));

    const cells = before.cells.map((cell, ci) => {
        const candidate = after.cells[ci];
        assert.deepEqual([cell.deck, cell.condition], [candidate.deck, candidate.condition]);
        assert.equal(cell.games.length, request.samples);
        assert.equal(candidate.games.length, request.samples);
        const games = cell.games.map((game, gi) => {
            const continued = candidate.games[gi];
            assert.deepEqual([game.engineSeed, game.policySeed], [continued.engineSeed, continued.policySeed]);
            assert.deepEqual(game.openingHand, continued.openingHand);
            let witness;
            if (gi < request.replaysPerCell) {
                assert.equal(game.replay.replayed, true);
                assert.equal(continued.replay.replayed, true);
                assert.deepEqual(game.replay.opening, continued.replay.opening);
                if (game.stop === "UNSUPPORTED_OFFER" && game.failure === "Forestcycling Generous Ent") {
                    const steps = submitted(continued);
                    assert.deepEqual(steps.slice(0, game.attempts), submitted(game));
                    const next = steps[game.attempts];
                    assert.equal(next.candidate, game.failure);
                    assert.equal(next.submission.type, "TypecycleCard");
                    assert.notEqual(next.outcome.type, "Rejected");
                    const source = next.submission.cardId;
                    assert.ok(next.events.some(event => event.type === "ZoneChangeEvent" &&
                        event.entityId === source && event.fromZone === "Hand" && event.toZone === "Graveyard"));
                    const activation = next.events.find(event => event.type === "AbilityActivatedEvent" &&
                        event.sourceId === source && event.abilityEntityId);
                    assert.ok(activation);
                    const resolutionIndex = steps.findIndex((step, index) => index > game.attempts &&
                        step.events.some(event => event.type === "AbilityResolvedEvent" &&
                            event.abilityEntityId === activation.abilityEntityId));
                    assert.ok(resolutionIndex > game.attempts);
                    const resolution = steps[resolutionIndex];
                    const selection = resolution.submission.response;
                    assert.equal(selection?.type, "CardsSelectedResponse");
                    assert.ok(resolution.events.some(event => event.type === "LibraryShuffledEvent"));
                    const fetched = resolution.events.filter(event => event.type === "ZoneChangeEvent" &&
                        event.fromZone === "Library" && event.toZone === "Hand");
                    assert.deepEqual(fetched.map(event => event.entityId), selection.selectedCards);
                    assert.deepEqual(fetched.map(event => event.entityName), ["Forest"]);
                    witness = { sharedSubmissions: game.attempts, nextSubmission: next.submission,
                        outcome: next.outcome.type, activationId: activation.abilityEntityId,
                        resolutionSubmission: resolutionIndex + 1, selection, fetched: fetched.map(event => event.entityName) };
                }
            } else if (complete.has(game.stop)) {
                assert.deepEqual(game, continued);
            }
            return { seed: game.engineSeed, policySeed: game.policySeed, legacy: result(game),
                enabled: result(continued), witness };
        });
        const work = [before, after].map(report => {
            const { broadNs, broadReplayNs, broadReplaySubmissions } = report.comparison.cells[ci].work;
            return { gameplayMs: Math.round((broadNs - broadReplayNs) / 1e6),
                replayMs: Math.round(broadReplayNs / 1e6), replaySubmissions: broadReplaySubmissions };
        });
        return { deck: cell.deck, condition: cell.condition, work, games };
    });
    assert.equal(cells.length, request.decks.length * request.conditions.length);
    assert.equal(cells.flatMap(cell => cell.games).filter(game => game.witness).length, 8);
    return { application: before.applicationRevision, engine: before.engineRevision,
        engineImplementation: before.engineImplementationSha256,
        policies: [before.policy, after.policy], budget: {
            turns: request.turns, submissionsPerGame: request.actions, secondsPerCell: request.secondsPerCell,
            startsPerCell: request.samples, replaysPerCell: request.replaysPerCell,
        }, cells };
}

const [mode, first, second] = process.argv.slice(2);
const output = mode === "legacy" ? request
    : mode === "completion" ? { ...request, nativeActionCompletion: true }
    : mode === "summarize" ? summarize(first, second)
    : assert.fail("Use legacy, completion or summarize <legacy-result> <completion-result>.");
process.stdout.write(JSON.stringify(output, null, 2) + "\n");
