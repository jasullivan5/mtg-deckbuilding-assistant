# Configurable creature keyword objectives

Launch Explorer with `.\scripts\explorer.ps1` and choose **Discover → Compose objectives → Configure creature keyword modification**. The default searches for flying grants to creatures you control across supported durations.

## Mechanical qualification

One native pathway must independently match the chosen capability, grant or removal, creature recipient, and duration. The editor offers 35 exact battlefield keyword identities. Flying and reach, first and double strike, and plain hexproof and restricted forms are distinct. The options exclude engine flags and keyword families that require additional parameters, such as ward costs or protection qualities.

Resolving source, announced single-target and supported battlefield-group changes reuse the earlier keyword-operation records. End-of-turn effects apply to eligible recipients when the instruction resolves and expire at cleanup. Direct ongoing battlefield-group and self declarations qualify while their static ability is active. Their eligible population can change, including when a creature enters later. The shared creature witness preserves subtype, color, control and source-exclusion restrictions. Removal requires a recipient with that capability for an actual loss to occur. Existing diagnostic rows still describe their original objective boundaries. The keyword decision supplies the focused interpretation for the exact path.

Host-relative static declarations preserve the attached-host identity as a prerequisite and stay unresolved for admission. Conditional static grants preserve their native condition path and continue to require a supported conditional binding. Other durations, projected creature-type dependencies and unsupported recipient restrictions can remain unresolved independently of the capability. Keyword counters use a distinct native mapping and relationship. They remain outside this query, alongside intrinsic keywords, permissions, keyword inheritance from other objects and ability grants that do not directly change a keyword.

## Source controls and native scenarios

The [original controls](../src/test/resources/regression/native-keyword-operation-sources.json) and [additional frozen controls](../src/test/resources/regression/configured-keyword-sources.json) retain native source hashes and source identities.

| Control | Evidence |
| --- | --- |
| Expedite, Bitter Reunion, Archangel Avacyn | A selected creature can receive haste. Controlled creatures can receive haste or indestructible through distinct activation and trigger paths respectively. Bitter Reunion retains its mana and sacrifice costs. |
| Mighty Leap | Flying and the stat increase retain separate paths for independent components. |
| Levitation and Winged Sliver | Levitation continuously grants flying to your creatures. Winged Sliver can affect either controller's Slivers, and its subtype restriction stays visible. |
| Goblin Chieftain | The ongoing haste path affects other Goblins you control. The card's own printed haste does not supply a pathway. |
| Shadowspear and Radjan Spirit | Shadowspear can remove either of two distinct capabilities from opposing permanents. Radjan Spirit can remove flying from a chosen creature until end of turn. |
| Gravity Sphere, Starforged Sword and Short Circuit | Gravity Sphere supplies an ongoing battlefield-group flying removal. The other two retain a separate unresolved host binding. |
| Quick Draw, Restless Spire and Air Elemental | Quick Draw's first and double strike removals depend on an unresolved player-relative recipient. Restless Spire retains the source-animation dependency and its ongoing condition. An intrinsic flyer supplies no modification pathway. |

Fresh Argentum scenarios exercised Levitation granting flying to an existing controlled creature and a later entrant, leaving an opposing creature unaffected. Destroying Levitation ended the ongoing grant. A separate Gravity Sphere scenario observed removal from intrinsic flyers on both sides. Earlier native scenarios for turn cleanup, independent costs and exact target generations were rerun through the application suite. These receipts and tests leave independent qualification intact.

## Catalog measurements

The compiled catalog contains 21,699 physical cards. Existing Commander eligibility and composition's basic-land exclusion define each query population. Verdict counts are distinct cards. The two duration columns count individual matching native paths. A card can contribute through more than one path.

| Configuration | Eligible cards | Match | Incompatible | Unknown | Unexamined | Temporary paths | Ongoing paths |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Kenrith · grant flying, own, any duration | 20,137 | 141 | 2,282 | 215 | 17,499 | 135 | 9 |
| Kenrith · grant flying, own, this turn | 20,137 | 132 | 2,419 | 87 | 17,499 | 135 | 0 |
| Kenrith · grant flying, own, ongoing | 20,137 | 9 | 2,492 | 137 | 17,499 | 0 | 9 |
| Kenrith · grant flying, either controller | 20,137 | 141 | 2,282 | 215 | 17,499 | 135 | 9 |
| Kenrith · grant haste, own, any duration | 20,137 | 153 | 2,198 | 287 | 17,499 | 122 | 34 |
| Kenrith · grant haste, own, ongoing | 20,137 | 34 | 2,436 | 168 | 17,499 | 0 | 34 |
| Kenrith · grant indestructible, own, any duration | 20,137 | 111 | 2,394 | 133 | 17,499 | 105 | 7 |
| Kenrith · grant indestructible, own, this turn | 20,137 | 104 | 2,436 | 98 | 17,499 | 105 | 0 |
| Kenrith · remove flying, opposing | 20,137 | 3 | 2,629 | 6 | 17,499 | 2 | 1 |
| Kenrith · remove hexproof, opposing, this turn | 20,137 | 3 | 2,635 | 0 | 17,499 | 3 | 0 |
| Judith · grant flying, own, any duration | 7,725 | 22 | 885 | 47 | 6,771 | 22 | 0 |
| Krenko · grant flying, own, any duration | 4,306 | 15 | 607 | 31 | 3,653 | 15 | 0 |

