# Shared counter placement and recipient compatibility

## Consolidation

The counter, characteristic-modification, and characteristic-state objectives use one production adapter for direct placement. It reads the exact native placement, action, recipient, quantity, timing, and branch. A supported direct battlefield iteration uses the context at iteration entry together with the instruction's remaining guards. State and characteristic policies still decide whether that placement can reach a threshold or contribute a signed change. Counter replacements have their own native event pattern, placer, origin, active-zone, class availability and transformation checks.

Recipient compatibility checks the whole filter against one object and owner/controller assignment. Printed permanents and registered Argentum token templates supply distinct witnesses. A type or token contradiction can rule out a recipient. A live state predicate or lack of a supported witness can leave the result unresolved. Threshold crossing still uses a fixed printed starting-value witness. Token compatibility alone does not establish that starting value.

## Source-backed controls

| Control | Expected consolidated result |
| --- | --- |
| Steel Overseer | Resolving activation places a counter per artifact creature you control. Counter and characteristic queries use the same battlefield iteration context. |
| Abzan Ascendancy | Its entering trigger places one counter on each creature you control. Its separate death-triggered token creation supplies no placement claim. |
| Kaya, Geist Hunter | The chosen recipient must be a creature token you control. The placement is compatible, while the fixed printed threshold witness remains unresolved. |
| Sandstorm Salvager | Its resolving activation applies the placement to creature tokens you control. An artifact creature token is a bounded recipient witness. The later trample instruction has its own path and scope. |
| Travel Preparations | The effect applies per legal chosen creature, with its target count and optionality intact. |
| Hardened Scales and Doubling Season | Each modifies a separate impending placement and retains its original transformation and prerequisites. |

The [counter placement study](COUNTER_PLACEMENT_DISCOVERY.md#source-and-execution-controls), [stat facts](STAT_MODIFICATION_FACTS.md), and [objective construction experiment](REUSABLE_OBJECTIVE_CONSTRUCTION.md#counter-comparison) retain the existing source controls. The differential cohort uses the maintained Argentum revision `0878d800edbec56f0c82dac080ae4fec32816b5f`. Additional inspected native definitions include `KayaGeistHunter.kt` (`04b9209d774252ec3b84584c1fe1fa1ffe42e78d6349ba793d623abce036e92c`) and `AbzanAscendancy.kt` (`26d33175a7c8453285192d6162724000f5d6c285d0c35b6b780ed51152121eaf`).
