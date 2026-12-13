const fs = require("node:fs");
const path = require("node:path");
const { createHash } = require("node:crypto");
const { chainEvidence, producerOrigins } = require("./inspect-transfer.cjs");

const root = process.argv[2] ?? "generated/model-c-enablers";
const pick = (obj, keys) => Object.fromEntries(keys.map(key => [key, obj[key]]));
const count = (rows, test) => rows.filter(test).length;
const sum = (rows, select) => rows.reduce((n, row) => n + select(row), 0);
const mean = rows => rows.length ? sum(rows, x => x) / rows.length : null;
const sha = bytes => createHash("sha256").update(bytes).digest("hex");
const equal = (a, b) => JSON.stringify(a) === JSON.stringify(b);
const fervorName = "Fervor", raid = "Raid Bombardment", krenko = "Krenko, Mob Boss";

function observe(row, spec) {
    const tokens = spec.producer === krenko;
    const origins = tokens ? producerOrigins(row, spec) : new Map();
    const chains = tokens ? chainEvidence(row, spec, origins) : [];
    const produced = chains.filter(c => c.isolated && c.tokens.length > 0);
    const events = row.entryEvidence.flatMap(t => t.events.map(e => ({ ...e, turn: t.turn, submission: t.submission })));
    const movements = events.filter(e => e.type === "ZoneChangeEvent");
    const births = name => movements.filter(e => e.entityName === name && e.toZone === "Battlefield");
    const arrivals = births(spec.producer);
    const fervor = births(fervorName);
    const activeFervor = before => fervor.filter(e => e.submission <= before && !movements.some(m => m.entityId === e.entityId &&
        m.fromZone === "Battlefield" && m.submission > e.submission && m.submission <= before)).map(e => e.entityId);
    const coPresence = arrivals.some(a => fervor.some(f => {
        const overlap = Math.max(a.submission, f.submission);
        return activeFervor(overlap).includes(f.entityId) && !movements.some(m => m.entityId === a.entityId &&
            m.fromZone === "Battlefield" && m.submission > a.submission && m.submission <= overlap);
    }));
    const offers = (row.producerOffers.activationContexts ?? []).flatMap(offer => {
        const birth = arrivals.find(a => a.entityId === offer.sourceId && a.turn === offer.turn && a.submission <= offer.afterSubmissions);
        return birth ? [{ ...offer, enteredAt: birth.submission }] : [];
    });
    const sameTurnOffer = offers.find(o => o.haste && o.permanents.length);
    const sameTurnActivation = [...origins.values()].flatMap(activation => {
        if (!activation.costsTap || !activation.tapped) return [];
        const active = activeFervor(activation.submission - 1);
        const offer = offers.find(o => o.sourceId === activation.sourceId && o.turn === activation.turn && o.haste &&
            o.afterSubmissions < activation.submission && o.permanents.some(id => active.includes(id)));
        return offer ? [{ activation, offer }] : [];
    })[0];
    const sameTurnAttack = events.find(e => e.type === "AttackersDeclaredEvent" && arrivals.some(a =>
        a.turn === e.turn && a.submission < e.submission && e.attackers.includes(a.entityId)));
    const bodyAttack = sameTurnAttack && arrivals.find(a => a.turn === sameTurnAttack.turn && a.submission < sameTurnAttack.submission &&
        sameTurnAttack.attackers.includes(a.entityId));
    const unresolved = [...origins.values()].filter(o => !chains.some(c => c.origin?.id === o.id));
    return { row, events, arrivals, fervor, coPresence, offers, sameTurnOffer, sameTurnActivation, sameTurnAttack,
        bodyAttack, produced, chains, unresolved, origins };
}

function raidWitnesses(trace, produced) {
    const tokenIds = new Set(produced.flatMap(c => c.tokens));
    const examples = new Map();
    for (const [index, step] of trace.steps.entries()) {
        const declaration = step.events.find(e => e.type === "AttackersDeclaredEvent");
        if (declaration?.attackers.length !== 1) continue;
        const attacker = declaration.attackers[0];
        const trigger = step.events.find(e => e.type === "AbilityTriggeredEvent" && e.sourceName === raid &&
            e.controllerId === declaration.attackingPlayerId && e.abilityEntityId);
        if (!trigger) continue;
        const resolution = trace.steps.slice(index + 1).find(s => s.events.some(e =>
            e.type === "AbilityResolvedEvent" && e.abilityEntityId === trigger.abilityEntityId));
        const damage = resolution?.events.find(e => e.type === "DamageDealtEvent" && e.sourceId === trigger.sourceId && e.targetIsPlayer);
        const fromKrenko = tokenIds.has(attacker);
        if (damage && !examples.has(fromKrenko)) examples.set(fromKrenko, { turn: step.turn, submission: index + 1,
            attacker, attackerName: declaration.attackerNames[0], fromKrenko, trigger: pick(trigger, ["sourceId", "abilityEntityId"]),
            damage: pick(damage, ["sourceId", "targetId", "amount"]) });
    }
    return [...examples.values()];
}

