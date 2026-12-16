# Headless Commander evaluation

`research commander-evaluate` compares supplied legal Commander lists through the same native sampler. It keeps scoped objective discovery, observed gameplay outcomes, attributed contributions and unfinished histories separate. The older `research native-gameplay` command remains available for custom research such as multiplayer execution and checkpoint branching.

## Run the comparison

```powershell
.\dev.ps1 installDist
$cli = '.\build\install\mtg-assistant\bin\mtg-assistant.bat'
& $cli research commander-evaluate --request docs/evidence/model-c/commander-evaluation-request.json --output generated/commander-evaluation.json
node docs/evidence/model-c/summarize-commander-evaluation.cjs generated/commander-evaluation.json generated/commander-evaluation-receipt.json
```

Use a fresh output path on each run. See the [full request](evidence/model-c/commander-evaluation-request.json) for a runnable example. Each deck has a unique label, exact native commander name and ordered list of 99 other card names. All decks pass the existing effective legality, color identity and singleton checks before simulation. The report retains the ordered inputs, physical catalog definitions, application revision and exact engine build. Starts are independently initialized. The same sample offsets apply to engine and policy seeds in every cell. Seeds are matched inputs across independently initialized deck lists.

The request accepts one to four decks and one to three distinct conditions. `UNOPPOSED` runs a passive two-seat Commander shell. `COMMANDER_BOLT` takes an `earliestTurn` from 1 to 40. Both arms stage a Mountain and park a physical Bolt at initialization. On the first accepted native transaction leaving the focal commander in play at or after that turn, the pressure arm moves the parked Bolt to the shell's hand. The intervention is artificial. The shell waits for a native affordable offer that can legally target the commander. It spends the granted object at most once. Otherwise the shell passes and declares empty combat. Commander tax, zone choices, paid responses, targeting, triggers and removal use the engine. The passive shell never blocks or develops an opposing deck.

Budget fields are `samples` (1–24 per cell), `turns` (1–40 player turns after initialization), `actions` (1–1,800 attempted native submissions per game), `secondsPerCell` (1–60 seconds of sampling), and `replaysPerCell` (0–2 and at most the sample count). Replay and objective discovery run outside the sampling wall guard. Trace work is independently bounded by the selected trace count and attempted submissions. A wall stop can curtail a sample or leave some starts unattempted. Compare both denominators when using reports collected on different machines.

## Read the evidence

| Objective | Scoped structural query | Realized observation |
| --- | --- | --- |
| `CREATURE_TOKENS` | Create creature tokens of any subtype | Native first entries of focal-owned creature tokens with confirmed creature and token status |
| `OPPONENT_NONCOMBAT_DAMAGE` | Noncombat damage to an opponent | Native noncombat damage recorded on the shell player |
| `OPPONENT_EXPLICIT_LIFE_LOSS` | Opponent life loss | Native explicit life-loss events on the shell player, excluding damage and payments |

Structural results retain discovery verdicts, exact native paths and prerequisites. Unsupported extraction counts and absent findings can limit attribution. The sampler never consults these findings when choosing focal actions. Per-game availability describes the first native affordable commander offer and first affordable spell offers for structurally matched cards. Native affordability can require an explicit resource activation. The opt-in research sampler records an atomic auto-payment refusal and resamples the other offers at the same priority state. It leaves standalone mana and sacrifice decisions to ordinary sampling.

Objective totals report observed amounts, the subset attributed to a focal-controlled isolated native resolution with a matching source card, and the amount additionally linked to a token entry. Damage attribution also requires the native source ID to match. A matching source and native resolution do not certify which structural path executed when a card has multiple paths. An isolated all-token entry plus distinct native entry-trigger IDs can link a production batch to a payoff at resolution. The report leaves unmatched events unattributed and samples up to twelve examples per game and objective. Observed deaths and sacrifices use battlefield-departure snapshots. Token combat is measured separately. Participation in a native loss transaction does not establish counterfactual necessity.

Pressure fields distinguish release, cast, hit, fizzle, death and recast. Resource and objective observations include any work completed before an unsupported decision or rejection. Interpret `stops`, `notStarted` and the native loss reasons alongside results. An unobserved contribution is inconclusive under a finite sampling budget. The first selected histories per cell retain ordered native submissions and verification digests, including native rejections. Full traces include hands and library state for replay, and should be handled as local research evidence.

The evaluator samples complete permutations for native library reorder prompts up to 100 distinct objects. It also completes an enumerated single graveyard target using the native card ID, owner and zone. The historical sampler keeps its original boundaries. Other unsupported offers and unresolved completions remain visible with their stop reason. Interpret win counts as native outcomes under the stated shell and sampling policy.
