# Objective-first Commander candidates

Launch Explorer with `.\scripts\explorer.ps1`. Open **Discover → Compose objectives**, leave Commander blank and run your expression. Choose **Commander candidates** to browse the integrated selection population in name order. Filter by name, narrow to cards with a confirmed focused contribution, or inspect the blocked candidates and their selection requirements. **Relevant cards** returns to the same discovery run.

Select a row to inspect its printed identity, complete composition status and separate component evidence. The detail uses the existing card inspector to reconstruct native paths, prerequisites and original evidence. Where the printing and face identities can be verified, the inspector shows the corresponding card image and credit. A missing image leaves the card evidence available.

**Select as commander** uses the completed run's expression. It runs the normal commander selection gate and reevaluates the eligible population. Draft edits require a new search before applying a candidate. **Explore without a commander** runs the same current objectives on the Commander-format population again.

## What the two findings mean

The commander’s **own card** is a physical root in the retained Commander-independent report. Its composition status reflects all Include, Require and Exclude decisions. Its individual focused evidence can still match one component when another requirement is unknown or fails. Printed attribute matches remain visible in the inspector. The focused filter uses only matches from actual focused objective components.

The **compatible card population** applies the candidate’s effective full color identity to authoritative nonbasic roots in the same run. A confirmed count includes every eligible card whose entire expression is confirmed, including the commander itself when it qualifies. The unresolved count covers eligible cards whose composition still needs objective evidence. Roots with unresolved full color identity are recorded separately across the unscoped population. Their compatibility with a specific commander remains unresolved even if their objective verdict is confirmed.

The current integrated candidate population uses the existing commander selection gate for physical cards, effective format legality and full color identity, native commander designation, and supported single-card construction. Blocked rows retain the existing gate reasons. Progress continues to show the separate snapshot-based source inventory when configured, including missing definitions and uncertain associations. Normal candidate exploration uses the integrated catalog directly.

The service groups the existing report rows into at most 32 authoritative color masks and combines the subset counts for each allowed mask. It retains one compact candidate index with references into the existing report. Browsing, searching and paging require no catalog extraction. Individual inspection reconstructs one card through the existing evidence path, and applying a candidate drops the previous retained run before reevaluating. Cards and candidate routes share the latest-run boundary.

## Catalog measurements

The merged December baseline contains 24,103 integrated physical roots. The unscoped run evaluates 23,419 roots with confirmed format legality after excluding 12 basic lands. Another 639 roots have unresolved format legality and 33 are format-ineligible. The selectable pool has **1,931** commanders across 30 allowed color masks. The view also recognizes **346** blocked integrated candidates. Of those, 320 have unresolved format legality or full identity and 35 have unsupported construction. These blocker populations overlap. Golos, Tireless Pilgrim has a format blocker. Cultist of the Absolute has a construction blocker.

In the token-creation expression, 1,718 eligible roots have a confirmed objective result. The 973 evaluated roots with incomplete full color identity include 62 confirmed objective matches. Those 62 remain visible in the unscoped cards and outside every confirmed compatible pool.

| Commander | Full identity | Own token component | Confirmed compatible cards | Need objective evidence |
| --- | --- | --- | ---: | ---: |
| Kozilek, the Great Distortion | Colorless | Unexamined | 66 | 1,344 |
| Krenko, Mob Boss | Red | Match | 278 | 4,421 |
| Judith, the Scourge Diva | Black, red | Unexamined | 506 | 7,892 |
| Esika, God of the Tree | Five colors | Unexamined | 1,656 | 20,305 |
| Kenrith, the Returned King | Five colors | Unexamined | 1,656 | 20,305 |

The five scoped token runs reproduced the aggregate count, unresolved count and evaluated population. Esika uses the entire physical card and its full color identity. The two five-color candidates share the same compatible population. Krenko adds his own confirmed token contribution independently of his smaller permitted pool.


### Expression coverage and controls

| Expression | Confirmed unscoped roots | Selectable commanders with own focused match |
| --- | ---: | ---: |
| Creature tokens | 1,718 | 220 |
| Configured creature deaths | 3,591 | 381 |
| Controlled creature counter placement | 1,052 | 181 |
| Power increase | 2,574 | 287 |
| Haste for controlled artifact creatures | 157 | 19 |
| Controlled creature power at least 4 | 1,956 | 198 |
| Tokens or deaths, require Creature and exclude printed power at least 4 | 1,599 | 381 |
| Tokens or printed Creature | 13,913 | 220 |
| Tokens and printed Artifact | 187 | 220 |

Each expression was checked across all 1,931 selectable commanders. The reference calculation directly filtered the authoritative card rows per allowed color identity. It reproduced evaluated, confirmed and unresolved counts. Eleven selected-commander runs then reproduced the corresponding aggregate counts through actual scoped evaluation. The name and focused filters preserved the same card identity and component decisions.

