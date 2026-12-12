const fs = require("node:fs");
const path = require("node:path");
const { createHash } = require("node:crypto");
const { chainEvidence, producerOrigins } = require("./inspect-transfer.cjs");

const root = process.argv[2] ?? "generated/model-c-diverse";
const names = ["Hordeling Outburst", "Legion Warboss", "Krenko, Mob Boss"];
const pick = (obj, keys) => Object.fromEntries(keys.map(key => [key, obj[key]]));
const count = (rows, test) => rows.filter(test).length;
const sum = (rows, select) => rows.reduce((n, row) => n + select(row), 0);
const mean = rows => rows.length ? sum(rows, x => x) / rows.length : null;
const sha = bytes => createHash("sha256").update(bytes).digest("hex");
const equal = (a, b) => JSON.stringify(a) === JSON.stringify(b);

const discoveryBytes = fs.readFileSync(path.join(root, "producer-discovery.json"));
const discoveryReport = JSON.parse(discoveryBytes);
const facts = discoveryReport.facts.filter(f => names.includes(f.card) && f.kind === "CREATE_TOKEN");
const profiles = Object.fromEntries(names.map(name => {
    const matches = facts.filter(f => f.card === name);
    if (matches.length !== 1) throw Error(`Expected one token operation for ${name}`);
    const fact = matches[0];
    const mechanism = fact.path.startsWith("script.activatedAbilities") ? "activation" :
        fact.path.startsWith("script.triggeredAbilities") && fact.prerequisites.some(p => p.includes("step=BEGIN_COMBAT")) ? "combat" :
            fact.path === "script.spellEffect" ? "spell" : null;
    if (!mechanism) throw Error(`Unsupported producer mechanism at ${fact.path}`);
    const quantity = fact.tokenCreation.quantity;
    if (quantity.type !== "Fixed" && quantity.type !== "AggregateBattlefield") throw Error(`Unsupported quantity for ${name}`);
    return [name, { mechanism, quantity: quantity.amount ?? null }];
}));

function observe(row, spec) {
    const origins = producerOrigins(row, spec);
    const chains = chainEvidence(row, spec, origins);
    const produced = chains.filter(c => c.isolated && c.tokens.length > 0);
    const committed = [...origins.values()];
    const unresolved = committed.filter(o => !chains.some(c => c.origin?.id === o.id));
    const events = row.entryEvidence.flatMap(t => t.events.map(e => ({ ...e, atTurn: t.turn, atSubmission: t.submission })));
    const arrivals = events.filter(e => e.type === "ZoneChangeEvent" && e.entityName === spec.producer && e.toZone === "Battlefield");
    const departure = events.filter(e => e.type === "ZoneChangeEvent" && e.entityName === spec.producer && e.fromZone === "Battlefield");
    const producerAttacked = events.some(e => e.type === "AttackersDeclaredEvent" &&
        arrivals.some(a => a.atSubmission <= e.atSubmission && e.attackers.includes(a.entityId)));
    const repeat = produced.find((c, i) => produced.slice(0, i).some(other => other.origin.sourceId === c.origin.sourceId));
    const enteredThenProduced = produced.flatMap(c => {
        const arrival = arrivals.find(a => a.entityId === c.origin.sourceId && a.atSubmission <= c.origin.submission);
        return arrival ? [{ turn: c.turn, entered: arrival.atTurn }] : [];
    });
    const tremorsArrivals = events.filter(e => e.type === "ZoneChangeEvent" && e.entityName === spec.consumer && e.toZone === "Battlefield");
    return { row, chains, produced, committed, unresolved, arrivals, departure, repeat, enteredThenProduced, tremorsArrivals, producerAttacked };
}

