# Native evaluation consistency and competing expenditures

## Scope and expectations

Compare the two existing Krenko reference and Judith sacrifice lists in the same Commander combat-resistance environment. Scan up to twelve Judith starts and twelve Krenko starts in their stated order, with separate engine and policy streams. Take at most three first qualifying checkpoints, from distinct starts, where two native activations can consume the same focal permanent: a mana activation and a nonmana activation. Also retain a pass at each root. Pick the first legal common payer and first legal supported target in native order. Select on available submissions, without inspecting subsequent outcomes.

A successful payment should remove the exact battlefield object and realize an effect appropriate to the outlet. The mana and nonmana options can have the same death-trigger inputs while contributing different direct effects. Mana realization and spending are separate observations. Passing should preserve the object at the immediate boundary. Later retention, consumption, combat participation, effects, and native losses may diverge. Count their frequencies only under the stated seeds, policy and horizon. Where multiple resources feed a single cast, attribute to the selected expenditure only with native source evidence and a uniquely identifiable contribution.

Use four common suffix seeds for each isolated choice, plus the original continuation. The evaluation distinguishes depth limits, curtailments and native outcomes. It may reveal a contextual trade-off even if there are few natural qualifying checkpoints or inconsistent downstream outcomes across samples.

### Follow-up after the empty Commander screen

The first screen found zero common-payer checkpoints across 24 Commander starts and 21,177 native submissions. The native mana enumerator can omit explicit sacrifice metadata on token self-payment offers. The follow-up accepts a token's fixed mana offer without that metadata only when an immutable native probe records the exact source sacrificed as its payment. This correction to study selection leaves ordinary gameplay decisions untouched.

Repeat the screen over the same Commander seeds. If fewer than three roots qualify, continue with up to twelve new starts of the established Carrier Thrall configuration from the sacrifice-slot study, using engine seeds `362012–362023` and the same 10,000 offset for policy seeds. That is a smaller native population with ordinary opposing play and a 24-turn horizon, kept separate from Commander resistance. It makes the two operations structurally more accessible. An Eldrazi Scion supplies one colorless mana when activating its own ability or can pay Goblin Bombardment's cost for one damage to a legal target. A live Zulaport Cutthroat may respond to either death via its independent native trigger. The same expenditure, retention and suffix evidence requirements apply. Four matched suffix samples per choice are fixed in advance.

## Initialization audit

The current `commander-evaluate` and `native-gameplay` commands share one native services initializer. It loads Argentum's predefined templates as a fallback beneath the deck definitions. Before this change, only the Commander evaluator used the fallback. Legacy test harnesses with their own deck-only registries remain available for exact historical reproduction. They should use the shared initializer when producing new measurements intended to include predefined tokens.

The old `native-gameplay` package replayed five resolved Strike It Rich spells in a prepared eight-start control without creating a native Treasure. The fixed command is checked against the same input. The engine revision and native spell definition are identical.

Earlier deck-only paths include the Commander feasibility, focal-pressure, pressure-response, and deck-comparison harnesses. Lists containing Wily Goblin, Deadly Dispute, or Shambling Ghast could be affected after a corresponding creation instruction was reached. The feasibility report's cited Ghast replay stopped before mode selection, so the registry correction alone could not extend that recorded history. The tested inline Goblin and Carrier Thrall Scion creation paths use native token instructions with embedded templates. Missing predefined templates do not explain the recorded Scion auto-payment rejection or erase the observed prefix actions. Older aggregate measurements keep their original provenance. This study reruns resistance and checks a direct `native-gameplay` control, with no wholesale rerun of the earlier harnesses.

The corrected prepared control created Treasure at the original resolution submission in all five casts. The other three histories retained identical final-state digests. All five producers subsequently encountered the generic reference sampler's unsupported any-color activation. This records a newly available decision and leaves the generic sampler's default coverage intact. The Commander evaluator already supports that single-color prompt through the opt-in completion from PR #129.

## Corrected combat resistance comparison

The packaged run repeated the original 32 starts, seeds `342000–342007/352000–352007`, conditions, 40-turn horizon, and submission limits. All 32 started. Eight native witnesses replayed. Six shared their entire recorded prefix up to a resolution where the corrected engine transaction added a Treasure entry. The resolving instructions were Wily Goblin in two passive Krenko traces, Deadly Dispute in one Judith trace per condition, and Shambling Ghast in one Judith trace per condition. The two retained resisting Krenko witnesses matched their historical final-state digests. In the six changed witnesses, creation is a directly verified correction. Later outcomes reflect choices now available, changed RNG consumption, and PR #129's bounded color completion. Thirteen of 32 histories changed on at least one retained summary measure.

| Deck and condition | Combat damage to opponent, old → corrected | Actual blocker windows | Creature tokens observed | Opponent losses | Horizon / incomplete after correction |
| --- | ---: | ---: | ---: | ---: | ---: |
| Krenko passive | 297 → 283 | 0 → 0 | 116 → 116 | 5 → 5 | 3 / 0 |
| Krenko resisting | 206 → 208 | 43 → 37 | 261 → 265 | 3 → 3 | 5 / 0 |
| Judith passive | 168 → 200 | 0 → 0 | 8 → 14 | 3 → 3 | 3 / 2 |
| Judith resisting | 79 → 62 | 22 → 16 | 9 → 17 | 0 → 0 | 7 / 1 |

The original sample's lower pooled combat damage and fewer native opponent losses under resistance persist. Absolute combat damage, blocker use, and some objectives vary. These are paired outcomes under the corrected sampling environment. The data do not isolate a Treasure's effect on total damage. Both Judith conditions still encounter the face-up offer at seed `342002`. Judith's passive seed `342005` newly stops at submission 886 on turn 40. A one-seed native replay verifies that Vampiric Rites `e84` was offered, the submitted AutoPay activation nominated creature `e85`, and native execution rejected its mana payment without emitting events or consuming the sacrifice. Offer affordability and immediate executable payment remain separate. That incomplete history stays in the denominator.

