# Model C resource investment and contextual effectiveness

Counter accumulation can leave a deck with less usable power in the current decision window. In the prepared Rishkar position below, the same creature can finance Bristly Bill's doubling or attack. The construction sample establishes that the integrated evaluator can expose and compare some of these choices. That sample leaves the relative effectiveness of the two packages open.

## Resource accounting

The historical exposure trace remains bound to application `fab46bd` and engine `0d00b3d`. At seed 841000, 13 accepted, individually submitted automatic activations of Bristly Bill resolved for 34,856 additions with zero spending events. The large recipients dealt zero opponent combat damage on that path. The trace has no payment receipts for those actions. Applying the printed price of five mana per activation implies 65 mana under the demonstrated payment path, but 65 is an inference about the old trace, and the historical game-wide total remains unresolved. [Original study and receipt](MODEL_C_COMMANDER_COUNTER_PLACEMENT.md#opening-exposure-diagnostic)

The integrated engine's activation payer first supplies or reads the pool, then deducts the cost. The resulting stack object records what was spent. The ordinary payment path omits its spending event, whereas scoped allocation already has one. Automatic and explicit source selection both tapped five Forests and left zero in the pool. Pool-only payment reduced six green to one. All three recorded five green on the activation's stack object, emitted zero `ManaSpentEvent` and zero `ManaAddedEvent` on the activation submission, and added two counters on resolution. With four floating green, the submission was rejected with the pool intact and no stack object or events. The correction makes the shared payer emit the measured positive spend after successful ordinary payment, using the same value as the stack object and preserving the existing scoped receipt.

Funding, expenditure and use remain distinct. The counter-dependent mana observer binds separately submitted production to Rishkar's grant. That covers one green visibly floated for an activation in the prepared position. A subsequent spend can consume it immediately. The observer does not enumerate every automatic funding source, and the spending correction does not turn it into a complete mana-production or nonmana resource ledger.

The five focused controls passed on the integrated distribution and with the changed payer from engine commit `988e0a1c8ccc86ed2b5ddc08b76add2e799a2826` compiled onto that distribution's classpath. Under the patch, every successful Bill case gained a five-green spending event, including the prepared doubling, while the rejection, counters, production signals and combat observations agreed. The fix covers the shared payment of individually submitted activations. Other payment paths, including repeated activations batched in one action, remain outside this evidence.

## Matched native gameplay

The request takes the first four matched seed pairs from the earlier 840000 block (engine 840000–840003 and proposal 850000–850003). It reuses both original 99-card libraries and the existing minimally framed policy, with the parked and Rishkar-targeting Bolt shells. The limits were 26 player turns, 800 submissions and 60 seconds per cell, with four fresh starts, three checkpoint roots and 192 continuation submissions per cell. The installed application was `3b0397054a35dd7b4dffc435b49a91a0dd6222d2`, whose tree is identical to merged main `d3de87db6f03be092ecb6391b231855b70758f6d`. The engine was `bcd946eae55c5a082d5930d759bf581129e8ee0a`.

| Package | Condition | Started / completed to horizon | Package offered / established | Mana spend receipts | Counters added | Counter-dependent mana produced | Opponent combat damage |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Direct | Parked Bolt | 4 / 2 | 1 / 1 | 31 | 3 | 0 | 15 |
| Direct | Rishkar Bolt | 4 / 2 | 1 / 1 | 31 | 3 | 0 | 15 |
| Amplification | Parked Bolt | 4 / 2 | 0 / 0 | 24 | 2 | 0 | 11 |
| Amplification | Rishkar Bolt | 4 / 2 | 0 / 0 | 24 | 2 | 0 | 11 |

The totals include observed play before the eight Forestcycling cutoffs, two per cell. There were no terminal losses. Bolt never released, so the paired shells supplied no estimate of removal effects. The sample spent 6,186 submissions on fresh histories and 768 on 32 continuations. Equal-work references used 6,954 submissions and reproduced all 16 broad endpoints. Broad trace replay used 1,608 submissions, and branch replay used 2,570. Discovery recovered the previous direct-placement and replacement findings for both packages.

At direct seed 840002, turn 4, the evaluator replayed all three openings from submission 55 through the common endpoint at 67. Crawler spent two and added one counter. Sakura-Tribe Elder spent two with no placement. Passing spent zero. None produced observed grant mana or opponent combat damage in that window. Crawler also established and attacked in the independent history. This shows an immediate objective return at equal cast cost and leaves the relative later usefulness of the two bodies open. In the amplification deck at seed 840000, the Bill and Barkhide Troll cast openings both spent two in (216, 232]. Only the Troll opening added a counter. The pass opening later spent one and also added one counter, illustrating that these windows include subsequent sampled choices. The Bolt arms shared those positions because pressure had yet to engage. [Bounded run receipt](evidence/model-c/commander-resource-investment-receipt.json)

## Prepared matched decision

The native control starts before combat with four untapped Forests, Bill and Rishkar, and a ready Runeclaw Bear carrying two counters. The opponent has no blockers. Rumbling Baloth is in hand. The lanes start from the same position and run through combat. They prescribe the opening expenditure and attack with the Bear when available. The pressure lane supplies one red to the opponent, resolves Bolt on Rishkar before the spend, attempts the now-unaffordable activation and then conserves. A separate activation probe at the next focal precombat main checks whether the Bear can still produce mana. This is a conditional control with a prepared board and one combat. It makes no frequency claim.

| Choice | Focal mana paid | Counters added | Green produced through Rishkar | Bear grant ready before combat | Opponent combat damage | Other realized contribution |
| --- | ---: | ---: | ---: | --- | ---: | --- |
| Double | 5 | 2 | 1, spent on Bill | No, Bear tapped | 0 | Bear grows from 4/4 to 6/6 |
| Develop | 4 | 0 | 0 | Yes | 4 | Rumbling Baloth enters |
| Hold | 0 | 0 | 0 | Yes | 4 | Four Forests stay available |
| Bolt, then hold | 0 | 0 | 0 | Grant lost | 4 | Rishkar leaves and Bill is unaffordable with four Forests |

Using the grant to fund doubling spends the Bear's current combat availability and adds no new mana recipient. Spending only land mana establishes another body and retains the attack. Before combat in the hold lane, the Bear's grant remains an available alternative to attacking. At the next focal precombat main the Bear produced one green in each unpressured lane, including the lane where it held four counters. After Bolt, the Bear still dealt four damage while its mana activation failed. The four damage includes the Bear's printed power. Delaying Bill, adding another mana source, or interacting with blockers can change the opportunity cost.

## What a deckbuilder can use

- For sequencing, check who is carrying the counters, which of those creatures must tap to fund the next play, and when the next attack or spend can occur. The prepared position demonstrates why the same counters can support combat or mana, and why removal can cut off one use while leaving the other.
- For construction, the direct package can supply a body and immediate placement in one legal action. The amplification package creates a reachable extra placement when a suitable second action occurs, as shown in the earlier controls. This small integrated sample rarely exposed either package and established no amplification permanent. It cannot tell whether those packages justify their slots relative to ramp or interaction.
- The most consequential remaining question is how often the same investment can buy useful mana or additional damage by a later turn against real blockers and removal. That calls for matched timing or recipient comparisons at positions with both a legal spend and a realistic attack, plus enough ordinary starts with package exposure to estimate frequency. This study does not establish a terminal preference or an optimal sequence.

## Reproduction

Use the normal clean sibling workflow on integrated engine `bcd946eae55c5a082d5930d759bf581129e8ee0a`. The measured installed application JAR SHA-256 was `ed11b929cde71b92fa70b93552a33b54a3cde0f8c26b7e5dc6915678beede08e`. A rebuilt application embeds its own revision.

```powershell
.\dev.ps1 installDist
$run = 'generated/resource-investment'
New-Item -ItemType Directory -Force $run | Out-Null
$tool = 'docs/evidence/model-c/commander-resource-investment.cjs'
node $tool request > "$run/request.json"
& .\build\install\mtg-assistant\bin\mtg-assistant.bat research commander-evaluate --request "$run/request.json" --output "$run/result.json"
node $tool summarize "$run/result.json" > "$run/receipt.json"
.\dev.ps1 test --tests '*CommanderResourceInvestmentTest' --tests '*CounterPlacementScenarioTest' --tests '*CommanderEvaluationTest'
```

The focused Gradle application run passed 25 tests on the integrated engine. The corrected payer and `ActivationCostsTest` were also compiled from the engine candidate and tested against the integrated distribution's unchanged dependencies using the JUnit Platform. All 75 native activation-cost tests passed in that run. The cold Gradle run on the native candidate was stopped during the rebuild of unchanged card-set modules after the standalone check passed. Full compatibility of a clean candidate distribution remains a pre-merge gate for the engine correction.
