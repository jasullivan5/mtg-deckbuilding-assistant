# Marginal contribution of a second Goblin Bombardment

## Design

Use the Carrier Thrall deck and passive opposing shell from PRs #132 and #133. Rebuild the naturally reached tight-main checkpoint at engine seed `402007`, policy seed `412007` and native submission 333. Then replay the 48 submissions in PR #133's adaptive ordinary suffix `1402138` and verify both frozen digests. Recover the priority window immediately before submission 41 of that suffix. The recorded action is an activation of the Scion-funded Bombardment `e10`, sacrificing Cutthroat `e7` and aiming at the opponent. [Adaptive continuation report](MODEL_C_ADAPTIVE_CONTINUATION.md) · [Frozen evidence](evidence/model-c/adaptive-continuation-receipt.json)

At that later checkpoint, enumerate native Bombardment completions with the exact payer and target. Fork the observed action and the matching action from the earlier copy. Compare the ability resolution, death trigger, life changes and state at stack settlement. The comparison follows each native ability object and each source. The checked state projection includes priority, step, life, boards, tapped objects, mana totals, hands, graveyards and stack. Exact state digests preserve other engine distinctions.

Return to submission 333 and test ordinary play, one pass, the original outlet targeting the opponent and paying with the Scion, and minting one colorless from the Scion followed by the witnessed cast. The latter submits the cast and lets the usual policy handle resolution. Branches use the three PR #133 suffix seeds `1402007`, `1402138` and `1402269`, with a cap of 72 native submissions per lane including the opening. This covers the earlier use at 46 submissions with room for responses or development. The matched seeds let each opening be compared under the same continuation policy. The sampler varies legal completions in ordinary play after the opening. Fixed allocation suffices for the known witness, and every lane receives the same depth limit.

### Prepared pressure

Preserve the natural root as a separate reference. For the controlled comparison, add a native Disenchant and a Plains to each prepared root using Argentum's card factory. The existing Mountain supplies generic mana. Prepared passive play leaves the same spell in the shell's hand. In prepared pressure, the shell casts that one instant at the first affordable legal priority window after the initial turn, aiming at the exact original Bombardment. All timing, target validation, mana payment, responses and destruction use Argentum. There is no other pressure, and the shell's ordinary priority and combat behavior carries over. Both preparations alter the real-object IDs allocated later, so comparisons under pressure use the paired prepared passive condition.

