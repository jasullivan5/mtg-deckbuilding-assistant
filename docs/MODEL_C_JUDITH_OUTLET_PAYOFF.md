# Outlet density and payoff access in Judith Commander

## Design

Start from the Judith, the Scourge Diva list in the established combat-resistance fixture. In each modified list, replace Goblin Piker at its original library index. Leave the ordered library, commander, pressure implementation and ordinary policy otherwise fixed. The passive shell leaves its blockers parked. The combat-resistance shell may stage Horned Turtle and Goblin Piker from turn four and make native blocks. [Complementary capability study](MODEL_C_JUDITH_COMPLEMENTARY_CAPABILITIES.md) · [Deferred attribution study](MODEL_C_JUDITH_DEFERRED_RESPONSES.md) · [Headless evaluator](COMMANDER_EVALUATION.md)

| Slot | Cost and body | Relevant capabilities and changes |
| --- | --- | --- |
| Goblin Piker | {1}{R}, 2/1 Goblin Warrior | Creature payment, including Goblin-restricted payments. Two printed power and no outlet or response. |
| Phyrexian Ghoul | {2}{B}, 2/2 Zombie | Free creature-sacrifice activation for +2/+2 until end of turn, including a possible self-payment. Loses the Goblin payment route and gains a Zombie body, another toughness and a higher mana requirement. Its Zombie type can satisfy Gravecrawler's graveyard casting condition. |
| Vengeful Bloodwitch | {1}{B}, 1/1 Vampire Warlock | Its own or another controlled creature's death can convert to one targeted opponent life loss and one life gained. Lowers printed power by one, gives up Goblin payments and switches the required color from red to black. Retains the two-mana slot and an eligible general creature payment. |

