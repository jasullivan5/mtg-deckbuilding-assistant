# Complementary capability availability in Judith Commander

## Design

Use the exact Judith, the Scourge Diva list from the established [combat-resistance request](evidence/model-c/commander-resistance-request.json). Use the headless evaluator's effective Commander legality checks, two-seat initializer, unframed policy, native decision completion, replay, and objective attribution. The paired shells share the same ordered library and parked defenders. In the pressure cell, Horned Turtle and Goblin Piker deploy at the existing turn-four gate and block through native combat. The passive shell leaves them parked. Neither shell pilots an opposing deck. [Headless workflow](COMMANDER_EVALUATION.md)

Recognize represented capabilities through Model A's sacrifice facts and bounded death-response declarations, and Model B's configured token, opponent damage and opponent life-loss queries. Keep declaration verdicts, path prerequisites and unsupported nodes in the receipt. The board measurements use projected control and creature type. A visible card is in the focal hand or command zone. A native cast offer is an affordable proposal at that priority window. An affordable proposal can still fail when submitted or need explicit payment sequencing. A mana route is a nonempty pool or offered mana ability. Mana spent and sacrifice-generated mana are counted from native transactions.

A standing outlet is a controlled permanent with a structurally matched nonmana activation that can choose a creature payment. Source-only sacrifices are a separate category. The first screen exposed a category error from treating sources such as Evolving Wilds and Mind Stone as creature outlets. The refined screen uses the existing source-card fact to exclude those noncreature self-payments. A possible payment pair requires a native affordable offer, fixed supported single-creature payment, eligible controlled physical payer and supported target completion. Activation pairs and sacrifice-spell pairs are counted separately. These broad quotes do not certify execution or resolution. Local executions and observed sampled sacrifices do. A death responder on the battlefield means structural availability. Token versus nontoken, self versus other, target, timing, controller and other prerequisites still apply to a particular death. Native events and the evaluator's evidence grades distinguish attributable realized effects from observation-only totals.

Record every observed focal offer window and game incidence separately. The same physical positions can recur. The body-without-outlet-access indicator requires at least one controlled creature, no standing outlet, no visible standing-outlet card, no affordable cast offer for one, and no supported nonmana payment pair for a spell or activation. It bounds the checked routes. It leaves other abilities, graveyard development, unsupported payments and future draws open. The opposite indicator requires a standing outlet and zero controlled creatures. Neither count alone establishes sustained limitation.

Use 32 player turns or 1,350 native attempts per start. The pilot uses four engine seeds per condition at `472000–472003`, with policy seed equal to engine seed plus 10,000. The main comparison uses fresh seeds `473000–473007`, same across configurations and conditions. Whole paths replay from independent initialization.

The corrected pilot completed all eight histories and replayed them. It used 5,520 submissions in 8.96 seconds of observed sampling plus 3.80 seconds of replay. Main-phase body-without-outlet-access occurred in one passive start across 34 windows and in two blocked starts across 37 windows. The reverse gap also occurred, in two passive starts across 131 windows and one blocked start across 121. This justified a matched one-slot outlet test while keeping both directions of scarcity visible. The pilot remained outside the main comparison. [Pilot receipt](evidence/model-c/judith-capability-pilot.json)

For local tests, take the first qualifying root per kind and condition in seed order, at turn six or later with an empty stack. Look for an affordable input cast with a standing outlet and no creatures, an affordable outlet cast with a creature and no quoted payment, or an offered sacrifice spell when no outlet is established. In the changed list, look for the first affordable Ghoul cast with a creature and no quoted payment. These choices are selected from the native legal offers before executing them. Isolate the first action and priority passes up to 12 submissions. Where it exposes an affordable activation, submit one native completion and follow its effects. From each root also sample the selected action, pass and ordinary play under two matched suffix seeds, capped at 42 submissions. Retain rejections, unresolved stack or decisions and the unmodified gameplay sample. The local check follows the supported fixed single-creature payments and a representative legal target. Unsupported costs, self-payment offers without chooser metadata and alternative target assignments remain coverage boundaries.

