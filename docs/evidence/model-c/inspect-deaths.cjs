const fs = require("node:fs");
const path = require("node:path");
const { createHash } = require("node:crypto");
const { producerOrigins } = require("./inspect-transfer.cjs");

const root = process.argv[2] ?? "generated/model-c-death";
const outlet = "Mogg Fanatic", payoff = "Zulaport Cutthroat";
const pick = (object, keys) => Object.fromEntries(keys.map(key => [key, object[key]]));
const count = (rows, predicate) => rows.filter(predicate).length;
const sum = (rows, value) => rows.reduce((total, row) => total + value(row), 0);
const sha = bytes => createHash("sha256").update(bytes).digest("hex");
const eventsOf = (events, type) => events.filter(event => event.type === type);
const deathMoves = events => eventsOf(events, "ZoneChangeEvent")
    .filter(e => e.fromZone === "Battlefield" && e.toZone === "Graveyard");
const stepRef = row => pick(row, ["turn", "step", "submission"]);

function resolvedAbilities(timeline) {
    const resolutions = new Map();
    for (const row of timeline) {
        const abilities = eventsOf(row.events, "AbilityResolvedEvent");
        for (const event of abilities) {
            if (!event.abilityEntityId) continue;
            const isolated = !resolutions.has(event.abilityEntityId) && abilities.length === 1 &&
                !row.events.some(e => e.type === "ResolvedEvent" && e.entityId !== event.abilityEntityId);
            resolutions.set(event.abilityEntityId, { row, event, isolated });
        }
    }
    return resolutions;
}

function readPayoff(trigger, resolutions) {
    const effect = resolutions.get(trigger.abilityEntityId);
    const base = pick(trigger, ["sourceId", "controllerId", "abilityEntityId"]);
    if (!effect) return { ...base, status: "unresolved" };
    const changes = eventsOf(effect.row.events, "LifeChangedEvent");
    const loss = changes.filter(e => e.playerId !== trigger.controllerId && e.reason === "LIFE_LOSS" && e.oldLife - e.newLife === 1);
    const gain = changes.filter(e => e.playerId === trigger.controllerId && e.reason === "LIFE_GAIN" && e.newLife - e.oldLife === 1);
    const linked = effect.isolated && effect.event.sourceId === trigger.sourceId && loss.length === 1 && gain.length === 1;
    return { ...base, resolution: stepRef(effect.row), status: linked ? "pairedLifeChange" : "ambiguous",
        changes: [...loss, ...gain].map(e => pick(e, ["playerId", "oldLife", "newLife", "reason"])) };
}

function outletReceipts(timeline, origins, resolutions) {
    const active = new Set();
    const activeAtPayment = new Map();
    const fizzles = new Map();
    for (const step of timeline) {
        if (step.submissionAction?.type === "ActivateAbility" && origins.size) activeAtPayment.set(step.submission, [...active]);
        for (const event of step.events) {
            if (event.type === "ZoneChangeEvent" && event.entityName === payoff) {
                if (event.toZone === "Battlefield") active.add(event.entityId);
                if (event.fromZone === "Battlefield") active.delete(event.entityId);
            }
            if (event.type === "AbilityFizzledEvent") fizzles.set(event.sourceId, { ...stepRef(step), reason: event.reason });
        }
    }
    return [...origins.values()].map(origin => {
        const step = timeline[origin.submission - 1];
        const activation = step.submissionAction;
        const deaths = deathMoves(step.events);
        const payment = eventsOf(step.events, "PermanentsSacrificedEvent").find(e =>
            e.playerId === origin.player && e.permanentIds.length === 1 && e.permanentIds[0] === origin.sourceId);
        const ownDeath = deaths.find(e => e.entityId === origin.sourceId);
        const paid = !!(payment && ownDeath && activation?.type === "ActivateAbility" && activation.sourceId === origin.sourceId);
        const triggers = eventsOf(step.events, "AbilityTriggeredEvent").filter(e => e.sourceName === payoff &&
            e.controllerId === origin.player);
        const isolated = paid && deaths.length === 1 && triggers.every(t => t.abilityEntityId) &&
            new Set(triggers.map(t => t.sourceId)).size === triggers.length;
        const resolves = resolutions.get(origin.id);
        const directDamage = resolves?.isolated && resolves.event.sourceId === origin.sourceId ?
            eventsOf(resolves.row.events, "DamageDealtEvent").filter(e => e.sourceId === origin.sourceId)
                .map(e => pick(e, ["sourceId", "targetId", "targetName", "targetIsPlayer", "amount"])) : [];
        const attackedBeforePayment = timeline.slice(0, origin.submission - 1).some(row =>
            eventsOf(row.events, "AttackersDeclaredEvent").some(e => e.attackers.includes(origin.sourceId)));
        return { origin, action: activation, death: ownDeath && pick(ownDeath, ["entityId", "entityName", "ownerId", "wasSacrificed", "oldObject"]),
            standingPayoffs: activeAtPayment.get(origin.submission) ?? [], fizzle: fizzles.get(origin.sourceId), attackedBeforePayment,
            paid, ambiguousLink: triggers.length > 0 && !isolated, payoff: isolated ? triggers.map(t => readPayoff(t, resolutions)) : [],
            directResolution: resolves && stepRef(resolves.row), directDamage };
    });
}