A separate prepared pair at the later activation checkpoint isolates the timing boundary. Execute the original outlet in prepared passive play. Under pressure, let Disenchant resolve and then try both original choices with the same payer and target. In a sibling branch, activate the original in response to Disenchant and let the stack settle. These controls distinguish a still-executable response from a later opportunity. [Native Disenchant definition](https://github.com/jasullivan5/argentum-engine/blob/0d00b3dbaae99eba0cdc6cff3278499e693ddd13/mtg-sets/1993-1999/src/main/kotlin/com/wingedsheep/mtg/sets/definitions/lea/cards/Disenchant.kt)

Native evidence separates a spell's entry, later availability of an outlet with a supported payer and target, accepted activations, resolved damage and linked drains. A drain requires an isolated resolved trigger from a sole recorded death in the sacrifice transaction. Damage requires the exact resolving activation, source and target. Whole-lane opponent life loss includes effects with other causes. The retained receipt names each opening, attempted action, terminal boundary, root and final digest, and scope of the recorded effects.

## Findings

### The original copy reproduced the witnessed effect

At the later natural checkpoint, both Bombardments offered the same completed action. The original `e23` could sacrifice Cutthroat `e7` and target opponent `e1`, just as the Scion-funded copy `e10` did. Each fork sacrificed that one creature, lost one opponent life and gained one focal life through trigger `e71`, and dealt one damage through the resulting Bombardment activation. Both ended at 20–17 with matching observed resources, zones, priority and empty stack. Native events named the chosen physical source, and the complete state digests differed. This establishes substitution for this payment, target and effect at this checkpoint. The same payer was unavailable for a second use after either execution.

### The three investments converted the same Scion differently

Each cell has three matched suffixes. Damage denotes resolved opponent damage from a linked Bombardment activation. Drains count linked opponent life loss from a Cutthroat trigger that resolved following the outlet payment. Entries concern the exact additional copy `e10`.

| Opening | Natural passive entries | Natural passive damage / drain | Prepared passive entries | Prepared passive damage / drain | Prepared Disenchant entries | Prepared Disenchant damage / drain |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Ordinary | 1 | 2 / 1 | 1 | 2 / 1 | 1 | 1 / 1 |
| Pass | 0 | 0 / 0 | 1 | 1 / 1 | 0 | 0 / 0 |
| Spend through original outlet | 0 | 3 / 0 | 0 | 4 / 2 | 0 | 3 / 0 |
| Fund the second outlet | 3 | 0 / 0 | 3 | 0 / 3 | 3 | 0 / 0 |

- **Passing delayed commitment.** The Scion survived the opening pass in all nine lanes and was later sacrificed in all nine. The natural passive pass lanes yielded no linked drain or opponent damage. One spent the Scion on an activation targeting itself and then fizzled. In prepared passive suffix `1402138`, the same earlier Scion expenditure fizzled and the additional copy subsequently entered on submission 47 using mana from lands `e6` and `e2`. That lane demonstrates recovery of access through a different payment.
- **Spending through the original delivered an immediate effect.** The nominated payment resolved for one opponent damage in every lane, before the pressure could remove the source. The same creature was gone as a mana source, and no second outlet entered in those lanes within the budget.
- **Funding bought a lasting outlet.** The native cast used the Scion's colorless and Mountain `e2`. The new copy entered in all nine lanes assigned that opening, including all three under Disenchant. The natural passive and pressured funded lanes recorded no subsequent outlet activation. The prepared passive funded lanes recorded three linked drains from outlet payments and zero opponent damage from the associated activations. These results include ordinary choices after the prescribed opening. The successful ordinary suffix has a different policy continuation from the forced opening because the forced actions skip the sampler's initial policy draws.

### Redundancy preserved a later option, with uneven payoff

In the late prepared control, Disenchant resolved and moved `e23` to the graveyard. Resubmitting its exact activation rejected with “You don't control this permanent” and kept the Cutthroat intact. The surviving `e10` then used the exact payer and target, dealing one damage and producing the linked drain. A sibling branch activated `e23` while Disenchant was still on the stack and realized the same payoff before losing the source. The second copy therefore enabled that operation **after** removal. A payer already available before resolution also made it possible to use the first copy in response.

Disenchant removed `e23` in all 12 prepared-pressure lanes, between submissions 8 and 12. Only the four lanes in which `e10` had entered retained an outlet at the cut. The three forced funded lanes preserved the outlet but never reached a supported payment window after removal. Across the ordinary lanes, the one with `e10` reached three such windows. In suffix `1402138`, it spent Cutthroat `e7` at submission 46, producing an opponent drain at 48 and dealing its Bombardment point to the **focal player** at 50. That is a measured post-removal contribution with a cost and a detrimental target outcome. It is also the only observed post-removal activation. The pass and original-outlet openings produced no post-removal activation or outlet recovery.

The natural replay shows participation by `e10` and functional redundancy for the observed activation. The prepared forks show a distinct marginal capability at a later timing window. Turning that capability into a useful effect still requires a payer and target, and in this sample the immediate investment often went unused. The conditional counts apply to the tested checkpoint, interventions and policy seeds. The unresolved question is how often a new payable sacrifice becomes available after real outlet disruption, compared with situations where using the threatened outlet in response captures the same value. Performance effects remain open.

### Cost and coverage

Recovered the 333-submission prefix and the frozen 48-submission suffix in 0.45 seconds. The extra witness work plus frozen replay preparation used 81 local native attempts, including the 48 recorded suffix actions. Witness comparisons took another 0.04 seconds. The seven witness paths replayed in 0.49 seconds. The 36 sampled lanes used 2,592 native submissions in 1.89 seconds, including 0.84 seconds of offer enumeration. Replay took 2.44 seconds. All lanes reached their 72-submission boundary with empty stacks, zero rejected sampled submissions and zero native losses. The rejected original activation after removal remains in the witness receipt. The scenario worker took 5.58 seconds. [Native replay receipt](evidence/model-c/marginal-outlet-receipt.json)

## Reproduction

Use JDK 25 and clean Argentum `app-stable` at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The application base is the merge of PR #133 at `063759456cf8320ce6b5e68fe8a13e47bd058134`. The comparison is opt-in scenario code.

```powershell
$env:MODEL_C_MARGINAL_OUTLET = '1'
$env:MODEL_C_ADAPTIVE_CONTINUATION = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*MarginalOutletContributionTest' --tests '*AdaptiveContinuationTest' --tests '*NativeGameplayTest'
$xml = 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.MarginalOutletContributionTest.xml'
node docs/evidence/model-c/summarize-marginal-outlet.cjs $xml generated/marginal-outlet.json ba75a81199e94b9ed9d31b6d191f675eeb2f0a98 0d00b3dbaae99eba0cdc6cff3278499e693ddd13
```

All 19 focused tests passed in 4m 50s at application `ba75a81199e94b9ed9d31b6d191f675eeb2f0a98` and the engine revision above. The command includes PR #133's adaptive replay and the native gameplay regressions. The receipt generator validates the test result and the complete matched lane population. Full application, browser and catalog gates were unexecuted.
