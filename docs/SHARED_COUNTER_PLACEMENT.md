# Shared counter placement and recipient compatibility

## Consolidation

The counter, characteristic-modification, and characteristic-state objectives use one production adapter for direct placement. It reads the exact native placement, action, recipient, quantity, timing, and branch. A supported direct battlefield iteration uses the context at iteration entry together with the instruction's remaining guards. State and characteristic policies still decide whether that placement can reach a threshold or contribute a signed change. Counter replacements have their own native event pattern, placer, origin, active-zone, class availability and transformation checks.

Recipient compatibility checks the whole filter against one object and owner/controller assignment. Printed permanents and registered Argentum token templates supply distinct witnesses. A type or token contradiction can rule out a recipient. A live state predicate or lack of a supported witness can leave the result unresolved. Threshold crossing separately requires a fixed printed starting-value witness.

## Source-backed controls

| Control | Expected consolidated result |
| --- | --- |
| Steel Overseer | Resolving activation places a counter per artifact creature you control. Counter and characteristic queries use the same battlefield iteration context. |
| Abzan Ascendancy | Its entering trigger places one counter on each creature you control. Its separate death-triggered token creation supplies no placement claim. |
| Kaya, Geist Hunter | The chosen recipient must be a creature token you control. The placement is compatible, while the fixed printed threshold witness remains unresolved. |
| Sandstorm Salvager | Its resolving activation applies the placement to creature tokens you control. An artifact creature token is a bounded recipient witness. The later trample instruction has its own path and scope. |
| Travel Preparations | The effect applies per legal chosen creature, with its target count and optionality intact. |
| Hardened Scales and Doubling Season | Each modifies a separate impending placement and retains its original transformation and prerequisites. |