The default evaluation inspected 2,638 physical cards with 3,166 retained paths (2,059 resolving grants, 1,062 ongoing grants, 40 resolving removals, and 5 ongoing removals). This candidate inventory includes incompatible keywords, recipients and durations. The strict positive results for each measured duration are subsets of the respective broader result. The own-creature flying set is a subset of the either-controller result.

The opposing flying-removal matches were Gravity Sphere, Radjan Spirit, Thundercloud Elemental. Remaining unresolved cards were Fear of Falling, Mu Yanling, Sky Dancer, Short Circuit, Sky Tether, Starforged Sword, Tightening Coils. This sample isolates the cost of leaving alternate durations and attached-host eligibility unresolved. The 35 choices include identities with sparse or absent pathways in a particular Commander population.

| Kenrith composition | Confirmed | Excluded by evidence |
| --- | ---: | ---: |
| Grant flying OR increase power | 2,411 | 0 |
| Grant haste AND create creature tokens | 16 | 0 |
| Grant indestructible AND printed Creature | 61 | 0 |
| Grant flying EXCEPT proven flying removal | 141 | 0 |

The composition sets matched the independently checked union, intersections and exclusion. The flying exclusion removed zero cards in this population because no flying-grant match also established flying removal from your creatures. The components keep separate evidence for Mighty Leap's stat modification and flying grant.

## Verification

Application baseline `c97eb1244eb53f5135b0f27c72f17e56c1f52cb9`. Installed application `f842c030d27aa054e07386348d0bd3144802abe9` and full Kotlin run `f842c030d27aa054e07386348d0bd3144802abe9` against clean Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`.

- `.\dev.ps1 test --rerun :assistant:installDist` passed 1,070 Kotlin tests across 156 suites with 0 skipped. The initial focused run caught the Quick Draw fixture asking about hexproof instead of first strike. The first full command caught stray quote marks in the fixture edit. The rerun passed both Quick Draw checks and the fresh native scenarios.
- All 18 predefined exports across Judith, Krenko and Kenrith matched the baseline JSON and bytes. All 11 configured and composition replays matched after normalizing the application revision. Historical report and receipt decoding passed. The current catalog gate passed and the older catalog fingerprints retained their existing mismatch.
- `pnpm build` and 45 Playwright interface and live checks passed across the full run and one focused retry. The narrow browser check initially found two recipient lines from distinct Shadowspear changes. The corrected test at `d69b6d55b8a043718ec4f7bdb3801417c8b8df89` scopes the line to the hexproof operation. The production sources are identical. The running Explorer provided the [desktop composition](evidence/configured-keyword-composition.jpg) and the [narrow removal view](evidence/configured-keyword-removal-narrow.jpg).
- The installed CLI and Explorer emitted equal composed reports and identical selected-card evidence for Mighty Leap.
- The timing run used JDK 25 with an explicit 1 GiB heap and four active processors after the other checks. Sampled heap use includes the effects of ordinary garbage collection.

| Kenrith request | Server time | Export size | Selected-card inspection | Sampled heap used |
| --- | ---: | ---: | ---: | ---: |
| Default flying grant | 20.2 s | 13.1 MiB | 21–45 ms | 429.6 MiB |
| Opposing hexproof removal | 12.7 s | 13.1 MiB | 11–34 ms | 458.1 MiB |
| Flying grant OR power increase | 25.9 s | 17.5 MiB | 18–53 ms | 400.7 MiB |
| Haste grant AND create tokens | 13.8 s | 17.0 MiB | 18–43 ms | 581.5 MiB |

Use the same version 1 request with `mtg-assistant research compose --request request.json --output report.json` and add `--card 'Mighty Leap'` to inspect one card. The [verification receipt](evidence/configured-keyword-receipt.json) preserves the measured populations, report hashes and run revisions.

## Product Studio reassessment

The foundation is ready for a narrow threshold-state experiment with independently sourced starting values, such as a spell that creates a creature with an explicit base power at or above the threshold. A positive modifier contributes toward a threshold and supplies a delta. Establishing a particular threshold additionally needs the same creature's pre-change value or conservative bound, duration and condition at a stated checkpoint, and identity continuity. The starting characteristic and any applicable setting or replacement effects determine whether the threshold can be established. Printed power, a native projected value and a value that existed during resolution are different evidence. The existing target and movement evidence can anchor a first state objective without a general layer evaluator.
