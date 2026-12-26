const assert = require("node:assert/strict");
const fs = require("node:fs");

const [input, output, application, engine] = process.argv.slice(2);
assert.match(application, /^[a-f0-9]{40}$/);
assert.match(engine, /^[a-f0-9]{40}$/);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const lines = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, "").replace(/\]\]><\/system-out>$/, ""));
const tagged = key => lines.filter(line => line.startsWith(key + " ")).map(line => JSON.parse(line.slice(key.length + 1)));
const games = tagged("ESTABLISH_GAME");
const roots = tagged("ESTABLISH_ROOT");
const [studyNs] = tagged("ESTABLISH_TIME");
assert.equal(games.length, 96);
assert.equal(roots.filter(root => root.kind === "historical").length, 6);

function tally(rows, label) {
    const result = {};
    for (const row of rows) {
        const key = label(row);
        result[key] = (result[key] ?? 0) + 1;
    }
    return result;
}
function sum(rows, f) {
    return rows.reduce((total, row) => total + f(row), 0);
}
const cellKeys = [...new Set(games.map(game => JSON.stringify([game.deck, game.condition])))];
const summary = cellKeys.map(key => {
    const [deck, condition] = JSON.parse(key);
    const group = games.filter(game => game.deck === deck && game.condition === condition);
    const flags = [...new Set(group.flatMap(game => Object.keys(game.counts)))].sort();
    return {
        deck, condition, games: group.length, attempts: sum(group, game => game.attempts),
        stops: tally(group, game => game.stop), probes: sum(group, game => game.probes),
        diagnosticNs: sum(group, game => game.diagnosticNs),
        counts: Object.fromEntries(flags.map(flag => [flag, {
            games: group.filter(game => game.counts[flag] > 0).length,
            occurrences: sum(group, game => game.counts[flag] ?? 0),
        }])),
    };
});
const rootSummary = roots.map(({ systematic, ordinary, ...root }) => {
    function arm(paths) {
        const episodes = paths.flatMap(path => path.supportingEpisodes);
        const slotEpisodes = episodes.filter(ep => ep.source.entityId === root.slot || ep.payer.entityId === root.slot ||
            (ep.triggers ?? []).some(t => t.source === root.slot));
        const outcomes = slotEpisodes.flatMap(ep => ep.objectiveEvents ?? []);
        return {
            paths: paths.length, stops: tally(paths, path => path.stop),
            submitted: sum(paths, path => path.attempts),
            pathsWithEntry: paths.filter(path => path.events.SLOT_ENTERED > 0).length,
            pathsWithSlotInPlayAtEnd: paths.filter(path => path.slotAtEnd === "Battlefield").length,
            slotInvolvedPayments: slotEpisodes.length,
            slotInvolvedWithContribution: slotEpisodes.filter(ep => ep.objectiveEvents?.length).length,
            objectiveEvents: tally(outcomes, event => event.objective),
            slotObjectiveEvidence: tally(paths.flatMap(path => path.slotObjectives), event => event.evidence),
            slotTriggerEvents: sum(slotEpisodes, ep => {
                const ids = new Set((ep.triggers ?? []).filter(t => t.source === root.slot).map(t => t.id));
                return (ep.objectiveEvents ?? []).filter(event => ids.has(event.resolution)).length;
            }),
        };
    }
    const directed = arm(systematic);
    const sampled = arm(ordinary);
    assert.equal(directed.submitted, root.systematicAttempts);
    assert.equal(sampled.submitted, root.ordinaryAttempts);
    return { ...root, systematic: directed, ordinary: sampled };
});
const header = JSON.stringify({ application, engine, studyNs, summary, rootSummary }, null, 2);
const receipt = header.slice(0, -2) + ',\n  "games": [\n' + games.map(row => "    " + JSON.stringify(row)).join(",\n") +
    '\n  ],\n  "roots": [\n' + roots.map(row => "    " + JSON.stringify(row)).join(",\n") + "\n  ]\n}\n";
assert.equal(JSON.parse(receipt).roots.length, roots.length);
fs.writeFileSync(output, receipt);
