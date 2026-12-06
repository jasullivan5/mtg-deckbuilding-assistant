# Configurable power and toughness modification

Launch Explorer with `.\scripts\explorer.ps1`, open **Discover → Compose objectives**, and select **Configure power or toughness modification**. The initial component looks for increases to the power of creatures you control, across all supported durations.

## What qualifies

One native contribution must satisfy direction, creature recipient, controller, and duration. Direct power and toughness deltas, fixed ongoing bonuses, and positive quantities of the corresponding stat counters each have their own evidence. Positive-additive and doubling replacements require a separate qualifying +1/+1 counter placement. Only **Any supported duration** includes counter pathways. Counters can remain on a permanent across turns and their practical effect may depend on cancellation, replacement, or other rules.

A bounded printed-creature witness can establish that native type, subtype and color restrictions have a common eligible subject. The query retains the restrictions, source exclusion, and owner and controller bindings. It does not infer the current contents of a battlefield. The eligibility and physical identity of the contributing card still come from the selected Commander population.

The characteristic component uses the existing Include, Require and Exclude rules. Separate components can qualify through independent native actions. The configured-only family has four identity parameters, and the six predefined focused objective IDs still round-trip through their original contract.

## Source-backed controls

The [stat controls](../src/test/resources/regression/stat-modification-sources.json) and [counter controls](../src/test/resources/regression/characteristic-modification-sources.json) preserve source identities, hashes and requirements.

| Control | Observed structural decision |
| --- | --- |
| Giant Growth and Castle Embereth | A chosen creature can receive +3/+3. Each controlled creature can receive Castle Embereth's +1/+0. Both effects last until end of turn. |
| Goblin Chieftain | Other controlled Goblins qualify for the ongoing +1/+1 bonus. |
| Might of the Masses | A positive modifier is possible when the controlled creature count is positive. |
| Disfigure and Flowstone Giant | Disfigure can reduce an opposing creature's toughness. The Giant's toughness decrease is source-bound and only qualifies for its own controller. |
| Steel Overseer and Travel Preparations | One counter per qualifying group member or chosen target on their separate native paths. |
| Hardened Scales and Branching Evolution | Add one or double the amount in a separate qualifying placement. |
| Skinrender | Its required creature target can receive three −1/−1 counters. Own and opposing creatures are possible. |
| Turn to Frog and Grizzly Bears | Characteristic setting and a printed creature alone provide no qualifying contribution. |

A fresh native Steel Overseer scenario recorded exactly one counter each on two controlled artifact creatures, including the source, and none on the opposing copy and the controlled nonartifact creature. The existing native Travel Preparations and Hardened Scales scenarios still exercise own and opposing targets and independent placement. These observations support their specific mechanics. They confer no additional independent qualification.

The first focused fixture attempted to evaluate Scar in Kenrith's eligible population. Its native source remains frozen and the effective candidate population excluded it. Skinrender supplied the eligible −1/−1 control.

## Catalog and composition

The compiled baseline contains 21,699 physical cards. All figures use the existing Commander eligibility rules. Counts are per physical card unless the column names pathways. Basic lands are excluded from composition. An unexamined card supplied no relevant pathway.

| Configuration | Eligible cards | Match | Incompatible | Unknown | Unexamined |
| --- | ---: | ---: | ---: | ---: | ---: |
| Kenrith · own power up, any duration | 20,137 | 2,320 | 561 | 1,676 | 15,580 |
| Kenrith · own power up, until end of turn | 20,137 | 1,197 | 2,806 | 554 | 15,580 |
| Kenrith · own power up, ongoing | 20,137 | 175 | 3,862 | 520 | 15,580 |
| Kenrith · opposing toughness down, any duration | 20,137 | 191 | 4,173 | 193 | 15,580 |
| Kenrith · power up, either controller | 20,137 | 2,322 | 550 | 1,685 | 15,580 |
| Judith · own power up, any duration | 7,725 | 777 | 330 | 600 | 6,018 |
| Krenko · own power up, any duration | 4,306 | 453 | 41 | 397 | 3,415 |