## Competing-resource findings

The follow-up still found zero qualifying roots across the 24 Commander histories. It found three during ten starts of the smaller Carrier Thrall population and stopped at the cap. The full follow-up screened 27,301 native submissions over 34 starts in 47.2 seconds including branch and replay work. The screening stops were 24 horizons, seven terminals, two face-up offers and one activation payment rejection. All 36 sampled siblings and the three exact unchanged continuations replayed. The prepared Strike It Rich control is separate from these deck-origin results.

At each root, both expenditures paid with the same physical Eldrazi Scion, and passing initially retained it. All twelve mana suffixes produced a colorless mana. None established an exact cast paid by that unit. The Bombardment action spent the same object and realized an attributable point of creature damage in eight suffixes, from two independent roots. In the third root, the first legally offered target was the Scion itself. Paying removed the target. The activation was accepted but yielded no resolved damage in any of its four suffixes. This unproductive legal option was retained as evidence of the sampling boundary. The existing death-interaction query independently binds Bombardment's sacrifice cost to a possible Cutthroat response when the payer and responder agree. No Cutthroat trigger was recorded on these immediate expenditure transactions.

| Engine seed and checkpoint | Immediate Bombardment consequence | Focal losses out of four mana / damage / pass samples |
| --- | --- | ---: |
| 362018, turn 24, after 643 | Goblin Piker `e48` died | 0 / 0 / 0 |
| 362020, turn 16, after 381 | Raging Goblin `e39` died | 3 / 2 / 4 |
| 362021, turn 17, after 377 | Paid Scion `e61` was also the target. No damage resolved. | 0 / 0 / 0 |

The payoff distinction is clearest at `362020`. The focal player was at six life. Immediate damage removed the opposing attacker, and two damage continuations reached the horizon. One mana continuation also reached the horizon. The result reversed in matched seed `462001`, where mana reached the horizon and damaging the attacker did not. Neither this root nor the other two produced an opponent loss. In every sampled pass continuation the original Scion was later sacrificed, and it dealt no observed combat damage. The unchanged continuations likewise spent the original physical Scion. Passing demonstrated retention at the first decision and opened later expenditures, with no observed combat return in these samples.

These replays establish when a legal payment realizes immediate creature removal, when choosing the payment destroys the effect's target, and when mana creation leaves downstream value unproven. They do not establish a preferred use of a Scion. Co-availability was sparse in the Commander workload even after native self-payment was observable. The smaller study gives three independent game histories and four correlated futures per action at each root. Late checkpoints, legal but self-invalidating target choices, and unverified mana spending limit stronger inferences. A useful next increment is to compare a mana branch at a checkpoint with a concrete payable follow-up and an alternative with a mechanically distinct realized effect, preserving all unsuccessful suffixes.

## Reproduction

Use application `447e8801a69917a4fb95ec9f9f0b9fa435e2888f` on merged PR #129 base `5f2d0655aff613a3f621290a5c30254e062ec183` and clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The corrected packaged resistance run took 93.4 seconds, including eight replays. The archived resistance baseline used application `530697a48b12b861ce0955ff646dea05a8615ddc`. The prepared CLI control used application `7299f11b273c1ab369f4f95d775e277e84524197` before the shared initialization change.

```powershell
$env:MODEL_C_COMPETING_RESOURCES = '1'
.\dev.ps1 test --rerun --offline --console=plain
.\dev.ps1 installDist --offline --console=plain
$cli = '.\build\install\mtg-assistant\bin\mtg-assistant.bat'
& $cli research commander-evaluate --request docs/evidence/model-c/commander-resistance-request.json --output generated/commander-resistance-corrected.json
node docs/evidence/model-c/summarize-commander-evaluation.cjs generated/commander-resistance-corrected.json generated/commander-resistance-corrected-receipt.json
& $cli research death-interaction --producer "Goblin Bombardment" --responder "Zulaport Cutthroat" --controller SAME --token TOKEN --output generated/competing-resource-death-relationship.json
```

The study emits `USE_SCAN`, `USE_ROOT`, and `USE_BUDGET` records into the CompetingResourceUsesTest result XML. The default native CLI control in the same test class supplies the exact prepared configuration. Its command can also be run at the pre-fix packaged revision with a fresh output path. The targeted Vampiric Rites replay uses the resistance request narrowed to Judith and `COMBAT_REFERENCE`, one start and one trace at seed pair `342005/352005`.

The full Kotlin suite passed on the production implementation at `447e8801a69917a4fb95ec9f9f0b9fa435e2888f` in 20m 45s, with 1,181 passes, no failures, and one opt-in catalog experiment skipped. The follow-up changed only the optional study harness and documentation. Its focused tests passed at `37bf0f8cc322102bc5e88df238b8a2cc9487e9c3` in 2m 53s. Production sources were identical across those revisions. The native package and targeted activation replay used the first revision. Hosted and separate catalog-wide verification were unexecuted. [Corrected resistance receipt](evidence/model-c/commander-resistance-corrected-receipt.json) · [Integrity and resource replay receipt](evidence/model-c/competing-resource-uses-receipt.json)
The follow-up reconstructed two of these Carrier Thrall checkpoints, enumerated the alternate targets, and found a fresh Scion payment that put a second Bombardment into play. The matched coverage evidence and separate prepared substitution control are documented in the [local decision coverage study](MODEL_C_LOCAL_DECISION_COVERAGE.md).
