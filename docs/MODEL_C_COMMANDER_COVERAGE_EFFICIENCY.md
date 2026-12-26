# Model C Commander coverage efficiency

Use ordinary starts to measure opportunity and conversion, then use breadth-first branching to find conditional alternatives. Reserve longer continuations for questions that need a downstream resolution. Breadth improved payment and linked objective coverage at exactly matched native work in both fresh populations. Its execution-time lead varied by population, and reserving the full audit cost favored ordinary sampling in this run.

## Comparison

The comparison reuses the Goblin Piker baseline, Phyrexian Ghoul outlet and Vengeful Bloodwitch payoff with passive and combat-resistance conditions. Each of two fresh seed populations begins with ten ordinary games per deck and condition, paired across allocations. Each integrated run spends additional native submissions branching from those games. An independent ordinary run spends the same total number of submissions, including the integrated run's diagnostic submissions. The diagnostic choices never enter the ordinary policy.

Adaptive uses the PR #141 root selection and continuation order. Breadth can select up to twelve roots against adaptive's eight and schedules shorter live continuations first, with a 36-submission cap per lane against adaptive's 144. Both use the same native decision families and initial root ordering. This comparison tests the allocation as a package. Its timing and depth measurements can locate returns within a run, while the individual effects of root count, scheduling and cap remain confounded.

The three-way native and elapsed comparisons use the smallest available budget in each matched cell. They credit only evidence from completed units within that budget, one ordinary trajectory or one explored root. A zero-credit tail can still contain partial work. Execution time includes game setup, enumeration, native submissions, discovery and observation. Replay is measured after both execution arms. A conservative elapsed sensitivity check reserves the full branch audit cost before crediting any integrated execution in the common budget. The order of the two allocation runs is reversed in the second population. Machine load, JVM warmup and the granularity of completed units limit the precision of the elapsed comparison.

Each branch audit starts with the recorded deck, condition and engine seed. Branches share a replay edge only if the full recorded step agrees. Every shared edge is submitted through native execution and checked against its recorded outcome and events. Every fork and endpoint checks its own expected digest. The conventional replay-attempt counter is the sum of the full witness lengths and gives the exact native work that separate replay would require. Replay times measure the shared implementation.

## Coverage and computational cost

Each entry shows distinct executed payment keys / linked objective keys, summed across cells. The receipt retains exact native pairs as well as three-way cutoffs, since breadth can finish with unused continuation capacity.

| Matched budget | Ordinary | Adaptive | Breadth |
| --- | ---: | ---: | ---: |
| Common native budget | 309 / 60 | 334 / 64 | 355 / 72 |
| Common execution time | 292 / 59 | 287 / 46 | 328 / 65 |
| Common time with full branch audit reserved | 323 / 64 | 182 / 26 | 189 / 25 |

The common native cutoffs sum to 99,913 attempted submissions and credit 97,900 ordinary, 98,645 adaptive and 99,913 breadth submissions. The execution-time cutoffs sum to 74.65 seconds, with 73.22, 72.58 and 74.30 seconds credited in the same order. At each allocation's exact native budget, adaptive's payment / linked differences from its own ordinary reference were −2 / +3 in the first population and +14 / −2 in the second. Breadth's were +13 / +10 and +28 / +2. At common execution time, breadth moved from +35 / +11 to +1 / −5 versus ordinary across the two populations. Ordinary play ran after integrated execution in each trial, leaving a possible warmup advantage. The receipt keeps both independently timed ordinary trials for inspection.

At the common native cutoff, breadth reached 102 payment and 30 linked keys absent from ordinary, which reached 56 payment and 18 linked keys absent from breadth. Ordinary reached more linked reuse of produced tokens, 13 keys against 11 for breadth and 10 for adaptive. Breadth found 22 competing-outlet keys, ordinary 20 and adaptive 19. Both kinds of evidence matter when a creature could be spent another way.

