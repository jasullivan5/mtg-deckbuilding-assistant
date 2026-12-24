# Deferred sacrifice responses in Judith Commander

## Scope and method

Use the fixed Judith list and both conditions from PR #136, incorporated by PR #137. Repeat the eight matched starts per condition with engine seeds `475000–475007`, policy seeds `485000–485007`, and the same 32-turn, 1,350-submission and 60-second cell limits. The comparison checks the request, policy, retained gameplay observations, objective event totals before attribution, opportunity boundaries and all four root digests for equality. Two original broad trajectories are replayed, one per condition. This is a remeasurement of the same starts. [Original study](MODEL_C_JUDITH_OPPORTUNITY_CONVERSION.md)

For a tracked activation, start with a native sacrifice transition for the declared physical payer. Save the battlefield and graveyard visit identities. Argentum's trigger context carries both through the pending target continuation and into the announced stack object. The observer matches that pair to the paid episode and uses the native decision ID for the answer and stack entity ID for the ability. An accepted target answer links to an announcement when the native ability identity, cause, source and selected targets identify a unique stack object in that submission. Separate triggers from one death keep separate stack IDs. Another death that fires the same source has a different pair. A commander movement prompt binds while the commander is still on the paid graveyard visit. The later move to the command zone preserves the previously captured cause.

The existing objective evaluator uses the native named target binding for targeted damage with one requirement and one chosen target. It distinguishes event-source evidence, resolution inference, source-only observations and unbound observations. Sacrifice credit requires a bound resolution. The receipt can present a self-hit or damage to a permanent as a native effect outside the scoped opponent objectives. Produced tokens keep their native birth visit, and a later sacrifice must consume that visit to be credited as further resource use.

At each of the four historical checkpoints, keep the initial payment, activation target and pass cases from PR #136. One isolated reference still completes required prompts with the original seeded sampler. The downstream comparison branches over both answers when the paid commander receives a zone question. It also branches over up to eight completions of the first mechanically linked single-target trigger prompt, in native list order. Other prompts use a seeded completion. Each path has a 12-submission cap. The ordinary sampler starts from the same root and receives the same native submission budget as the downstream exploration, with the same 12-submission suffix cap. The isolated reference uses the smaller historical allocation. Shared native prefixes count once toward the downstream execution budget. Replays and their repeated prefixes are accounted for separately.

## Results

### Ordinary trajectories

| Measure | Passive | Combat resistance |
| --- | ---: | ---: |
| Games with an executable episode verified at opening | 4 / 8 | 4 / 8 |
| Verified episodes selected | 31 / 58 | 28 / 45 |
| Selected episodes with a previously linked contribution | 1 / 31 | 1 / 28 |
| Selected episodes with a linked contribution after remeasurement | 2 / 31 | 1 / 28 |
| Linked death responses, including deferred announcements | 6, including 5 deferred | 5, including 4 deferred |
| Later payments using a linked produced token | 0 | 0 |

All 16 games reached the planned turn limit. No game hit the time or submission guard or ended in a native loss. Observed objective totals and episode selection agreed with the historical data. Combat resistance again produced 18 blocks. The six answered trigger-target prompts linked to six unique stack objects. All 11 linked responses resolved, although most produced effects outside the measured objectives or no measured opponent effect. The two previously linked Cutthroat life losses remain resolution inferences. The new link is event-source evidence for one opponent damage. No prior link was lost. [Historical receipt](evidence/model-c/judith-opportunity-receipt.json) · [Remeasured receipt](evidence/model-c/judith-deferred-response-receipt.json)

In passive seed `475001`, Goblin Sledder sacrificed itself at submission 314. Judith's target decision was answered at 315 and announced stack object `e207`, which dealt one damage to the opponent at 317. Sledder's activation fizzled because its own target was the sacrificed creature. The damage was visible in PR #136 as a source-only observation. The native payment, trigger context, target and resolving ability now link it to an episode previously counted as producing no measured contribution.

### Matched checkpoint branches

| Checkpoint | Native submissions per matched arm | Distinct payer and trigger-target choices, downstream / ordinary / isolated | Selections with linked opponent damage, downstream / ordinary / isolated |
| --- | ---: | ---: | ---: |
| Passive, Sledder target | 33 | 3 / 2 / 1 | 2 / 2 / 0 |
| Passive, Husk payment | 83 | 10 / 8 / 2 | 3 / 1 / 0 |
| Resistance, Sledder target | 7 | 0 / 0 / 0 | 0 / 0 / 0 |
| Resistance, Husk payment | 98 | 12 / 12 / 2 | 3 / 4 / 0 |

