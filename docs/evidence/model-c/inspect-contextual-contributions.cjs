const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { createHash } = require("node:crypto");
const { chainEvidence, producerOrigins } = require("./inspect-transfer.cjs");

const root = process.argv[2] ?? "generated/model-c-contextual";
const stage = process.argv[3] ?? "matrix";
assert(["pilot", "matrix", "all"].includes(stage));
const output = process.argv[4] ?? path.join(root, stage === "all" ? "" : stage, "interpretation.json");
const profiles = JSON.parse(fs.readFileSync(path.join(root, "profile.json")));
const seat = "e0", opponent = "e1";
const count = (items, predicate) => items.filter(predicate).length;
const sum = (items, field) => items.reduce((n, item) => n + item[field], 0);
const eventsOf = (row, type) => row.events.filter(event => event.type === type);
const sha = bytes => createHash("sha256").update(bytes).digest("hex");

function inspect(trace, observation, profile) {
    assert(trace.replayed, "Attribution needs a verified native replay");
    const timeline = trace.steps.map((step, index) => ({ ...step, submission: index + 1 }));
    const origins = producerOrigins({ entryEvidence: timeline }, profile);
    const produced = chainEvidence({ entryEvidence: timeline }, profile, origins);
    const battlefieldPayoffs = new Set(), presentBefore = new Map(), departed = new Map();
    for (const row of timeline) {
        presentBefore.set(row.submission, [...battlefieldPayoffs]);
        for (const move of eventsOf(row, "ZoneChangeEvent")) {
            if (move.fromZone === "Battlefield" && !departed.has(move.entityId)) departed.set(move.entityId, row.submission);
            if (move.entityName !== profile.consumer || move.ownerId !== seat) continue;
            if (move.toZone === "Battlefield") battlefieldPayoffs.add(move.entityId);
            if (move.fromZone === "Battlefield") battlefieldPayoffs.delete(move.entityId);
        }
    }
    const closing = timeline.find(row => eventsOf(row, "PlayerLostEvent")
        .some(event => event.playerId === opponent && event.reason === "LIFE_ZERO"));
    const chains = [...origins.values()].filter(origin => origin.player === seat).map(origin => {
        const castRow = timeline[origin.submission - 1];
        const cast = eventsOf(castRow, "SpellCastEvent").find(event => event.spellEntityId === origin.id);
        assert(cast, "Producer commitment must bind a physical spell and actual expenditure");
        const chain = produced.find(candidate => candidate.origin?.id === origin.id);
        if (!chain) {
            const interruption = timeline.find(row => row.events.some(event => event.spellEntityId === origin.id &&
                (event.type === "SpellFizzledEvent" || event.type === "SpellCounteredEvent")));
            return { origin, mana: cast.totalManaSpent, status: interruption ? "interrupted" : "commitmentUnresolved",
                interruptedAt: interruption?.submission };
        }
        const linked = chain.linked.filter(payoff => {
            const resolutions = timeline[payoff.submission - 1].events.filter(event =>
                event.type === "ResolvedEvent" || event.type === "AbilityResolvedEvent");
            return payoff.targetId === opponent && resolutions.every(event =>
                (event.abilityEntityId ?? event.entityId) === payoff.id);
        });
        const combat = chain.isolated ? chain.combat.filter(hit => hit.targetId === opponent &&
            hit.submission <= (departed.get(hit.sourceId) ?? Infinity)) : [];
        const status = chain.status === "noObservedTrigger" && presentBefore.get(chain.submission).length === 0 ?
            "producedWithoutPayoffPresent" : linked.length < chain.linked.length ? "ambiguousPayoff" : chain.status;
        return { origin, mana: cast.totalManaSpent, production: chain.submission, turn: chain.turn, status,
            payoffPresent: presentBefore.get(chain.submission), observedEntries: chain.tokens,
            produced: chain.isolated ? chain.tokens : [], triggers: chain.triggers, linked, combat,
            participatedInClosing: [...linked, ...combat].some(hit => hit.submission === closing?.submission) };
    });
    // The expanded observation is at game level because the compact native offer count has no cast identity.
    const offer = observation.producerOffers.firstCastTurn ?? null;
    const rawDamage = timeline.flatMap(row => eventsOf(row, "DamageDealtEvent"))
        .filter(event => event.targetIsPlayer && event.targetId === opponent);
    const attribTriggerDamage = chains.flatMap(chain => chain.linked ?? []);
    assert.equal(new Set(attribTriggerDamage.map(hit => hit.id)).size, attribTriggerDamage.length);
    return {
        seed: trace.engineSeed, policySeed: trace.policySeed, digest: trace.finalStateSha256, stop: trace.stop,
        failure: observation.failure ?? null, life: observation.life, offer, chains,
        allDamageToOpponent: sum(rawDamage, "amount"),
        allPayoffDamageToOpponent: sum(rawDamage.filter(event => event.sourceName === profile.consumer), "amount"),
        closing: closing?.submission ?? null,
    };
}