| Additional work beyond the original 120 starts | Submissions | New payment keys | New linked keys |
| --- | ---: | ---: | ---: |
| Ordinary, 30 more starts | 18,097 | 71 | 22 |
| Adaptive, 96 roots across 71 cell-games | 18,661 | 83 | 23 |
| Breadth, 144 roots across 95 cell-games | 16,077 | 103 | 30 |

The adaptive and breadth roots produced 406 and 575 paths. The incremental returns were about 4.4 and 6.4 payment keys per thousand branch submissions, compared with 3.9 per thousand submissions from added ordinary starts. The corresponding linked returns were 1.2, 1.9 and 1.2. Beyond the completed-root cut at half the branch budget, adaptive added 40 more payment keys and 17 more linked keys. Breadth added 47 and 20. This shows a smaller late payment increment for breadth and continued linked discoveries. The original pool and root order affect those increments. Six of adaptive's 23 additional linked keys first appeared more than 36 submissions after a natural root. Breadth's 30 all appeared within 36. This supports keeping a depth option when the question is downstream realization. Against the larger PR #141 receipt, the new branch keys included 16 adaptive and 21 breadth links absent from both earlier arms. Additional ordinary starts also supplied 16 previously unseen links. These mostly extend the set of payers, outlets and responders observed in already supported mechanics.

| Wall seconds, summed across both populations | Adaptive | Breadth |
| --- | ---: | ---: |
| Broad gameplay and diagnostics | 70.40 | 60.56 |
| Broad legal enumeration, within broad total | 32.31 | 28.21 |
| Broad observation, within broad total | 1.60 | 1.20 |
| Native opening probes, within broad observation | 0.85 | 0.74 |
| Opportunity discovery, within broad total | 0.06 | 0.04 |
| Branching and continuation | 20.48 | 18.55 |
| Branch enumeration / observation, within branch total | 7.07 / 0.17 | 5.44 / 0.11 |
| Independent ordinary reference execution | 80.23 | 71.47 |
| Reference enumeration / observation, within reference total | 37.62 / 0.71 | 33.88 / 0.54 |
| Shared branch replay | 23.57 | 28.40 |

Each allocation's broad phase used 83,261 gameplay submissions and 575 diagnostic probes. Most measured overhead came from gameplay and replay. Discovery and timed observation were small in this comparison. Separate branch replay would require 437,954 native submissions. Shared replay used 106,971, a 75.6% reduction across 981 branch paths. This is a measured submission reduction. The 51.97 seconds of shared replay have no paired unshared wall-time measurement. Breadth spent more audit work because it retained more roots and paths. The four measured trials accounted for 373.7 seconds of the 412.5-second coverage test suite. The remainder includes catalog setup, CLI serialization and test processing, which the per-arm gameplay timers exclude.

## Stability and construction

| Engine seed base and condition | Ordinary broad games | Native quote and actual payment, respectively | Linked objective |
| --- | ---: | ---: | ---: |
| 571000 passive | 30 | 27 and 27 | 8 |
| 571000 resistance | 30 | 21 and 21 | 5 |
| 581000 passive | 30 | 20 and 20 | 7 |
| 581000 resistance | 30 | 25 and 25 | 12 |

Each slot appeared in hand in 12 of its 40 original games. Piker and Ghoul were offered in eight each and Bloodwitch in eleven. Each established in three games. Across the 120 starts, all 93 games with a scoped quote made at least one tracked payment and 32 had a linked objective. Those game-level counts do not establish conversion of every offered payment. Linked objective incidence and pressure direction changed across seed populations. No pressure effect or terminal advantage was stable enough to assign to a substitution. Nine original trajectories ended with opponent life reaching zero. Six came from the first population's passive cells and three from the second population's resistance cells, equally distributed across the three configurations in each case.