function summarize(report, label, witnesses) {
    const setup = report.request.entryEvidence;
    const spec = { ...setup, ...profiles[setup.producer] };
    const paths = report.trajectories.map(row => observe(row, spec));
    const chains = paths.flatMap(p => p.chains);
    const produced = paths.flatMap(p => p.produced);
    const committed = paths.flatMap(p => p.committed);
    const noActivationOffer = paths.filter(p => p.arrivals.length && !p.row.producerOffers.firstActivationTurn);
    const horizon = paths.filter(({ row }) => row.stop === "TURN_LIMIT" && row.turn === 21);
    for (const p of paths) {
        const retain = (name, detail, preferLarger = false) => {
            const key = `${setup.producer}:${name}`;
            const trace = report.traces.find(t => t.sample === p.row.sample);
            const item = { label, ...pick(p.row, ["sample", "engineSeed", "policySeed", "stop", "failure", "life", "producerOffers"]),
                trace: trace?.finalStateSha256, arrivals: p.arrivals.map(e => pick(e, ["entityId", "atTurn", "atSubmission"])),
                detail };
            const previous = witnesses[key];
            if (!previous || (preferLarger ? detail.tokens.length > previous.detail.tokens.length : !previous.trace && trace)) {
                witnesses[key] = item;
            }
        };
        for (const c of p.chains) {
            retain(c.status, c);
            if (c.tokens.length > 3) retain("overThree", c);
            if (/^[AB]-/.test(label) && c.isolated && c.tokens.length > 3) retain("largestBatch", c, true);
            if (c.sameTurnAttackers.length) retain("sameTurnAttack", c);
        }
        if (p.repeat) retain("repeat", p.produced.filter(c => c.origin.sourceId === p.repeat.origin.sourceId));
        if (p.unresolved.length) retain("unresolved", p.unresolved);
        if (spec.mechanism === "activation" && p.arrivals.length && !p.row.producerOffers.firstActivationTurn && p.departure.length) {
            retain("leftWithoutOffer", p.departure.map(e => pick(e, ["entityId", "toZone", "atTurn", "atSubmission"])));
        }
    }
    return {
        ...pick(report, ["application", "engine", "runtime", "wallNs", "enumerationNs", "processNs", "traceReplayNs",
            "heapPeakBytes", "samplesStarted", "submitted", "accepted", "stops", "failureReasons"]),
        request: pick(report.request, ["engineSeed", "policySeed", "entryEvidence", "samples", "seconds", "turns", "actions"]),
        profile: profiles[setup.producer],
        long: horizon.length,
        horizonOpponentLifeMean: mean(horizon.map(p => Number(p.row.life.split("/")[1]))),
        castOfferParents: count(paths, p => p.row.producerOffers.firstCastTurn),
        firstCastOfferTurnMean: mean(paths.flatMap(p => p.row.producerOffers.firstCastTurn ?? [])),
        castParents: count(paths, p => p.row.spells[setup.producer]),
        arrivalParents: count(paths, p => p.arrivals.length),
        activationOfferParents: count(paths, p => p.row.producerOffers.firstActivationTurn),
        firstActivationOfferTurnMean: mean(paths.flatMap(p => p.row.producerOffers.firstActivationTurn ?? [])),
        arrivalWithoutActivationOffer: spec.mechanism === "activation" ? noActivationOffer.length : null,
        arrivalDepartedWithoutActivationOffer: spec.mechanism === "activation" ? count(noActivationOffer, p => p.departure.length) : null,
        offerWithoutActivation: spec.mechanism === "activation" ? count(paths, p => p.row.producerOffers.firstActivationTurn && !p.committed.length) : null,
        tremorsParents: count(paths, p => p.tremorsArrivals.length),
        committedParents: count(paths, p => p.committed.length),
        commitments: committed.length,
        tapCosts: count(committed, o => o.costsTap && o.tapped),
        unresolved: sum(paths, p => p.unresolved.length),
        producingParents: count(paths, p => p.produced.length),
        firstProductionTurnMean: mean(paths.flatMap(p => p.produced[0]?.turn ?? [])),
        producingResolutions: produced.length,
        tokens: sum(produced, c => c.tokens.length),
        maxBatch: Math.max(0, ...produced.map(c => c.tokens.length)),
        overThree: count(produced, c => c.tokens.length > 3),
        repeatParents: count(paths, p => p.repeat),
        sameTurnSourceProduction: count(paths, p => p.enteredThenProduced.some(c => c.entered === c.turn)),
        sameTurnAttackParents: count(paths, p => p.produced.some(c => c.sameTurnAttackers.length)),
        sameTurnAttackers: sum(produced, c => c.sameTurnAttackers.length),
        producerAttackParents: count(paths, p => p.producerAttacked),
        tokenCombatParents: count(paths, p => p.produced.some(c => c.combat.length)),
        tokenCombatWithoutCompleteParents: count(paths, p => p.produced.some(c => c.combat.length) &&
            !p.produced.some(c => c.status === "complete")),
        tokenCombatDamage: sum(produced, c => sum(c.combat, hit => hit.amount)),
        chainStatuses: Object.fromEntries(["complete", "incomplete", "ambiguous", "noObservedTrigger", "noProduction"]
            .map(status => [status, count(chains, c => c.status === status)])),
        completeParents: count(paths, p => p.produced.some(c => c.status === "complete")),
        linkedDamage: sum(chains, c => sum(c.linked, hit => hit.amount)),
        replays: report.traces.map(trace => {
            const row = report.trajectories.find(r => r.sample === trace.sample);
            return { ...pick(trace, ["sample", "engineSeed", "policySeed", "finalStateSha256", "replayed"]),
                extractMatched: row?.entryEvidence.every(t => {
                    const step = trace.steps[t.submission - 1];
                    return step?.turn === t.turn && t.events.every(event => step.events.some(e => equal(e, event)));
                }) };
        })
    };
}

const runs = {}, witnesses = {}, definitions = {};
for (const phase of ["pilot", "matrix"]) {
    const dir = path.join(root, phase);
    if (!fs.existsSync(dir)) continue;
    for (const file of fs.readdirSync(dir).filter(f => f.startsWith("run-") && f.endsWith(".json")).sort()) {
        const label = file === "run-warmup.json" ? `${phase}-warmup` : file.slice(4, -5);
        const bytes = fs.readFileSync(path.join(dir, file));
        const report = JSON.parse(bytes);
        for (const definition of report.definitions) definitions[definition.name] = definition;
        runs[label] = { ...summarize(report, label, witnesses), rawBytes: bytes.length, sha256: sha(bytes) };
    }
}
const discovery = { ...pick(discoveryReport, ["commander", "objective", "argentumCommit"]), sha256: sha(discoveryBytes),
    facts: facts.map(f => pick(f, ["id", "card", "path", "prerequisites", "tokenCreation"])),
    results: discoveryReport.results.filter(r => names.includes(r.card)).map(r => pick(r, ["card", "verdict", "abilityPath"])) };
console.log(JSON.stringify({ discovery, definitions, witnesses }, null, 2).slice(0, -2) + ',\n  "runs": {\n' +
    Object.entries(runs).map(([k, v]) => `    "${k}": ${JSON.stringify(v)}`).join(",\n") + '\n  }\n}');
