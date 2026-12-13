# Model C successive decision branching

This study compares two ways to spend a bounded native gameplay budget: explore more independent starts, or explore a small family of alternative decisions within some starts. The [predeclared hypotheses](evidence/model-c/successive-hypotheses.md) precede the pilot. The [measurement receipt](evidence/model-c/successive-measurements.json) preserves roots, lineage, costs, outcomes and selected replay witnesses.

## Design

Both arms use the established Both population and fixed opponent from [extended gameplay](MODEL_C_EXTENDED_GAMEPLAY.md). They play ordinary two-seat, 20-life games with seven-card opening hands and no mulligans from the retained [populations](evidence/model-c/interaction-populations.json). The unchanged `EXTENDED` policy samples affordable native offers, with the existing bounded response completions. The experiment caps each path at 20 player turns or 960 submissions from the initial start. Decks, boundaries and engine and policy seeds are shared across common starts.

Fresh play runs each start once. The branching arm probes alternate roots, beginning on numbered turn five. It reuses the one-in-four opportunity probe and at most six alternative proposals per sampled window. Native validation gates the original and alternative submissions. The probe considers casts, nonmana activations, selected target changes, and supported combat choices. A land play, mana ability, same-name copy swap or unsupported completion does not create a split. It can still occur in ordinary gameplay. Both children retain their native prefix and the policy stream after the original draw. A separate allocation coin grants one child an extra probe, starting no earlier than the following turn. Probing ends after turn 16. A root yields at most two splits and three endpoints. Both choices are followed through the same horizon. The all-original path stays available for comparison with fresh play. The allocator sees no future evidence and assigns no strategic priorities.

A completed contribution uses a native production transaction for Dragon Fodder or Goblin Instigator, the corresponding isolated Goblin token-entry batch, and distinct Impact Tremors trigger IDs with one opposing damage on each resolution. IDs link each payoff trigger to its resolution. The batch and trigger multiplicity support the link without matching individual simultaneous tokens to individual triggers. The Instigator measure tracks its token rather than also counting its own creature entry. The measure leaves other useful relationships and ambiguous transactions outside its count. The closing measure records actual native player losses and contributing damage sources on the terminal transaction. A source on a multi-source final transaction is evidence of participation in closing. These observations are retrospective.

## Decision coverage

The opt-in expanded sampler now handles a native `ReorderLibraryDecision` of up to 12 distinct cards. It permutes only the listed IDs and submits an `OrderedResponse` to Argentum. This samples orders without materializing permutations. Controls exercise the real Goblin Recruiter search, verify distinct top-card orders through native processing, and check that the reference policy still stops on the prompt. The new completion is separate from the allocation experiment, which uses the unchanged policy in both arms.

PR #116's payment receipt records Goblin Motivator advertised as affordable with a null auto-tap preview at seed `232004`. The isolated control creates the same payment shape with no lands or mana floating and a native Skirk Prospector available. The application constructed the same unmodified native cast as the offer. It rejected with “Not enough mana to auto-pay”. An explicit native activation with Goblin Piker as the sacrifice put red mana into the pool, after which the same cast succeeded and spent one red. Argentum's affordability check includes discrete mana-producing actions. The auto-payment solver avoids silently paying sacrifice costs. A plain cast offer does not encode the additional sequencing and sacrificed object. The study leaves both the sampler's fallible submission and the native payment behavior explicit. Automatically sacrificing a creature would hide a meaningful resource choice. [PR #116 evidence](MODEL_C_PRESSURE_RESPONSE.md)

## Results

The first 3,000-submission pilot yielded two successive roots and one branch-only contributing root. Because the family finishes once started, the pilot used 3,009 fresh submissions and 4,236 successive submissions. That supported a 15,000-submission target per main batch and arm. The table reports actual work. The second batch reverses variant order. Timings exclude catalog construction, console serialization and the separately replayed witnesses.

| Seed batch | Method | Native submissions | Wall time | Independent starts / paths | Starts with a completed chain | Native opponent losses |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| 241000 | Fresh | 15,203 | 9.60 s | 30 / 30 | 7 | 0 |
| 241000 | Successive | 15,409 | 9.97 s | 18 / 36 | 8 | 0 |
| 242000 | Fresh | 15,335 | 9.08 s | 30 / 30 | 7 | 0 |
| 242000 | Successive | 15,001 | 9.49 s | 17 / 35 | 5 | 0 |

The budgets produced 14 fresh and 13 successive contributing roots. At the shorter completed runtime per batch, keeping only whole families through that cutoff gave the same contribution counts, with 16 successive roots in each batch. This comparison uses one timed run per cell and startup and JIT differences can influence wall time. Total main time was 18.67 s fresh and 19.46 s successive. Both found the same two chain types. Successive branching raised the number of contributing **paths** from 14 to 16 and recorded 25 completed chain occurrences versus 20 fresh. Some occurrences share history. The root counts are the more appropriate coverage comparison. Per 10,000 submissions, fresh and successive found 4.6 and 4.3 contributing roots.

