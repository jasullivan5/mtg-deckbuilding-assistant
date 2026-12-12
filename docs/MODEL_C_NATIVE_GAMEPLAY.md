# Model C native gameplay baseline

This research instrument samples native trajectories from supplied card populations. The controlled position tests branch isolation and a known reachable difference. The deck-origin experiment measures what a small uniform-offer budget reveals in a simplified two-player environment. Neither experiment estimates competent play or Commander performance.

## Native facilities

| Argentum facility | Use in the baseline |
| --- | --- |
| `GameInitializer`, `GameConfig`, `Deck`, `CardRegistry` and `ActionProcessor.beginGame` | Resolve exact native definition names, instantiate physical copies, draw and shuffle with a recorded engine seed, and start normal two-player progression. Native Commander initialization also exists, including command-zone registration and teams. This first workload uses short curated populations and ordinary duel progression. |
| Immutable `GameState` and `GameRng` | Keep independent successors from one root. Native shuffles consume the RNG value in that successor. The policy uses a separate Kotlin RNG. |
| `EngineServices.legalActionEnumerator` in FULL mode | Keep affordable and total offer counts, choose among affordable offers and read their native choice payloads. FULL includes payment previews and other display-oriented work. |
| `ActionProcessor` with undo disabled, `SubmitDecision`, `ExecutionResult` and `GameEvent` | Submit explicit choices, retain the outcome, stop on rejections, collect native events and continue from the resulting state. The processor owns legality, payments, effects and transaction rollback. |

Reviewed `GameSimulator` and its automatic priority and decision resolution, `PlayoutEngine` and its horizon, `PlayoutPolicy` and its land, combat and intent preferences, and `FastDecisionResponder` and its heuristic completion. The AI rollout returns a strategically evaluated leaf when the game has not ended and can replace a rejected action with a pass. The arena's `TableGameRunner` demonstrates seeded initialization, command-zone and multiplayer setup, bounded execution and action-stream hashing. Its tests exercise replay and performance with agents. The test-only `RandomActionBenchmark` already times enumeration, processing and decision completion, but uses entropy, sometimes submits templates without completing them, and passes after rejections. `SimulationThroughputBenchmark` and `StateCloneBenchmark` time narrower engine paths. The application uses the shared rules-engine primitives directly and does not import the AI module.

## Policies and boundaries

- Draw seven cards, skip mulligans and smoothing, randomize the starting seat with the engine seed, and use 20 life in ordinary deck runs. Accept exact native names as population slots. No construction-format validation is performed. In the prepared position the active seat starts in its main phase with a Mountain, Evolving Wilds and Mogg Fanatic in play, the burn spell in hand, and the opponent at three life.
- Choose uniformly among affordable native offers. A single candidate uses no random draw. Duplicate physical copies remain distinct offers. Pass, lands, manual mana activations, spells and ordinary abilities compete at the same level. A cast's native default payment is retained; alternative source payments collapsed by the engine are outside this sample space.
- Support untargeted and zero-or-one-target casts and activations using the listed player or battlefield candidates. Sample whether each eligible attacker attacks and, if it does, its enumerated defender. Each eligible blocker samples no block or a single listed attacker. These combat payloads can be more permissive than the native validator. They do not enumerate every combination. The engine reports the rejection with the submitted input preserved. Complex combat, additional selections, X, modal payloads, cost riders and multi-target requirements may be unsupported or fail native validation.
- Support ordinary yes/no, unconstrained zero-or-one card selections (including library searches), and simple one-slot pending target choices. Each candidate has a chance, including choosing no result when permitted. Selection of multiple or ordered objects, arbitrary mana source payments, forced play and other continuation types stop explicitly. Engine defaults within a transaction may resolve deterministic internal steps.
- The sampler consults native offers and permitted candidate types. It does not consult hidden card names, library order, opponents’ hands, future draws, or outcome summaries. Full unredacted checkpoints and events are retained for retrospective analysis. The native engine applies its own information and rules. Both seats use the same policy.
- A trajectory ends at the first terminal result, at its turn or submission limit, or when it cannot proceed. The batch wall limit is cooperative between native transactions and can be exceeded by a transaction, initialization or trace replay. JVM/catalog startup and report writing sit outside the batch clock. The policy has no strategic score. The offer and completion hierarchy gives different legal sequences different probabilities.

Compact counters cover every sample. A few full traces retain the initial native state and opening events, submitted actions and responses, native outcomes and events, plus a serialized final-state digest. Replaying those submissions verifies the event stream and checkpoint. A projected end-state key counts repetitions by stop boundary, life, and card-name multisets in both players’ hands, owned battlefields and graveyards. It omits many state distinctions and does not establish equivalence. Reports contain private game state for the synthetic workloads.

## Reproduction

