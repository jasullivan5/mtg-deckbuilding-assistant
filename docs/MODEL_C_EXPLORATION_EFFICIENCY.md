# Model C exploration efficiency and combat coverage

This increment compares four variants of the [native gameplay baseline](MODEL_C_NATIVE_GAMEPLAY.md). The reference remains the default. The population files, eight-player-turn horizon, per-trajectory cap of 360 submissions, native transaction boundary, and seeded offer policy are shared.

| Variant | Enumeration | Combat completion |
| --- | --- | --- |
| Reference | Native `FULL` | PR #101 responses |
| Efficiency | Native `ACTIONS_ONLY` | PR #101 responses |
| Coverage | Native `FULL` | Adds one bounded native trample split |
| Combined | Native `ACTIONS_ONLY` | Adds the same trample split |

## Native enumeration and priority

Argentum's `ACTIONS_ONLY` skips auto-tap previews and per-target pricing display tables where applicable. The engine still enumerates affordable actions and prices and validates the submitted action. An opt-in audit compares ordered native offers across modes, ignoring those two presentation fields. It checks actions, affordability, and completion metadata before choosing. The focused test compares both mode pairs' sampled actions, pending responses, events, intermediate states, final state digests, engine RNG, and the next policy RNG value. Both pairs exercise ordinary priority, stack responses, resolution, and pending decisions.

The separate audit across 32 seed-matched Shock and Bolt trajectories compared 5,791 windows, including 602 with a nonempty stack, without an offer mismatch. Argentum's `canAutoPassWithoutEnumerating` recommended passing in 2,700 windows. In 630 of those windows the enumerator exposed at least one other affordable choice, adding up to 940 activation and 83 cast offers. The helper establishes an AI or UI auto-pass verdict, which allows suppressing choices the baseline samples. The runner retains every native pass transaction and uses no shortcut that bypasses enumeration. The earlier 74% pass-only frequency measures prevalence after enumeration. It cannot establish avoidable cost.

## Bounded combat response

The coverage change supports a regular damage prompt with one two-edge trample split from a single attacker to its only blocker and the defending player. That source must have a native cap of 1–32 and both edited edges must belong to the acting chooser. Single-edge sources retain native amounts. The runner tries full-damage splits across the two offered edges and uses `ActionProcessor.validate` to find accepted responses. It samples those responses uniformly. It leaves native legality, trigger resolution, effects and events to the processor and preserves any execution rejection as a stop. First-strike prompts, two-chooser boards, multiple editable splits and other shapes remain unsupported. Native prevalidation failures are candidate exclusions, while `REJECTED` counts actual submissions.

PR #101's stopped Shock trajectory at seeds `10000/20000` supplies the control. The same paused Spark Elemental can divide its three damage as blocker/player **3/0, 2/1, or 1/2**. All three native submissions were accepted independently. The blocker took 3, 2, or 1 and the defending player's life fell from 18 to 18, 17, or 16. The native processor rejected 0/3. The focused test verified the paused root's digest after each branch and replayed the newly completed trajectory. Its prefix matched the reference until the unanswered prompt. The added decision uses one policy draw when multiple accepted responses exist, so histories after that prompt follow the coverage policy.


## Matched comparisons

Each fixed variant ran the same 384 starts across four deck/seed pairs. Each timed variant ran four separate five-second batches, about 20 seconds in total. Wall time includes trajectory setup, summaries, and requested replays. The timed runs had no detailed traces. Catalog load took 21.38 s in the shared matrix JVM and sits outside the timed batches.

| Variant | Fixed wall / enumerate / process (s) | Fixed accepted/s | Fixed horizon / unsupported | Timed starts | Timed accepted | Timed horizon / unsupported |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Reference | 25.00 / 9.90 / 14.04 | 2,812 | 364 / 20 | 337 | 61,457 | 317 / 16 |
| Efficiency | 24.57 / 9.73 / 13.88 | 2,862 | 364 / 20 | 348 | 63,433 | 326 / 18 |
| Coverage | 24.84 / 9.86 / 13.87 | 2,848 | 378 / 6 | 341 | 62,457 | 333 / 4 |
| Combined | 24.24 / 9.61 / 13.56 | 2,918 | 378 / 6 | 342 | 62,703 | 334 / 4 |

