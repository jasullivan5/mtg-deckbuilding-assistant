const fs = require("node:fs");
const path = require("node:path");
const assert = require("node:assert/strict");
const read = file => JSON.parse(fs.readFileSync(file, "utf8"));
const evidence = file => read(path.join(__dirname, file));
// Keep native signed 64-bit branch seeds exact in the compact JavaScript receipt.
const nativeReport = file => JSON.parse(fs.readFileSync(file, "utf8"),
    (key, value, context) => key === "suffixSeed" && typeof value === "number" ? context.source : value);
const plan = evidence("commander-transfer-plan.json");
const judith = evidence(plan.judithPopulation);
const k = evidence(plan.krenkoPopulation);
const kr = evidence(k.population);
const anchor = kr.decks.find(deck => deck.id === k.anchor);
const common = { comparative: true, nativeManaPayment: true, countedSelfZonePayment: true };
const requests = Object.fromEntries(plan.judithSeeds.map(seed => ["judith-" + seed, {
    ...judith, ...common, decks: judith.decks.filter(deck => plan.judithDecks.includes(deck.id)),
    engineSeed: seed, policySeed: seed + plan.judithPolicyOffset, samples: plan.judithSamples,
    coverage: { rootsPerCell: 8, branchSubmissions: 1152, focusCards: plan.judithFocus },
}]));
requests["krenko-" + plan.krenkoSeed] = {
    ...common, decks: k.constructions.map(({ id, cards }) => ({
        id, commander: anchor.commander, library: anchor.library.map(card => cards[card] ?? card),
    })), objectives: kr.objectives, conditions: kr.conditions,
    engineSeed: plan.krenkoSeed, policySeed: plan.krenkoSeed + k.policyOffset,
    samples: k.samples, turns: k.turns, actions: k.actions, secondsPerCell: k.secondsPerCell, replaysPerCell: k.replaysPerCell,
    coverage: { ...k.coverage, focusPackages: Object.fromEntries(k.constructions.map(row => [row.id, Object.values(row.cards)])) },
};

function prepare(directory) {
    fs.mkdirSync(directory, { recursive: true });
    for (const [name, request] of Object.entries(requests))
        fs.writeFileSync(path.join(directory, name + ".request.json"), JSON.stringify(request, null, 2) + "\n");
}

