const assert = require("node:assert/strict");
const fs = require("node:fs");
const { producerFor } = require("./production-batch.cjs");

const [input, output] = process.argv.slice(2);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const rows = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, ""))
    .filter(line => line.startsWith("DEPENDENCY_REPORT "));
assert.equal(rows.length, 1);
const raw = JSON.parse(rows[0].slice("DEPENDENCY_REPORT ".length).replace(/\]\]><\/system-out>$/, ""));
const { applicationRevision, engineRevision, engineImplementationSha256, policy, request } = raw;
const primary = request.decks[0].commander;
const slot = request.decks[0].library.findIndex((card, index) => card !== request.decks.at(-1).library[index]);
const sum = (items, value) => items.reduce((total, item) => total + value(item), 0);
const add = (out, key, value = 1) => { out[key] = (out[key] ?? 0) + value; };
const tally = keys => keys.reduce((out, key) => { add(out, key); return out; }, {});
const ref = object => object == null ? null : `${object.entityId}/${object.generation}`;

function observation(path, original) {
    const ledger = path.production;
    const suffix = ledger.dependency;
    const anchor = path.prefix - (path.sharedActions ?? []).length;
    const earlier = original?.production;
    const batches = (earlier?.batches ?? []).filter(b => b.evidence.submission <= anchor).concat(ledger.batches);
    const commitments = (earlier?.commitments ?? []).filter(c => c.at <= anchor).concat(ledger.commitments);
    const hits = (earlier?.dependency.hits ?? []).filter(h => h.at <= anchor).concat(suffix.hits);
    const uses = (earlier?.uses ?? []).filter(u => u.at <= anchor).concat(ledger.uses);
    const timeline = ledger.timing.inherited.concat(ledger.timing.moments);
    const evidence = batches.map(b => b.evidence);
    const birth = (at, token) => producerFor(evidence, at, token);
    const route = hit => {
        if (hit.tokenBirth != null) {
            const source = birth(hit.tokenBirth, hit.tokenVisit);
            if (source == null) return "TOKEN_BIRTH_UNATTRIBUTED";
            return source === primary ? "PRIMARY_TOKEN" : "INDEPENDENT_TOKEN";
        }
        if (hit.source === primary) return "PRIMARY_DIRECT";
        if (hit.kind === "COMBAT") return hit.token === false ? "OTHER_CREATURE" : "TOKEN_BIRTH_UNATTRIBUTED";
        return hit.source == null ? "UNATTRIBUTED" : "OTHER_RECORDED_SOURCE";
    };
    const primaryProduction = sum(batches.filter(b => b.evidence.source === primary), b => b.evidence.amount);
    const entered = timeline.some(m => m.kind === "ENTRY" && m.card === primary);
    const activated = commitments.some(c => c.mode === "ACTIVATE" && c.source === primary);
    const pressure = ledger.disruption;
    const retained = new Set((pressure.loss?.retainedTokens ?? []).map(ref));
    const continued = pressure.loss ? uses.filter(u => u.at > pressure.loss.time.at && retained.has(ref(u.token)) &&
        (u.kind === "COMBAT" || u.evidence?.objective === "OPPONENT_NONCOMBAT_DAMAGE")) : [];
    const dependency = !entered && !activated && !primaryProduction ? "NO_COMMANDER_ENTRY" :
        !activated && !primaryProduction ? "ENTRY_WITHOUT_ACTIVATION" :
        !primaryProduction ? "ACTIVATED_WITHOUT_LINKED_BATCH" :
        hits.some(h => route(h) === "PRIMARY_TOKEN") ? "LINKED_TOKEN_DAMAGE" : "PRODUCED_WITHOUT_LINKED_TOKEN_DAMAGE";
    return { path, batches, commitments, hits, uses, birth, route, pressure, continued, primaryProduction, dependency,
        entered, activated, closing: suffix.opponentLoss };
}

function amounts(hits, evidence) {
    const out = {};
    for (const hit of hits) {
        add(out, `${evidence.route(hit)}/${hit.kind}`, hit.amount);
    }
    return out;
}

function outcome(evidence, accepts) {
    const { batches, hits, route, birth, closing } = evidence;
    const realized = batches.filter(b => accepts(b.evidence.submission, b.evidence.turn));
    const damage = hits.filter(h => accepts(h.at, h.turn));
    const byProducer = {};
    const tokenRoutes = {};
    const sources = {};
    for (const batch of realized) add(byProducer, batch.evidence.source ?? "unattributed", batch.evidence.amount);
    for (const hit of damage) {
        const key = `${hit.source ?? "unattributed"}/${hit.kind}/${hit.evidence}`;
        add(sources, key, hit.amount);
        if (hit.tokenBirth != null)
            add(tokenRoutes, `${birth(hit.tokenBirth, hit.tokenVisit) ?? "unattributed"}/${hit.kind}/${hit.source ?? "-"}`, hit.amount);
    }
    return {
        tokens: sum(realized, b => b.evidence.amount), byProducer, tokenRoutes, sources, damage: amounts(damage, evidence),
        terminal: closing && accepts(closing.at, closing.turn) || false,
        closingHits: damage.filter(hit => closing?.at === hit.at).map(hit => ({ ...hit, route: route(hit), birthSource: birth(hit.tokenBirth, hit.tokenVisit) })),
    };
}

