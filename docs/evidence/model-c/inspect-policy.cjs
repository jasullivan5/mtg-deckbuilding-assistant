const fs = require("node:fs");
const path = require("node:path");
const { createHash } = require("node:crypto");
const { chainEvidence } = require("./inspect-transfer.cjs");
const { inspectTrace: inspectDeathTrace } = require("./inspect-deaths.cjs");

const root = process.argv[2] ?? "generated/model-c-policy";
const pick = (value, keys) => Object.fromEntries(keys.map(k => [k, value[k]]));
const sum = (rows, fn) => rows.reduce((total, row) => total + fn(row), 0);
const count = (rows, fn) => rows.filter(fn).length;
const mean = values => values.length ? sum(values, x => x) / values.length : null;
const sha = bytes => createHash("sha256").update(bytes).digest("hex");
const equal = (a, b) => JSON.stringify(a) === JSON.stringify(b);
const long = row => row.stop === "TURN_LIMIT" && row.turn === 21;

function deathObservation(row) {
    // Keep native submission indices while giving the existing linker the selected full transactions.
    const steps = Array.from({ length: row.submissions }, () => ({ events: [] }));
    for (const entry of row.entryEvidence) steps[entry.submission - 1] = {
        turn: entry.turn, step: entry.stepBefore, submission: entry.action, events: entry.events
    };
    return inspectDeathTrace({ steps }, row);
}

function retain(witnesses, key, label, row, detail, trace) {
    if (!witnesses[key] || (!witnesses[key].trace && trace)) witnesses[key] = { label,
        ...pick(row, ["engineSeed", "policySeed", "sample", "life", "stop"]), trace: trace?.finalStateSha256, detail };
}

