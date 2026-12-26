# Establishing sacrifice capabilities in Judith Commander

## Design

Recreate the 96 histories from PR #139 using the same three ordered libraries, matched engine and policy seeds, 32-turn horizon, 1,350-submission cap, ordinary policy and passive or staged-blocker shell. Verify broad submission counts and stops against the historical records, and check the six retained final replay hashes. Recreate all six original cast checkpoints by prefix and state digest. Use at most one earlier payoff offer per condition from the same population, chosen by earliest qualifying turn 6–20, then seed and prefix. This adds time for complementary development without screening on subsequent outcomes. [Construction comparison](MODEL_C_JUDITH_OUTLET_PAYOFF.md) · [Historical receipt](evidence/model-c/judith-construction-receipt.json)

At an observed priority window with the slot in hand, submit its plain cast to the native engine as a diagnostic on the immutable state. Keep the sampler's affordable offer separate from the probe's rejection, acceptance without a spell event, or native cast event. Track observed choices at executable windows, actual mana spent, cast attempts and battlefield entries in the ordinary trajectory. Pending decisions with the slot in hand are separate pre-submission observations. Missing offers and guard boundaries retain their observed meaning. These three printed creature casts use a single ordinary mode. A diagnostic rejection does not describe every possible preparatory sequence, such as making or freeing mana first.

From each root, explicitly try the slot cast, the first supported different creature cast and the first legal land play when offered, and pass. These alternatives spend mana, develop mana access or preserve it for a later action. Hold the opening suffix stream fixed across the explicit alternatives. After the first submission each lane uses the ordinary policy. Give the cast lane up to 144 submissions, with up to 36 per other opening. At the first later supported slot-use boundary in the cast lane, fork up to 24 more submissions per branch. Try the first supported payment, up to two native target completions, a competing outlet or payer where offered, and pass. For the payoff arm, the use checkpoint must involve a different creature and a structurally compatible response from the established payoff. Replay proves acceptance and consequences. The original cast lane also continues through the captured state under ordinary policy. Shared work is counted once.

Ordinary reference suffixes run from the same original checkpoint. They receive the systematic arm's actual submitted budget with a 144-submission limit per suffix. The continuation allocates depth and selects branch points. Ordinary proposals within each lane continue to use the existing policy. Correlated suffixes are conditional observations.

Use the existing sacrifice and deferred-response observer to link the native paid visit, stack identities, resolutions and measured objectives. Retain native slot-sourced objectives separately, along with moves, observed combat damage and peak power. Preserve the branch actions, absolute start submission, final slot zone and stats, life totals and ending reason. Follow token expenditure where the existing link is available. The test harness does not alter the simulator's default behavior. [Opportunity conversion](MODEL_C_JUDITH_OPPORTUNITY_CONVERSION.md) · [Deferred attribution](MODEL_C_JUDITH_DEFERRED_RESPONSES.md) · [Continuation allocation](MODEL_C_ADAPTIVE_CONTINUATION.md)

## Findings

### Ordinary establishment limits

| Slot | Condition | Focal priority windows with slot in hand | Timing rejection | Mana rejection | Offered and executable |
| --- | --- | ---: | ---: | ---: | ---: |
| Piker | Passive | 538 | 462 | 74 | 2 |
| Piker | Resistance | 439 | 375 | 57 | 7 |
| Ghoul | Passive | 444 | 378 | 57 | 9 |
| Ghoul | Resistance | 611 | 521 | 77 | 13 |
| Bloodwitch | Passive | 428 | 369 | 52 | 7 |
| Bloodwitch | Resistance | 539 | 465 | 62 | 12 |

All 2,245 probes at the other player's priority rejected for lack of priority. Another 172 pre-submission observations had the slot in hand while a native decision was pending. Of 2,999 focal priority probes, 2,570 rejected on the main-phase or empty-stack rule and 379 rejected for insufficient mana. All 50 affordable offers executed as plain casts on the probe state. The sampler spent those windows on 22 other casts, 17 activations, eight passes and three land plays. The other casts spent 42 mana in total. Examples include Blood Artist when Bloodwitch was available, and Viscera Seer when Ghoul was available. Each repeated window is an observation of that state within a game.

There were no selected slot casts, rejected slot attempts, or slot entries in the ordinary population. The evidence identifies both scarcity of executable windows and nonselection when execution was available. No sampled attempted cast remains to explain as failing after announcement. The native insufficient-mana result leaves color, quantity and possible preparatory mana actions unresolved on that summary measure. All 96 historical submission counts and stop reasons agreed, including the five incomplete histories.

### Establishment and later use

| Slot and root | Seed | Passive / resistance start turn | Native submissions per method, passive / resistance |
| --- | ---: | ---: | ---: |
| Piker, historical | `486002` | 24 / 18 | 263 / 216 |
| Ghoul, historical | `486004` | 19 / 19 | 312 / 312 |
| Bloodwitch, historical | `486002` | 22 / 24 | 216 / 216 |
| Bloodwitch, earlier | `486004` | 17 / 17 | 288 / 216 |

