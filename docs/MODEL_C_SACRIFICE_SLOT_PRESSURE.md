# Replacement creatures under controlled pressure

This study reuses the three sacrifice-slot configurations from [PR #123](MODEL_C_SACRIFICE_SLOT_ALTERNATIVES.md). Each focal deck has eight Mountains, eight Swamps, four Goblin Bombardments, four Zulaport Cutthroats and four copies of its one candidate. The decks initialize independently under matched engine and policy seeds. Each run uses the expanded unframed EXTENDED sampler. [Predeclared study](evidence/model-c/sacrifice-slot-pressure-hypotheses.md)

## Conditions and attribution

The same two-seat shell appears in every cell. It starts with one Mountain moved to the battlefield and Geistflame and Shock parked in exile. These setup moves are artificial. Passive play makes empty combat declarations and passes. The active shell releases its designated original spell on the first native boundary leaving a focal replacement creature in play. It casts that spell on the first affordable legal offer listing an eligible replacement, using the first eligible physical object. Geistflame supplies one damage and Shock two. Each spell costs one red mana. Native timing, priority, payment, responses, damage and state-based action handling determine subsequent events. The shell spends each designated spell at most once and ignores flashback.

An assigned pressure cell, an artificial release, a native cast, contact, and death during the hit are distinct. A focal sacrifice during the response window can remove the target while producing an independent contribution. The receipt retains the target's observed toughness and tap state at the cast, hit amount, a target sacrifice before resolution, and linked token payment, mana, combat and drain evidence. Subsequent slot casts and completed replacement batches are counted after the pressure cast, including responses. Paired starts share actions and events through the first release boundary within each deck. The artificial zone change can advance native object generations before the actual cast. Across decks the same seed is a matched input.

The single conditional response detected by objective discovery supplies the native mechanism. The current deck comparison keeps the earlier distinction between the known fixed quantities and Shambler's unresolved positive quantity. The pressure exercises effects on the replacement body it actually produced. [Prior discovery and native evidence](MODEL_C_SACRIFICE_SLOT_ALTERNATIVES.md) · [Shell staging and native priority](MODEL_C_FOCAL_DECK_PRESSURE.md) · [Prior dose comparison](MODEL_C_PRESSURE_RESPONSE.md)

## Prepared defense and sampled pressure

A separate prepared control pays Bombardment with each candidate and keeps the resulting token's native tap state. It stages the opponent's declare-attackers step without an intervening untap and submits the same native attack with a 1/1 Raging Goblin. The Zombie blocks, kills it and survives. The Scion blocks and trades. The Squirrel is tapped, receives no block offer, and the focal player takes one. This isolates immediate defense. The shell in deck-origin play does not attack, so its outcome frequencies cannot measure this blocking difference.

The 18-game pilot was followed by 72 main histories. Each cell has eight starts. The three opponent-loss histories were the same matched starts at every dose, with two in Thrall and one in Shambler. All other main histories reached the horizon. The conditional pressure schedule reveals different contributions while leaving comparative win performance unresolved.

| Candidate | Condition | Released / cast / hit / killed | Target spent before hit | All replacements | Replacements after cast | Token Bombardment payments | Token mana |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Dissenter | Passive | 0 / 0 / 0 / 0 | 0 | 11 | — | 11 | 0 |
| Dissenter | One | 6 / 5 / 2 / 0 | 3 | 11 | 5 | 10 | 0 |
| Dissenter | Two | 6 / 5 / 2 / 2 | 3 | 10 | 4 | 8 | 0 |
| Thrall | Passive | 0 / 0 / 0 / 0 | 0 | 10 | — | 6 | 4 |
| Thrall | One | 6 / 3 / 0 / 0 | 3 | 11 | 1 | 6 | 5 |
| Thrall | Two | 6 / 3 / 0 / 0 | 3 | 11 | 1 | 6 | 5 |
| Shambler | Passive | 0 / 0 / 0 / 0 | 0 | 14 | — | 13 | 0 |
| Shambler | One | 6 / 4 / 4 / 4 | 0 | 12 | 4 | 8 | 0 |
| Shambler | Two | 6 / 4 / 4 / 4 | 0 | 12 | 4 | 8 | 0 |

- **Dissenter preserves the body when one point lands.** Both hits at the lower dose left the Zombies in play at the hit boundary. The two hits at the higher dose killed them. Three of five targets in each dose were spent before contact, so durability alone misses how the deck responds.
- **Thrall offers more than one way to consume the token.** The targeted Scions were spent on Bombardment in all six cast histories. The ordinary policy also generated five colorless per eight pressured histories across all its Scions, versus four in the passive reference. That comparison does not assign a strategic benefit to the increase or infer that threatened Scions were turned into mana.
- **Shambler produces early bodies and exposes them earlier.** Release averaged turn 13.3 where it occurred, versus 17.2 for either two-mana card. All four targets per dose were tapped at the cast and died to the hit. Compared with passive play, each pressured Shambler cell still produced 12 replacements, including four after the pressure cast, while spending five fewer tokens on Bombardment. Release is conditional on development, so this compares realized timing under a common rule.

At Thrall seed `302001`, one damage was aimed at Scion `e69` on submission 482. It paid for Bombardment activation `e70` at 484, queued Cutthroat trigger `e71` and was already gone when the shell spell attempted to resolve. The activation later dealt a point to the opponent, and the game ended in a native opponent loss. The matched passive history won too. The resource identities establish the redirected contribution. They leave its necessity for the win unresolved.

The same-checkpoint fork at Thrall seed `301001` starts at submission 206, with seed `615001` for both suffixes. The cast arm submitted Geistflame at 207 and registered zero damage from it. The pass arm never cast the staged spell. Both reached the horizon at 20–15 and 20–16 respectively. That closely controlled first decision is attributable. The horizon difference also includes subsequent sampled decisions.


## PR #123 payment replay

Seed `292001/302001` stops after 504 accepted submissions at an attempted Goblin Bombardment cast. The full native offer marks it affordable and gives no auto-tap preview. Retrying the original AutoPay action reproduces the rejection. A native Scion activation from the same prefix sacrifices the Scion and adds one colorless. Repeating the same cast then succeeds and spends that colorless. The native solver deliberately excludes sacrifice-only mana sources from automatic payments. An affordable offer can therefore require a separate legal mana decision. Automatically spending the Scion would choose among meaningful alternative uses. The regression retains the original stop and the explicit successful sequence. [Related Skirk Prospector boundary](MODEL_C_SUCCESSIVE_BRANCHING.md)

## Reproduction and transfer

Use JDK 25, a clean Argentum app-stable and the application root.

~~~powershell
$env:MODEL_C_TOKEN_PRESSURE='1'
.\dev.ps1 test --offline --tests '*SacrificeSlotPressureTest' --tests '*SacrificeSlotAlternativesTest' --tests '*NativeGameplayTest'
Remove-Item Env:MODEL_C_TOKEN_PRESSURE
Select-String -Path 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.SacrificeSlotPressureTest.xml' -Pattern 'TOKEN_'
node docs/evidence/model-c/summarize-sacrifice-slot-pressure.cjs
~~~

Application main `e9b12118711dd71d8718654cf0447bf598fd5456`, measured scenario source `5d421ac98bc86bb61358587bceca04cbf71d4c80`, and clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The final command passed 27 focused tests. All 90 pressure-matrix histories and both fork suffixes replayed. The matrix and its replay checks used 46,147 sampled submissions including the pilot, with 36,916 in the main cells. The pressure experiment including replay took 38.5 seconds in the test worker. The initial prefix check reached past the artificial release and failed on differing native zone generations. The final check ends at the release boundary. Full application, catalog and browser gates were outside this test-only change. [Measurement receipt](evidence/model-c/sacrifice-slot-pressure-measurements.json)

The transfer candidates for more representative Commander decks are the staged native spell budget, matching the unopposed shell, and the identity-based record of responses and later resources. A concrete next increment is to compare two eligible Commander configurations under one repeated pressure opportunity per game and track recovery with a real alternative casting constraint. Representative tempo and win performance still require a wider environment and better coverage of incomplete native transactions.
