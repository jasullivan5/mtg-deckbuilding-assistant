# Headless Commander evaluation

`research commander-evaluate` compares supplied legal Commander lists through the same native sampler. It keeps scoped objective discovery, observed gameplay outcomes, attributed contributions and unfinished histories separate. The older `research native-gameplay` command remains available for custom research such as multiplayer execution and checkpoint branching.

## Run the comparison

```powershell
.\dev.ps1 installDist
$cli = '.\build\install\mtg-assistant\bin\mtg-assistant.bat'
& $cli research commander-evaluate --request docs/evidence/model-c/commander-evaluation-request.json --output generated/commander-evaluation.json
node docs/evidence/model-c/summarize-commander-evaluation.cjs generated/commander-evaluation.json generated/commander-evaluation-receipt.json
```

Use a fresh output path on each run. See the [full request](evidence/model-c/commander-evaluation-request.json) for a runnable example. Each deck has a unique label, exact native commander name and ordered list of 99 other card names. All decks pass the existing effective legality, color identity and singleton checks before simulation. The report retains the ordered inputs, physical catalog definitions, application revision and exact engine build. Starts are independently initialized. The same sample offsets apply to engine and policy seeds in every cell. Seeds are matched inputs across independently initialized deck lists.

The request accepts one to four decks and one to three distinct conditions. `UNOPPOSED` runs a passive two-seat Commander shell. `COMMANDER_BOLT` takes an `earliestTurn` from 1 to 40. Both arms stage a Mountain and park a physical Bolt at initialization. On the first accepted native transaction leaving the focal commander in play at or after that turn, the pressure arm moves the parked Bolt to the shell's hand. The intervention is artificial. The shell waits for a native affordable offer that can legally target the commander. It spends the granted object at most once. Otherwise the shell passes and declares empty combat. Commander tax, zone choices, paid responses, targeting, triggers and removal use the engine. The passive shell never blocks or develops an opposing deck.

Budget fields are `samples` (1–24 per cell), `turns` (1–40 player turns after initialization), `actions` (1–1,800 attempted native submissions per game), `secondsPerCell` (1–60 seconds of sampling), and `replaysPerCell` (0–2 and at most the sample count). Replay and objective discovery run outside the sampling wall guard. Trace work is independently bounded by the selected trace count and attempted submissions. A wall stop can curtail a sample or leave some starts unattempted. Compare both denominators when using reports collected on different machines.

Set `"sacrificeConversion": true` to retain experimental standing-outlet opportunity episodes, native payment probes and their linked outcomes. The regular gameplay policy also runs in this mode. The [Judith opportunity conversion study](MODEL_C_JUDITH_OPPORTUNITY_CONVERSION.md) specifies the episode boundaries and the comparison with local forks.

The [Judith deferred-response study](MODEL_C_JUDITH_DEFERRED_RESPONSES.md) extends this observation through native target and commander-zone prompts. A death response links to a payment only when its trigger context carries the same battlefield departure and graveyard arrival identities. The receipt retains the prompt, native stack identity, chosen targets, outcome and any supported later use of the token visit.

The [Judith construction comparison](MODEL_C_JUDITH_OUTLET_PAYOFF.md) uses the same observer across matched lists and follows naturally offered casts when ordinary play leaves the changed slot in hand.

The [Judith establishment study](MODEL_C_JUDITH_ESTABLISHMENT.md) checks which casting windows execute natively and follows established cards to later payment and response decisions under matched submission budgets.

Set `"coverage": {"branchSubmissions": 3600, "rootsPerCell": 18}` to add integrated decision coverage and an independently executed ordinary reference. The branch budget is per cell, with 2–24 roots and at least 48 submissions per root within a maximum of 6,000. The existing evaluation games still use the ordinary policy. The [integrated coverage study](MODEL_C_COMMANDER_INTEGRATED_COVERAGE.md) describes the selection, native execution accounting and receipt format.

Set `"allocation": "BREADTH"` inside `coverage` to use the experimental wider selection and shorter continuations. The default allocation is `ADAPTIVE`. Coverage receipts include completed-work timing slices and shared-prefix verification costs. See the [coverage efficiency study](MODEL_C_COMMANDER_COVERAGE_EFFICIENCY.md) for paired budgets and reproduction.

