const assert = require("node:assert/strict");
const fs = require("node:fs");
const { producerFor } = require("./production-batch.cjs");

const [input, output] = process.argv.slice(2);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const runs = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, ""))
    .filter(line => line.startsWith("PRODUCTION_REPORT "))
    .map(line => JSON.parse(line.slice("PRODUCTION_REPORT ".length).replace(/\]\]><\/system-out>$/, "")));
assert.equal(runs.length, 2);
const { applicationRevision, engineRevision, engineImplementationSha256, policy, discovery, definitions } = runs[0];
const commander = runs[0].request.decks[0].commander;
const list = value => value ?? [];
const add = (map, key, amount = 1) => { map[key] = (map[key] ?? 0) + amount; };
const sum = (rows, value) => rows.reduce((total, row) => total + value(row), 0);
const tally = (rows, key) => rows.reduce((out, row) => { add(out, key(row)); return out; }, {});

function outcomeKeys(path) {
    const receipt = path.production;
    const sources = receipt.batches.map(row => row.evidence)
        .concat(receipt.inheritedBatches ?? Object.values(receipt.inheritedBirths ?? {}));
    return [
        ...receipt.commitments.map(c => `COMMIT/${c.mode}/${c.source}`),
        ...receipt.batches.map(({ evidence, nativeCountBeforeResolution }) =>
            `PRODUCE/${evidence.source ?? "unattributed"}/${nativeCountBeforeResolution == null ? "yield" : "count"}/${evidence.amount}`),
        ...receipt.uses.map(u => `USE/${producerFor(sources, u.birth, u.token) ?? "unattributed"}/${u.kind}/${u.evidence?.source ?? "-"}`),
        ...path.coverage.filter(key => /^(ESTABLISHED|TERMINAL)\//.test(key)),
    ];
}

function summary(paths) {
    const any = fn => paths.filter(path => fn(path.production)).length;
    const records = paths.map(path => path.production);
    const batches = records.flatMap(r => r.batches);
    const uses = records.flatMap(r => r.uses);
    const offers = {};
    const offerWindows = {};
    const cardProduction = {};
    for (const record of records) for (const [name, windows] of Object.entries(record.offeredWindows)) {
        add(offers, name);
        add(offerWindows, name, windows);
    }
    for (const batch of batches) add(cardProduction, batch.evidence.source ?? "unattributed", batch.evidence.amount);
    return {
        paths: paths.length, stops: tally(paths, path => path.stop), families: tally(paths, path => path.family ?? "ordinary"),
        offered: offers, offerWindows,
        handCastsOfferedIn: tally(paths.flatMap(p => p.coverage.filter(key => key.startsWith("OFFERED_CAST/"))),
            key => key.slice("OFFERED_CAST/".length)),
        establishedIn: tally(paths.flatMap(p => p.coverage.filter(key => key.startsWith("ESTABLISHED/"))),
            key => key.slice("ESTABLISHED/".length)),
        castFromCommand: any(r => r.commitments.some(row => row.mode === "COMMAND")),
        commanderEntries: any(r => r.establishedFromCommand.length),
        activatedCommander: any(r => r.commitments.some(row => row.mode === "ACTIVATE" && row.source === commander)),
        producedByCommander: any(r => r.batches.some(row => row.evidence.source === commander)),
        producedIn: any(r => r.batches.length),
        commits: tally(records.flatMap(r => r.commitments), row => row.mode + "/" + row.source),
        cardProduction,
        commanderYields: tally(batches.filter(b => b.evidence.source === commander),
            b => `${b.nativeCountBeforeResolution ?? "?"}→${b.evidence.amount}`),
        repeatedCommanderProduction: any(r => {
            const resolutions = new Set(r.batches.map(b => b.evidence.resolutionId));
            const visits = tally(r.commitments.filter(c => c.source === commander && c.mode === "ACTIVATE" &&
                c.sourceVisit != null && c.stackId != null && resolutions.has(c.stackId)), c => JSON.stringify(c.sourceVisit));
            return Object.values(visits).some(count => count > 1);
        }),
        tokenCombat: sum(uses.filter(u => u.kind === "COMBAT"), u => u.amount),
        tokenEntryDamage: sum(uses.filter(u => u.kind === "ENTRY" && u.evidence.objective === "OPPONENT_NONCOMBAT_DAMAGE"), u => u.amount),
        combatToOpponent: sum(records, row => row.opposingCombatDamage),
        unresolvedActivations: sum(records, row => row.unresolvedActivations.length),
        coverage: [...new Set(paths.flatMap(outcomeKeys))].sort(),
    };
}

function pathRow(path) {
    const { engineSeed, policySeed, suffixSeed, family, prefix, prefixDigest, attempts, stop, failure, digest, opening } = path;
    const { commitments, batches, uses, establishedFromCommand } = path.production;
    return {
        engineSeed, policySeed, suffixSeed, family, prefix, prefixDigest, attempts, stop, failure, digest, opening,
        offers: Object.keys(path.production.offeredWindows),
        commands: commitments.filter(c => c.source === commander),
        commanderEntries: establishedFromCommand,
        production: batches.length, tokens: sum(batches, b => b.evidence.amount),
        combatToOpponent: path.production.opposingCombatDamage,
        tokenCombat: sum(uses.filter(u => u.kind === "COMBAT"), u => u.amount),
        entryDamage: sum(uses.filter(u => u.kind === "ENTRY" && u.evidence.objective === "OPPONENT_NONCOMBAT_DAMAGE"), u => u.amount),
    };
}

function witnesses(branches) {
    const examples = new Set();
    const chosen = [];
    for (const path of branches) {
        const receipt = path.production;
        const signatures = [
            ...receipt.batches.filter(b => b.evidence.source).map(b => `PRODUCE/${b.evidence.source}`),
            ...outcomeKeys(path).filter(key => key.startsWith("USE/")),
            ...((path.family === "TOKEN_ATTACK" || path.family === "AFTER_PRODUCTION") ? [`${path.family}/${path.opening}`] : []),
            ...(receipt.establishedFromCommand.length ? ["COMMAND_ENTRY"] : []),
        ];
        if (signatures.some(key => !examples.has(key))) {
            signatures.forEach(key => examples.add(key));
            chosen.push({ ...pathRow(path), manaSpent: path.manaSpent, productionEvidence: receipt,
                actions: list(path.actions), sharedActions: list(path.sharedActions), sacrifices: path.sacrifices });
        }
    }
    // Preserve both submissions from selected fork boundaries, including pass and retained-token paths.
    const pairs = new Set(chosen.map(p => `${p.engineSeed}/${p.prefixDigest}/${p.family}`));
    const selected = new Set(chosen.map(p => `${p.engineSeed}/${p.prefixDigest}/${p.opening}/${p.digest}`));
    for (const path of branches) if (pairs.has(`${path.engineSeed}/${path.prefixDigest}/${path.family}`) &&
        !selected.has(`${path.engineSeed}/${path.prefixDigest}/${path.opening}/${path.digest}`)) {
        chosen.push({ ...pathRow(path), productionEvidence: path.production, actions: list(path.actions), sharedActions: list(path.sharedActions) });
    }
    return chosen;
}

const results = runs.map(run => {
    assert.equal(run.applicationRevision, applicationRevision);
    assert.equal(run.engineRevision, engineRevision);
    return { request: run.request, cells: run.cells.map(cell => {
        const { broad, branches, reference, ...cost } = cell.coverage;
        assert.equal(cost.referenceAttempts, cost.broadAttempts + cost.diagnosticAttempts + cost.branchAttempts);
        const integrated = summary(broad.concat(branches));
        const ordinary = summary(reference);
        return {
            condition: cell.condition,
            cost,
            broad: summary(broad), directed: summary(branches), integrated, ordinary,
            integratedOnly: integrated.coverage.filter(key => !ordinary.coverage.includes(key)),
            ordinaryOnly: ordinary.coverage.filter(key => !integrated.coverage.includes(key)),
            originalGames: broad.map((path, index) => {
                const game = cell.games[index];
                return { ...pathRow(path), life: game.life, lossReasons: game.lossReasons, manaSpent: game.manaSpent,
                    combat: game.combat, objectives: game.objectives };
            }),
            referencePaths: reference.map(pathRow), branchPaths: branches.map(pathRow), witnesses: witnesses(branches),
        };
    }) };
});

const header = JSON.stringify({ applicationRevision, engineRevision, engineImplementationSha256, policy, discovery,
    definitions: definitions.filter(d => discovery.some(group => group.findings.some(finding => finding.card === d.name))) });
const body = results.map(({ request, cells }) =>
    `  {"request":${JSON.stringify(request)},"cells":[\n${cells.map(cell => "    " + JSON.stringify(cell)).join(",\n")}\n  ]}`);
fs.writeFileSync(output, `${header.slice(0, -1)},"runs":[\n${body.join(",\n")}\n]}\n`);
