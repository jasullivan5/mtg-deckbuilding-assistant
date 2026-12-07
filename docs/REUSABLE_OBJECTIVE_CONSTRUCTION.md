# Reusable objective construction

## Frozen control cohort

Application baseline `dd62f77b438afe319a663b8acdf3384de39e6876` and Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. The existing regression fixtures below pin Oracle text, printing identity, native source paths and SHA-256 hashes. This experiment reuses those source requirements and prior native observations.

| Existing source fixture | Controls and expected distinctions |
| --- | --- |
| `characteristic-state-sources.json` | Rampaging Baloths has a 4/4 token route. Raise the Alarm creates 1/1s, and Hunted Horror creates qualifying-sized tokens for an opponent. Reanimate can move a qualifying entrant. Bloodghast's self-return does not witness power 4. Craw Wurm's printed power alone is outside focused admission. Flamewake Phoenix requires an existing qualifying creature. Garruk's Uprising also has an entering-creature route, while Garruk's Packleader checks a weaker minimum. |
| `stat-modification-sources.json` | Giant Growth has a fixed temporary toughness increase compatible with an artifact creature. Castle Embereth increases power only. Might of the Masses can increase power, but its dynamic increment leaves the crossing unresolved. Steel Overseer has a group placement; its identical native path should allow comparison of legacy placement context, modern group context, and a threshold witness. |
| `characteristic-modification-sources.json` | Hardened Scales requires a separate placement. Travel Preparations is a held-out direct-placement control. |
| `configured-keyword-sources.json` | Levitation grants flying. Winged Sliver is a held-out restricted ongoing grant. Goblin Chieftain's ongoing haste grant has a Goblin restriction and excludes the source. Its printed haste is independent. |
| `native-keyword-operation-sources.json` | Bitter Reunion can grant haste to controlled artifact creatures. Quick Draw's unresolved recipient cannot become a supported grant through a broader constraint. |

## Representation and scope

A question selects one or more mechanical routes. Each route applies an ordered conjunction of predicates to one existing native pathway. Alternatives can qualify independently. The pathway carries the physical card, face, action, exact instruction and native evidence, together with the original prerequisites. At card level, a supported route yields MATCH, otherwise an unresolved route yields UNKNOWN. Known incompatibility requires evaluated routes, and an empty set is UNEXAMINED.

The [prototype](../src/test/kotlin/discovery/ObjectiveConstruction.kt) reuses the native fact compatibility check for token creation, the bounded battlefield recipient witness for placements, modifiers, keyword changes and dependencies, and the existing signed-amount evidence for stat increases. A token threshold checks the same template as the creation predicate. The artifact constraint extends the native filter in the same recipient witness search. Adding artifact or power as a separate card-level selector would permit different subjects to satisfy one question.

| Question | Route and shared constraints | Policy specific to the relationship |
| --- | --- | --- |
| Create creatures under my control | Creation, controlled creature, positive quantity | Creature status and controller refer to the token entering the battlefield |
| Place +1/+1 counters on my creatures | Direct placement, controlled creature, positive quantity | An independent placement modifier has its own route; it does not initiate placement |
| Increase my creatures' power | Positive power modifier, +1/+1 placement, or a qualifying placement modifier | A modifier must increase a separate qualifying placement; counters have neither turn nor static-effect duration |
| Grant flying to my creatures | Exact grant, controlled creature, supported duration | A grant requires a keyword instruction; intrinsic flying supplies no grant pathway |
| Contribute to controlling a creature with power 4+ | Viable fixed token, qualifying entrant, or bounded crossing | Arrival requires the original creature card; crossing requires a below-threshold example eligible for that same increase |
| Depend on controlling a creature with power 4+ | Controlled-creature subject, native minimum at least 4 | Timing and subject determine whether the prerequisite is a current creature or the entering creature |

The specialized adapter for replacement effects reuses production's bounded positive-contribution checks. The arrival adapter independently evaluates the existing direct-movement facts and correlates the entrant with a characteristic witness. Existing and entering-creature dependency routes retain their native condition and checkpoint. These adapters account for most of the prototype's complexity.

### New executable questions

- **Create a creature token with base power 4+.** Combine the ordinary creation predicates with the fixed template-power check used by state establishment. The question concerns creation, so it does not add the state objective's viable base toughness requirement.
- **Grant haste to artifact creatures I control.** Use the keyword predicate with haste and add the artifact constraint to the creature recipient witness. Bitter Reunion and Goblin Chieftain illustrate unrestricted creature and restricted Goblin grants.
- **Increase the toughness of artifact creatures I control until end of turn.** Combine the same artifact constraint with a toughness increase and turn duration. Giant Growth qualifies through its selected recipient. A static bonus or counter placement supplies no turn-limited path.