Set `"production": true` inside `coverage` with the `CREATURE_TOKENS` objective to explore supported commander casts, producer casts and activations, and commitment or retention of a token in combat. The [Krenko transfer study](MODEL_C_COMMANDER_KRENKO_TRANSFER.md) describes the native links, reachability boundaries and matched ordinary comparison.

With production coverage enabled, set `"producerTiming": true` to add an opt-in timeline and explore establishment of discovered ongoing haste sources. The [Krenko timing study](MODEL_C_COMMANDER_KRENKO_TIMING.md) describes the paired construction comparison, timestamp definitions and conditional horizons.

With producer timing enabled, set `"disruption": true` to observe the existing `COMMANDER_BOLT` intervention and branch at supported exposure, response, command-zone and recovery decisions. The [Krenko recovery study](MODEL_C_COMMANDER_KRENKO_RECOVERY.md) describes the native event links and the matched parked-Bolt control.

Set `"dependency": true` with producer timing to retain opponent contribution and terminal transactions, and to branch on supported casts and combat decisions for producers or noncombat damage permanents. The [Krenko dependency study](MODEL_C_COMMANDER_KRENKO_DEPENDENCY.md) explains the evidence used to distinguish independent production, recorded token utilization and loss outcomes.

Inside dependency coverage, set `"focusCards": {"deck-id": "Card Name"}` to reserve exploration for supported native cast and optional attack decisions involving the evaluated library card. This changes checkpoint allocation and leaves the ordinary proposal policy independent. Exact token-visit joins keep distinct production batches separate across continuations. The top-level `"nativeManaPayment": true` enables the bounded native mana-response completion and atomic rejection handling described in the [sampling reliability study](MODEL_C_COMMANDER_KRENKO_RELIABILITY.md). Set `"countedSelfZonePayment": true` to complete a supported fixed-count graveyard exile on a native self-zone cast offer.

For a multi-card comparison, set `"focusPackages": {"deck-id": ["First Card", "Second Card"]}` inside dependency coverage. The evaluator samples distinct game, card and opportunity families, with part of the budget available for general exploration. See the [Krenko construction study](MODEL_C_COMMANDER_KRENKO_CONSTRUCTION.md).

## Comparing supplied constructions

Set the top-level `"comparative": true` to include `comparison` in the same JSON report. The supplied decks, objectives, external conditions and budgets continue to drive execution. The comparison summarizes ordinary starts per cell and pairs matched engine and policy seeds either across constructions at one condition or across conditions for one construction. It reports terminal discordance, conservative paired 95% intervals, complete-pair sensitivity, and extreme terminal bounds for interrupted pairs. Each objective retains its own observed amounts, evidence grades and sourced amounts. Native outcomes and conditional branches have separate counts.

Pass `focusCards` or `focusPackages` inside `coverage` to inspect library cards alongside the commander. This works with or without production observation. The common card timeline counts hand access, supported affordable plain casts, accepted casts, establishment, activation and attacks. Objective attribution supplies evidence for triggered or other uses. The summary includes native resource distributions and stage costs. Enable `sacrificeConversion` for verified payment windows and deferred-death evidence. Enable the existing production flags for token births, use and supported disruption receipts. These extensions are opt-in and use their own observation boundaries.

Each explored lane can carry a `matchedWindow` with exact bounds in absolute native submissions. The root is exclusive and the common endpoint is inclusive. The endpoint is the shortest executed sibling. `observedSiblings` and `offeredSiblings` identify coverage of the opening alternatives. Use window resources for comparisons. With comparison enabled, branch top-level mana and sacrifices describe each lane’s full suffix from its own root. A receipt can contain objective realization from a causal payment made before the window. That payment remains in the earlier path evidence. Single observed siblings have only endpoint evidence. [Judith and Krenko transfer](MODEL_C_COMMANDER_CONTEXTUAL_EVALUATION.md)

## Read the evidence

