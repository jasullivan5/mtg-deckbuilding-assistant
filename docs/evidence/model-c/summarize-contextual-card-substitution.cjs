const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const [input, output, application, engine] = process.argv.slice(2);
assert.match(application, /^[0-9a-f]{40}$/);
assert.match(engine, /^[0-9a-f]{40}$/);
const xml = fs.readFileSync(input, "utf8");
assert.match(xml, /<testsuite\b[^>]*failures="0"[^>]*errors="0"/);
const lines = xml.split(/\r?\n/).map(line => line.replace(/^\s*<system-out><!\[CDATA\[/, "")
    .replace(/\]\]><\/system-out>$/, ""));
const records = tag => lines.filter(line => line.startsWith(tag + " "))
    .map(line => JSON.parse(line.slice(tag.length + 1)));
const games = records("SUB_GAME");
const roots = records("SUB_ROOT");
const count = (rows, predicate) => rows.filter(predicate).length;
const sum = (rows, fn) => rows.reduce((total, row) => total + fn(row), 0);
const distinct = values => [...new Set(values)].sort();
const contexts = ["AVAILABLE", "OUTLET", "MANA", "COMPETING", "MAIN_CAST", "TIGHT_MAIN", "FUNDED_MAIN", "PRESSURE"];

assert.ok(games.length === 8 || games.length === 48);
assert.ok(games.length === 8 ? roots.length === 0 : roots.length > 0);
const summaries = [];
for (const candidate of ["Carrier Thrall", "Doomed Dissenter"]) {
    for (const dose of ["PASSIVE", "ONE"]) {
        const cell = games.filter(game => game.slot.candidate === candidate && game.dose === dose);
        assert.equal(cell.length, games.length / 4);
        assert.equal(distinct(cell.map(game => game.slot.seed)).length, cell.length);
        summaries.push({
            candidate, dose, starts: cell.length,
            contexts: Object.fromEntries(contexts.map(context => [context, {
                games: count(cell, game => game.opportunities[context] > 0),
                windows: sum(cell, game => game.opportunities[context] ?? 0),
                distinctTokensWithinGames: sum(cell, game => game.resourcesByContext[context]?.length ?? 0),
            }])),
            replacements: sum(cell, game => sum(game.slot.deaths, death => death.tokens.length)),
            replacementGames: count(cell, game => game.slot.deaths.some(death => death.tokens.length > 0)),
            pressure: {
                releases: count(cell, game => game.releasedAt !== null),
                casts: count(cell, game => game.pressureCastAt !== null),
                hits: count(cell, game => game.pressureDamage > 0),
                kills: count(cell, game => game.pressureKilled),
                preContactSacrifices: count(cell, game => game.targetSacrificedBeforeContact),
            },
            tokenOutletPayments: sum(cell, game => game.slot.tokenBombardmentPayments),
            tokenDeathDrains: sum(cell, game => game.slot.tokenDeathDrains),
            tokenCombatDamage: sum(cell, game => game.slot.tokenCombat),
            bodyCombatDamage: sum(cell, game => game.slot.bodyCombat),
            slotOutletDamage: sum(cell, game => game.slot.outletDamage),
            scionMana: sum(cell, game => game.slot.scionMana),
            scionPaidCasts: sum(cell, game => game.scionPaidCasts.length),
            scionPaidGames: count(cell, game => game.scionPaidCasts.length > 0),
            horizon: count(cell, game => game.slot.stop === "TURN_LIMIT"),
            losses: cell.filter(game => game.slot.losses.length).map(game => [game.slot.seed, game.slot.losses]),
            incomplete: cell.filter(game => !["TURN_LIMIT", "TERMINAL"].includes(game.slot.stop))
                .map(game => [game.slot.seed, game.slot.stop, game.slot.failure, game.slot.submissions]),
            deferredPayments: sum(cell, game => game.deferredPayments),
            submissions: sum(cell, game => game.slot.submissions),
            scanNs: sum(cell, game => game.scanNs),
            opportunityNs: sum(cell, game => game.opportunityNs),
            enumerationNs: sum(cell, game => game.enumerationNs),
            replayNs: sum(cell, game => game.replayNs),
        });
    }
}

const events = (row, kind) => row.events.filter(event => event.type === kind);
const matches = (row, kind, predicate) => events(row, kind).some(predicate);
const targetId = target => target?.entityId ?? target?.playerId;
const sacrifice = (row, id) => matches(row, "PermanentsSacrificedEvent", event => event.permanentIds.includes(id));
const outlet = row => events(row, "AbilityActivatedEvent").find(event => event.sourceName === "Goblin Bombardment");
const dies = event => event.fromZone === "Battlefield" && event.toZone === "Graveyard";
const resolved = (row, ability) => !!ability?.abilityEntityId &&
    events(row, "AbilityResolvedEvent").length === 1 &&
    matches(row, "AbilityResolvedEvent", event => event.abilityEntityId === ability.abilityEntityId &&
        event.sourceId === ability.sourceId) &&
    events(row, "ResolvedEvent").every(event => event.entityId === ability.abilityEntityId);
