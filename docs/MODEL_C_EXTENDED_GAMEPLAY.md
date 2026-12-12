# Model C extended gameplay and card interactions

The experiment asks whether ordinary native gameplay produces identifiable card interactions without guidance, and whether observations hold up across configurations, horizons and independent seeds. It uses the [native baseline](MODEL_C_NATIVE_GAMEPLAY.md) and the [efficiency and combat comparison](MODEL_C_EXPLORATION_EFFICIENCY.md).

## Populations and controls

Four ordered 28-slot seat-1 populations vary two three-slot substitutions. Each factor preserves mana cost and card type, but changes printed mechanics and combat stats where applicable. Goblin Oriflamme adds power to attackers, and Goblin Piker has one more power than Goblin Instigator. They are real comparison cards with their own consequences.

| Configuration | Enchantment slots | Creature slots |
| --- | --- | --- |
| Neither | Goblin Oriflamme | Goblin Piker |
| Tremors | Impact Tremors | Goblin Piker |
| Instigator | Goblin Oriflamme | Goblin Instigator |
| Both | Impact Tremors | Goblin Instigator |

All four share lands including Evolving Wilds, Mogg Fanatic for sacrifice, Spark Elemental for haste, trample and a sacrifice trigger, Dragon Fodder for a separate token source, and Goblin Arsonist for a targeted death trigger. The fixed opponent plays Mountains, Raging Goblin, Goblin Piker, Mogg Fanatic and Shock. The pilot opponent also had two Goblin Instigators. For the matrix those became a Raging Goblin and a Goblin Piker so that a Goblin Instigator cast in the compact record identifies seat 1. Exact slot order and both opponent populations are retained. These are simplified two-player populations, with 20 life, seven opening cards, and no mulligans or deck-construction validation. [Population fixtures](evidence/model-c/interaction-populations.json)

