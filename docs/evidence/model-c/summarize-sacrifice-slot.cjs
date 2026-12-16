const assert = require("node:assert/strict");
const fs = require("node:fs");
const source = process.argv[2] ?? "build/test-results/test/TEST-dev.mtg.assistant.scenarios.SacrificeSlotAlternativesTest.xml";
const output = process.argv[3] ?? "generated/sacrifice-slot-measurements.json";
const xml = fs.readFileSync(source, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const lines = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, "").replace(/\]\]><\/system-out>$/, ""));
const tagged = tag => lines.filter(line => line.startsWith(tag + " ")).map(line => line.slice(tag.length + 1));
const rows = tagged("SLOT_GAME").map(JSON.parse);
const bindings = tagged("SLOT_BINDING").map(JSON.parse);
const controls = tagged("SLOT_CONTROL");
const verdicts = tagged("SLOT_VERDICT");
const compare = (a, b) => a.localeCompare(b);
rows.sort((a, b) => a.seed - b.seed || compare(a.candidate, b.candidate));
assert.equal(rows.length, 84);
assert.equal(bindings.length, 3);
assert.equal(controls.length, 3);
assert.equal(verdicts.length, 3);
const groupKeys = new Set(rows.map(row => [Math.floor(row.seed / 1000) * 1000, row.candidate].join("|")));
const total = (items, by) => items.reduce((sum, item) => sum + by(item), 0);
const count = (items, predicate) => items.filter(predicate).length;
const mean = items => items.length ? total(items, number => number) / items.length : null;
const summaries = [...groupKeys].map(key => {
    const [batchText, candidate] = key.split("|");
    const batch = Number(batchText);
    const games = rows.filter(row => row.seed >= batch && row.seed < batch + 1000 && row.candidate === candidate);
    assert.equal(games.length, batch === 290000 ? 4 : 12);
    const deaths = games.flatMap(row => row.deaths);
    const available = games.filter(row => row.firstOffer !== null);
    return {
        batch, candidate, starts: games.length,
        firstHand: count(games, row => row.firstHand !== null),
        offered: available.length,
        meanFirstOfferTurn: mean(available.map(row => row.firstOffer)),
        meanFirstCastTurn: mean(games.filter(row => row.casts.length).map(row => Number(row.casts[0].split("/")[1]))),
        castStarts: count(games, row => row.casts.length),
        casts: total(games, row => row.casts.length),
        manaSpent: total(games, row => row.paidMana),
        deaths: deaths.length,
        sacrificedBodies: count(deaths, death => death.sacrifice),
        tokens: total(deaths, death => death.tokens.length),
        tappedEntries: total(games, row => row.tappedEntries),
        linkedDrains: total(deaths, death => death.cutthroatResolutions.length),
        linkedTokenDeathDrains: total(games, row => row.tokenDeathDrains),
        bodyCombat: total(games, row => row.bodyCombat),
        tokenCombat: total(games, row => row.tokenCombat),
        slotPayments: total(games, row => row.bombardmentPayments),
        tokenPayments: total(games, row => row.tokenBombardmentPayments),
        slotOutletDamage: total(games, row => row.outletDamage),
        tokenMana: total(games, row => row.scionMana),
        focalLosses: count(games, row => row.losses.some(loss => loss.startsWith("e0/"))),
        opponentLosses: count(games, row => row.losses.some(loss => loss.startsWith("e1/"))),
        failures: games.filter(row => row.failure !== null).map(row => ({ seed: row.seed, reason: row.failure })),
        submissions: total(games, row => row.submissions),
    };
});
const outputJson = JSON.stringify({ verdicts, bindings, controls, summaries }, null, 2).slice(0, -2) +
    ',\n  "games": [\n' + rows.map(row => '    ' + JSON.stringify(row)).join(',\n') + '\n  ]\n}\n';
fs.writeFileSync(output, outputJson);
for (const summary of summaries) console.log(JSON.stringify(summary));
