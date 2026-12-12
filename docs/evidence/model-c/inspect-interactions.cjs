// Retrospective reader of the existing raw reports. It never participates in gameplay.
const fs = require("node:fs");
const path = require("node:path");
const crypto = require("node:crypto");

const root = process.argv[2] || "generated/model-c-interactions";
const sum = values => values.reduce((a, b) => a + b, 0);
const pick = (value, keys) => Object.fromEntries(keys.map(key => [key, value[key]]));
const enters = step => step.events.filter(e => e.type === "ZoneChangeEvent" && e.toZone === "Battlefield");
const trigger = (step, name) => step.events.filter(e => e.type === "AbilityTriggeredEvent" && e.sourceName === name);
const resolves = (step, id) => step.events.some(e => e.type === "AbilityResolvedEvent" && e.abilityEntityId === id);

function interaction(trace) {
    // Tie separate arrivals and resolved damage to native ability IDs. Ambiguous entries are skipped.
    for (const [index, step] of trace.steps.entries()) {
        const entries = enters(step);
        const instigator = trigger(step, "Goblin Instigator").find(e => e.abilityEntityId && e.sourceId === entries[0]?.entityId);
        if (entries.length !== 1 || !instigator) continue;
        const first = trigger(step, "Impact Tremors").find(e => e.abilityEntityId && e.controllerId === instigator.controllerId);
        const tokenStep = trace.steps.slice(index + 1).find(s => resolves(s, instigator.abilityEntityId));
        if (!first || !tokenStep) continue;
        const tokens = enters(tokenStep);
        if (tokens.length !== 1 || tokens[0].entityName !== "Goblin Token" || tokens[0].ownerId !== instigator.controllerId) continue;
        const second = trigger(tokenStep, "Impact Tremors").find(e => e.abilityEntityId && e.sourceId === first.sourceId);
        if (!second) continue;
        const damage = [first, second].map(t => {
            const found = trace.steps.slice(index + 1).find(s => resolves(s, t.abilityEntityId));
            const event = found?.events.find(e => e.type === "DamageDealtEvent" && e.sourceId === t.sourceId && e.targetIsPlayer);
            return event && { turn: found.turn, step: found.step, ability: t.abilityEntityId,
                event: pick(event, ["type", "sourceId", "sourceName", "targetId", "amount"]) };
        });
        if (damage.every(Boolean)) return {
            ...pick(trace, ["sample", "engineSeed", "policySeed", "stop", "finalStateSha256"]),
            instigatorArrival: { turn: step.turn, step: step.step, entry: entries[0], trigger: instigator, tremors: first },
            tokenArrival: { turn: tokenStep.turn, step: tokenStep.step, entry: tokens[0], tremors: second },
            damage
        };
    }
    return null;
}

function fodderInteraction(trace) {
    for (const [index, step] of trace.steps.entries()) {
        const tokens = enters(step);
        const fodder = step.events.find(e => e.type === "ResolvedEvent" && e.name === "Dragon Fodder");
        const triggers = trigger(step, "Impact Tremors");
        if (!fodder || tokens.length !== 2 || tokens.some(e => e.entityName !== "Goblin Token") ||
            triggers.length !== 2 || triggers[0].sourceId !== triggers[1].sourceId ||
            triggers.some(e => !e.abilityEntityId || e.controllerId !== tokens[0].ownerId)) continue;
        const damage = triggers.map(t => {
            const later = trace.steps.slice(index + 1).find(s => resolves(s, t.abilityEntityId));
            const event = later?.events.find(e => e.type === "DamageDealtEvent" && e.sourceId === t.sourceId && e.targetIsPlayer);
            return event && { ability: t.abilityEntityId, event: pick(event, ["type", "sourceId", "targetId", "amount"]) };
        });
        if (damage.every(Boolean)) return { ...pick(trace, ["sample", "engineSeed", "policySeed", "stop", "finalStateSha256"]),
            turn: step.turn, step: step.step, fodder, tokens, triggers, damage };
    }
    return null;
}

