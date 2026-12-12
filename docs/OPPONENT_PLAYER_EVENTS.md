# Noncombat opponent damage and explicit life loss

Open **Discover → Compose objectives** and choose **Configure noncombat opponent damage** or **Configure explicit opponent life loss**. Both default to a minimum of one, with selections through ten. The minimum applies to one native instruction and one opponent. Fixed damage and loss appear most often at one to five. The census also includes 14 fixed ten-damage instructions and four fixed ten-life-loss instructions, which justify offering ten as a useful upper selection. Larger outputs can also meet that minimum.

Try **Deal at least 3 noncombat damage to an opponent OR cause explicit opponent life loss**. Lightning Bolt shows damage from the resolving spell and the option to select an opposing player. Blood Artist shows a chosen player's explicit life loss and keeps its controller's life gain separate. Require **printed Creature** to constrain the contributing card's printed identity. Include, Require, and Exclude continue using independent component evidence. The same configurations work with a selected commander, without a commander, and with Commander candidates.

## Evidence and qualification

The existing player-event adapter exposes exact native instructions, action and face, recipient binding, branch and target requirements, amount bounds and checkpoints. A trigger outcome remains linked when available. The recipient decision evaluates whom the operation can affect relative to the acting player or ability controller. Direct each-opponent and each-player instructions can satisfy the opponent constraint. One unrestricted announced player or opponent target can qualify when the originating instruction binds it. A bounded player alternative of a union target can qualify with its own legal target at announcement and resolution. Object-only targets and controller-only effects are incompatible with the opponent requirement. Restricted targets, context-relative players and unresolved branches retain uncertainty.

Damage uses a separate source decision. The usual native default identifies the resolving spell or ability source. An explicit, single announced battlefield target can identify a different permanent as the source. Other source expressions stay unresolved. Chandra's Ignition retains its chosen creature as the source, while the amount still depends on its power at resolution. The spell's identity and the creature that deals damage remain separate.

Fixed amounts and existing supported lower bounds can prove a minimum. Sanguine Bond's captured life gain can prove one, while two needs a stronger bound. Unknown quantities remain unknown. Separate instructions, recipients, and repeated occurrences are assessed independently. Fight, distributed damage, damage redirected through a permanent, ordinary combat, native specialized drain, life payment, and life-total setting or exchange remain separate mechanics. A supported finding represents potential under its prerequisites. Actual damage or life lost depends on native execution, including prevention and replacements.

## Source and native controls

The frozen cohort binds selected Oracle records and native paths to the engine revision. Lightning Bolt and Lava Spike exercise player alternatives. Prodigal Sorcerer supplies an activation, and Impact Tremors and Guttersnipe supply triggered amounts per opponent. Flame Slash restricts damage to creatures. Hill Giant's printed power supplies no direct instruction. Fireball exercises the unresolved divided-damage boundary. Blood Artist, Zulaport Cutthroat, Phyrexian Arena, Sign in Blood and Sanguine Bond distinguish chosen players, each opponent, the controller, and a captured amount. Tree of Perdition and Ad Nauseam preserve separate life-change routes. [Source controls](evidence/opponent-events-source-controls.json)

Fresh native scenarios observed Lightning Bolt's three damage to an opponent, the caster, or a creature, with the spell as source. Healing Salve's prevention mode left the targeted player at 20 life and emitted no damage from the Bolt. Chandra's Ignition attributed three damage to the selected Hill Giant. Earthquake at X = 2 independently dealt two to each player and two to a qualifying creature. The draw and life-gain regressions also exercised Sign in Blood's independent life loss and Zulaport's separately recorded life changes.

## Catalog coverage and reuse

The census traversed 24,103 integrated physical roots and counted native leaf paths in authored actions. The retained Kenrith baseline had 22,452 predefined inputs, 502 triggered player-damage outcomes and 469 triggered life-loss outcomes. Its 2,223 existing damage facts describe the existing object and removal interpretation and can overlap the triggered records. Both projections use existing native definitions. [Baseline receipt](evidence/opponent-events-baseline.json)

| Native instruction and context | Cards | Actions | Native paths | Projected paths |
| --- | ---: | ---: | ---: | ---: |
| Damage · spell | 885 | 887 | 1,046 | 1,015 |
| Damage · activated | 487 | 543 | 583 | 559 |
| Damage · triggered | 692 | 730 | 772 | 743 |
| Damage · other | 65 | 74 | 81 | 35 |
| Explicit loss · spell | 182 | 182 | 188 | 181 |
| Explicit loss · activated | 120 | 127 | 129 | 119 |
| Explicit loss · triggered | 466 | 500 | 511 | 504 |
| Explicit loss · other | 28 | 38 | 38 | 23 |

Damage projects 2,352 paths, including 668 matches, 721 unknowns and 963 incompatible paths. It reuses 546 trigger outcomes and adds 1,806 paths without a prior trigger outcome. Life loss projects 827 paths, including 272 matches, 282 unknowns and 273 incompatible paths. It reuses 503 trigger outcomes and adds 324 paths without a prior trigger outcome. The full census also records 2,352 existing damage facts, the fixed and dynamic quantity distributions, actual source binding categories, and other native forms. Cards and actions can occur in multiple contexts. The adapter reuses the previous recipient, branch and quantity machinery and adds an opponent decision and bounded damage-source proof. The two objectives share the same walk and report adapter. [Census receipt](evidence/opponent-events-census.json)

## Catalog discovery and 1 GiB runtime

