const assert = require("node:assert/strict");
const fs = require("node:fs");
const prior = require("./judith-coverage-receipt.json");

const [input, output] = process.argv.slice(2);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const reports = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, ""))
    .filter(line => line.startsWith("EFFICIENCY_REPORT "))
    .map(line => JSON.parse(line.slice("EFFICIENCY_REPORT ".length).replace(/\]\]><\/system-out>$/, "")));
assert.equal(reports.length, 4);
for (const report of reports) {
    for (const field of ["applicationRevision", "engineRevision", "engineImplementationSha256", "policy"])
        assert.equal(report[field], reports[0][field]);
}
const categories = ["ESTABLISHED", "PAYMENT", "ACTIVATION", "RESPONSE", "LINKED", "TOKEN_REUSED", "COMPETING_OUTLETS", "TERMINAL"];
const category = key => key.split("/")[0];
function keys(paths) {
    return new Set(paths.flatMap(path => path.coverage.filter(key => categories.includes(category(key)))));
}
function counts(observed) {
    return Object.fromEntries(categories.map(name => [name, [...observed].filter(key => category(key) === name).length]));
}
function difference(left, right) {
    return [...left].filter(key => !right.has(key)).sort();
}
function tally(rows, key) {
    const result = {};
    for (const row of rows) {
        const k = key(row);
        result[k] = (result[k] ?? 0) + 1;
    }
    return result;
}
function atBudget(run, ordinary, budget, unit) {
    const slices = run.progress.filter(slice => (slice.phase === "REFERENCE") === ordinary && slice[unit] <= budget);
    const last = slices.at(-1);
    const paths = ordinary ? run.reference.slice(0, last?.endpoints ?? 0) :
        run.broad.slice(0, slices.findLast(slice => slice.phase === "BROAD")?.endpoints ?? 0)
            .concat(run.branches.slice(0, slices.findLast(slice => slice.phase === "BRANCH")?.endpoints ?? 0));
    return { submitted: last?.submissions ?? 0, elapsedNs: last?.elapsedNs ?? 0, endpoints: paths.length, keys: keys(paths) };
}
function compare(arms, budget, unit, audit = false) {
    const measured = arms.map(([name, run, ordinary]) => {
        const auditNs = audit && !ordinary ? run.replayNs + run.costs.broadReplayNs : 0;
        return [name, { ...atBudget(run, ordinary, budget - auditNs, unit), ...(audit ? { auditNs } : {}) }];
    });
    return {
        budget,
        arms: Object.fromEntries(measured.map(([name, { keys: observed, ...work }]) => [name, {
            ...work, coverage: counts(observed),
            distinctFrom: Object.fromEntries(measured.filter(([other]) => other !== name)
                .map(([other, comparator]) => [other, counts(difference(observed, comparator.keys))])),
            keys: [...observed].sort(),
        }])),
    };
}
function depthOfNewChains(run) {
    const natural = keys(run.broad);
    const depth = new Map();
    for (const path of run.branches) {
        const root = path.prefix - (path.sharedActions ?? []).length;
        for (const episode of path.payments ?? []) for (const event of episode.objectiveEvents ?? []) {
            const responder = (episode.triggers ?? []).find(trigger => trigger.id === event.resolution)?.name ?? episode.sourceName;
            const key = `LINKED/${event.objective}/${episode.sourceName}|${episode.payerName}|${responder}`;
            if (!natural.has(key)) depth.set(key, Math.min(depth.get(key) ?? Infinity, event.at - root));
        }
    }
    return tally([...depth.values()], value => value <= 12 ? "1–12" : value <= 36 ? "13–36" : "37+");
}
function slotEvidence(slot, paths) {
    const involvement = path => (path.payments ?? []).filter(ep => ep.sourceName === slot || ep.payerName === slot ||
        (ep.triggers ?? []).some(trigger => trigger.name === slot));
    const witnessed = new Set();
    const witnesses = paths.filter(path => {
        if (path.family == null) return false;
        const payments = involvement(path);
        if (!payments.length && !path.coverage.includes("ESTABLISHED/" + slot)) return false;
        const signature = JSON.stringify([path.engineSeed, path.prefixDigest, path.opening,
            payments.map(ep => [ep.sourceName, ep.payerName, ep.activationOutcome,
                (ep.triggers ?? []).map(t => [t.name, t.outcome]), (ep.objectiveEvents ?? []).map(e => [e.objective, e.amount, e.evidence])])]);
        if (witnessed.has(signature)) return false;
        witnessed.add(signature);
        return true;
    });
    return {
        hand: paths.filter(path => path.coverage.includes("IN_HAND/" + slot)).length,
        offered: paths.filter(path => path.coverage.includes("OFFERED_CAST/" + slot)).length,
        established: paths.filter(path => path.coverage.includes("ESTABLISHED/" + slot)).length,
        slotLinked: [...keys(paths)].filter(key => key.startsWith("LINKED/") && key.split("/").at(-1).split("|").includes(slot)).sort(),
        witnesses,
    };
}
function incidence(paths) {
    const withKey = type => paths.filter(path => path.coverage.some(key => key.startsWith(type + "/"))).length;
    return {
        games: paths.length, stop: tally(paths, path => path.stop),
        quoted: withKey("QUOTED"), paid: withKey("PAYMENT"), linked: withKey("LINKED"),
        paths: paths.map(({ engineSeed, attempts, digest, stop, failure }) => ({ engineSeed, attempts, digest, stop, failure })),
    };
}
const groups = new Map();
for (const report of reports) {
    const seed = report.request.engineSeed;
    if (!groups.has(seed)) groups.set(seed, []);
    groups.get(seed).push(report);
}
assert.equal(groups.size, 2);
const batches = [...groups].map(([seed, pair]) => {
    const adaptive = pair.find(report => (report.request.coverage.allocation ?? "ADAPTIVE") === "ADAPTIVE");
    const breadth = pair.find(report => report.request.coverage.allocation === "BREADTH");
    const primary = pair[0];
    const cells = adaptive.cells.map((a, index) => {
        const b = breadth.cells[index];
        assert.equal(a.deck, b.deck);
        assert.deepEqual(a.condition, b.condition);
        const ar = a.coverage;
        const br = b.coverage;
        const ordinary = primary.cells[index].coverage;
        assert.deepEqual(ar.broad, br.broad);
        const arms = [["adaptive", ar, false], ["breadth", br, false], ["ordinary", ordinary, true]];
        const fullBudget = run => run.broadAttempts + run.diagnosticAttempts + run.branchAttempts;
        const time = run => run.broadNs - run.costs.broadReplayNs + run.branchNs;
        const nativeCut = Math.min(fullBudget(ar), fullBudget(br), ordinary.referenceAttempts);
        const wallCut = Math.min(time(ar), time(br), ordinary.referenceNs);
        const auditedCut = Math.min(ar.broadNs + ar.branchNs + ar.replayNs,
            br.broadNs + br.branchNs + br.replayNs, ordinary.referenceNs);
        const exactNativePair = run => {
            assert.equal(run.referenceAttempts, fullBudget(run));
            return { budget: run.referenceAttempts, integrated: counts(keys([...run.broad, ...run.branches])),
                ordinary: counts(keys(run.reference)) };
        };
        const slotIndex = adaptive.request.decks[0].library.indexOf("Goblin Piker");
        const slot = adaptive.request.decks.find(deck => deck.id === a.deck).library[slotIndex];
        const old = prior.cells.find(cell => cell.deck === a.deck && cell.condition.pressure === a.condition.pressure);
        const oldCoverage = keys([...old.broad, ...old.branches, ...old.reference]);
        const base = keys(ar.broad);
        const extra = ordinary.reference.slice(ar.broad.length);
        const halfwayExtra = keys(extra.slice(0, Math.floor(extra.length / 2)));
        const stats = run => {
            const { broad, branches, reference, eligibleContexts, allocationBursts, ...cost } = run;
            const halfway = atBudget(run, false, run.broadAttempts + run.diagnosticAttempts + Math.floor(run.branchAttempts / 2), "submissions");
            const halfwayNew = difference(halfway.keys, base);
            const allNew = difference(keys(broad.concat(branches)), base);
            const initialRoots = new Set(branches.filter(path => !(path.sharedActions ?? []).length)
                .map(path => JSON.stringify([path.engineSeed, path.prefixDigest, path.family])));
            return {
                ...cost, eligibleContexts, allocationBursts, roots: [...initialRoots].sort(),
                branchPaths: branches.length, rootGames: new Set(branches.map(path => path.engineSeed)).size,
                branchStops: tally(branches, path => path.stop),
                longestSuffix: Math.max(0, ...branches.map(path => path.attempts)),
                atHalf: { submitted: halfway.submitted, newKeys: counts(halfwayNew) },
                afterHalf: counts(difference(new Set(allNew), new Set(halfwayNew))),
                depthOfNewChains: depthOfNewChains(run),
                branchOnlyAbsentFrom141: difference(new Set(allNew), oldCoverage),
                slot: slotEvidence(slot, branches),
                incomplete: branches.filter(path => path.failure).map(({ engineSeed, prefix, family, stop, failure }) =>
                    ({ engineSeed, prefix, family, stop, failure })),
            };
        };
        return {
            deck: a.deck, pressure: a.condition.pressure, slot, native: compare(arms, nativeCut, "submissions"),
            exactNativePairs: { adaptive: exactNativePair(ar), breadth: exactNativePair(br) },
            wall: compare(arms, wallCut, "elapsedNs"), wallAudited: compare(arms, auditedCut, "elapsedNs", true),
            adaptive: stats(ar), breadth: stats(br),
            original: { ...incidence(ar.broad), slot: slotEvidence(slot, ar.broad), objectiveTotals: a.objectiveTotals },
            ordinary: {
                ...incidence(ordinary.reference),
                trials: [ar, br].map(run => ({ attempts: run.referenceAttempts, elapsedNs: run.referenceNs,
                    observationNs: run.costs.referenceObservationNs, enumerationNs: run.referenceEnumerationNs })),
                usedReference: primary.request.coverage.allocation ?? "ADAPTIVE",
                slot: slotEvidence(slot, ordinary.reference),
                extraStarts: {
                    submissions: extra.reduce((sum, path) => sum + path.attempts, 0),
                    firstHalf: counts(difference(halfwayExtra, base)),
                    secondHalf: counts(difference(keys(extra), new Set([...base, ...halfwayExtra]))),
                    absentFrom141: difference(new Set(difference(keys(extra), base)), oldCoverage),
                },
            },
        };
    });
    return { seed, requests: pair.map(report => report.request), cells };
});
const { applicationRevision, engineRevision, engineImplementationSha256, policy } = reports[0];
const header = JSON.stringify({ applicationRevision, engineRevision, engineImplementationSha256, policy });
const lines = batches.map(({ cells, ...batch }) =>
    `  ${JSON.stringify(batch).slice(0, -1)},"cells":[\n${cells.map(cell => `    ${JSON.stringify(cell)}`).join(",\n")}\n  ]}`);
fs.writeFileSync(output, `${header.slice(0, -1)},"batches":[\n${lines.join(",\n")}\n]}\n`);
