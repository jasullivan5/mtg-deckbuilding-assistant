# Integrated decision coverage in Commander evaluation

## Method

Enable the optional `coverage` request on `research commander-evaluate`. The ordinary broad trajectories still use the existing policy and remain in the usual evaluation report. The extra report contains those trajectories' coverage, conditional branches, and an independently executed ordinary reference. This increment covers plain hand casts of permanents, fixed single-creature nonmana activation payments, and supported target and commander-zone decisions caused by such payments. It uses the existing mechanical declarations, native completion, physical-visit attribution and replay. [Headless evaluation](COMMANDER_EVALUATION.md) · [Establishment study](MODEL_C_JUDITH_ESTABLISHMENT.md) · [Deferred attribution](MODEL_C_JUDITH_DEFERRED_RESPONSES.md)

Consider focal empty-stack windows from turn four. Maintain a seeded reservoir of distinct prospective action profiles per game and family, capped at 64 profiles in each. Cast profiles distinguish declared outlet, death response and other permanent cards. Payment profiles distinguish the available native source/payer combinations. Reserve up to a third of the roots for establishment sources available in fewer original starts within their family, breaking ties with the separate selection RNG. Fill the remaining root budget across all families. Use supported initial casts, a different available cast, and pass. At payment roots compare up to three completions, including available targets, a competing outlet or a different payer, and pass. Submission checks and native resolution determine what actually happens.

Run ordinary play after each explicit choice in bursts up to 12 submissions. Favor shorter lanes with untested openings, an unresolved native stack or question, or a newly established permanent still present. Every third allocation considers all live lanes, and a lane can receive up to 144 submissions. From an organically reached continuation, each root can create an additional group at the first supported payment involving a newly established physical object, and one group at a supported deferred question. The payoff check includes a different creature whose expenditure matches the new response. These branches share their native prefix and inherit its outcome evidence. Card names identify receipts and equivalent profiles. The sampler makes the ordinary decisions between explicit interventions.

The reference executes ordinary play afresh from the same original seed inputs. It uses additional independent starts to spend the integrated arm's total number of broad gameplay submissions, native opening probes and branch submissions. Probe submissions are included even though their states remain diagnostic. The two methods can perform different amounts of analysis per native submission. Report wall time, discovery, continuation enumeration and replay separately. Shared prefixes execute once during exploration and are counted again only in verification replays.

Coverage keys are root-independent projections across the cell. Establishment requires a native battlefield move after a recorded cast. A quoted payment is separate from a realized physical payment. A competing-outlet key indicates the same physical payer had multiple sources in one window. A response key requires the exact native trigger context and stack ID. Objective keys distinguish general source evidence from linked sacrifice outcomes. Repeated keys use set union within cells. A key can collapse multiple targets, timings or states where its projection omits those distinctions. The path receipts retain exact actions, evidence grades, failures, shared actions and cutoff digests. Neither set cardinality nor the rate across related branches estimates a gameplay probability.

## Matched experiment

Use the fixed Judith baseline, Phyrexian Ghoul and Vengeful Bloodwitch substitutions from PRs #139–140, with passive or staged resistance. The 16-start development screen, at 12 roots and 2,400 branch submissions per cell, found no establishment of the compared slots. The measured run extends the same fresh inputs to 24 starts per cell from engine seed `557000` and policy seed `567000`, with 32 turns, 1,350 gameplay submissions and a 60-second broad sampling guard. It allows up to 18 roots and 3,600 branch submissions per cell. The branch and ordinary reference workers are bounded by submissions and starts. [Runnable request](evidence/model-c/judith-coverage-request.json)

## Findings

### Coverage under matched native work

Each entry is the number of distinct keys reached in that cell, shown as integrated / ordinary. Repeating a sequence in another branch does not add a key in that cell. The totals sum the six cell counts. They measure choice coverage, with no weighting for deck strength.

| Slot | Condition | Established card names | Executed payment and target keys | Linked objective chains |
| --- | --- | ---: | ---: | ---: |
| Piker | Passive | 43 / 43 | 63 / 66 | 16 / 17 |
| Piker | Resistance | 41 / 42 | 77 / 65 | 15 / 13 |
| Ghoul | Passive | 44 / 42 | 84 / 68 | 24 / 17 |
| Ghoul | Resistance | 44 / 43 | 64 / 68 | 14 / 13 |
| Bloodwitch | Passive | 44 / 42 | 69 / 62 | 18 / 15 |
| Bloodwitch | Resistance | 42 / 43 | 77 / 66 | 26 / 16 |
| **Total** | | **258 / 255** | **434 / 395** | **113 / 91** |

The original broad runs covered 332 payment keys and 76 linked chains. Integrated exploration reached 96 payment keys and 37 linked chains absent from the matched ordinary reference. Ordinary reached 57 payment keys and 15 linked chains absent from integrated exploration. The integrated arm reached 142 response keys compared with 131 for ordinary, while ordinary reached 14 linked token-reuse keys compared with 12 and 51 competing-outlet quote keys compared with 47. No arm observed a terminal player loss. These are differences in which state and sequence types each approach covered within the research budget.

All 144 broad histories reproduced when the independent reference began from the same seed inputs. The reference used another 36 starts to match the total work. There were three broad mana-rejection stops, six rejected reference histories, six reference budget cuts and 506 branch budget cuts. The remaining branches reached the turn limit. Receipt rows retain stop reasons and include histories without an applicable opportunity.

