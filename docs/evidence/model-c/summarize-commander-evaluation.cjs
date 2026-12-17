const assert = require("node:assert/strict");
const fs = require("node:fs");

const [, , input, output, baseline] = process.argv;
const report = JSON.parse(fs.readFileSync(input, "utf8"));
assert(["commander-evaluation-v1", "commander-evaluation-v2", "commander-evaluation-v3"].includes(report.schema));
const receipt = {
    schema: report.schema,
    applicationRevision: report.applicationRevision,
    engineRevision: report.engineRevision,
    engineImplementationSha256: report.engineImplementationSha256,
    policy: report.policy,
    cells: report.cells.map(({ games, ...cell }) => {
        assert.equal(games.length + cell.notStarted, cell.requested);
        assert.equal(Object.values(cell.stops).reduce((sum, count) => sum + count, 0), games.length);
        return {
            ...cell,
            games: games.map(({ replay, objectives, ...game }) => {
                assert(!replay || replay.replayed);
                return {
                    ...game,
                    replayDigest: replay?.finalStateSha256 ?? null,
                    objectives: Object.fromEntries(Object.entries(objectives).map(([objective, observation]) => {
                        const { examples, ...counts } = observation;
                        return [objective, { ...counts, witness: examples.find(example =>
                            example.linkedProductionAt !== null || example.onOpponentLossTransaction) ?? null }];
                    })),
                };
            }),
        };
    }),
};
const { cells, ...provenance } = receipt;
const blocks = cells.map(({ games, ...cell }) =>
    "    " + JSON.stringify(cell).slice(0, -1) + ',\n      "games": [\n' +
    games.map(game => "        " + JSON.stringify(game)).join(",\n") + "\n      ]\n    }");
fs.writeFileSync(output, JSON.stringify(provenance, null, 2).slice(0, -2) +
    ',\n  "cells": [\n' + blocks.join(",\n") + "\n  ]\n}\n");

if (baseline) {
    const previous = JSON.parse(fs.readFileSync(baseline, "utf8"));
    const key = cell => JSON.stringify([cell.deck, cell.condition]);
    const comparable = ["openingHand", "stop", "failure", "turn", "attempts", "rejected", "life", "lossReasons",
        "manaSpent", "landsPlayed", "commandCosts", "pressure", "libraryReorders", "replayDigest"];
    const summary = receipt.cells.map(cell => {
        const old = previous.cells.find(peer => key(peer) === key(cell));
        assert(old, `Missing baseline cell ${key(cell)}`);
        assert.equal(cell.requested, old.requested);
        assert.equal(cell.notStarted, old.notStarted);
        const changedAt = cell.games.flatMap(game => {
            const peer = old.games.find(candidate => candidate.engineSeed === game.engineSeed &&
                candidate.policySeed === game.policySeed);
            assert(peer, `Missing baseline seed ${game.engineSeed}`);
            const intervention = [...game.optionCompletions, ...game.escapeCompletions]
                .map(event => event.attempt).sort((left, right) => left - right)[0];
            if (intervention !== undefined) return [{ seed: game.engineSeed, attempt: intervention, from: peer.stop, to: game.stop }];
            for (const field of comparable) assert.deepEqual(game[field], peer[field],
                `Unexpected ${field} drift in ${cell.deck}/${cell.condition.pressure}/${game.engineSeed}`);
            return [];
        });
        return { deck: cell.deck, condition: cell.condition, oldStops: old.stops, stops: cell.stops,
            oldTotals: old.objectiveTotals, totals: cell.objectiveTotals, changedAt };
    });
    for (const cell of summary) console.log(JSON.stringify(cell));
}