The default unscoped population has 23,419 nonbasic format-eligible physical cards. The default damage search has 643 visible matching paths, 611 unknown cards, and 21,485 unexamined cards. The default explicit loss search has 261 visible matching paths, 260 unknown cards, and 22,680 unexamined cards. Unresolved totals in the composition table include unknown and unexamined components where appropriate.

| Commander-independent expression | Confirmed | Unresolved | Response |
| --- | ---: | ---: | ---: |
| Damage one or more | 612 | 22,096 | 26.09 s |
| Damage at least three | 195 | 21,946 | 17.70 s |
| Damage at least five | 45 | 21,859 | 17.15 s |
| Lose one or more life | 251 | 22,940 | 16.52 s |
| Lose at least two life | 115 | 22,888 | 16.19 s |
| Lose at least five life | 5 | 22,789 | 16.09 s |
| Damage at least three and printed Creature | 44 | 12,623 | 16.15 s |
| Damage or explicit loss | 863 | 22,556 | 16.55 s |
| Explicit loss and gain life | 127 | 23,064 | 17.28 s |
| Damage and creature tokens | 28 | 22,178 | 18.78 s |
| Explicit loss and mana | 5 | 23,186 | 16.81 s |

Higher minima stayed within their corresponding broader confirmed sets. The damage-or-life-loss union included 0 cards that confirmed both. The catalog contains 13 assessed cards with a reached pathway for each objective. For example, Toil // Trouble confirmed explicit loss and retained its damage as unresolved. The measured conjunctions also stayed within their primary confirmed sets.

| Scoped defaults | Evaluated | Damage matches | Life-loss matches |
| --- | ---: | ---: | ---: |
| Kenrith | 22,446 | 596 | 241 |
| Judith | 8,646 | 475 | 196 |
| Krenko | 4,843 | 398 | 7 |

Candidate pool counts agreed with separate scoped searches for all three commanders. First candidate pages took 1.90 seconds for damage and 1.25 seconds for life loss.

Sequential measurements used JDK 25, four active processors, and a 1 GiB heap limit. Post-query heap samples ranged from 356 to 586 MiB. Exports ranged from 11.77 to 25.03 MB, and sampled selected-card inspection took 15–54 ms. [Measurement receipt](evidence/opponent-events-measurements.json)

## Verification and reproducibility

Application main was `f1db00c56065cfa3ffcb636de52336e67436108d`, after merging PR #99. The clean maintained sibling and live `app-stable` were `67524460605edf4fc8113f1588b886f911480449`. The measured application and comparisons use `896c7d0f44a873aee28ded6155a2f8d136f814ef`. The final full suite and runtime spot check use `874a6a115fb21c51db93607251b0762fcbb79cae`. The final change separates the wording for native unpreventable damage, with an Arrow Storm test for its two branches. The final compact spot report matched the measured rows. The browser retry used that installed backend and frontend revision `423bb33b8b842ee3cf3bcb3c7112e4781102af97`.

- The full Kotlin suite passed 1,113 tests, with 1 existing opt-in experiment skipped. The two focused player-event test classes passed. The initial browser run found horizontal overflow in a long native evidence line at 390 px. After adding wrapping, the frontend rebuilt and all 15 live and interface checks passed on retry.
- All 18 predefined reports were byte-identical across Judith, Krenko and Kenrith. Ten configured and composed replays matched apart from the application revision. Those included mana production, card draw and life gain. The current catalog gate passed.
- Installed CLI and Explorer report bytes and parsed Lightning Bolt detail matched. Two archived token reports decoded with zero changes. The archived native receipt reached the expected engine-revision guard and remains tied to its historical engine. The archived catalog fingerprints also remain tied to their earlier population.
- The previous draw/life-gain report now identifies both exact compositions. The 42-card browser expression required gaining at least three life and drawing at least one card. The 81-card measured expression required drawing at least two and the printed Creature attribute. Both assessed 23,419 cards.
- Reproduce the census using `research player-event-census --output <file>` on the installed CLI. Measured requests retain schema version 1 and use `player-event` with `DAMAGE` or `LOSE_LIFE` and the minimum. [Verification receipt](evidence/opponent-events-verification.json)
- The desktop view shows Lightning Bolt's damage source and target proof. The 390 px view shows Blood Artist's independent explicit loss. [Desktop](evidence/opponent-events-desktop.jpg) · [390 px](evidence/opponent-events-narrow.jpg)

## Product Studio reassessment

- **Composable Objective Discovery.** A bounded land-access objective is the smallest consequential next increment. Start with explicit searches or selections that put a land in hand or onto the battlefield. Keep the destination, tapped state and ownership visible. The movement and collection work already supports important parts of these questions. Extra land plays and permission from other zones need distinct availability evidence.
- **Card Integration.** Card access beyond draw can reuse the same movement endpoints and selection provenance for library-to-hand and exile-with-permission. Permanent removal can reuse existing destroy, sacrifice and zone-movement evidence, with separate object and controller limits. Protection spans different relationships such as prevention, targeting restrictions, and removing a permanent from danger. A broader protection objective would require explicit operation choices. A focused quantity refinement could test a bounded power witness for an already identified damage source. X and divided damage additionally need a legal payment and allocation witness.
- **Contextual Evaluation.** Compare two manually supplied legal shells that differ by a few land-access slots. Define the player objective as reaching four lands by the end of turn four. Use matched seeded starting hands, a fixed mulligan and land-play policy, and the same opponent and draw assumptions. Record per-hand objective attainment and the actions or shortfalls that explain it. This tests deck-level outcome across alternative configurations. It can remain a small native experiment with no deck assembler or strategic ranking.
