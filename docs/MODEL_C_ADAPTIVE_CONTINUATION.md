# Downstream contributions under adaptive continuation

## Design

Reuse three naturally reached checkpoints from PR #132. Start from the exact seed and submission prefix in its receipt. Reconstruct the root through ordinary native play, check the frozen state digest and use its existing actions for the alternative openings. The pressured Dissenter response incidence in that study was eight games and 17 windows. [Corrected substitution report](MODEL_C_CONTEXTUAL_CARD_SUBSTITUTION.md) · [Frozen receipt](evidence/model-c/contextual-card-substitution-receipt.json)

| Root | Engine seed | Prefix | Token | Question |
| --- | ---: | ---: | --- | --- |
| Carrier Thrall, passive tight main | 402007 | 333 | Scion `e69` | Does the Goblin Bombardment paid with this Scion eventually activate and deliver a linked effect? |
| Carrier Thrall, one-damage response | 402000 | 406 | Scion `e61` | What resolves after spending the same resource on mana, damage or passing? |
| Doomed Dissenter, one-damage response | 402000 | 405 | Zombie `e61` | What can this token do after surviving the hit, and what does spending it immediately achieve? |

Each root includes ordinary play, pass, paying Bombardment to target the opponent and paying it to target the sacrificed token itself. Thrall adds mana. The tight-main root adds an attempted direct cast and the two-action mana-then-cast opening from PR #132. The rejected direct cast consumes a native submission and closes the lane. The exact actions and outcomes are replayable. After the opening, every method draws ordinary unframed EXTENDED proposals, targets, payers and supported decisions. The scenario keeps the same controlled opponent as PR #132.

Every lane receives six common native submissions where executable. The method ledger counts attempted submissions, including atomic rejections. Extra submissions are allocated in blocks of up to six under the same quota per root. The fixed arm rotates through the shallowest lanes. The random arm draws uniformly among live lanes. The adaptive arm draws among live lanes with a tracked effect still on the stack, an established unused outlet, a surviving pressured replacement, or floating mana from the tracked Scion. Every third draw samples the full live pool, and an empty preferred pool also falls back to the full pool. These criteria use native effects already observed and the current state. The allocator selects which trajectory to extend. The gameplay sampler still selects each choice within it. [Prior allocation study](MODEL_C_CONTINUATION_ALLOCATION.md) · [Prior local decision coverage](MODEL_C_LOCAL_DECISION_COVERAGE.md)

Suffix policy seeds are matched across allocation methods and openings within each root. The scenario checks common-prefix actions and warm state digests and replays every resulting trajectory from initialization. Root recovery, native enumeration and processing, allocator work and replay are timed separately. The per-root method order rotates.

The pilot used one suffix per opening, a 12-submission fixed reference, and 181 native attempts per method. All 48 lanes replayed. The tight-main outlet entered but did not activate, even in the 30-submission adaptive lane. In the retained ordinary history from the same root, the next recorded Thrall sacrifice occurred 124 submissions after the checkpoint. The main comparison uses three suffixes per opening, a 36-submission fixed reference for each lane that can continue, and a 144-submission ceiling for any lane. This gives reallocation room to reach that development interval under the same total allowance. The pilot remains separate from the comparison. [Pilot receipt](evidence/model-c/adaptive-continuation-pilot.json)

### Attribution

Track the original battlefield visit, sacrifices and spent-mana sources. Distinguish a cast, its native resolution and battlefield entry, the first actual native activation, and resolved effects. Link activation payments and damage by exact stack object, source and target. Bind a Cutthroat payoff to the sole recorded battlefield death in the outlet payment transaction. When linked damage produces a sole recorded battlefield death of either candidate, follow its own trigger through resolution and native token arrival. Source or trigger ambiguity leaves the downstream fact unassigned. Opponent damage, focal damage and creature damage or removal have separate coverage labels. Effects already on the stack at the checkpoint enter the attribution only for the identified pressure spell. Native player losses are trajectory outcomes. Coverage counts distinct outcome types within each root and then sums those counts. The receipt lists counts and denominators over the seeded lanes for each opening and allocation policy.

## Findings

**The Scion-funded Bombardment eventually dealt damage and enabled a drain in one seeded continuation.** At the tight-main root, ordinary suffix `1402138` spent Scion `e69` for colorless on submission 1 after the checkpoint. The cast on submission 2 named `e69` and Mountain `e2` as spent sources. Bombardment `e10` entered on submission 4. On submission 41, that physical outlet sacrificed Cutthroat `e7` targeting the opponent. The linked Cutthroat trigger `e71` drained on submission 43, and Bombardment activation `e70` dealt another point on submission 46. The two effects dealt one damage and one life loss to the opponent, and the drain gained one life for the focal player. The payment consumed the Cutthroat. The three forced direct-cast lanes in each allocation arm stopped at the first attempted submission on native AutoPay rejection.

The fixed and random arms observed exactly the same actions in this ordinary lane until they stopped at 36 and 18 submissions. Adaptive allocation extended the lane to 48. Across all openings at that root, six of 21 lanes per method established the Scion-funded outlet during the common six-submission window. One of those six activated and resolved the linked effects under adaptive allocation. The two references recorded zero such uses. The seeded result demonstrates the subsequent use of the exact outlet, with no gameplay change from the allocator.