function summary(paths) {
    const chains = paths.flatMap(row => row.chains);
    const produced = chains.filter(chain => chain.produced?.length);
    const complete = chains.filter(chain => chain.status === "complete");
    const hits = chains.flatMap(chain => chain.combat ?? []);
    const linked = chains.flatMap(chain => chain.linked ?? []);
    const horizons = paths.filter(row => row.stop === "TURN_LIMIT");
    const firstProduction = paths.map(row => row.chains.find(chain => chain.produced?.length)?.turn).filter(Number.isInteger);
    return {
        starts: paths.length, offered: count(paths, row => row.offer !== null),
        availableUnused: count(paths, row => row.offer !== null && row.chains.length === 0),
        committed: count(paths, row => row.chains.length), casts: chains.length, mana: sum(chains, "mana"),
        producedStarts: count(paths, row => row.chains.some(chain => chain.produced?.length)),
        producedCasts: produced.length, tokens: produced.reduce((n, row) => n + row.produced.length, 0),
        meanFirstProductionTurn: firstProduction.length ? firstProduction.reduce((n, turn) => n + turn, 0) / firstProduction.length : null,
        completeChains: complete.length, payoffDamage: sum(linked, "amount"), tokenCombatDamage: sum(hits, "amount"),
        tokenCombatStarts: count(paths, row => row.chains.some(chain => chain.combat?.length)),
        allDamageToOpponent: sum(paths, "allDamageToOpponent"),
        allPayoffDamageToOpponent: sum(paths, "allPayoffDamageToOpponent"),
        opponentLosses: count(paths, row => row.closing !== null),
        linkedClosingStarts: count(paths, row => row.chains.some(chain => chain.participatedInClosing)),
        horizons: horizons.length,
        meanOpposingLifeAtHorizon: horizons.length ?
            horizons.reduce((n, row) => n + Number(row.life.split("/")[1]), 0) / horizons.length : null,
        statuses: Object.fromEntries([...new Set(chains.map(chain => chain.status))].sort()
            .map(status => [status, count(chains, chain => chain.status === status)])),
        stops: Object.fromEntries([...new Set(paths.map(row => row.stop))].sort()
            .map(stop => [stop, count(paths, row => row.stop === stop)])),
    };
}

function readStage(label) {
    const directory = path.join(root, label);
    const runs = fs.readdirSync(directory).filter(name => name.startsWith("run-") && name.endsWith(".json")).sort();
    assert.equal(runs.length, label === "pilot" ? 3 : 6);
    return runs.map(file => readRun(directory, file));
}

function readRun(directory, file) {
    const bytes = fs.readFileSync(path.join(directory, file));
    const report = JSON.parse(bytes);
    const request = report.request;
    const profile = profiles[request.entryEvidence.producer];
    assert.equal(request.decks.length, 2);
    assert.equal(request.variant, "EXTENDED");
    assert.equal(report.traces.length, request.samples);
    assert.equal(profile.consumer, request.entryEvidence.consumer);
    const paths = report.traces.map(trace => {
        const observation = report.trajectories.find(row => row.sample === trace.sample);
        return inspect(trace, observation, profile);
    });
    return { label: file.slice(4, -5), source: { application: report.application, engine: report.engine, sha256: sha(bytes) },
        seeds: { engine: request.engineSeed, policy: request.policySeed },
        runtime: { wallNs: report.wallNs, traceReplayNs: report.traceReplayNs, nativeSubmissions: report.submitted,
            rawBytes: bytes.length },
        measurements: summary(paths), paths };
}

const reports = (stage === "all" ? ["pilot", "matrix"] : [stage]).flatMap(readStage);
const rows = reports.map(({ paths, ...report }) =>
    `    ${JSON.stringify(report).slice(0, -1)},"paths":[\n${paths.map(row => `      ${JSON.stringify(row)}`).join(",\n")}\n    ]}`);
fs.writeFileSync(output, `{"profiles":${JSON.stringify(profiles, null, 2)},"reports":[\n${rows.join(",\n")}\n]}\n`);
for (const report of reports) console.log(report.label, JSON.stringify(report.measurements), JSON.stringify(report.runtime));
