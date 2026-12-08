# Full upstream Argentum integration, December 8

**Draft for Product Studio. Verification is in progress. Keep the application on the current stable engine during review.**

| Reference | Revision |
| --- | --- |
| Application main | `110f2704a12a3410c2fab011d03027d9daa4017e` |
| Engine app-stable | `0878d800edbec56f0c82dac080ae4fec32816b5f` |
| Fork tracking main at the initial check | `ec70462e5789af7789e0135d1e9a85bd607848f2` |
| Upstream main at the initial check | `124871773282c53df890f244d0ea570e426da08a` |
| Pinned upstream main | `d83b7514e9ba215f7c5d24125783185b63c0370b` |
| Common ancestor | `1e2783f51bdd0436f7bc45ed6e2fce1c8c13a796` |
| Two-parent engine merge | `80c83f7fd0eabba5923295132fef55027f952b35` |
| Engine candidate with reviewed printing metadata | `8e280cbcdfbc11540bb2382984a6ef35bc8a31f1` |
| Engine candidate with retained test migrated to the native cost service | `7ca8baeffffede07f13b5867139a3404f49f9097` |
| Application paired with both candidate builds | `5f3fca7ebb81dd8ae50e6ebe1e597e0c9ddfea81` |

The remote checks initially reproduced 46 fork-only and 706 upstream-only commits. Upstream published one additional Conflux batch during fetch. A second remote check confirmed the fetched tip, which was pinned with 707 upstream-only commits. Only the maintained fork’s upstream-tracking `main` was fast-forwarded to that tip after an ancestry check. The candidate merge has the recorded `app-stable` and pinned upstream commits as direct parents.

## Changes in the pinned history

| Area | Change and application consequence |
| --- | --- |
| Card corpus and printing data | New authored cards and corrections span multiple eras, with more than 12,000 new lines in the printing catalog. The compiled registry, physical roots and dated Commander source population need separate measurements. |
| SDK and rules | New vocabulary includes referenced mana costs, same-name discard, Level Up, per-counter removal, pay-to-stop delayed triggers and additional cast permissions. Projected layer dependencies, turn history and duration-sensitive behavior changed. Existing extraction records retain native instructions and mark unfamiliar constraints unresolved within their supported scope. |
| Targeting and identity | Native random targets, exact dynamic target counts, per-controller distribution and resolution-time exclusions alter how legal subjects are chosen. `GrantingSource` and delayed trigger recipients capture an object generation. Referenced illegal targets are checked at resolution, and simultaneous entry and bottom-of-library replacement cases gained dedicated behavior. |
| Discovery and Commander metadata | JDK 25, ClassGraph discovery, the era split and the Commander legality stamping code remain the established entry points. Registry name pools gained nonartifact nonland cards, while the new Primordial format has its own per-set constraints. Production Commander discovery still uses effective application eligibility. |
| Build and research | Existing wrapper and toolchain versions carry forward. Catalog tasks gained upstream build wiring. Assay adds several parser mappings, including combat-only damage receipt and owner-credited creature deaths. AI adds readers and limited ratings alongside the authored sets. Broad AI and game-server verification is outside the application gates. |

## Merge and compatibility changes

The only textual merge conflict was the Oblivion Ring explanation. The candidate uses the equivalent upstream wording for the same two independent linked-exile triggers and retains the fork’s timing scenarios. Werefox Bodyguard combines the fork’s source-duration effect with upstream’s corrected rare metadata. The merge retains the fork’s mandatory source-tap, source-zone and source-identity handling, shared collection counter placement, reviewed card definitions and metadata, manual workflows and application policy.

Git for Windows rejected the two upstream Conflux draft resources named `CON.json`. The merge tree uses `CON-set.json` for the ratings and removal tables and shares that filename mapping with the loader and its resource test. Both JSON blobs are identical to the pinned upstream blobs. Git retained the upstream commit as a direct parent.

