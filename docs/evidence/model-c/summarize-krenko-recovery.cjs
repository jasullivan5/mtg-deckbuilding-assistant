const assert = require("node:assert/strict");
const fs = require("node:fs");

const [input, output] = process.argv.slice(2);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const lines = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, ""))
    .filter(line => line.startsWith("RECOVERY_REPORT "));
assert.equal(lines.length, 1);
const raw = JSON.parse(lines[0].slice("RECOVERY_REPORT ".length).replace(/\]\]><\/system-out>$/, ""));
const { applicationRevision, engineRevision, engineImplementationSha256, policy, request, hasteDiscovery } = raw;
const commander = request.decks[0].commander;
const sum = (rows, value) => rows.reduce((total, row) => total + value(row), 0);
const tally = keys => keys.reduce((out, key) => { out[key] = (out[key] ?? 0) + 1; return out; }, {});
const ref = object => object == null ? null : `${object.entityId}/${object.generation}`;
const isKind = (event, kind) => event.card === commander && event.kind === kind;
const delay = (from, to) => from && to ? { turns: to.turn - from.turn, submissions: to.at - from.at } : null;

function evidence(path, original, game) {
    const ledger = path.production;
    const d = ledger.disruption;
    const anchor = path.prefix - (path.sharedActions ?? []).length;
    const fromPrefix = (original?.production.commitments ?? []).filter(row => row.at <= anchor);
    const commitments = fromPrefix.concat(ledger.commitments).filter(row => row.source === commander);
    const activations = commitments.filter(row => row.mode === "ACTIVATE");
    const calls = new Map(activations.filter(row => row.stackId != null).map(row => [row.stackId, row]));
    const moments = ledger.timing.inherited.concat(ledger.timing.moments);
    const batches = ledger.batches.map(({ evidence, nativeCountBeforeResolution }) => ({
        at: evidence.submission, turn: evidence.turn, count: evidence.amount, source: evidence.source,
        stackId: evidence.resolutionId, inputs: nativeCountBeforeResolution,
        activation: evidence.source === commander ? calls.get(evidence.resolutionId) : undefined,
    }));
    const loss = d.loss?.time;
    const recoveredEntry = loss && moments.find(m => isKind(m, "ENTRY") && m.at > loss.at && ref(m.visit) !== ref(d.loss.visit));
    const recoveredReady = recoveredEntry && moments.find(m => isKind(m, "READY") && ref(m.visit) === ref(recoveredEntry.visit));
    const recoveredProduction = recoveredEntry?.visit == null ? null :
        batches.find(b => ref(b.activation?.sourceVisit) === ref(recoveredEntry.visit)) ?? null;
    const lostVisit = loss ? ref(d.loss.visit) : null;
    const phase = b => {
        if (d.exposure == null) return "unexposed";
        if (b.at <= d.exposure.at) return "beforeRelease";
        if (d.cast == null || b.at < d.cast.at) return "afterReleaseBeforeCast";
        if (d.settlement == null || b.at < d.settlement.at) return "whileOnStack";
        if (b.at === d.settlement.at) return "settlementTransaction";
        return "afterSettlement";
    };
    const uses = ledger.uses.map(({ at, turn, birth, token, kind, amount, evidence }) =>
        ({ at, turn, birth, token: ref(token), kind, amount, objective: evidence?.objective, response: evidence?.source }));
    const retained = new Set((d.loss?.retainedTokens ?? []).map(ref));
    const afterLoss = loss ? uses.filter(u => u.at > loss.at) : [];
    const postLossBatches = loss ? batches.filter(b => b.at > loss.at) : [];
    const dealsDamage = u => u.kind === "COMBAT" || u.objective === "OPPONENT_NONCOMBAT_DAMAGE";
    const entered = moments.filter(m => isKind(m, "ENTRY"));
    const ready = moments.filter(m => isKind(m, "READY"));
    const recasts = loss ? commitments.filter(row => row.mode === "COMMAND" && row.at > loss.at) : [];
    return {
        seed: path.engineSeed, policySeed: path.policySeed, suffixSeed: path.suffixSeed,
        digest: path.digest, prefix: path.prefix, prefixTurn: path.prefixTurn, prefixDigest: path.prefixDigest,
        attempts: path.attempts, endTurn: path.endTurn, stop: path.stop, failure: path.failure, failedSource: path.failedSource,
        terminal: path.coverage.filter(key => key.startsWith("TERMINAL/")),
        pressure: d, offers: ledger.offeredWindows, entered, ready,
        hasteEntries: ready.filter(m => m.haste && m.sick),
        activations, batches, uses, combat: ledger.opposingCombatDamage, mana: path.manaSpent,
        noncombat: game?.objectives.OPPONENT_NONCOMBAT_DAMAGE,
        retainedEnd: ledger.timing.retainedTokens,
        unresolvedActivations: ledger.unresolvedActivations,
        productionByPhase: Object.fromEntries(["unexposed", "beforeRelease", "afterReleaseBeforeCast", "whileOnStack",
            "settlementTransaction", "afterSettlement"].map(key => [key, sum(batches.filter(b => phase(b) === key), b => b.count)])),
        commanderByPhase: Object.fromEntries(["unexposed", "beforeRelease", "afterReleaseBeforeCast", "whileOnStack",
            "settlementTransaction", "afterSettlement"].map(key => [key, sum(batches.filter(b => b.source === commander && phase(b) === key), b => b.count)])),
        postLoss: loss ? {
            recasts, entered: recoveredEntry, ready: recoveredReady, produced: recoveredProduction,
            recoveryDelay: delay(loss, recoveredProduction),
            oldVisitProduction: sum(postLossBatches.filter(b => ref(b.activation?.sourceVisit) === lostVisit), b => b.count),
            unresolvedVisitProduction: sum(postLossBatches.filter(b => b.source === commander && b.activation == null), b => b.count),
            independentProduction: sum(postLossBatches.filter(b => b.source != null && b.source !== commander), b => b.count),
            unattributedProduction: sum(postLossBatches.filter(b => b.source == null), b => b.count),
            retainedResourceDamage: sum(afterLoss.filter(u => retained.has(u.token) && dealsDamage(u)), u => u.amount),
            retainedResourceSacrifices: afterLoss.filter(u => retained.has(u.token) && u.kind === "SPENT").length,
            allTokenDamage: sum(afterLoss.filter(dealsDamage), u => u.amount),
            noncombatExamples: game?.objectives.OPPONENT_NONCOMBAT_DAMAGE.examples.filter(hit => hit.submission > loss.at),
        } : null,
    };
}

