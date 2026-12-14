const fs = require("node:fs");
const path = require("node:path");
const { createHash } = require("node:crypto");

const root = process.argv[2] ?? "generated/model-c-transfer";
const quantities = { "Dragon Fodder": 2, "Krenko's Command": 2, "Hordeling Outburst": 3 };
const pick = (obj, keys) => Object.fromEntries(keys.map(key => [key, obj[key]]));
const sha = bytes => createHash("sha256").update(bytes).digest("hex");
const count = (rows, fn) => rows.filter(fn).length;
const sum = (rows, fn) => rows.reduce((n, row) => n + fn(row), 0);
const mean = values => values.length ? sum(values, x => x) / values.length : null;
const long = row => row.stop === "TURN_LIMIT" && row.turn === 21;
const equal = (a, b) => JSON.stringify(a) === JSON.stringify(b);

function producerOrigins(row, { producer, mechanism }) {
    const origins = new Map();
    if (!mechanism) return origins;
    for (const transaction of row.entryEvidence) {
        for (const event of transaction.events) {
            let origin;
            if (mechanism === "spell" && event.type === "SpellCastEvent" && event.cardName === producer) {
                origin = { id: event.spellEntityId, sourceId: event.spellEntityId, player: event.casterId };
            } else if (mechanism === "activation" && event.type === "AbilityActivatedEvent" && event.sourceName === producer) {
                origin = { id: event.abilityEntityId, sourceId: event.sourceId, player: event.controllerId, costsTap: event.costsTap,
                    tapped: transaction.events.some(e => e.type === "TappedEvent" && e.entityId === event.sourceId) };
            } else if (mechanism === "combat" && event.type === "AbilityTriggeredEvent" && event.sourceName === producer &&
                transaction.stepAfter === "BEGIN_COMBAT" && event.triggerCause !== "ATTACK") {
                origin = { id: event.abilityEntityId, sourceId: event.sourceId, player: event.controllerId, description: event.description };
            }
            if (origin?.id) origins.set(origin.id, { ...origin, ...pick(transaction, ["turn", "submission", "stepAfter"]) });
        }
    }
    return origins;
}

