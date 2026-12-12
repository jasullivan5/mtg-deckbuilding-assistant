const fs = require("node:fs");
const path = require("node:path");
const { createHash } = require("node:crypto");
const { interaction } = require("./inspect-interactions.cjs");
const root = process.argv[2] || "generated/model-c-branching";
const fields = (o, keys) => Object.fromEntries(keys.map(key => [key, o[key]]));
const clue = row => !!(row.spells["Goblin Instigator"] && row.damageSources["Impact Tremors"]);
const finalHorizon = row => row.stop === "TURN_LIMIT" && row.turn === 21;
const count = (rows, match) => rows.filter(match).length;
const withoutLineage = row => ({ ...row, branch: null });
const sum = values => values.reduce((a, b) => a + b, 0);

function summarize(report) {
    const rows = report.trajectories;
    const originals = rows.filter(row => !row.branch?.ordinal);
    const siblings = rows.filter(row => row.branch?.ordinal > 0).map(row => [originals[row.sample], row]);
    const comparable = siblings.filter(([a, b]) => finalHorizon(a) && finalHorizon(b));
    const horizon = originals.filter(finalHorizon);
    return {
        ...fields(report, ["application", "engine", "runtime", "policy", "branching", "allocation", "samplesStarted",
            "distinctOrderedOpeningHands", "distinctProjectedOutcomes", "wallNs", "enumerationNs", "processNs",
            "traceReplayNs", "heapPeakBytes", "submitted", "accepted", "stops", "failureReasons", "terminalWinners"]),
        seeds: [report.request.engineSeed, report.request.policySeed, report.request.allocation?.seed ?? null,
            report.request.allocation?.suffixSeed ?? null],
        limits: fields(report.request, ["samples", "turns", "actions", "seconds"]),
        paths: rows.length,
        shortEnds: count(rows, row => row.stop === "TURN_LIMIT" && row.turn === 9),
        longEnds: count(rows, finalHorizon),
        uniqueParentsAtLong: new Set(rows.filter(finalHorizon).map(row => row.sample)).size,
        distinctLongLifePairs: new Set(rows.filter(finalHorizon).map(row => row.life)).size,
        originalMeanSeat2AtLong: horizon.length ? sum(horizon.map(row => Number(row.life.split("/")[1]))) / horizon.length : null,
        distinctClueParents: new Set(rows.filter(clue).map(row => row.sample)).size,
        originalClues: count(originals, clue),
        siblingOnlyClueParents: [...new Set(siblings.filter(([a, b]) => !clue(a) && clue(b)).map(([a]) => a.sample))],
        siblingPairs: siblings.length,
        sameHorizonPairs: comparable.length,
        differingSameHorizonLifePairs: count(comparable, ([a, b]) => a.life !== b.life),
        differingSameHorizonBoardSizes: count(comparable, ([a, b]) => a.battlefieldSizes !== b.battlefieldSizes),
        differingStops: count(siblings, ([a, b]) => a.stop !== b.stop),
        nativeTremorsPlayerDamageEvents: report.damageAmounts["Impact Tremors:1:player"] || 0,
        eventKinds: Object.keys(report.events),
        actionKinds: Object.keys(report.actionKinds),
        traces: report.traces.map(t => fields(t, ["sample", "engineSeed", "policySeed", "checkpointSubmissions",
            "branch", "finalStateSha256", "replayed"]))
    };
}

const runs = {}, reports = {};
for (const phase of ["pilot", "matrix"]) {
    const dir = path.join(root, phase);
    if (!fs.existsSync(dir)) continue;
    for (const filename of fs.readdirSync(dir).filter(f => f.startsWith("run-") && f.endsWith(".json")).sort()) {
        const label = (filename === "run-warmup.json" ? phase + "-" : "") + filename.slice(4, -5);
        const raw = fs.readFileSync(path.join(dir, filename));
        const report = JSON.parse(raw);
        reports[label] = report;
        runs[label] = { ...summarize(report), rawBytes: raw.length, rawSha256: createHash("sha256").update(raw).digest("hex") };
    }
}

const auditedPaths = {}, pairedTraces = {}, nativeWitnesses = {};
for (const batch of ["A", "B"]) {
    const single = reports[`audit-${batch}-both-single`];
    const branched = reports[`audit-${batch}-both-branched`];
    if (!single || !branched) continue;
    const originals = branched.trajectories.filter(row => !row.branch?.ordinal);
    auditedPaths[batch] = {
        compared: single.trajectories.length,
        identical: count(single.trajectories, row =>
            JSON.stringify(row) === JSON.stringify(withoutLineage(originals[row.sample]))),
        continued: count(single.trajectories, row => row.checkpoint?.continued)
    };
    for (const trace of branched.traces.filter(t => t.branch?.ordinal > 0)) {
        const original = branched.traces.find(t => t.sample === trace.sample && t.branch?.ordinal === 0);
        if (!original) continue;
        const prefix = trace.checkpointSubmissions;
        const equalPrefix = JSON.stringify(original.opening) === JSON.stringify(trace.opening) &&
            JSON.stringify(original.steps.slice(0, prefix)) === JSON.stringify(trace.steps.slice(0, prefix));
        const difference = trace.steps.findIndex((step, index) =>
            JSON.stringify(step.submission) !== JSON.stringify(original.steps[index]?.submission));
        pairedTraces[batch] = {
            engineSeed: trace.engineSeed, policySeed: trace.policySeed, suffixPolicySeed: trace.branch.suffixPolicySeed,
            prefixSubmissions: prefix, equalPrefix, firstDifferentSubmissionIndex: difference,
            originalAction: original.steps[difference]?.submission, siblingAction: trace.steps[difference]?.submission,
            original: fields(originals[trace.sample], ["stop", "life", "battlefieldSizes"]),
            sibling: fields(branched.trajectories.find(row => row.sample === trace.sample &&
                row.branch?.ordinal === trace.branch.ordinal), ["stop", "life", "battlefieldSizes"]),
            originalDigest: original.finalStateSha256, siblingDigest: trace.finalStateSha256
        };
        break;
    }
    for (const trace of branched.traces) {
        const witness = interaction(trace);
        if (witness) nativeWitnesses[`${batch}-${trace.branch?.ordinal || 0}`] ??=
            { branch: trace.branch, checkpointSubmissions: trace.checkpointSubmissions, ...witness };
    }
}

const heading = JSON.stringify({ auditedPaths, pairedTraces, nativeWitnesses }, null, 2).slice(0, -2);
const compact = Object.entries(runs).map(([label, row]) =>
    `    "${label}": {\n${Object.entries(row).map(([k,v]) => `      "${k}": ${JSON.stringify(v)}`).join(",\n")}\n    }`);
console.log(heading + ',\n  "runs": {\n' + compact.join(",\n") + '\n  }\n}');
