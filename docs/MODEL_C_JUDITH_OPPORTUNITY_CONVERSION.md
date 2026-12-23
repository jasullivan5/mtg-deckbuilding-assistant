# From sacrifice opportunity to realized contribution in Judith Commander

## Design

Use the unmodified 99-card Judith library and commander from the [Commander resistance fixture](evidence/model-c/commander-resistance-request.json). Match the engine seed and ordinary policy seed across the existing passive combat reference and turn-four blocker deployment. The pressure shell deploys Horned Turtle and Goblin Piker and makes native blocks. It does not pilot an opposing deck. This work is stacked on [PR #135](https://github.com/jasullivan5/mtg-deckbuilding-assistant/pull/135), which was open when the experiment began. [Judith capability study](MODEL_C_JUDITH_COMPLEMENTARY_CAPABILITIES.md) · [Headless evaluation](COMMANDER_EVALUATION.md)

Opt in through `sacrificeConversion` in a headless Commander request. The observer uses the native offer and transaction callbacks, the existing scoped objective attribution and Model A's death producer/responder join. Keep the ordinary sampler and its RNG stream. The experimental local comparison has separate seeded forks.

### Units and boundaries

Observe focal priority windows. Separate recognized standing-outlet absence, creature absence, both present without a supported quote, and the presence of a quoted payment. These are scoped observations. A missing quote can reflect timing, resources, targeting, an incompatible payer, or a completion outside the analysis. Model A's bounded declaration and join retain UNKNOWN where source identities, restrictions, or response bindings are unproven.

The unit is one episode for the same native activation, physical source and physical payer visits, with a stable set of modeled response bindings. A supported quote must carry a fixed single-creature payment and a supported target completion. At the first window, submit one representative completion against the immutable snapshot to verify that the engine accepts it and consumes the exact payer. This probe is separate from the sampled history. A failed probe leaves other completions unresolved. A continuing episode counts repeated observed windows up to the selected activation, lost quote, lost object, changed responder set or cut. A returning pair after a gap starts a new episode. Opposing priority and unsupported decision boundaries do not independently create episodes. Concrete target choices are recorded at submission and explored at the selected roots. The episode key tracks the presence of a supported target completion. It does not enumerate every target permutation as a separate opportunity.

For each sampled selection, retain the exact sacrificed battlefield visit and accepted activation. Follow the native stack object, fizzle, counter or unresolved boundary. Attribute a death response through its native trigger identity in a transaction with one battlefield departure to the graveyard. The tracked outcomes are opponent noncombat damage, explicit opponent life loss and creature tokens. Preserve the evaluator's evidence grades. A token produced by a linked resolution can be followed to a later native sacrifice payment. The remaining effect of that second payment is outside this chain. A resolved activation without these measured objectives can still have relevant effects, including scry, card draw or a combat statistic change.

The narrow quote scope excludes mana outlets, spell costs, self-sacrifice without a supported chooser, unsupported target/completion shapes and broader play sequences. Native activity outside that scope still appears in the assembled evaluation. A structural response match is prospective compatibility. It does not imply a native trigger will be emitted or credited. Completed, truncated and unsupported histories remain distinguishable.

### Local comparison

Select the first naturally reached empty-stack checkpoint per condition and kind with either an episode verified at opening and a modeled compatible responder or one verified at opening with varied targets. Make no selection based on subsequent outcomes. From each root, test up to three legal target choices for the same payer, a different quoted payer or outlet where present, and pass. Isolate native priority and resolution up to 12 submissions per path. When resolution exposes a supported prompt, use one completion from the existing decision sampler with the same initial seed on each systematic path. Give ordinary sampled continuations the same attempted native submission budget across restarts of the identical checkpoint, with a 12-submission maximum per suffix. Diagnostic quote probes and replay are tallied separately. The local receipts follow the physical outlet and payer pairs present at the root. Newly available pairs later in a suffix are outside this measurement. Fixed allocation isolates the near-term questions.

## Findings

### Ordinary policy

| Main sample | Passive | Combat resistance |
| --- | ---: | ---: |
| Independently initialized trajectories with a native-verified episode | 4 / 8 | 4 / 8 |
| Focal priority windows with no recognized standing outlet | 2,917 / 3,183 | 3,081 / 3,209 |
| Focal windows with no controlled creature | 1,194 | 1,387 |
| Focal windows with both present but no supported quote | 231 | 105 |
| Focal windows with at least one supported quote | 109 | 138 |
| Quoted episodes / verified at opening | 58 / 58 | 46 / 45 |
| Episodes seen at more than one window | 43 | 35 |
| Additional pair observations after first window | 157 | 160 |
| Additional episodes for an already observed pair | 20 | 4 |
| Verified episodes selected / quote lost / object left | 31 / 21 / 6 | 28 / 9 / 8 |
| Episodes with prospective compatible / unknown response | 9 / 9 | 5 / 2 |
| Selected with a prospective compatible response | 3 | 4 |
| Selected activations resolved / fizzled | 29 / 2 | 26 / 2 |
| Selections producing a measured contribution | 1 / 31 | 1 / 28 |
| Verified episodes producing a measured contribution | 1 / 58 | 1 / 45 |

The same four seeds had verified opportunities in both cells. Resistance staged 18 blocks and had fewer episodes (46 versus 58) even though more focal windows exposed quotes (138 versus 109). The window categories can overlap. Pair and window counts are descriptive within games. An accepted sacrifice could still fizzle. One resistant opening probe failed with an explicit insufficient-mana result. A quote without native confirmation remains unresolved. The other windows without quotes do not identify a particular missing prerequisite. No native activation rejection was recorded for a quoted pair during main ordinary play.

In seed `475006`, Woe Strider sacrificed Zulaport Cutthroat in both cells. Cutthroat's exact linked trigger produced one opponent life loss, graded `RESOLUTION_INFERENCE`. No linked main-run token was available to follow to a later sacrifice. Whole-trajectory totals were 15 creature tokens, eight noncombat damage and two explicit life loss in passive play, and 17 tokens, four damage and three life loss under resistance. Verified opportunities appeared in all three pilot games per condition. The pilot checked that opportunity instrumentation left the first sampled game and replay equal in each condition when its observation field was removed. In both pilot cells, Goblin Bombardment sacrificed Nested Shambler. Its death trigger produced a token that was itself sacrificed later. This link retains the token event's `RESOLUTION_INFERENCE` grade, and the second payment's effect is beyond the recorded link.

### Matched checkpoints

All four roots came from seed `475001`. Each side used 48 native submissions total, matched at every root. Three isolated paths per root tested two expenditures and pass. Seven ordinary suffixes could act on different targets or payers, pass, or take further actions under the regular policy.

| Checkpoint | Attempts per method | Distinct source, payer and target choices, isolated / ordinary | Fizzles, isolated / ordinary |
| --- | ---: | ---: | ---: |
| Passive, Goblin Sledder target | 13 | 2 / 1 | 1 / 1 |
| Passive, Nantuko Husk payment | 14 | 2 / 2 | 0 / 0 |
| Resistance, Goblin Sledder target | 7 | 2 / 1 | 1 / 0 |
| Resistance, Nantuko Husk payment | 14 | 2 / 3 | 0 / 0 |

At the Sledder roots, both target choices consumed Sledder. Targeting Sledder itself removed the target through payment and fizzled. The alternative target resolved. Ordinary play only sampled the fizzle at the passive root and used a different surviving target at the resistance root. At the Husk roots, both Judith and Persistent Specimen were executable payments and all four isolated activations resolved. Ordinary play discovered additional payments, including Gravecrawler in passive play and Reassembling Skeleton and Husk itself under resistance. No root exposed a tested alternate outlet for the same payer. Passing deferred the payment. These comparisons describe reachable branches from four correlated states.

Neither method recorded a linked opponent objective or token from these roots. In the sampled isolated Judith prompts, the chosen targets were the focal player or permanents, and the ordinary suffixes could stop with activations still pending. The observer binds death triggers announced in the payment transaction. A trigger that waits for a target or another decision may be announced later and fall outside that link. The pending completions let the study compare the native outcomes of the outlet activations. They did not close the deferred trigger attribution gap or exhaust downstream target choices. The main result counts confirmed links within this boundary. The four roots are insufficient to estimate how much more objective realization a wider policy would achieve.

### Interpretation

Recognized standing outlets were absent from most observed windows. Seven cards qualified for that structural count. Three additional paths, including Goblin Sledder and Mogg Raider, were uncertain in the structural model and could still supply native quotes. Verified outlets and payers were available in half the games, and in those games many executable episodes went unused. Most accepted activations resolved, but few contributed to the scoped damage, life-loss or token objectives. The evidence therefore distinguishes scarce availability within the recognized subset from low conversion after availability. With this fixed list and policy, the experiment cannot estimate what an added outlet or responder would change, whether declining a payment was a mistake, or whether the observed resistance differences would persist under other seeds or opponents. Timing, payment restrictions and unsupported quotes can overlap. The scoped response join is useful for locating compatible and uncertain co-presence, with native submissions and stack receipts supplying the execution evidence that compatibility alone lacks.

### Coverage and verification

All 16 main and six pilot histories reached the planned 32-turn boundary. No player lost during these observations. No broad history hit the action or time limit or an unsupported-decision stop. Four games per main condition had no verified opportunity, and all are retained. One original trajectory per condition per run was replayed and every local suffix was replayed. The retained main and pilot receipts include game stops, scoped episode records, definitions, discovery and replay digests. [Main receipt](evidence/model-c/judith-opportunity-receipt.json) · [Pilot receipt](evidence/model-c/judith-opportunity-pilot.json)

The main broad run used 11,427 gameplay submissions and 104 separate opening probes. Sampling, checkpoint discovery and broad replay took 14.10 seconds together, including 0.33 seconds within the observer. The pilot used 4,283 submissions and 67 probes in 14.14 seconds, timed before the instrumentation equality check. At the four matched roots, isolated enumeration and execution took 0.19 seconds, ordinary continuation took 0.14 seconds and replaying all 19 suffixes with their prefixes took 4.65 seconds. On these roots, replay cost more than either exploration arm.

At `a105f35adfef37a7bfff3f8bb4834bce7b36078d`, all 25 focused tests passed in 2m 52s, covering the study, Commander evaluation, attribution and native gameplay. The pilot test passed at `ab0aa7349bfe815a6c45ba1bcf213c771c6a2bc4`. An initial build at `b79a5a436b353a2b42080e1b9aac9a327b9d6303` failed before tests because the structural lookup used the typed native ability ID where its string value was required. The focused rerun passed after correction. The full application suite and independent qualification were outside this verification.

The opt-in observer, physical-visit episode identity and native activation-to-outcome linkage warrant reuse in headless evaluation. The local target/payer selection and the condition-specific checkpoint criteria remain in the study. The experiment retains the existing bounded Model A relationships, native completions, independent seeded continuations and replay workflow.

## Reproduction

Use JDK 25 and clean Argentum `app-stable` at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The application dependency is PR #135 head `1a3dab1f8c5adaddd728374edc0d8b367a47af85`. The main measured application source is `a105f35adfef37a7bfff3f8bb4834bce7b36078d`. The pilot used `ab0aa7349bfe815a6c45ba1bcf213c771c6a2bc4` before the isolated-branch completion change.

```powershell
$env:MODEL_C_OPPORTUNITY_CONVERSION = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*CommanderSacrificeConversionTest' --tests '*CommanderEvaluationTest' --tests '*EvaluationAttributionTest' --tests '*NativeGameplayTest'
$xml = 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.CommanderSacrificeConversionTest.xml'
node docs/evidence/model-c/summarize-sacrifice-conversion.cjs $xml generated/opportunity-conversion.json a105f35adfef37a7bfff3f8bb4834bce7b36078d 0d00b3dbaae99eba0cdc6cff3278499e693ddd13
```

Select just the study test with flag value `pilot` for the three matched starts per condition at `473000–473002` and policy seeds `483000–483002`. The main runs use eight fresh engine inputs per condition at `475000–475007` and matched policy seeds `485000–485007`. Both runs use 32 player turns, 1,350 attempted submissions and the evaluator's 60-second per-cell sampling guard. For broad observation without local forks, extract the `request` from the retained receipt and use the installed CLI described in [Headless evaluation](COMMANDER_EVALUATION.md).

```powershell
node -e "const fs = require('node:fs'); fs.writeFileSync('generated/opportunity-request.json', JSON.stringify(require('./docs/evidence/model-c/judith-opportunity-receipt.json').request, null, 2))"
& $cli research commander-evaluate --request generated/opportunity-request.json --output generated/opportunity-broad.json
```