function downstreamExamples(timeline, resolutions) {
    const examples = [];
    for (const row of timeline) {
        const deaths = deathMoves(row.events);
        if (deaths.length !== 1) continue;
        const victim = deaths[0];
        if (victim.wasSacrificed || victim.entityName === outlet) continue;
        const incoming = eventsOf(row.events, "DamageDealtEvent").filter(e => e.targetId === victim.entityId);
        if (incoming.length !== 1) continue;
        for (const trigger of eventsOf(row.events, "AbilityTriggeredEvent")) {
            if (trigger.sourceId !== victim.entityId || !trigger.abilityEntityId) continue;
            const effect = resolutions.get(trigger.abilityEntityId);
            if (!effect?.isolated || effect.event.sourceId !== trigger.sourceId) continue;
            const damage = eventsOf(effect.row.events, "DamageDealtEvent").filter(e => e.sourceId === victim.entityId)
                .map(e => pick(e, ["sourceId", "targetId", "targetName", "amount"]));
            const entries = eventsOf(effect.row.events, "ZoneChangeEvent").filter(e => e.fromZone === null && e.toZone === "Battlefield")
                .map(e => pick(e, ["entityId", "entityName", "ownerId"]));
            const lifeChanges = trigger.sourceName === payoff ? readPayoff(trigger, resolutions) : null;
            if (!damage.length && !entries.length && lifeChanges?.status !== "pairedLifeChange") continue;
            const tokenIds = new Set(entries.map(e => e.entityId));
            const followup = timeline.slice(effect.row.submission).find(later => later.events.some(e =>
                e.type === "AttackersDeclaredEvent" && e.attackers.some(id => tokenIds.has(id))));
            const upstream = eventsOf(row.events, "AbilityResolvedEvent").find(e =>
                e.sourceId === incoming[0].sourceId && e.abilityEntityId);
            const activation = upstream && timeline.slice(0, row.submission).flatMap(s => s.events).find(e =>
                e.type === "AbilityActivatedEvent" && e.abilityEntityId === upstream.abilityEntityId && e.sourceId === upstream.sourceId);
            const sameController = activation && activation.controllerId === victim.lastKnown?.controllerId;
            examples.push({ contact: stepRef(row), source: pick(incoming[0], ["sourceId", "sourceName", "amount", "isCombatDamage"]),
                victim: pick(victim, ["entityId", "entityName", "ownerId"]), sameController: !!sameController,
                upstream: activation && pick(activation, ["sourceId", "controllerId", "abilityEntityId"]),
                trigger: pick(trigger, ["sourceId", "abilityEntityId", "description"]), resolution: stepRef(effect.row),
                damage, entries, lifeChanges, followup: followup && stepRef(followup) });
        }
    }
    return examples;
}

