const fs = require("node:fs");
const path = require("node:path");

const root = process.argv[2] ?? "generated/model-c-commander";
const sum = (rows, read) => rows.reduce((total, row) => total + read(row), 0);
const largest = (counts) => Math.max(0, ...Object.keys(counts).map(Number));
const isKrenkoResolution = (event) =>
  event.type === "AbilityResolvedEvent" && event.sourceName === "Krenko, Mob Boss";
const isTokenEntry = (event) =>
  event.type === "ZoneChangeEvent" && event.toZone === "Battlefield" && event.entityName === "Goblin Token";

function summarize(file) {
  const raw = fs.readFileSync(file);
  const run = JSON.parse(raw);
  const { traces, trajectories } = run;
  const entry = trajectories.map((trajectory) => trajectory.entryEvidence ?? []);
  const produced = entry.map((rows) => rows.flatMap(({ events }) =>
    events.some(isKrenkoResolution) ? events.filter(isTokenEntry) : []));
  const examples = [];
  for (const trace of traces) {
    for (const [offset, step] of trace.steps.entries()) {
      const activation = step.events.find(isKrenkoResolution);
      const tokens = step.events.filter(isTokenEntry);
      if (!activation || !tokens.length) continue;
      const triggers = step.events.filter((event) => event.type === "AbilityTriggeredEvent" && event.sourceName === "Impact Tremors");
      const stack = triggers.map((trigger) => trigger.abilityEntityId);
      const resolved = trace.steps.slice(offset + 1).flatMap(({ events }) => events).filter((event) =>
        event.type === "AbilityResolvedEvent" && stack.includes(event.abilityEntityId));
      examples.push({ engineSeed: trace.engineSeed, policySeed: trace.policySeed, submission: offset + 1,
        turn: step.turn, source: activation.sourceId, ability: activation.abilityEntityId,
        tokens: tokens.map((token) => token.entityId), tremorsStack: stack,
        resolvedTremorsStack: resolved.map((event) => event.abilityEntityId) });
    }
  }
  const blockers = traces.filter((trace) => ["UNSUPPORTED_DECISION", "UNSUPPORTED_OFFER", "REJECTED"].includes(trace.stop))
    .map((trace) => {
      const last = trace.steps.at(-1);
      const request = trace.steps.at(-2)?.events.findLast((event) => event.type === "DecisionRequestedEvent");
      return { engineSeed: trace.engineSeed, policySeed: trace.policySeed, stop: trace.stop, turn: last.turn,
        step: last.step, candidate: last.candidate, submission: last.submission, prompt: request?.decisionType,
        stateSha256: trace.finalStateSha256 };
    });
  const label = path.basename(file, ".json").replace(/^run-/, "");
  const targetWitness = label.startsWith("sledder-target-") ? traces[0].steps.find((step) =>
    step.submission?.abilityId === "Goblin Sledder:1") : undefined;
  return {
    label, application: run.application, engine: run.engine,
    runtime: run.runtime, policy: run.policy, seats: run.request.decks.length,
    engineSeed: run.request.engineSeed, policySeed: run.request.policySeed, requested: run.request.samples,
    samples: run.samplesStarted, limits: { turns: run.request.turns, actions: run.request.actions, seconds: run.request.seconds },
    wallNs: run.wallNs, replayNs: run.traceReplayNs, enumerationNs: run.enumerationNs, decisionNs: run.decisionNs,
    processingNs: run.processNs, heapPeakBytes: run.heapPeakBytes, heapMaxBytes: run.heapMaxBytes, bytes: raw.length,
    submitted: run.submitted, accepted: run.accepted, passOnly: run.passOnlyWindows,
    choiceWindows: sum(Object.values(run.offerCounts), (count) => count), maxOffers: largest(run.offerCounts),
    maxAffordableOffers: largest(run.affordableOfferCounts), maxCompletionLog10: run.largestCompletionCandidateLog10,
    minReachedTurn: Math.min(...trajectories.map((trajectory) => trajectory.turn)),
    averageReachedTurn: sum(trajectories, (trajectory) => trajectory.turn) / trajectories.length,
    maxBattlefield: Math.max(0, ...Object.keys(run.battlefieldSizePairs).map((pair) => sum(pair.split("/"), Number))),
    stops: run.stops, winners: run.terminalWinners, decisionKinds: run.decisionKinds, failures: run.failureReasons,
    actionKinds: run.actionKinds, distinctEventKinds: Object.keys(run.events).length,
    commander: run.commanderEvidence, preference: run.preferenceEvidence, branching: run.branching,
    affordableKrenkoPaths: trajectories.filter((trajectory) => trajectory.producerOffers?.castWindows > 0).length,
    activationOfferedPaths: trajectories.filter((trajectory) => trajectory.producerOffers?.activationWindows > 0).length,
    producingPaths: produced.filter((tokens) => tokens.length > 0).length,
    tokens: sum(produced, (tokens) => tokens.length),
    tremorsDamagePaths: entry.filter((rows) => rows.some((row) => row.events.some((event) =>
      event.type === "DamageDealtEvent" && event.sourceName === "Impact Tremors"))).length,
    examples: examples.slice(0, 3), blockers,
    targetWitness: targetWitness && { turn: targetWitness.turn, step: targetWitness.step,
      action: targetWitness.submission, outcome: targetWitness.outcome },
    nativeReplays: traces.map((trace) => ({ engineSeed: trace.engineSeed, policySeed: trace.policySeed,
      checkpointSubmissions: trace.checkpointSubmissions, branch: trace.branch, stop: trace.stop,
      digest: trace.finalStateSha256, replayed: trace.replayed }))
  };
}

const phases = ["pilot", "matrix", "witness", "corrected"].filter((phase) => fs.existsSync(path.join(root, phase)));
if (!phases.length) throw new Error("No Commander study phases found in " + root);
const results = Object.fromEntries(phases.map((phase) => {
  const dir = path.join(root, phase);
  const rows = fs.readdirSync(dir).filter((name) => name.startsWith("run-") && name !== "run-warmup.json").sort();
  return [phase, rows.map((file) => summarize(path.join(dir, file)))];
}));
const sections = Object.entries(results).map(([phase, rows]) =>
  "  " + JSON.stringify(phase) + ": [\n" + rows.map((row) => "    " + JSON.stringify(row)).join(",\n") + "\n  ]");
process.stdout.write("{\n" + sections.join(",\n") + "\n}\n");
