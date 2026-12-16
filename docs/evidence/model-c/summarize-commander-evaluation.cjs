const assert = require("node:assert/strict");
const fs = require("node:fs");

const [, , input, output] = process.argv;
const report = JSON.parse(fs.readFileSync(input, "utf8"));
assert.equal(report.schema, "commander-evaluation-v1");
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
fs.writeFileSync(output, JSON.stringify(receipt, null, 2) + "\n");
