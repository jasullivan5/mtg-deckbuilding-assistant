# Model C checkpoint branching

This experiment compares fresh 20-turn trajectories, one continuation from each randomly selected short checkpoint, and multiple futures from the same selected history. It reuses the Both and Neither populations, fixed opponent and `EXTENDED` gameplay policy from the [extended gameplay study](MODEL_C_EXTENDED_GAMEPLAY.md) and the unframed selection rule from the [continuation budget study](MODEL_C_CONTINUATION_ALLOCATION.md).

## Forking a native position

A fork begins with the same immutable Argentum state, including hidden zones, native RNG and any pending decision. It copies submitted-action count, accumulated observations, and the optional recorded submission prefix. A preserved-policy child reconstructs the original policy RNG by repeating its bounded RNG calls in a fresh RNG object. The recorder is used for branchable runs. No native prefix transactions are repeated for exploration. A reseeded child replaces only the policy stream for future choices. Native engine randomness begins from the same state in every child. Different future submissions may consume it differently. The allocation shuffle has its own seed and chooses which checkpoints receive compute.

The unchanged-child test compares submissions and native events, final state, engine RNG and the next policy RNG value with uninterrupted execution. It checks continued observation counts, a cumulative 230-submission cap, and an unchanged parent. A separately seeded sibling diverges after the recorded prefix, repeats with the same suffix seed, and leaves the earlier sibling intact. Native replay of retained traces begins at the original game start. Trace rows carry the initial engine and policy seeds, parent sample index, checkpoint submission count, branch ordinal and any replacement suffix policy seed.

## Controlled decision from sampled gameplay

The ordinary Shock trajectory with engine/policy seeds `10000/20000` reaches a Spark Elemental trample assignment on turn eight. The native board offers a split between its blocker and the defending player. The focused control uses the recorded prefix, forks the paused state, and submits each native-approved full allocation before resuming the same gameplay policy. It checks that the immediate native execution matches the first branch transaction and that the shared paused root keeps its digest and action budget.

The explicit submission consumes one native action and leaves the suffix policy RNG at its checkpoint state. This isolates the immediate choice. Later differences combine that intervention with subsequent sampled decisions. Comparative runs instead use unmodified and reseeded stochastic suffixes at fixed turn boundaries so the measured allocation rule requires no card-specific checkpoint.

| Damage to blocker / defender | Defending life immediately | Defending life at the 12-turn horizon |
| --- | ---: | ---: |
| 3 / 0 | 18 | 17 |
| 2 / 1 | 17 | 16 |
| 1 / 2 | 16 | 15 |

All three allocations were accepted and replayed from the same 188-submission prefix (`49a569eb6b0f259628966d55cd0ef1c6b13e860337b9f587c17269af01673339`). The test stdout records the distinct final state digests. This is a causal comparison of the immediate combat damage within one game history. The later life totals are three sampled futures.

## Experimental allocation

| Approach | Use of the wall budget |
| --- | --- |
| Fresh | Start a new 20-turn game when the previous game stops. |
| Single | In each group of eight fresh starts, run each to eight turns and choose up to two eligible checkpoints uniformly. Spend one 20-turn future on each chosen parent. |
| Branched | Use the same checkpoint selection rule. Spend one preserved-policy future and at least one independently reseeded policy future on each chosen parent while time remains. |

All starts retain their original 960-submission cap per future. Only the recorded suffix is executed per fork. The short checkpoints are deck-origin, settled turn stops with action budget remaining. Deadline checks occur between native transactions and can cut a final short prefix or suffix. Correlated rows share the same parent index. Report-wide action and event counters count executed prefix work once. Per-path observations retain their prefix history, which can recur across siblings. Counts of observed clues are deduplicated by parent.

A 16-start Both pilot with one, two, and three futures executed 4,216, 5,564, and 6,831 native submissions respectively. Two futures produced four complete pairs with distinct life totals. Three produced seven, at higher work per group. We used two futures for the matched matrix because the first extra future already exposed variation. The pilot wall times were 3.46, 4.49, and 4.44 seconds in one JVM. The order and warmup make this small pilot unsuitable for ranking elapsed costs by width.

## Matched wall budgets

Each approach received six seconds per population and seed batch, roughly 24 seconds total. Ordered opening-hand pairs were distinct within each cell. The table combines disjoint seed batches and populations. An endpoint refers to a completed horizon, with early terminal results counted separately.

| Approach | Starts | Paths | 8-turn endpoints | 20-turn endpoints (distinct parents) | Accepted / second | Terminal / unsupported / deadline | Both parents with interaction clue |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Fresh | 74 | 74 | 0 | 66 (66) | 1,548 | 1 / 3 / 4 | 25 |
| Single | 195 | 195 | 143 | 44 (44) | 2,080 | 0 / 4 / 4 | 7 |
| Branched | 136 | 168 | 98 | 61 (32) | 1,892 | 1 / 4 / 4 | 11 |

All 11 unsupported rows stopped at `CombatResolutionDecision`. No submission was rejected. Fresh and branched recorded 37 native event classes each. Single recorded 35. All three recorded seven submission classes and each cell had a distinct projected state for each path. These coarse counts have limited discriminatory value. Short paths already produce distinct states, and shared prefixes can yield unique endpoints through small differences.