- **Piker provided a spendable body.** In resistant seed 571005, a branch established it and resolved a Vampiric Rites payment with no linked objective in scope. The receipt retains this as an alternative use of the baseline slot.
- **Ghoul added a usable outlet.** Under resistance at seed 581006, both allocations reached Ghoul paying Bloodghast, a Goblin token, or itself. A downstream option also paid Diregraf Ghoul. These payments show flexibility and repeated realization of the outlet in that context. They supplied no linked measured objective in the retained slot witnesses. The study leaves combat value and the opportunity cost of spending each body open.
- **Bloodwitch supplied a distinct payoff for spending a different creature.** At resistant seed 571005, from checkpoint 624, adaptive linked a Nantuko Husk self-payment at submission 637 to one opponent life loss at 639, with exact trigger linkage and resolution-grade inference on the objective. Breadth reached the same payment boundary and left the response unresolved at its cutoff. Both allocations also linked a Vampiric Rites payment of Bloodwitch itself to a drain. Passive adaptive linked that self-payment from a separate natural root. The expanded ordinary reference independently found Bloodwitch drain from Viscera Seer payments of Bloodghast, Gravecrawler and Seer itself, routes missed by directed exploration. The second population's conditional paths supplied no slot-linked Bloodwitch drain.

Neither new allocation yields a stable construction ordering. The breadth run recovered more general payment choices consistently at matched native work, and particular follow-through benefited from deeper continuation. Card access, establishment, available partners and the sampled downstream decisions still govern which slot differences can be explained. Smaller ordinary cohorts would have missed some complementary Bloodwitch routes, while ordinary play alone missed the conditional Husk example.

Original histories include 105 turn limits, nine native terminals, three unsupported face-up offers and three rejected cycling attempts. The selected ordinary references retain 114 turn limits, nine native terminals, 12 budget cuts, 12 unsupported face-up offers and three rejections. Adaptive retained 384 branch budget boundaries, 17 turn limits, two terminals, two rejections and one unsupported offer. Breadth retained 556 budget boundaries, ten turn limits, two terminals, six rejections and one unsupported offer. The receipt includes failure details. These are visibility limits, particularly for links whose resolution was still pending.

## Reproduction and evidence

Use a clean sibling Argentum checkout at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13` and application execution revision `b1851d8e23d598b7fa5b7b815b8aaba38e117214` with JDK 25. The [request](evidence/model-c/judith-coverage-efficiency-request.json) fixes the first seed bases and all settings. The test uses engine base 581000 and policy base 691000 for the second population. Each condition within a population shares the fixture's matched seeds.

```powershell
$env:MODEL_C_COVERAGE_EFFICIENCY = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*CommanderCoverageTest' --tests '*CommanderEvaluationTest' --tests '*NativeGameplayTest' --tests '*EvaluationAttributionTest' --tests '*CommanderSacrificeConversionTest'
node docs/evidence/model-c/summarize-coverage-efficiency.cjs build/test-results/test/TEST-dev.mtg.assistant.scenarios.CommanderCoverageTest.xml docs/evidence/model-c/judith-coverage-efficiency-receipt.json
```

The receipt preserves per-cell cutoffs and credited work, distinct keys, full allocation costs, population histories and exercised slot witnesses. Payment keys distinguish source, payer and activation target. Linked keys distinguish objective, outlet, payer and attributed responder. Competing-outlet keys describe quotes for the same physical payer. A quote records a native offer plus a representable completion. It is a weaker observation than executing the payment in the actual game. Counts of coverage keys are per cell. Across-cell totals are sums of those counts, so the same key can recur in multiple cells. Conditional branches and native echoes of shared prefixes carry no additional independent frequency weight.

The focused run reported 29 passing tests, including the fresh benchmark, shared replay corruption checks, deferred response attribution and Commander compatibility. Two historical opt-in experiment bodies returned early with their flags unset. The full application suite was outside this focused run. The receipt records the engine implementation digest and sampling policy. [Comparative receipt](evidence/model-c/judith-coverage-efficiency-receipt.json) · [PR #141 evidence](MODEL_C_COMMANDER_INTEGRATED_COVERAGE.md)