The construction comparison changes the single Goblin Piker slot at its original library index. Piker is a {1}{R} 2/1 Goblin Warrior that can attack and supply a Goblin payment. Phyrexian Ghoul is a {2}{B} 2/2 Zombie with a free activation that sacrifices a creature to give the Ghoul +2/+2 for the turn. The swap retains a printed creature slot, adds an outlet and changes its mana, type and combat profile. It gives up a cheaper Goblin and moves the slot's colored requirement from red to black. Spawning Pit had a Commander-format match and an UNKNOWN Judith deck verdict, so the experiment excludes it. Phyrexian Ghoul passes both effective checks and the native sacrifice fact query. [Goblin Piker declaration](https://github.com/jasullivan5/argentum-engine/blob/0d00b3dbaae99eba0cdc6cff3278499e693ddd13/mtg-sets/1993-1999/src/main/kotlin/com/wingedsheep/mtg/sets/definitions/p02/cards/GoblinPiker.kt) · [Phyrexian Ghoul declaration](https://github.com/jasullivan5/argentum-engine/blob/0d00b3dbaae99eba0cdc6cff3278499e693ddd13/mtg-sets/1993-1999/src/main/kotlin/com/wingedsheep/mtg/sets/definitions/usg/cards/PhyrexianGhoul.kt)

## Findings

### Complementary pieces often came apart

The reference's matched declarations identify eight standing outlets, four sacrifice spells and 14 battlefield death responders. The Ghoul adds a ninth outlet. The receipt preserves two unknown outlet declarations, two unknown death-response declarations and the unresolved mana-sacrifice declaration, along with other unsupported nodes. Standing outlet and responder counts describe available declarations. Native offer and resolution evidence still decide whether a particular outlet, payer and trigger can work together.

Each cell below contains eight independently initialized starts. Entries give games with at least one matching window / windows. The total is the number of observed focal offer windows. Categories overlap.

| Configuration | Condition | Total focal windows | Outlet in play | Outlet with zero creatures | Body and no checked outlet access | Same gap in own main | Offered activation payment | Offered payment with a responder in play |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Reference | Passive | 3,107 | 7 / 1,012 | 4 / 631 | 5 / 382 | 2 / 62 | 7 / 126 | 7 / 51 |
| Reference | Blocked | 3,164 | 6 / 1,018 | 4 / 626 | 5 / 530 | 2 / 72 | 7 / 105 | 6 / 37 |
| Ghoul | Passive | 3,094 | 7 / 1,126 | 4 / 635 | 3 / 380 | 2 / 62 | 7 / 156 | 6 / 69 |
| Ghoul | Blocked | 3,084 | 6 / 1,067 | 3 / 720 | 2 / 527 | 2 / 72 | 7 / 95 | 7 / 51 |

All starts reached a window with an offered creature cast. The reference had affordable standing-outlet casts in seven passive and six blocked starts. Visible outlet cards were also repeatedly unoffered while creatures were in play, across 628 passive and 474 blocked windows. These counts include timing restrictions and do not isolate a mana shortfall. The receipt separately retains native mana offers, paid mana, sacrifice-generated mana, and repeatable versus spell payment quotes.

### Local execution showed two real constraints and a substitute

- **An input in play needed an outlet.** At matched seed `473000`, turn 10, no supported payment was quoted before casting Bombardment `e48`. After entry, the native activation sacrificed Nested Shambler `e69`. Its death produced Squirrel `e204`, and the activation dealt one opponent damage. The link is visible in the exact native actions and events. The evaluator assigns the damage source-only and the token resolution-inference. Both conditions reproduced the sequence. The two pass suffixes in each condition produced neither effect at that root. Both ordinary suffixes produced a token, and neither produced noncombat damage.
- **The outlet needed a body.** On turn 12 of that matched seed, Bombardment was in play with no creature to pay with. Casting Goblin Piker `e77` supplied the exact payer for one native opponent damage in both conditions. Both passive choice suffixes converted the opening into one opponent damage. Neither blocked choice suffix did within its 42 submissions. Reachability under a local intervention and conversion under the sampler give different evidence.
- **A sacrifice spell could fill the payment role once.** At blocked seed `473006`, Altar's Reap sacrificed Persistent Specimen `e3` and drew Mountain and Terminate with no standing outlet. It consumed the creature and two mana and conferred no reusable activation. At passive seed `473003`, Bone Splinters accepted Shambling Ghast as both payment and target, leaving the selected target gone and a native mode choice pending. The isolated path grants no removal credit. It preserves a legal announcement with a self-invalidating target.

Six roots qualified. No modified-deck window met the narrower test for an affordable Ghoul cast with an existing body and zero supported payment quotes. Ghoul participation is measured in the independent gameplay sample. The results leave a Ghoul-specific before-and-after causal fork untested.

