# Mana production in Compose objectives

Choose **Configure mana production** in the focused objective menu. The default is one or more units of any supported mana. Choose white, blue, black, red, green or colorless and a minimum of one through six. The minimum applies to a single native production instruction. Six covers useful distinctions among ordinary fixed outputs while keeping the control small. Larger native outputs can meet that minimum.

In Commander-independent exploration, **Add at least two colorless mana** with **Require → Artifact** finds Sol Ring. Open its result to see the producing action, its tap cost and its colorless output. **Explore commander candidates** uses the same expression and the existing color-identity filter. Applying Krenko keeps both components. Each component has its own evidence, and a card can satisfy them through independent relationships. Green mana with **Require → Creature** filters on the contributing card's printed attribute.

## Evidence and decisions

The shared walker retains the native action and path, receiving player, output type, amount bounds, actual native choice, restriction, expiry, spending riders, costs and branch prerequisites. The selected-card inspector reconstructs this evidence through the same extraction path. Existing reports continue to omit the additive mana fields unless the objective requests them.

Fixed colored and colorless outputs, a choice of one supported color for the amount, and distributed or distinct-color output can establish a conditional finding. Firemind Vessel can produce two units across different colors and cannot meet a requirement for two green units. Color support, quantity, receiver and branch context must agree on the same instruction. A supported lower bound at the requested minimum confirms quantity. A supported upper bound below it rules quantity out. Context-dependent amounts or choices with insufficient evidence remain unresolved. The current query treats Commander-identity color choices as unresolved in both exploration modes. This keeps its generic Commander-candidate counts equivalent to applying the same mechanical query in a scoped run.

Gross production and payment stay independent. Dark Ritual pays one black mana before resolution and later adds three black; Ancient Ziggurat can add green with a creature-spell spending restriction. Creating a Treasure, granting a mana ability, increasing mana from a separate tap, moving a land, allowing a land play and reducing a cost each describes a separate mechanical relationship. Forest and Wastes remain outside production discovery under the existing basic-land exclusion. A confirmed row denotes conditional mechanical potential. Argentum owns action legality, pool changes, spending and expiry.

## Source controls and native census

Source controls bind the frozen Oracle snapshot to native source paths and hashes. Sol Ring, Dark Ritual, Ancient Ziggurat and Birgi exercise activation, spell resolution, colored choice with a spending restriction and a cast trigger, respectively. Structural controls include Firemind Vessel, Birds of Paradise, Dark Fortress, Arcane Signet, Spectral Searchlight, Mana Geyser, Black Market, Pitiless Plunderer, Cultivate, Abundant Growth and Foundry Inspector. Forest and Wastes check population policy. These observations have scenario scope and leave independent qualification alone. [Source controls](evidence/mana-production-source-controls.json)

The refreshed baseline used the 22,452 names of the existing predefined Kenrith mechanical input, including its eligible basic lands. It exposed 1,569 native colored additions, 383 colorless additions and 375 color-choice paths, with no reusable direct mana family. [Baseline receipt](evidence/mana-production-baseline.json)

The whole-catalog census uses all 24,103 integrated physical roots, including the separately excluded and unresolved format cases.

| Native family | Physical cards | Actions | Native paths | Direct facts |
| --- | ---: | ---: | ---: | ---: |
| Fixed-color instruction | 1,023 | 1,509 | 1,642 | 1,608 |
| Colorless instruction | 469 | 476 | 480 | 449 |
| Choice of color | 434 | 452 | 455 | 392 |
| Distributed or distinct-color instruction | 42 | 42 | 42 | 40 |
| One unit per state-derived color | 4 | 4 | 4 | 4 |
| Extra mana on tapping the source | 25 | 25 | 25 | 0 |
| Extra mana on a tap | 13 | 13 | 13 | 0 |
| Transfer of existing mana | 1 | 1 | 1 | 0 |

Rows can overlap at card and action level. Native declaration paths include nested grants and other authored contexts. There are 2,308 activated-ability paths, 150 triggered paths and 70 spell paths. The census identifies 130 variable-amount paths, 164 with spending restrictions, 85 nested ability paths and 25 fixed restricted color choices. The bounded walker adds 2,493 direct facts. The default structural question matches 2,271 paths from 2,151 actions across 1,527 cards. Another 222 paths from 201 actions across 193 cards remain unresolved. The card populations can overlap. This change adds interpretation to existing definitions. [Census receipt](evidence/mana-production-census.json)

## Catalog results at 1 GiB

The same Kotlin service applies the expression before candidate color-identity filtering or scoped eligibility. Commander-independent runs assessed 23,419 nonbasic format-eligible physical cards. Most unresolved rows have no examined direct pathway. The status describes the composition finding and differs from the path-level UNKNOWN totals above.

