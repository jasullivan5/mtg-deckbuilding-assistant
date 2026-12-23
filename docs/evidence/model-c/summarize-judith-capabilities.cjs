const assert = require("node:assert/strict");
const fs = require("node:fs");

const [input, output, application, engine] = process.argv.slice(2);
assert.match(application, /^[0-9a-f]{40}$/);
assert.match(engine, /^[0-9a-f]{40}$/);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const lines = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, "")
    .replace(/\]\]><\/system-out>$/, ""));
const records = tag => lines.filter(line => line.startsWith(tag + " "))
    .map(line => JSON.parse(line.slice(tag.length + 1)));
const games = records("JUDITH_GAME");
const structures = Object.assign({}, ...records("JUDITH_STRUCTURE"));
const candidates = records("JUDITH_CANDIDATE");
const roots = records("JUDITH_ROOT");
const sum = (group, fn) => group.reduce((total, row) => total + fn(row), 0);
const categories = [...new Set(games.flatMap(row => Object.keys(row.windows)))].sort();
const groups = new Map();
for (const row of games) {
    const key = JSON.stringify([row.deck, row.condition]);
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(row);
}
assert.ok(games.length === 8 || games.length === 32);
assert.equal(new Set(games.map(row => JSON.stringify([row.deck, row.condition, row.seed]))).size, games.length);
const summary = [...groups].map(([key, group]) => {
    const [deck, condition] = JSON.parse(key);
    const windows = Object.fromEntries(categories.map(category => [category, {
        games: group.filter(row => row.windows[category] > 0).length,
        windows: sum(group, row => row.windows[category] ?? 0),
    }]));
    const objectives = Object.fromEntries(Object.keys(group[0].objectives).map(objective => [
        objective, Object.fromEntries(["observed", "attributed", "inferred", "sourceOnly", "linkedFromTokenProduction"]
            .map(field => [field, sum(group, row => row.objectives[objective][field])])),
    ]));
    return { deck, condition, starts: group.length, windows, objectives,
        ...Object.fromEntries(["attempts", "accepted", "deferrals", "sacrifices", "deaths", "manaSpent",
            "sacrificeMana", "candidateCasts", "candidateActivations", "elapsedNs", "offerNs", "replayNs"].map(key => [key, sum(group, row => row[key])])),
        defenderBlocks: sum(group, row => row.combat.windowsWithStagedBlock),
        deployments: group.filter(row => row.combat.defendersDeployed > 0).length,
        deathsInStagedHitTransactions: sum(group, row => row.combat.focalDeathsInStagedHitTransactions),
        combatDamage: sum(group, row => row.combat.focalCombatDamageToOpponent),
        horizons: group.filter(row => row.stop === "TURN_LIMIT").length,
        losses: group.filter(row => row.losses.length).map(row => [row.seed, row.losses]),
        incomplete: group.filter(row => !["TURN_LIMIT", "TERMINAL"].includes(row.stop))
            .map(row => [row.seed, row.stop, row.failure, row.attempts]),
    };
});
const parts = { structures: Object.entries(structures), candidates, games, roots };
const receipt = JSON.stringify({ application, engine, summary }, null, 2).slice(0, -2) +
    ",\n" + Object.entries(parts).map(([key, entries]) => "  " + JSON.stringify(key) + ": [\n" +
        entries.map(entry => "    " + JSON.stringify(entry)).join(",\n") + "\n  ]").join(",\n") + "\n}\n";
assert.equal(JSON.parse(receipt).games.length, games.length);
fs.writeFileSync(output, receipt);
for (const row of summary) console.log(JSON.stringify(row));