Application base `d3dec2aaba5cc4276f5a525a62828351e8453717` includes PR #100, which landed after Product Studio verified `f1db00c56065cfa3ffcb636de52336e67436108d`. The research increment leaves production objective policies untouched. Argentum `app-stable` was locally and remotely verified at `67524460605edf4fc8113f1588b886f911480449`. The measured build records application runtime source at `5fdf9ab00439c5e06733a5a60c0537e05507664c+dirty`. The dirty files were the report, fixtures and Primer changes.

Build with JDK 25 and the [normal sibling workflow](ENGINE_WORKFLOW.md). Run from the application checkout.

```powershell
.\dev.ps1 test --tests '*NativeGameplayTest'
.\dev.ps1 installDist
$cli = '.\build\install\mtg-assistant\bin\mtg-assistant.bat'
foreach ($name in 'control-shock', 'control-bolt', 'shock', 'bolt') {
    & $cli research native-gameplay --request "docs/evidence/model-c/$name.json" --output "generated/model-c/$name.json"
}
```

Use fresh output names. The checked-in JSON files identify the complete ordered populations. `samples`, `turns`, `actions`, `seconds`, `traces`, `engineSeed` and `policySeed` are optional for supplied deck lists. Default budgets are 16 samples, six player turns, 360 submissions, 30 seconds and two initial traces. Larger runs are opt-in. The engine and policy seeds increment independently by sample index; the prepared position holds the engine seed fixed. Both configurations in a batch share those starting seed ranges. Diverging histories can consume the streams differently and do not imply paired random events.


### Measurement matrix

The four CLI calls above each start a fresh JVM. The benchmark uses the same installed CLI entry point in one JVM to share catalog load and record the request order. It runs the two controls and one warm-up, followed by separate seed ranges A and B. The 16-sample pilot showed that ordinary trajectories were practical within one local process. The matrix increases the budget to 64 and 256. Each configuration uses identical limits and seeds within a batch. Budgets within a batch are nested seed prefixes. A and B use disjoint seed ranges.

```powershell
$folder = 'generated/model-c/matrix'
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$pairs = @('docs/evidence/model-c/control-shock.json', "$folder/run-control-shock.json",
    'docs/evidence/model-c/control-bolt.json', "$folder/run-control-bolt.json",
    'docs/evidence/model-c/shock.json', "$folder/run-warmup-shock.json")
foreach ($batch in 'A','B') {
    foreach ($budget in 16,64,256) {
        $names = if ($batch -eq 'A') { 'shock','bolt' } else { 'bolt','shock' }
        foreach ($name in $names) {
            $label = "$name-$batch-$budget"
            $request = Get-Content "docs/evidence/model-c/$name.json" -Raw | ConvertFrom-Json -AsHashtable
            $request.samples = $budget
            if ($batch -eq 'B') {
                $request.engineSeed += 1000
                $request.policySeed += 1000
            }
            $inputPath = "$folder/request-$label.json"
            $request | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $inputPath -Encoding utf8
            $pairs += @($inputPath, "$folder/run-$label.json")
        }
    }
}
& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
```

### Preliminary finding

At `3bd935644a9764cdc295d0904c43b277a96eb344+dirty`, the 64-sample prepared Shock and Bolt pilots stopped at an unsupported Evolving Wilds search 62 and 50 times, respectively. Both 16-sample deck pilots stopped at the same prompt in 11 trajectories and reached the horizon in five. The engine emitted a `SelectCardsDecision` with a zero-or-one bound and a fail-to-find label. The runner had supported a different native prompt type, `SearchLibraryDecision`. The same gap failed two focused tests. Adding the actual zero-or-one prompt family with the same stochastic completion policy was sufficient to continue this interaction. The pilot result identified a runner coverage limit.


## Controlled branching

Each configuration returned **five native offers and nine root submissions**. Passing and tapping for mana were distinct submissions. Casting the burn spell and sacrificing Mogg Fanatic each admitted three targets. Resolving an Evolving Wilds activation opened nine responses, eight distinct Mountain instances and decline. Under the exact control script, two-seat passing resolves the selected stack item before the next branch. Expanding that search produces **17 control endpoints**. The 64 stochastic trajectories in each configuration sampled all nine root submissions. Their later choices could interact, as in Shock combined with Mogg Fanatic.

| One root choice | Native observation |
| --- | --- |
| Cast Shock at the opponent | Native damage 2, life 3 → 1, spell moves from stack to graveyard. |
| Cast Lightning Bolt at the opponent | Native damage 3, life 3 → 0, `PlayerLostEvent` and `GameEndedEvent`. |
| Cast the burn spell at Mogg Fanatic | The creature goes to its owner's graveyard and neither player's life changes. |
| Activate Evolving Wilds and decline | The land is sacrificed, the library shuffles, and no Mountain enters. The state RNG moves from `-7438691006823355337` to `-1420663566399172406`. |
| Activate Evolving Wilds and choose the first offered Mountain | That distinct Mountain enters the battlefield. The remaining library shuffles, leaving RNG `5625365687987180725`. |

