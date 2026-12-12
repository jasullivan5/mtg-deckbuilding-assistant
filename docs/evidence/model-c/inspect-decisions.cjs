const fs = require("node:fs");
const path = require("node:path");
const { createHash } = require("node:crypto");
const { interaction, fodderInteraction } = require("./inspect-interactions.cjs");

const root = process.argv[2] || "generated/model-c-decisions";
const select = (value, keys) => Object.fromEntries(keys.map(key => [key, value[key]]));
const count = (rows, test) => rows.filter(test).length;
const tally = (rows, key) => {
    const counts = {};
    for (const row of rows) counts[key(row)] = (counts[key(row)] ?? 0) + 1;
    return counts;
};
const equal = (a, b) => JSON.stringify(a) === JSON.stringify(b);
const horizon = row => row?.turn === 21 && row.stop === "TURN_LIMIT";
const clue = row => Boolean(row?.spells["Goblin Instigator"] && row.damageSources["Impact Tremors"]);
const transactionEvents = transaction => transaction.step.events;
const declarations = new Set(["SpellCastEvent", "AttackersDeclaredEvent", "BlockersDeclaredEvent",
    "TargetsChosenEvent", "BecomesTargetEvent", "DamageAssignedEvent"]);
const commitment = events => events.filter(event => declarations.has(event.type) ||
    (event.type === "AbilityActivatedEvent" && !event.isManaAbility));
const effects = transaction => [transaction.lifeAfter, transactionEvents(transaction).filter(event =>
    ["PermanentsSacrificedEvent", "DamageDealtEvent", "LifeChangedEvent"].includes(event.type) ||
    (event.type === "ZoneChangeEvent" && ["Battlefield", "Graveyard", "Exile"].includes(event.toZone)))];
const transaction = row => ({ ...select(row, ["lifeBefore", "lifeAfter"]),
    ...select(row.step, ["turn", "step", "submission", "outcome"]),
    events: transactionEvents(row).map(event => select(event, ["type", "sourceId", "targetId", "entityId", "name",
        "entityName", "sourceName", "cardName", "targetName", "fromZone", "toZone", "amount", "permanentIds",
        "spellEntityId", "abilityEntityId", "attackers", "blockers", "isManaAbility"])) });

function nativeFollowUp(trace, comparison) {
    const step = trace.steps[comparison.prefixSubmissions];
    if (!step) return null;
    for (const event of step.events) {
        const activation = event.type === "AbilityActivatedEvent" && event.abilityEntityId;
        const cast = event.type === "SpellCastEvent" && event.spellEntityId;
        if (!activation && !cast) continue;
        const source = activation ? event.sourceId : event.spellEntityId;
        const result = trace.steps.slice(comparison.prefixSubmissions + 1).find(row => row.events.some(e => activation
            ? e.type === "AbilityResolvedEvent" && e.abilityEntityId === activation
            : e.type === "ResolvedEvent" && e.entityId === cast));
        const damage = result?.events.filter(e => e.type === "DamageDealtEvent" && e.sourceId === source);
        if (damage?.length) return { source, name: event.sourceName ?? event.cardName, stackId: activation || cast,
            turn: result.turn, step: result.step, damage: damage.map(e => select(e,
                ["sourceId", "targetId", "targetName", "amount", "targetIsPlayer"])),
            transitions: result.events.filter(e => e.type === "ZoneChangeEvent" && damage.some(d => d.targetId === e.entityId))
                .map(e => select(e, ["entityId", "entityName", "fromZone", "toZone"])) };
    }
    return null;
}