The three additions are query declarations using the same clause and route adapters. No additional native relationships or objective evaluators were needed. The constraints rely on the extractor's existing supported shapes. In particular, dynamic token characteristics, unsupported target filters and an unknown starting value can leave a result unresolved.

## Reproduction

Use JDK 25 and the clean sibling Argentum checkout. Run `.\dev.ps1 test --tests '*ObjectiveConstructionTest'` for the source-cohort and correlation checks. The catalog runner is opt-in. Create an init script with the following content and pass its absolute path via `--init-script` to `.\dev.ps1 test --tests '*ObjectiveConstructionCatalogTest'`.

```groovy
gradle.projectsEvaluated {
    gradle.rootProject.findProject(':assistant')?.tasks?.named('test') {
        maxHeapSize = '1g'
        systemProperty('objectiveConstructionOutput',
            new File(project.projectDir, 'generated/objective-construction/catalog.txt').absolutePath)
    }
}
```

The runner batches eligible nonbasic physical cards, records the population fingerprint, and compares the study with the six production configurations using their extraction options. It compares verdicts per card and native pathway, selected policy decisions, native declarations, prerequisite coverage, and source references. It records four-pass extraction time, the prototype's route adaptation and evaluation time, and evaluation plus report projection for production. These measurements describe the experiment. They do not estimate a production speedup. Heap is sampled between queries and the test JVM asserts a 1 GiB maximum.

## Catalog results

Kenrith's population was 20,137 nonbasic physical cards (`c224a92fae673887c7cdc8c99db863bad3924316f6b9301c36862070b94493a5`). Judith's was 7,725 (`a27a37be0cfef9d66f6a3fe76bcfd50660b311c83a0707e624faf9fc53359ef1`). The fingerprints use ordered name, native set and collector number. Judith overlaps the Kenrith population.

| Study question | Kenrith cards match / no match / unknown / unexamined | Judith cards match / no match / unknown / unexamined | Matching paths Kenrith / Judith |
| --- | ---: | ---: | ---: |
| Create creature tokens | 1,526 / 481 / 267 / 17,863 | 455 / 244 / 71 / 6,955 | 1,636 / 478 |
| Direct +1/+1 placement | 938 / 639 / 652 / 17,908 | 229 / 256 / 165 / 7,075 | 989 / 237 |
| Increase power | 2,320 / 561 / 1,676 / 15,580 | 777 / 330 / 600 / 6,018 | 2,423 / 798 |
| Grant flying | 141 / 2,282 / 215 / 17,499 | 22 / 885 / 47 / 6,771 | 144 / 22 |
| Establish power 4+ | 1,721 / 2,008 / 2,919 / 13,489 | 557 / 859 / 1,069 / 5,240 | 1,780 / 569 |
| Depend on power 4+ | 52 / 5 / 3 / 20,077 | 17 / 1 / 0 / 7,707 | 53 / 17 |
| Create base-power-4+ creature tokens | 112 / 1,919 / 243 / 17,863 | 31 / 669 / 70 / 6,955 | 115 / 31 |
| Grant haste to controlled artifact creatures | 138 / 2,198 / 302 / 17,499 | 113 / 669 / 172 / 6,771 | 141 / 115 |
| Temporarily increase controlled artifact creature toughness | 437 / 1,773 / 701 / 17,226 | 68 / 1,030 / 176 / 6,451 | 448 / 69 |

Five equivalent questions matched production on card membership and all 25,172 pathway verdict comparisons across the two populations. Common pathways retained identical native instructions and the comparator's card provenance resolved to the same catalog definition. The study retained the local prerequisite statements. Production token reports additionally project action and related cost annotations onto all 3,360 token rows. A production projection would need to retain those annotations and source links. The study keeps the native action reference for lookup.

Kenrith's 1,780 power-establishment paths split into 95 token entries, 150 direct arrivals, 1,000 stat crossings and 535 counter crossings. The bare template-power experiment reaches 115 token paths because creation and state establishment use different viability or timing requirements. The study and production also agree on the 53 qualifying dependency paths. Agreement describes structural decisions against the same evidence and policies.

### Counter comparison