| Kenrith default contribution | Matching pathways | Distinct matching cards |
| --- | ---: | ---: |
| Temporary direct | 1,238 | 1,197 |
| Ongoing direct | 179 | 175 |
| Counter placement | 989 | 938 |
| Counter-placement replacement | 17 | 17 |

7 cards matched through more than one listed family. The subset checks passed for temporary and ongoing versus unrestricted duration and controlled creatures versus either controller. The four composition card sets also matched their independently constructed union, intersections, and exclusion. Among matching direct paths, 201 paths on 195 cards had simple native subtype or color restrictions that the earlier generic creature check left unresolved. 86 qualifying placement paths on 84 cards had an unresolved context in the legacy counter report. Reason totals on unresolved direct paths overlap (742 recipient binding, 384 branch/action context, 181 direction, 13 duration).

| Kenrith composition | Confirmed | Excluded by evidence |
| --- | ---: | ---: |
| Own power increase OR create creature tokens | 3,703 | 0 |
| Own power increase AND place +1/+1 counters | 818 | 0 |
| Own power increase AND printed Creature | 1,685 | 0 |
| Own power increase EXCEPT proven own toughness decreases | 2,261 | 63 |

The Exclude component removed 59 cards from the confirmed set and four from the unresolved set. Steel Overseer illustrates independent components. Its group placement qualifies for the characteristic component. The separately requested predefined counter component retains its unresolved group context.

## Verification

Production build `913b6e409e10d40289c592e3e7fed5099fca6c4f` against clean Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. Main baseline `15fa42ec7c6b0c38b60cc482a58b60d6817329e2`. The complete Kotlin rerun at `1e6e1a5bdd7e571420b17d021941551452e1ac5a` used identical application and frontend production sources.

- `.\dev.ps1 test --rerun` passed 1,064 tests across 155 suites with 0 skipped. The initial focused run exposed the Scar population mismatch. The first complete run found the legacy test's enumeration assertion assumed every focused family was predefined. The corrected assertion verifies the original six and rejects a bare characteristic component.
- All 18 predefined reports for Judith, Krenko and Kenrith matched the exact baseline JSON and bytes. All 8 configured and composition replays matched after normalizing the application revision. The current catalog gate and retained report and native receipt decoding passed. The gate reported a mismatch with older frozen catalog fingerprints, as it did on the baseline.
- `.\dev.ps1 installDist` and the installed CLI passed. The CLI and Explorer emitted equal composed reports and reconstructed the same Steel Overseer technical evidence.
- `pnpm build` and 43 Playwright interface and live checks passed. The first Explorer smoke launch required loopback permission. Its retry used the installed app successfully. Coverage postprocessing was retried with the eligibility check applied before accessing component evidence.
- The dedicated runtime run used JDK 25 with a 1 GiB heap and four active processors after the other checks finished. These are observed samples, including a cold first query.

| Kenrith request | Server time | Export size | Selected-card inspection | Sampled heap used |
| --- | ---: | ---: | ---: | ---: |
| Default single component | 20.7 s | 13.5 MiB | 13–45 ms | 361.6 MiB |
| Power increase with Require counters | 13.3 s | 17.4 MiB | 18–53 ms | 485.8 MiB |
| Power increase with Exclude own toughness decrease | 13.0 s | 18.0 MiB | — | 588.4 MiB |

The Exclude run did not sample selected-card inspection. Run these cases from Compose objectives or submit the same version 1 request using `mtg-assistant research compose --request request.json --output report.json`. Add `--card 'Steel Overseer'` to inspect the exact action paths. The [verification receipt](evidence/characteristic-modification-receipt.json) records the outputs by population and source revision.

The running Explorer views show the [desktop composition](evidence/characteristics-composition.jpg) and [narrow Goblin Chieftain inspection](evidence/characteristics-ongoing-narrow.jpg).

## Product Studio reassessment

Keyword capabilities are the stronger next candidate. The native keyword work already distinguishes the capability, recipient and duration for many grants. A configured question such as granting flying to a creature you control would exercise those reusable facts directly. A bounded characteristic-threshold state objective needs starting-value or same-recipient state evidence. This increment exposes that gap without making assumptions about final power or toughness.
