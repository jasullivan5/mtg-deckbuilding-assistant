# Model C sacrifice slot alternatives

This comparison starts with the Bombardment and Cutthroat deck from [contextual resource expenditure](MODEL_C_RESOURCE_EXPENDITURE.md). The candidate slot supplies a creature to sacrifice and can replenish the board after it dies. The study asks which contributions survive a substitution and which resource trade-offs become visible. [Pre-experiment design](evidence/model-c/sacrifice-slot-hypotheses.md)

## Candidates

A Judith-scoped configured own-creature-death response query checked a small shortlist for replacement bodies. Dissenter, Thrall and Blisterpod matched. Unlucky Witness had no emitted creature-token response in that scope. Blisterpod combines the lower mana cost with a Scion replacement, so it was left out to keep the two comparisons focused. Nested Shambler exposes a native source-power expression with an UNKNOWN verdict. It enters the experiment as a native boundary case backed by its scoped control. The gameplay deck uses the PR #122 two-seat population.

| Four-card slot | Cast and body | Replacement at ordinary printed power | Distinct use or dependency |
| --- | --- | --- | --- |
| Doomed Dissenter | {1}{B}, 1/1 | Untapped 2/2 Zombie | Fixed output. Larger replacement body for combat. |
| Carrier Thrall | {1}{B}, 2/1 | Untapped 1/1 Eldrazi Scion | Can spend the replacement for {C} or use it as a creature, including to pay for Bombardment. |
| Nested Shambler | {B}, 1/1 | One tapped 1/1 Squirrel | Token count follows the source's last-known power. Tapped entry delays blocking until the token untaps. Bombardment accepts a tapped sacrifice. |

Each deck retains the same 24 surrounding slots and opposing population. Whole decks initialize independently for each seed and candidate. Matching seeds controls the random input across arms while allowing legal choices and histories to diverge. All arms use the same expanded EXTENDED sampler, 24-turn horizon and 1,100-submission cap. Discovery describes the capabilities retrospectively and supplies no gameplay decisions.

## Native controls

In three separately prepared positions, the candidate pays for a native Bombardment activation aimed at the same opponent. A standing Cutthroat drains once and each candidate leaves a replacement. The replacement then pays for another Bombardment activation in a sibling arm. The observed immediate results are equal in that use, including for the tapped Squirrel.

From the same post-creation checkpoint, Carrier Thrall's Scion can instead be spent for colorless mana. One black mana is already available, so the additional colorless enables a {1}{B} Cutthroat cast. The initial checkpoint lacks enough mana for that cast. The mana branch consumes the Scion, triggers the existing Cutthroat, and foregoes using that body again for Bombardment or combat. Both other replacements lack a native mana action. The control isolates access to the cast and the choice of payment. It deliberately provides the black mana and the follow-up card.

## What happened in the sampled games

The 12-game pilot exercised all three replacement loops. The main sample used 24 independent starts per configuration across two seed batches. These are counts under the existing policy.

| Candidate | Cast starts / casts | Mana paid | Replacements / tapped | Replacement Bombardment payments | Replacement-death drains | Token mana | Slot combat damage | Focal losses |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Doomed Dissenter | 19 / 33 | 66 | 31 / 0 | 28 | 0 | 0 | 0 | 4 |
| Carrier Thrall | 19 / 32 | 64 | 31 / 0 | 9 | 1 | 21 | 0 | 1 |
| Nested Shambler | 24 / 52 | 52 | 48 / 48 | 38 | 6 | 0 | 43 | 1 |

No opponent losses occurred in the main games. Sixty-four reached the turn horizon. The Dissenter history at seed `292004` stopped at an unsupported combat damage decision and the Thrall history at `292001` stopped on a rejected auto-payment. This run did not isolate the cause of the auto-payment rejection. The two stops remain in the sample and are distinct from terminal losses. Slot combat damage includes the original creatures and their identified replacements. Shambler supplied 29 of its 43 damage from original bodies and 14 from Squirrels. Bombardment damage to the opponent linked to either slot body or replacement totaled 16, 7 and 10 for Dissenter, Thrall and Shambler respectively. Target choice and subsequent resolution affect those subtotals.

