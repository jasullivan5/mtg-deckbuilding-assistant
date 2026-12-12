const fs = require("node:fs");
const path = require("node:path");
const { createHash } = require("node:crypto");
const { interaction } = require("./inspect-interactions.cjs");
const root = process.argv[2] || "generated/model-c-allocation";

const sum = values => values.reduce((a, b) => a + b, 0);
const count = (rows, match) => rows.filter(match).length;
const select = (o, keys) => Object.fromEntries(keys.map(k => [k, o[k]]));
const tremors = row => row.damageSources["Impact Tremors"] || 0;
const clue = row => !!(tremors(row) && row.spells["Goblin Instigator"]);
const stoppedAt = (rows, turn) => rows.filter(row => row.stop === "TURN_LIMIT" && row.turn === turn);
const lifePairs = rows => rows.reduce((out, row) => {
    out[row.life] = (out[row.life] || 0) + 1;
    return out;
}, {});
function meanSeat2(rows) {
    return rows.length ? sum(rows.map(row => Number(row.life.split("/")[1]))) / rows.length : null;
}

const reports = {};
for (const phase of ["pilot", "matrix"]) {
    const dir = path.join(root, phase);
    if (!fs.existsSync(dir)) continue;
    for (const file of fs.readdirSync(dir).filter(f => f.startsWith("run-") && f.endsWith(".json")).sort()) {
        const raw = fs.readFileSync(path.join(dir, file));
        reports[file.slice(4, -5)] = { report: JSON.parse(raw), rawBytes: raw.length,
            rawSha256: createHash("sha256").update(raw).digest("hex") };
    }
}

function summarize({ report: r, rawBytes, rawSha256 }) {
    const rows = r.trajectories;
    // All study positions start on native turn 1.
    const short = stoppedAt(rows, 9);
    const long = stoppedAt(rows, 21);
    const eligible = rows.filter(row => row.checkpoint);
    const continued = eligible.filter(row => row.checkpoint.continued);
    return { ...select(r, ["application", "engine", "runtime", "policy", "allocation", "samplesStarted",
        "wallNs", "enumerationNs", "processNs", "traceReplayNs", "heapPeakBytes", "accepted", "submitted", "decisions",
        "distinctOrderedOpeningHands", "distinctProjectedOutcomes", "stops", "failureReasons", "terminalWinners"]),
        seeds: [r.request.engineSeed, r.request.policySeed, r.request.allocation?.seed ?? null],
        limits: select(r.request, ["samples", "turns", "actions", "seconds"]),
        short: short.length, long: long.length, shortLifePairs: lifePairs(short), longLifePairs: lifePairs(long),
        meanSeat2AtLong: meanSeat2(long),
        visibleEligible: count(eligible, row => row.checkpoint.publicCreatures >= 2),
        visibleContinued: count(continued, row => row.checkpoint.publicCreatures >= 2),
        eventKinds: Object.keys(r.events), actionKinds: Object.keys(r.actionKinds),
        damageEvents: sum(rows.map(tremors)), clueCount: count(rows, clue),
        newCluesAfterCheckpoint: count(continued, row => clue(row) && !clue({
            damageSources: row.checkpoint.prefixDamageSources, spells: row.checkpoint.prefixSpells
        })),
        rawBytes, rawSha256,
        replays: r.traces.map(t => select(t, ["sample", "engineSeed", "policySeed", "checkpointSubmissions", "finalStateSha256", "replayed"]))
    };
}

const audit = {};
for (const batch of ["A", "B"]) {
    const full = reports["audit-" + batch + "-both-long"]?.report.trajectories;
    if (!full) continue;
    for (const policy of ["random", "visible"]) {
        const mixed = reports["audit-" + batch + "-both-" + policy]?.report.trajectories;
        if (!mixed) continue;
        const pairs = mixed.filter(row => row.checkpoint).map(row => [row, full[row.sample]]);
        const seen = pairs.filter(([a]) => a.checkpoint.continued);
        const skipped = pairs.filter(([a]) => !a.checkpoint.continued);
        const after = ([a,b]) => clue(b) && !clue({
            damageSources: a.checkpoint.prefixDamageSources, spells: a.checkpoint.prefixSpells
        });
        audit[batch + "-" + policy] = {
            compared: pairs.length,
            continued: seen.length,
            resumedRowsMatchFull: count(seen, ([a,b]) => JSON.stringify({ ...a, checkpoint: null }) === JSON.stringify(b)),
            newCluesReached: count(seen, after),
            newCluesSkipped: count(skipped, after),
            skippedBelowCriterion: count(skipped, pair => after(pair) && pair[0].checkpoint.publicCreatures < 2),
            skippedClueIndices: skipped.filter(after).map(([a]) => a.sample),
            terminalReached: count(seen, ([,b]) => b.stop === "TERMINAL"),
            terminalSkipped: count(skipped, ([,b]) => b.stop === "TERMINAL"),
            skippedTerminalIndices: skipped.filter(([,b]) => b.stop === "TERMINAL").map(([a]) => a.sample)
        };
    }
}

const witnesses = {};
const terminalWitnesses = {};
for (const [key, { report }] of Object.entries(reports).filter(([key]) => key.startsWith("audit-"))) {
    const pair = report.traces.map(interaction).find(Boolean);
    if (pair) witnesses[key] = pair;
    const terminal = report.traces.find(t => t.stop === "TERMINAL");
    if (terminal) {
        const last = terminal.steps.at(-1);
        terminalWitnesses[key] = { ...select(terminal, ["sample", "engineSeed", "policySeed", "finalStateSha256"]),
            turn: last.turn, step: last.step, end: last.events
                .filter(e => ["GameEndedEvent", "PlayerLostEvent", "DamageDealtEvent"].includes(e.type))
                .map(e => select(e, ["type", "winnerId", "playerId", "reason", "sourceName", "targetId", "amount"])) };
    }
}

const shortHeader = { audit, witnesses, terminalWitnesses };
const runs = Object.entries(reports).map(([key, run]) => {
    const fields = Object.entries(summarize(run)).map(([k, v]) => `      "${k}": ${JSON.stringify(v)}`);
    return `    "${key}": {\n${fields.join(",\n")}\n    }`;
});
console.log(JSON.stringify(shortHeader, null, 2).slice(0, -2) + ',\n  "runs": {\n' + runs.join(",\n") + '\n  }\n}');
