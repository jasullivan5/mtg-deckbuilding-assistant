const assert = require("node:assert/strict");
const fs = require("node:fs");

const [input, output, application, engine] = process.argv.slice(2);
assert.match(application, /^[a-f0-9]{40}$/);
assert.match(engine, /^[a-f0-9]{40}$/);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const lines = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, "")
    .replace(/\]\]><\/system-out>$/, ""));
const parse = tag => lines.filter(line => line.startsWith(tag + " ")).map(line => JSON.parse(line.slice(tag.length + 1)));
const witnesses = parse("MARGINAL_WITNESS");
assert.equal(witnesses.length, 1);
const witness = witnesses[0];
const lanes = parse("MARGINAL_LANE");
assert.equal(lanes.length, 36);
assert.equal(new Set(lanes.map(lane => JSON.stringify([lane.condition, lane.opening, lane.seed]))).size, 36);
const sum = (rows, f) => rows.reduce((total, row) => total + f(row), 0);
const count = (rows, p) => rows.filter(p).length;
const eventRows = lane => lane.result.milestones.flatMap(row => row.events.map(event => ({ at: row.at, event })));
const groups = new Map();
for (const lane of lanes) {
    const key = JSON.stringify([lane.condition, lane.opening]);
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(lane);
}
const summary = [...groups.entries()].map(([key, group]) => {
    assert.equal(group.length, 3);
    const [condition, opening] = JSON.parse(key);
    const observations = group.map(lane => {
        const effects = lane.result.effects;
        const events = eventRows(lane);
        const cast = events.find(({ event }) => event.type === "SpellCastEvent" && event.spellEntityId === witness.added);
        const postRemovalActivation = effect => lane.originalRemovedAt !== null && events.some(({ at, event }) =>
            at > lane.originalRemovedAt && event.type === "AbilityActivatedEvent" && event.abilityEntityId === effect.activation);
        return {
            seed: lane.seed, scionRetained: lane.scionAtEnd,
            sameCopyEntered: lane.additionalEnteredAt !== null,
            sameCopyPaidWithScion: cast?.event.spentManaSourceIds?.includes(witness.token) ?? false,
            originalLost: lane.originalRemovedAt !== null,
            disenchantCast: events.some(({ event }) => event.type === "SpellCastEvent" && event.cardName === "Disenchant"),
            recoveryByDifferentCopy: lane.outletsAtEnd.some(id => id !== witness.original && id !== witness.added),
            outletActivations: effects.length,
            outletDamage: sum(effects, effect => effect.opponentDamage),
            linkedDrain: sum(effects, effect => effect.opponentDrain),
            totalOpponentLifeLoss: sum(events, ({ event }) => event.type === "LifeChangedEvent" &&
                event.playerId === "e1" ? Math.max(0, event.oldLife - event.newLife) : 0),
            postRemovalActivations: count(effects, postRemovalActivation),
            postRemovalDamage: sum(effects.filter(postRemovalActivation), effect => effect.opponentDamage),
            postRemovalDrain: sum(effects.filter(postRemovalActivation), effect => effect.opponentDrain),
        };
    });
    return {
        condition, opening, paths: group.length,
        attempts: sum(group, lane => lane.nativeAttempts), accepted: sum(group, lane => lane.accepted),
        wallNs: sum(group, lane => lane.wallNs), enumerationNs: sum(group, lane => lane.enumerationNs),
        replayNs: sum(group, lane => lane.replayNs),
        outletWindows: sum(group, lane => lane.outletWindows),
        windowsAfterRemoval: sum(group, lane => lane.windowsAfterRemoval),
        paidWindowsAfterRemoval: sum(group, lane => lane.paidWindowsAfterRemoval),
        scionRetained: count(observations, row => row.scionRetained),
        sameCopyEntered: count(observations, row => row.sameCopyEntered),
        sameCopyPaidWithScion: count(observations, row => row.sameCopyPaidWithScion),
        removed: count(observations, row => row.originalLost),
        disenchantCast: count(observations, row => row.disenchantCast),
        recoveryByDifferentCopy: count(observations, row => row.recoveryByDifferentCopy),
        ...Object.fromEntries(["outletActivations", "outletDamage", "linkedDrain", "totalOpponentLifeLoss",
            "postRemovalActivations", "postRemovalDamage", "postRemovalDrain"].map(field => [field, sum(observations, row => row[field])])),
        observations,
    };
});
const witnessesCompact = { ...witness, paths: undefined };
const receipt = JSON.stringify({ application, engine, summary, witness: witnessesCompact }, null, 2).slice(0, -6) +
    ',\n    "paths": [\n' + witness.paths.map(path => "      " + JSON.stringify(path)).join(",\n") +
    '\n    ]\n  },\n  "lanes": [\n' + lanes.map(lane => "    " + JSON.stringify(lane)).join(",\n") + "\n  ]\n}\n";
assert.deepEqual(JSON.parse(receipt).witness.paths, witness.paths);
fs.writeFileSync(output, receipt);
for (const row of summary) console.log(JSON.stringify(row));