Upstream adds a Predatory Urge definition for the same physical card as the application extension. The native candidate binds the Zendikar printing ID, Oracle ID and release date from the retained source observation and preserves upstream’s damage implementation. The application branch moves the original definition to a test fixture with identical content and preserves its source, golden, observations, and mutation controls. Current tests exercise the registered native card separately. The branch additionally preserves the new same-name discard binding as unresolved in the bounded graveyard objective, and renders engine-selected random targets in the ability evidence.

## Baseline measurements

The clean application `110f2704…` installed against stable `0878d800…` on JDK 25. The compiled catalog includes 22,137 native registry names, 23,662 native lookup representations including variants and face aliases, 21,689 native physical roots, and ten application extensions. Those native roots have 21,023 effective Commander-format legal entries, 27 ineligible entries and 639 unresolved entries. The set modules supply 23,221 authored registration inputs including basic-land variants and 14,773 distinct explicit printing references. The fixed external snapshot has SHA-256 `081a50ef82c767523f955e914153cf988ff045a72e3765b6aa2382567f9eb53a`. The historical corresponding eligible external population is 32,109 physical cards.

The baseline installation, 17 Git Bash setup guards, 12 PowerShell setup guards with five Bash-only cases skipped, three Oracle fixture checks, the production frontend build and eight synthetic Edge checks passed. The setup guard rerun selected the absolute Git Bash executable to avoid launching the Windows subsystem Bash. Gradle build children used a process-local environment without the injected command-line Git config that could not propagate to the daemon. The application and engine guards remain part of both builds.

The stable installed CLI checked the pinned snapshot at 1 GiB. It found 39,049 source records and 32,109 eligible physical cards. There were 21,319 confident native associations, of which 21,309 used engine definitions and ten used application extensions. The report records 10,760 missing definitions, 28 identity-review cases, two ambiguous mappings and 1,252 effective metadata discrepancies. These are dated source comparisons. Native registration, a physical identity association, correct metadata, structural interpretation, execution and independent qualification each have their own evidence requirements.

## Candidate catalog and execution

The merge at `80c83f7f…` compiled with the unmodified application, whose installed CLI then rejected the duplicate Predatory Urge on catalog construction. The adapted application installed and opened the production catalog on `8e280cbc…` and reinstalled against `7ca8baef…`. The latter changes only how the mandatory-tap test obtains the `CostHandler` from the existing engine service. Both candidates retain the same production sources. The catalog receipt below was measured on `8e280cbc…` with application `5f3fca7e…`.

| Unit | Stable | Candidate | Change |
| --- | ---: | ---: | ---: |
| Native registry names, including separately looked-up faces | 22,137 | 24,565 | +2,428 |
| Native lookup representations including variants | 23,662 | 26,185 | +2,523 |
| Native physical roots | 21,689 | 24,094 | +2,405 |
| Integrated physical roots | 21,699 | 24,103 | +2,404 |
| Effective Commander-format legal native roots | 21,023 | 23,422 | +2,399 |
| Distinct explicit printing references in set modules | 14,773 | 16,238 | +1,465 |
| Confident associations to the fixed legal source population | 21,319 | 23,717 | +2,398 |
| Source records with available definitions and effective metadata agreement | 20,067 | 22,376 | +2,309 |
| Effective metadata discrepancies among confidently associated source records | 1,252 | 1,341 | +89 |

Predatory Urge accounts for the one-card difference between growth in native and integrated roots. The comparison found zero removed native root names, zero renames by verified Oracle ID, zero eligibility changes among shared roots, and 136 changed serialized definitions among previously represented native roots. The known printing and face variants are counted separately. The pinned external denominator remained 32,109 eligible records. The candidate retains the 28 identity-review cases and two ambiguous mappings. This counts availability and identity association. It does not qualify the new definitions.

No previously confident association was lost. The 89 additional effective metadata discrepancies were all among the newly associated identities. The installed candidate passed historical report decoding. The CLI decoded the retained native death receipt and then enforced its revision check, rejecting it as a candidate-revision observation. No evidence was rebound.

## Predefined discovery comparison