const drain = (row, [focal, opponent]) =>
    matches(row, "LifeChangedEvent", event => event.playerId === focal && event.reason === "LIFE_GAIN" &&
        event.newLife - event.oldLife === 1) &&
    matches(row, "LifeChangedEvent", event => event.playerId === opponent && event.reason === "LIFE_LOSS" &&
        event.oldLife - event.newLife === 1);

function observe(root, branch) {
    const { token, pressureSpell } = root;
    const first = branch.actions[0];
    const firstTarget = first?.costPayment?.sacrificedPermanents?.includes(token) ? targetId(first.targets?.[0]) : null;
    const sequences = [];
    const outcomes = [];
    const minted = branch.facts.find(row => sacrifice(row, token) &&
        matches(row, "ManaAddedEvent", event => event.sourceId === token && event.colorless === 1));
    if (minted) outcomes.push("token-mana");
    for (const row of branch.facts) {
        if (sacrifice(row, token)) {
            const payment = outlet(row);
            if (payment) {
                const target = targetId(branch.actions[row.at - 1].targets?.[0]);
                const resolution = branch.facts.find(later => later.at > row.at && resolved(later, payment));
                outcomes.push("token-outlet-payment");
                if (resolution && matches(resolution, "DamageDealtEvent", event =>
                    event.sourceId === payment.sourceId && event.targetId === target)) {
                    const killed = matches(resolution, "ZoneChangeEvent", event => event.entityId === target && dies(event));
                    sequences.push(`outlet:${payment.sourceId}->${target}:${killed ? "kill" : "damage"}`);
                    outcomes.push(target === root.players[1] ? "token-outlet-opponent" : "token-outlet-other");
                } else if (target === token && branch.facts.some(later => later.at > row.at &&
                    matches(later, "AbilityFizzledEvent", event => event.sourceId === payment.sourceId))) {
                    sequences.push(`outlet:${payment.sourceId}->${target}:self-fizzle`);
                    outcomes.push("token-outlet-self-fizzle");
                }
            }
        }
        if (matches(row, "ZoneChangeEvent", event => event.entityId === token && dies(event)) &&
            events(row, "ZoneChangeEvent").filter(dies).length === 1) {
            for (const trigger of events(row, "AbilityTriggeredEvent").filter(event => event.sourceName === "Zulaport Cutthroat")) {
                if (branch.facts.some(later => resolved(later, trigger) && drain(later, root.players))) {
                    if (trigger.controllerId !== root.players[0]) continue;
                    outcomes.push("token-death-drain");
                    const cause = row === minted ? "mana" : outlet(row) && sacrifice(row, token) ? "outlet" : "other";
                    sequences.push(`drain:${cause}:${trigger.sourceId}`);
                }
            }
        }
        if (minted && row.at > minted.at) {
            for (const cast of events(row, "SpellCastEvent").filter(event => event.spentManaSourceIds?.includes(token))) {
                outcomes.push("scion-paid-cast");
                const arrival = branch.facts.find(later => later.at >= row.at &&
                    matches(later, "ResolvedEvent", event => event.entityId === cast.spellEntityId) &&
                    matches(later, "ZoneChangeEvent", event => event.entityId === cast.spellEntityId && event.toZone === "Battlefield"));
                if (!arrival) continue;
                outcomes.push("scion-paid-arrival");
                sequences.push(`mana->${cast.cardName}:${cast.spellEntityId}`);
                const newOutlet = branch.facts.find(later => later.at > arrival.at && outlet(later)?.sourceId === cast.spellEntityId);
                if (newOutlet && branch.facts.some(later => resolved(later, outlet(newOutlet)) &&
                    matches(later, "DamageDealtEvent", event => event.sourceId === cast.spellEntityId &&
                        event.targetId === root.players[1]))) {
                    outcomes.push("new-outlet-damaged-opponent");
                    sequences.push(`mana->${cast.cardName}:${cast.spellEntityId}->opponent damage`);
                }
                const newDrain = branch.facts.some(later => later.at > arrival.at &&
                    events(later, "AbilityTriggeredEvent").some(trigger => trigger.sourceId === cast.spellEntityId &&
                        branch.facts.some(final => resolved(final, trigger) && drain(final, root.players))));
                if (newDrain) {
                    outcomes.push("new-cutthroat-drained");
                    sequences.push(`mana->${cast.cardName}:${cast.spellEntityId}->drain`);
                }
            }
        }
        if (pressureSpell && matches(row, "DamageDealtEvent", event => event.sourceId === pressureSpell && event.targetId === token)) {
            const result = matches(row, "ZoneChangeEvent", event => event.entityId === token && dies(event)) ? "killed" : "survived";
            if (root.context === "PRESSURE") sequences.push(`pressure:${result}`);
            outcomes.push(`pressure-${result}`);
        }
        if (root.context === "PRESSURE" && matches(row, "SpellFizzledEvent", event => event.spellEntityId === pressureSpell)) {
            if (minted && minted.at < row.at) sequences.push("mana->pressure-fizzle");
            outcomes.push("pressure-fizzle");
        }
        if (matches(row, "DamageDealtEvent", event => event.sourceId === token && event.isCombatDamage &&
            event.targetId === root.players[1])) outcomes.push("token-combat");
        if (matches(row, "PlayerLostEvent", event => event.playerId === root.players[1])) outcomes.push("opponent-loss");
    }
    if (branch.retainedAtEnd) outcomes.push("token-present-at-end");
    return { firstTarget, outcomes, sequences };
}