function compact(evidence, candidate) {
    const { path, batches, commitments, pressure, continued, closing, entered, activated, dependency, primaryProduction } = evidence;
    const has = type => path.coverage.includes(type + "/" + candidate);
    return {
        seed: path.engineSeed, policySeed: path.policySeed, suffixSeed: path.suffixSeed, digest: path.digest,
        stop: path.stop, failure: path.failure, failedSource: path.failedSource, endTurn: path.endTurn, attempts: path.attempts,
        terminal: path.coverage.filter(key => key.startsWith("TERMINAL/")),
        candidate: { hand: has("IN_HAND"), offered: has("OFFERED_CAST"), cast: has("CAST"), entered: has("ESTABLISHED"),
            batches: batches.filter(b => b.evidence.source === candidate),
            hasteContext: path.production.timing.moments.some(m =>
                m.card === primary && m.kind === "READY" && m.haste && m.sick && m.complements.includes(candidate)) },
        pressure, entered, activated, dependency, primaryProduction, closing, observed: outcome(evidence, () => true),
        continuedDamage: sum(continued, u => u.amount),
        continuedAfterLoss: continued.map(u => ({ at: u.at, turn: u.turn, birth: u.birth, token: u.token,
            kind: u.kind, amount: u.amount, producer: evidence.birth(u.birth, u.token) })),
        independentProductionAfterLoss: pressure.loss ? sum(batches.filter(b => b.evidence.submission > pressure.loss.time.at &&
            b.evidence.source != null && b.evidence.source !== primary), b => b.evidence.amount) : 0,
        mana: path.manaSpent, sacrifices: path.sacrifices, retainedTokens: path.production.timing.retainedTokens,
        commanderAndSlotPayments: commitments.filter(c => c.source === primary || c.source === candidate),
    };
}

function distribution(values) {
    values.sort((a, b) => a - b);
    const i = values.length >> 1;
    const total = sum(values, x => x);
    return { values, total, median: values.length % 2 ? values[i] : (values[i - 1] + values[i]) / 2,
        withoutLargest: total - values.at(-1) };
}

function rate(n, reached) {
    const p = reached / n;
    const z = 1.96;
    const d = 1 + z * z / n;
    const center = (p + z * z / (2 * n)) / d;
    const half = z * Math.sqrt((p * (1 - p) + z * z / (4 * n)) / n) / d;
    return { reached, n, wilson95: [Math.max(0, center - half), Math.min(1, center + half)] };
}

function summary(games, candidate) {
    const losses = games.filter(g => g.closing);
    const capability = predicate => games.filter(predicate).length;
    const contribution = (g, prefix) => Object.entries(g.observed.damage)
        .filter(([key]) => key.startsWith(prefix + "/")).reduce((n, [, value]) => n + value, 0);
    return {
        games: games.length, stops: tally(games.map(g => g.stop)),
        entered: capability(g => g.entered), activated: capability(g => g.activated), produced: capability(g => g.primaryProduction > 0),
        candidate: ["hand", "offered", "cast", "entered"].map(stage => [stage, capability(g => g.candidate[stage])]),
        candidateProduced: capability(g => g.candidate.batches.length),
        candidateRepeatedProduction: capability(g => g.candidate.batches.length > 1),
        candidateHasteContext: capability(g => g.candidate.hasteContext),
        candidateTokenDamage: distribution(games.map(g => Object.entries(g.observed.tokenRoutes)
            .filter(([key]) => key.startsWith(candidate + "/") && !key.includes("OPPONENT_EXPLICIT_LIFE_LOSS"))
            .reduce((n, [, value]) => n + value, 0))),
        candidateCombat: distribution(games.map(g => g.observed.sources[candidate + "/COMBAT/EVENT_SOURCE"] ?? 0)),
        dependency: tally(games.map(g => g.dependency)),
        opponentLoss: rate(games.length, losses.length), lossesByDependency: tally(losses.map(g => g.dependency)),
        lossesAfterRemoval: losses.filter(g => g.pressure.loss).length,
        independentProduced: capability(g => Object.keys(g.observed.byProducer).some(s => s !== primary && s !== "unattributed")),
        independentTokenDamage: distribution(games.map(g => contribution(g, "INDEPENDENT_TOKEN"))),
        primaryTokenDamage: distribution(games.map(g => contribution(g, "PRIMARY_TOKEN"))),
        commanderTokens: distribution(games.map(g => g.primaryProduction)),
        tokens: distribution(games.map(g => g.observed.tokens)), mana: distribution(games.map(g => g.mana)),
        retainedDamageAfterLoss: distribution(games.map(g => g.continuedDamage)),
        independentProductionAfterLoss: distribution(games.map(g => g.independentProductionAfterLoss)),
    };
}