All 18 production candidate CLI exports completed at `-Xmx1g`, with application `5f3fca7e…` and engine `7ca8baef…`. The retained stable exports were checked against the committed hashes in the objective-first receipt. They used the same engine `0878d800…` and the objective-first application build. The runtime sources at application main `110f2704…` match that build’s final source tree. The comparison held the common physical input pool fixed and removed only literal current engine URLs when comparing evidence.

| Commander | Stable pool | Candidate pool | Newly eligible | Lost eligible |
| --- | ---: | ---: | ---: | ---: |
| Judith | 7,728 | 8,649 | 921 | 0 |
| Krenko | 4,308 | 4,845 | 537 | 0 |
| Kenrith | 20,143 | 22,452 | 2,309 | 0 |

No previously confirmed pathways were lost at the same card, face, action, path, branch, operation and cost/effect identity. This includes the unchanged serialized-definition subset. Across the three pools, the number of newly admitted cards with confirmed pathways ranged from 24–111 for deaths, 2–22 for reanimation, 37–130 for tokens, 1–3 for death history, 19–111 for graveyard stocking and 7–58 for counter placement. Action, fact, result and support records had material differences after URL normalization, so the retained reports and comparison receipts remain the evidence for individual changes.

A closer comparison of Kenrith's death results on identical serialized definitions found no added or dropped result keys and no verdict flips. Changes included native descriptions and default SDK fields such as `AnyTarget.dynamicMinCount`, `DealsDamageEvent.perInstruction`, and the explicit target in `ControllerOf`. For example, Glissa Sunseeker's unspent-mana comparison kept its unresolved verdict while the new SDK included `color=null` in the amount description. The newly represented Sphinx of the Chimes retains its two-card same-name payment as an unresolved group, with no confirmed stock-graveyard contribution based on that group.

## Configured discovery and runtime

The stable `110f2704…` / `0878d800…` and candidate `5f3fca7e…` / `7ca8baef…` Explorer processes ran serially with JDK 25, `-Xmx1g` and four active processors. Each completed 19 queries covering configured deaths, tokens, counter placement, power changes, haste, power threshold states, artifact and token recipient constraints, and composed printed type selectors. Nine scoped results on each side exactly matched filtering the corresponding Commander-independent report by authoritative identity and the selected Commander's allowed colors. The comparison found no lost confirmed cards among the shared eligible roots. Doomed Dissenter and Bitter Reunion were inspected after the queries, with the full authored evidence retained in the detail exports.

Four additional queries exercised configured Treasure creation and increases to controlled creatures' power, both Commander-independent and Kenrith-scoped. The Treasure results remained at 189 and 183 confirmed cards respectively. Power-increase results grew from 2,407 to 2,574 globally and 2,323 to 2,486 under Kenrith. Both new scoped populations agreed with their respective Commander-independent filters, and no common confirmed cards were lost. The installed CLI produced a byte-identical unrestricted-Commander artifact-haste report and exactly the same Bitter Reunion detail as Explorer. The [measurement receipt](evidence/upstream-integration-2026-12-08-measurements.json) records the comparisons and raw export hashes.

| Workload | Stable response | Candidate response | Stable export | Candidate export | Sampled heap stable / candidate |
| --- | ---: | ---: | ---: | ---: | ---: |
| Commander-independent tokens, cold | 24.04 s | 26.91 s | 14.34 MB | 15.90 MB | 301 / 344 MiB |
| Commander-independent tokens, warm | 16.44 s | 18.11 s | 14.34 MB | 15.90 MB | 481 / 478 MiB |
| Kenrith tokens | 14.28 s | 16.07 s | 13.60 MB | 15.09 MB | 457 / 381 MiB |
| Commander-independent artifact haste | 16.23 s | 16.99 s | 14.51 MB | 16.14 MB | 526 / 584 MiB |