- **Efficiency preserved the observed paths.** All 384 fixed rows and retained traces matched their same-policy counterpart for each enumeration-mode pair. The overlapping timed rows also matched after excluding either run's final time-cut trajectory. The Reference replayed all eight detailed checkpoints from the corresponding historical seed prefixes. Fixed enumeration time fell 1.7% for Efficiency versus Reference and 2.5% for Combined versus Coverage. Efficiency was 7.1% faster to 4.4% slower across the individual fixed enumeration pairs. In the timed runs Efficiency added nine horizon endpoints, with one to five extra in each pair. Combined added one endpoint versus Coverage in aggregate, with changes from −4 to +2 across pairs. These are small local gains with timing variability. The 51,874 pass-only windows out of 69,862 in the fixed reference still went through native enumeration.
- **Combat coverage recovered evidence.** The fixed variants that sampled the new split recovered 14 previously incomplete trajectories, from 364 to 378 horizon endpoints, and preserved every previously completed trajectory's recorded row. The gain was three endpoints for each A pair and four for each B pair. Each resolved prompt offered three validator-approved assignments. All six remaining incomplete trajectories stopped at a combat prompt without a supported response. A retained example is Raging Goblin dividing one damage between two blockers. Combined produced 17 more horizon endpoints than Reference in the timed comparison. All submissions across the matrix were accepted, all deck runs remained nonterminal, and each timed batch cut one trajectory at the time boundary.
- **Diversity and variance.** All fixed variants observed seven action kinds, 35 event kinds and 92 distinct horizon life pairs pooled across configurations and seeds. The new combat events and resumed paths matter even when they reuse existing event kinds and life totals. For the fixed reference, the Shock/Bolt horizon life-pair distributions differed by 0.39 and 0.47 total variation in A and B. The reference’s independent seed batches differed by 0.51 for Shock and 0.60 for Bolt. With coverage those ranges remained about 0.39–0.46 and 0.51–0.60. The run recovered outcomes without resolving whether the observed configuration difference generalizes.
- **Memory and evidence.** Fixed runs used 486–550 MiB of summed JVM heap-pool peaks and 0.37–0.64 MB per raw report, with 40 replayed traces across the fixed matrix. The 96 compact rows occupied about 31–34 kB per fixed run. Timed runs used 540–549 MiB and 33–37 kB per report. The heap figure includes the loaded catalog, excludes native process memory and can combine peaks from different moments. Raw reports are generated on demand. [Compact measurements and paired checks](evidence/model-c/efficiency-measurements.json) · [Accepted and unsupported combat traces](evidence/model-c/efficiency-trace-excerpt.json)

## Next increment

Prioritize a native-validated split between two ordinary blockers. The retained Raging Goblin prompt shows where this variant still loses trajectories. Verify every assignment in a small control, then check whether those extra responses produce different surviving permanents at the same wall budget. The additional responses will change the policy's reachable paths and may change the mix of later prompts.

Keep the native fast enumeration mode opt-in and the reference reproducible. Before relying on a speedup, repeat timing on a workload with more payment-preview work. Pursue pass-only elision only if a native interface can certify there are no other affordable choices for this policy. The audited auto-pass helper would suppress both mana actions and spell responses.

## Reproduction and scope

The application base is `2bfdb45d047dc9ecb5049264ca9ba1221a5938d7`. The measured application code is `3c42643a4a58dbc1f2c7e4ea70789335b94234d4`. The local and remote engine were both `67524460605edf4fc8113f1588b886f911480449`. Runs used Windows 11 26H2 x64 on an Intel Core i5-9500 with six logical processors, Temurin 25.0.4.1+1, a 1 GiB Java heap and four visible JVM processors. Gameplay itself ran serially.

With JDK 25 configured, run from the application root in PowerShell 7. Pass a fresh `-OutputRoot` for a repeated matrix. The runner refuses to overwrite existing results.

```powershell
.\dev.ps1 installDist --offline ':assistant:test' --tests '*NativeGameplayTest'
.\docs\evidence\model-c\measure-efficiency.ps1 -Phase pilot
.\docs\evidence\model-c\measure-efficiency.ps1 -Phase matrix -Samples 96 -Seconds 5
```

The two configuration fixtures and starting seed pairs are from PR #101. Batch A starts at `10000/20000` and batch B at `11000/21000` for engine and policy, respectively. Both increment independently by sample index. The 16-sample pilot reached ordinary endpoints in roughly 1.6–2.3 s after the first run, so the study uses 96 samples and a separate five-second budget. Variant order rotates across the deck/seed pairs within a JVM. The fixed runs request one detailed trace and keep the first trace for each encountered special category. The five-second runs collect only aggregate and compact trajectory evidence. Both keep the same per-trajectory limits, and the five-second runs have an unreachable 10,000-sample ceiling on this hardware.

Optional `recordTrajectories` rows carry a sample's seeds, stopping turn and step, life, battlefield sizes, winner, submissions, event count, named cast cards, and named damage sources. The containing report supplies variants and exact populations. Detailed replayable traces carry native source identities. Without `variant`, the original offer and response behavior applies. Without `recordTrajectories`, no per-trajectory rows are retained.

All five focused tests passed, including the three original baseline tests. The engine, production discovery and UI were outside the change scope. Full catalog, application and engine suites were outside this focused verification run.
