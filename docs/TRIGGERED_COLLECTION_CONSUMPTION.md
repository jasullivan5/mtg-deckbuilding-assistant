# Triggered collection consumption

This increment links the trigger and movement fact for an ordinary collection move with a supported upper bound of one. The outcome points to the selected input stage and the native moved-result stage where the instruction declares one. The action retains the exact source filters, player, chooser, and selection mode. An exactly-one request can have an empty pool, and an up-to-one request can be declined.

## Scope and native evidence

The application baseline was `5f59f49fe822026ba57ff11664395c12eaa78367` and the clean maintained engine was `0878d800edbec56f0c82dac080ae4fec32816b5f`. The merged baseline has identical source to the retained PR #80 legacy exports. A fresh baseline installation supplies the configured runtime measurements. [Frozen source cohort](../src/test/resources/regression/triggered-collection-sources.json)

The earlier census found 2,080 triggered `MoveCollection` declaration paths. Existing extraction emitted 1,957 movement consumers on 1,501 Kenrith-eligible physical cards. Of these, 933 had a supported upper bound of one and 148 had that bound with unresolved provenance. The 933 include 355 required requests, 387 up-to-one requests, 19 random selections, 3 bounded select-all requests, 164 direct gathers and five matching subsets. The work prioritizes that population and the smaller set of adjacent indexed moved-result consumers. Multiple-member operation projection, arbitrary movement filters and deferred result consumption remain outside this subset.

Brazen Upstart tests a death-triggered library selection. Two same-name candidates remain distinct, and declining produces no hand arrival. Death’s Oasis exercises a required graveyard selection with no eligible card after milling. Acolyte of Affliction uses the same selected-member relationship on a battlefield entry trigger. The named source filters remain native prerequisites.

The native collection executor can store a redirected object’s ID even when it did not reach the requested zone. With Containment Priest present, the executor recorded the selected card in the result while the actual destination was exile. The observer rejected that result for a battlefield consumer. The isolated Cryptic Coat steps demonstrated that native indexed attachment uses the cloaked arrival. An empty input returned without writing the result, so exact indexed observation stays UNKNOWN and native attachment supplies no host. A different collection instance and a later visit of the same entity could not supply the original captured member. The full-card native scenario for Cryptic Coat is also retained in the collection regression suite.

The consumer checkpoint requires the same producer stage, native index and consumer-stored IDs, a matching requested-zone transition, and a current resulting `ObjectRef`. Matching IDs alone cannot establish a native arrival. Abilities that name the original input after movement, such as Deathrender, retain that separate provenance. Deferred return and unsupported payment paths remain visible independently of the movement.

## Shared catalog coverage

On 20,143 Kenrith-eligible physical cards, the interpreter emitted 1,079 new event-to-movement rows across 959 distinct cards. **442 links on 413 cards** are supported. The other 637 retain unresolved dimensions. No earlier event outcome was amended or removed. Each row references the existing movement fact and its input stage. The supported paths include 166 library-to-hand, 64 library-to-exile, 62 library-to-battlefield, 29 hand-to-battlefield, 27 battlefield-to-hand, 20 graveyard-to-exile, 13 graveyard-to-hand, and 12 graveyard-to-battlefield relationships. Seventeen supported links also name a native moved-result stage. These counts overlap.

Three adjacent indexed consumers gain a current-result requirement in this pool. Cryptic Coat attaches to the cloak, while Kheru Lich Lord and Winota, Joiner of Forces have a keyword consumer. The added requirement describes the intended destination and the native result binding. Actual movement, current identity and successful keyword application or attachment remain separate observations. The existing full-card scenarios and the isolated native result observation cover different checkpoints.

## Configured discovery

On the same 20,137 Kenrith-eligible nonbasic cards, configured death responses increased from **358 to 373 confirmed cards** and from **390 to 407 matching rows**. All modes increased from 3,167 to 3,182 confirmed cards. All prior recognized response, generation and supply rows were identical. Unresolved response rows rose from 926 to 1,013 as exact movement rows and separate diagnostics became visible. Newly emitted movement rows comprise 17 supported and 49 unresolved paths under this event query. At the path level, one previously unresolved path now matches and 16 new paths match. No configured confirmed card was removed.