function summarize(directory) {
    const historical = evidence("krenko-construction-receipt.json").evidence.find(batch => batch.engineSeed === plan.krenkoSeed);
    const runs = Object.entries(requests).map(([name, request]) => {
        const report = nativeReport(path.join(directory, name + ".result.json"));
        assert.deepEqual(report.request.decks, request.decks);
        assert.ok(report.request.comparative && report.request.nativeManaPayment && report.request.countedSelfZonePayment);
        assert.equal(report.comparison.cells.length, report.cells.length);
        const observations = report.cells.map((cell, index) => {
            const c = cell.coverage;
            const summary = report.comparison.cells[index];
            assert.equal(summary.started + cell.notStarted, cell.requested);
            assert.equal(summary.opponentLosses, cell.games.filter(game => "opponent" in game.lossReasons).length);
            if (!c.broad.some(row => row.stop === "TIME_LIMIT")) assert.equal(c.matchedBroadReproduced, summary.started);
            for (const row of c.branches.filter(row => row.matchedWindow != null)) {
                const siblings = c.branches.filter(other => other.engineSeed === row.engineSeed &&
                    other.prefix === row.prefix && other.prefixDigest === row.prefixDigest && other.family === row.family &&
                    other.suffixSeed === row.suffixSeed && other.matchedWindow?.observedSiblings === row.matchedWindow.observedSiblings);
                const w = row.matchedWindow;
                assert.equal(row.prefix, w.fromExclusive);
                assert.ok(w.throughInclusive - row.prefix <= row.attempts);
                if (siblings.length === w.observedSiblings)
                    assert.equal(w.throughInclusive - row.prefix, Math.min(...siblings.map(lane => lane.attempts)));
                assert.ok(w.resources.manaSpent <= row.manaSpent && w.resources.sacrifices <= row.sacrifices);
                assert.ok(w.sacrificeOutcomes.every(event => event.at > row.prefix && event.at <= w.throughInclusive));
            }
            if (name.startsWith("krenko")) {
                const prior = historical.cells.find(row => row.deck === cell.deck && row.condition === cell.condition.pressure);
                assert.deepEqual(c.broad.map(row => row.digest), prior.ordinary.map(row => row.digest));
            }
            const branches = c.branches.map(row => ({ seed: row.engineSeed, at: row.prefix, turn: row.prefixTurn,
                digest: row.prefixDigest, suffix: row.suffixSeed, attempts: row.attempts, terminalDigest: row.digest, family: row.family,
                opening: row.opening, action: row.actions[0], stop: row.stop, failure: row.failure,
                endpointResources: { manaSpent: row.manaSpent, sacrifices: row.sacrifices }, matchedWindow: row.matchedWindow,
                payments: row.payments.map(({ sourceName, payerName, source, payer, selectedAt, activation, activationOutcome,
                    resourceUses, graveyardVisit, triggers, objectiveEvents }) => ({ sourceName, payerName, source, payer, selectedAt,
                    activation, activationOutcome, resourceUses, graveyardVisit, triggers, objectiveEvents })),
            }));
            return { cell: index, deck: cell.deck, condition: cell.condition,
                ordinary: cell.games.map((game, i) => ({ seed: game.engineSeed, policy: game.policySeed, digest: c.broad[i].digest,
                    stop: game.stop, failure: game.failure, attempts: game.attempts, lossReasons: game.lossReasons,
                    manaSpent: game.manaSpent, sacrifices: game.controlledSacrifices, sacrificeMana: game.sacrificeMana,
                    combat: game.combat,
                    capabilities: game.capabilities, objectives: Object.fromEntries(Object.entries(game.objectives).map(([key, data]) =>
                        [key, Object.fromEntries(Object.entries(data).filter(([field]) => field !== "examples"))])),
                    verifiedOpening: game.sacrificeConversion?.instances.some(row => row.verifiedAtOpening),
                    selectedPayments: game.sacrificeConversion?.instances.filter(row => row.selectedAt != null).length,
                    witnesses: game.sacrificeConversion?.instances.filter(row => row.objectiveEvents.length).slice(0, 2),
                    replayVerified: game.replay?.replayed,
                })), branches };
        });
        return { name, applicationRevision: report.applicationRevision, engineRevision: report.engineRevision,
            engineImplementationSha256: report.engineImplementationSha256, policy: report.policy,
            comparison: report.comparison, observations };
    });
    const krenko = runs.find(run => run.name.startsWith("krenko"));
    const checked = krenko.observations.flatMap(cell => cell.branches).filter(row =>
        row.seed === 792014 && row.at === 725 && row.family === "AFTER_PRODUCER_ENTRY");
    const byOpening = new Map(checked.map(row => [row.opening, row.matchedWindow.resources.manaSpent]));
    assert.equal(byOpening.get("Krenko, Mob Boss"), 0);
    assert.equal(byOpening.get("Hordeling Outburst"), 3);
    assert.equal(byOpening.get("pass"), 0);
    const longerAttack = krenko.observations[0].branches.find(row => row.seed === 792009 && row.at === 664 &&
        row.family === "FOCAL_ATTACK" && row.opening === "Urabrask the Hidden");
    assert.equal(longerAttack.matchedWindow.throughInclusive, 700);
    assert.equal(longerAttack.endpointResources.manaSpent, 2);
    assert.equal(longerAttack.endpointResources.sacrifices, 3);
    assert.equal(longerAttack.matchedWindow.resources.manaSpent, 0);
    assert.equal(longerAttack.matchedWindow.resources.sacrifices, 1);
    const deferred = runs[0].observations[0].branches.filter(row => row.seed === 826011 && row.at === 430 &&
        row.family === "DEFERRED_DECISION");
    assert.equal(deferred.length, 2);
    assert.deepEqual(deferred.map(row => row.matchedWindow.resources.sacrifices), [0, 0]);
    assert.ok(deferred.every(row => row.payments.some(p => p.sourceName === "Phyrexian Ghoul" && p.selectedAt === row.at)));
    const lossByTarget = new Map(deferred.map(row => [row.action.response.selectedTargets["0"][0],
        row.matchedWindow.objectives.OPPONENT_EXPLICIT_LIFE_LOSS.observed]));
    assert.equal(lossByTarget.get("e0"), 0);
    assert.equal(lossByTarget.get("e1"), 1);
    const judith = nativeReport(path.join(directory, "judith-827000.result.json"));
    const bloodwitch = judith.cells.find(cell => cell.deck === "judith-vengeful-bloodwitch" && cell.condition.pressure === "COMBAT_REFERENCE");
    const castLane = bloodwitch.coverage.branches.find(lane => lane.engineSeed === 827005 && lane.prefix === 195 &&
        lane.opening === "Vengeful Bloodwitch");
    const castAt = 237;
    const castPayment = castLane.actions[castAt - castLane.prefix - 1];
    const lifeLoss = castLane.matchedWindow.objectives.OPPONENT_EXPLICIT_LIFE_LOSS.examples.find(r =>
        r.source === "Vengeful Bloodwitch" && r.submission === 240);
    assert.equal(castPayment.type, "CastSpell");
    assert.deepEqual(castPayment.additionalCostPayment.sacrificedPermanents, [lifeLoss.sourceId]);
    assert.equal(castLane.matchedWindow.sacrificeOutcomes.length, 0);
    const activation = bloodwitch.games.find(game => game.engineSeed === 827010).sacrificeConversion.instances.find(row =>
        row.selectedAt === 420 && row.sourceName === "Goblin Bombardment" && row.payerName === "Vengeful Bloodwitch");
    assert.equal(activation.objectiveEvents[0].at, 422);
    return { plan, runs, bloodwitchEvidence: { unboundCast: { seed: 827005, castAt, castPayment, lifeLoss },
        linkedActivation: { seed: 827010, payment: activation } } };
}

const [mode, directory, output] = process.argv.slice(2);
if (mode === "prepare") prepare(directory);
else if (mode === "summarize") fs.writeFileSync(output, JSON.stringify(summarize(directory)) + "\n");
else throw new Error("Use prepare <directory> or summarize <directory> <receipt>.");
