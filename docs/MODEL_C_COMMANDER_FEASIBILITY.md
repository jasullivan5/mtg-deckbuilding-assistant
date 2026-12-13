# Model C Commander gameplay feasibility

This study moves the existing [native gameplay sampler](MODEL_C_NATIVE_GAMEPLAY.md), [optional priority preference](MODEL_C_GAMEPLAY_POLICY_SENSITIVITY.md) and checkpoint branching into deck-origin Commander. The question is how much gameplay and contextual evidence the current instrument can reach. The earlier simplified populations remain useful controls.

## Workloads and rules

The [ordered populations](evidence/model-c/commander-populations.json) are Krenko, Mob Boss Goblins and Judith, the Scourge Diva sacrifice. Krenko has tribal bodies, repeatable and one-shot token production, haste and tribal bonuses, and a creature-entry payoff. Judith combines creatures that benefit from dying, sacrifice outlets, death payoffs and some recursion. Both use recognizable resource development and removal. Selection used existing native definitions plus the application Commander gate and effective legality and full color identity for each library card. Each deck has one commander and 99 cards. Only basic lands repeat within a deck. Full lists, legal format and executable native data are separate from independent qualification of every card translation.

The two-seat Commander diagnostic uses the same 40-life and command-zone rules as the four-seat free-for-all. Seats alternate Krenko and Judith in the pod, so it samples two archetypes across four independent player states. Argentum owns commander casting and tax, Commander damage, zone choices, priority, turn order, and attacks to one or more defenders. The sampler skips mulligans and uses Argentum's supplied starts and draws. It uses the existing affordable-offer policy, default native payment and partial decision completions. The guided comparison opts into the previous generic priority retry. There is no coordination among seats or engineered play sequence in the ordinary runs.

Argentum's `TableGameRunner` already supports multiple seats and provides useful player-turn and runaway budget conventions. It is an arena test harness that configures its own agents and initialization. This study uses its underlying `GameInitializer`, `ActionProcessor`, and action enumerator through the existing application runner, preserving our seeded sampling, checkpointing and native event replay.

The staged comparison uses the existing short Shock libraries, the two full libraries in ordinary duel mode with their commander cards shuffled in, the same populations in two-seat Commander, and a four-seat pod. The fixed 16-player-turn horizon gives eight turns per seat in a duel and four in a pod. The 32-turn pod restores eight turns per seat. The comparison between short and full libraries changes population diversity as well as deck size. A comparison of Commander to a full-library ordinary duel also changes starting life and where the commander starts. The matches between the two Commander stages keep deck construction and rules consistent.

## Pilot and bounded changes

Catalog validation surfaced unknown authoritative full color identity for Goblin Cratermaker and Goblin Banneret despite confirmed Commander legality. The workloads substitute Goblin Guide, Goblin Smuggler and Bone Splinters in their respective slots. Argentum's ordinary basic-land builder omits the explicit identity field. For a matching ordinary basic name and subtype with blank rules text or the native intrinsic mana reminder, the research gate uses its known subtype color and still requires Commander-format legality. Neither change expands production discovery eligibility.

The four-start pilot reached the horizon in all simplified duels, two of four Commander duels, one of four 16-turn pods and zero of four 32-turn pods. In the pod, Argentum rejected bare Village Rites and Deadly Dispute submissions that lacked the required sacrifice. The sampler also lacked a completion for Command Tower's color choice. For the opt-in Commander format, the sampler now chooses from native listed colors and from the listed payers of a single fixed sacrifice. Target and payment choices remain stochastic; the engine validates and applies the submission. A controlled test checks both offer shapes. The measured ordinary full-library duel retains the historical completion behavior, so differences from the Commander duel also include this coverage change.

## Measured progression

Each main cell has 16 independent starts, eight per seed batch. Wall time includes selected replays. Rates exclude measured replay time and count accepted native submissions. There were no terminal outcomes in these cells.

