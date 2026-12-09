# Card draw and life gain in Compose objectives

Open **Discover → Compose objectives** and choose **Configure card draw** or **Configure life gain**. The default minimum is one. Draw supports minima from 1 to 6 and life gain supports 1 to 10. The ranges cover common fixed outputs and allow larger instructions to qualify. Leave Commander blank for the integrated Commander-format-legal population, or select a commander for its scoped pool. Both objectives work with Commander candidates and retain their normal Include, Require, and Exclude roles.

Try **Include Draw one or more cards** and **Require Gain at least 3 life**. Revitalize shows separate instructions to draw one card and gain three life. The browser run confirmed 42 cards for this draw-and-life-gain expression. The separate **Draw at least two cards AND printed Creature** expression confirmed 81 cards in the retained unscoped measurement. Both evaluated 23,419 integrated nonbasic format-eligible cards. [Measurement receipt](evidence/player-event-measurements.json) Each component can use a different ability. Sequencing and execution require separate evidence.

## What qualifies

A result needs one supported direct instruction, one eligible recipient, a legal branch, and a supported amount at the requested minimum. The acting player or ability controller can qualify directly, as a legal choice of one unrestricted target player, or as a member of a native all-player instruction. Opponent-only instructions are incompatible for this recipient. A restricted or ambiguous chosen player, an owner or event-relative recipient without a supported relation, or an unresolved continuation can leave a result unknown.

The shared walker links each pathway to the same action, branch, operation and native evidence. The adapter reuses existing trigger outcomes, their quantity checkpoints and action-local captures. Otherwise it uses the existing branch, player and amount interpretation for resolving spells and activations. A simple root spell mode retains its exact targets, prerequisites and mode choice. Bounded optional branches can qualify when the choice is made. Unknown branches keep their uncertainty.

A fixed amount or a proved lower bound can establish the minimum. An upper bound below the requested minimum rules it out. A captured damage event can establish one or more life for Wall of Hope, while a minimum of two remains unknown without a stronger bound. Dynamic arithmetic, stored numbers and event quantities are accepted only to the extent existing evidence binds their inputs. A minimum never aggregates multiple instructions, activations, trigger occurrences or players.

Searching, putting cards into hand, life loss, damage, life-total changes and separate event modifiers remain distinct. A separate discard does not remove Faithless Looting's draw operation. Native cycling, special draw executors, drain instructions and lifelink are outside this direct-instruction policy. Argentum resolves lifelink from actual damage and its source's applicable keyword or grant. A keyword declaration by itself leaves that damage-and-recipient relationship unexamined. Replacements, prevention, empty libraries, and other concrete outcomes still depend on native execution.

## Source and execution controls

Divination and Faithless Looting cover two-card instructions. Sign in Blood shows that a chosen player can be the caster, with a separate loss of two life. Healing Salve exercises the chosen gain mode without including its prevention mode. Elixir of Immortality supplies a fixed activated gain after payment and resolution. Phyrexian Arena and Zulaport Cutthroat reuse existing trigger paths. Wall of Hope supplies a captured event amount, and Mind Spring leaves X unresolved. Demonic Tutor and Vampire Nighthawk check policy boundaries. [Source controls](evidence/player-event-source-controls.json)

Fresh Argentum scenarios cast Sign in Blood targeting the caster and the other player. Only the target drew two and lost two life. Revitalize drew one and raised its caster's life from 20 to 23. Elixir's activation kept life at 23 before resolution and raised it to 28 afterward. Structural controls additionally distinguish optionality, opposing-player output, multi-player recipients, separate draw instructions, unsupported target counts, and a captured amount in a native ordered composite. Scenario outcomes and source expectations have separate scope from independent qualification.

## Catalog and reuse

The census ran on the same 24,103 integrated physical roots before applying format and deck filters. The retained baseline on Kenrith's 22,452-card predefined input already recorded 1,110 triggered draw outcomes and 666 triggered life-gain outcomes. The whole-catalog pass inventories native DrawCards and GainLife leaves in retained action trees. It counts existing triggered evidence independently and compares it with the new projection. Every counted path uses an existing native definition. [Retained-scope baseline](evidence/player-event-baseline.json)

| Native instruction and context | Cards | Actions | Native paths | Projected paths |
| --- | ---: | ---: | ---: | ---: |
| Draw · resolving spell | 790 | 790 | 828 | 788 |
| Draw · activated | 645 | 667 | 678 | 652 |
| Draw · triggered | 1,192 | 1,257 | 1,277 | 1,217 |
| Draw · other authored contexts | 106 | 124 | 128 | 66 |
| Gain · resolving spell | 348 | 348 | 355 | 346 |
| Gain · activated | 231 | 236 | 238 | 234 |
| Gain · triggered | 718 | 751 | 755 | 747 |
| Gain · other authored contexts | 48 | 57 | 57 | 33 |

The default projection's 2,723 draw paths include 1,756 matches, 943 unknowns, and 24 incompatibilities. The 1,360 gain paths include 845 matches and 515 unknowns. Existing trigger outcomes supplied 1,217 of those draw paths and 746 of the gain paths. The remaining 1,506 draw and 614 gain paths add direct operation evidence where a trigger outcome was absent. There are also 188 raw draw leaves and 45 raw gain leaves with no projection. Card and action counts can overlap across contexts.

Both configurations use a single adapter. The additions cover absent operation paths and a limited spell-mode guard, with thresholds using existing bounds, captures, and branch prerequisites. The work avoids two additional interpreters. Most fixed draw instructions produce one to three cards. The 34 fixed seven-card instructions can meet the maximum selectable draw minimum of six. Life gain spans commonly observed amounts from one to five, with ten and larger outputs in the native inventory. [Whole-catalog census](evidence/player-event-census.json)

