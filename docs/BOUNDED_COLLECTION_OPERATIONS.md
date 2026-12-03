# Bounded multiple-member collection operations

The shared walker now links finite triggered collection moves to their exact input stage and existing movement fact. It emits one structural outcome per instruction and retains a separate native result stage when declared. The upper bound describes what the instruction can supply. The native choice still determines actual membership, and individual members can reach different destinations.

## Baseline and scope

Application main was `9031db3a5e744276eab04c10f0a880c9d8d80dac`. The maintained engine was clean at `0878d800edbec56f0c82dac080ae4fec32816b5f`. The merged baseline has the same tree as the retained PR #81 Discover exports. The freeze uses the retained authoritative snapshot and includes native printing locations, Oracle and physical printing identities, source text, native hashes and control expectations. [Frozen source cohort](../src/test/resources/regression/bounded-collection-sources.json)

The Kenrith baseline had 275 movement paths with a supported input binding and a finite upper bound above one. Another 185 had a finite multiple-member bound and unresolved bindings. The supported population included 203 direct gathers, 34 required selections, 26 up-to selections, three choose-any-number selections, two random selections, and seven filtered subsets. The sources included 208 library-top gathers, 56 zone gathers, ten chosen-target groups and one battlefield gather. The actual movement instructions comprised 253 ordinary moves and 22 discards. Seven supported input paths declared a native moved result. Indexed consumers with a current-result requirement belonged to the earlier singleton cohort.

Ordinary moves were the most reusable starting point. Library-to-graveyard accounted for 159 supported input bindings. Library-to-exile, hand, and battlefield supplied 27, 18, and nine respectively. The scope keeps the stage's native selection and player information. Unsupported movement types, same-zone ordering, face-down entry, per-card movement filters, unresolved target or branch context, and prior moved-result inputs without independently observed arrivals keep explicit uncertainty. Changed scope does not alter existing movement facts or historical admission policy.

## Native execution

Goblin Ringleader's entry moved two distinct Mogg Fanatics from a bounded library pool without moving the unrelated card to hand. The observed references preserve the two arrivals as separate game objects. An isolated execution of Cavalier of Gales's native selection used a one-card pool and an empty pool against its two-card request. The produced selection reflected actual membership.

The back face of Graveyard Trespasser supplied the actual two-target movement and adjacent creature filter for an isolated native checkpoint test. The ordered exile result contained cards from two owners. The application observed each current exile result in the input to the filter. Argentum's executed predicate then retained the creature alone. The greatest-mana-value filter in The Kenriths' Royal Funeral remains a separate unsupported continuation. Its ordinary exile instruction still has a bounded movement relationship.

The isolated mixed batch with Containment Priest redirected a creature to exile and let a land enter. Argentum stored both IDs in native order. Index zero could not supply a battlefield member and index one still resolved to the land. Removing only the creature transition from the supplied event slice made that member unresolved while retaining the observed land. An unrelated later battlefield visit could not satisfy the old land result. The Destroy regression observed the ordinary member move and the protected member remain where it was, with no generated arrival reference for the protected member.

The observer reads one supplied native instruction, alongside optional before-state evidence. A retained departure preserves the original reference, requested and actual destinations, owner, and transition-derived resulting reference. Current zone ownership or battlefield control is sampled only while the same resulting object remains current. The native stored order is a separate list. For supported filter consumers the application reports eligibility of each input slot and the native filter still decides which members it retains. Native result IDs cannot resolve stale or missing generations.

## Reproduction

Run `python scripts/census-triggered-collections.py <Kenrith-death-report.json> <receipt.json>` on an installed Discover export. The census keeps paths, actions, stages, movement facts, consumers and cards as separate units. Compare the same effective populations with `scripts/compare-triggered-recipients.py`.
