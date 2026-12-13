# Model C sacrifice and death research transfer

This study transfers the [four-cell design](MODEL_C_CONTEXTUAL_ENABLERS.md) from haste and token production to a sacrifice cost and a death-triggered life change. The [preregistration](evidence/model-c/death-hypotheses.md) separates mechanical expectations from predictions about availability, choices and realization in sampled games.

| Configuration | Three red slots | Three black slots |
| --- | --- | --- |
| Neither | Raging Goblin | Child of Night |
| Outlet | Mogg Fanatic | Child of Night |
| Payoff | Raging Goblin | Zulaport Cutthroat |
| Both | Mogg Fanatic | Zulaport Cutthroat |

Each 28-slot starting population has eight Mountains, eight Swamps, two Goblin Arsonists, two Doomed Dissenters, one Shock and one Goblin Piker. The opponent repeats the [earlier red population](evidence/model-c/interaction-populations.json) with its two Mogg Fanatics replaced by Goblin Pikers, so Fanatic receipts in this study are from seat 1. Raging Goblin matches Fanatic's `{R}` cost and 1/1 body and brings haste. Child of Night matches Cutthroat's `{1}{B}` cost and brings two power and lifelink. These are live alternatives with independent combat effects. Fanatic is a one-use self-sacrifice outlet whose ability exchanges its body for a targeted point of damage. Cutthroat can gain one life and cause the opponent to lose one life on its own or another controlled creature's death.

The existing Judith-scoped death query returned `MATCH` for Fanatic's sacrifice cost and for Cutthroat's loss and gain operations. It returned `NO_MATCH` for the separate Fanatic damage pathway under this death policy. The mechanical fact still describes that damage. Judith supplies the discovery scope. The gameplay workload uses independent two-player starts with 20 life, seven opening cards, no mulligans, and unchanged `EXTENDED` play up to 20 turns or 960 submissions. There is no allocation rule. [Discovery facts, pathways and physical definitions](evidence/model-c/death-measurements.json)

## Evidence and budget

The existing runner recorded native affordable offers and fully replayed each retained action/event sequence. The retrospective reader reused PR #108's activation-origin linker. It required exact physical and stack IDs to connect Fanatic's activation, the paid sacrifice and graveyard move, an isolated death, the Cutthroat trigger and the resolution with its separate loss and gain. It kept direct damage, fizzles, other deaths and ambiguous links separate. A source's self-death trigger is examined only when the replay preserves the originating move and the subsequent resolution. These checks use native events rather than an inference from aggregate life totals.

The pilot ran eight starts per cell in 3.95–5.75 seconds per cell after warmup. It observed nine paid Fanatic costs in Both and independent Cutthroat payouts. Zero paid costs linked to Cutthroat in that pilot. The main matrix used 48 starts per cell across each of two independent batches to improve coverage of the sparse joint condition. Each cell was run in three blocks of 16 using contiguous seed indices. This fits the existing trace limit and preserves replay for all 384 starts. The 75-second safety cap applies to each block. The moderate increase in local time and raw storage avoided new capture infrastructure.

## Predictions and observations

| Measure | A | B |
| --- | ---: | ---: |
| Outlet-only histories offered / actually activated Fanatic | 42 / 42 | 45 / 45 |
| Both histories offered / actually activated Fanatic | 42 / 42 | 45 / 45 |
| Both histories with a complete, exactly linked payoff | 11 | 11 |
| Resolved Cutthroat loss-and-gain pairs, Payoff-only / Both | 53 / 87 | 73 / 71 |

- **M1 held.** Both recorded 150 paid deaths. In 24 payments a Cutthroat already present enqueued 27 directly linked life-loss and life-gain pairs. More than one standing Cutthroat can react to the same death. All 27 resolved. The ordering separates sacrifice payment from the aimed damage and from the triggered life swing.
- **E1 split.** Every history with an affordable Fanatic offer eventually used one in both configurations and both batches. This contradicts the predicted unused-offer histories. Fewer than half of activated Both histories linked such a payment to Cutthroat in each batch, as predicted. An affordable offer was a reliable marker of eventual use in this workload. It was less informative about whether the paired mechanic would be present.
- **E2 split.** At least one complete chain occurred in each batch as predicted. Both produced more Cutthroat pairs than Payoff-only in A and fewer in B. Even with 27 directly linked pairs across the two batches, the stronger prediction of more total pairs in both batches failed. The other resolved pairs include deaths outside the isolated Fanatic-cost transaction. The results do not identify a single cause of the between-batch difference.
- **M2 held, with a distinct resolution cost.** Outlet alone dealt 58 direct Fanatic damage in A and 56 in B, the same observed sums as Both. Each outlet configuration paid 150 costs, of which 36 later fizzled. All 36 fizzles followed targeting the same Fanatic being sacrificed. Five of those payments in Both still yielded Cutthroat's linked life swing. Payoff-only produced 126 loss-and-gain pairs. A separate replay (`96001/106001`, Neither) links Child of Night's two combat damage to a two-life gain in the same transaction.

