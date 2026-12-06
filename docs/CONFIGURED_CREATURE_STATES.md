# Configurable creature characteristic states

Launch Explorer with `.\scripts\explorer.ps1` and choose **Discover → Compose objectives → Configure creature power or toughness state**. Set power or toughness, a minimum from 1 through 12, and how a card can qualify. The default is power 4+ on one creature you control. Either selected mode can qualify a card. Two separate components can require both.

## Reaching the state

Fixed native token templates supply base characteristics for one created object. Token count stays independent. A direct graveyard move can supply a qualifying fixed printed creature under your control. A source-relative move checks that source's own definition and a supported chosen-card move needs a legal fixed example. These are entry conditions and starting-value examples. Argentum determines the actual resulting permanent.

A fixed direct increase, supported ongoing group bonus, or fixed resolving +1/+1 counter placement can reach the threshold when a real catalog example satisfies the same recipient restrictions and starts below it. The example assumes its printed value at the checkpoint and no unrelated changes to that characteristic. The increase must reach the threshold in one supported application. The query preserves partial evidence for dynamic amounts or unresolved starting values. Printed creatures alone supply no contribution. Replacement-only counter increases, entry counters as a distinct threshold route, unsupported linked or selection-based movement, and general projected-stat evaluation remain outside confirmed coverage.

## Depending on the state

A supported positive existence check can require a currently controlled creature at activation, a resolution branch, or native trigger checkpoints. A separate supported entry filter checks its own entrant at trigger detection. The two requirements are mechanically distinct. An explicit native minimum of 4 implies power 3+ and power 4+. It supplies no dependency on power 6+. Scaling, target selection alone, aggregate power, and unsupported predicates supply no confirmed dependency.

## Controls and native observations

The [frozen cohort](../src/test/resources/regression/characteristic-state-sources.json) records source hashes, printing and Oracle identities, and expected meanings.

| Control | Observed structural decision |
| --- | --- |
| Call of the Herd, Raise the Alarm, Rampaging Baloths | A base 3/3 meets power 3. Two base 1/1 creatures do not combine into one larger creature. The Baloths' base 4/4 token meets power 4 and falls below power 6. |
| Hunted Horror and Craw Wurm | Opponent-controlled tokens and the Wurm's ordinary printed body provide no qualifying contribution. |
| Reanimate and Bloodghast | Reanimate can move a chosen creature meeting a fixed basis. Bloodghast's own printed power is 2. |
| Giant Growth, Travel Preparations and Steel Overseer | A supported compatible recipient can cross the threshold with a fixed modifier or one native placement. |
| Goblin Chieftain and Might of the Masses | The fixed ongoing bonus can apply to another qualifying Goblin. The count-based spell supplies partial evidence for a potential increase. |
| Flamewake Phoenix, Garruk's Uprising and Garruk's Packleader | The Phoenix checks at triggering and resolution. Uprising has independent existence and entry checks. The Packleader's power-3 entry minimum applies to the lower threshold. |
| Temur Battle Rage | The resolution condition guards trample. The separate double-strike effect stays outside that dependency. |

A native Giant Growth scenario moved the same controlled creature from power 1 to 4 and retained its object generation. In separate native Garruk's Uprising scenarios the qualifying creature was destroyed while the draw trigger was pending. The existence-dependent draw was suppressed. The entrant-dependent draw occurred because its own threshold had already been evaluated. These observations preserve independent assurance.

## Catalog and composition

The compiled catalog has 21,699 physical roots. Each row uses existing Commander eligibility and composition excludes basic lands. Match, incompatible, unknown and unexamined are distinct card-level results. Mode counts overlap. Mechanism counts retain individual native paths, so family columns should not be added as card totals.

| Configuration | Eligible cards | Match | Incompatible | Unknown | Unexamined | Contributes | Depends | Both |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Kenrith · power 3+ | 20,137 | 2,052 | 1,884 | 2,749 | 13,452 | 2,001 | 54 | 3 |
| Kenrith · power 4+ | 20,137 | 1,772 | 2,009 | 2,904 | 13,452 | 1,721 | 52 | 1 |
| Kenrith · power 6+ | 20,137 | 1,405 | 2,149 | 3,131 | 13,452 | 1,405 | 0 | 0 |
| Kenrith · toughness 4+ | 20,137 | 1,493 | 2,760 | 2,432 | 13,452 | 1,492 | 1 | 0 |
| Judith · power 4+ | 7,725 | 574 | 857 | 1,066 | 5,228 | 557 | 17 | 0 |
| Krenko · power 4+ | 4,306 | 297 | 332 | 644 | 3,033 | 284 | 13 | 0 |