Branched executed 45,402 native submissions and reused 5,740 prior submissions across 32 extra futures, an average of 179 per fork. Re-executing those prefixes would add about 13% to the measured submission count for those same paths. Fork bookkeeping took about 2.0 ms across the four cells. Enumeration took 9.73–9.74 seconds per approach and native processing took 13.84–13.94 seconds. Total throughput still depended on the depth mix. The shared-prefix count measures avoided work, and there was no timed replay-prefix comparator.

The benchmark used Windows 11 build 26300, an Intel i5-9500, and Temurin `25.0.4.1+1-LTS`, with a 1 GiB heap cap and four visible JVM processors. Maximum observed heap use was 498 MiB for fresh or single and 515 MiB for branched. These are sampled JVM readings, including shared catalog and heap activity in the same JVM. They do not isolate retained checkpoint size or process RSS. Compact timed receipts were 12–16 KB per fresh cell, 35–36 KB per single cell and 33–34 KB per branched cell. Traced audits were 0.90–1.36 MB each, with 0.41–0.54 seconds per audit in native trace replay. The timing matrix disables detailed traces and the audit measures them separately.

## What branching exposed

- In 28 of 29 sibling pairs that both reached the 20-turn horizon, the life pair differed. Battlefield sizes differed in 26. Three of the 32 pairs differed in stop reason. The comparison fixes the opening hands, deck order, and all play to the checkpoint. Later gameplay and engine-randomness consumption can differ, so these pairs show variation attributable to the suffix as a whole.
- The matched 24-start audits in both seed batches reproduced all 48 original trajectory rows, including all 12 chosen continuations. They retained and replayed 16 detailed traces. One exact pair from batch B shares 200 submissions. One child passed while its sibling activated red mana. At the horizon they ended with life pairs `5/16` and `12/13`. The reseeded sibling recorded Goblin Instigator entering on turn 14 and producing its Goblin token. Each arrival triggered the same Impact Tremors and each trigger dealt one damage. The original child had no co-occurrence of an Instigator cast and Tremors damage. The trace identifies the damage by the native ability and source IDs. The first priority decision alone does not explain the later difference.
- The interaction clue in the table is a screen for a Goblin Instigator cast and any Impact Tremors damage in the same path. In Both, six of the 11 branched parents showed it only in the reseeded child, split two and four across batches A and B. Fresh found the clue in 25 distinct parents, versus seven for single. Branching exposed additional futures within known histories. Fresh play found the same general kind of evidence across many more histories per unit of time. The table does not estimate interaction probabilities.
- Among original paths that reached the 20-turn horizon, Both minus Neither mean opposing life was −1.87 and −3.10 in the fresh batches, +0.86 and −0.66 under single continuation, and +0.23 and −1.38 under branching. These small, variable, horizon-conditioned comparisons use one row per parent. The two terminal results across all approaches are too few to support a terminal comparison. Neither case establishes deck effectiveness, and the search did not establish that branching makes a population effect easier to reproduce.

For the next increment, use one extra sibling when the question requires a shared-history contrast, and retain fresh trajectories when coverage across histories is the main goal. The combat control shows the value of enumerating a small set of native alternatives at one consequential prompt. A useful next test is whether sampling explicit alternatives at mechanically diverse prompts yields more attributable findings per second than reseeding a turn boundary. Retain uniformly selected checkpoints as a reference. A prompt-based rule will change which gameplay contexts receive exploration. Higher branch width, coverage of unsupported combat families, and broader configuration rankings remain open.

## Reproduction

Application base `4ff6ed3464519a17ec9c51749b5cd827c525c023`, measured runner `566450d751af5fc9d56845fcfa180d9a2f6a71ac`, Argentum `67524460605edf4fc8113f1588b886f911480449`. The packaged runner reported `+dirty` because the study files were still being written. The measured Kotlin source was committed. The timed experiment uses engine, policy, allocation, and suffix seed bases `65000/75000/85000/95000` and `66000/76000/86000/96000`. The pilot uses `67000/77000/87000/97000`. Fresh launches omit the allocation and suffix streams. Each extra child starts at `suffixSeed + 3 * parentIndex + branchOrdinal`.

From the application root with `JAVA_HOME` set to the local JDK 25 installation:

```powershell
.\dev.ps1 installDist --offline ':assistant:test' --tests '*NativeGameplayTest'
.\docs\evidence\model-c\measure-branching.ps1 -Phase pilot
.\docs\evidence\model-c\measure-branching.ps1 -Phase matrix -Seconds 6 -Branches 2 -AuditSamples 24
node docs/evidence/model-c/inspect-branching.cjs
```

All 10 focused tests passed. Fixed-count tests and audits establish deterministic behavior. The number of rows before a wall-clock boundary varies by machine and run. [Retained measurements, native event witnesses, seeds and raw report digests](evidence/model-c/branching-measurements.json) accompany the study. The script regenerates full trace reports in `generated/model-c-branching`.
