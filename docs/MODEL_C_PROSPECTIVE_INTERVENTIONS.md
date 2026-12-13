# Model C prospective intervention discovery

This study searches live priority windows for opposing disruption during ordinary sampled play. [Expectations](evidence/model-c/prospective-intervention-hypotheses.md) were recorded before the runs. The Both and Neither 28-card populations, their common mono-red opponent, and the unframed `EXTENDED` policy come from the [controlled intervention study](MODEL_C_CONTROLLED_INTERVENTIONS.md). Both has three copies each of Mogg Fanatic and Zulaport Cutthroat, filling the Raging Goblin and Child of Night slots in Neither. The two populations share Goblin Arsonist and Doomed Dissenter.

## Which opportunities the probe counts

At seat two's ordinary priority windows, reuse its affordable native offers. Consider a cast whose native definition deals fixed direct damage, with a supported required single target. A candidate target must be a visible opposing creature with an intrinsic nonmana activated or triggered ability, retaining its abilities in the projected state. The engine supplies targets and verifies the proposed cast and pass before the checkpoint is retained. Determine lethality and any payoff from native execution. The screen excludes disruption through combat, activated abilities, nontargeted spells, grants and attacks on prerequisites other than the ability's source.

| Timing | What the probe sees |
| --- | --- |
| Before first | No nonmana activation or trigger for this battlefield visit in the observed history, and no ability from it on the stack. |
| Pending | An activated or triggered stack object from the target creature is still pending. Record its native stack ID. |
| Between | A commitment was observed for this battlefield visit, and no ability from it remains on the stack. Count the opportunity without selecting it for the study. |

Count one offer window per timing present. Distinct offer signatures use the submitted card and target, battlefield visit, timing and pending stack IDs, deduplicated within a parent. The signature does not represent an entire game state. Count games with zero matching windows and ordinary reference casts that took a screened opportunity.

Within each configuration and seed batch, capture the first validated window per selected timing class, breaking ties with the study RNG. Continue scanning every original game after the branch cap fills. Capture the checkpoint before the original policy draw. Branches start with either the native pass or the damaging cast, use the same separately seeded `EXTENDED` suffix policy, and inherit the native RNG state, objects, evidence and cumulative submission budget. Match original trajectories to uninstrumented fresh runs on every submission, event, final state and next policy RNG value. For each branch, separately resolve an isolated comparison by passing priority until the stack clears or a prompt requires a player decision. Record the prompt. The stochastic branch permits responses. The pass arm preserves the spell at the intervention and can still spend it later.

## Discovery yield

| Configuration and engine base | Starts | No matching offer | Before-first / between windows | Live opposing source pending | Pending with affordable direct damage | Pairs |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Both, 141000 | 12 | 7 | 26 / 0 | 11 | 0 | 1 |
| Both, 142000 | 12 | 8 | 7 / 19 | 28 | 0 | 1 |
| Neither, 141000 | 12 | 10 | 4 / 0 | 0 | 0 | 1 |
| Neither, 142000 | 12 | 11 | 8 / 0 | 0 | 0 | 1 |
| Both, 143000 follow-up | 24 | 19 | 43 / 0 | 11 | 0 | 0 |
| **Total** | **72** | **55** | **88 / 19** | **50** | **0** | **4** |

All 107 matching windows reduce to 28 distinct offer signatures within their respective parents. Before-first offers appeared in 15 games and between offers in two. The first before-first position in the four primary cells was encountered after 1,431–4,719 total submissions within its cell, including the prior games. All eight selected pass/cast validations succeeded. The screen excluded the two between signatures from branch allocation, and the follow-up only counted the 12 before-first signatures it encountered.

The initial 48 starts produced zero pending matches, triggering the original coverage assertion. The bounded follow-up diagnosed the shortfall. Across all 50 priority windows in which an opposing ability's source was still on the battlefield, seat two had no affordable fixed-damage cast in scope. The mismatch occurred before target completion. A prepared regression using Lightning Bolt against an already activated Krenko confirms that the probe recognizes and validates a pending intervention when one is available. The same stack object resolves with its source gone, and killing Krenko reduces its token output from two to one. The natural frequency and contextual consequences of pending disruption remain open.

## What the interventions explained

The first two batches produced four live before-first comparisons. Native Shock cost one red mana and dealt 2 damage in each isolated cast arm. It removed the targeted battlefield object in all four. The corresponding isolated passes preserved the target at the intervention boundary.