function hasteAttackWitness(trace) {
    const battlefield = new Map();
    for (const [index, step] of trace.steps.entries()) {
        for (const event of step.events) {
            if (event.type === "ZoneChangeEvent") {
                if (event.fromZone === "Battlefield") battlefield.delete(event.entityId);
                if (event.toZone === "Battlefield") battlefield.set(event.entityId, { ...event, turn: step.turn, submission: index + 1 });
            }
            if (event.type !== "AttackersDeclaredEvent") continue;
            const fervor = [...battlefield.values()].find(e => e.entityName === fervorName && e.ownerId === event.attackingPlayerId);
            const attacker = event.attackers.map(id => battlefield.get(id)).find(e => e?.turn === step.turn &&
                e.ownerId === event.attackingPlayerId);
            if (fervor && attacker) return { turn: step.turn, attackSubmission: index + 1,
                fervor: pick(fervor, ["entityId", "submission"]), attacker: pick(attacker, ["entityId", "entityName", "submission"]) };
        }
    }
    return null;
}

function pairedArrivalContrast(producer, both) {
    const projection = report => {
        const spec = { ...report.request.entryEvidence, mechanism: "activation", quantity: null };
        return new Map(report.trajectories.map(row => [row.sample, observe(row, spec)]));
    };
    const enabled = projection(both);
    const pairs = [...projection(producer)].flatMap(([index, p]) => {
        const peer = enabled.get(index);
        return p.arrivals.length && peer?.arrivals.length ? [[p, peer]] : [];
    });
    const offered = p => p.row.producerOffers.firstActivationTurn;
    return {
        arrivalsInBoth: pairs.length,
        offerOnlyWithRaid: count(pairs, ([a, b]) => offered(a) && !offered(b)),
        offerOnlyWithFervor: count(pairs, ([a, b]) => !offered(a) && offered(b)),
        offerInBoth: count(pairs, ([a, b]) => offered(a) && offered(b)),
        earlierOfferWithFervor: count(pairs, ([a, b]) => offered(a) && offered(b) && offered(b) < offered(a)),
        earlierOfferWithRaid: count(pairs, ([a, b]) => offered(a) && offered(b) && offered(a) < offered(b)),
        productionOnlyWithRaid: count(pairs, ([a, b]) => a.produced.length && !b.produced.length),
        productionOnlyWithFervor: count(pairs, ([a, b]) => !a.produced.length && b.produced.length)
    };
}