All eight prescribed slot casts resolved and entered. Ordinary suffixes established Bloodwitch at three roots and never established Piker or Ghoul. The roots offered a competing creature cast as well as pass. Some competing casts used the native face-down mode. No land play qualified at these roots.

- **Piker supplies a body.** At the passive root, the cast lane reached a supported Vampiric Rites payment using Piker. The activation resolved and produced no linked damage, explicit life loss or token. Passing at the use boundary still allowed that payment later in its suffix. The resistant cast lane established Piker without a tracked sacrifice using it.
- **Ghoul supplies a repeatable outlet with competition for the body.** Both historical roots reached a choice between sacrificing Ghoul through Viscera Seer and feeding it to its own outlet. These consumed the same creature and resolved through different native abilities. Other branches spent a different payer or deferred the choice. None of the tracked Ghoul-involved payments linked a scoped objective. The ordinary suffixes left Ghoul in hand. The short PR #139 finding of a temporary Ghoul pump remains a distinct capability witness.
- **Bloodwitch can drain after another creature pays.** The earlier passive branch cast Bloodwitch at submission 305 and reached the later outlet at prefix 432. Viscera Seer sacrificed itself at 433 and Bloodwitch's target-bound trigger resolved at 435 for one inferred opponent life loss. Paying Bloodwitch instead produced the same immediate life loss and removed the standing payoff. Passing later reached a self-payment and drain. The ordinary reference also found the Seer payment at both earlier roots, at submissions 355 and 363 respectively. The prescribed cast lane at the earlier resistant root did not reach a linked sacrifice by another creature. The two historical Bloodwitch cast lanes established the card without that complementary interaction.

The separate objective evidence adds effects outside the tracked payments. The two resistant prescribed-cast paths each recorded Bloodwitch going to the graveyard without a sacrifice flag, followed by one inferred Bloodwitch life loss recorded outside a linked activation payment. At the earlier resistant root the ordinary path linked one point to Seer and recorded another outside the tracked payment. The passive historical prescribed-cast path dealt two native combat damage from Bloodwitch without a tracked sacrifice. The receipt retains exact stack identities for the attributed life losses and the slot's native transitions.

The direct cast plus deeper continuation exposed a use that the short PR #139 branches could not reach. The later forks explain which body is consumed for the same drain and whether the payoff stays in play. Ordinary sampling under the same submission budget found the drain at both earlier roots and reached one resistant sacrifice sequence absent from the systematic arm. These differences concern choice coverage and reachable sequences in the tested states.

### Implications and limits

Native casting probes distinguish a deck's payment and timing constraints from the policy's coverage at executable windows. Longer continuations help separate establishing a card from finding its complement. In this case the baseline body, extra outlet and extra payoff created distinct opportunities with different resource costs. The comparison leaves the stronger construction unresolved. Its eight roots derive from the original population, several paths reuse a physical setup, and the staged opponent presents a limited kind of resistance. Neither the prescribed-cast hit rate nor the linked trigger count estimates ordinary gameplay frequency or establishes that casting was optimal.

### Cost and verification

The rerun used 66,930 gameplay submissions and 5,244 separate diagnostic probes. Diagnostic work took 0.23 seconds. Total study time was 67.86 seconds, including initialization, six broad replays, diagnostics, branch execution and branch replay. At the eight roots the systematic and ordinary arms each used 2,039 native submissions. The 37 systematic paths and 20 ordinary paths all replayed. Four paths stopped on an unsupported turn-face-up offer and the other 53 stopped at their allocated boundaries. Branch execution and observation took 3.46 seconds, including 1.32 seconds of policy offer enumeration. Branch replay took 9.67 seconds.

The preliminary study at `172c8f4b3220342668717c37067607ae00cf2800` and the final run agreed on all 96 game records apart from diagnostic time, all suffix actions and final digests, and all linked sacrifice episodes. The final focused build completed in 3m 37s with 29 reported passing cases. The preceding construction and conversion studies kept their separate opt-in flags off. Their native regression controls ran. The full application suite and independent qualification were outside this verification. [Establishment receipt](evidence/model-c/judith-establishment-receipt.json)

## Reproduction

Application base was `14aa32bef2c8b4282ff0040c85a5fdc6057bfedf`, the merge of PR #139. The measured revision was `1157ea805fb11a37f16006a9410c56c0cd0ff844`. Build with JDK 25 and clean Argentum `app-stable` at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`.

```powershell
$env:MODEL_C_ESTABLISHMENT = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*JudithEstablishmentStudyTest' --tests '*JudithConstructionStudyTest' --tests '*CommanderSacrificeConversionTest' --tests '*CommanderEvaluationTest' --tests '*EvaluationAttributionTest' --tests '*NativeGameplayTest'
$xml = 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.JudithEstablishmentStudyTest.xml'
node docs/evidence/model-c/summarize-judith-establishment.cjs $xml generated/judith-establishment.json 1157ea805fb11a37f16006a9410c56c0cd0ff844 0d00b3dbaae99eba0cdc6cff3278499e693ddd13
```
