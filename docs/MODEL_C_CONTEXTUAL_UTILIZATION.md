# Model C contextual utilization

The previous study found more amplifier establishments by branching at casts, but no placements in those short amplifier windows. This experiment moves the checkpoint to a native placement prompt with a live modifier. [First-offer study](MODEL_C_CONTEXTUAL_EXPLORATION.md)

## Design

The natural witness uses the original amplification library and parked-Bolt shell at engine seed 840007 and ordinary proposal seed 850007. The evaluator uses Model B's scoped counter query to distinguish placement sources from modifiers. It then checks for a controlled modifier on the battlefield and a compatible native fixed-target prompt. The native placement observer binds the resolved amount, receiver and modifier increment. The branch choice comes from the prompt's own target list.

The main run uses application base `b2c82a44b73310a8de67d8fac159c193adeb3887`, test harness `3f7d65f75d38b8a1696d9f9808d23c8d91670975`, and merged Argentum `c9d40dbc163fb1ea486805b0c542027c98c2f7e4`. It enables native action completion and uses the existing Commander initializer, sampler and replay verifier. After the shared prefix, the two alternatives share proposal seed 860007 and stop at the start of turn 27, after the next focal turn. Each continuation is capped at 96 extra submissions. This is one deliberately selected natural position.

The prepared control uses Rishkar and cards from the original population. It starts before combat with a ready uncountered Runeclaw Bear, a ready Garruk's Companion with one counter, and one green available to cast Bond Beetle. Hardened Scales starts in play in the scaled lanes. Experimental comparisons vary the placement recipient, whether the new Bear grant is spent on Experiment One, whether the opponent blocks Companion with Rumbling Baloth, and whether Lightning Bolt removes Rishkar before grant use. Every lane declares the same Companion attack and measures through the start of postcombat main. The unscaled lanes change only Scales' presence in the prepared position.

## Natural checkpoint

The ordinary replay reproduced the archived 649-submission endpoint. The first matching prompt was Bond Beetle on turn 24 after submission 486. The spell had already been paid for and had entered the battlefield. Scales was in play. Llanowar Elves and Bond Beetle were both legal recipients.

Each fork used 58 further submissions and reached the start of turn 27. Each recipient received two counters, with one increment bound to Scales. Both windows recorded zero additional mana expenditure, zero attributable Rishkar-granted mana, and zero opponent combat damage. Equal objective realization did not identify a useful return in this observed window. The 765-submission shared replay verified the ordinary endpoint, the common checkpoint and both fork endpoints. This is a conditional witness and supplies no estimate of frequency.

## Prepared comparisons

| Placement and follow-up | Mana spent | Counters added | Grants ready before use | Grant mana produced and spent | Attack power | Opponent damage | Attacker survives |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| Hold, blocked | 0 | 0 | 1 | 0 | 4 | 0 | No |
| Bear, leave grant unused, blocked | 1 | 2 | 2 | 0 | 4 | 0 | No |
| Bear, tap and cast Experiment One, blocked | 2 | 2 | 2 | 1 | 4 | 0 | No |
| Bear, tap and cast, unscaled, blocked | 2 | 1 | 2 | 1 | 4 | 0 | No |
| Companion, blocked | 1 | 2 | 1 | 0 | 6 | 2 | Yes |
| Companion, unscaled, blocked | 1 | 1 | 1 | 0 | 5 | 1 | No |
| Companion, unblocked | 1 | 2 | 1 | 0 | 6 | 6 | Yes |
| Bear, Bolt kills Rishkar before use, blocked | 1 | 2 | 0 | 0 | 4 | 0 | No |

**Creating a capability.** A counter on the previously unmarked Bear opened a second legal Rishkar mana offer. Paying for Bond Beetle and leaving that grant unused produced the same combat outcome as holding the mana. Tapping the Bear put one green into an empty pool and casting Experiment One spent it and established the creature. The unscaled lane did the same with one counter. Scales' marginal increment supplied no extra mana for this line. Bolt removed the grant after the placement, leaving zero legal Rishkar mana offers at the use milestone.

**Strengthening a capability.** Companion already had a counter and trample. Putting the placement there left one Rishkar mana offer and increased its attack power. With the same 4/4 blocker and the native default damage assignment, Scales' extra counter increased damage from one to two and kept Companion alive. At the same six power, taking the block reduced damage from six to two. The survivor and damage differences are marginal effects within the prescribed comparison.

The eight prepared lanes used 173 submissions. They use staged two-player boards and do not measure Commander recasting or the earlier cost of establishing Hardened Scales. The zero-use lanes can still hold useful board pieces after the cutoff. The prepared spending and combat effects establish reachability; the natural suffixes retain seeded downstream choices, so differences across them would require additional controls to attribute. Neither panel estimates ordinary utilization rates or package-level effectiveness. [Retained receipts](evidence/model-c/contextual-utilization-receipt.json)

For sequencing, a first counter can matter more to mana than an extra counter on an eligible recipient, provided there is a legal, timely spend. For construction, the amplifier's marginal counter mattered at a specific combat threshold in this panel. The next useful step is to find a natural checkpoint with both a spendable new grant and a credible block, then compare the first funded action and combat milestone under the same opponent response.

## Verification

All 29 focused tests passed on the merged engine. Automatic, explicit-source and floating-pool Bill activations now require exactly one receipt for five green mana, and the short payment still requires no events. The prepared doubling checkpoint requires five spent and observes one separately produced green. The first control run treated native pauses as fixture failures; the rerun recorded those pauses and answered the prompts through the native processor. Both natural continuations completed their horizon with native action completion enabled. No engine or production sampler change was needed.

## Reproduction

Use JDK 25 and a clean engine checkout at the stated revision. Use the existing sibling workflow or set `ARGENTUM_ENGINE_DIR` and `ARGENTUM_CANDIDATE_REVISION` for an isolated checkout.

```powershell
$env:MODEL_C_UTILIZATION = '1'
.\dev.ps1 test --tests '*CommanderUtilizationTest' --tests '*CommanderResourceInvestmentTest' --tests '*CounterPlacementScenarioTest'
```

The `UTILIZATION` lines in `build/test-results/test/TEST-dev.mtg.assistant.CommanderUtilizationTest.xml` contain the compact experimental receipts. The opt-in flag enables the fixed natural replay. The prepared comparisons and strict payment checks run by default.