| Compose expression or scope | Evaluated | Confirmed | Unresolved | Not selected | Response |
| --- | ---: | ---: | ---: | ---: | ---: |
| Any mana | 23,419 | 1,458 | 21,961 | 0 | 24.49 s |
| Green mana | 23,419 | 610 | 21,907 | 902 | 17.25 s |
| Colorless mana | 23,419 | 398 | 21,827 | 1,194 | 16.47 s |
| At least two mana | 23,419 | 199 | 21,945 | 1,275 | 19.28 s |
| At least two green | 23,419 | 67 | 21,876 | 1,476 | 16.35 s |
| Green and printed Creature | 23,419 | 189 | 12,829 | 10,401 | 15.93 s |
| At least two colorless and printed Artifact | 23,419 | 26 | 2,306 | 21,087 | 15.72 s |
| Mana or create Treasure | 23,419 | 1,641 | 21,778 | 0 | 17.46 s |
| At least two mana and increase power | 23,419 | 10 | 21,494 | 1,915 | 31.65 s |
| Any mana with Kenrith | 22,446 | 1,333 | 21,113 | 0 | 15.30 s |
| Any mana with Judith | 8,646 | 532 | 8,114 | 0 | 5.87 s |
| Any mana with Krenko | 4,843 | 397 | 4,446 | 0 | 3.06 s |

The unscoped default exposed 2,182 matching paths across 2,062 actions in the compact result. At the card-component level, 159 assessed cards were UNKNOWN and 21,802 were UNEXAMINED. The restricted confirmed sets were subsets of the broader sets under equivalent scope. The mana-or-Treasure union contained 1,458 mana matches and 189 Treasure matches, with six in both. Pitiless Plunderer entered through the Treasure component alone. The first candidate page took 1.70 seconds and returned 15.65 kB. The run had 1,931 selectable candidates and 346 blocked inventory entries. Among assessed unscoped roots, 973 had unresolved full color identity, including 125 confirmed mechanical matches. The three candidate-pool counts above agreed with separate scoped queries. The 15 selected-card inspections took 2–58 ms and returned 1.2–24.7 kB. Exports ranged from 11.90 to 25.31 MB. Post-query heap samples ranged from 337 to 604 MiB under `-Xmx1g` with four active processors. These samples measure heap in use after the requests. [Measurement receipt](evidence/mana-production-measurements.json)

## Verification

Live main was `21f1348d666b9e549292ac1c34158ee7fcf0d017`. The clean sibling and live `app-stable` were both `67524460605edf4fc8113f1588b886f911480449`. JDK 25 built the installed CLI at `c6c316d1100e8a698c89b4916e48402b985f44ff`. The browser checks and initial full suite used `96220ff854059c0eac89d1ea2b20050b5b2487d1`. The full-suite retry used `4800c1ccbd9d785efb2db9a57ca0cf0f69ab8dc9`. Both checkouts have the same application and frontend source as the measured build.

- The complete Kotlin suite passed 1,101 tests. The existing opt-in objective-construction catalog experiment was skipped by the normal suite. The first attempt exposed a test assertion that read Birgi’s retained red mana from the ordinary red counter. The corrected fixture checks the native unit and its expiry. All 18 predefined reports for Judith, Krenko and Kenrith were byte-identical to the same-engine baseline, and seven existing configured and composed reports matched apart from the application revision. The current catalog gate passed. Its archived fingerprints still reflect the earlier catalog.
- The installed CLI composition report and Explorer export matched byte for byte. The selected Sol Ring evidence matched after JSON decoding. Two historical token reports decoded with zero changes. The older native observation decoded and was rejected by the expected engine-revision check. Qualification receipts retain their original scope.
- The production frontend built successfully. The first browser launch was blocked by Windows loopback policy before tests started. The retry passed all 13 Playwright checks, including the mana objective, its candidate view and the 390 px layout. [Desktop capture](evidence/mana-production-desktop.jpg) · [390 px capture](evidence/mana-production-narrow.jpg)
- Reproduce the census with `research mana-production-census --output <file>` on the installed CLI and export the measured requests with `research compose --request <file>`. Runtime tests ran sequentially, outside the heavier verification jobs. [Verification receipt](evidence/mana-production-verification.json)

## Product Studio reassessment

- **Card Integration.** Compare tap and untap paths next. They can reuse recipient, group and checkpoint evidence, and a useful fact can distinguish an instructed change from an observed change. Start with a small census to establish that the coverage and objective questions justify implementation.
- **Composable Objective Discovery.** Draw and life-gain generation already have quantity, recipient and event-outcome evidence. Compare the existing facts against prospective configured questions before expanding the interpreter. Mana spending permissions, payment modifiers and indirect production still need their own policy decisions.
- **Contextual Evaluation.** Try a manually supplied Commander shell in two or three named native positions. Record available sources, printed costs, native mana choices and accepted or rejected payments for one selected action. Include a restricted-mana failure and a position with an available Treasure. This can test what a player learns from per-position evidence before committing to a deck importer, sequencing policy or ranking.
