# Reusable power and toughness modification facts

## Scope and method

The baseline is the unfiltered action export for Kenrith's 20,143 effective physical cards on Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. The prior census combined 2,376 resolving stat modifiers and 1,045 fixed ongoing statics under the native `ModifyStats` tag. It found 427 paths with existing evidence, much of it tied to toughness reduction. The census now counts the two native forms separately. Dynamic ongoing effects, base-setting and counters are separate families.

The shared walker emits a stat-modification fact with one exact action and operation path. Power and toughness retain their own signed potential and numeric bounds. The native instruction supplies the exact amounts or expressions, recipient and provenance. The action supplies the native event and branch. The fact records a source-relative, announced target or bounded battlefield-group relationship when established. Unresolved recipient and branch dimensions stay separate from known directions. Turn-cleanup effects and fixed ongoing statics have distinct durations.

A supported simple count of controlled creatures, artifacts, lands or permanents can produce a positive amount if that population is nonempty. The same witness can establish possible decrease under multiplication by −1. The original bounds still include zero. Unbounded endpoints, choices of X, complex count filters and unknown branch feasibility supply no independent sign witness. Existing amount verdicts are unchanged.

These are facts about deltas. The native engine evaluates exact dynamic values, target legality, group membership, continuous effects and final characteristics. The facts distinguish a potential decrease from lethal reduction and allow an ongoing recipient to move into or out of scope with the native static filter.

## Source controls and objective usefulness

The [frozen controls](../src/test/resources/regression/stat-modification-sources.json) record the native cards, printing and Oracle identities, source hashes and expected operations. Focused tests query the same MechanicalFact recipient predicate used elsewhere. Native scenarios cover a mixed modifier and cleanup, a count that can be zero or positive, and a controlled ongoing group with source exclusion.

| Prospective question | Evidence demonstrated |
| --- | --- |
| Raise controlled creatures' power or toughness | Giant Growth has two independent +3 directions and a legal-target prerequisite. Both controls are possible. |
| Reduce an opposing creature's power or toughness | Disfigure records both −2 directions. Flowstone Giant only decreases its own toughness. |
| Enhance multiple creatures | Castle Embereth modifies each eligible controlled creature by +1/+0. Goblin Chieftain supplies an ongoing +1/+1 to other controlled Goblins. Either population can be empty. The general query still needs an explicit subtype witness for Chieftain. |
| Distinguish temporary and ongoing changes | Native cleanup and the fixed static each retain their own boundary and prerequisites. |
| Establish power or toughness at a threshold | A signed delta alone supplies no final characteristic. A separate starting-value state or bounded starting-value assumption on the same recipient is required. |

Might of the Masses demonstrates why a positive possibility matters without a positive lower bound. Turn to Frog and Steel Overseer are held-out controls for base setting and counters. Those instructions have separate semantics and emit no new stat-modification fact.

## Reproduction

Run `python scripts/census-native-operations.py REPORT.json ../argentum-engine/mtg-sdk/src/main/kotlin CENSUS.json` on each retained Kenrith export. The input is not filtered to successful discovery results. Reported actions, physical cards, paths and directional possibilities are different units.

## Coverage gained

The native declaration counts were identical before and after. The build added **3,096** distinct stat-modifier relationships across **3,008** actions and **2,911** cards. Of those, 2,283 were turn-cleanup modifiers, 785 fixed ongoing statics and 28 other native durations. Resolving and ongoing paths overlap on some cards. The census counts top-level facts by physical card, face and path. The exports also retain nested granted bodies, which the comparison checks separately.

| Separate relationship | Distinct paths |
| --- | ---: |
| Announced recipient / source / battlefield group | 999 / 730 / 500 |
| Unresolved recipient | 867 |
| At least one direction, resolved recipient and supported branch | 1,774 |
| Possible power increase / decrease | 2,364 / 384 |
| Possible toughness increase / decrease | 1,660 / 345 |
| Explicit simple-population sign witness | 21 |