function chainEvidence(row, spec, origins = producerOrigins(row, spec)) {
    const { producer, consumer, token, mechanism, quantity, damageAmount = 1 } = spec;
    const resolutions = new Map();
    const tokenHits = [];
    const attacks = new Map();
    const chains = [];
    for (const transaction of row.entryEvidence) {
        const { events, turn, submission } = transaction;
        for (const event of events) {
            if (event.type === "AbilityResolvedEvent" && event.sourceName === consumer && event.abilityEntityId) {
                const single = count(events, e => e.type === "AbilityResolvedEvent" && e.sourceId === event.sourceId) === 1;
                const damage = events.filter(e => e.type === "DamageDealtEvent" && e.sourceId === event.sourceId &&
                    e.targetIsPlayer && e.targetId !== event.controllerId);
                if (single && damage.length === 1 && damage[0].amount === damageAmount && !resolutions.has(event.abilityEntityId)) {
                    resolutions.set(event.abilityEntityId, { sourceId: event.sourceId, targetId: damage[0].targetId,
                        amount: damage[0].amount, turn, submission });
                }
            }
            if (event.type === "DamageDealtEvent" && event.sourceName === token && event.isCombatDamage && event.targetIsPlayer) {
                tokenHits.push({ ...pick(event, ["sourceId", "targetId", "amount"]), turn, submission });
            }
            if (mechanism && event.type === "AttackersDeclaredEvent") {
                for (const id of event.attackers) {
                    if (!attacks.has(id)) attacks.set(id, { turn, submission });
                }
            }
        }
        const resolved = events.filter(e => e.type === "ResolvedEvent" || (mechanism && e.type === "AbilityResolvedEvent"));
        const candidates = resolved.filter(e => (e.type === "ResolvedEvent" && e.name === producer) ||
            (mechanism !== "spell" && e.type === "AbilityResolvedEvent" && e.sourceName === producer));
        if (!candidates.length) continue;
        const entries = events.filter(e => e.type === "ZoneChangeEvent" && e.toZone === "Battlefield");
        const tokens = entries.filter(e => e.entityName === token && e.fromZone === null);
        const candidate = candidates[0];
        const effectId = candidate.abilityEntityId ?? candidate.entityId;
        const committed = origins.get(effectId);
        const origin = committed && committed.submission <= submission &&
            (candidate.sourceId == null || candidate.sourceId === committed.sourceId) ? committed : null;
        // The same creature can have another ability that resolves without producing tokens, e.g. mentor.
        if (mechanism && !origin && !tokens.length) continue;
        const owner = tokens[0]?.ownerId;
        const triggers = events.filter(e => e.type === "AbilityTriggeredEvent" && e.sourceName === consumer &&
            e.controllerId === owner && e.triggerCause === "PERMANENT_ENTERING");
        const sources = [...new Set(triggers.map(t => t.sourceId))];
        const distinct = new Set(triggers.map(t => t.abilityEntityId));
        const expected = mechanism ? quantity : quantities[producer];
        const isolated = resolved.length === 1 && entries.length === tokens.length &&
            (expected == null || tokens.length === expected) && (!mechanism || origin?.player === owner) &&
            tokens.every(t => t.ownerId === owner) && distinct.size === triggers.length && !distinct.has(null) &&
            sources.every(id => count(triggers, t => t.sourceId === id) === tokens.length);
        chains.push({ turn, submission, spell: effectId, owner, tokens: tokens.map(t => t.entityId),
            triggers: triggers.map(t => ({ sourceId: t.sourceId, id: t.abilityEntityId })), isolated,
            ...(mechanism ? { origin, singleResolution: resolved.length === 1 } : {}) });
    }
    return chains.map(chain => {
        const linked = chain.isolated ? chain.triggers.flatMap(t => {
            const receipt = resolutions.get(t.id);
            return receipt?.sourceId === t.sourceId && receipt.submission >= chain.submission ? [{ id: t.id, ...receipt }] : [];
        }) : [];
        const status = mechanism && chain.origin && chain.singleResolution && !chain.tokens.length ? "noProduction" :
            !chain.isolated ? "ambiguous" : !chain.triggers.length ? "noObservedTrigger" :
            linked.length === chain.triggers.length ? "complete" : "incomplete";
        return { ...chain, status, linked, combat: tokenHits.filter(hit => chain.tokens.includes(hit.sourceId) &&
            hit.submission >= chain.submission && hit.targetId !== chain.owner),
            ...(mechanism ? { sameTurnAttackers: chain.tokens.filter(id => attacks.get(id)?.turn === chain.turn &&
                attacks.get(id).submission > chain.submission) } : {}) };
    });
}

if (require.main !== module) {
    module.exports = { chainEvidence, producerOrigins };
    return;
}

