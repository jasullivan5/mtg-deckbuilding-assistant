const assert = require("node:assert/strict");
const fs = require("node:fs");

const [input, output] = process.argv.slice(2);
const raw = fs.readFileSync(input, "utf8");
const tagged = raw.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, ""))
    .find(line => line.startsWith("COVERAGE_REPORT "));
const report = JSON.parse(tagged ? tagged.slice("COVERAGE_REPORT ".length).replace(/\]\]><\/system-out>$/, "") : raw);
const prefix = key => key.split("/")[0];
const set = paths => new Set(paths.flatMap(path => path.coverage));
const delta = (left, right) => [...left].filter(key => !right.has(key)).sort();
function tally(rows, key) {
    const result = {};
    for (const row of rows) {
        const k = key(row);
        result[k] = (result[k] ?? 0) + 1;
    }
    return result;
}
const libraries = report.request.decks.map(deck => deck.library);
const changedSlots = libraries[0].map((_, i) => i).filter(i => libraries.some(library => library[i] !== libraries[0][i]));
const slots = new Map(report.request.decks.map(deck => [deck.id, changedSlots.length === 1 ? deck.library[changedSlots[0]] : null]));
const cells = report.cells.map(cell => {
    const { broad, branches, reference, ...cost } = cell.coverage;
    const naturallyObserved = set(broad);
    const reached = set(broad.concat(branches));
    const sampled = set(reference);
    const uniqueIntegrated = delta(reached, sampled);
    const uniqueReference = delta(sampled, reached);
    const extraFromBranches = delta(reached, naturallyObserved);
    const slot = slots.get(cell.deck);
    function directlyInvolvesSlot(key) {
        if (slot == null) return false;
        const [, ...parts] = key.split("/");
        const names = parts.at(-1).split("|");
        switch (prefix(key)) {
            case "PAYMENT": return names.slice(0, 2).includes(slot);
            case "RESPONSE": return names.slice(0, 3).includes(slot);
            default: return names.includes(slot);
        }
    }
    const countBySlot = paths => ({
        establishedPaths: paths.filter(path => path.coverage.includes("ESTABLISHED/" + slot)).length,
        slotKeys: [...set(paths)].filter(directlyInvolvesSlot).sort(),
    });
    assert.equal(cost.referenceAttempts, cost.broadAttempts + cost.diagnosticAttempts + cost.branchAttempts);
    const summary = {
        deck: cell.deck, condition: cell.condition, broadStops: cell.stops,
        independentBroad: broad.length, independentReference: reference.length,
        pathsWithBranches: new Set(branches.map(path => path.engineSeed)).size,
        branchStops: tally(branches, path => path.stop), referenceStops: tally(reference, path => path.stop),
        branchFamilies: tally(branches, path => path.family), branchPaths: branches.length,
        broadCoverage: tally(naturallyObserved, prefix), integratedCoverage: tally(reached, prefix),
        ordinaryCoverage: tally(sampled, prefix), integratedOnly: tally(uniqueIntegrated, prefix),
        ordinaryOnly: tally(uniqueReference, prefix), newFromBranches: tally(extraFromBranches, prefix),
        slot, slotBroad: countBySlot(broad), slotBranches: countBySlot(branches), slotReference: countBySlot(reference),
        ...cost,
    };
    const outcomeWitnesses = new Set();
    const retainedRoots = new Set();
    const rootId = path => JSON.stringify([path.engineSeed, path.prefixDigest, path.family]);
    for (const path of branches) {
        if (path.coverage.includes("ESTABLISHED/" + slot)) retainedRoots.add(rootId(path));
        for (const key of path.coverage) {
            if (!outcomeWitnesses.has(key) && (key.startsWith("LINKED/") || key.startsWith("TOKEN_REUSED/")) &&
                !naturallyObserved.has(key)) {
                outcomeWitnesses.add(key);
                retainedRoots.add(rootId(path));
            }
        }
    }
    const reviewedBranches = branches.map(path => {
        if (retainedRoots.has(rootId(path))) return path;
        const { actions, sharedActions, payments, ...endpoint } = path;
        return { ...endpoint, actionCount: actions.length, sharedActionCount: sharedActions.length, paymentCount: payments.length };
    });
    return { summary, uniqueIntegrated, uniqueReference, extraFromBranches, broad, branches: reviewedBranches, reference };
});
const { applicationRevision, engineRevision, engineImplementationSha256, request, policy } = report;
const summaries = cells.map(cell => cell.summary);
const header = JSON.stringify({ applicationRevision, engineRevision, engineImplementationSha256, request, policy, summaries }, null, 2);
const body = cells.map(({ summary, broad, branches, reference, ...differences }) => {
    const heading = JSON.stringify({ deck: summary.deck, condition: summary.condition, ...differences }, null, 2).slice(0, -2);
    const rows = (key, value) => ',\n  "' + key + '": [\n' + value.map(row => "    " + JSON.stringify(row)).join(",\n") + "\n  ]";
    return heading + rows("broad", broad) + rows("branches", branches) + rows("reference", reference) + "\n}";
});
const receipt = header.slice(0, -2) + ',\n  "cells": [\n' + body.join(",\n") + "\n  ]\n}\n";
assert.equal(JSON.parse(receipt).cells.length, cells.length);
fs.writeFileSync(output, receipt);
