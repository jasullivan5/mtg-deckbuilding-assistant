# Model C Krenko capability dependency

The deck reached native opponent losses without ever establishing Krenko, using existing creatures and independent token producers. Squee added a demonstrated attack-to-production route after Krenko died. The ordinary runs rarely established Squee and observed no Squee production. The comparison leaves the relative construction value of Squee and Mass Hysteria unresolved.

## Construction and protocol

The original library has Goblin Piker in the comparison slot. Mass Hysteria replaces the 2/1 Goblin body with a one-red-mana symmetric haste grant. Squee, Dubious Monarch replaces it with a three-mana 2/2 Goblin that has haste and produces a token when it attacks. The token enters tapped and attacking. This route requires establishment and a legal attack, and can feed subsequent Krenko counts or other creature-entry effects. Squee adds an optional graveyard cast for `{3}{R}` and four other graveyard cards. These are bundled changes in mana, body, timing and resources.

The candidate was fixed before gameplay. Model A identifies Squee's self-attack trigger, token placement and alternative casting requirements. Model B scopes creature-token and noncombat damage findings to the effectively Commander-eligible lists. Optional self-attack roots match a native self-attack trigger and a token finding at that exact ability path. A different family considers affordable casts of scoped noncombat damage permanents. The native offers and ensuing submissions determine which actions can execute. Coverage strata describe mechanics.

Run 14 matched starts per cell with engine seeds `751000–751013` and policy seeds `761000–761013`. Each of the three lists faces the parked-Bolt control and the existing live Bolt with earliest release at turn four. Each history is bounded by 40 player turns, 1,800 native submissions and a 60-second sampling guard per cell. Adaptive coverage uses 12 roots and up to 2,280 branch submissions per cell. Independently restarted ordinary references spend the same total native work as their respective integrated arms. Each cell audits one broad trajectory and its conditional paths. [Previous disruption protocol](MODEL_C_COMMANDER_KRENKO_RECOVERY.md)

The analysis distinguishes confirmed Krenko batches, batches linked to other producers, and observed tokens with unresolved origin. A native damage event can use a previously created token whose exact birth is known. Only such a join assigns damage to a producer. Noncombat source grades are retained separately. A native opponent loss is classified by observed commander establishment, activation, production, and linked token damage. The commander can contribute directly as a body in an otherwise unused production path. The classification makes no counterfactual necessity or sufficiency claim.

Forks vary native casts, activation, existing removal and recovery choices, and one legal optional attacker with mandatory attackers held fixed. A per-root shared submission span and common completed turn bound the paired comparison. Observations before the root carry through by verified native lineage. Damage in the final transaction describes how a recorded loss occurred. Earlier contributions and other causal prerequisites can still matter.

## Ordinary evidence

Each row contains 14 original starts. Production and damage counts stop at the actual native endpoint or cutoff.

| Slot and condition | Krenko entered / activated / produced | Named independent production games | Tokens total / median / largest | Krenko tokens | Opponent losses / without Krenko entry |
| --- | ---: | ---: | ---: | ---: | ---: |
| Piker, parked Bolt | 6 / 6 / 6 | 10 | 223 / 6.5 / 93 | 188 | 7 / 3 |
| Piker, live Bolt | 6 / 2 / 2 | 11 | 51 / 3 / 9 | 11 | 4 / 3 |
| Hysteria, parked Bolt | 4 / 4 / 4 | 9 | 170 / 2.5 / 68 | 142 | 6 / 2 |
| Hysteria, live Bolt | 4 / 2 / 2 | 10 | 43 / 2.5 / 9 | 11 | 2 / 2 |
| Squee, parked Bolt | 6 / 6 / 6 | 9 | 311 / 5 / 93 | 289 | 6 / 1 |
| Squee, live Bolt | 6 / 3 / 2 | 11 | 43 / 2.5 / 9 | 11 | 2 / 1 |

Twelve of the 27 native opponent losses across the cell rows occurred without Krenko entering. The other 15 had damage linked to Krenko-created tokens. The same seeds appear across constructions and conditions, so these totals describe recorded outcomes across cells. For example, seed 751003 followed the same closing route in every original cell. Goblin Rally and Siege-Gang Commander made seven tokens. Those sources accounted for 16 token combat damage across the game, alongside 30 from other creatures. The final transaction included damage from both batches and the Siege-Gang Commander body.

The displaced Piker was a contributor in its own right. In baseline unopposed seeds 751002 and 751012, it dealt 14 combat damage in each game, both with no Krenko entry. The first game also recorded 15 combat damage from Goblin Rabblemaster tokens and five inferred noncombat damage from Goblin Grenade. Squee was seen in hand in five games per condition, offered in two each, and established once unopposed and never under Bolt. That entry produced no observed Squee batch. Mass Hysteria established in five games per condition and coexisted with a still-sick Krenko's activation offer in one per condition. In the live Bolt case, that offer yielded no recorded activation or production. Both access and follow-through constrained the substitutions.

Krenko output fell from 188, 142 and 289 to 11 in each live-Bolt list. Meanwhile, 13, 11 and 17 independently attributed tokens were produced after targeted commander loss in baseline, Hysteria and Squee respectively. The original starts showed no verified damage from tokens retained across those losses. None of their opponent losses followed a tracked commander loss. The native losses under pressure instead came from histories where Krenko never entered or where it survived Bolt and its tokens contributed.

Squee's larger unopposed pool came from commander production in games where the slot supplied no measured token damage. Two matched seeds account for 102 additional commander tokens versus baseline. Omitting the largest total-token game per cell leaves 130, 102 and 218 tokens unopposed and 42, 34 and 34 under Bolt. Median native mana spent was 15, 15.5 and 13.5 unopposed and 18.5, 16.5 and 18.5 under Bolt. None of these summaries isolates the slot's effect. The live-Bolt opponent-loss fractions were 4/14, 2/14 and 2/14, with descriptive Wilson ranges of 12–55%, 4–40% and 4–40%. These ranges describe uncertainty within each cell.