| Kenrith power 4+ mechanism | Matching paths | Distinct matching cards |
| --- | ---: | ---: |
| Fixed token template | 95 | 93 |
| Direct graveyard arrival | 150 | 148 |
| Fixed stat increase with crossing | 1,000 | 977 |
| Counter placement with crossing | 535 | 515 |
| Existing creature requirement | 44 | 44 |
| Entrant requirement | 9 | 9 |

Within the two modes at Kenrith power 4+, 2,919 cards had unresolved contribution evidence and 3 had unresolved dependency evidence. Some cards with an unresolved mode match the other.

The dependency matches at 6 were a subset of 4, and 4 a subset of 3. A higher threshold narrows the set of fixed entrant bases. Crossing checks move the interval of eligible starting values. From power 3 to 4, fixed modifier paths gained 89 and lost 190, while counter paths gained 73 and lost 164. The receipt keeps the same changes for 4 to 6.

| Kenrith power 4+ composition | Confirmed |
| --- | ---: |
| Contributes OR depends | 1,772 |
| Contributes AND depends | 1 |
| Contributes AND creates creature tokens | 202 |
| Depends AND increases power | 3 |
| Contributes AND printed Creature | 968 |

The composed sets matched the independently checked unions and intersections. The First Iroan Games supplied the one match for both modes at power 4+. The components retain their own pathways. For example, a separate power increase and a threshold-dependent ability do not establish a joint execution sequence.

## Verification

Application baseline `92983c99bef0d884a2a5c2148ea4c308e129329f`. Installed application `7cdbe6ccee25c18625239492f494eb05683aadbf` and full suite `7cdbe6ccee25c18625239492f494eb05683aadbf` against clean Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`.

- `.\dev.ps1 test --rerun :assistant:installDist` passed 1,078 Kotlin tests across 157 suites with 0 skipped. The initial focused run incorrectly assumed an empty starting hand in both Uprising fixtures. The corrected relative hand-size checks passed in the complete suite.
- All 18 predefined reports across Judith, Krenko and Kenrith matched the baseline JSON and bytes. All 13 configured and composition replays matched after normalizing the application revision. The current catalog gate and historical report and receipt decoding passed. The older catalog fingerprints retained their existing mismatch.
- `pnpm build` and 47 Playwright interface and live checks passed. [Desktop composition](evidence/creature-state-composition.jpg) · [Narrow dependency](evidence/creature-state-dependency-narrow.jpg)
- Installed CLI and Explorer produced equal composed reports and the same selected-card evidence for Garruk's Uprising.
- Controlled measurements used JDK 25 with a 1 GiB heap and four active processors after the other checks.

| Kenrith request | Server time | Export size | Selected-card inspection | Sampled heap used |
| --- | ---: | ---: | ---: | ---: |
| Default power 4+ | 21.1 s | 14.5 MiB | 14–61 ms | 489.6 MiB |
| Power 6+ | 13.7 s | 14.5 MiB | 25–41 ms | 382.9 MiB |
| Depends AND increases power | 13.3 s | 16.8 MiB | 24–42 ms | 411.1 MiB |
| Contributes AND creates tokens | 27.3 s | 18.4 MiB | — | 314.2 MiB |

Use the same version 1 request with `mtg-assistant research compose --request request.json --output report.json`. Add `--card "Garruk's Uprising"` to inspect one card. The [verification receipt](evidence/creature-state-receipt.json) preserves path counts, sampled measurements, comparison hashes and tested revisions. A dash indicates that selected-card inspection was unsampled for that request.

## Product Studio reassessment

- **Reusable mechanical evidence.** Native action identity, exact paths, legal recipient bindings, owner and controller relationships, quantity and duration, and checkpoint claims carry across event, modification and state objectives. One native counter placement can provide both a modification and a bounded state contribution.
- **Objective decisions.** Event objectives need distinctions among generation, response, and supplying inputs. A modification uses the signed change. A state contribution needs an entrant or a same-subject crossing, while dependency needs necessity at a native checkpoint. A printed attribute can remain a separate component.
- **Abstraction limits.** A direction alone cannot answer a threshold question. Generic population and recipient records need more precise subject/value relationships for cross-operation use. Existing evidence also has different detail levels for entry, activation and resolution. The current typed configuration exposes proven query shapes and unresolved evidence.
- **Generalized construction.** A future builder would need typed capability, condition and threshold operators, explicit identity and timing links, and validations for implication and conflicting constraints. The evidence would need to explain which subjects are correlated and which prerequisites are unresolved before players could safely compose those operators into a single objective.