function distribution(values) {
    values.sort((a, b) => a - b);
    if (values.length === 0) return { values };
    const i = values.length >> 1;
    const total = sum(values, x => x);
    return { values, total, median: values.length % 2 ? values[i] : (values[i - 1] + values[i]) / 2,
        withoutLargest: total - values.at(-1) };
}

function rate(rows, predicate) {
    const n = rows.length;
    const count = rows.filter(predicate).length;
    if (n === 0) return { count, n };
    const p = count / n;
    const z = 1.96;
    const divisor = 1 + z * z / n;
    const center = (p + z * z / (2 * n)) / divisor;
    const half = z * Math.sqrt((p * (1 - p) + z * z / (4 * n)) / n) / divisor;
    return { count, n, wilson95: [Math.max(0, center - half), Math.min(1, center + half)] };
}

function summary(rows) {
    const lost = rows.filter(row => row.pressure.loss);
    const games = predicate => rows.filter(predicate).length;
    const types = kind => rows.flatMap(x => x.uses.filter(u => u.kind === kind));
    return {
        starts: rows.length, stops: tally(rows.map(r => r.stop)), terminal: tally(rows.flatMap(r => r.terminal)),
        entered: games(r => r.entered.length), ready: games(r => r.ready.length), activated: games(r => r.activations.length),
        produced: rate(rows, r => r.batches.some(b => b.source === commander)), hasteReady: games(r => r.hasteEntries.length),
        exposed: games(r => r.pressure.exposure), attempted: games(r => r.pressure.attempt), cast: games(r => r.pressure.cast),
        resolutions: tally(rows.flatMap(r => r.pressure.outcome ? [r.pressure.outcome] : [])),
        lost: lost.length, returned: games(r => r.pressure.routed), recast: games(r => r.postLoss?.recasts.length),
        reentered: games(r => r.postLoss?.entered), recovered: rate(lost, r => r.postLoss.produced),
        recoveryTurns: distribution(lost.flatMap(r => r.postLoss.recoveryDelay ? [r.postLoss.recoveryDelay.turns] : [])),
        recoverySubmissions: distribution(lost.flatMap(r => r.postLoss.recoveryDelay ? [r.postLoss.recoveryDelay.submissions] : [])),
        recastMana: lost.flatMap(r => r.postLoss.recasts.map(c => c.mana)),
        retainedAtLoss: distribution(lost.map(r => r.pressure.loss.retainedTokens.length)),
        postLossOldAbility: distribution(lost.map(r => r.postLoss.oldVisitProduction)),
        postLossIndependent: distribution(lost.map(r => r.postLoss.independentProduction)),
        postLossRetainedDamage: distribution(lost.map(r => r.postLoss.retainedResourceDamage)),
        production: distribution(rows.map(r => sum(r.batches, b => b.count))),
        commander: distribution(rows.map(r => sum(r.batches.filter(b => b.source === commander), b => b.count))),
        combat: distribution(rows.map(r => r.combat)), tokenCombat: sum(types("COMBAT"), u => u.amount),
        tokenEntryDamage: sum(types("ENTRY").filter(u => u.objective === "OPPONENT_NONCOMBAT_DAMAGE"), u => u.amount),
        losses: rate(rows, r => r.terminal.some(k => k.startsWith("TERMINAL/opponent/"))),
    };
}