| Workload | Player turns allowed | Horizon / unsupported / rejected | Accepted per start | Accepted per second | Wall time |
| --- | ---: | ---: | ---: | ---: | ---: |
| Simplified Shock duel | 16 | 16 / 0 / 0 | 405 | 1,413 | 5.25 s |
| Full-library ordinary duel | 16 | 0 / 5 / 11 | 169 | 1,121 | 2.61 s |
| Commander duel | 16 | 5 / 7 / 4 | 185 | 1,037 | 3.52 s |
| Commander pod | 16 | 8 / 4 / 4 | 429 | 1,229 | 6.54 s |
| Commander pod | 32 | 3 / 9 / 4 | 697 | 1,154 | 11.61 s |
| Commander pod, priority retry | 16 | 7 / 4 / 5 | 394 | 1,520 | 5.14 s |

The 16-turn pod produced about as many submissions per start as the simple duel despite eight early stops. Pass-only offers were 87% of priority windows in the short pod, compared with 66% in the simple duel. In the long pod, the maximum endpoint battlefield held 37 permanents across four seats, and four attack declarations split attackers across defenders. The largest supported local completion estimate was about 256 choices there, compared with 27 in the simplified control. These estimates count the sampler's candidate combinations for the largest sampled choice, including any permissive combinations, so they are distinct from legal-action offer counts and total game-tree size. The maximum affordable offer counts were 14 and 13 respectively.

Enumeration and native execution took 5.44 s and 3.94 s for the long pod, about 0.49 ms and 0.35 ms per submission. In the simplified duel they took 1.82 s and 2.65 s, about 0.28 ms and 0.41 ms per submission. Durations are sensitive to early stops, heap reuse and the kind of transaction mix reached. A shorter wall time per batch can mean less progression. The long pod reached turn 33 only three times, and its mean numbered stop turn was 17.3. The simple duel's stop turn was 17 in every game.

The JVM used a 1 GiB heap cap and four visible processors. The largest sampled heap-pool peak sum in the main runs was 641 MiB. The simple and long-pod raw receipts with compact rows and selected replays totaled 1.14 MB and 4.68 MB across their respective batches. The long pod spent 1.95 s verifying four raw traces. These are in-process heap estimates and serialized research records. They contain no long-term retention projection.

### Matched follow-up after preserving preselected targets

The main matrix repeatedly reported missing targets on Goblin Sledder and Mogg Raider. Argentum supplies the target directly on the offer when the source is the only legal target. The application sampler replaced those targets with an empty list. It now preserves the exact preselected targets. This repairs the submitted action without changing offer weighting. The prepared control checks that the native cast/activation sampler retains the target and payment, including the choice to sacrifice the targeted creature. In the replay of seeds `182001/192001`, the original turn-two Goblin Sledder rejection became an accepted activation targeting `e184`. This history proceeded to turn 20 before a Cycling offer stopped it.

| Pod horizon | Reached horizon before → after | Rejected before → after | Accepted submissions before → after |
| --- | ---: | ---: | ---: |
| 16 player turns | 8/16 → 10/16 | 4 → 1 | 6,862 → 8,275 |
| 32 player turns | 3/16 → 4/16 | 4 → 1 | 11,157 → 13,343 |

The matched reruns eliminated the missing-target rejection across the 32 starts. The corrected short and long batches took 10.48 s and 17.55 s including replays, with some overlap with the verification process, so their timings describe these runs rather than a speed comparison. The corrected long pods still showed one producing history and three command-zone casts. More gameplay did expose more unsupported offers. This justifies retaining the repair and gives specific decision families to exercise next.

## Native consequences and coverage

