# Alternative responses to native combat resistance

This study reuses the Judith sacrifice deck and turn-four resistance from the [Commander evaluation](COMMANDER_EVALUATION.md#matched-native-combat-resistance). The opposing shell and focal sampling policy follow PR #128. The comparison changes the first submitted response at a naturally encountered position. It uses the same native starting state, committed costs, physical objects and engine random state.

## Selection and verification

Scan Judith engine seeds `342000–342007` in ascending order with policy seeds offset by 10,000. Take the first qualifying checkpoint of each family. For direct removal, look at an empty stack in the focal player's precombat main phase for a single-target direct damage or destruction offer aimed at a staged defender. For a sacrifice response, look after blocks for a nonmana spell or ability with a native one-permanent sacrifice cost payable by the blocked attacker. For targeted responses, consider its blocker. The known Ghast observation supplies a separate predeclared case. Take the first natural Ghast death-mode prompt after combat damage from a staged blocker when the native choice offers both Treasure and a temporary shrink effect. Examine at most twelve completed candidates per window, in native offer order, and require the native executor to accept the proposed action from an immutable copy. A prospective candidate can fizzle or deal insufficient damage later. Eligibility does not consult outcomes from the uninterrupted game.

Compare expending the resource now with passing, or compare the two native Ghast modes after the same death. Keep the sampled action and exact unchanged suffix as a separate reference. The isolated probes use native passes and stop at the stack or combat-damage boundary, a required decision, or twelve submissions. The isolated shrink branch answers its native target prompt with the recorded blocker when available. The longer branches keep the normal sampling policy and use common suffix seeds `452001` and `452002`, with 40 turns and 1,800 cumulative submissions. Subsequent sampled choices and RNG consumption can diverge. Replaying from the full native initialization independently checks submitted actions, outcomes, events and state digests for the reference and each sampled sibling. The opt-in study leaves production sampling defaults alone.

The receipt separates mechanical observations from the evaluator's existing evidence grades. A same-transaction token entry and resolution is a lead for inspection. Physical use requires a matching battlefield visit on departure or damage. Spell payment from a token requires a native spent-mana source ID.

## Shambling Ghast and predefined token registration

Argentum executes Shambling Ghast's selected Treasure mode through its predefined-token executor. The executor looks up the native template by name. The PR #128 evaluator initialized its execution registry from the two deck lists, leaving out the predefined tokens. A modal decision and an ability resolution event can therefore appear in the historical trace even when the nested token instruction produces no state change. The historical receipt remains evidence of that run.

The evaluator now supplies the native predefined token templates as fallback definitions. Physical deck definitions keep precedence for names shared with a template. The fix applies to all Commander evaluator conditions. The underlying gameplay sampler, pressure condition, objective definitions and native engine revision are shared.

The exact Judith seed pair `342001/352001` matched through submission 191 under both registries. Horned Turtle `e197` killed Shambling Ghast `e41` at 189. Its selected mode resolved as stack object `e205` at 192. Under the old registry that transaction emitted no entry and the state had no Treasure. With the template registered, it emitted a battlefield entry for Treasure `e206` and the token was present in the state. Model A independently locates the creation instruction at `script.triggeredAbilities[0].effect.modes[1].effect`.

Registering the token exposed a second application boundary. Argentum omits the explicit color list for an unrestricted mana offer and can ask for the color after the activation pays its cost. The evaluator previously stopped on that offer. The bounded Commander completion now submits the selected native activation and samples a single color from the native prompt. Other sampling variants retain their defaults. The packaged corrected run recorded `e206` tapped and sacrificed at 193 and one blue mana with source `e206` at 194. No later cast named that ID as a payment source in that history. Explicit color completion remains limited to single-color prompts.

## Checkpoint evidence

**Remove now or wait.** At turn 20 in seed `342000`, after submission 407, the focal player could cast Doom Blade `e61` at Horned Turtle `e150`, cast a creature, tap mana, or pass. The unchanged trajectory tapped for black, cast Doom Blade at 448 and cleared the Turtle at 450. The isolated immediate intervention spent two mana at 408 and destroyed the Turtle at 410. The isolated pass preserved both the spell in hand and the blocker in play. Neither isolated action changed life totals. The sampled pass branches eventually spent the same physical Doom Blade and removed the same blocker at 412 and 452. Opponent life at the horizon was 26/39 for immediate removal and 30/31 for passing, ordered by suffix seed. The direction changed across suffix samples. No branch produced a native loss.

In pass suffix `452001`, a subsequent Shambling Ghast resolution created Treasure `e229` at 882. The token was sacrificed at 886, supplied one mana at 887, and the Goblin Piker cast at 891 named `e229` in its native spent-mana source set. Its creation and use followed intervening sampled decisions. Removing the Turtle earlier has a direct, replayable mechanical effect. The later Treasure expenditure is an observed continuation, with insufficient evidence to attribute it to the original pass.

In pass suffix `452002`, the Turtle remained to block Yahenni `e22` at submission 419 before removal at 452. Its temporary survival altered which combat exchanges remained reachable. Both pass suffixes therefore spent the same removal later, with different opportunities in between.

**Treasure or shrink the blocker.** At turn 10 in seed `342001`, after submission 189, the Ghast was already dead. The unchanged continuation chose Treasure. The isolated Treasure branch created `e206` and left Horned Turtle `e197` at four toughness. The isolated shrink branch targeted that Turtle and reduced its toughness to three without a token entry. Both branches left the Turtle alive and life totals at 41–40. In both sampled Treasure continuations, the token was sacrificed and produced mana. Neither showed a later cast with `e206` as a payment source. One Treasure continuation ended in a native opponent life-zero loss after the Turtle blocked again and was later destroyed. The other Treasure continuation and its paired shrink continuation both stopped at 40–29 life. No part of the recorded mana chain ties that favorable closing result to spending the Treasure.

## Assessment and limits

The bounded scan used 7,043 native submissions across eight starts. Seven reached the scheduled horizon and seed `342002` stopped on `Turn face-up ({B})`. No eligible sacrifice of a blocked attacker was found under the screened conditions. The two chosen checkpoints supported ten verified full-history replays, including two unchanged continuations that agreed with uninterrupted gameplay. Seven of the eight matched suffixes reached the horizon and one ended in a native opponent loss. The focused study took about 23.1 seconds, including sibling probes and replay verification. The receipt retains sample seeds, exact proposals, stop reasons, digests, and selected resource and objective observations. Branch objective attribution is recorded from the checkpoint forward. A payoff that depends on an entry or trigger before the checkpoint may therefore lack a linked-production grade.

The study distinguishes paying early from eventually paying the same cost, and distinguishes creating a mana resource from using its mana in a spell. The downstream results varied even with matched seeds. They support comparing these particular resource decisions in context. Comparisons of effectiveness would need more independent checkpoints and follow-ups with clearly matched opportunity windows. A useful next increment is to target positions with competing legal uses for the same resource and verify at least one full expenditure-to-effect chain in each comparison.

## Reproduction and verification

Application base `a97110ad737c47b3e97d5fb4d92061cae4e325e4` is merged PR #128. The packaged correction and 33 focused regressions ran on `7299f11b273c1ab369f4f95d775e277e84524197`. The final two-checkpoint study and focused Treasure test passed on `b7570713924cc9088530375cc60ccd97e0269ba5`. Argentum was clean at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`, implementation SHA-256 `7f8bdcc7f994015af87a09e98a1d3ac533bebc8a93094638d0226eacbe68ffb0`. The packaged two-start run took 31.3 seconds and replayed both histories through their horizon. The intermediate registry-only build produced Treasure but stopped at the previously unsupported mana offer. The historical Escape regression now explicitly runs the original pre-template prefix and still verifies its four physical exile payments. Full-suite, catalog-wide and hosted verification were unexecuted. [Compact receipt](evidence/model-c/commander-resistance-responses-receipt.json)

```powershell
$env:MODEL_C_RESISTANCE_RESPONSES = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*CommanderResistanceResponseTest' --tests '*CommanderResistanceTest' --tests '*CommanderEvaluationTest' --tests '*EvaluationAttributionTest' --tests '*ResourceManaScenarioTest' --tests '*NativeGameplayTest'
# Study rows are in the CommanderResistanceResponseTest XML under build/test-results/test.
.\dev.ps1 installDist --offline --console=plain
$request = Get-Content docs/evidence/model-c/commander-resistance-request.json -Raw | ConvertFrom-Json
$request.decks = @($request.decks | Where-Object id -eq 'judith-sacrifice')
$request.conditions = @($request.conditions | Where-Object pressure -eq 'COMBAT_RESISTANCE')
$request.samples = 2
New-Item -ItemType Directory -Path generated -Force | Out-Null
$request | ConvertTo-Json -Depth 10 | Set-Content generated/commander-resistance-responses-request.json
& .\build\install\mtg-assistant\bin\mtg-assistant.bat research commander-evaluate --request generated/commander-resistance-responses-request.json --output generated/commander-resistance-responses-fixed.json
```