Ruby, Daring Tracker and The Chief Warg carry a supported `DEPENDS` component path at `script.triggeredAbilities[0].triggerRestriction` in the power-4 expression. With tokens OR printed Creature, Kenrith qualifies through the attribute and remains unexamined for the token component. In tokens AND printed Artifact, Krenko retains his confirmed token contribution while his own complete expression fails the Artifact requirement.

### Runtime

The 1 GiB Kotlin Explorer responded to the nine unscoped searches in 31.5–84.8 seconds while regression jobs were running. First candidate pages took 2.6–6.4 seconds including candidate gate inspection and aggregation. Candidate detail reuses one-card reconstruction. The 45 sampled evidence requests took 5–315 ms. The initial token page was 15.6 kB, compared with the 15.9 MB full composition report. The color-mask reader and the paged searches kept one report per run.

The large four-component query returned in 57.0 seconds. Applying Krenko to its retained expression took 11.2 seconds. Returning to the unscoped expression took 49.5 seconds and reproduced the original export bytes. The candidate page returned in 3.0 seconds, followed by a successful Progress request in 75.4 seconds with the existing pinned snapshot configured. Heap use sampled immediately after Progress was 895 MiB. An additional composed query in the warm process reached 909 MiB sampled. These are checkpoint samples. The tests kept the existing JVM heap and Explorer deadline.

The receipt retains the exact requests, per-query timings, scope counts, control results and hashes. [Measurement receipt](evidence/commander-candidate-measurements.json)


### Reproduce a comparison

POST a schema-1 expression with `"commander": null` to `/api/v1/composition`. POST a filter or an empty object to `/api/v1/compositions/<runId>/candidates` and follow `nextOffset` for the full list. The compact detail identity is indexed into `/cards/<index>` and the complete run is available at `/report`. To apply a candidate directly, POST an empty object to `/candidates/<index>/select` under that run. For a separate eligibility cross-check, take the Commander-independent report’s `ELIGIBLE` rows with authoritative identities and count each composition status after a direct color-subset filter.

## Verification

- The merged application baseline was `61e76a560ff9c01e12de660f399c498148980ff3`. The installed CLI, Kotlin Explorer and catalog measurements used `bb1f43c4e988eb7b0c59a7c1f72987e04ba33a69` and clean Argentum `67524460605edf4fc8113f1588b886f911480449`, with JDK 25. The final browser bundle includes the Primer change at `487ae08772514638287730dd17cbeca97de87569`. Later commits change tests and documentation.
- All 18 predefined reports were byte-identical to merged main using the same engine. Seven configured and composed reports also agreed after removing the application revision field. The first baseline replay rejected the unavailable Karn, Silver Golem control. The replay completed with the registered colorless Kozilek, the Great Distortion. The installed CLI and Explorer produced identical restricted-haste report bytes and matching Bitter Reunion detail. The current catalog gate passed. Its older frozen fingerprints still describe the pre-integration population.
- The full Kotlin run exercised 1,097 cases. It passed 1,095, skipped one existing opt-in study and hit the test deadline in the existing six-objective HTTP/CLI parity check during concurrent verification. The new candidate API test passed in that run. The isolated `.\dev.ps1 test --tests 'dev.mtg.assistant.ExplorerServerTest'` retry passed all 11 server cases, including the parity check, at `8fd7ee413423c7b6a4f79d3a50591b521ae16644` with the same limits.
- The installed CLI decoded two retained historical Judith token reports and found zero changes. The Kotlin historical-receipt control decoded the frozen receipt and passed. The historical native receipt retains its original engine revision. Supplying it to the current structural research command reached the engine-revision guard and was rejected.
- The first browser batch exhausted the existing deadline on busy searches and was stopped after three failures. The candidate walkthrough passed on retry, and all 14 composition, characteristic and interface cases passed on the normal four-processor browser profile. The JVM heap and Explorer deadline were unchanged. Unrelated browser families in the initial batch were outside the final targeted run.

## Running Explorer

The final screenshot check passed at `0c69778a99e3e33edd20f0e823e2ad9c88acecbf`. Both captures show the same expression with Krenko’s own mechanical and printed evidence, verified printing image and compatible population count. [Desktop](evidence/commander-candidates-desktop.jpg) · [390 px](evidence/commander-candidates-narrow.jpg)

## Product Studio reassessment

- Broader mechanical and objective coverage would help identify which cards produce the resources that specific required actions consume. Mechanical relevance alone leaves resource availability and timing unsettled.
- Reusable constraints would add precision where they materially change a candidate pool. Cost, recipient and available resource constraints are stronger near-term candidates than additional generic selectors.
- Commander-first guided exploration could reuse the candidate inspector and component evidence immediately. Its main benefit would be reducing navigation and setup for players who already chose a commander.
- Initial deck construction needs a legal one-of inventory, land and mana requirements, enabling resources, and a way to test whether costs and objectives can be met together in bounded positions. Contextual evaluation also needs defensible sequencing assumptions and reproducible scenario evidence.

The smallest consequential next increment is a first view of mechanically evidenced mana access and resource requirements alongside a manually supplied Commander shell. It would show which costs can be supported and which remain unresolved, using named representative native positions before any automatic deck assembly.