All four configurations had zero terminal games in the main matrix. Of 384 starts, 361 reached the 20-turn horizon and 23 stopped at unsupported native combat prompts. All submitted native actions were accepted. Opposing horizon life means for Neither, Outlet, Payoff and Both were `15.34 / 15.58 / 14.55 / 14.26` in A and `13.76 / 16.33 / 12.83 / 15.24` in B. The combined cell's comparison with Payoff-only changes direction, as does its death-payoff count. These are conditioned on reaching the horizon and include the replacements' effects. They leave overall gameplay benefit unresolved. [Per-block receipts and linked witnesses](evidence/model-c/death-measurements.json)

## Relationships found in retrospective review

**The outlet can consume its own payoff.** One combined replay (`96002/106002`, turn 15) shows Fanatic `e28` paying its cost in submission 355 and aiming damage at its controller's Cutthroat `e9`. Cutthroat's `e61` resolves the paid-death trigger on submission 357. The Fanatic ability `e60` then deals one damage to Cutthroat on submission 359. Its graveyard move enqueues the same object's own-death trigger `e62`, which resolves on submission 361. Both life swings are attributable by native identity. This route exchanges future availability of the payoff for an additional immediate trigger. The sampled action gives evidence of reachability and cost, without evidence of strategic intent.

**Removing a creature can supply a later attacker.** In another replay (`96007/106007`), Shock `e9` hits Doomed Dissenter `e21` as it dies on turn 10. Dissenter's own trigger `e59` creates Zombie `e60`. That same token is declared as an attacker on turn 12. The review checked only isolated moves, source-bound resolutions, and a short set of follow-up events. These examples are illustrative causal witnesses, with no claim about how often an unrestricted search would discover other relationships. [Native evidence excerpts](evidence/model-c/death-measurements.json)

## Reuse and next experiment

Model A and B provided the starting mechanics without changes to discovery. The earlier research supplied the design, native offer observer, gameplay policy, replay verification and activation-origin reader. The adaptation was a retrospective linker for paid deaths and paired life changes, plus a narrow inspection of a dead permanent's own trigger. The old runner and historical analyzers were untouched. This demonstrates specific implementation reuse. Analyst-time savings and a comparison to starting the investigation without earlier knowledge remain unmeasured.

The 24 matrix blocks took 179.51 seconds and 194,417 accepted native submissions. Verified replay took 68.00 seconds of that time. Raw block receipts totaled 182.2 MB, with a sampled JVM peak of approximately 823 MiB. The run used Temurin `25.0.4.1+1-LTS` on Windows 11 with the Intel i5-9500, four visible JVM processors and a 1 GiB heap cap. Retain full traces for bounded discovery passes and consider compact receipts only after the event family and its failure cases are understood. A useful next test would use an outlet that sacrifices a separate permanent, with two legal resources carrying different downstream effects. That would expose a real resource-selection choice while preserving the same stage and identity checks. Use the existing native payment surface to determine whether that workload is feasible.

## Reproduction

Source baseline `624f32975810165f64dab6aae140865cc1ec153b`, packaged runner and preregistration `1de1bfede4b7cffd62afdca955dd11394436113c`, Argentum `67524460605edf4fc8113f1588b886f911480449`. The initial discovery receipt used the installed PR #109 runtime `1a2c47ffd537b0cb4cf0542030c8a9a44b5b4698`. Discovery and gameplay runtime sources are identical across those application revisions. Engine/gameplay seed bases are `95000/105000` for pilot, `96000/106000` for A and `97000/107000` for B. Block offsets are `0`, `16`, `32`. Each start adds its index to both seeds. Batch B reverses configuration order.

```powershell
.\dev.ps1 installDist --offline ':assistant:test' --tests '*NativeGameplayTest'
New-Item -ItemType Directory -Force generated/model-c-death
.\build\install\mtg-assistant\bin\mtg-assistant.bat discover --commander 'Judith, the Scourge Diva' --objective own-nontoken-creature-deaths --json --output generated/model-c-death/discovery.json
.\docs\evidence\model-c\measure-deaths.ps1 -Phase pilot
.\docs\evidence\model-c\measure-deaths.ps1 -Phase matrix -Samples 48
node docs/evidence/model-c/inspect-deaths.cjs
```

Run from the application root with JDK 25 in `JAVA_HOME` and an unused output directory. All 15 focused native gameplay tests passed. All 384 matrix traces and 32 pilot traces replayed, and the historical contextual-enabler analysis regenerated its receipt byte-for-byte. The full application and catalog-wide gates were outside this isolated research change. [Compact receipts, seed details and witness digests](evidence/model-c/death-measurements.json)