Direction rows overlap. A supported direction means the native instruction can make that change under the recorded prerequisites. It does not decide the recipient, whether the action is legal in a concrete state, or whether a population contains two members. Branch context remains unresolved on 511 paths. The 158 native dynamic ongoing declarations and 158 base-setting declarations remain separately visible in the census. The subset of fixed ongoing candidates covers root statics. This leaves wrapper or nested cases outside dedicated extraction, along with complex recipients and amounts.

## Runtime and existing configured discovery

The two configurations held 389 confirmed response findings and 3,197 confirmed all-mode findings. The complete summary exports matched after normalizing the application revision. Actual selected-card inspection returned new stats in Giant Growth, Disfigure and Goblin Chieftain records.

The baseline used application build `1c62fb032a675e40a9ae37e204b5792ff32732a5`, whose production trees match merged main `a67375eee343b8f6653312aff61a51a39b94d477`. The candidate used `86d882f1088203f24ed83951e73194306348a9c4`. Both used unchanged Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`, JDK 25, four active processors, and a 1 GiB heap. Measurements ran independently of the expensive test and catalog jobs.

| Configured query | First run before → after | Repeat before → after | Export bytes, each build |
| --- | ---: | ---: | ---: |
| Death response | 19.84 s → 20.01 s | 13.74 s → 13.06 s | 13,422,925 |
| All contribution modes | 16.06 s → 15.86 s | 13.57 s → 13.89 s | 15,880,376 |

The largest used heap sample was 553,140 KiB before and 547,857 KiB after. Candidate committed heap was 689,152 KiB versus 614,400 KiB baseline. These are post-query samples from one comparison sequence. Inspection times across Disfigure, Giant Growth and Goblin Chieftain were 13–27 ms before and 2–14 ms after on the first two runs.


## Verification

The first prospective assertion expected the generic creature query to accept the Chieftain subtype restriction. It returned UNKNOWN. The retry preserved that result, asserted the exact controlled-Goblin group filter and separately verified the native effect. All six focused tests and the installed distribution passed on the committed candidate. The complete Kotlin suite passed 1,059 tests across 154 suites with zero failures, errors or skips. The existing production frontend built without a new interface.

The first comparison harness exposed additive links in conditional branch records and the expected increment to the raw mechanical-fact count. The comparator now removes only the new stat facts and their linked IDs, and verifies the count increment against the exact number of new top-level facts before comparing previous data.

All 18 predefined comparisons preserved eligibility, verdicts, previous facts and assurance across the same 7,728 Judith, 4,308 Krenko and 20,143 Kenrith input populations. The existing 41 interface and live browser checks passed. The current catalog gate passed, the installed configured export matched the live Explorer byte-for-byte, and historical decoding reproduced the previous diff and three native death-interaction observations. The strict archived-engine fingerprint rerun was outside this change.

All six representative composition and configuration replays matched the immediate baseline after normalizing the build revision. The older comparison records preserve previous increments' deltas. Bootstrap and Oracle snapshot checks passed. The [verification receipt](evidence/stat-modification-verification.json) records the measured builds, replays, report populations, runtime samples and matching export hash.

## Return to Composable Objective Discovery

Start with a bounded modification question over axis, sign, controlled recipient and duration. The prospective checks already distinguish self-only tradeoffs, chosen opposing recipients, group effects and ongoing bonuses. A useful next product decision is whether to include conditional group possibilities or require an explicit multi-member starting state. The generic predicate also needs an explicit admissible subtype witness to turn Chieftain's known restriction into a query match.

Keep final characteristic thresholds in the state question. For example, a printed or otherwise supported starting value and a positive modifier can inform the same-recipient threshold under explicit assumptions. The existing facts do not establish the starting value, continuance, or a common observation window for arbitrary cards. Test those gaps on a small objective cohort before expanding the interpreter.