function observations(report) {
    const paths = report.trajectories.map(row => ({ row, chains: chainEvidence(row, report.request.entryEvidence) }));
    const chains = paths.flatMap(({ chains }) => chains);
    const complete = chains.filter(c => c.status === "complete");
    const checkpoints = report.trajectories.map(r => r.checkpoint).filter(Boolean);
    return {
        ...pick(report, ["application", "engine", "runtime", "wallNs", "enumerationNs", "processNs", "traceReplayNs",
            "heapPeakBytes", "samplesStarted", "submitted", "accepted", "stops", "failureReasons", "allocation"]),
        request: pick(report.request, ["engineSeed", "policySeed", "allocation", "entryEvidence", "samples", "seconds", "turns", "actions"]),
        distinctHands: report.distinctOrderedOpeningHands,
        distinctOutcomes: report.distinctProjectedOutcomes,
        eventKinds: Object.keys(report.events),
        long: count(report.trajectories, long),
        longOpposingLifeMean: mean(report.trajectories.filter(long).map(row => Number(row.life.split("/")[1]))),
        producerCastParents: count(report.trajectories, row => row.spells[report.request.entryEvidence.producer]),
        resolvedParents: count(paths, p => p.chains.length),
        meanResolutionTurn: mean(chains.map(c => c.turn)),
        earliestResolutionTurn: chains.length ? Math.min(...chains.map(c => c.turn)) : null,
        chainStatuses: Object.fromEntries(["complete", "incomplete", "ambiguous", "noObservedTrigger"]
            .map(status => [status, count(chains, chain => chain.status === status)])),
        completeParents: count(paths, p => p.chains.some(c => c.status === "complete")),
        completeAfterCheckpoint: count(complete, c => c.turn > (report.request.allocation?.shortTurns ?? 8)),
        linkedDamage: sum(chains, c => sum(c.linked, d => d.amount)),
        observedTremorsDamage: report.damageAmounts["Impact Tremors:1:player"] ?? 0,
        producerTokenCombatParents: count(paths, p => p.chains.some(c => c.combat.length)),
        producerTokenCombatDamage: sum(chains, c => sum(c.combat, d => d.amount)),
        visibleCheckpoints: count(checkpoints, c => c.visiblePermanentCount > 0),
        visibleContinued: count(checkpoints, c => c.visiblePermanentCount > 0 && c.continued),
        replayExtractsMatch: count(report.traces, trace => {
            const row = report.trajectories.find(r => r.sample === trace.sample);
            return trace.replayed && row?.entryEvidence.every(transaction => {
                const step = trace.steps[transaction.submission - 1];
                return step?.turn === transaction.turn && transaction.events.every(event => step.events.some(e => equal(e, event)));
            });
        }),
        replay: report.traces.map(t => pick(t, ["sample", "engineSeed", "policySeed", "checkpointSubmissions", "replayed", "finalStateSha256"]))
    };
}

function pairedProducerControl(fodder, command) {
    const steady = r => r.stop !== "TIME_LIMIT";
    const pairs = fodder.trajectories.flatMap(row => {
        const peer = command.trajectories.find(r => r.engineSeed === row.engineSeed && r.policySeed === row.policySeed);
        return peer && steady(row) && steady(peer) ? [[row, peer]] : [];
    });
    const view = (row, spec) => ({ ...pick(row, ["turn", "step", "stop", "life", "battlefieldSizes", "submissions", "nativeEvents"]),
        producerCasts: row.spells[spec.producer] ?? 0, chains: chainEvidence(row, spec) });
    return { compared: pairs.length, identicalProjection: count(pairs, ([a, b]) =>
        equal(view(a, fodder.request.entryEvidence), view(b, command.request.entryEvidence))) };
}

function audit(fresh, informed) {
    const eligibleSkipped = informed.trajectories.filter(r => r.checkpoint && !r.checkpoint.continued);
    const continued = informed.trajectories.filter(r => r.checkpoint?.continued);
    const freshRow = row => fresh.trajectories.find(r => r.sample === row.sample);
    const withoutCheckpoint = ({ checkpoint, ...row }) => row;
    const misses = eligibleSkipped.flatMap(row => {
        const full = freshRow(row);
        if (!full) return [];
        const chains = chainEvidence(full, fresh.request.entryEvidence);
        const remaining = chains.filter(c => c.status === "complete" && c.linked.some(d => d.submission > row.submissions));
        const lateCombat = chains.flatMap(c => c.combat.filter(d => d.submission > row.submissions));
        return [{ ...pick(row, ["sample", "engineSeed", "policySeed"]), visible: !!row.checkpoint.visiblePermanentCount,
            fullStop: full.stop, fullLife: full.life, chains: remaining, lateCombat }];
    });
    return {
        eligibleSkipped: eligibleSkipped.length,
        skippedVisible: count(eligibleSkipped, r => r.checkpoint.visiblePermanentCount > 0),
        alignedPrefixes: count(eligibleSkipped, r => equal(r.entryEvidence,
            freshRow(r)?.entryEvidence.filter(t => t.submission <= r.submissions))),
        continued: continued.length,
        identicalContinuations: count(continued, r => freshRow(r) && equal(withoutCheckpoint(r), withoutCheckpoint(freshRow(r)))),
        missedCompleteParents: count(misses, m => m.chains.length),
        missedWithoutVisible: count(misses, m => !m.visible && m.chains.length),
        missedCombatParents: count(misses, m => m.lateCombat.length),
        missedTerminalParents: count(misses, m => m.fullStop === "TERMINAL"),
        examples: misses.filter(m => m.chains.length || m.lateCombat.length || m.fullStop === "TERMINAL").slice(0, 4)
    };
}

