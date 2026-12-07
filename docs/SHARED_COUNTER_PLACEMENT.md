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

## Product Studio reassessment

An optional artifact restriction on the existing controlled-creature subject is the smallest useful player-facing increment. It would support the previously tested haste-grant and temporary toughness questions while preserving a single recipient witness. Token and nontoken restrictions are ready for bounded type intersections using known templates and printed definitions. Source-relative token copies and untracked type changes still need explicit uncertainty. Subtype constraints can reuse the same witness check for supported native filters. Token base thresholds belong on the specific creation template, with their own quantity and controller evidence. Applying a threshold to projected creatures or a state crossing remains a separate question.
