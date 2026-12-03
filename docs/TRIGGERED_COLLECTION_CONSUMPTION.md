# Triggered collection consumption

This increment links the trigger and movement fact for an ordinary collection move with a supported upper bound of one. The outcome points to the selected input stage and the native moved-result stage where the instruction declares one. The action retains the exact source filters, player, chooser, and selection mode. An exactly-one request can have an empty pool, and an up-to-one request can be declined.

## Scope and native evidence

The application baseline was `5f59f49fe822026ba57ff11664395c12eaa78367` and the clean maintained engine was `0878d800edbec56f0c82dac080ae4fec32816b5f`. The merged baseline has identical source to the retained PR #80 legacy exports. A fresh baseline installation supplies the configured runtime measurements. [Frozen source cohort](../src/test/resources/regression/triggered-collection-sources.json)

The earlier census found 2,080 triggered `MoveCollection` declaration paths. Existing extraction emitted 1,957 movement consumers on 1,501 Kenrith-eligible physical cards. Of these, 933 had a supported upper bound of one and 148 had that bound with unresolved provenance. The 933 include 355 required requests, 387 up-to-one requests, 19 random selections, 3 bounded select-all requests, 164 direct gathers and five matching subsets. The work prioritizes that population and the smaller set of adjacent indexed moved-result consumers. Multiple-member operation projection, arbitrary movement filters and deferred result consumption remain outside this subset.

Brazen Upstart tests a death-triggered library selection. Two same-name candidates remain distinct, and declining produces no hand arrival. Death’s Oasis exercises a required graveyard selection with no eligible card after milling. Acolyte of Affliction uses the same selected-member relationship on a battlefield entry trigger. The named source filters remain native prerequisites.

The native collection executor can store a redirected object’s ID even when it did not reach the requested zone. With Containment Priest present, the executor recorded the selected card in the result while the actual destination was exile. The observer rejected that result for a battlefield consumer. The isolated Cryptic Coat steps demonstrated that native indexed attachment uses the cloaked arrival. An empty input returned without writing the result, so exact indexed observation stays UNKNOWN and native attachment supplies no host. A different collection instance and a later visit of the same entity could not supply the original captured member. The full-card native scenario for Cryptic Coat is also retained in the collection regression suite.

The consumer checkpoint requires the same producer stage, native index and consumer-stored IDs, a matching requested-zone transition, and a current resulting `ObjectRef`. Matching IDs alone cannot establish a native arrival. Abilities that name the original input after movement, such as Deathrender, retain that separate provenance. Deferred return and unsupported payment paths remain visible independently of the movement.

## Shared catalog coverage

On 20,143 Kenrith-eligible physical cards, **442 new links on 413 cards** establish supported event-to-movement relationships. Another 637 links retain unresolved dimensions. Each row references the existing movement fact and its input stage. The supported paths include 166 library-to-hand, 64 library-to-exile, 62 library-to-battlefield, 29 hand-to-battlefield, 27 battlefield-to-hand, 20 graveyard-to-exile, 13 graveyard-to-hand, and 12 graveyard-to-battlefield relationships. Seventeen supported links also name a native moved-result stage. These counts overlap.

Three adjacent indexed consumers gain a current-result requirement in this pool. Cryptic Coat attaches to the cloak, while Kheru Lich Lord and Winota, Joiner of Forces have a keyword consumer. The added requirement describes the intended destination and the native result binding. Actual movement, current identity and successful keyword application or attachment remain separate observations. The existing full-card scenarios and the isolated native result observation cover different checkpoints.

## Configured discovery

On the same 20,137 Kenrith-eligible nonbasic cards, configured death responses increased from **358 to 373 confirmed cards** and from **390 to 407 matching rows**. All modes increased from 3,167 to 3,182 confirmed cards. All prior recognized response, generation and supply rows were identical. Unresolved response rows rose from 926 to 1,013 as exact movement rows and separate diagnostics became visible. Newly emitted movement rows comprise 17 supported and 49 unresolved paths under this event query. No configured confirmed card was removed.

Brazen Upstart can now be inspected in **Discover → Compose objectives → Configure creature deaths** with only **Responds when qualifying creatures die** selected. Its bounded movement uses the source zone established by the collection stage. The existing movement fact and its older source-scope diagnostic are preserved. **Original objective evidence** shows the exact input stage and movement path.

## Explorer runtime

Both installations used JDK 25, four active processors and a 1 GiB heap. Each ran response first, then all modes, then one repeat of each. The four measurements on each process ran before the heavier verification jobs. Treat these as single-run samples.

| Configured search | First baseline → candidate | Repeat baseline → candidate | Export bytes baseline → candidate |
| --- | ---: | ---: | ---: |
| Responds | 20.963 → 21.550 s | 13.837 → 14.195 s | 13,387,291 → 13,416,652 |
| All modes | 17.365 → 16.397 s | 15.186 → 14.617 s | 15,844,729 → 15,874,090 |

The 26 common selected-card inspections ranged from 3–30 ms at baseline and 3–36 ms on the candidate. Used heap at the four post-export checkpoints reached 439,914 KiB at baseline and 531,767 KiB on the candidate. These snapshots are subject to GC timing and do not establish peak allocation or isolate extraction cost. Each configured export grew by 29,361 bytes. The full legacy Kenrith death export grew from 198,621,706 to 203,044,373 bytes with the additional shared evidence.

## Reproduction and remaining gaps

Run `python scripts/census-triggered-collections.py <Kenrith-death-report.json> <receipt.json>` on an installed `discover` export. This separates declarations, stages, consumers, facts, and event outcomes. Compare identical eligible populations with `scripts/compare-triggered-recipients.py`. The same version 1 requests work through the installed `research compose` command and the Explorer composition API.

The 275 pre-existing supported producer bindings with upper bounds above one are a candidate for the next increment. Extending that family would require preserving each member through mixed success and replacement, including the difference between membership in the native stored result and actual arrival at the requested destination.
