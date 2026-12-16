const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { chainEvidence, producerOrigins } = require("./inspect-transfer.cjs");

const output = process.argv[2] ?? "generated/commander-comparison.json";
const inputs = process.argv.slice(3);
assert(inputs.length, "Pass one or more successful CommanderDeckComparisonTest XML files.");
const rows = [];
const branches = [];
const discovery = new Map();
const spec = { producer: "Krenko, Mob Boss", consumer: "Impact Tremors", token: "Goblin Token",
    mechanism: "activation", quantity: null };
for (const input of inputs) {
    const xml = fs.readFileSync(input, "utf8");
    assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
    const messages = xml.match(/<system-out><!\[CDATA\[([\s\S]*?)\]\]><\/system-out>/)?.[1] ?? "";
    for (const line of messages.trim().split(/\r?\n/)) {
        const space = line.indexOf(" ");
        const tag = line.slice(0, space);
        const body = line.slice(space + 1);
        if (tag === "COMMANDER_DISCOVERY") discovery.set(body, JSON.parse(body));
        if (tag === "COMMANDER_GAME") rows.push(interpret(JSON.parse(body)));
        if (tag === "COMMANDER_BRANCH") branches.push(interpret(JSON.parse(body)));
    }
}

function interpret({ entries, ...row }) {
    const input = { entryEvidence: entries };
    const origins = producerOrigins(input, spec);
    const chains = chainEvidence(input, spec, origins);
    return { ...row, chains: chains.map(chain => {
        const { turn, submission, status, isolated, tokens, origin } = chain;
        return { turn, submission, status, tokens: isolated ? tokens : [], observedEntries: tokens.length,
            commitment: origin ?? null, linked: chain.linked, combat: isolated ? chain.combat : [],
            helpedClose: isolated && [...chain.linked, ...chain.combat].some(hit => hit.submission === row.closingAt) };
    }), unresolved: [...origins.values()].filter(origin => !chains.some(chain => chain.spell === origin.id)) };
}

const count = (items, predicate) => items.filter(predicate).length;
const sum = (items, measure) => items.reduce((total, item) => total + measure(item), 0);
const groups = Map.groupBy(rows, row => [row.batch, row.alternative, row.pressure].join("/"));
const summaries = [...groups].sort().map(([cell, games]) => {
    const chains = games.flatMap(row => row.chains);
    return { cell, starts: games.length, startsOffered: count(games, row => row.firstAffordable !== null),
        startsCast: count(games, row => row.casts.length), startsActivated: count(games, row => row.activations),
        isolatedTokens: sum(chains, chain => chain.tokens.length),
        linkedTremorsDamage: sum(chains, chain => sum(chain.linked, hit => hit.amount)),
        linkedTokenCombat: sum(chains, chain => sum(chain.combat, hit => hit.amount)),
        linkedClosingStarts: count(games, row => row.chains.some(chain => chain.helpedClose)),
        lands: sum(games, row => row.lands), manaSpent: sum(games, row => row.manaSpent),
        signetMana: sum(games, row => row.signetMana), sacrificeMana: sum(games, row => row.sacrificeMana),
        released: count(games, row => row.released), cast: count(games, row => row.castAt !== null),
        hexproofWait: count(games, row => row.protectedWait),
        hit: count(games, row => row.hit !== null), killed: count(games, row => row.killed),
        recast: count(games, row => row.recastAfterHit),
        survivingCommitment: count(games, row => row.killed && row.chains.some(chain =>
            chain.tokens.length && chain.commitment?.submission < row.hitAt && chain.submission > row.hitAt)),
        producedAfterRecast: count(games, row => row.killed && row.recastAfterHit && row.chains.some(chain =>
            chain.tokens.length && chain.commitment?.submission > row.hitAt)),
        losses: count(games, row => row.loss !== null),
        focalLosses: count(games, row => row.focalLoss !== null),
        stops: Object.fromEntries([...Map.groupBy(games, row => row.stop)].map(([stop, runs]) => [stop, runs.length])),
        submissions: sum(games, row => row.submissions), atomicDeferrals: sum(games, row => row.deferred) };
});
assert(summaries.length && rows.every(row => row.policySeed === row.seed + 10000));
assert.equal(new Set(rows.map(row => [row.seed, row.alternative, row.pressure].join("/"))).size, rows.length);
fs.mkdirSync(path.dirname(output), { recursive: true });
const compact = array => array.map(item => "    " + JSON.stringify(item)).join(",\n");
fs.writeFileSync(output, "{\n  \"discovery\": [\n" + compact([...discovery.values()].flat()) +
    "\n  ],\n  \"summaries\": [\n" + compact(summaries) +
    "\n  ],\n  \"branches\": [\n" + compact(branches) + "\n  ],\n  \"games\": [\n" + compact(rows) + "\n  ]\n}\n");
for (const summary of summaries) console.log(JSON.stringify(summary));