| Natural position | Immediate native consequence | Pass and continuation |
| --- | --- | --- |
| Both, seed `141002`, turn 17 draw, Cutthroat `e21` | Shock `e54` removed Cutthroat and generated its own death trigger, stack object `e60`. That object resolved, moving life from 12–20 to 13–19. | The pass branch spent the same Shock on the same Cutthroat four submissions after the intervention and produced the same payoff. The later life totals diverged. |
| Both, `142008`, turn 20 draw, Goblin Arsonist `e4` | Shock `e55` removed Arsonist. The isolated run reached the death trigger's target prompt. In ordinary continuation, the trigger dealt 1 from the departed source. | The same Shock went to Goblin Piker six submissions after the pass. Arsonist died later blocking a Raging Goblin and dealt 1 to the same target as in the cast arm. |
| Neither, `141006` and `142009`, turn 2 main, Goblin Arsonist | Both forced casts removed Arsonist before it attacked. Each exposed the native target prompt. | Each pass redirected the same Shock to the opposing player. The original Arsonist attacked and died to a different Shock in both suffixes. In `141006`, the immediate-cast suffix later produced Zombies that dealt combat damage and reached a terminal result. That recovery required later play. |

The examples distinguish a delay of the same cast from spending the spell elsewhere. They also show why removing a creature with a death trigger can grant its controller an effect right away. The isolated Arsonist arms stopped on `ChooseTargetsDecision`. Their stochastic suffixes handled that choice. Of the eight suffixes, six reached the turn horizon, one reached a terminal outcome, and one stopped on an unsupported `CombatResolutionDecision`. All submitted interventions were accepted. One matched suffix per arm establishes reachability. Later life totals and recovery depend on further choices.

## Computational cost and evidence retained

| Measured work | Submissions | Wall time |
| --- | ---: | ---: |
| 72 fresh parents without the probe | 36,779 | 21.54 s |
| 72 matched parents with discovery and captures | 36,779 | 21.75 s |
| Eight stochastic suffixes including forks | 2,149 | 1.38 s |
| Eight isolated resolutions | 18 | 0.018 s |
| Eight replays plus serialization | 4,011 | 1.56 s |

Parent timings include about 75 ms of initialization measured once per matched start. The 67.6 ms probe total is included in discovery and includes about 0.29 ms for capturing four checkpoints. The eight subsequent forks took another 0.27 ms. Catalog setup, research receipt extraction and equivalence checks are outside the component timings. The prospective work through isolated resolution and continuations took about 23.15 s, or 5.8 s per attributable same-state comparison over this budget. The checkpoint copies avoided 1,862 extra native submissions for reconstructing the two branch prefixes per root after discovery. This saving does not pay for scanning the parents.

The same-budget fresh reference took six screened opportunities on its own. All six logged the targeted object's death with that Shock in its native damage history. These were observations from independent starts. The branch study added controlled evidence for four decisions and distinguished delay, redirection and triggered recovery. All 72 matched parents agreed with their uninstrumented references and reached either the horizon (71) or a terminal state (one). The observed cost difference is from a single interleaved run. The comparison establishes additional attribution at modest local cost, with no demonstrated speed advantage for obtaining unpaired outcomes.

The [compact receipt](evidence/model-c/prospective-intervention-measurements.json) preserves exact actions, timing, object generations, seeds, native event excerpts, stopping reasons and state digests. It is about 21 KB. Eight regenerated full traces totaled 3.69 MB and replayed from the original starts with matching native events and final states.

## Next increment

Test the pending-stage probe with a persistent source and an affordable response that can remove it, such as the existing Krenko and Lightning Bolt control translated into ordinary deck-origin gameplay. Predeclare one population with more opportunities for the source and the response to coexist, and keep a matched reference. Measure how often the pair overlaps before spending on suffixes. Here, expanding the original population found more before-first windows but left the pending-stage overlap at zero. An explicit retarget arm is useful when distinguishing the opportunity cost of removal from delaying the same spell.

## Reproduction

Application main `8daade6e6c45427836e5d629deaf248aa86f26f4`, tested application source `5856623c1aa15ef3f882f4fe19907063298cf2db`, and clean Argentum app-stable `67524460605edf4fc8113f1588b886f911480449`. Timings use Temurin 25.0.4.1+1-LTS on Windows 11 amd64 with an Intel Core i5-9500. The fixed-count budget uses 12 offsets (0–11) per configuration in two batches, with engine bases `141000` and `142000`, policy bases `151000` and `152000`, and study RNG seeds `161000` and `162000`. The [registered follow-up](evidence/model-c/prospective-intervention-follow-up.md) uses 24 offsets in Both and bases `143000`, `153000`, and `163000`, with only pending-commitment checkpoints eligible for capture. Seeds are matched across configurations and across instrumented and uninstrumented parents. The runs keep the previous 20-turn and 960-submission limits. The harness alternates parent/reference timing order by offset and uses a 10-second guard for each parent and each selected pair of suffixes.

```powershell
.\dev.ps1 test --offline --tests '*ProspectiveInterventionTest' --tests '*NativeInterventionTest' --tests '*NativeGameplayTest'
[xml]$results = Get-Content -Raw 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.ProspectiveInterventionTest.xml'
$results.SelectSingleNode('/testsuite/system-out').InnerText -split '\r?\n' |
  Where-Object { $_ -match '^MODEL_C_PROSPECTIVE_(CELL|PAIR) ' }
```

All 20 focused tests passed, including the prepared pending case and both historical intervention tests. `git diff --check` passed. Full application and catalog verification were outside the isolated research scope.