| Objective | Scoped structural query | Realized observation |
| --- | --- | --- |
| `CREATURE_TOKENS` | Create creature tokens of any subtype under your control | Newly created creature tokens with focal control supported by the native entry transaction |
| `PLUS_ONE_COUNTER_PLACEMENT` | Place or modify a separate placement of +1/+1 counters on creatures you control | Native addition events on focal creature visits, with a bounded split between requested placement and replacement contributions |
| `OPPONENT_NONCOMBAT_DAMAGE` | Noncombat damage to an opponent | Native noncombat damage recorded on the shell player |
| `OPPONENT_EXPLICIT_LIFE_LOSS` | Opponent life loss | Decreases reported as native `LIFE_LOSS` on the shell player. The reason alone also admits life setting and exchange. |

Structural results retain discovery verdicts, exact native paths and prerequisites. Unsupported extraction counts and absent findings can limit attribution. The sampler never consults these findings when choosing focal actions. Per-game availability describes the first native affordable commander offer and first affordable spell offers for structurally matched cards. Native affordability can require an explicit resource activation. The opt-in research sampler records an atomic auto-payment refusal and resamples the other offers at the same priority state. It leaves standalone mana and sacrifice decisions to ordinary sampling.

The counter objective also records supported fixed-placement target prompts, separately submitted counter-dependent mana activations, and combat damage from counter-bearing creatures. The end-of-run battlefield total is a snapshot. The counter request enables sampling of canonical choices for supported two-target placement prompts. Coverage can fork on target counts, a counter-dependent mana activation, or existing focused cast offers. [Rishkar construction study](MODEL_C_COMMANDER_COUNTER_PLACEMENT.md)

Version 2 separates the whole observed amount from three disjoint grades of source evidence:

- `attributed` requires an event-time focal damage source and a corroborating direct damage instruction on the resolved native stack object.
- `inferred` requires a bounded resolving instruction with matching observations. Token creation and explicit life loss lack event-side source identities. The evaluator uses an isolated direct token effect or a bounded loss instruction with a confirmed opponent binding. A direct damage instruction can also support inference if the source snapshot is absent.
- `sourceOnly` records a focal damage source when the evaluator cannot corroborate the resolving damage instruction. The remainder stays observation-only.

A structural card match is a separate annotation. It does not certify the executing Model A or B path. Token control comes from the matching battlefield visit or its departure snapshot. Same-transaction control changes are counted as uncertain instead of substituting ownership. The evaluator uses native creature token templates rather than treating any token that became a creature as creature-token creation. Token payoff links require a native enter-trigger ID and the precise triggering object from the resolving stack object. Shared transaction membership and equal trigger and token counts are insufficient. The report keeps up to twelve examples per objective and game. Observed deaths and sacrifices use battlefield-departure snapshots. A native loss in the same transaction supplies timing evidence.

Pressure fields distinguish release, cast, hit, fizzle, death and recast. Resource and objective observations include any work completed before an unsupported decision or rejection. Interpret `stops`, `notStarted` and the native loss reasons alongside results. An unobserved contribution is inconclusive under a finite sampling budget. The first selected histories per cell retain ordered native submissions and verification digests, including native rejections. Full traces include hands and library state for replay, and should be handled as local research evidence.

The evaluator supports library reorders up to 100 distinct objects, single enumerated graveyard targets, and fixed option prompts including native cancellation when offered. A counted escape payment samples distinct cards from the native candidate list and explicitly submits the chosen exile IDs. Weighted, variable and compound escape payments remain unresolved. Historical sampler defaults retain their original boundaries. Interpret win counts in the context of the stated shell, coverage and sampling policy.

## PR #126 baseline demonstration

One [request](evidence/model-c/commander-evaluation-request.json) runs the reference and four-slot protection configurations from the [Krenko comparison](MODEL_C_COMMANDER_DECK_COMPARISON.md), plus the established Judith sacrifice deck. The three objectives and both conditions are shared. Each cell starts eight games with engine seeds `312000–312007` and policy seeds `322000–322007`. The packaged command took 81.9 seconds including discovery, sampling, replay and writing the full result. It recorded 37,797 attempted native submissions, eight atomic payment deferrals and six verified native replays. All 48 requested starts ran. [Compact receipt](evidence/model-c/commander-evaluation-receipt.json)

