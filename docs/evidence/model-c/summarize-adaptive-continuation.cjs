const assert = require("node:assert/strict");
const fs = require("node:fs");

const [input, output, application, engine] = process.argv.slice(2);
assert.match(application, /^[a-f0-9]{40}$/);
assert.match(engine, /^[a-f0-9]{40}$/);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const roots = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, "")
    .replace(/\]\]><\/system-out>$/, "")).filter(line => line.startsWith("ADAPT_ROOT "))
    .map(line => JSON.parse(line.slice("ADAPT_ROOT ".length)));
assert.equal(roots.length, 3);

const unique = values => [...new Set(values)].sort();
const sum = (rows, f) => rows.reduce((total, row) => total + f(row), 0);
const counts = items => {
    const result = {};
    for (const item of items) result[item] = (result[item] ?? 0) + 1;
    return result;
};

const summary = roots.map(({ candidate, dose, context, rounds }) => {
    assert.equal(unique(rounds.map(row => row.planned)).length, 1);
    const byMethod = rounds.map(row => {
        const signatures = unique(row.paths.flatMap(path => path.observations.map(event => event.chain)));
        const observations = row.paths.flatMap(path => path.observations);
        const warm = unique(observations.filter(event => event.at <= 6).map(event => event.chain));
        const addedAfterWarm = signatures.filter(key => !warm.includes(key));
        return {
            method: row.method, planned: row.planned, attempts: row.attempts, accepted: row.accepted,
            warmup: row.warmup, elapsedNs: row.elapsedNs, replayNs: row.replayNs, offerNs: row.offerNs,
            processNs: row.processNs, allocationNs: row.allocationNs, selections: row.selections,
            signatures, warm, addedAfterWarm,
            deepest: Math.max(0, ...observations.map(event => event.stage)),
            maxDepth: Math.max(...row.paths.map(path => path.actions.length)),
            losses: sum(row.paths, path => path.losses.length),
            stops: counts(row.paths.map(path => path.stop)),
            pendingStack: row.paths.filter(path => path.stack.length).length,
            linkedFrontier: counts(row.paths.map(path => path.frontier ?? "none")),
            perOpening: Object.fromEntries(unique(row.paths.map(path => path.opening)).map(opening => {
                const paths = row.paths.filter(path => path.opening === opening);
                return [opening, {
                    paths: paths.length,
                    attempts: sum(paths, path => path.actions.length),
                    observationsInPaths: counts(paths.flatMap(path => unique(path.observations.map(event => event.chain)))),
                }];
            })),
        };
    });
    const union = unique(byMethod.flatMap(row => row.signatures));
    return { candidate, dose, context,
        methods: byMethod.map(row => ({ ...row, missed: union.filter(key => !row.signatures.includes(key)) })) };
});

const compactRoot = ({ rounds, ...root }) =>
    "    " + JSON.stringify(root).slice(0, -1) + ', "rounds": [\n' +
    rounds.map(({ paths, ...round }) => "      " + JSON.stringify(round).slice(0, -1) +
        ', "paths": [\n' + paths.map(p => "        " + JSON.stringify(p)).join(",\n") + "\n      ]}").join(",\n") +
    "\n    ]}";
const receipt = JSON.stringify({ application, engine, summary }, null, 2).slice(0, -2) +
    ',\n  "roots": [\n' + roots.map(compactRoot).join(",\n") + "\n  ]\n}\n";
fs.writeFileSync(output, receipt);
for (const row of summary) console.log(JSON.stringify(row));