function summarize(report, label, witnesses) {
    const spec = { ...report.request.entryEvidence, mechanism: "activation", quantity: null };
    const rows = report.trajectories.map(row => observe(row, spec));
    const chains = rows.flatMap(r => r.chains);
    const horizons = rows.filter(r => r.row.stop === "TURN_LIMIT" && r.row.turn === 21);
    const isKrenko = spec.producer === krenko;
    for (const p of rows) {
        const trace = report.traces.find(t => t.sample === p.row.sample);
        const retain = (kind, detail) => {
            const key = `${label.split("-").at(-1)}:${kind}`;
            if (!witnesses[key] || (trace && !witnesses[key].trace)) witnesses[key] = { label,
                ...pick(p.row, ["sample", "engineSeed", "policySeed", "stop", "failure", "life"]),
                trace: trace?.finalStateSha256, detail };
        };
        if (p.sameTurnActivation) retain("sameTurnActivation", { ...p.sameTurnActivation,
            production: p.produced.find(c => c.origin.id === p.sameTurnActivation.activation.id) });
        if (p.bodyAttack) retain("bodyAttackedOnEntryTurn", { body: pick(p.bodyAttack, ["entityId", "entityName", "submission"]),
            attack: pick(p.sameTurnAttack, ["turn", "submission", "attackers"]), tapOffer: p.offers.find(o =>
                o.sourceId === p.bodyAttack.entityId && o.afterSubmissions < p.sameTurnAttack.submission) });
        const hastyTokens = p.produced.find(c => c.sameTurnAttackers.length);
        if (hastyTokens) retain("producedTokenAttackedOnEntryTurn", hastyTokens);
        const interrupted = p.chains.find(c => c.status === "incomplete");
        if (interrupted) retain("interruptedPayoff", interrupted);
        if (trace) {
            for (const observedRaid of raidWitnesses(trace, p.produced)) {
                retain(observedRaid.fromKrenko ? "raidWithKrenkoToken" : "raidWithOtherAttacker", observedRaid);
            }
            const hasteAttack = hasteAttackWitness(trace);
            if (hasteAttack) retain("hasteAttack", hasteAttack);
        }
    }
    return {
        ...pick(report, ["application", "engine", "runtime", "wallNs", "enumerationNs", "processNs", "traceReplayNs",
            "heapPeakBytes", "samplesStarted", "submitted", "accepted", "stops", "failureReasons", "terminalWinners"]),
        request: pick(report.request, ["engineSeed", "policySeed", "entryEvidence", "samples", "seconds", "turns", "actions"]),
        long: horizons.length,
        horizonSeat1LifeMean: mean(horizons.map(p => Number(p.row.life.split("/")[0]))),
        horizonSeat2LifeMean: mean(horizons.map(p => Number(p.row.life.split("/")[1]))),
        bodyCastOfferParents: count(rows, p => p.row.producerOffers.firstCastTurn),
        bodyArrivalParents: count(rows, p => p.arrivals.length),
        fervorArrivalParents: count(rows, p => p.fervor.length),
        fervorCoPresenceParents: count(rows, p => p.coPresence),
        activationOfferParents: count(rows, p => p.row.producerOffers.firstActivationTurn),
        firstActivationOfferTurnMean: mean(rows.flatMap(p => p.row.producerOffers.firstActivationTurn ?? [])),
        sameTurnNativeOfferParents: count(rows, p => p.offers.length),
        sameTurnFervorOfferParents: count(rows, p => p.sameTurnOffer),
        sameTurnFervorActivationParents: count(rows, p => p.sameTurnActivation),
        activationParents: count(rows, p => p.origins.size),
        unresolvedActivations: sum(rows, p => p.unresolved.length),
        producingParents: count(rows, p => p.produced.length),
        firstProductionTurnMean: mean(rows.flatMap(p => p.produced[0]?.turn ?? [])),
        producedTokens: sum(rows, p => sum(p.produced, c => c.tokens.length)),
        chainStatuses: Object.fromEntries(["complete", "incomplete", "ambiguous", "noObservedTrigger", "noProduction"]
            .map(status => [status, count(chains, c => c.status === status)])),
        linkedDamage: sum(chains, c => sum(c.linked, hit => hit.amount)),
        sameTurnBodyAttackParents: count(rows, p => p.bodyAttack),
        sameTurnBodyAttackAfterTapOffer: count(rows, p => p.bodyAttack && p.offers.some(offer =>
            offer.sourceId === p.bodyAttack.entityId && offer.afterSubmissions < p.sameTurnAttack.submission)),
        sameTurnProducedTokenAttackParents: count(rows, p => p.produced.some(c => c.sameTurnAttackers.length)),
        tokenCombatParents: count(rows, p => p.produced.some(c => c.combat.length)),
        raidDamageParents: count(rows, p => p.row.damageSources[raid]),
        raidDamage: report.damageAmounts[`${raid}:1:player`] ?? 0,
        tremorsDamage: report.damageAmounts["Impact Tremors:1:player"] ?? 0,
        replays: report.traces.map(trace => {
            const row = rows.find(p => p.row.sample === trace.sample)?.row;
            return { ...pick(trace, ["sample", "engineSeed", "policySeed", "finalStateSha256", "replayed"]),
                extractMatched: row?.entryEvidence.every(e => trace.steps[e.submission - 1]?.turn === e.turn &&
                    e.events.every(event => trace.steps[e.submission - 1].events.some(t => equal(t, event)))) };
        })
    };
}

const runs = {}, witnesses = {}, definitions = {}, rawRuns = {}, contrasts = {}, witnessComparisons = {};
for (const phase of ["pilot", "matrix", "witness"]) {
    const dir = path.join(root, phase);
    if (!fs.existsSync(dir)) continue;
    for (const file of fs.readdirSync(dir).filter(f => f.startsWith("run-") && f.endsWith(".json")).sort()) {
        const label = file === "run-warmup.json" ? `${phase}-warmup` : file.slice(4, -5);
        const bytes = fs.readFileSync(path.join(dir, file));
        const report = JSON.parse(bytes);
        rawRuns[label] = report;
        for (const definition of report.definitions) definitions[definition.name] = definition;
        runs[label] = { ...summarize(report, label, witnesses), rawBytes: bytes.length, sha256: sha(bytes) };
    }
}
for (const batch of ["A", "B"]) {
    if (!rawRuns[`${batch}-producer`] || !rawRuns[`${batch}-both`]) continue;
    contrasts[batch] = pairedArrivalContrast(rawRuns[`${batch}-producer`], rawRuns[`${batch}-both`]);
}
for (const [label, report] of Object.entries(rawRuns).filter(([label]) => label.startsWith("witness-"))) {
    const { sample, ...observation } = report.trajectories[0];
    const original = rawRuns["B-producer"]?.trajectories.find(row => row.engineSeed === observation.engineSeed);
    witnessComparisons[label] = original ? equal({ sample: original.sample, ...observation }, original) : null;
}
const discoveryBytes = fs.readFileSync(path.join(root, "fervor-discovery.json"));
const discovery = { ...JSON.parse(discoveryBytes), sha256: sha(discoveryBytes) };
console.log(JSON.stringify({ discovery, definitions, contrasts, witnessComparisons, witnesses }, null, 2).slice(0, -2) + ',\n  "runs": {\n' +
    Object.entries(runs).map(([k,v]) => `    "${k}": ${JSON.stringify(v)}`).join(",\n") + '\n  }\n}');