function observations(report) {
    const rows = report.trajectories;
    const tremors = row => row.damageSources["Impact Tremors"] || 0;
    const means = [0, 1].map(seat => {
        const horizon = Object.entries(report.horizonLifePairs);
        const count = sum(horizon.map(([, n]) => n));
        return count ? sum(horizon.map(([life, n]) => Number(life.split("/")[seat]) * n)) / count : null;
    });
    return {
        ...pick(report, ["application", "engine", "runtime", "policy", "samplesStarted", "wallNs", "enumerationNs",
            "processNs", "decisionNs", "decisionSubmitNs", "accepted", "submitted", "decisions", "stops", "failureReasons",
            "combatCandidateCounts", "terminalWinners", "pathCandidateLog10Buckets", "largestCompletionCandidateLog10",
            "distinctProjectedOutcomes", "heapPeakBytes", "horizonLifePairs"]),
        seeds: [report.request.engineSeed, report.request.policySeed],
        limits: pick(report.request, ["turns", "samples", "seconds", "actions"]),
        horizonLifeMean: means,
        actionKinds: Object.keys(report.actionKinds),
        eventKinds: Object.keys(report.events),
        nativeSourceDamageCounts: report.damageAmounts,
        tremorsDealtDamage: rows.filter(row => tremors(row)).length,
        tremorsDamageEvents: sum(rows.map(tremors)),
        instigatorCastAndTremorsDamage: rows.filter(row => row.spells["Goblin Instigator"] && tremors(row)).length,
        replays: report.traces.map(t => pick(t, ["sample", "engineSeed", "policySeed", "stop", "finalStateSha256", "replayed"]))
    };
}

// The allocation study reuses the same native witness rule.
if (require.main !== module) {
    module.exports = { interaction, fodderInteraction };
    return;
}

const runs = {}, witnesses = {}, secondary = {}, blockers = {}, terminals = {}, definitions = new Map();
for (const phase of ["pilot", "matrix", "replay"]) {
    const dir = path.join(root, phase);
    if (!fs.existsSync(dir)) continue;
    for (const file of fs.readdirSync(dir).filter(f => f.startsWith("run-") && f.endsWith(".json")).sort()) {
        const data = fs.readFileSync(path.join(dir, file));
        const report = JSON.parse(data);
        const label = file.slice(4, -5);
        report.definitions.forEach(item => definitions.set(item.name, item));
        runs[label] = { ...observations(report), rawBytes: data.length,
            rawSha256: crypto.createHash("sha256").update(data).digest("hex") };
        const witness = report.traces.map(interaction).find(Boolean);
        if (witness) witnesses[label] = witness;
        const fodder = report.traces.map(fodderInteraction).find(Boolean);
        if (fodder) secondary[label] = fodder;
        const stopped = report.traces.find(t => t.stop === "UNSUPPORTED_DECISION");
        if (stopped) {
            const prompt = stopped.steps.map(step => step.outcome?.decision).filter(Boolean).at(-1);
            blockers[label] = { ...pick(stopped, ["sample", "engineSeed", "policySeed", "finalStateSha256"]),
                prompt: prompt && pick(prompt, ["type", "prompt", "context", "edges"]) };
        }
        const winner = report.traces.find(t => t.stop === "TERMINAL");
        if (winner) {
            const end = winner.steps.at(-1);
            const damage = end.events.filter(e => e.type === "DamageDealtEvent" && e.targetIsPlayer);
            const sourceIds = new Set(damage.map(e => e.sourceId));
            const arrivals = winner.steps.flatMap(step => {
                const entries = enters(step).filter(e => sourceIds.has(e.entityId));
                if (!entries.length) return [];
                const causes = step.events.filter(e => ["AbilityResolvedEvent", "ResolvedEvent"].includes(e.type));
                return [{ turn: step.turn, step: step.step, entries, sameTransactionResolutions: causes }];
            });
            const oriflammeMoves = winner.steps.flatMap(step => step.events
                .filter(e => e.type === "ZoneChangeEvent" && e.entityName === "Goblin Oriflamme")
                .map(e => ({ turn: step.turn, step: step.step, event: e })));
            terminals[label] = { ...pick(winner, ["sample", "engineSeed", "policySeed", "finalStateSha256"]),
                turn: end.turn, step: end.step, arrivals, oriflammeMoves,
                damage: damage.map(e => ({ ...pick(e, ["type", "sourceId", "sourceName", "targetId", "amount", "isCombatDamage"]),
                    nativeSourcePower: e.sourceLastKnown?.power })),
                events: end.events.filter(e => e.type === "PlayerLostEvent" || e.type === "GameEndedEvent") };
        }
    }
}