function observedSuffix(row, admitted) {
    const batches = row.batches.filter(x => x.at > row.prefix && admitted(x));
    const uses = row.uses.filter(x => x.at > row.prefix && admitted(x));
    const d = row.pressure;
    const at = point => point && point.at > row.prefix && admitted(point) ? point : null;
    return {
        bolt: at(d.settlement) && d.outcome, loss: at(d.loss?.time), routed: at(d.routed),
        reentered: at(row.postLoss?.entered), recovered: at(row.postLoss?.produced),
        tokens: sum(batches, b => b.count), commanderTokens: sum(batches.filter(b => b.source === commander), b => b.count),
        tokenCombat: sum(uses.filter(u => u.kind === "COMBAT"), u => u.amount),
        tokenEntryDamage: sum(uses.filter(u => u.objective === "OPPONENT_NONCOMBAT_DAMAGE"), u => u.amount),
    };
}

function coverageKeys(rows) {
    const keys = new Set();
    for (const row of rows) {
        const d = row.pressure;
        if (d.outcome != null) keys.add(`BOLT/${d.outcome}`);
        for (const [phase, amount] of Object.entries(row.commanderByPhase))
            if (d.exposure && amount > 0) keys.add(`COMMANDER_PRODUCTION/${phase}`);
        if (d.loss != null) {
            if (row.postLoss.oldVisitProduction) keys.add("OLD_VISIT_RESOLVED_AFTER_LOSS");
            if (row.postLoss.independentProduction) keys.add("INDEPENDENT_PRODUCTION_AFTER_LOSS");
            if (row.postLoss.retainedResourceDamage) keys.add("RETAINED_TOKEN_DAMAGE");
            if (d.zoneChoice === false) keys.add("LEFT_IN_GRAVEYARD");
            if (row.postLoss.recasts.length) keys.add("COMMAND_RECAST");
            if (row.postLoss.produced) keys.add("RECOVERED_PRODUCTION");
        }
    }
    return [...keys].sort();
}