### The extra outlet saw use, with limited evidence of bottleneck relief

Ghoul cast and activated in three passive games and two blocked games, for four and two native activations respectively. It increased outlet visibility in both cells. Passive activation quotes rose from 126 to 156, with seed `473002` contributing a change from 30 to 78. Under blocking, quotes fell from 105 to 95. The number of games with any activation quote stayed at seven in each cell. The more specific own-main access gaps remained at the exact same counts in the same two seeds. The drop in game incidence across all priority windows came with little change in total gap windows. Under pressure, the modified list also spent more windows with an outlet and zero creatures, 720 versus 626.

| Configuration | Condition | Sacrifices | Tokens, observed | Opponent noncombat damage, observed | Explicit opponent life loss, observed | Focal combat damage | Focal mana spent / sacrifice mana | Opponent losses |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Reference | Passive | 51 | 16 | 19 | 1 | 84 | 132 / 4 | 1 |
| Reference | Blocked | 47 | 14 | 11 | 2 | 42 | 143 / 1 | 0 |
| Ghoul | Passive | 49 | 16 | 13 | 1 | 80 | 115 / 4 | 1 |
| Ghoul | Blocked | 45 | 14 | 8 | 3 | 42 | 132 / 2 | 0 |

All creature-token counts carried resolution-inference evidence. Observed noncombat damage contains attributed, source-only and observation-only amounts. In table order, 8, 3, 4 and 0 points carried full attribution. The receipt retains the remaining amounts and their grades. Both outcomes with an opponent loss came from the same passive seed, `473005`. There were no focal losses. Both blocked cells deployed defenders in all starts, recorded 15 actual block windows, and recorded nine focal deaths in staged-hit transactions. Blocked seed `473006` stopped on unsupported “Turn face-up ({B})” at 627 attempts in both lists. Modified blocked seed `473007` stopped on a native ability mana rejection at 518. Those prefixes remain in the comparisons.

The transfer produced causal evidence about an individual constraint and substitute inside a complete Commander list. It also revealed the limits of solving a complementary-input problem with outlet density alone. This swap produced more available outlets and actual use without reducing the own-main gap or improving realized token, sacrifice, combat or terminal outcomes in this run. Availability by zone, native payment and targeting checks, and identity-linked resolutions transfer to other capability pairings. Whether enough usable payer-and-payoff windows persist through disruptive gameplay remains open. The repeated windows and correlated continuations describe this policy and these roots.

### Cost and verification

The 32 main histories made 22,138 native attempts in 18.82 seconds of observed sampling, including 8.61 seconds of offer enumeration. Three atomic payment rejections were deferred and one ended a history. Fresh replay took 10.33 seconds. Six roots used 1,588 local and continuation attempts, including isolated submissions repeated for attribution, in 1.91 seconds plus 5.58 seconds of replay. All 46 branch paths replayed. Thirty-six reached the suffix cap, nine isolated paths settled, and one stopped at a pending choice. The study worker took 38.06 seconds. No prepared control was needed. [Main receipt](evidence/model-c/judith-capability-receipt.json)

The first pilot attempt at `5642e4d5be9f736026c2e72448e191dcd84cee0b` stopped on the Spawning Pit deck-eligibility assertion. The subsequent screen at `30bc33dc2552b87c2cb9fc15a1980f4ff2c598ef` completed and exposed the source-only classification issue. The corrected pilot and main comparison both passed at the revision below. All 22 focused tests passed in 2m 5s, including the headless Commander CLI and native gameplay regressions. Full application, catalog and browser gates were unexecuted.

## Reproduction

Use JDK 25, clean Argentum `app-stable` at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`, and application source `786e7dace4057e0e70fbdd59671e3272153c88ad` on merged PR #134 base `bc91539a45d9c9e8dbfd642d281d5c2908995172`.

```powershell
$env:MODEL_C_JUDITH_CAPABILITIES = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*JudithCapabilityStudyTest' --tests '*CommanderEvaluationTest' --tests '*NativeGameplayTest'
$xml = 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.JudithCapabilityStudyTest.xml'
node docs/evidence/model-c/summarize-judith-capabilities.cjs $xml generated/judith-capabilities.json 786e7dace4057e0e70fbdd59671e3272153c88ad 0d00b3dbaae99eba0cdc6cff3278499e693ddd13
```

Set the experiment flag to `pilot` and select only `JudithCapabilityStudyTest` for the separate reference screen.