The systematic and ordinary arms each used 221 native submissions. The historical isolated paths used 48 and reproduced their actions, stopping boundaries and final digests. All four roots came from seed `475001`. Counts describe correlated branches at those roots.

- At the passive Sledder root, targeted continuation found opponent damage whether Sledder's activation resolved or fizzled. Ordinary sampling also reached the opponent hit. The isolated paths used the same self-directed Judith target for both outlet branches and produced no opponent damage.
- At the passive Husk root, paying with Judith reached one opponent damage both when she moved to the command zone and when she stayed in the graveyard. Ordinary sampling found opponent damage after paying Persistent Specimen and sampled additional payers, including Gravecrawler and Husk itself. It missed the opponent-damage branch that paid with Judith at this root.
- At the resistant Husk root, both methods found opponent damage and each reached six payer/trigger-target combinations the other missed. The systematic paths included one damage to Horned Turtle without removing it, self-damage, and a hit that killed Reassembling Skeleton after Persistent Specimen paid for Husk. A later Judith hit in that last path remained outside the initial payment's credit. The ordinary arm also used Husk itself as a payer and found linked opponent damage from that payment.

The 45 downstream paths all settled within their cap. The 20 ordinary suffixes reached their submission checkpoints, leaving 13 tracked activations and seven announced responses without observed closure. Those counts can overlap. No branch linked a produced token to another payment. A separate native regression established the supported chain from a Nested Shambler payment through multiple responses to token production and a later sacrifice of the exact token visit. In that regression, an intervening Shock killed a different creature and fired the same Judith ability. Its response remained outside the original payment.

The revised broad sample adds one measured contribution and leaves the observed rarity of linked conversions intact. The checkpoint comparison shows that the same sacrifice can preserve its triggered payoff despite a failed outlet effect, and that the trigger can spend its effect on several different targets. Ordinary play covered additional payers and sequencing. These results identify where a future construction comparison could measure payment access and payoff separately. The fixed list and bounded continuations leave the value of adding cards and the longer-term use of the available effects unresolved.

### Cost and verification

The main trajectories used 11,427 gameplay submissions and 104 separate payment probes. Broad execution, discovery and broad replay took 12.74 seconds, with 0.29 seconds inside the observer. At the roots, downstream exploration took 0.55 seconds, ordinary continuation took 0.45 seconds and the historical isolated reference took 0.13 seconds. Replay verified all 77 suffixes with their prefixes in 18.00 seconds. These are wall times on one Windows machine with Temurin 25.0.4.1.

All 28 focused tests passed against the clean engine revision below. The verification covered Commander evaluation, sacrifice conversion, objective attribution, native gameplay and native intervention. The first build took 21m 11s with dependency recompilation. The full application suite and independent qualification were outside this verification.

## Boundaries

The join covers individual native departures with both visit identities available. Aggregated death batches and contexts lacking either visit remain unresolved. An announcement can only be linked when its stack object is observable. Any interrupted path can retain an unanswered prompt or a stack object with no observed closure. Counters have native stack IDs. For fizzles, this engine revision emits a source and description. A unique removed stack object and a matching fizzle source support the bounded link. Ambiguous removals would require a stack entity ID on the fizzle event to close reliably. The observer does not reconstruct arbitrary effects suspended in the middle of resolution.

## Reproduction

Use JDK 25 and clean Argentum `app-stable` at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. Application main at the start of the study was `d9bc0e06401708191d2347acd539829af985b153`. The measured application source was `78bb7a11426307abf7bbf123fa364d49b0c86a98`.

```powershell
$env:MODEL_C_OPPORTUNITY_CONVERSION = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*CommanderSacrificeConversionTest' --tests '*CommanderEvaluationTest' --tests '*EvaluationAttributionTest' --tests '*NativeGameplayTest' --tests '*NativeInterventionTest'
$xml = 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.CommanderSacrificeConversionTest.xml'
node docs/evidence/model-c/summarize-sacrifice-conversion.cjs $xml generated/judith-deferred-responses.json 78bb7a11426307abf7bbf123fa364d49b0c86a98 0d00b3dbaae99eba0cdc6cff3278499e693ddd13 docs/evidence/model-c/judith-opportunity-receipt.json
```