function inspectTrace(trace, observation) {
    const timeline = trace.steps.map((step, index) => ({ ...pick(step, ["turn", "step", "events"]),
        submission: index + 1, submissionAction: step.submission }));
    const resolutions = resolvedAbilities(timeline);
    const origins = producerOrigins({ entryEvidence: timeline }, { producer: outlet, mechanism: "activation" });
    const receipts = outletReceipts(timeline, origins, resolutions);
    const triggers = timeline.flatMap(step => eventsOf(step.events, "AbilityTriggeredEvent")
        .filter(e => e.sourceName === payoff).map(e => ({ ...readPayoff(e, resolutions), queued: stepRef(step) })));
    const arrivals = timeline.flatMap(step => eventsOf(step.events, "ZoneChangeEvent").filter(e => e.toZone === "Battlefield"));
    const outletIds = new Set(arrivals.filter(e => e.entityName === outlet).map(e => e.entityId));
    const bodyAttacked = timeline.some(step => eventsOf(step.events, "AttackersDeclaredEvent")
        .some(e => e.attackers.some(id => outletIds.has(id))));
    const lifelink = timeline.flatMap(step => {
        const damage = eventsOf(step.events, "DamageDealtEvent").filter(e => e.sourceName === "Child of Night");
        const gains = eventsOf(step.events, "LifeChangedEvent").filter(e => e.reason === "LIFE_GAIN" && e.playerId === "e0");
        return damage.length === 1 && gains.length === 1 && damage[0].amount === gains[0].newLife - gains[0].oldLife ?
            [{ ...stepRef(step), damage: pick(damage[0], ["sourceId", "targetId", "amount"]),
                gain: pick(gains[0], ["playerId", "oldLife", "newLife"]) }] : [];
    });
    return { trace, observation, receipts, triggers, bodyAttacked, lifelink, arrivals,
        unexpected: downstreamExamples(timeline, resolutions) };
}

function summarize(report, label, witnesses) {
    const rows = report.traces.map(trace => inspectTrace(trace, report.trajectories.find(row => row.sample === trace.sample)));
    const receipts = rows.flatMap(row => row.receipts);
    const triggers = rows.flatMap(row => row.triggers);
    const pairs = receipt => receipt.payoff.filter(t => t.status === "pairedLifeChange");
    for (const row of rows) {
        const retain = (key, detail) => {
            const witness = { label, ...pick(row.trace, ["engineSeed", "policySeed", "finalStateSha256", "stop", "replayed"]), detail };
            if (!witnesses[key] || (witnesses[key].label.startsWith("pilot") && !label.startsWith("pilot"))) witnesses[key] = witness;
        };
        for (const receipt of row.receipts) {
            if (pairs(receipt).length) retain("linkedCostAndPayoff", receipt);
            if (receipt.paid && !receipt.directDamage.length) retain("paidWithNoObservedDamage", receipt);
            if (receipt.paid && receipt.fizzle) retain("paidThenFizzled", receipt);
        }
        if (label.includes("-payoff")) {
            const independent = row.triggers.find(t => t.status === "pairedLifeChange");
            if (independent) retain("independentDeathPayoff", independent);
        }
        if (row.lifelink.length) retain("comparatorLifelink", row.lifelink[0]);
        for (const link of row.unexpected) {
            if (link.damage.length) retain(link.sameController ? "sameSideDamageChain" : "damageThenDeathDamage", link);
            if (link.lifeChanges?.status === "pairedLifeChange" && link.sameController) retain("damageToOwnPayoff", link);
            if (link.entries.length && link.followup) retain("deathCreatesLaterAttacker", link);
        }
    }
    const horizon = report.trajectories.filter(r => r.stop === "TURN_LIMIT" && r.turn === 21);
    const unused = rows.filter(r => r.observation.producerOffers.firstActivationTurn && !r.receipts.length);
    return {
        ...pick(report, ["application", "engine", "runtime", "wallNs", "enumerationNs", "processNs", "traceReplayNs",
            "heapPeakBytes", "samplesStarted", "accepted", "submitted", "stops", "failureReasons", "terminalWinners"]),
        request: pick(report.request, ["engineSeed", "policySeed", "samples", "turns", "actions", "seconds", "traces"]),
        horizons: horizon.length,
        horizonSeat2Mean: horizon.length ? sum(horizon, r => Number(r.life.split("/")[1])) / horizon.length : null,
        fanaticsEntered: count(rows, r => r.arrivals.some(e => e.entityName === outlet)),
        cutthroatsEntered: count(rows, r => r.arrivals.some(e => e.entityName === payoff)),
        outletOffered: count(rows, r => r.observation.producerOffers.firstActivationTurn),
        outletOfferedUnused: unused.length,
        unusedButAttacked: count(unused, r => r.bodyAttacked),
        outletActivated: count(rows, r => r.receipts.length),
        outletActions: receipts.length,
        paidDeaths: count(receipts, r => r.paid),
        paidWithStandingPayoff: count(receipts, r => r.paid && r.standingPayoffs.length),
        paidThenFizzled: count(receipts, r => r.paid && r.fizzle),
        selfTargetedFizzles: count(receipts, r => r.paid && r.fizzle && r.action.targets.some(t => t.entityId === r.origin.sourceId)),
        attackedBeforePayment: count(receipts, r => r.paid && r.attackedBeforePayment),
        paidWithoutDamage: count(receipts, r => r.paid && !r.directDamage.length),
        outletDamage: sum(receipts, r => sum(r.directDamage, e => e.amount)),
        linkedParentStarts: count(rows, r => r.receipts.some(e => e.payoff.length)),
        completedLinkStarts: count(rows, r => r.receipts.some(e => pairs(e).length)),
        linkedPayoffPairs: sum(receipts, r => pairs(r).length),
        linkedDespiteFizzle: count(receipts, r => r.fizzle && pairs(r).length),
        ambiguousOutletLinks: count(receipts, r => r.ambiguousLink),
        payoffTriggered: triggers.length,
        payoffPairs: count(triggers, t => t.status === "pairedLifeChange"),
        payoffUnresolved: count(triggers, t => t.status === "unresolved"),
        payoffAmbiguous: count(triggers, t => t.status === "ambiguous"),
        lifelinkWitnessStarts: count(rows, r => r.lifelink.length),
        causeLinkedBeyondPrediction: count(rows, r => r.unexpected.length),
        replays: report.traces.map(trace => pick(trace, ["sample", "engineSeed", "policySeed", "finalStateSha256", "replayed"]))
    };
}

