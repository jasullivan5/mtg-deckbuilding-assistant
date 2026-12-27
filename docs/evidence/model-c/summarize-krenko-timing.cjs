const assert = require("node:assert/strict");
const fs = require("node:fs");

const [input, output] = process.argv.slice(2);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const records = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, ""))
    .filter(line => line.startsWith("TIMING_REPORT "));
assert.equal(records.length, 1);
const raw = JSON.parse(records[0].slice("TIMING_REPORT ".length).replace(/\]\]><\/system-out>$/, ""));
const { applicationRevision, engineRevision, engineImplementationSha256, policy, request, hasteDiscovery } = raw;
const commander = request.decks[0].commander;
const changed = request.decks[1].library.find((card, index) => card !== request.decks[0].library[index]);
const removed = request.decks[0].library.find((card, index) => card !== request.decks[1].library[index]);
const sum = (rows, project) => rows.reduce((total, row) => total + project(row), 0);
const tally = rows => rows.reduce((result, key) => { result[key] = (result[key] ?? 0) + 1; return result; }, {});
const sameVisit = (a, b) => a != null && b != null && a.entityId === b.entityId && a.generation === b.generation;
const first = (moments, card, kind) => moments.find(m => m.kind === kind && m.card === card);
const diff = (earlier, later) => earlier && later && later.at >= earlier.at ?
    { turns: later.turn - earlier.turn, submissions: later.at - earlier.at } : null;

function outcomes(path, admitted) {
    const ledger = path.production;
    const batches = ledger.batches.filter(row => admitted(row.evidence.submission, row.evidence.turn));
    const uses = ledger.uses.filter(row => admitted(row.at, row.turn));
    const commanderBatches = batches.filter(row => row.evidence.source === commander)
        .map(row => ({ turn: row.evidence.turn, at: row.evidence.submission,
            amount: row.evidence.amount, nativeInput: row.nativeCountBeforeResolution, stack: row.evidence.resolutionId }));
    const born = new Set(batches.flatMap(b => b.evidence.tokens.map(id => `${b.evidence.submission}/${id}`)));
    return {
        tokens: sum(batches, row => row.evidence.amount),
        commanderTokens: sum(commanderBatches, row => row.amount),
        commanderBatches,
        tokenCombat: sum(uses.filter(row => row.kind === "COMBAT"), row => row.amount),
        tokenEntryDamage: sum(uses.filter(row => row.kind === "ENTRY" &&
            row.evidence.objective === "OPPONENT_NONCOMBAT_DAMAGE"), row => row.amount),
        tokenAttacks: uses.filter(row => row.kind === "ATTACK").length,
        tokenSacrifices: uses.filter(row => row.kind === "SPENT").length,
        newTokensLeaving: new Set(uses.filter(row => (row.kind === "LEFT" || row.kind === "SPENT") &&
            born.has(`${row.birth}/${row.token.entityId}`)).map(row => `${row.birth}/${row.token.entityId}`)).size,
    };
}

function trajectory(path, game) {
    const ledger = path.production;
    const moments = ledger.timing.moments;
    const entry = first(moments, commander, "ENTRY");
    const readiness = moments.filter(row => row.kind === "READY" && row.card === commander);
    const ready = readiness.find(row => sameVisit(row.visit, entry?.visit));
    const activations = ledger.commitments.filter(row => row.mode === "ACTIVATE" && row.source === commander);
    const activated = activations.find(row => sameVisit(row.sourceVisit, entry?.visit));
    const production = ledger.batches.find(row => row.evidence.source === commander)?.evidence;
    const fromFirstVisit = ledger.batches.find(row => row.evidence.source === commander &&
        activations.some(act => act.stackId != null && act.stackId === row.evidence.resolutionId &&
            sameVisit(act.sourceVisit, entry?.visit)))?.evidence;
    const didNotUseReadyTurn = ready != null && !activations.some(row => row.turn === ready.turn && sameVisit(row.sourceVisit, ready.visit));
    const through = outcomes(path, () => true);
    return {
        seed: path.engineSeed, policySeed: path.policySeed, endTurn: path.endTurn, submissions: path.attempts,
        stop: path.stop, failure: path.failure, digest: path.digest,
        terminal: path.coverage.filter(key => key.startsWith("TERMINAL/")),
        commander: { offer: first(moments, commander, "OFFER"), cast: first(moments, commander, "CAST"), entry, ready,
            activated, production: production && { at: production.submission, turn: production.turn },
            readyGame: readiness.length > 0, activatedGame: activations.length > 0, didNotUseReadyTurn,
            readiness, activations,
            readyTurns: new Set(readiness.map(row => row.turn)).size,
            acceptedActivations: activations.length, firstVisitReadyDelay: diff(entry, ready),
            firstVisitProductionDelay: diff(entry, fromFirstVisit &&
                { at: fromFirstVisit.submission, turn: fromFirstVisit.turn }) },
        complements: moments.filter(row => row.card !== commander && row.kind !== "READY" && row.kind !== "ACTIVATE"),
        hasteBypassReady: readiness.filter(row => row.haste && row.sick),
        slotEstablished: path.coverage.includes("ESTABLISHED/" + changed),
        removedSlot: ["IN_HAND", "OFFERED_CAST", "ESTABLISHED"].map(key => path.coverage.includes(key + "/" + removed)),
        unresolvedActivations: ledger.unresolvedActivations,
        ...through, combat: ledger.opposingCombatDamage, life: game?.life, mana: path.manaSpent,
        retained: ledger.timing.retainedTokens,
        noncombat: game?.objectives.OPPONENT_NONCOMBAT_DAMAGE,
        atTurn: [20, 28, 40].map(turn => ({
            turn, observed: path.endTurn > turn || path.stop === "TERMINAL" || path.stop === "TURN_LIMIT",
            ...outcomes(path, (_at, actionTurn) => actionTurn <= turn),
        })),
    };
}

