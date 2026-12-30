const assert = require("node:assert/strict");
const fs = require("node:fs");
const counters = require("./commander-counters-plan.json");
const judith = require("./judith-opportunity-receipt.json").request;

const common = {
    samples: 3, turns: 30, actions: 1000, secondsPerCell: 60, replaysPerCell: 1, comparative: true,
    nativeActionCompletion: true, nativeManaPayment: true, countedSelfZonePayment: true,
    coverage: { rootsPerCell: 3, branchSubmissions: 384, opportunityDiscovery: true },
};
const requests = {
    rishkar: {
        ...common, decks: [{
            id: "amplification", commander: counters.commander,
            library: [...Array(counters.forests).fill("Forest"), ...counters.shared, ...counters.packages.amplification],
        }], objectives: ["PLUS_ONE_COUNTER_PLACEMENT"], conditions: counters.conditions.slice(0, 1),
        engineSeed: 840005, policySeed: 850005,
    },
    judith: {
        ...common, decks: judith.decks, objectives: judith.objectives, conditions: judith.conditions.slice(1),
        engineSeed: 475000, policySeed: 485000, turns: 32, actions: 1350,
    },
};

const [mode] = process.argv.slice(2);
if (!requests[mode]) throw new Error("Use rishkar or judith.");
process.stdout.write(JSON.stringify(requests[mode], null, 2) + "\n");
