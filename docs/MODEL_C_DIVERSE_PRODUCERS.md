# Model C mechanically diverse token producers

This experiment holds Impact Tremors and the opponent fixed while changing three producer slots in the previous Outburst population. It tests whether known mechanics can anticipate which token producers become available, when they produce, and how often they repeat in fresh sampled play. The [pre-established predictions](evidence/model-c/diverse-hypotheses.md) fix the directions and comparison units before gameplay. [Previous substitutions](MODEL_C_CARD_TRANSFER.md)

| Producer | Native production | Other mechanical consequences |
| --- | --- | --- |
| Hordeling Outburst | `{1}{R}{R}` sorcery creates three Goblins once | Needs the mana, main-phase cast and resolution. It leaves tokens and a spell in the graveyard. |
| Legion Warboss | `{2}{R}` creature creates one Goblin at the beginning of its controller's combat | Can produce on its casting turn. It can repeat while in play. It grants the new token haste for the turn and requires it to attack if able. The permanent can attack, block and use mentor. |
| Krenko, Mob Boss | `{2}{R}{R}` legendary creature taps to create a Goblin for each controlled Goblin creature at resolution | A newly controlled copy lacks haste in this population. It must survive to become available. Tapping competes with attacking and other uses. The legend rule constrains simultaneous copies. Changing the board before resolution can change quantity. |

The prior Model B creature-token search can select all three. A Torbran-scoped export returned three `MATCH` rows. Model A identified a fixed spell quantity, a fixed quantity on a `BEGIN_COMBAT` trigger, and a dynamic battlefield aggregate on an activation. These are capacity statements with costs and prerequisites. The Commander scopes the search and does not appear in play. The gameplay populations remain simplified two-player games with 20 life, seven opening cards and no mulligans. [Mechanical records and physical printings](evidence/model-c/diverse-measurements.json)

## Method and attributable control

All sampled games use the existing minimally framed `EXTENDED` policy. Only the producer slots change. Engine and policy seeds align by index within batches, and each deck initializes independently. No allocation or piloting rule reads the evidence. Native affordable offers identify opportunities the gameplay policy had available. They do not count distinct cards or turns and can repeat across priority passes. Production counts require a linked native resolution that created at least one of the expected Goblin tokens.

The earlier assay already tracked token entry, separate Tremors trigger IDs, resolution, damage and token combat damage. The opt-in extension captures producer commitment, source and stack identity, exits, tap costs, and attack declarations. The analyzer selects a matching origin by the observed mechanism from the structural facts. Warboss's production commitment is distinguished from mentor by the native beginning-of-combat context. Fixed quantities are checked against Model A. For Krenko the assay retains the actual native quantity and effect identity. It does not reconstruct Goblin counts for every sampled resolution. Unknown origins or non-isolated batches are ambiguous. A committed ability without an observed resolution is reported separately from an observed production with no associated Tremors trigger. The same physical source must produce twice to count as repeat use. The original PR #107 analyzer regenerated its retained receipt byte-for-byte.

The focused control branches immediately after Krenko taps with itself and Goblin Piker under one controller and Tremors in play. With no response, native stack item `e26` creates `e27/e28` and Tremors deals two damage. In the sibling, the opponent casts Lightning Bolt and removes Krenko before resolution. The same `e26` creates `e27` and Tremors deals one. Both branches preserve the common activated parent. This isolates an interruption to the input count while preserving the committed effect. It does not estimate how often a response is held or chosen.

## Experimental budget

The 12-start pilots took 3.88–4.69 seconds each, with production in four Krenko, six Warboss and six Outburst games. This provided enough useful observations to run 32 starts per configuration in each of two independent seed batches, for 192 games. The main comparison uses fixed counts and equal horizons. Each reported cell has a 60-second safety cap and retains a few detailed native replays. Shared JVM catalog load and warmup are outside the per-cell budgets.

## Observed behavior

| Producer | Affordable cast / cast, in 64 starts | Games producing, A / B | Mean first production turn, A / B | Same permanent repeated, A / B | Tokens in all producing resolutions | Games with a complete Tremors chain |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Hordeling Outburst | 53 / 35 | 15 / 20 | 14.13 / 15.05 | 0 / 0 | 126 in 42 | 17 |
| Legion Warboss | 53 / 35 | 15 / 20 | 14.13 / 15.05 | 11 / 13 | 96 in 96 | 21 |
| Krenko, Mob Boss | 42 / 25 | 10 / 7 | 16.00 / 15.71 | 6 / 6 | 97 in 42 | 9 |

**P1 held in both batches.** Krenko first produced later than Warboss and produced in fewer games than Outburst. Of 25 games where Krenko entered, eight never showed an affordable activation. One of those histories records Krenko going to the graveyard on turn 19 without such an offer (`90025/100025`). All 17 games that showed an activation offer eventually used it. This comparison suggests the observed limitation was making the activation available under these conditions. It does not isolate the causes of the other seven unavailable histories. Warboss first produced on the source's entry turn in all 35 producing games. Its first-production frequency and mean turn matched Outburst in both batches. Their later production differed markedly.