function distribution(rows, select) {
    const values = rows.map(select).filter(value => value != null).sort((a, b) => a - b);
    if (values.length === 0) return { n: 0, values };
    const mid = values.length >> 1;
    return { n: values.length, median: values.length % 2 ? values[mid] : (values[mid - 1] + values[mid]) / 2, values };
}

function cohort(rows) {
    const incidence = predicate => rows.filter(predicate).length;
    function rate(predicate) {
        const n = rows.length;
        const count = incidence(predicate);
        const observed = count / n;
        const z = 1.96;
        const denominator = 1 + z * z / n;
        const center = (observed + z * z / (2 * n)) / denominator;
        const half = z * Math.sqrt((observed * (1 - observed) + z * z / (4 * n)) / n) / denominator;
        return { count, n, observed, wilson95: [Math.max(0, center - half), Math.min(1, center + half)] };
    }
    return {
        games: rows.length, stops: tally(rows.map(row => row.stop)),
        offered: incidence(row => row.commander.offer), cast: incidence(row => row.commander.cast),
        entered: incidence(row => row.commander.entry), ready: incidence(row => row.commander.readyGame),
        activated: incidence(row => row.commander.activatedGame), produced: incidence(row => row.commander.production),
        sameTurnReady: incidence(row => row.commander.firstVisitReadyDelay?.turns === 0),
        hasteBypassReady: incidence(row => row.hasteBypassReady.length), deferredReadyTurn: incidence(row => row.commander.didNotUseReadyTurn),
        changedInHand: incidence(row => first(row.complements, changed, "HAND")),
        changedOffered: incidence(row => first(row.complements, changed, "OFFER")),
        changedEstablished: incidence(row => row.slotEstablished),
        removedSlot: ["inHand", "offered", "established"].map((stage, i) => [stage, incidence(row => row.removedSlot[i])]),
        terminal: tally(rows.flatMap(row => row.terminal)),
        rates: {
            commanderProduction: rate(row => row.commander.production),
            opponentLoss: rate(row => row.terminal.some(key => key.startsWith("TERMINAL/opponent/"))),
        },
        entryTurn: distribution(rows, row => row.commander.entry?.turn),
        firstReadyTurn: distribution(rows, row => row.commander.ready?.turn),
        firstProductionTurn: distribution(rows, row => row.commander.production?.turn),
        readinessDelayTurns: distribution(rows, row => row.commander.firstVisitReadyDelay?.turns),
        readinessDelaySubmissions: distribution(rows, row => row.commander.firstVisitReadyDelay?.submissions),
        productionDelayTurns: distribution(rows, row => row.commander.firstVisitProductionDelay?.turns),
        productionDelaySubmissions: distribution(rows, row => row.commander.firstVisitProductionDelay?.submissions),
        tokens: distribution(rows, row => row.tokens), commanderTokens: distribution(rows, row => row.commanderTokens),
        combat: distribution(rows, row => row.combat), tokenCombat: distribution(rows, row => row.tokenCombat),
        tokenEntryDamage: distribution(rows, row => row.tokenEntryDamage), retained: distribution(rows, row => row.retained),
        observedNoncombat: distribution(rows, row => row.noncombat?.observed),
        throughTurn: [20, 28, 40].map((turn, index) => {
            const observed = rows.map(row => row.atTurn[index]).filter(row => row.observed);
            return { turn, observed: observed.length, total: distribution(observed, row => row.tokens),
                commander: distribution(observed, row => row.commanderTokens),
                tokenCombat: distribution(observed, row => row.tokenCombat) };
        }),
    };
}