function siblings(branches, natural) {
    const groups = new Map();
    for (const branch of branches) {
        if (!/^(THREAT_RESPONSE|EXPOSED_PRODUCER|COMMAND_ROUTING|RECOVER_COMMAND)$/.test(branch.family)) continue;
        const key = [branch.family, branch.engineSeed, branch.prefix, branch.prefixDigest].join("/");
        if (!groups.has(key)) groups.set(key, []);
        groups.get(key).push(branch);
    }
    return [...groups.values()].filter(paths => paths.length > 1).map(paths => {
        const [root] = paths;
        const length = Math.min(...paths.map(p => p.attempts));
        const completeTurn = Math.min(...paths.map(p => p.endTurn)) - 1;
        return { family: root.family, seed: root.engineSeed, prefix: root.prefix, digest: root.prefixDigest, turn: root.prefixTurn,
            length, completeTurn, lanes: paths.map(path => {
                const row = evidence(path, natural.get(path.engineSeed));
                return { ...row, opening: path.opening, equalSubmissions: observedSuffix(row, x => x.at <= root.prefix + length),
                    equalCompleteTurns: observedSuffix(row, x => x.turn <= completeTurn),
                    actions: path.actions ?? [], sharedActions: path.sharedActions ?? [] };
            }) };
    });
}

const cells = raw.cells.map(cell => {
    const { broad, reference, branches, ...cost } = cell.coverage;
    const natural = new Map(broad.map(path => [path.engineSeed, path]));
    const originals = broad.map((path, index) => evidence(path, null, cell.games[index]));
    const ordinary = reference.map(path => evidence(path));
    const directed = branches.map(path => evidence(path, natural.get(path.engineSeed)));
    const integratedKeys = coverageKeys(originals.concat(directed));
    const ordinaryKeys = coverageKeys(ordinary);
    assert.equal(cost.referenceAttempts, cost.broadAttempts + cost.diagnosticAttempts + cost.branchAttempts);
    assert.deepEqual(originals.map(r => r.digest), ordinary.slice(0, originals.length).map(r => r.digest));
    return { deck: cell.deck, condition: cell.condition, cost, original: summary(originals), ordinary: summary(ordinary),
        originalPaths: originals, ordinaryPaths: ordinary, conditional: {
            paths: branches.length, stops: tally(branches.map(path => path.stop)), families: tally(branches.map(path => path.family)),
            outcomes: tally(directed.flatMap(row => row.pressure.outcome ? [row.pressure.outcome] : [])),
            failures: directed.filter(row => row.failure).map(({ seed, prefix, prefixDigest, digest, stop, failure, failedSource }) =>
                ({ seed, prefix, prefixDigest, digest, stop, failure, failedSource })),
            integratedOnly: integratedKeys.filter(k => !ordinaryKeys.includes(k)),
            ordinaryOnly: ordinaryKeys.filter(k => !integratedKeys.includes(k)),
            siblings: siblings(branches, natural),
        } };
});

function paired(base, compared) {
    return base.originalPaths.map((game, i) => {
        const other = compared.originalPaths[i];
        assert.equal(game.seed, other.seed);
        const tokens = row => sum(row.batches, x => x.count);
        const production = row => sum(row.batches.filter(x => x.source === commander), x => x.count);
        return { seed: game.seed, tokenDifference: tokens(other) - tokens(game),
            commanderDifference: production(other) - production(game), combatDifference: other.combat - game.combat,
            terminals: [game.terminal, other.terminal] };
    });
}
const comparisons = [
    ...request.conditions.map(condition => ({ by: condition.pressure, cells: cells.filter(c => c.condition.pressure === condition.pressure) })),
    ...request.decks.map(deck => ({ by: deck.id, cells: cells.filter(c => c.deck === deck.id) })),
].map(c => ({ by: c.by, pairs: paired(...c.cells) }));
const header = JSON.stringify({ applicationRevision, engineRevision, engineImplementationSha256, policy, request, hasteDiscovery, comparisons });
fs.writeFileSync(output, `${header.slice(0, -1)},"cells":[\n${cells.map(cell => "  " + JSON.stringify(cell)).join(",\n")}\n]}\n`);
