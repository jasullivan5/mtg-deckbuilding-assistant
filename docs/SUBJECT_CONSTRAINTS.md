# Reusable subject constraints

Open **Discover → Compose objectives** and choose a counter, characteristic, or keyword objective. **Narrow the recipient** accepts Any, Artifact, or Nonartifact and Any, Token, or Nontoken. The preview includes both selections. The counter recipient type **Artifact** continues to include artifacts of any permanent type. Its narrower control specifies token status. Select **Creature** and set artifact status separately for an artifact creature.

The schema-version-1 request accepts an optional `subject` with `artifact` and `token` enums. For example, a controlled creature haste grant can use `{"type":"keywords","capability":"HASTE","subject":{"artifact":"ARTIFACT","token":"TOKEN"}}`. Each omitted field defaults to `ANY`. Explicit unrestricted defaults produce the existing canonical key and serialize the same way as omitted defaults. The counter artifact recipient already implies artifact status. An explicit artifact restriction there has the same key, and a nonartifact restriction there is rejected.

A single registered token template or printed permanent must satisfy the combined native and requested constraints under one owner/controller assignment. The witness establishes conditional compatibility. The player still needs a qualifying object in the actual game. A source-relative path uses evidence for its own source. The printed form can witness a nontoken source where its type is known. Unsupported copies and changes to projected types retain uncertainty. Counter replacements still require a separate qualifying placement, and temporary modifiers still require the requested duration.

## Source-backed controls

- **Bitter Reunion** can grant haste to artifact creatures and artifact creature tokens. Its own printed type is enchantment. **Goblin Chieftain** retains its Goblin filter and source exclusion when matched against artifact creatures.
- **Giant Growth** can temporarily increase an artifact creature's toughness. **Travel Preparations** retains its chosen-target requirements. **Steel Overseer** retains its controlled artifact creature restriction and per-recipient quantity.
- **Sandstorm Salvager** and **Kaya, Geist Hunter** qualify for creature token placement. Their token-specific placement cannot qualify through a nontoken witness. **Abzan Ascendancy** retains its group iteration and **Hardened Scales** retains its independent pending-placement requirement.
- **Doubling Season** can modify a separate charge-counter placement from an effect on a qualifying artifact token. **Necrogen Censer** has its own entry placement on the source and supplies no confirmed token-copy route.
- **Animating Faerie** remains unresolved when a negative creature selector and a subsequent animation leave the later creature type unproved by this bounded matcher. An adversarial native-filter test keeps an opponent's creature branch separate from a controlled noncreature artifact branch.

Native expectations and revision-bound observations are retained in the [earlier construction experiment](REUSABLE_OBJECTIVE_CONSTRUCTION.md), [counter consolidation](SHARED_COUNTER_PLACEMENT.md), and [configured objective controls](CONFIGURED_OBJECTIVES.md). The new work constrains those mechanical relationships at query time.

## Catalog results

The 27 controlled requests used the same nonbasic eligible populations as the earlier comparisons. Kenrith had 20,137 physical cards, Judith 7,725, and Krenko 4,306. These populations overlap. Each cell shows confirmed, incompatible, unresolved, and unexamined cards, followed by matching native pathways in parentheses. A pathway count can include several abilities on the same card.

| Restricted objective | Kenrith | Judith | Krenko |
| --- | ---: | ---: | ---: |
| Grant haste to controlled artifact creatures | 138 / 2,247 / 253 / 17,499 (141) | 113 / 698 / 143 / 6,771 (115) | 105 / 432 / 116 / 3,653 (107) |
| Temporarily increase controlled artifact creature toughness | 438 / 3,807 / 312 / 15,580 (449) | 68 / 1,589 / 50 / 6,018 (69) | 50 / 816 / 25 / 3,415 (50) |
| Place +1/+1 counters on controlled creature tokens | 410 / 642 / 1,194 / 17,891 (430) | 50 / 256 / 345 / 7,074 (50) | 26 / 134 / 150 / 3,996 (26) |
| Increase controlled nontoken creature power | 2,320 / 569 / 1,668 / 15,580 (2,423) | 777 / 330 / 600 / 6,018 (798) | 453 / 41 / 397 / 3,415 (469) |
| Grant flying to controlled nonartifact creatures | 129 / 2,303 / 206 / 17,499 (132) | 15 / 898 / 41 / 6,771 (15) | 8 / 619 / 26 / 3,653 (8) |
| Place charge counters on controlled artifact tokens | 6 / 2,183 / 57 / 17,891 (6) | 0 / 614 / 37 / 7,074 (0) | 0 / 279 / 31 / 3,996 (0) |
| Grant haste to controlled artifact creature tokens | 118 / 2,247 / 273 / 17,499 (121) | — | — |
| Place +1/+1 counters on controlled nonartifact creature tokens | 407 / 696 / 1,143 / 17,891 (427) | — | — |