| Deck | Condition | Attributed creature tokens | Attributed noncombat damage (linked to tokens) | Attributed explicit life loss | Native opponent losses | Curtailed starts |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Krenko reference | Unopposed | 172 | 16 (0) | 0 | 5 / 8 | 0 |
| Krenko reference | Bolt | 37 | 17 (0) | 0 | 5 / 8 | 0 |
| Krenko protection | Unopposed | 123 | 15 (1) | 0 | 5 / 8 | 0 |
| Krenko protection | Bolt | 16 | 14 (0) | 0 | 4 / 8 | 0 |
| Judith sacrifice | Unopposed | 12 | 25 (5) | 2 | 1 / 8 | 4 |
| Judith sacrifice | Bolt | 12 | 28 (6) | 1 | 0 / 8 | 3 |

- Each pressured cell released and landed three Bolts. All nine hits killed the commander. Krenko reference seed `312003` recast for six mana and produced a native opponent loss. The comparison exposes reduced production under the assigned condition and an observed recovery path. The sampled protection configuration showed no protection benefit against those hits.
- The same attribution logic linked token production to Impact Tremors in both archetypes. In unopposed Krenko protection seed `312006`, the damage from the trigger linked to submission 861 participated in the native loss at 865. In unopposed Judith seed `312003`, native Blood Artist resolution accounted for one explicit life loss at submission 500. Judith recorded 58 unopposed sacrifices and 54 with Bolt. The receipt keeps those resource events separate from damage and lost-life amounts.
- At seed `312002`, the protection deck completed a 22-card native reorder in both conditions. Judith's pilot stopped on Unearth at turn 8. The focused replay verified that the completed graveyard target reached the battlefield. The final histories then progressed to turn 20 and stopped on a different pending choice. To reproduce one of these histories with a full trace, set the relevant deck and condition, set `samples` and `replaysPerCell` to one, and use engine seed `312002` and policy seed `322002`.
- The full run still had six unsupported `ChooseOptionDecision` stops across three matched Judith starts and one rejected escape payment requiring selection of four graveyard cards. These seven curtailed starts sit alongside 17 horizon stops, 20 native opponent losses and four native focal losses. No start was dropped from the denominator.

### Baseline integration assessment

The validated request, matched condition matrix, separate structural and realized evidence, stop accounting and replay receipts can support a future application entry point. The single-Bolt shell and sparse source attribution remain provisional. The main comparison measures these sampled conditions, and Judith's decision coverage leaves its outcomes especially sensitive to truncation. The next useful increment is to cover the observed native option prompts with exact replay controls, then compare a repeatable resisting condition and measure how much incomplete coverage still differs by archetype.

The demo used application `f8584e45c13b8b9db8a2d603b967c83cc7f5ab2b` on clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The packaged build and the 27 focused tests passed. These cover the CLI contract, the two recovered decision shapes, native replay and historical sampler and pressure controls.

```powershell
.\dev.ps1 test --offline --tests '*CommanderEvaluationTest' --tests '*NativeGameplayTest' --tests '*CommanderGameplayTest' --tests '*ExplorationDecisionCoverageTest' --tests '*PressureResponseTest'
```

The isolated headless change was verified through the focused suites and packaged workflow. Full application, catalog and browser suites were outside this verification.

## Integrity and decision-coverage rerun

The PR #126 request, six cells, and 48 matched seeds were repeated with the version 2 evaluator. The packaged workflow took 84.2 seconds, recorded 40,847 attempted submissions, and verified six replays. The original receipt above remains the version 1 reference. The comparison script checked stop, submissions, life, pressure, mana, commander casts, and available replay digests for the 41 histories that did not use a new completion. This is a matched regression, with later decisions allowed to diverge once a previously unsupported submission succeeds. [Version 2 receipt](evidence/model-c/commander-evaluation-integrity-receipt.json)

| Deck and condition | Curtailed v1 → v2 | Native opponent losses v1 → v2 | Observed creature tokens v1 → v2 | Observed noncombat damage v1 → v2 | Noncombat damage v2 attributed / source only |
| --- | ---: | ---: | ---: | ---: | ---: |
| Krenko reference · Unopposed | 0 → 0 | 5 → 5 | 172 → 172 | 27 → 27 | 1 / 18 |
| Krenko reference · Bolt | 0 → 0 | 5 → 5 | 37 → 37 | 28 → 28 | 1 / 19 |
| Krenko protection · Unopposed | 0 → 0 | 5 → 5 | 123 → 123 | 26 → 26 | 3 / 15 |
| Krenko protection · Bolt | 0 → 0 | 4 → 4 | 16 → 16 | 25 → 25 | 1 / 16 |
| Judith · Unopposed | 4 → 0 | 1 → 1 | 12 → 22 | 25 → 30 | 20 / 7 |
| Judith · Bolt | 3 → 0 | 0 → 0 | 12 → 21 | 28 → 33 | 25 / 6 |