if (require.main !== module) {
    module.exports = { inspectTrace };
    return;
}

const runs = {}, witnesses = {}, definitions = {};
for (const phase of ["pilot", "matrix"]) {
    const folder = path.join(root, phase);
    if (!fs.existsSync(folder)) continue;
    for (const file of fs.readdirSync(folder).filter(f => f.startsWith("run-") && f.endsWith(".json")).sort()) {
        const label = file === "run-warmup.json" ? `${phase}-warmup` : file.slice(4, -5);
        const bytes = fs.readFileSync(path.join(folder, file));
        const report = JSON.parse(bytes);
        for (const definition of report.definitions) definitions[definition.name] = definition;
        runs[label] = { ...summarize(report, label, witnesses), rawBytes: bytes.length, sha256: sha(bytes) };
    }
}
const sourceBytes = fs.readFileSync(path.join(root, "discovery.json"));
const source = JSON.parse(sourceBytes);
const focal = [outlet, payoff, "Doomed Dissenter", "Goblin Arsonist"];
const discovery = { ...pick(source, ["commander", "objective", "argentumCommit"]), sha256: sha(sourceBytes),
    facts: source.facts.filter(f => focal.includes(f.card)).map(f => pick(f, ["id", "card", "path", "kind", "costOrEffect", "native"])),
    verdicts: source.results.filter(r => focal.includes(r.card)).map(r => pick(r, ["card", "verdict", "abilityPath", "operation", "costOrEffect"])),
    eventOutcomes: source.eventOutcomes.filter(r => r.card === payoff).map(r => pick(r, ["id", "card", "path", "kind", "quantity", "recipient"])) };
console.log(JSON.stringify({ discovery, definitions, witnesses }, null, 2).slice(0, -2) + ',\n  "runs": {\n' +
    Object.entries(runs).map(([key, row]) => `    "${key}": ${JSON.stringify(row)}`).join(",\n") + '\n  }\n}');