### What changed for the slots

| Slot | Broad games with affordable cast offer, passive / resistance | Broad games with entry, passive / resistance | Conditional paths with entry, passive / resistance | Independent reference paths with entry, passive / resistance |
| --- | ---: | ---: | ---: | ---: |
| Piker | 1 / 2 | 1 / 0 | 1 / 1 | 1 / 0 |
| Ghoul | 1 / 1 | 1 / 1 | 10 / 3 | 1 / 1 |
| Bloodwitch | 1 / 1 | 0 / 1 | 3 / 1 | 0 / 1 |

Each broad cell has 24 starts, and each ordinary cell has 30 starts including the original 24 seed inputs. These counts separate access from entry. The conditional column includes several paths that inherit the same entry. The broad sample often lacked an offer for the studied slots. For instance, Piker appeared in three resistant opening trajectories' hand observations and was offered in two. Neither of those offered games established it. The experiment records offered casts and intervening native decisions. It does not assign every absent offer to a particular timing or mana constraint. The previous cast diagnostics serve that narrower question. [Establishment study](MODEL_C_JUDITH_ESTABLISHMENT.md)

- **Piker.** The resistance branch established the creature from a natural offer, which neither ordinary arm did in that cell. No scoped payment or objective was linked to that physical input in the branch.
- **Ghoul.** In passive seed `557022`, a continuation established Ghoul and reached a later payment boundary. Paying Nested Shambler produced two linked creature tokens through Shambler's response. Another route spent Foulmire Knight and paused at Judith's target choice. Submitting opponent and focal player targets from that same boundary produced different effects. The opponent branch recorded one source-attributed noncombat damage. The activation's outcome remained open in the retained path. A related branch lost its creature target and Judith's trigger fizzled. Under resistance, Ghoul supplied payments, including self-payment, without a linked scoped objective in these branches.
- **Bloodwitch.** Directed play established it in the passive cell, where ordinary play left its cast opportunity unconverted. These branches supplied no linked payment-to-Bloodwitch drain. Both approaches observed Bloodwitch as a source of life loss in the resistance cell. The fresh evidence leaves the complementary sacrifice route unresolved in that cell. Ordinary play also reached linked chains absent from the directed arm, including Bombardment spending Mogg War Marshal and later spending its replacement token under resistance.

These results explain more of the available mechanical routes without establishing a stronger list. Ghoul's passive branches supply the clearest new link between a substitution, available payments and a later choice. Bloodwitch provides evidence of establishment and a slot-sourced payoff, with sparse opportunities linking it to the tracked payments here. Piker mainly supplies a body in this sample. The retention of scarce cast alternatives helped expose these possibilities. This experiment combines discovery, branching and allocation, so it leaves the contribution of each component to total coverage unresolved.

### Cost and verification

- Each arm used **122,295 attempted native submissions**. For the integrated arm that includes 100,166 broad submissions, 993 opening probes and 21,136 branch submissions. The 108 initial roots covered 13–15 original starts per cell. The 532 branches included 190 after-entry paths and 36 deferred-decision paths. The longest suffix had 128 submissions. Allocation extended a live established lane in 490 bursts and an unresolved stack or decision in 143.
- Timed integrated work was 108.81 seconds, comprising 86.26 seconds for broad evaluation and its six configured replays, plus 22.55 seconds for branch execution and observation. Discovery inside broad evaluation took 0.09 seconds. Ordinary reference work took 85.37 seconds. Offer enumeration accounted for 7.20 seconds of branch time and 39.64 seconds of ordinary reference time. The common catalog and structural discovery setup precedes these cell timers.
- Verifying all 532 branches took another 92.23 seconds and 242,561 native submissions, including 221,425 repeated prefix submissions. Replay is separate verification work. The reference matched the broad endpoints independently. At measured execution wall time the integrated arm reached about 3.99 distinct payment keys per second and the reference reached 4.63. The integrated arm yields additional types at equal native submissions, with higher measured execution and verification costs.
- The final opt-in test took 321.55 seconds. The focused run reported 27 passing cases, including default CLI behavior, native replay and attribution controls. The older conversion study's separate opt-in flag was off. The build's application label appends `+dirty` to the measured source revision with development files present. The full application suite and independent qualification were outside this verification.

The compact receipt keeps every endpoint, stopping reason, branch profile and coverage set. It keeps full actions and episode receipts for the slot establishment and new linked-chain witnesses, with sibling choices at their checkpoints. The CLI output can reproduce the full path list. [Measured receipt](evidence/model-c/judith-coverage-receipt.json)

## Reproduction

Measured application source was `2d8ae50bad6eb561dc3a79507a984c373f56f264`, on main base `f6505ccb8abd689b7ab9313c9e94ef9efa3e59af`. Build with JDK 25 and clean Argentum `app-stable` at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`.

```powershell
$env:MODEL_C_COMMANDER_COVERAGE = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*CommanderCoverageTest' --tests '*CommanderEvaluationTest' --tests '*NativeGameplayTest' --tests '*EvaluationAttributionTest' --tests '*CommanderSacrificeConversionTest'
$xml = 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.CommanderCoverageTest.xml'
node docs/evidence/model-c/summarize-commander-coverage.cjs $xml generated/judith-coverage.json
```
