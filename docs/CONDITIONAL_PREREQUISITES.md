# Conditional prerequisites and outcome selection

The verified application baseline is `460827e42fd37218f07c2138e62db18c28225279` with maintained Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. The prior quantity delivery's retained exports have identical application sources and an eligible Kenrith population of 20,143 physical cards.

## Baseline and scope

The retained native action trees contain 163 resolution existence declarations across 112 cards, 60 battlefield aggregate comparisons across 55 cards, and 41 zone-count comparisons across 40 cards. These comparisons include aggregates other than counts and right-hand expressions outside the supported fixed threshold. Another 80 intervening-if and 18 trigger-restriction declarations use existence. These are path counts with overlapping card populations. Some declarations occur in nested or deferred contexts.

Existence and fixed counts of the action controller's population provide one shared predicate family. It reuses the native zone and object filter while supporting draw, life changes, tokens, counters and movement. Optional choices and payments were more prevalent across native gates. They need distinct success or payment evidence, so this increment leaves that interpretation separate. Event-object characteristics, collection predicates, turn history and compound conditions remain governed by their existing interpreters or remain unresolved.

## Predicate, timing and branch

Action evidence retains the native condition path and the population's zone, operator, fixed threshold and source exclusion. For battlefield checks the population belongs to the action controller through control. Other supported zones use the controller's native zone membership. The complete filter stays in the retained native action, without duplicating the condition tree. Supported filters cover simple types, subtypes, colors and a matching battlefield controller restriction. Numeric aggregates, correlated filters and player rebinding remain unresolved.

The shared walk links the literal true and false branches to their existing facts and event outcomes. A sibling instruction stays outside the branch. Inherited requirements preserve nested context. A negated existence check means zero matching members. The same comparison machinery serves the earlier measured battlefield-count witness.

The checkpoint distinguishes activation, trigger detection, an intervening-if check at detection and at resolution, and the exact resolution instruction for `Gate.WhenCondition`. A value can change before the next checkpoint. The structural evidence describes the population and branch selection without evaluating a simulated game state. Argentum governs the observed truth, legal targets, optional decisions, payments and execution.

## Configured death response

A narrow case establishes compatibility with a distinct prerequisite. An independent card of the required subtype can already be in the ability controller's graveyard when the creature dies and remain there at resolution. The dying creature does not supply the witness. The projection applies only to a direct, untargeted draw or life gain to the ability controller with a simple positive subtype-existence intervening-if. Other trigger restrictions, attached sources, unresolved action branches, recipients and quantities keep their existing checks. The historical predefined projection keeps its original verdict.

## Native controls

- **Dragonfly Swarm and Walltop Sentries.** A Lesson in an opponent's graveyard produced no death trigger for either creature. A Lesson in the controller's graveyard produced the expected trigger. Exiling that graveyard with Tormod's Crypt left the trigger on the stack, and the follow-up check suppressed the draw or life gain. When the Lesson remained, the two scenarios observed one card drawn and two life gained respectively.
- **Scute Swarm.** The same landfall ability made an Insect with five lands and a copy at six. Returning the sixth land to hand with Boomerang before the ability resolved selected the Insect branch. The land-entry trigger and the population check occur at different checkpoints.
- **Fathom Fleet Boarder and Omnath, Locus of the Roil.** The structural tests preserve the Boarder's source exclusion in the zero-other-Pirates check. Omnath's existing counter placement remains outside the eight-land draw gate. Attendant of Vraska retains its battlefield witness at both checkpoints and remains unresolved in configured death discovery.

The native scenarios verify the stated transactions. The source and coverage records do not establish independent translation qualification.

## Coverage gained

The same Kenrith export gained 258 action-local population records across 239 physical cards and 253 actions. They bind 124 existence predicates, 77 battlefield count comparisons and 57 native zone count comparisons. The records include 124 resolution instructions, 89 intervening-if checks, 40 activation checks and five detection-only restrictions. Twenty-seven have an explicit false branch. These counts describe the scope of the new shared evidence. The earlier specialized battlefield-count anchor and existing conditional-cost and grant research had already interpreted some individual predicates.

The branches reference 123 distinct facts and 119 distinct event outcomes. The outcomes are 35 moves, 23 draws, 15 token creations, 15 life losses, 14 life gains, nine counter placements, seven damage instructions and one forced sacrifice. One outcome links to two prerequisite records. All 119 retain their original general outcome confidence. Only two have the independent prerequisite evidence needed by the configured death response projection. No previously unresolved outcome was newly rejected. Native branches, quantity checks and recipient checks outside this proof remain separate.

