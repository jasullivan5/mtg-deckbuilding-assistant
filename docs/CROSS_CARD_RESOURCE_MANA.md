# Cross-card resource production and mana payment

The resource report links an existing token creation fact to the independently registered Treasure template and a selected consumer's printed cost. Its structural verdict concerns a single possible contribution. For example, a black choice can contribute one unit to `{B}{B}`, which still requires a second unit. An additional sacrifice remains a separate obligation. [Frozen native definitions and source requirements](../src/test/resources/regression/resource-mana-sources.json) · [Wizards' Treasure rules update](https://magic.wizards.com/en/news/announcements/edge-eternities-update-bulletin)

```powershell
mtg-assistant research resource-chain --producer 'Pitiless Plunderer' --consumer 'Sign in Blood' --color BLACK --output chain.json
mtg-assistant research resource-mana-census --output census.json
```

The observation path reuses the already verified death payment, trigger and resolution. For a supported direct creation instruction it records the new token's battlefield generation, controller and owner. A subsequent native ability proves the tap, sacrifice and departure, followed by mana resolution and the colored pool addition. A resulting unit tag is separate evidence. The token's entity ID is associated with its earlier generation through that activation.

The later ordinary cast has separate acceptance, pool-spending and source-attribution evidence. An exact claim requires a matched color and quantity delta, a fully tagged bucket for each spent color, agreement with the native cast's recorded source IDs, and a unique earlier production witness for each contributing Treasure. The before/after pool snapshots are native records. Any later spell outcome depends on its own resolution.

The baseline is application `e8481c449d154de320544b31595eb1f234f5d631` with clean sibling Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. The structural census covers compiled creation facts, printed spell costs and standalone activated mana costs. Observed payments use explicit ordinary `FromPool` casts. Compound activated costs, context-dependent effective costs, restricted mana, source aggregation without a consistent tagged delta and attribution across mana-emptying boundaries remain outside this observed family.

## Native execution

| Control | Observed result |
| --- | --- |
| Viscera Seer → Pitiless Plunderer → Sign in Blood | Two chosen creature payments give separate native deaths, Plunderer trigger stack objects and Treasure generations. The Treasures each tap and sacrifice for one black mana. The accepted `{B}{B}` cast removes both tagged units and records both producing source IDs. A later resolution draws two cards and makes its target lose 2 life. |
| Single Treasure → Duress | A separate Plunderer resource creates one black unit. The accepted cast spends it, and the observed source matches that exact Treasure generation. |
| Missing or unsuitable mana | An unused Treasure supplies no mana. One black unit is insufficient for `{B}{B}`, and a red unit cannot pay Duress's black pip. The spell consuming both black units leaves no mana for a second payment. |
| Competing black sources | A Treasure and a Swamp each produce black mana. Duress spends one and leaves one. The pool removes a specific tagged unit, but the cast's aggregate source record lists two sources. The cast is established and exact source attribution remains UNKNOWN. |
| Costly Plunder | Swamp and Mountain supply the mana for `{1}{B}`. A separately chosen Treasure pays the additional artifact sacrifice. The sacrifice produces no mana and the retired generation cannot activate. |
| Mana emptying | Real progression to beginning of combat removes unused red mana and its unit tag. An unactivated Treasure retains its battlefield generation. |

The five native scenarios witnessed seven Treasure creations and five mana activations. The receipt retains eight cast attempts. Four were rejected and four established a spell. Two accepted casts established exact Treasure contribution, one was ambiguous, and one spent independently sourced mana alongside its Treasure sacrifice. Wrong-generation checks use the real activation transaction. Source identity and previous assurance retain their original scope. [Native scenario receipt](evidence/resource-mana-native.json)

To view the retained Sign in Blood transactions through the installed CLI, add `--observations docs/evidence/resource-mana-native.json` to the resource-chain command. Omitting the color option retains the unactivated-resource negative alongside the black-mana trials. The command exposes the producing fact and event-linked outcome, native Treasure ability, consumer action, and actual observations as separate fields.

## Catalog coverage

The installed census walked 21,699 physical definitions. It found 250 predefined Treasure creation operations on 237 cards across 245 actions. Of those operations, 199 meet the bounded structural production criteria. There are 156 existing triggered-outcome links, a separate count. The resource itself has one native mana ability.

The independently counted cost population covers 20,723 physical cards. The printed spell-cost projection yields 20,000 MATCH, 36 NO_MATCH and 650 UNKNOWN requirements. The standalone activated mana-cost projection yields 1,904 MATCH, 15 NO_MATCH and 93 UNKNOWN requirements. These verdicts describe possible contribution of one chosen colored mana. Exact execution evidence is the scenario population above. [Compiled census](evidence/resource-mana-census.json)

## Discover and verification

The tested application is `2fc1dde9337b70c08b655a02f66be74624041ff7`, built on Temurin 25.0.4.1 with clean sibling Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. All 18 Discover reports match the merged baseline byte for byte. The effective populations were 7,728 for Judith, 4,308 for Krenko and 20,143 for Kenrith per objective. The distinct full-size Judith token reports compared successfully through the installed 1 GiB CLI. Existing facts, admissions and historical assurance were preserved. [Comparison fingerprints](evidence/resource-mana-discover.json)

`scripts/bootstrap.ps1` built the distribution. The isolated `dev.ps1 test --rerun` passed 943 tests across 134 classes with zero failures, errors or skips. Seventeen bootstrap guards, three Oracle snapshot guards and the current catalog gate passed. The catalog gate reported zero confirmed benchmark mismatches and continues to report the historical fingerprint on its original basis.

The production frontend and eight interface tests passed. All 18 live Edge tests used the installed Explorer, whose health endpoint confirmed the exact application and engine revisions. `jcmd` measured 1,073,741,824 bytes of maximum heap. The installed research CLI verified the structural controls and revision-bound native receipt with byte-identical repeated output. The first focused compilation required the payer argument on the fixture's native-object lookup. The subsequent focused run passed both the resource and prior cross-card death suites. [Verification receipt](evidence/resource-mana-verification.json)

## Next research question

A standalone fixed activation is the next useful comparison. Argentum captures activation spending differently from spell casting. A source-grounded activation control could establish which of the current unit and generation checks transfer to its native payment evidence.