All 18 predefined comparisons preserved exact result rows, eligibility, intrinsic movement facts, self-return evidence and historical assurance. The underlying native actions and their existing collection bindings remained stable. The added shared outcomes can also appear in attachment or granted-ability projections, and a supported indexed use now records its required result zone.

Brazen Upstart can now be inspected in **Discover → Compose objectives → Configure creature deaths** with only **Responds when qualifying creatures die** selected. Its bounded movement uses the source zone established by the collection stage. The existing movement fact and its older source-scope diagnostic are preserved. **Original objective evidence** shows the exact input stage and movement path.

[Brazen Upstart in the running Explorer](evidence/triggered-collection-brazen-upstart.jpg)

## Explorer runtime

Both installations used JDK 25, four active processors and a 1 GiB heap. Each ran response first, then all modes, then one repeat of each. The four measurements on each process ran before the heavier verification jobs. Treat these as single-run samples.

| Configured search | First baseline → candidate | Repeat baseline → candidate | Export bytes baseline → candidate |
| --- | ---: | ---: | ---: |
| Responds | 20.963 → 21.550 s | 13.837 → 14.195 s | 13,387,291 → 13,416,652 |
| All modes | 17.365 → 16.397 s | 15.186 → 14.617 s | 15,844,729 → 15,874,090 |

The 26 common selected-card inspections ranged from 3–30 ms at baseline and 3–36 ms on the candidate. Used heap at the four post-export checkpoints reached 439,914 KiB at baseline and 531,767 KiB on the candidate. These snapshots are subject to GC timing and do not establish peak allocation or isolate extraction cost. Each configured export grew by 29,361 bytes. The full legacy Kenrith death export grew from 198,621,706 to 203,044,373 bytes with the additional shared evidence.

## Verification

The verified application revision was `3f998ccd2c8dcc07cb3c96f12640c6567afe1213`. The native empty-result regression was tightened at `53bedfcb8ca938b4df8eba8cd7d52f4d177c32d1`. The maintained Argentum checkout stayed clean at `0878d800edbec56f0c82dac080ae4fec32816b5f`.

- The complete `dev.ps1 test --rerun` suite passed 1,001 tests in 144 suites. The initial focused run failed on the legacy unresolved source scope for a top-of-library gather. The corrected bridge read the known zone and bound from the existing typed collection stage. The next focused run and the later empty-result regression run each passed all 22 tests.
- The current `scripts/verify.sh catalog` gate passed with zero confirmed benchmark mismatches and identical eligible scopes. The gate also reported that whole-report fingerprints differ from the frozen historical engine baseline. The frozen fingerprints and recorded qualifications were retained. Bootstrap, its 17 guards and the three snapshot helper tests passed.
- The installed distribution and frontend production build passed. All 35 selected interface and live browser tests passed in Edge, including the new Brazen Upstart result and its exact action evidence. All 18 predefined same-population Discover comparisons preserved result rows and historical assurance.
- Ten representative configuration replays from PRs #76–80 preserved eligibility and recorded qualification. Changed component evidence was confined to death-response and legacy death components. The immediate PR #80 token-response and required same-event replays each changed 59 component evidence records, with unchanged diagnostics and confirmed counts of 62 and 18 respectively. Comparisons against earlier reports also include intervening interpretation improvements.
- The installed `research compose` export was byte-identical to the Explorer report, and the Brazen Upstart detail agreed between both interfaces. The historical `audit diff` was byte-identical to the application baseline, and the retained cross-card death receipt still decoded all three observations.
- The full engine regression suite, strict replay against the retired historical engine, and browser specs outside the selected interface and discovery suite were outside this verification run.

[Revision-bound verification receipt](evidence/triggered-collection-verification.json)

## Reproduction and remaining gaps

Run `python scripts/census-triggered-collections.py <Kenrith-death-report.json> <receipt.json>` on an installed `discover` export. This separates declarations, stages, consumers, facts, and event outcomes. Compare identical eligible populations with `scripts/compare-triggered-recipients.py`. The same version 1 requests work through the installed `research compose` command and the Explorer composition API.

The 275 pre-existing supported producer bindings with upper bounds above one are a candidate for the next increment. Extending that family would require preserving each member through mixed success and replacement, including the difference between membership in the native stored result and actual arrival at the requested destination.