// Preserve only one trace excerpt per kind across the study. Each raw run can be regenerated.
const selected = (cases, selector) => Object.fromEntries(Object.entries(cases).filter(([key]) => selector(key)));
const one = cases => Object.fromEntries(Object.entries(cases).slice(0, 1));
const note = "Compact observations from generated reports. Cast and damage counts are trajectory-level co-occurrence. Witnesses bind isolated entries and resolved ability IDs.";
function fixedReport(label) {
    const file = path.join(root, "matrix", "run-" + label + ".json");
    return fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, "utf8")) : null;
}
const checks = { matchingHorizonPrefixes: 0, comparedHorizonPrefixes: 0, extendedAgainstCombined: {} };
const complete = row => ["TURN_LIMIT", "TERMINAL"].includes(row.stop);
const longTurns = Object.keys(runs).find(key => key.startsWith("reference-"))?.split("-").at(-1);
if (longTurns) for (const batch of ["A", "B"]) {
    for (const config of ["neither", "tremors", "instigator", "both"]) {
        const short = fixedReport(["fixed", batch, config, 8].join("-"))?.traces[0];
        const long = fixedReport(["fixed", batch, config, longTurns].join("-"))?.traces[0];
        if (!short || !long) continue;
        checks.comparedHorizonPrefixes++;
        if (JSON.stringify(short.opening) === JSON.stringify(long.opening) &&
            JSON.stringify(short.steps) === JSON.stringify(long.steps.slice(0, short.steps.length))) {
            checks.matchingHorizonPrefixes++;
        }
    }
    const earlier = fixedReport("reference-" + batch + "-both-" + longTurns);
    const extended = fixedReport("fixed-" + batch + "-both-" + longTurns);
    if (!earlier || !extended) continue;
    const paired = earlier.trajectories.slice(0, extended.trajectories.length).map((row, i) => [row, extended.trajectories[i]]);
    checks.extendedAgainstCombined[batch] = {
        compared: paired.length,
        preservedCompleteRows: paired.filter(([a, b]) => complete(a) && JSON.stringify(a) === JSON.stringify(b)).length,
        earlierCompleteRows: paired.filter(([a]) => complete(a)).length,
        newlyCompleteRows: paired.filter(([a, b]) => !complete(a) && complete(b)).length
    };
}
const original = longTurns && fixedReport("fixed-B-both-" + longTurns);
checks.selectedReplayRows = {};
if (original) for (const [label, receipt] of Object.entries(runs).filter(([label]) => label.startsWith("replay-B"))) {
    const index = Number(label.split("-").at(-1));
    const old = original.trajectories[index];
    const fresh = JSON.parse(fs.readFileSync(path.join(root, "replay", "run-" + label + ".json"), "utf8")).trajectories[0];
    checks.selectedReplayRows[label] = !!old && JSON.stringify({ ...old, sample: 0 }) === JSON.stringify(fresh) &&
        receipt.seeds[0] === old.engineSeed && receipt.seeds[1] === old.policySeed;
}
const body = { note, checks, definitions: [...definitions.values()], runs,
    witnesses: { ...one(selected(witnesses, k => k.startsWith("pilot"))),
        ...one(selected(witnesses, k => k.startsWith("fixed-A"))), ...one(selected(witnesses, k => k.startsWith("fixed-B") || k.startsWith("replay-B"))) },
    secondaryWitness: one(secondary),
    remainingCombat: one(selected(blockers, k => k.startsWith("fixed"))),
    terminalTrace: one(terminals) };
const { runs: receipts, ...rest } = body;
const compactRuns = Object.entries(receipts).map(([key, row]) =>
    `    "${key}": {\n${Object.entries(row).map(([field, value]) => `      "${field}": ${JSON.stringify(value)}`).join(",\n")}\n    }`).join(",\n");
console.log(JSON.stringify(rest, null, 2).slice(0, -2) + ',\n  "runs": {\n' + compactRuns + '\n  }\n}');
