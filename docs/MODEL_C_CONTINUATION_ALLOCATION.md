# Model C continuation budget allocation

This study compares fresh starting positions with deeper continuations at the same wall budget. It reuses the eight- and 20-turn horizons and the Neither and Both populations from [extended gameplay](MODEL_C_EXTENDED_GAMEPLAY.md). Both includes Impact Tremors and Goblin Instigator. Neither uses Goblin Oriflamme and Goblin Piker in those slots. The fixed opponent, ordered slots, 20 starting life, seven opening cards and lack of mulligans carry over. All runs use the existing `EXTENDED` gameplay variant and the same native choices and stopping conditions.

## A live checkpoint

The runner pauses at the ordinary short turn boundary, after any pending native decision has been handled. A single-use in-memory cursor carries the initial position and events, current native state and engine RNG, live policy RNG, action count, accumulated observations, and optional native submission stream. Continuation raises the horizon measured from the original start. It consumes the original 960-action allowance and the same wall deadline. It neither reinitializes the game nor replays the prefix to continue. Up to eight cursors are held together in the measured allocation runs. The original variants and uninterrupted requests remain available independently.

The focused equivalence test runs a native path uninterrupted and in two segments, with another game interleaved before resuming. It compares every recorded submission and event, the resulting state and digest, the engine RNG, the next policy RNG value, accumulated observations and total submissions. It exercises both a path that ends at 20 turns and a path whose cumulative action allowance expires after the checkpoint. Selected traces replay from the original native start and record how many submissions precede the checkpoint.

## Allocation

| Approach | Spending rule |
| --- | --- |
| Fixed short | Start the next independent game when the current game stops at eight turns or earlier. |
| Fixed long | Start the next game when the current one stops at 20 turns or earlier. |
| Random continuation | In groups of eight starts, reach the short boundary and draw up to two eligible checkpoints uniformly without replacement. Continue those to the long boundary or an earlier stop. |
| Visible creatures | Use the same quota. When possible, draw one checkpoint where seat 1 publicly controls at least two creatures. Fill the other slot from all remaining eligible checkpoints, regardless of creature count. |

The allocator has a separately seeded random stream. Each group uses one shuffled ordering. The visible rule takes the first matching checkpoint and fills the open slot from the same ordering after removing the preferred choice. The open slot gives nonmatching checkpoints a chance, with conditional probabilities affected by reuse of the ordering. The preferential choice consults only the public creature count at the checkpoint. It uses no card names, hands, library order or subsequent outcomes. Terminal, unsupported, and action-capped starts are ineligible for continuation. The quota is scaled down for a partial final group. A deadline can cut preparation or a suffix, and the report distinguishes selected checkpoints from attempted continuations. Short endpoints in mixed runs are intentional observations. The report’s final-horizon life frequencies use only trajectories that reach the requested final horizon.

The pilot sizes the 25% quota around the earlier four-fold short/long cost gap and checks the prevalence of the visible criterion. Timed comparisons collect compact rows with detailed traces disabled for all approaches. Budget includes native execution, selection, cursor management, checkpoint observations and report counters. Catalog load and JSON output are outside batch wall time. Fixed-count audits retain a few detailed replays and run the same Both seed prefixes uninterrupted to 20 turns. These show what unselected starts would have yielded under the same gameplay policy, up to the same stopping limits. The audit runs are separate from the equal-time comparison.


## What the same wall budget bought

The table pools two populations and two seed ranges, with about 24 seconds per approach. Every start in each timed cell had a distinct ordered opening-hand pair. Starts include any final time-cut; each approach had four. No native submission was rejected.

| Approach | Starts | 8-turn endpoints | 20-turn endpoints | Native terminal / unsupported | Both cast/damage clues |
| --- | ---: | ---: | ---: | ---: | ---: |
| Fixed short | 364 | 357 | 0 | 0 / 3 | 4 |
| Fixed long | 90 | 0 | 73 | 4 / 9 | 23 |
| Random continuation | 221 | 164 | 44 | 1 / 8 | 14 |
| Visible creatures | 223 | 166 | 45 | 1 / 7 | 15 |

Random continuation covered 2.46 times as many starts as fixed long and reached 44 of its 73 long endpoints. It exposed 14 Both trajectories with the Instigator-cast/Tremors-damage clue, including 11 that first showed it after the checkpoint. Fixed short observed four clues. Fixed long observed 23 and led in terminal results. Tremors damage events in Both were 16, 122, 77 and 79 in table order. All approaches produced seven native action kinds. The two mixed approaches and fixed long all reached the 37 native event kinds, two more than fixed short, from player-loss and game-end events. Evidence coverage moves with the sampled depth distribution.

Visible selection shifted **9 of 52** random continuations meeting the threshold to **17 of 51** framed continuations. Just 21 eligible checkpoints met the rule in each timed policy. The visible rule produced one more long endpoint and one more screening clue. Both A cells had six random versus seven visible clues, while B had eight in each. This comparison supports enrichment for the stated public creature count. It gives little evidence that the rule improves the evidence yield.

Among 20-turn endpoints, Both left seat 2 with less mean life than Neither in both seed ranges for fixed long and both mixed approaches. The magnitude changed substantially. For random continuation the differences were 0.73 life in A and 5.80 in B, with only 10–12 long endpoints per configuration and seed range. The mixed approaches add a checkpoint selection condition to this horizon observation. These results leave comparative deck effectiveness unresolved.

