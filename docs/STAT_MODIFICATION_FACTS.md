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
