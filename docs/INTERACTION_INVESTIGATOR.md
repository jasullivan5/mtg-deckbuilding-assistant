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