Every confirmed restricted card and matching native pathway appeared in its corresponding broader result. Kenrith's six confirmed artifact-token charge contributions are replacements of separate qualifying placements. They still require a native operation to place charge counters. Judith and Krenko had zero confirmed results for that question, with unresolved pathways retained.

Kenrith's artifact-creature haste query reproduces the PR #92 experiment's 138 cards and 141 pathways, and Judith reproduces 113 cards and 115 pathways. Kenrith's temporary artifact-creature toughness query confirms 438 cards and 449 pathways, compared with 437 and 448 in the prototype. Temmet, Vizier of Naktamun exemplifies the difference. Its selected creature token restriction can now use a registered artifact creature token as a witness. Judith's 68 cards and 69 pathways agree with the research result. The production modifier report also evaluates counter contributions, which the temporary-duration option excludes, so its unexamined counts differ from the prototype's direct-stat-only experiment.

The same Kenrith population found 138 cards with a haste pathway to artifact creatures and 118 when token status was added. A composition of unrestricted haste grant and **Require printed Artifact** found six contributing cards. All six happen to be in the recipient-restricted results for this population. Bitter Reunion, which is an enchantment, illustrates the difference between the two questions. The composition evaluates distinct evidence for the printed attribute. No independent approval or actual battlefield claim is inferred from these counts.

## Runtime

The installed executable was `23a5db2dca9f6dd5ccedcf3b25b2b47cbeade995` on application baseline `e2a1bb033709759120b407912a97183ab592b810`, with the clean Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f` checkout. Explorer ran with JDK 25, `-Xmx1g`, and four active processors. Maximum sampled used heap was 547 MiB. The timings below are single observations.

| Kenrith request | Wall time | Export bytes | Selected-card requests |
| --- | ---: | ---: | ---: |
| Haste for artifact creatures | 15.898s | 13,776,751 | 26–69 ms |
| Temporary toughness for artifact creatures | 15.435s | 14,220,225 | 14–32 ms |
| Haste for artifact creature tokens | 13.433s | 13,777,053 | 13–37 ms |
| Haste and printed Artifact composition | 13.468s | 21,935,665 | 13–36 ms |
| Haste for artifact creature tokens and printed Artifact | 22.686s | 21,936,254 | 21–52 ms |

The last request ran in a separate cold launch after the verification jobs ended. Its six matches exactly equaled the intersection of the standalone recipient-restricted and printed-Artifact results. It sampled 509 MiB used heap. A first scheduling attempt expired while waiting for the independent checks, and the rescheduled measurement completed successfully.

## Verification

- The complete `dev.ps1 test --rerun` suite on the clean implementation revision passed 1,090 tests across 161 suites. One historical opt-in research census was skipped. Runtime was 24m 40s with the other verification jobs active. The focused subject tests passed before the full run.
- The production `pnpm build` and all 18 live and interface checks passed, including keyboard access, existing compositions, and the two new end-to-end queries.
- All 18 predefined reports were byte-identical to the retained PR #93 outputs. The PR #93 installed baseline and current baseline have identical runtime source, resources, frontend source, and build inputs. The current catalog gate passed. Its historical fingerprint diagnostic continues to report the existing mismatch.
- Twenty existing configured and composed reports matched their PR #93 baseline JSON after normalizing the application revision. Installed CLI and Explorer exports matched for the new restricted haste report and Bitter Reunion's selected-card evidence. Historical report diff and the retained death-interaction receipt decoded from the installed CLI.

## Explorer evidence

The live browser suite exercised keyboard opening of the optional controls, the combined artifact and token request, replacement evidence, and the 390 px layout. Both captures show the running installed candidate. [Desktop haste grant](evidence/subject-artifact-haste.jpg) · [Narrow charge counters](evidence/subject-token-counters-narrow.jpg)

## Product Studio reassessment

Subtype selection has a reusable witness predicate and still needs a bounded subtype vocabulary and readable explanations. Token-creation characteristic thresholds have a narrower path to delivery through the existing fixed-template evidence. Start with an optional base power minimum for creature token creation, evaluated on the same created token template as type and subtype. The PR #92 experiment demonstrated 112 Kenrith matches for base power 4+. Leave unresolved template power explicit.

Additional objective families are valuable when native interpretation and player questions support them. They add more evaluation and presentation work than the fixed-template extension. Objective-first Commander exploration also needs a way to present objective evidence before assigning legality and color-identity scope. Measure that separately before broadening the current workflow.
