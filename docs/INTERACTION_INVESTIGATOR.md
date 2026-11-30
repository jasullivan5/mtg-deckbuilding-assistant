# Interaction Investigator

Start Explorer with `.\scripts\explorer.ps1` and select **Interaction Investigator** from **Developer research index**. Enter the exact name of a producing card, then choose **Find sacrifice abilities**. Select the activation if the card has several supported ones. Choose the event conditions and select **Find responders**. The screen works before a Commander discovery run.

The search covers one possible creature death from a supported activation payment, with separate payer, victim owner and trigger controller assignments. It uses the two-player model and the integrated native catalog. Commander eligibility is a separate check. **Any** and **Either** ask for at least one compatible assignment. Each distinct ability keeps its verdict and qualifying assignments. Card counts can overlap among categories.

## Try these searches

1. **Viscera Seer** with the same controller, **Another creature**, and **Token creature**. Filter for **Pitiless Plunderer** and open the ability. The trigger can create Treasure on resolution if the creature reaches the graveyard. Select **Recorded native examples** to inspect that particular token sacrifice and its resulting Treasure arrival.
2. Keep those event conditions and select **Known incompatibilities**. Filter for **Grim Haruspex**. Its trigger requires a nontoken creature. Change the token condition to **Nontoken creature** and run the search again to find the qualifying relationship.
3. Select **Mogg Fanatic** and choose **Producer itself**. Filter for **Zulaport Cutthroat** under the same-controller condition. The Fanatic has to supply its own sacrifice after legal target selection. Selecting **Another creature** makes the same payment incompatible.
4. Select **Viscera Seer**, then select **Needs interpretation** and filter for **Mayhem Devil**. Its native sacrifice event is outside the interpreted graveyard-departure family.

Each ability exposes target requirements, reasons, qualifying assignments and technical paths. A recorded example is linked by exact payment and response IDs, the applicable assignment, and the engine revision. It includes its original application revision and access to the retained trace. A trigger that reached the stack can still fizzle at resolution.

## Data and scope

`POST /api/v1/interactions/producer` validates the selected definition and returns its supported action IDs. `POST /api/v1/interactions/search` evaluates a selected ID under typed event conditions. It groups abilities by card, supports a responder-name filter, and returns up to 12 cards per page with every corresponding ability verdict. Both requests use Explorer's exclusive research worker and the existing JSON limits.

The first query builds a compact declaration index with the existing walker. Each search runs the same pair evaluator and keeps only its page of projected explanations. The verified baseline has 21,699 physical definitions and 1,184 candidate declarations across 1,149 cards. Of these, 311 declarations meet the bounded responder criteria prior to any producer or condition selection. [Frozen control expectations and source hashes](../src/test/resources/regression/interaction-investigator-controls.json) · [Cross-card death research](CROSS_CARD_DEATH_EVENTS.md)

## Observed searches

Each row evaluates **1,184 declarations on 1,149 candidate cards**. Counts are ordered as potential, incompatible and needs interpretation. A card can appear in more than one category. The recording column counts cards with at least one matching native example for the selected conditions.

| Query | Declarations | Cards | Recorded cards |
| --- | ---: | ---: | ---: |
| Viscera Seer, same player, any victim/token/owner | 302 / 32 / 850 | 300 / 32 / 828 | 4 |
| Viscera Seer, same player, another payer-owned token | 45 / 814 / 325 | 45 / 803 / 321 | 2 |
| Viscera Seer, same player, another payer-owned nontoken | 70 / 766 / 348 | 70 / 761 / 344 | 3 |
| Viscera Seer, opposing responder, another payer-owned nontoken | 29 / 958 / 197 | 29 / 939 / 196 | 0 |
| Viscera Seer, same player, responder itself, payer-owned nontoken | 250 / 165 / 769 | 250 / 163 / 757 | 1 |
| Mogg Fanatic, same player, another payer-owned nontoken | 0 / 1,184 / 0 | 0 / 1,149 / 0 | 0 |

The conditions materially change who qualifies. Grim Haruspex moves from incompatible to potential between the token and nontoken trials. Blood Artist accepts the opposing-player condition while Zulaport Cutthroat's controller restriction excludes it. The borrowed-creature query can show Zulaport's matching recording without confusing the last controller with the owner. Doomed Dissenter's self-death recording applies to sacrificing the responder itself. Elenda retains two distinct paths even when one remains unresolved.

The old pair CLI would require knowing each responder before investigating it. This screen surfaces the candidate population, compares conditions and lets a player inspect declarations and recordings on the same result page. The default query still leaves 850 declarations unresolved. Those rows reflect incomplete trigger interpretation, and the observed examples cover a much smaller population than the structural matches.

### Running Explorer captures

[Desktop match and recorded Treasure outcome](evidence/interaction-match.jpg) · [390 px token incompatibility](evidence/interaction-incompatibility.jpg)

![Interaction Investigator with Pitiless Plunderer's recorded token case](evidence/interaction-match.jpg)

## Verification

The clean tested application is `171155d1790b4843bf33fbf2b37b4a938b1ea4aa` on Temurin 25.0.4.1 with unchanged Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. PR #74 was merged at baseline `6eb645d65dd19f9afc23852294bbfaf85beb1b99`. Its resource CLI still loads the retained Sign in Blood observations on the candidate.

The installed CLI, 17 bootstrap guards, three Oracle snapshot guards and current catalog gate passed. The 947-test Kotlin suite passed across 135 classes. All 18 Discover reports agree byte for byte with the merged baseline, covering 7,728 Judith, 4,308 Krenko and 20,143 Kenrith physical cards per objective. Distinct full-size Judith reports decoded at 1 GiB and produced zero recorded changes. [Discover fingerprints](evidence/interaction-investigator-discover.json)

The production frontend, nine interface tests, 18 existing live Edge tests and the new live Investigator test passed. The first Kotlin compile required the activated ability's target accessor. The first browser run rendered the correct card, but its row-scoped selector included an ancestor. The corrected test passed against the same installed build and furnished both screenshots. [Verification receipt](evidence/interaction-investigator-verification.json)

## Runtime at 1 GiB

The first search took 7.8 seconds in the isolated run and 13 seconds while build verification was active. Warm requests took 18–89 ms across the 11 sampled queries. A full first page was about 34 KB, and the filtered controls were under 5 KB. The index remains available for later searches.

An isolated same-process check kept Judith's Discover result open while building the index. The existing result remained available. After collection, the measured heap rose from 393 MiB to 407 MiB. Two warmed Discover requests took 10.93 and 9.77 seconds before indexing, and 9.46 and 9.69 seconds afterward. This short local check found no slowdown and confirmed usable headroom within the measured 1 GiB heap. [Timings, heap samples and query details](evidence/interaction-investigator-runtime.json)

## Next research question

Use the three guided searches to assess whether players can explain the difference between an excluded trigger and an unresolved one. The unsupported sacrifice-event family provides a focused next candidate because the current interface exposes its gap beside already understood death triggers. Resource payment would require a separate expansion of the conditions and evidence shown.