- **Interpretation.** All observed creature tokens in these histories have isolated creation instructions and are now reported as inference. The four Krenko cells retained their native outcomes and observed totals. Their old noncombat attribution total of 62 does not have the same definition as the new grades. The new receipt corroborates both source and a direct damage instruction for six damage, and retains source identity alone for another 68. Judith's explicit life-loss candidates increased from two to four unopposed and from one to four under pressure. One and two respectively supported instruction-level inference. The native reason alone leaves the rest unresolved.
- **Causal links.** The Krenko protection link in seed `312006` now carries the exact battlefield visit of token `e273`, created at submission 861 and linked to the resolving Impact Tremors trigger at 865. Judith retains five unopposed and six pressured damage linked to exact token entry subjects. The synthetic controls test that a borrower and owner are distinguished, a same-transaction control change remains uncertain, unrelated and self-directed life effects receive no attribution, and an unrelated trigger object or instruction cannot create a token-payoff link. The controls also exercise combat, damage and payment exclusions.
- **Completion.** The six modal stops were Shambling Ghast death triggers, repeating three starts across conditions. The sampler selected from the native prompt rather than the printed mode list. For unopposed seed `312005`, the previously rejected cast explicitly exiled Mogg Raider, Viscera Seer, Doomed Dissenter and Shock at attempt 824. The focused tests verify the native zone moves and replay. All seven curtailed games reached the horizon. Those suffixes account for the added gameplay observations. They do not establish comparative deck strength.
- **Remaining boundary.** Both archetypes reached every scheduled horizon or native terminal condition in this cohort. Earlier truncation was concentrated in Judith and is resolved for these shapes and seeds. Layered effects, mixed resolutions, incomplete entry metadata and other decision families can still limit coverage or attribution. A reported source and exact trigger subject still leave the structural leaf path unproven. The next useful integrity work is to bind more event-side operation identities under representative resisting conditions, while continuing to report unsupported histories by archetype.

Reproduce using the packaged command above with the same request and a fresh output path, then compare the resulting report to the frozen baseline:

```powershell
node docs/evidence/model-c/summarize-commander-evaluation.cjs generated/commander-evaluation.json generated/commander-evaluation-integrity-receipt.json docs/evidence/model-c/commander-evaluation-receipt.json
```

The clean tested application source was `516b1ba39a91f98a1a6456f8dac48d977c3bc9c0` on clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. Both `.\dev.ps1 installDist --offline --console=plain` and the full Kotlin `.\dev.ps1 test --offline --console=plain` passed. The suite ran 1,175 passing tests in 181 suites and skipped the existing opt-in objective-construction catalog comparison. The packaged rerun and baseline comparison passed, and regenerating the compact version 2 receipt reproduced its bytes. Shared extraction, eligibility and objective policies were outside the change scope.

## Matched native combat resistance

`COMBAT_REFERENCE` and `COMBAT_RESISTANCE` use the same otherwise passive shell, including the same ordered library, seeds, and initially exiled Horned Turtle and Goblin Piker. The reference leaves both creatures there. The resistance arm requires an `earliestTurn` from 1 to 40. After the first accepted transaction at or after that turn that leaves an empty stack and no pending choice in precombat main, the two parked objects move directly to the shell battlefield once. This is an experimental placement without a cast, entry event, or entry trigger. The shell keeps the Bolt parked and takes no turn-development actions in either arm.

At the shell's native blocker prompt, the policy tries the two staged creatures in fixed order and the first eight attacker IDs returned by Argentum. It tries assigning both to distinct attackers, then both to one attacker, then single assignments. It preserves listed mandatory assignments and submits the first candidate accepted by native execution. Flat offers can list a blocker and attacker without authorizing that pair. Rejected probes run on the same immutable state and have no effects or RNG commitment. The bound can omit a block among attackers farther down the native list. Other creatures acquired by the shell are outside this policy. Priority, combat damage assignment, damage, deaths, triggers and later responses use the established native sampler and executor. Defeated defenders are never provisioned again.