## Conditional alternatives

- **A distinct Squee path.** In the modified live-Bolt list at seed 751006, an independent producer cast established Squee after Krenko's loss. At checkpoint 995 on turn 38, declaring Squee as an attacker produced one Goblin and linked it to one combat damage, alongside two from Squee. Holding the attacker produced neither within the common 12 submissions. Krenko had never activated in either history. The unopposed fork at 925 from the same seed also realized one Squee token and its combat damage. These are two observed contexts for the same mechanism. They did not reach a terminal from the Squee decisions within the shared windows.
- **Resources already in play.** In the Hysteria pressure list at seed 751006 and the Squee pressure list at seed 751012, starting at checkpoints 520 and 522 respectively, a token made by a subsequently lost Krenko could be committed to combat for one damage. The hold sibling recorded zero within the common submission span. The receipt joins each hit to the retained native token visit across the commander loss.
- **Recovery versus an independent producer.** At turn 34, checkpoint 723, seed 751010, each list could spend five mana to recast Krenko or three on Goblin Gathering. In the common 24 submissions, the new Krenko produced three, three and four in the baseline, Hysteria and Squee lines respectively. Goblin Gathering produced two in each. None of these alternatives reached opponent loss within that span. The decision changed immediate production and mana expenditure while leaving longer-run value unresolved.
- **Converting creatures through different payoffs.** At baseline pressure seed 751003, checkpoint 666, Goblin Rally produced four tokens and the continuation recorded four token combat damage in 24 common submissions. The Goblin Rabblemaster line produced one token and recorded three noncombat damage with Raid Bombardment as the native source. The latter is source-only evidence and does not attribute every point to the new token. In the Squee control at the same seed, a separate payoff-cast fork at 871 compared Goblin Arsonist, Goblin Rabblemaster and passing. The pass line closed within the common 15 submissions using already established creatures and independently produced tokens. The other lines reached loss later.

At matched work, integrated exploration exposed Squee production and use absent from ordinary play and displayed recoverable Krenko production alongside cheaper independent development. Additional ordinary starts also reached producer-use combinations missed by the forks. For example, the Squee pressure reference observed Battle Cry Goblin and Dragon Fodder production and combat routes absent from integrated coverage in that cell. The bounded evidence shows why diversification can matter even when the extra card appears rarely. It supports a broader set of reachable mechanical outcomes, with insufficient observed conversion to rank the substitutions. Squee's graveyard casting and the marginal effect of individual combat amplifiers remain unisolated.

## Cost and incomplete histories

| Slot and condition | Native submissions per arm | Broad / branch / branch-replay seconds | Ordinary seconds |
| --- | ---: | ---: | ---: |
| Piker, parked Bolt | 12,715 | 18.10 / 3.87 / 4.38 | 11.28 |
| Piker, live Bolt | 14,100 | 10.63 / 3.29 / 4.04 | 11.06 |
| Hysteria, parked Bolt | 13,117 | 9.64 / 2.25 / 2.72 | 10.71 |
| Hysteria, live Bolt | 14,251 | 9.84 / 3.17 / 4.00 | 11.25 |
| Squee, parked Bolt | 12,675 | 9.95 / 4.35 / 4.31 | 11.25 |
| Squee, live Bolt | 13,927 | 9.32 / 3.56 / 4.27 | 10.59 |

The 334 conditional paths used 13,392 branch submissions and included 279 decision cutoffs and 55 native terminals. Shared verification executed 38,824 submissions compared with 222,803 for separate full branch replays, an 82.6% work reduction. Each independent ordinary reference reproduced its original 14 paths by digest and used three or four additional starts. Broad timings include one broad replay per cell. Catalog and scoped discovery setup and report serialization sit outside the per-arm timers. Ordinary runs followed integrated work on the development host.

Six original histories stopped on the same Goblin Balloon Brigade mana rejection at seed 751004. Both Squee cells also stopped at an unsupported native mana-source decision at seed 751002, before Squee establishment or Bolt exposure. The receipt leaves the cause of that prompt unresolved. Removing those two matched seeds from all cells changes the unopposed opponent-loss counts to 6 / 5 / 6 and live-Bolt counts to 3 / 1 / 2 in Piker / Hysteria / Squee order. The sensitivity does not establish a construction effect. Ordinary and conditional cutoffs remain in the evidence.

## Reproduction

Use JDK 25, application revision `9c2a427bf4f5aa89dac2589d56a17c1d8561df87` and clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`.

```powershell
$env:MODEL_C_CAPABILITY_DEPENDENCY = '1'
.\dev.ps1 test --offline --console=plain --tests '*CommanderCoverageTest' --tests '*CommanderEvaluationTest' --tests '*EvaluationAttributionTest' --tests '*NativeGameplayTest' --tests '*CommanderSacrificeConversionTest'
node docs/evidence/model-c/summarize-krenko-dependency.cjs build/test-results/test/TEST-dev.mtg.assistant.scenarios.CommanderCoverageTest.xml docs/evidence/model-c/krenko-dependency-receipt.json
```

[Runnable request](evidence/model-c/krenko-dependency-request.json) · [Comparative receipt](evidence/model-c/krenko-dependency-receipt.json)

The focused run reported 33 passing tests, including the opt-in dependency study and native attribution and replay checks. The receipt regenerated byte for byte. The first two ordered libraries and both conditions matched PR #145, and the third library differed from baseline by one slot. Six historical opt-in study bodies returned early with their flags unset. The full application suite was outside the run.
