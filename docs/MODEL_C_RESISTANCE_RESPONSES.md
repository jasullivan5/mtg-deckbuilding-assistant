# Alternative responses to native combat resistance

This study reuses the Judith sacrifice deck and turn-four resistance from the [Commander evaluation](COMMANDER_EVALUATION.md#matched-native-combat-resistance). The opposing shell and focal sampling policy follow PR #128. The comparison changes the first submitted response at a naturally encountered position. It uses the same native starting state, committed costs, physical objects and engine random state.

## Selection and verification

Scan Judith engine seeds `342000–342007` in ascending order with policy seeds offset by 10,000. Take the first qualifying checkpoint of each family. For direct removal, look at an empty stack in the focal player's precombat main phase for a single-target direct damage or destruction offer aimed at a staged defender. For a sacrifice response, look after blocks for a nonmana ability with a native one-permanent sacrifice cost when the blocked attacker can pay it. For targeted abilities, consider the creature blocking that attacker. Examine at most twelve completed candidates per window, in native offer order, and require the native executor to accept the proposed action from an immutable copy. A prospective candidate can fizzle or deal insufficient damage later. Eligibility does not consult outcomes from the uninterrupted game.

Compare expending the resource now with passing. Keep the sampled action and exact unchanged suffix as a separate reference. The isolated probes use native passes and stop at the stack or combat-damage boundary, a required decision, or twelve submissions. The longer branches keep the normal sampling policy and use common suffix seeds `452001` and `452002`, with 40 turns and 1,800 cumulative submissions. Subsequent sampled choices and RNG consumption can diverge. Replaying from the full native initialization independently checks submitted actions, outcomes, events and state digests for the reference and each sampled sibling. The opt-in study leaves production sampling defaults alone.

The receipt separates mechanical observations from the evaluator's existing evidence grades. A same-transaction token entry and resolution is a lead for inspection. Physical use requires a matching battlefield visit on departure or damage. Spell payment from a token requires a native spent-mana source ID.

## Shambling Ghast and predefined token registration

Argentum executes Shambling Ghast's selected Treasure mode through its predefined-token executor. The executor looks up the native template by name. The PR #128 evaluator initialized its execution registry from the two deck lists, leaving out the predefined tokens. A modal decision and an ability resolution event can therefore appear in the historical trace even when the nested token instruction produces no state change. The historical receipt remains evidence of that run.

The evaluator now supplies the native predefined token templates as fallback definitions. Physical deck definitions keep precedence for names shared with a template. The fix applies to all Commander evaluator conditions. The underlying gameplay sampler, pressure condition, objective definitions and native engine revision are shared.
