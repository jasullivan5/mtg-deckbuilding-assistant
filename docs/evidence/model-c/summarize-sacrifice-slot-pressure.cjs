const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const input = process.argv[2] ?? "build/test-results/test/TEST-dev.mtg.assistant.scenarios.SacrificeSlotPressureTest.xml";
const output = process.argv[3] ?? "generated/sacrifice-slot-pressure.json";
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const lines = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, "").replace(/\]\]><\/system-out>$/, ""));
const tagged = tag => lines.filter(line => line.startsWith(tag + " ")).map(line => line.slice(tag.length + 1));
const rows = tagged("TOKEN_GAME").map(line => JSON.parse(line));
const branches = tagged("TOKEN_BRANCH").map(line => JSON.parse(line));
const combat = tagged("TOKEN_COMBAT");
const payment = tagged("TOKEN_PAYMENT");
assert.equal(rows.length, 90);
assert.equal(branches.length, 2);
assert.equal(combat.length, 3);
assert.equal(payment.length, 1);
const main = rows.filter(row => row.replay.seed >= 301000);
const candidates = [...new Set(main.map(row => row.replay.candidate))];
const count = (rows, predicate) => rows.filter(predicate).length;
const sum = (rows, measure) => rows.reduce((total, row) => total + measure(row), 0);
const summaries = candidates.flatMap(candidate => ["PASSIVE", "ONE", "TWO"].map(dose => {
    const candidates = main.filter(row => row.replay.candidate === candidate && row.dose === dose);
    assert.equal(candidates.length, 8);
    return {
        candidate, dose,
        starts: candidates.length,
        released: count(candidates, row => row.releasedTurn !== null),
        cast: count(candidates, row => row.castAt !== null),
        hit: count(candidates, row => row.hit > 0),
        killedByHit: count(candidates, row => row.killedByHit),
        sacrificedBeforeHit: count(candidates, row => row.sacrificedBeforeHit),
        tappedAtCast: count(candidates, row => row.target?.tapped),
        replacements: sum(candidates, row => sum(row.replay.deaths, death => death.tokens.length)),
        laterSlotCasts: sum(candidates, row => row.laterSlotCasts),
        laterReplacements: sum(candidates, row => row.laterReplacements),
        recoveredReplacement: count(candidates, row => row.laterReplacements > 0),
        tokenPayments: sum(candidates, row => row.replay.tokenBombardmentPayments),
        tokenMana: sum(candidates, row => row.replay.scionMana),
        tokenCombat: sum(candidates, row => row.replay.tokenCombat),
        outletDamage: sum(candidates, row => row.replay.outletDamage),
        tokenDeathDrains: sum(candidates, row => row.replay.tokenDeathDrains),
        opponentLosses: count(candidates, row => row.replay.losses.some(loss => loss.startsWith("e1/"))),
        focalLosses: count(candidates, row => row.replay.losses.some(loss => loss.startsWith("e0/"))),
        boundaries: candidates.filter(row => row.replay.failure !== null)
            .map(row => ({ seed: row.replay.seed, reason: row.replay.failure })),
        submissions: sum(candidates, row => row.replay.submissions),
    };
}));
const received = JSON.stringify({ payment, combat, branches, summaries }, null, 2).slice(0, -2) +
    ',\n  "games": [\n' + rows.map(row => '    ' + JSON.stringify(row)).join(',\n') + '\n  ]\n}\n';
fs.mkdirSync(path.dirname(output), { recursive: true });
fs.writeFileSync(output, received);
for (const summary of summaries) console.log(JSON.stringify(summary));