let discovery = null;
const discoveryPath = path.join(root, "producer-discovery.json");
if (fs.existsSync(discoveryPath)) {
    const bytes = fs.readFileSync(discoveryPath);
    const report = JSON.parse(bytes);
    discovery = { ...pick(report, ["commander", "objective", "argentumCommit"]), sha256: sha(bytes),
        facts: report.facts.filter(f => f.card in quantities && f.kind === "CREATE_TOKEN")
            .map(f => pick(f, ["id", "card", "path", "costOrEffect", "destinationController", "tokenCreation"])),
        results: report.results.filter(r => r.card in quantities)
            .map(r => pick(r, ["card", "actionId", "abilityPath", "verdict", "operation", "deckEligibility"])),
        consumer: report.eventOutcomes.filter(e => e.card === "Impact Tremors" && e.kind === "DEAL_PLAYER_DAMAGE")
            .map(e => pick(e, ["id", "actionId", "path", "kind", "quantity", "recipient", "confidence", "event"])) };
}

const runs = {}, witnesses = {}, audits = {}, definitions = {}, originals = {}, producerControls = {};
for (const phase of ["pilot", "matrix"]) {
    const dir = path.join(root, phase);
    if (!fs.existsSync(dir)) continue;
    for (const file of fs.readdirSync(dir).filter(f => f.startsWith("run-") && f.endsWith(".json")).sort()) {
        const label = file === "run-warmup.json" ? `${phase}-warmup` : file.slice(4, -5);
        const bytes = fs.readFileSync(path.join(dir, file));
        const report = JSON.parse(bytes);
        originals[label] = report;
        for (const definition of report.definitions) definitions[definition.name] = definition;
        const spec = report.request.entryEvidence;
        runs[label] = { ...observations(report), rawBytes: bytes.length, sha256: sha(bytes) };
        for (const row of report.trajectories) {
            for (const chain of chainEvidence(row, spec)) {
                const key = `${spec.producer}:${chain.status}`;
                const candidate = { label, ...pick(row, ["sample", "engineSeed", "policySeed", "stop", "failure", "life"]), chain,
                    trace: report.traces.find(t => t.sample === row.sample)?.finalStateSha256 };
                if (!witnesses[key] || (!witnesses[key].trace && candidate.trace)) witnesses[key] = candidate;
            }
        }
    }
}
for (const config of ["command", "outburst"]) {
    if (originals[`audit-${config}-fresh`] && originals[`audit-${config}-informed`]) {
        audits[config] = audit(originals[`audit-${config}-fresh`], originals[`audit-${config}-informed`]);
    }
}
for (const [label, fodder, command] of [["pilot", "pilot-warmup", "pilot-command-fresh"], ...["A", "B"].map(batch =>
    [batch, `time-${batch}-fodder-fresh`, `time-${batch}-command-fresh`])]) {
    if (originals[fodder] && originals[command]) producerControls[label] = pairedProducerControl(originals[fodder], originals[command]);
}
console.log(JSON.stringify({ discovery, definitions, producerControls, audits, witnesses }, null, 2).slice(0, -2) + ',\n  "runs": {\n' +
    Object.entries(runs).map(([k, v]) => `    "${k}": ${JSON.stringify(v)}`).join(",\n") + '\n  }\n}');