The matched study tests whether the blockers divert combat damage and sometimes trade with focal creatures, while leaving token creation and damage or life loss outside combat reachable. Krenko's wider attacks may run past two blockers. Judith's sacrifice and death-triggered paths may preserve contributions after combat losses. These are expectations about reachable paths, with no expected ranking or direction for native opponent losses. The new report includes native block windows, staged creatures listed in those windows, and actual staged blocks separately. An offer listing a defender does not establish a legal pair. Combat damage uses native controller snapshots. A focal battlefield death in a staged-hit transaction is reported with that evidence boundary and may involve other simultaneous damage. The existing objective grades are unchanged.

### Comparative evidence

The [matched request](evidence/model-c/commander-resistance-request.json) runs the existing Krenko reference and Judith sacrifice lists, eight starts per condition. It uses engine seeds `342000–342007`, policy seeds `352000–352007`, 40 player turns, 1,800 submissions per game, 30 sampling seconds per cell, and two replay witnesses per cell. A two-start pilot showed repeated blocks, early removal and an ordinary death-trigger choice in the workload. The main run started all 32 histories. Its packaged CLI took 94.8 seconds on the Windows development host, including discovery, sampling, eight verified replays and writing the 7.0 MB report. The [compact receipt](evidence/model-c/commander-resistance-receipt.json) retains all start and stop records, objective grades and selected combat witnesses in 72 KB. The tested application implementation was `530697a48b12b861ce0955ff646dea05a8615ddc`, based on `3584f3a9085f829f2f4c8a42433b3ba6685f89d1`, with clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`.

| Deck and shell | Attacker declarations to player / creatures sent | Staged blocks / defenders listed / block windows | Combat to opponent (from created tokens) | Focal deaths / sacrifices | Creature tokens | Noncombat damage / explicit life-loss candidates | Native opponent losses / horizon / unsupported |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Krenko, passive | 66 / 173 | 0 / 0 / 66 | 297 (140) | 31 / 29 | 116 | 16 / 0 | 5 / 3 / 0 |
| Krenko, resisting | 52 / 197 | 43 / 43 / 52 | 206 (150) | 55 / 23 | 261 | 11 / 0 | 3 / 5 / 0 |
| Judith, passive | 46 / 89 | 0 / 0 / 46 | 168 (22) | 35 / 30 | 8 | 13 / 2 | 3 / 4 / 1 |
| Judith, resisting | 40 / 63 | 22 / 22 / 40 | 79 (6) | 74 / 60 | 9 | 19 / 2 | 0 / 7 / 1 |

Counts are pooled observations through each history's stopping boundary and include overkill damage. Sacrifices overlap deaths. All native opponent losses were at zero or less life. There were no focal losses, rejected played submissions or unstarted histories. Judith seed `342002` hit the same unsupported `Turn face-up ({B})` offer on turn 16 in both arms. Reported turn-limit states enter turn 41 after playing through turn 40. Native submissions were 5,898 and 6,610 for Krenko, 5,952 and 6,994 for Judith, in passive/resisting order. These counts exclude speculative native block validation.

- **Pressure realized differently.** Both defenders deployed in all 16 assigned starts, but they blocked more than once in 8/8 Krenko and 3/8 Judith histories. In two Judith histories no block occurred. The observers linked 62 and 29 points from staged blockers to focal permanents and found 31 and 14 focal deaths in the corresponding damage transactions, respectively. Eleven of Krenko's opposing defenders and twelve of Judith's opposing defenders died. Combat to the opponent declined in six of eight Krenko pairs and five of eight Judith pairs. Higher totals were reachable in both decks. Longer histories and divergent sampled decisions affect pooled land, mana and contribution counts. Krenko played 70 → 75 lands and spent 127 → 139 mana, and Judith played 80 → 93 lands and spent 135 → 150 mana. Judith's doubling of observed sacrifices does not establish a causal increase from blockers.
- **Krenko, seed `342000`.** Both staged defenders blocked Goblin Bushwhacker `e36` at submission 145. At 148, their damage and the native death event distinguish the opponents' contributions from the focal creature's hit on the Turtle. The same Turtle `e150` blocked across later turns before dying at submission 901. It sometimes absorbed Goblin Ringleader hits without trading. Created tokens still dealt damage to the opponent under resistance across the workload. The paired sample ended at opponent life −4 against the passive shell and 36 against the resisting shell. The same-prefix native control independently isolates a blocked trade from unblocked player damage. Divergence in the sampled histories after deployment can include new plays and RNG consumption.
- **Judith, seeds `342000` and `342001`.** Murder at submission 184 and Cast Down at 363 killed the two defenders in the first history. This diverted paid spells to targets absent from the passive arm, and no native block occurred. In the second history, the Turtle killed Shambling Ghast `e41` at submission 189. The ensuing choice named Treasure and the exact native ability `e205` resolved at 192. The available events show no Treasure entry or use for that chain, so it receives no realized resource credit. Terminate later removed that Turtle at 225. This illustrates why assigning resistance, making a legal block, opening a complementary trigger and realizing a downstream resource are separate observations.
- **Attribution.** Every point of combat damage to the shell had a native controller snapshot. The 116/261 Krenko and 8/9 Judith creature-token observations all carried inference-grade evidence. Judith's 13 → 19 observed noncombat damage included 5 → 0 attributed and 3 → 13 source-only points. Her explicit loss candidates stayed at two, with two → zero inferred. Krenko's noncombat observations included 11 → 5 source-only points and zero attributed. The receipt keeps the uncorroborated remainder visible. A change in coverage does not demonstrate a change in mechanical effectiveness.

The condition adds evidence passive gameplay cannot supply, including repeated survival of a specific blocker, native combat trades, new removal targets and death-trigger opportunities. It can also change the sampled action space before any block. Two fixed creatures, no opposing attacks and no replenishment cover a narrow form of opposition. These results support using the condition to inspect particular deckbuilding trade-offs such as ways to clear defenders or retain useful death contributions. They do not establish card or archetype rankings. A useful next step is a controlled response comparison at one shared combat checkpoint, with exact evidence for any new resource created and later spent. The observed face-up completion remains a bounded coverage candidate.

### Reproduce the resistance comparison

```powershell
.\dev.ps1 installDist --offline --console=plain
$cli = '.\build\install\mtg-assistant\bin\mtg-assistant.bat'
& $cli research commander-evaluate --request docs/evidence/model-c/commander-resistance-request.json --output generated/commander-resistance.json
node docs/evidence/model-c/summarize-commander-evaluation.cjs generated/commander-resistance.json generated/commander-resistance-receipt.json
.\dev.ps1 test --offline --console=plain --tests '*CommanderResistanceTest' --tests '*CommanderEvaluationTest' --tests '*NativeGameplayTest' --tests '*PressureResponseTest' --tests '*EvaluationAttributionTest'
```

The focused command passed 28 tests on application `c182f305c919ec564d15e5ee24cb497d6b1c4e02` and the same Argentum revision. The prepared native control compared identical combat states and observed four unblocked damage versus zero with the two blocks, one trade and one surviving blocker. The matched replay tests checked identical histories through the deployment transaction and repeated later blocks. Six legacy unopposed and commander-removal witnesses matched their original final-state digests at seed pair `312000/322000`. The full application suite, catalog-wide comparisons and hosted verification were unexecuted for this isolated headless change.

## Controlled responses to resistance

The follow-up compares native responses from shared Judith checkpoints and traces physical costs, token arrivals, and spending. It also resolved the historical Shambling Ghast observation by restoring native predefined tokens in the evaluator and completing the resulting single-color mana prompt. PR #128's recorded outcomes retain their original engine and application context. [Response study and reproduction](MODEL_C_RESISTANCE_RESPONSES.md)

## Shared native initialization

Both headless research commands now use the same physical-card registry with native predefined token templates as fallback. The first repeat of the PR #128 comparison confirms restored Treasure execution in recorded prefixes and quantifies downstream changes under the corrected sampler. The historical receipt above retains its original behavior and provenance. [Initialization audit and competing resource evidence](MODEL_C_COMPETING_RESOURCE_USES.md)