The [counter placement study](COUNTER_PLACEMENT_DISCOVERY.md#source-and-execution-controls), [stat facts](STAT_MODIFICATION_FACTS.md), and [objective construction experiment](REUSABLE_OBJECTIVE_CONSTRUCTION.md#counter-comparison) retain the existing source controls. The differential cohort uses the maintained Argentum revision `0878d800edbec56f0c82dac080ae4fec32816b5f`. Additional inspected native definitions include `KayaGeistHunter.kt` (`04b9209d774252ec3b84584c1fe1fa1ffe42e78d6349ba793d623abce036e92c`) `AbzanAscendancy.kt` (`26d33175a7c8453285192d6162724000f5d6c285d0c35b6b780ed51152121eaf`), and `SandstormSalvager.kt` (`29dd87e156428e25d3aa9e3e3168be0bd99daabc3c13054e499917b02eaa5c1c`). The registered `PredefinedTokens.kt` templates are pinned by `c4811e135f225ccad98e6550308492ebb6657bf2b3b4fff82bdf810dd361a5b0`.


## Comparison method

The application baseline is `e2cbbde0f023df6870936ac29fd0577286175b47`. The baseline installation reports `7cdbe6ccee25c18625239492f494eb05683aadbf`. Its production, resource, frontend, and build trees are identical to the baseline. PR #92 supplied the initial direct-placement differential and its retained source controls.

For the predefined comparisons, run the installed `discover --commander … --objective … --json` for every existing objective and the same three commanders. Compare unrelated reports byte-for-byte. For counter reports, pair rows by card, face, native action, exact instruction path, and displayed contribution. Compare structured decisions inside each matched row and preserve the original native instruction, source links, and prerequisites.

For configured comparisons, submit the same schema-version-1 composition request to each running Explorer. The query set includes the four counter type and recipient combinations for Kenrith, Judith, and Krenko, plus characteristic, keyword, state, and two composition queries. Compare the full reports and each recorded pathway verdict, keeping eligibility, physical identity, and qualification independent from admission. The measured runs used 1 GiB JVMs and recorded wall time, full export bytes, selected-card requests, and sampled heap.

## Configured catalog results

The compared populations contained 20,137 nonbasic physical cards for Kenrith, 7,725 for Judith, and 4,306 for Krenko. The commanders overlap. The 25 configured and composed comparisons preserved physical identity, eligibility, and recorded qualification. Every previously confirmed card remained confirmed.

| Commander | +1/+1 on creatures, confirmed cards | Newly confirmed paths | +1/+1 on artifacts, confirmed cards | Newly confirmed paths |
| --- | ---: | ---: | ---: | ---: |
| Kenrith | 819 → 955 | 147 | 375 → 494 | 125 |
| Judith | 214 → 230 | 16 | 77 → 87 | 10 |
| Krenko | 96 → 102 | 6 | 49 → 54 | 5 |

Charge-counter pathway verdicts were unchanged for both recipient variants in all three populations. Creature counts stayed at 6, 0, and 0, and artifact counts at 29, 16, and 13. The configured +1/+1 artifact findings include artifact creatures and other artifacts. The counts overlap the creature query where the same object satisfies both scopes.

Kenrith's power-increase query gained three matching cards and paths (2,320 → 2,323). Kaya and Sandstorm Salvager gained supported counter placements, and Temmet, Vizier of Naktamun gained a direct stat modification for a selected creature token. The toughness query gained the same three paths (1,882 → 1,885). Judith and Krenko's power-increase verdicts were unchanged. The measured flying and trample queries and all three power-4 state queries preserved every pathway verdict. State explanations can still show the stronger recipient evidence on a path with an unresolved starting-value witness.

Kenrith's power-increase-and-counter requirement moved from 818 to 955 confirmed cards. Token creation or counter placement moved from 2,298 to 2,411. The union includes cards already admitted by token creation, so its gain is smaller than the gain of the counter component.

### Projected-type boundary found by the differential

The first candidate incorrectly converted five characteristic-placement paths and one keyword path from UNKNOWN to NO_MATCH. The same five placement paths also appeared in the state comparison. Native instructions for Animating Faerie and Workshop Elders animate the selected noncreature artifact before putting counters on it. Katsumasa's selected artifact can also change type before its flying grant. Other declarations place counters before animation or target noncreatures directly. The appearance of a negated creature predicate in a selected target therefore supplies insufficient evidence about a later projected recipient. The corrected candidate preserves all six preexisting uncertainties and their original paths. Five legacy +1/+1 creature-placement paths move from NO_MATCH to UNKNOWN under that same boundary. Their affected cards are Animating Faerie, Case of the Filched Falcon, Katsumasa, Tendril of the Mycotyrant, and Workshop Elders.

## Predefined report comparisons

All 18 reports were compared. The five unrelated objectives were byte-identical for each commander. The three counter reports preserved eligibility, native instructions, source references, prerequisites, event outcomes, shared facts, and translation assurance. The changed context also lets bounded group placements drop obsolete unresolved-context diagnostics. Kenrith's action evidence gains the exact token-group record for Sandstorm Salvager.

| Commander | Matching counter paths before → after | Unknown counter paths before → after | Placement context UNKNOWN → MATCH | Direct recipient UNKNOWN → MATCH |
| --- | ---: | ---: | ---: | ---: |
| Kenrith | 861 → 1,008 | 887 → 745 | 103 | 135 |
| Judith | 222 → 238 | 192 → 176 | 13 | 22 |
| Krenko | 101 → 107 | 87 → 81 | 3 | 9 |

The context and recipient columns include all counter types and overlap. One additional impending-placement recipient check moves from UNKNOWN to MATCH in each of Kenrith and Judith's reports. Its final replacement admission remains governed by the other existing constraints. The corrected Kenrith report has 796 incompatible paths, down from 801 because of the five projected-target uncertainties. Judith and Krenko retain 314 and 172 incompatible paths.

## 1 GiB runtime

Separate baseline and corrected Explorer launches ran with JDK 25, `-Xmx1g`, and four active processors. The maximum sampled used heap across the 25 measured queries was 575 MiB before and 570 MiB after. Samples describe those checkpoints. Each timing below is one observation, with the Kenrith creature placement measured first in each launch.

| Kenrith query | Wall seconds before → after | Full export bytes before → after | Slowest of seven selected-card requests, ms |
| --- | ---: | ---: | ---: |
| +1/+1 on creatures | 20.400 → 21.234 | 13,622,592 → 13,620,515 | 55 → 63 |
| +1/+1 on artifacts | 14.745 → 14.812 | 13,631,523 → 13,629,726 | 34 → 34 |
| Increase power | 13.242 → 13.164 | 14,181,762 → 14,181,717 | 34 → 39 |
| Power 4+ state | 13.933 → 13.409 | 15,247,243 → 15,247,243 | 43 → 42 |

For the creature placement query, Judith measured 5.283 → 5.138 seconds and Krenko measured 2.555 → 2.593 seconds. The installed candidate for these measurements is `19d7362120aea1c6dfe288d2474eac9b924f8f68`.

## Verification

The clean `app-stable` engine stayed at `0878d800edbec56f0c82dac080ae4fec32816b5f`. The installed application used `19d7362120aea1c6dfe288d2474eac9b924f8f68`. The full Kotlin suite used `bc2a20853f9eea00a25ef3a0a40b8c8db8f7e6cf`, which added documentation to the same tested source. The full run of `dev.ps1 test --rerun` took 13m 5s. It recorded 1,087 passed, 0 failed, and one skipped opt-in objective-construction census across 160 suites. Existing native placement and replacement scenarios ran in the suite. Independent qualification and prior report schemas were preserved.

The initial candidate `7338a4f2a345d54ffada1753c9a408a94cc56538` passed 40 focus checks. Its differential exposed the projected-type issue documented above. Its unfinished full run and export sweep were stopped after the correction. The corrected build repeated the full configured measurements and predefined exports. The frontend production build passed.

- The current catalog gate passed. Its historical fingerprint diagnostic still reports the preexisting mismatch. Installed historical report diff and the retained death-interaction observation receipt both decoded successfully. The first Windows launcher attempts hit a command alias and a stale request directory. The corrected launchers use the verified build and final export directory. The installed CLI and Explorer exported equal Kenrith counter reports and equal Steel Overseer selected-card evidence.
- Twenty browser and interface checks passed on the first run. The old Steel Overseer composition check still searched **Needs evidence** and timed out. The updated assertion selects the now-confirmed result and checks both the artifact restriction and the iteration checkpoint. It passed in the targeted live rerun. One intermediate launcher was canceled before running the test because its log redirection was malformed. Both desktop and 390 px counter inspections passed.
- The screenshot shows the actual running Explorer's per-member quantity, qualifying population, and tap cost on the verified application build. [Steel Overseer in Discover](evidence/shared-counter-steel-overseer.png)

## Product Studio reassessment

An optional artifact restriction on the existing controlled-creature subject is the smallest useful player-facing increment. It would support the previously tested haste-grant and temporary toughness questions while preserving a single recipient witness. Token and nontoken restrictions are ready for bounded type intersections using known templates and printed definitions. Source-relative token copies and untracked type changes still need explicit uncertainty. Subtype constraints can reuse the same witness check for supported native filters. Token base thresholds belong on the specific creation template, with their own quantity and controller evidence. Applying a threshold to projected creatures or a state crossing remains a separate question.