Bloodwitch was fixed before sampling. It supplies a death response with an existing analogue in Zulaport Cutthroat, includes creature tokens, and adds neither an outlet nor another produced body. Its opponent target is a native prerequisite. Cutthroat affects each opponent without targeting. Model A joins Goblin Bombardment to the prospective self, other nontoken and other token death responses. Model B checks the opponent life-loss objective on the actual ability path. All three cards pass effective Commander and Judith deck eligibility. The native control spends Bloodwitch and a different creature separately and verifies the targeted drain, controller gain and whether Bloodwitch remains available. [Bloodwitch definition](https://github.com/jasullivan5/argentum-engine/blob/0d00b3dbaae99eba0cdc6cff3278499e693ddd13/mtg-sets/2024/src/main/kotlin/com/wingedsheep/mtg/sets/definitions/fdn/cards/VengefulBloodwitch.kt)

Use 16 fresh matched seeds per configuration and condition, starting at engine seed `486000` and policy seed `496000`. Stop each game at 32 turns or 1,350 submissions, with a 60-second sampling guard per cell. Record controlled bodies and eligible offers at focal priority, observed slot access in hand, affordable native cast proposals, slot establishment, verified payments, structurally compatible responders and realization. An affordable proposal precedes native acceptance. A verified episode uses the existing opening probe and physical outlet/payer identities. Window totals are repeated observations. A game with a flag counts once. Selected activity outside the supported fixed single-creature nonmana activation scope remains in whole-game totals. A compatible death response describes Model A's prospective join before the engine announces or resolves it.

For each cell, screen natural empty-stack roots on turns 6–29. Prefer a verified slot payment with a prospective alternative, then one without. Ghoul's alternative uses the same payer through a different outlet. Piker and Bloodwitch use a second payer through the same outlet. After the initial run found no established slot card, the local screen also retained affordable slot casts. Prefer a cast beside an existing body for Ghoul, or beside an outlet or verified payment for Piker and Bloodwitch. Within each category use the first eligible root. This change reused the same broad seeds and policy.

From a cast root, resolve the offered cast in the native engine before enumerating supported payments. Include cast-and-retain and pass controls. Post-cast choices include up to two targets in native order and an alternate payer or outlet where offered. The capped downstream comparison branches at required target and commander-zone decisions. Ordinary suffixes start before the cast and may choose any available action. Each root compares equal attempted native submissions across these arms, with a 12-submission cap per path and shared cast-prefix submissions counted once. The narrower isolated reference uses one seeded completion for required decisions. Candidate roots and options are selected without using subsequent outcomes.

## Findings

### Ordinary gameplay

Each row has 16 starts. The slot columns count games with at least one focal window of the indicated kind. The selected and contributing columns count correlated episodes.

| Slot | Condition | In hand / affordable / established | Games with verified payments | Games with a verified payment and compatible response | Verified / persistent / selected episodes | Selected with linked contribution |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Piker | Passive | 3 / 1 / 0 | 13 | 4 | 87 / 67 / 48 | 10 |
| Piker | Resistance | 4 / 2 / 0 | 12 | 5 | 113 / 80 / 64 | 12 |
| Ghoul | Passive | 3 / 2 / 0 | 13 | 3 | 82 / 62 / 45 | 10 |
| Ghoul | Resistance | 4 / 2 / 0 | 13 | 4 | 110 / 78 / 63 | 12 |
| Bloodwitch | Passive | 3 / 2 / 0 | 13 | 4 | 82 / 60 / 44 | 11 |
| Bloodwitch | Resistance | 4 / 3 / 0 | 12 | 5 | 109 / 75 / 61 | 13 |

The responder column includes bounded death responses outside the three measured objectives. The slot cards were available to cast at some windows and absent at all observed focal battlefield windows. No tracked activation used Ghoul as an outlet, no tracked sacrifice paid a slot card, and no objective was linked to Bloodwitch. In seed `486004`, the Bloodwitch list gained one additional linked life loss in each condition through Viscera Seer sacrificing **Blood Artist**. The changed list reached a different native sequence. The effect carried Blood Artist's stack identity and gives no credit to the substitution itself.

Whole-game observed token, noncombat damage and opponent life-loss totals were 9/30/14, 9/31/14 and 9/31/15 for Piker, Ghoul and Bloodwitch in passive play. With resistance they were 21/20/13, 23/22/13 and 23/23/14. These totals include effects outside the bounded sacrifice scope and retain their attribution grades in the receipt. Passive focal combat damage was 123, 121 and 121. Under resistance it was 37 in every list with 32 staged block windows per list. All three passive lists reached a native opponent life-zero loss on seed `486010`. No resistance game ended in a loss. These similarities constrain the construction conclusion and leave room for effects in other starts.

There were 88 turn-limited, three terminal and five incomplete histories. Each passive list stopped once on an activation mana rejection at seed `486000` after 627 attempts. At resistance seed `486002`, the Piker and Bloodwitch lists stopped on unsupported turn-face-up offers at 385 and 652 attempts respectively. Ghoul's paired history reached the turn limit. The receipt keeps all five prefixes and all histories without a verified payment.

### Local comparison

| Slot | Root seed | Passive / resistance turns | Native submissions per method and condition | What the downstream branches established |
| --- | ---: | ---: | ---: | --- |
| Piker | `486002` | 24 / 18 | 4 | The cast resolved as a 2/1, with no supported sacrifice activation in the resulting state. |
| Ghoul | `486004` | 19 / 19 | 14 | The cast resolved as a 2/2. Three native payments separated pump, self-payment and a competing outlet. |
| Bloodwitch | `486002` | 22 / 24 | 4 | The cast resolved as a 1/1. Neither resulting state supplied a supported sacrifice activation. |

At both Ghoul roots, paying Viscera Seer to Ghoul left the new creature as a 4/4. Using Seer as its own payment instead resolved the scry activation and left Ghoul as a 2/2. Ghoul could also pay for its own activation, spending the body and leaving no Ghoul to receive the pump. Cast-and-retain preserved the 2/2 and the competing payment. The ordinary suffixes found Seer's self-payment with Ghoul still in hand. They left one Seer activation open at the submission cut in each condition. The two Ghoul roots showed a new use for the same scarce body alongside a redundant way to create the death. Neither root had a linked payoff that converted the death to a measured objective.

No ordinary checkpoint suffix established the slot, and no local branch recorded a linked token or opponent objective. All 18 downstream paths and 18 narrower isolated paths settled. All eight ordinary suffixes reached their submission checkpoints. The automatic completion of the selected prompts was sufficient for these paths. No qualifying downstream death-trigger target fork occurred. The prepared Bloodwitch control establishes conditional execution with a separate outlet and checks that sacrificing the payoff gives up its continued availability. Its measured drain does not establish how often that setup occurs in Commander.

### Contextual conclusion

These samples identify cast selection and complementary access as practical limits. The additional outlet demonstrated a native payment for a different effect once established. The additional payoff would extract life loss from an existing eligible death, with its own body as a possible payment. Neither substitution demonstrated a realized advantage over the baseline under the sampled policy. Bloodwitch's additional whole-deck life loss belonged to an existing card, and Ghoul's conditional pump was outside the measured objectives. The evidence supports using separate counts for access, legal execution, retention of a competing resource, and realized payoff when comparing deck slots. Same-seed branch outcomes are conditional reachability and do not estimate conversion frequencies.

### Costs and verification

The initial screen at `b7bae29a0e5598062506cde0a3503e5339fe7587` found zero slot-payment roots in 60.08 seconds of broad evaluation. Following cast offers at the measured revision preserved all 96 retained game records apart from observer time. The final broad run used 66,930 gameplay submissions and 586 opening probes in 53.91 seconds, including 1.16 seconds in the conversion observer and six broad replays. The local arms used 44 native submissions each for downstream, ordinary and isolated continuations. Measured arm times were 0.17, 0.10 and 0.15 seconds respectively, including local offer enumeration. Replaying the 44 suffix paths and their prefixes took 5.87 seconds. [Construction receipt](evidence/model-c/judith-construction-receipt.json)

All 28 focused tests passed in 4m 3s at the measured revision. The PR #138 study also ran under its original opt-in flag. Its retained gameplay observables, root digests and isolated native paths agreed with the historical comparison, and all 77 suffixes replayed. The full application suite and independent qualification were outside this verification.

## Reproduction

Use JDK 25 and clean Argentum `app-stable` at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The application base is `84c7562be3cc7276c2d897b10c6d9aaa20193579`, the merge of PR #138. The measured application source is `f1df247a3d16e5db46da9663138536b6379f1d02`.

```powershell
$env:MODEL_C_JUDITH_CONSTRUCTION = '1'
$env:MODEL_C_OPPORTUNITY_CONVERSION = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*JudithConstructionStudyTest' --tests '*CommanderSacrificeConversionTest' --tests '*CommanderEvaluationTest' --tests '*EvaluationAttributionTest' --tests '*NativeGameplayTest'
$xml = 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.JudithConstructionStudyTest.xml'
node docs/evidence/model-c/summarize-sacrifice-conversion.cjs $xml generated/judith-construction.json f1df247a3d16e5db46da9663138536b6379f1d02 0d00b3dbaae99eba0cdc6cff3278499e693ddd13
```