**P2 held in both batches.** Both permanents produced twice from the same physical source. Warboss did so in more histories in each batch. Krenko exceeded three tokens in three activations in A and four in B. Its largest native batches were 12 and five. These large batches did not translate into greater aggregate token output in this sample. Krenko produced 97 tokens across the two batches, versus 126 for Outburst. Opportunity and per-resolution quantity both matter.

**P3 held in both batches.** Warboss tokens attacked on their creation turn in all 35 producing histories. Across those games, 94 of 96 produced tokens were declared as attackers that turn. Outburst and Krenko had zero same-turn attackers among their produced tokens. Warboss tokens dealt player combat damage in 27 histories, including 11 without a complete Tremors chain. The producer itself attacked in 19 Warboss histories and one Krenko history. One Warboss token `e61` attacked on turn 11 after originating from stack item `e60`, with no associated Tremors trigger. That path later stopped at an unsupported native combat decision (`89006/99006`).

**M1 transferred with observable boundaries.** Matched native resolutions produced three Goblins for Outburst, one per Warboss trigger and variable batches for Krenko. Separate Tremors trigger identities linked to damage in all three configurations. The controlled Bolt response demonstrates that Krenko's quantity depends on the board at resolution. The sampled assay records the observed token count for each activation. Outburst, Warboss and Krenko had 21, 50 and 24 producing resolutions with no matched Tremors trigger. They each had one interrupted payoff, all at terminal outcomes. In Krenko seeds `90003/100003`, two Goblins generated four triggers across two Tremors. Two linked damage resolved and ended the game at `17/0`. The observed counts of ambiguous production batches and unmatched tracked commitments were both zero. [Native chain witnesses](evidence/model-c/diverse-measurements.json)

The matrix reached 61, 52 and 58 full horizons for Outburst, Warboss and Krenko. The corresponding terminal counts were one, nine and four. Seven paths stopped on unsupported combat assignment prompts. No submission was rejected. With one policy, two seed batches and these stopping boundaries, the results describe observed interactions and context. They do not estimate Commander performance or establish a population ranking.

## Measured reuse and next experiment

Model A supplied the fixed and dynamic production facts, and Model B selected the candidates without changes to either model. The existing gameplay runner, seed controls, replay engine, consumer-trigger linker and physical token combat matching carried over. The previous analyzer's byte-identical receipt is a direct regression check on that reuse. Capture of producer lifecycles, affordability and the link from an activation or combat trigger to its resolution had to be added. A new native response control was still needed for the dynamic quantity. No new pilot, tree or allocation algorithm was needed. These are concrete implementation and verification savings. The study did not measure analyst time or compare how many games a search without prior knowledge would have needed.

The six cells took about 62.1 seconds total and made 97,426 accepted native submissions. Individual cells took 9.45–12.26 seconds, with 25 successful native trace replays across the matrix. Replayed transcripts agreed with the extracted events. Raw receipts were 1.94–2.81 MB per cell, and trace replay accounted for 0.70–0.98 seconds per cell. Observed JVM heap peaks reached about 635 MiB. The benchmark ran with Temurin `25.0.4.1+1-LTS` on Windows 11, an Intel i5-9500, four visible processors and a 1 GiB heap cap. The shared catalog loaded in about 21.7 seconds. These are workload costs, without a separate overhead benchmark for the observer.

The next cumulative comparison should vary the prerequisites more directly, such as adding a controlled haste source for Krenko or changing the opponent's ability to remove a permanent before its first activation. Track the same opportunity, commitment and resolution stages while retaining fresh gameplay and outcomes outside Tremors. This would test which availability differences are driven by a specific condition and which arise from the surrounding configuration. The present data support the staged predictions in this workload. Broader predictive transfer and the cost of building an entirely new assay remain unresolved.

## Reproduction

Application main `6480c35940d08716cba9037bf6b1b8b1ef64708d`, preregistration `d6ea8f6`, measured runner `a654b9da8814aab41f8a44621037ef290e5b1478`, Argentum app-stable `67524460605edf4fc8113f1588b886f911480449`. The discovery snapshot came from installed runner `873c34c169dc6680092cc8a10eede674619f4651`. The relevant discovery runtime is unchanged through the measured build.

From the application root with JDK 25 in `JAVA_HOME` and an unused output directory:

```powershell
.\dev.ps1 installDist --offline ':assistant:test' --tests '*NativeGameplayTest'
New-Item -ItemType Directory -Force generated/model-c-diverse
.\build\install\mtg-assistant\bin\mtg-assistant.bat discover --commander 'Torbran, Thane of Red Fell' --objective create-creature-tokens --json --output generated/model-c-diverse/producer-discovery.json
.\docs\evidence\model-c\measure-diverse.ps1 -Phase pilot
.\docs\evidence\model-c\measure-diverse.ps1 -Phase matrix -Samples 32
node docs/evidence/model-c/inspect-diverse.cjs
```

Engine and policy seed bases are `88000/98000` for pilot, `89000/99000` for A and `90000/100000` for B. Each start adds its sample index to both bases. Run B reverses the configuration order. There is no allocation RNG. All 14 focused tests passed. The full application and catalog-wide gates were outside this isolated research change. [Run receipts, compact witnesses and replays](evidence/model-c/diverse-measurements.json)