function summary(report) {
    const rows = report.trajectories;
    const primary = rows.filter(row => !row.branch?.ordinal);
    const full = primary.filter(horizon);
    const comparisons = report.decisionBranching?.comparisons ?? [];
    const pairs = comparisons.filter(c => c.transactions[0] && c.transactions[1]);
    const repeats = pairs.filter(c => c.transactions[2]);
    const row = (sample, ordinal) => rows.find(r => r.sample === sample && (r.branch?.ordinal ?? 0) === ordinal);
    const pairedLong = pairs.filter(c => horizon(row(c.sample, 0)) && horizon(row(c.sample, 1)));
    const cardsCommitted = pairs.flatMap(c => c.transactions.slice(0, 2).flatMap(t => commitment(t.step.events)
        .map(e => e.cardName ?? e.sourceName).filter(Boolean)));
    const siblingOnlyClue = pairs.filter(c => !clue(row(c.sample, 0)) && clue(row(c.sample, 1)));
    return {
        ...select(report, ["application", "engine", "runtime", "samplesStarted", "wallNs", "enumerationNs", "processNs",
            "traceReplayNs", "accepted", "submitted", "heapPeakBytes", "stops", "failureReasons", "allocation", "branching"]),
        request: select(report.request, ["engineSeed", "policySeed", "allocation", "samples", "turns", "seconds", "actions"]),
        eventKinds: Object.keys(report.events),
        paths: rows.length,
        longPaths: count(rows, horizon),
        longParents: new Set(rows.filter(horizon).map(row => row.sample)).size,
        originalLongCount: full.length,
        originalLongSeat2Mean: full.length ? full.reduce((sum, r) => sum + Number(r.life.split("/")[1]), 0) / full.length : null,
        clueParents: new Set(rows.filter(clue).map(r => r.sample)).size,
        siblingOnlyClue: siblingOnlyClue.map(c => c.sample),
        probeWindows: report.decisionBranching?.windows ?? 0,
        validations: report.decisionBranching?.validations ?? 0,
        probeNs: report.decisionBranching?.probeNs ?? 0,
        compared: pairs.length,
        families: tally(pairs, c => c.family),
        contexts: tally(pairs, c => c.transactions[0].step.step),
        cardsCommitted: [...new Set(cardsCommitted)].sort(),
        differingSubmissions: count(pairs, c => !equal(c.transactions[0].step.submission, c.transactions[1].step.submission)),
        differingCommitments: count(pairs, c => !equal(...c.transactions.slice(0, 2).map(t => commitment(transactionEvents(t))))),
        differingEffects: count(pairs, c => !equal(...c.transactions.slice(0, 2).map(effects))),
        differingImmediateLife: count(pairs, c => !equal(c.transactions[0].lifeAfter, c.transactions[1].lifeAfter)),
        longPairs: pairedLong.length,
        differingLongLife: count(pairedLong, c => row(c.sample, 0).life !== row(c.sample, 1).life),
        repeats: repeats.length,
        identicalImmediateRepeats: count(repeats, c => equal(c.transactions[1], c.transactions[2])),
        differingRepeatEndpoints: count(repeats, c => row(c.sample, 1).life !== row(c.sample, 2).life ||
            row(c.sample, 1).stop !== row(c.sample, 2).stop),
        replays: report.traces.map(t => select(t, ["sample", "engineSeed", "policySeed", "branch", "finalStateSha256", "replayed"]))
    };
}

const runs = {}, audits = {}, witnesses = {}, definitions = {};
for (const phase of ["pilot", "matrix"]) {
    const dir = path.join(root, phase);
    if (!fs.existsSync(dir)) continue;
    for (const file of fs.readdirSync(dir).filter(f => f.startsWith("run-") && f.endsWith(".json")).sort()) {
        const label = file === "run-warmup.json" ? `${phase}-warmup` : file.slice(4, -5);
        const data = fs.readFileSync(path.join(dir, file));
        const report = JSON.parse(data);
        for (const definition of report.definitions) definitions[definition.name] = definition;
        runs[label] = { ...summary(report), rawBytes: data.length, sha256: createHash("sha256").update(data).digest("hex") };
        if (!label.startsWith("audit-")) continue;
        const batch = label.split("-")[1];
        const rows = report.trajectories.filter(r => !r.branch?.ordinal).map(r => {
            const { branch, checkpoint, ...outcome } = r;
            return outcome;
        });
        if (audits[batch] === undefined) audits[batch] = rows;
        else audits[batch] = { compared: rows.length, identical: count(rows, row => equal(audits[batch][row.sample], row)) };
        for (const trace of report.traces) {
            const comparison = report.decisionBranching?.comparisons.find(c => c.sample === trace.sample);
            if (!comparison) continue;
            const sibling = report.traces.find(t => t.sample === trace.sample && t.branch?.ordinal === 0);
            const ordinal = trace.branch?.ordinal ?? 0;
            const followUp = nativeFollowUp(trace, comparison);
            const pair = comparison.transactions.slice(0, 2);
            if (comparison.family !== "turn-boundary" && pair.every(Boolean) && pair.length === 2) {
                const witness = { label, family: comparison.family, ...select(trace, ["sample", "engineSeed", "policySeed",
                    "branch", "checkpointSubmissions", "finalStateSha256"]), first: transaction(comparison.transactions[ordinal]),
                    originalAndAlternative: pair.map(transaction), equalPrefix: sibling &&
                        equal(trace.steps.slice(0, comparison.prefixSubmissions), sibling.steps.slice(0, comparison.prefixSubmissions)),
                    endpoints: report.trajectories.filter(row => row.sample === trace.sample)
                        .map(row => select(row, ["branch", "stop", "turn", "life", "battlefieldSizes"])),
                    followUp };
                witnesses[comparison.family] ??= witness;
                if (followUp) witnesses[`${comparison.family}:${followUp.name}:${ordinal}`] ??= witness;
            }
            for (const [kind, find] of [["instigator", interaction], ["fodder", fodderInteraction]]) {
                const evidence = find(trace);
                if (evidence) witnesses[kind] ??= { label, branch: trace.branch, prefix: trace.checkpointSubmissions, ...evidence };
            }
        }
    }
}

console.log(JSON.stringify({ audits, definitions, witnesses }, null, 2).slice(0, -2) + ',\n  "runs": {\n' +
    Object.entries(runs).map(([k, v]) => `    "${k}": ${JSON.stringify(v)}`).join(",\n") + '\n  }\n}');