Heap values are post-export checkpoints rather than process peaks. The detailed mechanics export grew from 90.65 MB to 98.57 MB at the existing heap limit. The first candidate Verification response rejected the stale current association inventory. The refreshed current artifact was produced by `research baseline` with the same snapshot and validated against all 39,049 original physical identities, legality and pool states. All 21,319 prior confident mappings retained their native names and effective metadata issue records. Predatory Urge is the only origin change among those associations. The original frozen baseline and execution records are untouched. The [association receipt](evidence/upstream-integration-2026-12-08-associations.json) records both versions’ hashes and the exact measured pair.

After packaging the refreshed artifact, a new clean `4c5769af…` / `7ca8baef…` Explorer served Verification at 1 GiB, returning the 12.49 MB export in 42.97 s with 407 MiB of sampled heap after export. This was a cold Verification request. The earlier stable Verification sample followed the longer mixed workload, so its checkpoint is not a like-for-like heap comparison.

The initial [native CI matrix](https://github.com/jasullivan5/argentum-engine/actions/runs/48013248769) and [hosted compatibility attempt](https://github.com/jasullivan5/argentum-engine/actions/runs/48013633037) used `8e280cbc…`. The compiler reported the missing `spellCounterer` argument in the retained `MandatoryTapPaymentTest`. The revised test obtains the engine-wired service and retains its direct payment and effect-tap assertions. The initial 2017–2022 job received Maven HTTP 429 during dependency resolution. The [current native CI matrix](https://github.com/jasullivan5/argentum-engine/actions/runs/48014905772) and [current hosted compatibility gate](https://github.com/jasullivan5/argentum-engine/actions/runs/48014910614) use `7ca8baef…`.

On that engine revision the hosted SDK, rules, all nine era suites, strict catalog, server, tools, frontend and Assay WASM jobs passed. The AI job ran 2,948 tests with 17 skipped and one `JevClientTest` connect timeout. The backend aggregate reported the AI failure. The failed AI job was queued for retry. Hosted application compatibility passed its native regressions and found one application test compile error after upstream changed `GrantCantLoseGame` to a player-scoped class. The fixture now uses the default self-player instance. Current population checks reflect the independently measured 4,845 Krenko-eligible cards, 8,649 Judith Progress cards, 23,717 pinned-source associations and 1,257 death responder cards with 1,294 declarations. Historical population and observation files remain intact.

The AI retry reproduced the same loopback connect timeout. The [pinned upstream job](https://github.com/wingedsheep/argentum-engine/actions/runs/48010050241/job/147285504562) failed the same test with the same exception before integration. Both the test and client are unchanged relative to upstream. Native rules verification included 26 mandatory-tap, 33 source-zone identity, 17 collection-counter and six Spark Elemental regressions. These cases overlap the rules-suite total.

The application retry before reassociation exposed stale test assumptions as well as the missing current artifact. The original case-sensitive source paths and SHA expectations remain recorded. Test lookups accept a unique casing match and still verify the same file hash against the selected engine. The frozen Kenrith composition controls now use the original 20,143-card input list derived from the hash-verified stable death report `b4cd56fc…`. The full candidate pool has its own measured assertion. Current tests verify the newly available Tenacious Dead, Mimic Vat, Eater of Hope and Qasali Pridemage, while the archived expectations and receipts retain their original scope. The interaction control checks the old receipt's original hash and revision before asserting that only a compatible engine displays it as a run observation.

## Delivery and rollback

Review [engine PR #12](https://github.com/jasullivan5/argentum-engine/pull/12) and [application PR #96](https://github.com/jasullivan5/mtg-deckbuilding-assistant/pull/96) together. The engine candidate with the current application hits the duplicate Predatory Urge admission guard. The application candidate needs the new SDK same-name discard field and the native Predatory Urge. Neither intermediate pair can be deployed. After verification and explicit acceptance, pause rebuilds, merge the application PR, then merge the engine PR with a merge commit to preserve upstream ancestry. Rebuild only after both branches have advanced and verify both recorded runtime SHAs. Keep the prior built distribution available during the transition. To roll back, serve the prior built pair and use coordinated revert PRs against the two merge commits. Rebuild and check both SHAs before resuming acceptance checks.