| Comparison of the study's direct placement to the existing counter configuration | Kenrith | Judith |
| --- | ---: | ---: |
| Production matching cards | 819 | 214 |
| Study-only matching cards | 134 | 15 |
| Production-only matching cards | 15 | 0 |
| Common placement paths switching UNKNOWN to MATCH | 145 | 15 |
| Common placement paths switching MATCH to UNKNOWN | 1 | 0 |
| Common placement paths switching NO_MATCH to UNKNOWN | 5 | 0 |
| Production-only placement-modifier rows, all verdicts | 22 | 1 |

- **Contribution policy.** The production counter configuration evaluates placement modifiers alongside direct placement. It accepts 16 modifier paths for Kenrith. The prototype's event question requires a direct placement, and the power-modification question retains the specialized contribution from a replacement. Hardened Scales demonstrates that distinction.
- **Group context.** Across all counter types, the newer iteration context changes 102 Kenrith and 13 Judith placement-context checks from UNKNOWN to MATCH. Steel Overseer and Abzan Ascendancy have a supported native battlefield iteration. The characteristic query consumes this context; the power-state query also needs a fixed increase and a qualifying starting-value witness for the same creature.
- **Recipient compatibility.** The newer compatibility check changes 134 Kenrith and 22 Judith recipient checks from UNKNOWN to MATCH across all counter types. These counts overlap the context changes. The newer check is also more conservative for token-only recipients: Kaya, Geist Hunter's optional target is explicitly a creature token you control, and its one direct placement downgrades from MATCH to UNKNOWN. Sandstorm Salvager's token-restricted group also loses recipient support. The printed-creature witness has no bounded `IsToken` case. Consolidation must preserve the native token restriction and account for this gap before changing any production policy.

The two differential examples were inspected at the same engine revision. [Kaya, Geist Hunter](https://github.com/jasullivan5/argentum-engine/blob/0878d800edbec56f0c82dac080ae4fec32816b5f/mtg-sets/2017-2022/src/main/kotlin/com/wingedsheep/mtg/sets/definitions/vow/cards/KayaGeistHunter.kt) · [Abzan Ascendancy](https://github.com/jasullivan5/argentum-engine/blob/0878d800edbec56f0c82dac080ae4fec32816b5f/mtg-sets/2008-2016/src/main/kotlin/com/wingedsheep/mtg/sets/definitions/ktk/cards/AbzanAscendancy.kt)

## Recommendation

**Consolidate selected predicates and evidence while retaining family-specific objectives.** The study shows that three useful questions can be added as short conjunctions with zero new interpretation. It also shows that a generic route layer would retain specialized logic for events, replacement, arrival, crossing and dependency, and would carry a second evidence projection. The exercise used a small, typed set of fields and leaves. It supplies no evidence that a public language or a migration would return that cost.

The smallest next production increment would share a counter-placement evidence adapter that keeps direct versus replacement contribution, native context, recipient binding and quantity independently addressable. Run explicit token-only and patterned-group comparisons before changing any objective's decisions. A shared recipient constraint can then serve both characteristic and keyword queries where an actual product requirement calls for the same restriction. Preserve native witness scope and leave state-specific crossing and dependency policies with their current owners.

## Verification and runtime

- Executable study commit `221fada701c05f0186836e530316adf7f23b967a` on application baseline `dd62f77b438afe319a663b8acdf3384de39e6876`. Clean Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. Verified the 20 control definitions against their frozen Git blob SHA-256 hashes.
- Five focused tests and the paired catalog test passed with JDK 25 and a 1,073,741,824-byte test heap. The catalog and focused run took 3m 20s including Gradle setup and test compilation. Four extraction passes took 68.653s for Kenrith and 20.550s for Judith. Sampled live heap reached 654 MiB and 651 MiB respectively. Kenrith study route adaptation took 62 ms. The five equivalent non-counter questions each took 1–173 ms to evaluate after adaptation. The new artifact questions took 869 ms for haste and 1,199 ms for toughness, including witness searches. This was a controlled single run. The heap samples are a lower bound on the transient peak.
- The first capped run stopped in Gradle initialization because the heap override also ran in the engine's `buildSrc`. The corrected override checks for the application project. A diff check caught two trailing blank lines that were removed from the tested source before commit.
- The focused regression run passed 50 tests across counter placement and native counter scenarios, token integration, characteristic and keyword modification, creature states, composition and historical report decoding. It took 2m 17s.
- Production Kotlin, resources, frontend, engine and historical artifacts are byte-identical to the baseline. The previous application release recorded the complete suite, 18 Discover comparisons, configured and composition replays, current catalog gate and browser checks. This research-only increment reused that evidence and did not rerun those full production gates. [PR #91 verification](CONFIGURED_CREATURE_STATES.md#verification)