function summarize(report, label, witnesses, deathPaths) {
    const { entryEvidence: spec, preference = "UNFRAMED" } = report.request;
    const rows = report.trajectories;
    const horizon = rows.filter(long);
    const traces = new Map(report.traces.map(trace => [trace.sample, trace]));
    const verified = (trace, row) => row.entryEvidence.every(entry => {
        const step = trace.steps[entry.submission - 1];
        if (step?.turn !== entry.turn) return false;
        if (spec.includeDeathTransactions) return equal(step.events, entry.events) && equal(step.submission, entry.action);
        return entry.events.every(event => step.events.some(native => equal(event, native)));
    });
    const replays = report.traces.map(trace => ({ ...pick(trace, ["sample", "engineSeed", "policySeed", "finalStateSha256", "replayed"]),
        extractMatches: verified(trace, rows.find(row => row.sample === trace.sample)) }));
    for (const row of rows) {
        const trace = traces.get(row.sample);
        const first = trace?.steps.findIndex(step => step.originalProposal);
        if (first >= 0) {
            const step = trace.steps[first];
            retain(witnesses, `${preference}:replacement`, label, row, { index: first, ...pick(step,
                ["turn", "step", "originalProposal", "submission", "outcome"]),
                castCard: step.events.find(e => e.type === "SpellCastEvent")?.cardName, eventKinds: step.events.map(e => e.type) }, trace);
        }
    }
    const result = {
        ...pick(report, ["application", "engine", "runtime", "policy", "wallNs", "enumerationNs", "processNs", "traceReplayNs",
            "samplesStarted", "accepted", "submitted", "heapPeakBytes", "stops", "failureReasons", "terminalWinners",
            "preferenceEvidence", "distinctProjectedOutcomes", "distinctOrderedOpeningHands"]),
        request: { ...pick(report.request, ["engineSeed", "policySeed", "turns", "actions", "samples", "seconds", "entryEvidence"]), preference },
        horizons: horizon.length,
        horizonSeat2Mean: mean(horizon.map(r => Number(r.life.split("/")[1]))),
        pass: report.actionKinds.PassPriority ?? 0,
        lands: report.actionKinds.PlayLand ?? 0,
        casts: report.actionKinds.CastSpell ?? 0,
        activations: report.actionKinds.ActivateAbility ?? 0,
        fizzleEvents: report.events.AbilityFizzledEvent ?? 0,
        actionKinds: Object.keys(report.actionKinds),
        eventKinds: Object.keys(report.events),
        replays
    };
    if (spec.includeDeathTransactions) {
        const paths = rows.map(row => ({ row, ...deathObservation(row) }));
        const receipts = paths.flatMap(p => p.receipts);
        const triggerPairs = triggers => count(triggers, t => t.status === "pairedLifeChange");
        deathPaths[label] = paths.map(p => ({ ...pick(p.row, ["engineSeed", "policySeed", "life", "stop"]),
            paid: count(p.receipts, r => r.paid), fizzled: count(p.receipts, r => r.fizzle),
            linkedDespiteFizzle: sum(p.receipts.filter(r => r.fizzle), r => triggerPairs(r.payoff)) }));
        const projection = path => ({ triggers: path.triggers, receipts: path.receipts.map(r =>
            pick(r, ["origin", "action", "paid", "fizzle", "payoff", "directDamage", "standingPayoffs"])) });
        for (const p of paths) {
            const trace = traces.get(p.row.sample);
            if (trace) replays.find(t => t.sample === trace.sample).deathLinksMatch =
                equal(projection(p), projection(inspectDeathTrace(trace, p.row)));
            const linkedFizzled = p.receipts.find(r => r.fizzle && triggerPairs(r.payoff));
            if (linkedFizzled) retain(witnesses, `${preference}:fizzleWithPayoff`, label, p.row, linkedFizzled, trace);
            const linked = p.receipts.find(r => triggerPairs(r.payoff));
            if (linked) retain(witnesses, `${preference}:linkedDeath`, label, p.row, linked, trace);
        }
        result.deaths = {
            offeredParents: count(rows, r => r.producerOffers.firstActivationTurn),
            activatedParents: count(paths, p => p.receipts.length),
            paid: count(receipts, r => r.paid),
            fizzled: count(receipts, r => r.paid && r.fizzle),
            fizzledSelfTarget: count(receipts, r => r.paid && r.fizzle && r.action.targets.some(t => t.entityId === r.origin.sourceId)),
            directDamage: sum(receipts, r => sum(r.directDamage, d => d.amount)),
            linkedPairs: sum(receipts, r => triggerPairs(r.payoff)),
            linkedDespiteFizzle: sum(receipts.filter(r => r.fizzle), r => triggerPairs(r.payoff)),
            allPayoffPairs: sum(paths, p => triggerPairs(p.triggers)),
            unlinkedOrAmbiguousPayoffs: sum(paths, p => count(p.triggers, t => t.status !== "pairedLifeChange"))
        };
    } else {
        const activation = spec.producer === "Krenko, Mob Boss";
        const profile = { ...spec, mechanism: activation ? "activation" : "spell", quantity: activation ? null : 3 };
        const paths = rows.map(row => chainEvidence(row, profile).filter(c => c.isolated && c.tokens.length));
        result.production = {
            activationOfferedParents: count(rows, r => r.producerOffers.firstActivationTurn),
            activatedParents: count(rows, r => r.entryEvidence.some(t => t.events.some(e =>
                e.type === "AbilityActivatedEvent" && e.sourceName === spec.producer))),
            producingParents: count(paths, p => p.length),
            firstProductionTurn: mean(paths.flatMap(p => p[0]?.turn ?? [])),
            tokens: sum(paths, p => sum(p, c => c.tokens.length)),
            completedPayoffParents: count(paths, p => p.some(c => c.status === "complete")),
            tokenCombatParents: count(paths, p => p.some(c => c.combat.length))
        };
    }
    return result;
}