The timed approaches accepted 65,318, 43,721, 55,888 and 56,172 native transactions in table order. Enumeration took 9.60–9.84 seconds per approach and processing took 13.56–14.13 seconds. Recorded group bookkeeping, including the public-state check and prefix observations, took 6.13 ms for Random and 4.43 ms for Visible across their four cells. Cursor retention and the rest of the experiment run inside the same wall budget. The timed runs performed no detailed trace replay. Mixed runs held at most eight cursors, and their summed JVM heap-pool peaks were 578–580 MiB. The fixed runs ranged from 483 to 580 MiB, including the catalog. Separate heap pool peaks can come from different moments and exclude native process memory. Timed JSON receipts used about 14–42 kB per cell. The shared catalog took 21.63 s to load before the matrix.



## What the allocator missed

The full-depth audit followed the same 48 Both starts. Forty-six reached eligible checkpoints. Each mixed policy continued 12 and all 24 resumed rows matched the corresponding uninterrupted rows, including the stop, life totals, native event count and card participation.

| Allocation | New cast/damage clues seen after checkpoint | New clues left in unselected starts | Native terminal seen / left in unselected starts |
| --- | ---: | ---: | ---: |
| Random continuation | 6 | 16 | 1 / 1 |
| Visible creatures | 6 | 16 | 1 / 1 |

Selection changed individual paths. In B, the visible rule continued sample 18 (engine/policy `51018/61018`) while random continued sample 15 (`51015/61015`). Each continuation added a screening clue. Of the 16 missed clues, 15 were below the threshold for Random and all 16 were below it for Visible. The bounded audit is a comparison of observed same-policy paths.

Native witnesses show both sides of that trade. Neither allocator continued `50003/60003`, which had one seat-1 creature at the checkpoint. The uninterrupted trace reached turn 15, when Goblin Instigator `e6` made a token `e64` and two separate Impact Tremors abilities eventually dealt damage. Both allocators continued `51000/61000` despite zero seat-1 creatures at its checkpoint. On turn 16 it independently produced the Instigator `e18`, Goblin Token `e62` and two Tremors damage events. Neither allocator continued `50002/60002`, whose uninterrupted run reached a native seat-2 win on turn 19. Both captured the audit B terminal at `51016/61016`. Cases selected by both policies use identical gameplay seeds and count once as independent reachability witnesses.

The audit retained 29 native replays. Replay checks took 3.61 seconds across six separate audit batches and were included in those batches' wall times. Timed exploration used no prefix re-execution. [Measurements, paired checks, and native interaction and terminal witnesses](evidence/model-c/allocation-measurements.json)

## Next increment

Keep random continuation as a reference when the question needs both breadth and depth. Fixed long yielded more late evidence here, and fixed short covered more starting conditions. Compare a second continuation quota at equal wall time with the same bounded full-depth audit to establish how much terminal and interaction coverage changes. A public criterion can alter the mix of boards without improving the outcome yield. Test a new criterion only when an observed checkpoint feature gives a concrete reason to expect better coverage, and retain an unrestricted lane to observe the misses.


## Reproduction

Application main was verified locally and remotely at `21c0a4a8d790c527863a1e7d5caa3ef88d7ab672`. Local and remote Argentum `app-stable` were `67524460605edf4fc8113f1588b886f911480449`. The measured application code was `81b10a27999e6b2a7fb16855e6aef037c9ae41b6`. Packaged receipts carry `+dirty` for documentation and experiment scripts outside that code commit. Runs used Windows 11 26H2 x64, Temurin 25.0.4.1+1, an Intel Core i5-9500, a 1 GiB heap and four visible JVM processors.

Timed cells use six seconds each and two independent ranges with engine/policy/allocator starting seeds `50000/60000/70000` and `51000/61000/71000`. The pilot uses `52000/62000/72000`. Engine and policy seeds increment once per independent start. Selection uses an independent stream sampled across groups. Policy order rotates across timed population and seed pairs. The reference audit uses the same first 24 Both starts in each range and a 45-second cap per run. The pilot reached all 16 endpoints in each lane. Long took 7.93 measured seconds, short 2.67, and the mixed lanes 2.64–2.66 with one quarter continued. The pilot started during focused verification and mixed lanes were later in the JVM warm-up order. The matrix uses the pilot to choose scope, and supplies the performance comparison. Three of 16 pilot checkpoints met the visible rule.

From the application root with JDK 25 and PowerShell 7:

```powershell
.\dev.ps1 installDist --offline ':assistant:test' --tests '*NativeGameplayTest'
.\docs\evidence\model-c\measure-allocation.ps1 -Phase pilot
.\docs\evidence\model-c\measure-allocation.ps1 -Phase matrix -Seconds 6 -AuditSamples 24
node docs/evidence/model-c/inspect-allocation.cjs
```

Use a fresh `-OutputRoot` to rerun existing results and pass that directory to the reader. Selected native traces are evidence of reachability. The compact screening count only asks whether Instigator was cast and Tremors dealt damage in the same trajectory, so it can nominate unrelated effects for inspection. The reader reuses the prior evidence rule that binds isolated creature and token arrivals to separate native ability IDs and their damage. Configuration distributions remain conditional on the measured horizon, policy and coverage.

All nine focused tests passed. Earlier variants and source controls retained their existing results. Importing the prior witness reader left its PR #103 receipt identical after newline normalization. No production discovery, engine or UI changes were needed. The full application, engine and catalog suites were outside focused verification.