function siblings(branches, original, candidate) {
    const byPrefix = new Map();
    for (const branch of branches) {
        if (!/^(ESTABLISH_COMMAND|RECOVER_COMMAND|PRODUCER_CAST|PAYOFF_CAST|PRODUCER_ATTACK|AFTER_PRODUCER_ATTACK|AFTER_PRODUCTION|TOKEN_ATTACK)$/.test(branch.family)) continue;
        const key = [branch.engineSeed, branch.family, branch.prefix, branch.prefixDigest].join("/");
        if (!byPrefix.has(key)) byPrefix.set(key, []);
        byPrefix.get(key).push(branch);
    }
    return [...byPrefix.values()].filter(paths => paths.length > 1).map(paths => {
        const [root] = paths;
        const length = Math.min(...paths.map(p => p.attempts));
        const completeTurn = Math.min(...paths.map(p => p.endTurn)) - 1;
        return { family: root.family, seed: root.engineSeed, prefix: root.prefix, turn: root.prefixTurn,
            prefixDigest: root.prefixDigest, length, completeTurn,
            lanes: paths.map(path => {
                const e = observation(path, original.get(path.engineSeed));
                const prefix = path.prefix;
                const brief = compact(e, candidate);
                const retainActions = path.opening === candidate || brief.candidate.batches.length ||
                    brief.closing || path.family === "RECOVER_COMMAND" || path.family.includes("PRODUCER_ATTACK");
                return { opening: path.opening, ...brief,
                    suffixCommitments: e.commitments.filter(commit => commit.at > prefix && commit.at <= prefix + length),
                    equalSubmissions: outcome(e, at => at > prefix && at <= prefix + length),
                    equalCompleteTurns: outcome(e, (at, turn) => at > prefix && turn <= completeTurn),
                    actions: retainActions ? path.actions : undefined, sharedActions: retainActions ? path.sharedActions : undefined };
            }),
        };
    });
}

function keys(items) {
    return new Set(items.flatMap(g => [
        ...Object.keys(g.observed.byProducer).map(s => `PRODUCER/${s}`),
        ...Object.keys(g.observed.tokenRoutes).map(s => `USE/${s}`),
        ...(g.closing ? [`OPPONENT_LOSS/${g.dependency}`] : []),
    ]));
}

const cells = raw.cells.map(cell => {
    const { broad, reference, branches, ...cost } = cell.coverage;
    const candidate = request.decks.find(d => d.id === cell.deck).library[slot];
    const original = new Map(broad.map(path => [path.engineSeed, path]));
    const base = broad.map(path => compact(observation(path), candidate));
    const ordinary = reference.map(path => compact(observation(path), candidate));
    const paths = branches.map(path => compact(observation(path, original.get(path.engineSeed)), candidate));
    const integratedKeys = keys(base.concat(paths));
    const ordinaryKeys = keys(ordinary);
    assert.equal(cost.broadAttempts + cost.branchAttempts + cost.diagnosticAttempts, cost.referenceAttempts);
    assert.deepEqual(base.map(row => row.digest), ordinary.slice(0, base.length).map(row => row.digest));
    return { deck: cell.deck, condition: cell.condition, candidate, cost, original: summary(base, candidate), ordinary: summary(ordinary, candidate),
        originalPaths: base, ordinaryPaths: ordinary, conditional: {
            paths: paths.length, families: tally(branches.map(path => path.family)), stops: tally(paths.map(path => path.stop)),
            failures: paths.filter(path => path.failure).map(({ seed, digest, stop, failure, failedSource }) =>
                ({ seed, digest, stop, failure, failedSource })),
            producedBySlot: paths.filter((path, index) =>
                path.candidate.batches.some(b => b.evidence.submission > branches[index].prefix)).length,
            integratedOnly: [...integratedKeys].filter(k => !ordinaryKeys.has(k)).sort(),
            ordinaryOnly: [...ordinaryKeys].filter(k => !integratedKeys.has(k)).sort(),
            siblings: siblings(branches, original, candidate),
        } };
});

const paired = request.conditions.map(condition => {
    const set = cells.filter(c => c.condition.pressure === condition.pressure);
    const [baseline, ...variants] = set;
    return { condition, comparisons: variants.map(variant => ({
        deck: variant.deck,
        differences: baseline.originalPaths.map((base, index) => {
            const game = variant.originalPaths[index];
            assert.equal(base.seed, game.seed);
            return { seed: game.seed, tokens: game.observed.tokens - base.observed.tokens,
                commanderTokens: game.primaryProduction - base.primaryProduction, mana: game.mana - base.mana,
                opponentLoss: [Boolean(base.closing), Boolean(game.closing)] };
        }),
    })) };
});
const findings = raw.discovery.filter(group => group.objective !== "OPPONENT_EXPLICIT_LIFE_LOSS");
const header = JSON.stringify({ applicationRevision, engineRevision, engineImplementationSha256, policy, request, findings, paired });
fs.writeFileSync(output, `${header.slice(0, -1)},"cells":[\n${cells.map(c => "  " + JSON.stringify(c)).join(",\n")}\n]}\n`);