Within the 35 matched starts, all original endpoints agreed with fresh sampling. The ordinary leaves contributed in seven starts. Branching raised that to thirteen. In five of the six additional roots, only the second alternative leaf had the chain. One root obtained its additional evidence from the first split. Fresh spent the freed budget on 25 other openings that supplied seven additional contributing histories. This distinguishes evidence gained at the same starting situations from evidence obtained by spending that budget on other starts.

The 36 splits included 15 cast, 13 attacker, six activation, one blocker and one ability-target comparison. The receipt records 23 distinct coarse label pairs, with differences in immediate expenditure, damage or zone movement in 21 comparisons. The label count merges physical copies and may merge different target sets. The second split was reached in 18 starts. Successive branching avoided 5,991 native prefix submissions compared with replaying all its leaves from scratch. The 141 eligible probe windows took 7.2 ms including 72 validations. Fork creation, RNG reconstruction and prefix copying took another 2.7 ms. Enumeration and processing took 7.63 s and 11.55 s in the successive arm, versus 7.29 s and 11.08 s fresh. This budget comparison includes running the extra paths. It excludes the separate replay audit.

Five fresh paths and six successive paths stopped on unsupported combat damage assignments. The remaining paths reached the horizon or a native terminal state. In each arm one endpoint was a focal life-zero loss from the same starting seed and original path. There were no native opponent losses, native payment rejections or action-cap stops in the main workload. The study leaves closing yield unresolved. The lack of opponent losses within 20 turns does not constrain what longer or different gameplay can reach.

### Replayable alternatives

- At seed `241000/251000`, the first split compared attacking with Spark Elemental against declaring no attackers after 95 submissions. In the attack branch, the next split compared spending two mana on Goblin Instigator with passing after 141 submissions. Passing preserved those resources in that transaction. The resulting suffix later cast Impact Tremors and completed two Instigator-token chains on turn 17. The other two leaves recorded neither chain. Later sampled choices supplied the cards and effects.
- At seed `242004/252004`, the opponent cast Goblin Piker or passed after 128 shared submissions. The cast branch later compared passing against sacrificing Mogg Fanatic after 187 submissions. The sacrifice was immediate. The ordinary leaf lost to native combat on turn 19, while the sacrifice leaf reached the horizon and recorded Tremors damage tied to native triggers `e65` and `e71` from Instigator token entries. The first-pass branch also survived to the horizon without the completed chain. These are different reachable outcomes from shared states and include decisions after each intervention.

Eleven selected traces replayed from the native start and matched every native outcome, event and final state digest. The audit also compared their all-original paths against uninterrupted gameplay. Replay and serialization took 2.43 s and produced 5.23 MB in memory. The retained receipt is about 79 KB and stores compact per-root outcomes and witness excerpts with exact seeds and lineage.

## Recommendations

- **Model A.** Keep payment availability, exact cost choices and successful native payment distinct. Verify any future affordance change against the explicit activation followed by cast, including situations where an alternative victim or keeping the creature matters.
- **Model B.** The established producer and payoff bindings were sufficient to choose this workload. Structural possibility leaves ordering, completion and conversion into damage or closure to contextual evidence. No new discovery gap required implementation.
- **Model C.** Use fresh starts for broad discovery and reserve a bounded successive comparison for a specific sequencing or contested-resource question. The extra splits explained reachable outcomes in the same histories, while the broader fresh allocation covered slightly more independent contributing roots at similar work. If closing discovery is the next priority, first choose a horizon or workload with native closes in pilot runs.

## Reproduction

Application main `a70cd2217cf26ea41b6d0a4c61714e7fbcfa9554`, measured source `93961c54350b0a0e87459ff6a8e5d136b1109f91`, and clean Argentum app-stable `67524460605edf4fc8113f1588b886f911480449`. The seed ranges start at `240000` for the pilot and `241000` and `242000` for the main batches. Policy seeds add 10,000 and allocation seeds add 20,000 to each engine seed. Run from the application root with JDK 25. The receipt was measured with Temurin 25.0.4.1+1-LTS on Windows 11 build 26300 amd64, Intel i5-9500, four visible JVM processors and a 2 GiB test heap cap.

```powershell
$env:MODEL_C_SUCCESSIVE_PILOT='1'
.\dev.ps1 test --offline --tests '*SuccessiveBranchingTest'
Remove-Item Env:MODEL_C_SUCCESSIVE_PILOT

.\dev.ps1 test --offline --tests '*SuccessiveBranchingTest' --tests '*ExplorationDecisionCoverageTest' --tests '*NativeGameplayTest'
Get-ChildItem build/test-results/test/TEST-*.xml |
    Select-String -Pattern 'MODEL_C_(SUCCESSIVE|COVERAGE)_'
```

The pilot test passed. The final command passed 20 tests including both coverage controls and 17 existing native gameplay tests. Diff and evidence-consistency checks passed. Full application and catalog gates were unexecuted because the changes are confined to opt-in sampling, an optional probe boundary and research fixtures.