const runs = {}, witnesses = {}, definitions = {}, replayComparisons = {}, selectedTraces = {}, deathPaths = {}, hashes = {};
for (const phase of ["pilot", "matrix"]) {
    const folder = path.join(root, phase);
    if (!fs.existsSync(folder)) continue;
    for (const file of fs.readdirSync(folder).filter(f => f.startsWith("run-") && f.endsWith(".json")).sort()) {
        const label = file === "run-warmup.json" ? `${phase}-warmup` : file.slice(4, -5);
        const bytes = fs.readFileSync(path.join(folder, file));
        const report = JSON.parse(bytes);
        for (const def of report.definitions) definitions[def.name] = def;
        if (/^(?:[AB]|witness)-/.test(label)) selectedTraces[label] = report.traces;
        hashes[label] = sha(JSON.stringify(report.trajectories));
        runs[label] = { ...summarize(report, label, witnesses, deathPaths), rawBytes: bytes.length, sha256: sha(bytes) };
    }
}
for (const [label, guided] of Object.entries(selectedTraces).filter(([k]) => !k.endsWith("-reference"))) {
    const reference = selectedTraces[label.replace(/[^-]+$/, "reference")] ?? [];
    const pairs = guided.flatMap(trace => {
        const peer = reference.find(t => t.engineSeed === trace.engineSeed);
        return peer ? [[peer, trace]] : [];
    });
    const comparison = pairs.flatMap(([a, b]) => {
        const common = b.steps.findIndex((step, i) => !equal(step.submission, a.steps[i]?.submission));
        const change = b.steps[common];
        if (common < 0 || !change.originalProposal || !equal(change.originalProposal, a.steps[common]?.submission) ||
            !a.steps.slice(0, common).every((step, i) => equal(step.events, b.steps[i].events))) return [];
        return [{ engineSeed: b.engineSeed, policySeed: b.policySeed, commonSubmissions: common,
            original: change.originalProposal, changed: change.submission, originalEvents: a.steps[common].events.map(e => e.type),
            changedEvents: change.events.map(e => e.type), castCard: change.events.find(e => e.type === "SpellCastEvent")?.cardName,
            referenceStop: a.stop, guidedStop: b.stop }];
    });
    replayComparisons[label] = { compared: pairs.length, attributableFirstDifference: comparison[0] };
}
const historical = require("./death-measurements.json").witnesses.linkedCostAndPayoff;
const referenceCheck = runs["reference-check"]?.replays[0];
const intervention = replayComparisons["witness-self-target"]?.attributableFirstDifference;
const historicalFizzle = ["witness-self-reference", "witness-self-target"].flatMap(label => {
    const trace = selectedTraces[label]?.[0];
    if (!trace || !intervention) return [];
    const native = inspectDeathTrace(trace);
    const receipt = native.receipts.find(r => r.origin.submission === intervention.commonSubmissions + 1);
    return [{ label, ...deathPaths[label][0], receipt, followUp: native.unexpected.find(e => e.upstream?.abilityEntityId === receipt?.origin.id) }];
});
const samePayoffObservations = {};
const matchedFizzleOutcomes = {};
for (const batch of ["A", "B"]) {
    const target = `${batch}-payoff-target`, baseline = `${batch}-payoff-reference`;
    if (hashes[target] && hashes[baseline]) samePayoffObservations[batch] = hashes[target] === hashes[baseline];
    const paths = deathPaths[`${batch}-both-reference`];
    const guided = deathPaths[`${batch}-both-target`];
    if (paths && guided) matchedFizzleOutcomes[batch] = paths.filter(p => p.linkedDespiteFizzle > 0)
        .map(p => ({ reference: p, paymentAware: guided.find(v => v.engineSeed === p.engineSeed) }));
}
console.log(JSON.stringify({ definitions, witnesses, replayComparisons, samePayoffObservations, matchedFizzleOutcomes, historicalFizzle,
    referenceCheck: referenceCheck && {
    actual: referenceCheck.finalStateSha256, expected: historical.finalStateSha256,
    match: referenceCheck.finalStateSha256 === historical.finalStateSha256 } }, null, 2).slice(0, -2) + ',\n  "runs": {\n' +
    Object.entries(runs).map(([key, row]) => `    "${key}": ${JSON.stringify(row)}`).join(",\n") + '\n  }\n}');