## Runtime and compatibility

The unscoped searches assessed 23,419 nonbasic format-eligible cards. The component-level counts distinguish UNKNOWN from UNEXAMINED. The default draw question had 795 unknown and 20,988 unexamined cards. The default gain question had 465 unknown and 22,184 unexamined cards. The compact default reports retained 1,691 matching draw paths and 801 matching gain paths. Composition summarizes both unresolved categories as needing evidence.

| Commander-independent expression | Confirmed | Unresolved | Response |
| --- | ---: | ---: | ---: |
| Draw one or more | 1,627 | 21,783 | 24.67 s |
| Draw at least two | 383 | 21,405 | 16.64 s |
| Draw at least three | 153 | 21,323 | 15.71 s |
| Gain one or more | 770 | 22,649 | 15.61 s |
| Gain at least three | 270 | 22,555 | 15.57 s |
| Gain at least five | 54 | 22,487 | 15.27 s |
| Draw at least two and printed Creature | 81 | 12,277 | 15.35 s |
| Draw or gain | 2,306 | 21,113 | 15.41 s |
| Draw and create creature tokens | 68 | 22,827 | 16.94 s |
| Gain and place +1/+1 counters | 29 | 22,559 | 31.39 s |
| Gain at least three and increase power | 11 | 22,176 | 30.77 s |

Confirmed sets at higher minima were subsets of their broader sets. The draw-or-gain union included 91 cards that confirmed both components. The conjunction results also stayed within their corresponding standalone sets.

| Scoped default | Evaluated | Draw matches | Gain matches |
| --- | ---: | ---: | ---: |
| Kenrith | 22,446 | 1,571 | 745 |
| Judith | 8,646 | 426 | 248 |
| Krenko | 4,843 | 226 | 64 |

Candidate counts for all three commanders agreed with the independent scoped searches, including their unresolved and evaluated totals. Both candidate runs offered 1,931 selectable entries and recorded 346 blocked entries. First pages took 1.78 seconds for draw and 1.33 seconds for gain, each returning about 15.7 kB.

These are sequential measurements with JDK 25, four active processors and a 1 GiB heap limit. Post-query heap samples ranged from about 406 to 623 MiB. Full exports ranged from 11.79 to 25.10 MB. The sampled card inspections took 13–44 ms and returned 4.0–43.4 kB of evidence. The attachment-dependent Skullclamp stayed unknown despite its fixed two cards. The Kenriths' Royal Funeral stayed unknown for its stored quantity. [Query and timing receipt](evidence/player-event-measurements.json)

## Verification

Application main was `86de4889ff8151d413ffe1bef96f7635c4095e1a`, which contains PR #98. The clean sibling and live `app-stable` pointed to `67524460605edf4fc8113f1588b886f911480449`. Measurements, the initial CLI/browser runs, and comparisons use `210f9307c5955a6d0d4935cc1feee36ddb28cbdb`. The final checkout `95937a7411d321b969299ef8019fe8831a2e103f` aligns the scoped technical findings with supported instructions and improves the wording of dynamic quantities. The final spot check compared the compact report against the measured build and checked the corrected technical detail in the installed CLI and Explorer.

- The complete JDK 25 suite passed 1,106 tests. The existing opt-in Objective Construction catalog experiment was skipped by the normal suite. The five focused checks passed on the measured build, including the native scenarios and the added captured-value and Mind Spring controls.
- All 18 predefined reports for Judith, Krenko and Kenrith were byte-identical. Ten existing configured and composed reports replayed unchanged apart from application revision, including three mana compositions. The current catalog gate passed. The archived fingerprints remain tied to their earlier catalog.
- The installed command-line tool and Explorer agreed on report bytes and parsed Revitalize detail. Two archived token reports decoded with zero changes. The retained death-interaction receipt decoded and then hit the expected engine-revision guard. That command's nonzero exit preserves the receipt's historical scope.
- The production frontend built, all 14 live and interface browser checks passed, and the new browser scenario passed again on the final build. The screenshots come from that running Explorer. [Desktop capture](evidence/player-event-desktop.jpg) · [390 px capture](evidence/player-event-narrow.jpg)
- Run `research player-event-census --output <file>` on the installed CLI to reproduce the native census. The measurement receipt contains the exact schema-version-1 Compose requests. The configuration type is `player-event` with `event` set to `DRAW` or `GAIN_LIFE` and an integer `minimum`. [Verification receipt](evidence/player-event-verification.json)

## Product Studio reassessment

- **Composable Objective Discovery.** Direct life loss is the closest follow-up because the triggered walker already separates it from life gain and damage. An opponents-focused objective needs a recipient policy and direct spell and activation coverage. Direct player damage can reuse some of the adapter, but needs a distinct source and legal target proof. Creature damage and combat add different conditions.
- **Card Integration.** Land access can reuse zone movement and selected-object evidence for searches that put lands in hand or onto the battlefield. Extra land plays and permission from another zone need separate checkpoint and availability evidence. A small tap and untap census can compare coverage against land development before choosing further work. Existing target and group bindings can describe eligible permanents, while actual changes depend on their current tapped state.
- **Contextual Evaluation.** Use a manually supplied Commander shell and a player-defined **Draw at least two cards** objective. Compare two or three named Argentum positions with a payable self-targeted Sign in Blood, an insufficient payment, and a position with a draw restriction. Record the action, payment, chosen target, cards actually drawn and separate life loss. This would test whether per-position evidence answers the player's question using the existing execution harness.
