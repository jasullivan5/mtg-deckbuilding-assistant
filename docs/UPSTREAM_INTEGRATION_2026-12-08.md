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

The initial [native CI matrix](https://github.com/jasullivan5/argentum-engine/actions/runs/48013248769) and [hosted compatibility attempt](https://github.com/jasullivan5/argentum-engine/actions/runs/48013633037) used `8e280cbc…`. The compiler reported the missing `spellCounterer` argument in the retained `MandatoryTapPaymentTest`. The revised test obtains the engine-wired service and retains its direct payment and effect-tap assertions. The initial 2017–2022 job received Maven HTTP 429 during dependency resolution. The [current native CI matrix](https://github.com/jasullivan5/argentum-engine/actions/runs/48014905772) and [current hosted compatibility gate](https://github.com/jasullivan5/argentum-engine/actions/runs/48014910614) use `7ca8baef…`.

## Delivery and rollback

Review [engine PR #12](https://github.com/jasullivan5/argentum-engine/pull/12) and [application PR #96](https://github.com/jasullivan5/mtg-deckbuilding-assistant/pull/96) together. Adoption requires the native Predatory Urge and the application retirement of the overlapping registration. Engine-first introduces a duplicate under the old application’s admission guard. Application-first removes the working extension while the old engine lacks its replacement. Keep both repositories on the stable pair until the coordinated application and engine pair passes verification and receives explicit acceptance. If accepted, preserve the engine merge’s ancestry with a merge commit and build after both branches have advanced. Keep the prior built distribution available during the transition. To roll back afterward, serve the prior built pair and use coordinated revert PRs against the two merge commits. Rebuild and check both recorded runtime SHAs before resuming acceptance checks.