**Retaining a Zombie preserved several actual downstream uses.** All three pass lanes at the pressured Dissenter root survived the hit under each method. Two of the three later spent the Zombie on an outlet. In suffix `1402131`, the retained token `e61` paid for activation `e62` after surviving Geistflame. Cutthroat `e28` drained on submission 4. The outlet killed Dissenter `e15` on submission 6, and its own trigger `e65` produced Zombie `e66` on submission 8. Every method reached that chain. The other spent Zombie in the pass lanes enabled an activation that fizzled. Spending the threatened Zombie immediately on the opponent-targeted outlet produced a linked drain, damage and a pressure fizzle in all three opener lanes. The self-target activation spent the Zombie and fizzled, with a separate death drain still observed.

**The Scion pressure responses settled within reach of all methods.** Passing let Geistflame kill the exact Scion in every seeded pass lane. The mana opening produced one colorless and fizzled the pressure spell in each lane. The opponent-targeted outlet opening produced a point of opponent damage instead, also removing the pressure target. The self-target outlet produced a fizzle after payment. The pressure mana lanes established no linked Bombardment cast using that Scion. The receipt leaves ambiguous Cutthroat responses unassigned when a matching trigger was absent from the payment transaction.

| Allocation | Native attempts | Root-specific outcome types | Types first covered after six submissions | Deepest linked stage at the tight-main root | Paths still with stack objects |
| --- | ---: | ---: | ---: | ---: | ---: |
| Fixed | 1,623 | 25 | 3 | 3, outlet entered | 2 |
| Random | 1,623 | 25 | 3 | 3, outlet entered | 7 |
| Adaptive | 1,623 | 28 | 6 | 5, damage and drain | 8 |

The three additional outcome types are the activation, drain and damage in one chain. Both references missed those types. Adaptive allocation missed no type reached by another method in this run. The three methods reached the same 6 types at the Thrall pressure root and the same 13 at the Dissenter pressure root. At tight main, adaptive selection made 72 of 90 extension choices at an unused new outlet, compared with 30 fixed and 23 random. It still chose 17 unflagged boundaries. The greater number of stack-bearing endpoints shows that allocating around the selected effects left other stacks unfinished. No tracked frontier there was waiting on a linked stack object at the cut. The longest allocated paths reached 36, 60 and 102 submissions respectively. Each method executed 1,620 of 1,623 attempted native submissions and closed the same three direct-cast lanes as rejected. The other 45 lanes per method stopped at their allocated budget. No native losses occurred.

The comparison advances contextual evaluation by linking a Scion payment to a later, attributable use of the outlet and showing a different route from surviving pressure to a new replacement. It also preserves the costs of both routes. The extra outlet's activation proves a contribution by that copy. The outstanding question is whether an outlet already available at the later payment window could have made the same contribution, and whether preserving the Scion or another resource instead changes the deck's sustained output. The reported lane counts are conditional on the selected checkpoints, opening interventions, policy seeds and allocation rules. They give neither independent gameplay frequencies nor evidence of a performance advantage.

### Computational cost

The three preparations replayed 1,144 native prefix submissions in 34.14 seconds including the first catalog initialization. The timed method work was 2.41 seconds fixed, 1.97 random and 1.75 adaptive. Offer enumeration accounted for 0.91, 0.81 and 0.73 seconds respectively. Selection itself took 4.2, 4.3 and 6.6 milliseconds. The allocation advantage is supported per attempted submission. Wall readings for this run include differences in the states visited and residual warm-up, so they give a limited basis for a speed claim. Fresh native replay of all 144 paths took 20.63 seconds. The study test worker took 61.22 seconds including preparation, execution, evidence and replay. [Main receipt](evidence/model-c/adaptive-continuation-receipt.json)

## Reproduction

Application base is merged PR #132 at `559497780799a6b8b48c3038b977dd32080eb53b`. Use JDK 25 and clean Argentum `app-stable` at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The study and its replay assertion run in the opt-in scenario source set.

```powershell
$env:MODEL_C_ADAPTIVE_CONTINUATION = '1'
$env:MODEL_C_SUBSTITUTION = '1'
$env:MODEL_C_LOCAL_RESOURCE = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*AdaptiveContinuationTest' --tests '*ContextualCardSubstitutionTest' --tests '*LocalResourceCoverageTest' --tests '*NativeGameplayTest'
$xml = 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.AdaptiveContinuationTest.xml'
node docs/evidence/model-c/summarize-adaptive-continuation.cjs $xml generated/adaptive-continuation.json 8d03788d6a10c182a47e710adc2f975b6104c142 0d00b3dbaae99eba0cdc6cff3278499e693ddd13
```

For the pilot use `MODEL_C_ADAPTIVE_CONTINUATION=pilot` and select just `AdaptiveContinuationTest`. Its application revision was `998f05f3c7f0c88113534e2441211d3b816505f6`. Replays use the frozen root receipt, the recorded opening actions and suffix seeds, and native event equality. The report generator keeps every lane, including rejections and incomplete stacks.

The focused command passed 21 tests in 3m 28s at application `8d03788d6a10c182a47e710adc2f975b6104c142`. The rerun of PR #132 matched all 48 retained game outcomes and eight root digests. The pilot passed its single opt-in test. The first compilation at `4aecc3b877cd4a87963fca79938cfbad830da976` stopped on a duplicate private test enum name. The measured revisions contain the renamed enum. Full application, catalog and browser gates were unexecuted.