The one-spell prediction follows the amount in the exact native printings’ Oracle text. The focused test verifies the full root digest before and after branching, all nine distinct search endpoint digests, and identical enumeration results when the entire control is run again. The same-seed control samples recorded 6 terminal results with Shock and 26 with Bolt. Those later trajectories may use several actions and the counts depend on this constructed three-life position. [Shock, STH 98](https://mytcgwallet.com/magic/stronghold.shock-98.html) · [Lightning Bolt, LEA 161](https://www.mtg.wtf/card/lea/161/Lightning-Bolt) · [Evolving Wilds, ROE 228, retained source](MECHANICAL_VERIFICATION_LAB.md#rules-expectations)

## Deck-origin traces

The two 24-slot duel workloads differ at two seat-1 slots, Shock or Lightning Bolt. Seat 2 stays fixed. The populations include mana sources, Evolving Wilds, both haste and ordinary creatures, a one-shot sacrifice trigger, a token-producing trigger and targeted interaction. Both begin at 20 life. The eight-turn ceiling gives each seat roughly four player turns.

- Shock sample 1, engine/policy seeds `10001/20001`, reached the turn limit. On turn 4, Spark Elemental `e14` changed generations 49 → 72 → 73 from hand to stack to battlefield. It attacked and dealt three combat damage to `e1`. During the end-step sequence the native trigger used source `e14`, and the same permanent moved from battlefield generation 73 to graveyard generation 75. The sampler did not prioritize that cast or attack. This is reachability evidence for a productive sequence. Final digest `6f7de41d16ade73e5dddad3df3b5ad74c151d4fc346912b74ac69fea274b9fe8`.
- Shock sample 0, seeds `10000/20000`, passed both priority seats after blocks on turn 8. The engine asked seat 1 to allocate Spark Elemental `e7`’s three damage across Raging Goblin `e32` and player `e1`. The native prompt exposes a lethal amount of one on the blocker and a trample edge to the player. The sampler stopped at that prompt with no damage submission. This is an incomplete result that affects combat coverage. Final digest `49a569eb6b0f259628966d55cd0ef1c6b13e860337b9f587c17269af01673339`.
- In batch A at 64 samples, both configurations produced five player-damage events from Goblin Tokens and 28 from Spark Elementals. The burn substitution changed the effect amount while all native event-kind counts matched between the pair. The Bolt-side runs had 52 Bolt player-damage events and 51 Shock player-damage events, while the all-Shock runs had 103 Shock player-damage events. That matched prefix observed the same amounts of activity with distinct life outcomes and illustrates what a controlled substitution can expose before it affects later choices.


## What increasing the budget accomplished

All matrix runs used Windows 11 26H2 x64, an Intel Core i5-9500 at 3.00 GHz with six logical processors, and Temurin 25.0.4.1+1. A single gameplay loop ran in a JVM capped at four visible processors and a 1 GiB heap. Shared catalog loading took 39.713 s before the first request. The table is measured batch wall time, including setup, counters and selected native replays, before writing JSON. The timing differences include JVM warm-up and ordinary workstation load. Batch A started while the focused test process was finishing.

| Batch and samples per configuration | Shock / Bolt wall time | Shock / Bolt eight-turn endpoints | Shock / Bolt distinct horizon life pairs | Native event kinds per configuration |
| --- | --- | --- | --- | --- |
| A · 16 | 3.43 / 2.94 s | 15 / 15 | 15 / 15 | 34 |
| A · 64 | 8.54 / 7.95 s | 61 / 61 | 36 / 40 | 34 |
| A · 256 | 25.63 / 22.72 s | 247 / 247 | 72 / 85 | 35 |
| B · 16 | 1.49 / 1.43 s | 15 / 15 | 13 / 13 | 34 |
| B · 64 | 5.63 / 5.76 s | 60 / 60 | 39 / 40 | 34 |
| B · 256 | 21.10 / 21.58 s | 245 / 245 | 70 / 82 | 35 |

- The four 256-sample batches each ran 46,510–46,955 accepted native transactions at **1,832–2,204 accepted transactions/s**. The engine's internal transitions within a submitted action are not counted separately. Enumeration took **8.90–10.24 s**, processing took **11.59–14.56 s**, and the **293–296** pending prompts cost **3.0–4.6 ms** to classify or select from. Processing the submitted responses took a further **0.24–0.32 s**, already included in processing time. The 64-sample prepared controls took 2.67 s for Shock and 1.60 s for Bolt, plus the separate exact control and output costs.
- **About 74% of the 46,225–46,671 enumerated windows** in each 256-sample run offered only one affordable choice and that choice was pass. The total native offer count reached 11 in A and 12 in B. The affordable count reached 11 in both. The largest sampled completion candidate space had 16 proposed payloads at a single offer, and the prepared search had nine. These counts apply to different levels of the choice. The rounded base-10 log of the product of encountered affordable offer counts and **selected-offer** completion counts had a median of 24. Its values ranged from 7 to 38 across the four runs. This measures multiplicative pressure along observed paths. It cannot count unseen trajectories, correlated choices or native validation failures.
- All four largest batches captured 256 distinct ordered opening-hand pairs and 256 distinct coarse projected endpoints. Life-pair distributions repeated extensively, as did the small control's projected outcomes, with 19 Shock and 27 Bolt projections across 64 samples each. Repetition depends on the projection. Going from 64 to 256 revealed one additional event kind, `SpellFizzledEvent`, and roughly doubled the distinct horizon life pairs. Token-created permanents contributed combat damage independently of the burn substitution.
- The empirical horizon life-pair distributions moved by **0.49–0.57 total variation** from 16 to 64 and by **0.35–0.41** from 64 to 256 within a seed range. At 256, A versus B moved by **0.31 for Shock** and **0.36 for Bolt**. Shock versus Bolt moved by **0.30 in A** and **0.34 in B**. This distance is half the sum of absolute frequency differences across life pairs. The independent batch variation was comparable to the between-configuration difference for this sparse distribution. In both batches the Bolt variant lowered both seat means at the horizon. Seat 2 moved from 16.83 to 16.45 in A and from 17.01 to 16.56 in B. The policy can also target its own player, so the substitution affects both seats. The experiment confirmed different damage reachability and observed different horizon distributions. It did not establish a win-rate advantage.
- The maximum-budget deck runs reached **984 eight-turn endpoints out of 1,024**. The other 40 stopped at `CombatResolutionDecision`. All sampled submissions were accepted. The deck runs observed zero terminal results and used neither their action caps nor their time caps. The prepared workload supplied terminal observations separately.
- The JVM heap-pool peak sums were **456–499 MiB** across the matrix. They include the loaded catalog and can combine peaks from different moments. They exclude native process memory and final encoding. The 15 raw files used **6.90 MB** total, with two or three detailed traces per file and 38 verified replays. The two or three traces dominate even the larger files, which stayed between 0.42 and 0.56 MB for the 256-sample deck runs. Keeping all intermediate states would increase storage and replay can avoid it for these trajectories. The same-seed 16-sample warm-up and batch A Shock run produced identical experimental fields and full traces after excluding timings and heap measurements.

[Compact measurements and replay digests](evidence/model-c/measurements.json) · [Selected native trace events](evidence/model-c/trace-excerpts.json)

## Next experiments

The follow-up compares both native enumeration modes and a bounded trample response against this reference. The original measurements remain as recorded above. [Exploration efficiency and combat coverage](MODEL_C_EXPLORATION_EFFICIENCY.md)

| Measured limit | Test at comparable wall-clock budgets | Possible effect on coverage |
| --- | --- | --- |
| Roughly 74% of enumerations lead to pass only | Compare the native faster enumeration mode and a narrowly proven single-pass path. Check action and event parity before comparing throughput. | A shortcut could suppress reactions or collapse windows that expose different actions. |
| Trample allocation stopped 40 of 1,024 larger trajectories | Add bounded sampling from the native combat decision's assignments. Validate a small position by enumerating its native responses before rerunning the deck batches. | Choosing only exact lethal assignment would remove overassignment and change subsequent states. Supporting more replies also changes the observed population. |
| Multiple physical instances produce repeated outcome projections, yet choice growth is large | Compare leaving all physical copies in the sample space with collapsing a limited, explicitly defined class of equivalent offers. Track which native events and source identities disappear. | Copy counts change sampling weights, and identical names can differ in object history, targets, and later random consumption. |
| Independent repeats move the horizon life-pair distribution by about as much as the substitution | Run longer horizons and add targeted information about completion bias before testing adaptive or objective-aware allocation. Use the same computational budget and compare the distributions each method can reach. | Longer horizons can change which mechanics and policies dominate. Adaptive selection can overweight easy-to-detect endpoints and suppress sparse but useful outcomes. |

This increment used no production extraction, eligibility or objective-policy changes. The three focused Kotlin tests passed on the recorded engine and tested initialization, native acceptance, pending search, branch isolation and RNG, exact event/checkpoint replay, and turn, action and elapsed stopping. The Explorer build passed. The two focused live Primer tests passed in Edge at widths 1440 and 390 against the measured Kotlin build. Catalog-wide discovery and the full application and engine suites were outside the verification scope for this isolated runner.