All 72 main games eventually offered the slot card. Average first affordable offer by batch was turn 9.92 and 11.42 for both two-mana cards, and turn 5.08 and 5.25 for Shambler. Shambler was cast in 24 starts and each other candidate in 19. The cheaper alternative therefore increased earlier availability and actual deployments in this population. Every linked Shambler death produced one Squirrel. This deck supplied no measured variation in the quantity from the power dependency.

The mechanisms were interchangeable for the fixed native use of one replacement body as a Bombardment payment. The full slot comparison exposed differences in speed, body quality, and what could be done with that replacement. Thrall had a colorless liquidity option and used it in ordinary play. Dissenter supplies a larger untapped body when blocking or enduring one damage matters. Shambler can put a body into the sacrifice loop sooner and has a tapped-replacement constraint when an immediate blocker is required. Those are suitability statements tied to native capabilities and these conditions. The sample provides no rank by deck strength.

At engine seed `291001`, Thrall `e10` paid for Bombardment at submission 150. Its trigger `e59` resolved into Scion `e60`, which supplied colorless mana at 153. A later Thrall in the same game produced Scion `e63`, which instead paid Bombardment at 200. The receipt links resource creation and use. It leaves the destination of fungible mana in that sampled game unassigned.

At engine seed `291009`, Shambler was cast on turn 1, and the separately initialized Dissenter arm first cast its slot card on turn 3. Shambler's Squirrel `e60` later dealt one combat damage and paid Bombardment at 247. Its death queued two Cutthroat triggers, `e62` and `e63`, each linked to its own resolved life swing. The Dissenter arm used its Zombie as a payment at 140. These are different native histories from matched seed inputs.

## Transfer and next increment

The measurement method transfers to other objectives when discovery can bind the cost or trigger, and the engine records the relevant object and resolution identities. The same replay can link a paid body to a later replacement, then to expenditure, resource production or damage. An affordance does not establish later use. An unsupported decision or rejected payment curtails the observation.

A useful next comparison is a fixed, legal pressure window that makes a replacement's immediate blocking or mana conversion consequential. Match pressure and horizon, then compare survival or resource use while keeping the three slots as the only construction change. If power modification is the objective, test Shambler's quantity binding under controlled source-power changes as a separate follow-on.


## Reproduction

Use JDK 25, the application root and a clean sibling Argentum checkout.

~~~powershell
$env:MODEL_C_SLOT_STUDY='1'
$env:MODEL_C_RESOURCE_STUDY='1'
.\dev.ps1 test --offline --tests '*SacrificeSlotAlternativesTest' --tests '*ResourceExpenditureTest' --tests '*NativeGameplayTest'
Remove-Item Env:MODEL_C_SLOT_STUDY,Env:MODEL_C_RESOURCE_STUDY
Select-String -Path 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.SacrificeSlotAlternativesTest.xml' -Pattern 'SLOT_'
node docs/evidence/model-c/summarize-sacrifice-slot.cjs
~~~

Application main `59ccbff75d42bc4118d5e03dde05a2bacd65b60c`, measured source `9150b77fc99ed575120d5d4618ebd94bd188efd9`, and clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The final run passed 24 focused tests, including the PR #122 replay regression with its opt-in enabled. All 84 slot paths replayed, and their state digests matched the initial run. The initial discovery assertion treated Shambler's quantity as MATCH and failed on the native UNKNOWN evidence. The final assertion preserves that boundary. The experiment and replay took 56.0 seconds in the test worker with 51,687 submissions including the pilot. Shared production extraction, gameplay and UI were outside the change, and the full application, catalog and browser gates were outside this verification. [Compact receipt](evidence/model-c/sacrifice-slot-measurements.json)
