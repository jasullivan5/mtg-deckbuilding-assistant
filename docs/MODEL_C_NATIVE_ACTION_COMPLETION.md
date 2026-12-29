# Model C native action and decision completion

## Implementation

The [previous Rishkar study](MODEL_C_RESOURCE_INVESTMENT.md) ended eight of its sixteen starts at an affordable Forestcycling offer. Argentum's `CyclingEnumerator` already emits a `TypecycleCard` with the chosen variant, grant and payment mode. The old sampler selected that offer, then stopped because it had no completion branch for the action.

The Commander research request now accepts `nativeActionCompletion: true`. The sampler passes the selected typecycling template unchanged to `ActionProcessor`. Argentum handles the cost, puts the ability on the stack, and exposes the search after resolution. The existing search sampler can select an offered card or fail to find when the native prompt allows it. The sampler uses only the offered prompt and keeps casting, cycling and passing as separate choices.

The same opt-in extends the existing seeded library-order sampler to `OrderObjectsDecision` and `OrderTriggersDecision`. It shuffles the prompt's object IDs or trigger indices, with a 100-item limit. Each response remains a separate native submission under normal validation. Legacy requests retain their previous behavior and policy label. Manual trigger ordering is still a native setting and the evaluator leaves it alone.

Argentum's AI module offers wider facilities. `TrivialDecisions` exposes forced answers and could be useful as a small policy-neutral library API. `GameSimulator` can advance to a quiet state, which automatically passes priority and may answer prompts. `DecisionResponder` and `FastDecisionResponder` can rank targets, select defaults or score simulated outcomes. The evaluator needs its priority windows and submissions for intervention, budgeting and exact replay. It reuses the native enumerator, pending-decision contracts and processor directly, and adds no AI dependency. The native target completion helper is useful for finding a legal minimum assignment, but a minimum assignment alone would omit optional and alternative choices.

## Matched comparison

Each arm uses the same two original Rishkar constructions, parked-Bolt and commander-targeting Bolt conditions, and four engine and policy seed pairs (840000–840003 and 850000–850003). The horizon is 26 player turns and 800 submissions per start, with 60 seconds per cell. The first two starts in each cell are replayed. There is no checkpoint-branch search in this comparison. The only request difference is the completion flag.

Application base `adfc641ea4a4a38f204ca2f7cc40efa7332bf635` includes the prior Rishkar study. Both arms deliberately run on integrated engine `bcd946eae55c5a082d5930d759bf581129e8ee0a`, which predates the payment-telemetry change. [Application PR #156](https://github.com/jasullivan5/mtg-deckbuilding-assistant/pull/156) · [Argentum PR #16](https://github.com/jasullivan5/argentum-engine/pull/16)

The installed evaluator was application `b3dba97309e9ad01521a1b1f4d1924ac00718fa6` with JAR SHA-256 `22f13dd47abb040d2be4d1ea79cdd9484e5b5d7e3ef853fb5582cc3382e0a8a8`.

| Measure | Legacy | Completion enabled |
| --- | ---: | ---: |
| Fresh trajectories | 16 | 16 |
| Premature stops | 8 | 0 |
| Reached turn horizon | 8 | 16 |
| Accepted submissions | 6,186 | 8,952 |
| Native rejections | 0 | 0 |
| Gameplay time excluding replay | 6.31 s | 8.97 s |
| Gameplay time per accepted submission | 1.02 ms | 1.00 ms |
| Replay submissions / time | 1,792 / 1.41 s | 4,558 / 2.24 s |
| End-to-end time | 42.39 s | 45.56 s |

The enabled arm replayed the full legacy prefix for each previously unsupported offer. In each cell the same two seed pairs shared 402 and 46 native submissions respectively before that offer. In each of the eight witnesses the next action discarded Generous Ent, and the resulting stack ability resolved through a native decision that fetched a Forest and shuffled the library. All eight affected starts reached the turn horizon. The other eight game records agreed exactly. Both arms replayed their retained native histories successfully. The longer accepted suffixes account for 2,766 additional submissions. Per-submission timing is descriptive for these sequential JVM runs. [Matched run receipt](evidence/model-c/native-action-completion-receipt.json)

## Transfer and limits

The native controls also exercise both Igneous Pouncer variants through the same action template. Mountaincycling and Swampcycling load different native offers and return only their matching land. The controls exercise taking a card, making the optional empty selection, and native rejection of a card outside the offer. A real simultaneous-trigger control yields two different life totals under the two seeded trigger orderings. The object-ordering control checks the permutations and preserves an explicit stop beyond the size limit. Prompts with repeated object IDs also stay unsupported.

The matched experiment demonstrates recovered native play in this small Rishkar population. Trigger and object ordering are covered by focused controls. The experiment supplies no estimate of how often those decisions interrupt ordinary gameplay. Compound target requirements, complex cost choices, modal and X-cost offers, and decision shapes without a simple order or selection remain bounded or unsupported. An unsupported offer or prompt still ends with its name, and native validation still surfaces rejected submissions.

The next useful improvement is to select a frequent remaining cutoff from actual research traces and reuse native candidate or feasibility data for it. A reusable rules-engine API for bounded legal completions would be most valuable for multiple target requirements, where a single minimum solution leaves meaningful alternatives unrepresented.

## Reproduction

Set `ARGENTUM_ENGINE_DIR` to a clean sibling checkout of the pinned engine and set `ARGENTUM_CANDIDATE_REVISION` to that exact full SHA. Use JDK 25 and Node 24. Use a fresh output directory because the evaluator creates new result files.

```powershell
.\dev.ps1 installDist
$run = 'generated/native-action-completion'
New-Item -ItemType Directory -Force $run | Out-Null
$tool = 'docs/evidence/model-c/native-action-completion.cjs'
foreach ($arm in 'legacy', 'completion') {
    node $tool $arm > "$run/$arm.request.json"
    & .\build\install\mtg-assistant\bin\mtg-assistant.bat research commander-evaluate --request "$run/$arm.request.json" --output "$run/$arm.result.json"
    if ($LASTEXITCODE -ne 0) { throw "Evaluation failed for $arm" }
}
node $tool summarize "$run/legacy.result.json" "$run/completion.result.json" > "$run/receipt.json"
.\dev.ps1 test --tests '*NativeActionCompletionTest' --tests '*NativeGameplayTest' --tests '*CommanderEvaluationTest'
```

The focused Gradle run on the pinned engine passed 30 tests, including the existing fork and checkpoint replay controls. No engine change or broader integration run was required.