## Configured discovery and runtime

Both isolated launches used JDK 25, four active processors and the standard 1 GiB heap. The retained baseline build `491128e45aca64f263afa0dd77935041d95b9160` has identical implementation and test sources to the merged baseline. The compared configured population contained 20,137 eligible nonbasic cards. Response-only confirmations increased from 385 to 387 and all-mode confirmations from 3,193 to 3,195. The only changed cards were Dragonfly Swarm and Walltop Sentries. The response paths kept their existing identities and changed from unresolved to conditional compatibility. No incompatible result became a match.

| Kenrith configured query | First run, baseline → candidate | Repeat, baseline → candidate | Export bytes, baseline → candidate |
| --- | ---: | ---: | ---: |
| Responds | 19.466 → 19.518 s | 12.926 → 12.809 s | 13,422,985 → 13,422,955 |
| All modes | 14.770 → 14.706 s | 13.787 → 13.481 s | 15,880,436 → 15,880,406 |

The 30 common card/query inspections took 3–31 ms at baseline and 3–35 ms on the candidate. The largest used-heap checkpoint sample was 522,911 KiB at baseline and 548,668 KiB on the candidate. These GC-dependent samples do not establish peak memory.

## Verification

Application `92d4da02bb2bbe5076b7e048f464200a699b9d14` was tested against clean Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`.

- `dev.ps1 test :assistant:installDist` passed 1,039 tests across 151 suites and built the distribution. The first focused compile caught a native comparison-operator import error. The next run caught the Scute Swarm fixture's omission of the native token name suffix. The corrected focused run passed all seven tests. The production frontend build passed.
- All 18 predefined Discover comparisons preserved existing decisions, admissions, eligibility and historical assurance. The eligible populations were 7,728 for Judith, 4,308 for Krenko and 20,143 for Kenrith. Reports gained population evidence on 103 Judith actions, 44 Krenko actions and 253 Kenrith actions. Two Kenrith outcomes expose the conditional witness evidence. The full Kenrith predefined death report grew by 146,557 bytes.
- Fourteen historical configuration and composition replays preserved the effective populations and recorded qualification. The same-event Require replays changed only the two intended response components and preserved their composed findings. The prior token-response replay remained unchanged. The four contemporary PR #84 configured comparisons showed the intentional two-card change described above.
- The installed CLI produced a configured report byte-identical to the Explorer export and retained the selected Dragonfly Swarm prerequisite. Historical decoding reproduced the prior audit byte for byte and recovered all three applicable cross-card death observations.
- `bash scripts/verify.sh catalog` passed in current mode. The older frozen-engine fingerprints continue to differ. The strict historical-engine catalog rerun and the separate engine suites were outside this application verification.
- All 39 selected browser checks passed on the interpretation revision. Inspection of that capture exposed stale generic caution text next to the precise Lesson requirement. The presentation build `30f178193413273c4065b0fc4b495c7bb966c04d` corrected the wording and passed 44 focused Kotlin checks and a fresh live check. The targeted launch needed a PowerShell redirection correction and a browser test retry that waited for the response section before opening it. The final live test revision is `e2a961690d8b75f3d214cf74df06aa30981bbd58`. The full suite and catalog comparisons above were run on the interpretation revision. Browser specs outside the selected suites were unexecuted.

[Revision-bound verification receipt](evidence/conditional-prerequisite-verification.json) · [Dragonfly Swarm in the running Explorer](evidence/dragonfly-population-prerequisite.jpg)

## Product Studio reassessment

Population evidence reaches more operations than the two changed configured results suggest. The other linked outcomes illustrate why another predicate family may have modest immediate returns. They can also depend on unresolved recipients, unsupported native operations, branches or quantities. Group and attachment-relative recipients are a strong next candidate because identifying the objects affected can help several existing operation families. Broader operation coverage can address instructions with no usable fact to link. Native representation or source-fidelity work is most valuable where a missing or suspect definition blocks a known user workflow. A focused comparison of those gaps should precede another conditional increment.

## Reproduction

Run `python scripts/census-conditional-prerequisites.py <Kenrith predefined death report> <census JSON>` with the same eligible physical cards and engine. Authored paths, outcome links and cards are counted separately. A path near an unresolved outcome indicates a structural relation. It does not establish that the listed condition was its only unresolved prerequisite.

[Frozen native source requirements](../src/test/resources/regression/conditional-prerequisite-sources.json)