Goblin Instigator creates one Goblin token on entry. Impact Tremors triggers once for each creature that enters under its controller, including a later token. The focused control starts with the configured enchantment and two Mountains in play, casts the configured creature, and resolves native priority and triggers. The four branches validate opponent damage of **0 / 1 / 0 / 2** in table order, with one Goblin token in each Instigator branch. This is the controlled causal result. The randomized runs receive no preference for either card or any sequence. [Impact Tremors source and release notes](https://media.wizards.com/2024/downloads/FDN_Release_Notes_dPeeQG7XyE/EN_FDN%20Release%20Notes%2008282024.pdf#page=68) · [Goblin Instigator, M19 142](https://mtg.wtf/card/m19/142/Goblin-Instigator)

## Combat boundary

The opt-in `EXTENDED` variant keeps Combined's enumeration and trample handling and supports one ordinary attacker splitting regular damage across exactly two blockers. It enumerates full amounts from the native edge budget (1–32), keeps other single-edge defaults, filters submissions through native validation and samples the accepted responses uniformly. Multiple editable sources, more than two blockers, first-strike prompts, co-choosers and other graphs remain outside this new completion path. All previously published variant names and the default retain their sampling behavior.

The PR #102 paused Raging Goblin position at Shock seeds `10061/20061` verifies the two possible allocations of one damage. Each damages one 1-toughness blocker and leaves the other in play. The focused test checks native acceptance, both distinct survivors, the unchanged digest of the shared paused root, and replay from the original deck-origin position.

## Native interaction witness

In the pilot at engine/policy seeds `30001/40001`, turn 20, the native trace records Goblin Instigator `e17` entering under seat 1. Impact Tremors `e18` triggered as `e64`, and the Instigator triggered as `e65`. Resolving `e65` created Goblin Token `e66`. That entry produced a second Tremors trigger, `e67`. Both Tremors triggers resolved for one damage to seat 2. The two triggers resolve in stack order, token-triggered damage first. The same sequence recurred in the matrix at these seeds. In independent batch B, seeds `31011/41011` produced the pair on turn 10, with Instigator `e18`, token `e62` and Tremors abilities `e60` and `e63`. The batch B witness came from four selected reruns of already sampled trajectories, chosen retrospectively by co-occurrence and damage count. All four compact rows matched their original observations. These examples establish reachability in both seed ranges.



Two other traces separate card participation from a configuration label:

- Pilot seeds `30014/40014` resolved Dragon Fodder on turn 19. Goblin Tokens `e69` and `e70` entered in the same transaction. Separate Impact Tremors abilities resolved for one damage each. The creature slot is only one source of token-driven damage in this population.
- Instigator cell, batch A seeds `30020/40020`, produced a native seat-1 win on turn 19. The final two damage came from Goblin Token `e61`, which entered with Dragon Fodder on turn 9. Goblin Oriflamme `e12` entered on turn 13, and native combat recorded the attacking token at power two. Goblin Instigator also saw play in this trajectory. Assigning the terminal damage to Instigator from its presence in the population or cast record would misidentify the source. The trace shows one way to reach a win under these choices and leaves the outcome of alternate play open.


## What extending play revealed

The fixed matrix ran 384 starts per horizon across four populations and two seed ranges. All eight retained first traces shared the exact native short-run prefix with the corresponding long run. Wall time includes setup, selected replays and counters. Shared catalog load took 21.72 s and JSON output writing sits outside the batch clock.

| Horizon | Horizon stops / terminal / unsupported | Wall time | Enumeration / processing | Accepted native transactions | Event kinds |
| --- | ---: | ---: | ---: | ---: | ---: |
| 8 turns | 384 / 0 / 0 | 27.47 s | 10.86 / 14.65 s | 69,604 | 35 |
| 20 turns | 363 / 6 / 15 | 112.24 s | 43.36 / 62.28 s | 195,252 | 37 |

- At fixed starts, longer play cost **4.1×** the wall time for **2.8×** the accepted transactions. Throughput fell from about **2,534 to 1,740 transactions/s**. All trajectories in each fixed cell had distinct coarse endpoint projections. The rounded median base-10 path-choice indicator rose from 24 to 104, and the largest sampled offer-completion count rose from 14 to 81. The indicator multiplies local offer and selected-offer completion counts along a visited history. It does not count the legal tree. There were seven observed action kinds at both horizons. Native player-loss and game-end events supplied the two additional event kinds.
- On the same 96 Both starts at 20 turns, Combined completed 75 and Extended completed 90. Extended preserved all 75 already complete compact rows and recovered eight A and seven B endpoints. Across the full 20-turn matrix the 15 incomplete trajectories all stopped at native combat prompts. One retained example asks a Raging Goblin to assign one damage across **three** blockers. No matrix submission was rejected. None hit the per-trajectory action cap.
- In about ten measured seconds per population and horizon, Both started **161** short trajectories and **39** long ones. The short runs reached 159 horizon endpoints and the long runs reached 34, with three unsupported combat prompts. Despite the smaller number of starts, long runs recorded **82** Tremors damage events versus **15** and **16** Instigator-cast/Tremors-damage co-occurrences versus **2**. Co-occurrence provides candidates to inspect. The native witnesses establish specific sequences. Neither started 169 short and 38 long trajectories, reached 167 and 35 horizon endpoints, and recorded one long terminal outcome. Each timed pair includes its two final time cuts.

| Twenty-turn population (96 starts each) | Horizon stops / terminal / unsupported | Seat 2 mean life at horizon, A / B | Impact Tremors damage events, A / B |
| --- | ---: | ---: | ---: |
| Neither | 92 / 2 / 2 | 15.00 / 15.17 | 0 / 0 |
| Tremors | 94 / 1 / 1 | 13.94 / 14.38 | 87 / 61 |
| Instigator | 87 / 3 / 6 | 13.05 / 14.11 | 0 / 0 |
| Both | 90 / 0 / 6 | 12.70 / 13.20 | 106 / 89 |

The Both population recorded more Tremors damage events than the Tremors population in each batch. Across both batches, those events appeared in 54 Both trajectories and 55 Tremors trajectories. This measures observed repeat damage within this policy. It does not isolate the fraction caused by Instigator tokens. The Both population recorded 38 cast/damage co-occurrences at 20 turns (22 in A and 16 in B), up from one at eight turns. Independent 20-turn life-pair distributions shifted by 0.89 for Neither and 0.72 for Both in total variation. The Neither/Both contrasts were 0.56 and 0.70 within the two batches. Both had lower mean opponent life in each batch and no terminal win in either fixed run. Six other 20-turn trajectories ended in native seat-1 wins. These horizon distributions condition on reaching the horizon and are sensitive to unsupported combat, sample size and the replacements' independent mechanics.

The fixed matrix used 488–633 MiB of summed JVM heap-pool peaks, including the catalog and excluding native process memory. These separate pool peaks can come from different moments. Fixed reports ranged from 0.64 to 2.25 MB and kept 56 verified detailed replays and compact rows for every start. The matched Combined comparison replayed seven more traces. Raw reports can be regenerated. [Measurements, native witnesses and replay digests](evidence/model-c/interaction-measurements.json)

## Next increment

Compare allocating the same wall budget to more starts or to continuing a sampled subset of existing short runs. The long runs observed more interacting evidence in the same time but covered about one quarter as many starts. A continuation policy based on a visible board or trigger would alter which outcomes receive compute. Compare it against an explicit random continuation policy and track misses as well as hits.

Retain native trigger-to-entry provenance in compact observations only if the exact trace analysis becomes a repeated cost. Here, co-occurrence nominated cases and native object and ability identities distinguished the inputs. Treating co-occurrence as attribution would misidentify some token damage. Carrying only selected cause information could omit other productive sequences, so preserve the broad replayable evidence. The witnessed three-blocker prompt is a candidate for another bounded native completion if later workloads show it materially censors conclusions.

## Budgets and reproduction

The pre-change Combined pilot ran 20 starts at each horizon. It reached 19 eight-turn endpoints and 13 twenty-turn endpoints in 5.26 and 7.43 measured seconds, respectively. Combat prompted every incomplete stop. We used a 20-turn long horizon with 48 starts per population and seed range, then compared the Neither and Both cells at matched five-second budgets. A matched-count Combined long run for Both in each seed range isolates the additional combat coverage. The cap was 960 submissions per trajectory, and the fixed batches allowed up to 45 seconds. Short and long runs within a cell share engine and policy seeds, and are separate executions. Batch A starts at `30000/40000` and B at `31000/41000`; both seeds increment by sample index. Diverging histories can consume their random streams differently.

Application main was verified at `0042393dba9d5d79c4f5d39fba548cde7b57c7de` and Argentum `app-stable` at `67524460605edf4fc8113f1588b886f911480449` locally and on GitHub. Timed and fixed measurements used Temurin 25.0.4.1+1 on Windows 11 x64, an Intel Core i5-9500, four visible JVM processors and a 1 GiB heap. The pilot used the installed PR #102 build `3c42643a4a58dbc1f2c7e4ea70789335b94234d4`. Matrix and selected reruns used `f1031aa5286b0b499b12fcecf4429b8b4dc45de3+dirty`, with only documentation and experimental fixtures or scripts outside that code commit. Use a new output root to rerun an existing matrix. To reproduce pilot provenance, run its command using the PR #102 behavior before installing this increment. From the application root with JDK 25 and PowerShell 7:

```powershell
.\dev.ps1 installDist --offline ':assistant:test' --tests '*NativeGameplayTest'
.\docs\evidence\model-c\measure-interactions.ps1 -Phase matrix -LongTurns 20 -Samples 48 -Seconds 5
.\docs\evidence\model-c\measure-interactions.ps1 -Phase replay -LongTurns 20
node docs/evidence/model-c/inspect-interactions.cjs generated/model-c-interactions
```

The pilot uses the same script with `-Phase pilot -LongTurns 20`. The retrospective reader consumes the generated traces and compact rows after gameplay. It binds isolated Instigator and token arrivals to separate Impact Tremors trigger and resolution IDs. Its trajectory-level co-occurrence counts are a screening observation. Traces selected for inspection verify examples and cannot estimate chain frequency.

All seven focused Kotlin tests passed. This includes the five historical checks, the two-blocker branches and replay, and all four controlled creature-entry outcomes. Production discovery, the engine and the Explorer UI were outside the change scope. Full catalog, application and engine suites were outside this focused verification. The repository guidance now sets expectations for proportionate investigation, explains both Model C exploration spaces and balances foundational work with actual higher-level experiments. README describes current discovery and candidate browsing alongside bounded headless gameplay.