function conditional(branches) {
    const structures = new Map();
    for (const path of branches) {
        if (!/^(COMPLEMENT_CAST|COMMAND_AFTER_COMPLEMENT|ESTABLISH_COMMAND|PRODUCER_ACTIVATE|AFTER_PRODUCER_ENTRY|AFTER_COMPLEMENT)$/.test(path.family)) continue;
        const key = [path.family, path.engineSeed, path.prefix, path.prefixDigest].join("/");
        if (!structures.has(key)) structures.set(key, []);
        structures.get(key).push(path);
    }
    const groups = [];
    for (const paths of structures.values()) {
        if (paths.length < 2) continue;
        const [root] = paths;
        const length = Math.min(...paths.map(p => p.attempts));
        const lastCompleteTurn = Math.min(...paths.map(p => p.endTurn)) - 1;
        groups.push({ seed: root.engineSeed, family: root.family, prefix: root.prefix, prefixDigest: root.prefixDigest,
            turn: root.prefixTurn, matchedSubmissions: length, lastCompleteTurn,
            lanes: paths.map(path => {
                const bySubmission = outcomes(path, at => at > root.prefix && at <= root.prefix + length);
                const byTurn = outcomes(path, (at, turn) => at > root.prefix && turn <= lastCompleteTurn);
                const timeline = path.production.timing;
                const studied = path.opening === changed || [...timeline.inherited, ...timeline.moments].some(m =>
                    m.card === changed && m.kind === "ENTRY");
                return { opening: path.opening, digest: path.digest, suffixSeed: path.suffixSeed, attempts: path.attempts,
                    endTurn: path.endTurn, stop: path.stop, failure: path.failure,
                    terminal: path.coverage.filter(key => key.startsWith("TERMINAL/")),
                    cutoff: bySubmission, completeTurns: byTurn, nativeProduction: outcomes(path, () => true).commanderBatches,
                    events: timeline.moments.filter(m => m.card === commander || m.card === changed || m.card === path.opening),
                    prefixEvents: timeline.inherited.filter(m => m.card === commander || m.card === changed),
                    retainedAtEnd: timeline.retainedTokens, opposingCombatAtEnd: path.production.opposingCombatDamage,
                    actions: studied || bySubmission.commanderTokens > 0 ? (path.actions ?? []) : undefined,
                    sharedActions: studied || bySubmission.commanderTokens > 0 ? (path.sharedActions ?? []) : undefined };
            }),
        });
    }
    return groups;
}

const cells = raw.cells.map(cell => {
    const { broad, reference, branches, ...cost } = cell.coverage;
    const original = broad.map((path, index) => trajectory(path, cell.games[index]));
    const ordinary = reference.map(path => trajectory(path));
    assert.deepEqual(ordinary.slice(0, original.length).map(row => row.digest), original.map(row => row.digest));
    assert.equal(cost.broadAttempts + cost.branchAttempts + cost.diagnosticAttempts, cost.referenceAttempts);
    return { deck: cell.deck, condition: cell.condition, cost, original: cohort(original), ordinary: cohort(ordinary),
        originalPaths: original, ordinaryPaths: ordinary, branches: {
            count: branches.length, stops: tally(branches.map(path => path.stop)),
            families: tally(branches.map(path => path.family)),
            terminal: tally(branches.flatMap(path => path.coverage.filter(key => key.startsWith("TERMINAL/")))),
            changedEstablished: branches.filter(path => first(path.production.timing.moments, changed, "ENTRY")).length,
            commanderProduction: branches.filter(path => path.production.batches.some(batch => batch.evidence.source === commander)).length,
            bypassWithChangedPresent: branches.filter(path => path.production.timing.moments.some(m =>
                m.card === commander && m.kind === "READY" && m.haste && m.sick && m.complements.includes(changed))).length,
            commanderYields: [...new Set(branches.flatMap(path => path.production.batches.filter(batch =>
                batch.evidence.source === commander).map(batch => batch.evidence.amount)))].sort((a, b) => a - b),
            failures: branches.filter(path => path.failure).map(({ engineSeed, family, prefix, stop, failure }) => ({
                engineSeed, family, prefix, stop, failure })),
            siblings: conditional(branches),
        } };
});
const pairs = request.conditions.map(condition => {
    const matches = cells.filter(cell => cell.condition.pressure === condition.pressure);
    const [baseline, variant] = matches.map(cell => cell.originalPaths);
    const paired = baseline.map((game, index) => {
        const other = variant[index];
        assert.equal(game.seed, other.seed);
        return { seed: game.seed, tokens: other.tokens - game.tokens, commanderTokens: other.commanderTokens - game.commanderTokens,
            combat: other.combat - game.combat, terminal: [game.terminal, other.terminal] };
    });
    return { condition, paired };
});
const header = JSON.stringify({ applicationRevision, engineRevision, engineImplementationSha256, policy, request, hasteDiscovery, pairs });
fs.writeFileSync(output, `${header.slice(0, -1)},"cells":[\n${cells.map(cell => "  " + JSON.stringify(cell)).join(",\n")}\n]}\n`);