const comparison = roots.map(root => {
    assert.equal(root.local.attempts, root.completions.attempts);
    assert.equal(root.local.attempts, root.ordinary.attempts);
    const methods = {};
    for (const name of ["local", "completions", "ordinary"]) {
        const method = root[name];
        const observations = method.paths.map(branch => observe(root, branch));
        methods[name] = {
            attempts: method.attempts, initialAttempts: method.initialAttempts, offerWindows: method.offerWindows,
            enumerationNs: method.enumerationNs, nanos: method.nanos,
            paths: method.paths.length,
            targetCompletions: distinct(observations.filter(row => row.firstTarget).map(row => row.firstTarget)),
            firstChoices: distinct(method.paths.map(branch => JSON.stringify(branch.actions[0]))),
            outcomes: distinct(observations.flatMap(row => row.outcomes)),
            sequences: distinct(observations.flatMap(row => row.sequences)),
        };
    }
    const paymentPairs = root.local.paths.filter(branch => branch.arm === "mana-cast").flatMap(mana => {
        const cast = mana.actions[1];
        const id = cast.cardId;
        const direct = root.local.paths.find(branch => branch.arm === "direct-cast" &&
            JSON.stringify(branch.actions[0]) === JSON.stringify(cast));
        const immediate = branch => branch.facts.filter(row => row.at <= branch.immediate);
        const used = immediate(mana).flatMap(row => events(row, "SpellCastEvent")).find(event =>
            event.spellEntityId === id && event.spentManaSourceIds?.includes(root.token));
        const arrived = branch => immediate(branch).some(row =>
            matches(row, "ResolvedEvent", event => event.entityId === id) &&
            matches(row, "ZoneChangeEvent", event => event.entityId === id && event.toZone === "Battlefield"));
        if (!direct || !used || !arrived(mana)) return [];
        return [{
            spell: used.cardName, id,
            payment: arrived(direct) ? "SUBSTITUTION" :
                direct.failure?.includes("Not enough mana to auto-pay") ? "ENABLED" : "UNRESOLVED",
            directFailure: direct.failure,
            savedLandIds: mana.untappedLandsAtImmediate.filter(land => !direct.untappedLandsAtImmediate.includes(land)),
        }];
    });
    return { candidate: root.candidate, dose: root.dose, seed: root.seed, context: root.context, paymentPairs, methods };
});

function formatRoot({ local, completions, ordinary, ...root }) {
    const methods = Object.entries({ local, completions, ordinary }).map(([name, { paths, ...metrics }]) =>
        '      "' + name + '": ' + JSON.stringify(metrics).slice(0, -1) + ', "paths": [\n' +
        paths.map(branch => "        " + JSON.stringify(branch)).join(",\n") + "\n      ]}");
    return "    " + JSON.stringify(root).slice(0, -1) + ",\n" + methods.join(",\n") + "\n    }";
}
const receipt = JSON.stringify({ application, engine, summaries, comparison }, null, 2).slice(0, -2) +
    ',\n  "games": [\n' + games.map(game => "    " + JSON.stringify(game)).join(",\n") +
    '\n  ],\n  "roots": [\n' + roots.map(formatRoot).join(",\n") + '\n  ]\n}\n';
fs.mkdirSync(path.dirname(output), { recursive: true });
fs.writeFileSync(output, receipt);
for (const summary of summaries) console.log(JSON.stringify(summary));
for (const row of comparison) {
    console.log(JSON.stringify({ ...row, methods: Object.fromEntries(Object.entries(row.methods).map(([name, method]) =>
        [name, { ...method, firstChoices: method.firstChoices.length }])) }));
}
