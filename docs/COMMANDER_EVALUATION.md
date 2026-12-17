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

## Read the evidence

| Objective | Scoped structural query | Realized observation |
| --- | --- | --- |
| `CREATURE_TOKENS` | Create creature tokens of any subtype under your control | Newly created creature tokens with focal control supported by the native entry transaction |
| `OPPONENT_NONCOMBAT_DAMAGE` | Noncombat damage to an opponent | Native noncombat damage recorded on the shell player |
| `OPPONENT_EXPLICIT_LIFE_LOSS` | Opponent life loss | Decreases reported as native `LIFE_LOSS` on the shell player. The reason alone also admits life setting and exchange. |

Structural results retain discovery verdicts, exact native paths and prerequisites. Unsupported extraction counts and absent findings can limit attribution. The sampler never consults these findings when choosing focal actions. Per-game availability describes the first native affordable commander offer and first affordable spell offers for structurally matched cards. Native affordability can require an explicit resource activation. The opt-in research sampler records an atomic auto-payment refusal and resamples the other offers at the same priority state. It leaves standalone mana and sacrifice decisions to ordinary sampling.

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