- **Command-zone mechanics.** The prepared four-seat control moved Krenko through command, stack, battlefield, graveyard and the owner's yes/no prompt back to command. The subsequent cast used six mana after the initial four-mana cast. The main matrix saw three command-zone casts, all in the long pod, and no observed return to command there. Affordability and use came late under the sampled policy. The short pods exposed no affordable Krenko offer in the unframed cells.
- **Contextual evidence.** In the long pod, three histories exposed an affordable Krenko cast, one exposed its activation, and one produced a Goblin. With engine/policy seeds `182002/192002`, seat `e0` paid four at submission 897, and the native ability `e417` from Krenko `e4` resolved at submission 1095 on turn 25, creating token `e418`. That replay later stopped at the native Shambling Ghast mode prompt. The run yielded a source-linked production observation and no observed Krenko-to-Tremors completion. The measured production yield was one path in 16 long starts over 11.61 s. Sparse observations cannot establish configuration performance.
- **Guidance and branching.** Priority retry replaced 52 passes across 123 eligible samples of the rule. It produced seven full short pods compared with eight under the unframed policy, and no command-zone casts in either short policy. The separate branch exercise started four pods, took four-turn checkpoints, and ran two selected parents with two suffixes each. It avoided 282 shared-prefix submissions and replayed three selected traces. A focused test reproduced the preserved-policy fork exactly, including native events and final state.
- **Remaining action and decision gaps.** The native engine offered Cycling, graveyard targets for Raise Dead and Unearth, and a face-up action. Their sampled completions were unsupported. SelectCards and ChooseOption prompts exposed additional app decision coverage limits. Two ordinary Commander pod paths in the main matrix were rejected with insufficient native auto-pay despite affordable offers. These payment boundaries need separate checks of offers and submissions. Aggregate coverage does not establish a rules-engine defect. No new card implementation was needed for the measured deck lists.

## What to prioritize next

- **Model A — card integration.** Review authoritative identity gaps encountered in representative workloads before expanding the number of archetypes. Use revision-bound controls for cards that determine a study's main relationship or generate a disputed result. The gate identified metadata gaps in native cards that could otherwise be executed. The study samples only the final confirmed candidate set.
- **Model B — discovery and construction.** Use existing commander-scoped objective facts to assemble candidate role lists for a third archetype and verify available alternatives for equipment, interaction, resource supply and recurring costs. The current fixture used manual substitutions and two archetypes. A more varied table gives comparative research a stronger starting point than more starts from the same pod.
- **Model C — gameplay.** Prioritize bounded option/selection and zone-target completions, plus a focused payment-rejection control. Repeat the same deck-origin workloads afterward. The matrix showed more curtailed histories and very few commander realizations. The limited priority preference did not improve short-horizon completion. Larger budgets and strategic guidance can be assessed after the newly reached mechanics and attributable evidence are measured.

## Reproduction

Application main `d846f209fb2e467c8a65f9cc79b1bcd6c951a59c`, Argentum app-stable `67524460605edf4fc8113f1588b886f911480449`, Temurin 25.0.4.1+1-LTS, Windows 11 amd64 on Intel Core i5-9500. The four-start successful pilot used the initial Commander integration. The main matrix and witnesses used application source `6187fd00211d0d17e5eae15a30cbef39f22b3cae` with bounded payment/color completion. The follow-up used `8d09d97f2ae2a38fae1e2c422f42e8535250a891` with the native-target preservation fix. The receipt retains the runtime revision strings and seed offsets. Engine bases are `181000` and `182000`, with policy seeds 10,000 higher. The two- and four-seat 16-turn cells have a 1,600-submission cap, the 32-turn pods a 2,800-submission cap, and the batch wall guard is 50 seconds. The branch receipt uses allocation seed `201000` and suffix seed base `211000`.

```powershell
.\dev.ps1 installDist --offline ':assistant:test' --tests '*CommanderGameplayTest' --tests '*NativeGameplayTest' --tests '*NativeInterventionTest' --tests '*ProspectiveInterventionTest'
.\docs\evidence\model-c\measure-commander.ps1 -Phase corrected -Samples 8
node docs/evidence/model-c/inspect-commander.cjs generated/model-c-commander
```

To reenact the staged investigation, the completed pilot used the `6187fd0` runner with `NativeSampling.kt` from application main, before the payment/color completion. The next build used unmodified `6187fd0` for `-Phase matrix -Samples 8` and `-Phase witness`. The scripts can summarize any phases present in the supplied folder. Output paths must be new. The [retained receipt](evidence/model-c/commander-measurements.json) includes measured historical stages, proof of native replays and selected stopping evidence.

The final focused run passed all 23 tests, including the Commander construction, four-seat replay and native tax controls and 20 existing native gameplay, intervention and prospective-discovery tests. Full application and catalog gates were outside this isolated research change.
