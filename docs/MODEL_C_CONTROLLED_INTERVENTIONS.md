# Model C controlled decision interventions

This study reuses native checkpoints to compare decisions within one gameplay history. [Expectations and root selection](evidence/model-c/intervention-hypotheses.md) were committed before the new runs. The roots come from the [sacrifice and death study](MODEL_C_CROSS_MECHANICAL_TRANSFER.md) and the [policy sensitivity study](MODEL_C_GAMEPLAY_POLICY_SENSITIVITY.md).

## Design

Three existing 28-card seat-one populations share eight Mountains, eight Swamps, two Goblin Arsonists, two Doomed Dissenters, Shock and Goblin Piker. Both adds three Mogg Fanatics and three Zulaport Cutthroats. Payoff-only substitutes Raging Goblin for Fanatic and Neither also substitutes Child of Night for Cutthroat. All three face the same previous 28-card mono-red opponent. Native initialization uses ordinary two-seat play and skips mulligans.

The runner pauses after a cumulative number of submitted actions, before sampling the action at the checkpoint. Each branch starts from the same full state and inherits the same native RNG, physical objects, history, observations and spent budget. The unchanged fork is compared with uninterrupted exploration. For the intervention, Argentum executes the selected native submission using the original offer's parameters, with the target changed only in the Fanatic retarget arm. The experiment has no allocation RNG. Each arm gets one suffix from the preserved gameplay stream and one suffix from the same independent replacement policy seed, `505001`. Supplying an action bypasses the policy draw for that submission. Once branches diverge, matched seeds do not imply matched choices or random events.

An isolated run after each prescribed action uses only native priority passes until the stack clears, covering the immediate payment and resolution of effects. For the pass arm, the isolated run ends after that pass if the stack is empty. This deliberately removes voluntary responses. The stochastic suffix is a separate run starting with the same intervention at the original checkpoint and proceeds under ordinary unframed `EXTENDED`, including opportunities to respond. Every trajectory has a 20-turn horizon and a cumulative 960-submission cap. A 30-second guard applies per root or fresh batch in the test harness. Study arms compare only within a root. The parallel Cutthroat and Child of Night cases use the same indexed seeds and physical target slot, but each configuration is initialized and explored independently.

## Results

| Natural checkpoint | Immediate, isolated resolution | Observed later under ordinary sampling |
| --- | --- | --- |
| Both, Fanatic self-target vs allied Cutthroat, turn 16 | Each action sacrifices Fanatic `e2` and commits Cutthroat `e19`'s trigger `e63`. Self-targeting fizzles and leaves `e19` in play. Retargeting deals 1 damage from the already-sacrificed Fanatic, kills `e19`, and resolves its separate own-death trigger `e64`. Life changes from 20–13 to 21–12 or 22–11, respectively. | The surviving `e19` deals combat damage in both self-target suffixes. With the preserved stream, the opponent ends at 6 life in each arm. With seed `505001`, the opponent ends at 10 after self-targeting and 11 after retargeting. An additional immediate drain did not yield a lower opponent life total at either sampled horizon. |
| Payoff-only, pass vs opposing Shock on Cutthroat, turn 19 | Passing retains `e12` and `e6` at the boundary. Shock `e54` spends one red mana, deals 2 and removes `e12`. Each Cutthroat independently triggers. Both triggers resolve, moving life from 9–19 to 11–17. `e12` loses future triggering opportunities. | All four suffixes remove `e12` with the same Shock and end at 12–16. They include a subsequent death trigger from surviving `e6`, showing that removal of one copy left another live contribution. |
| Neither, pass vs opposing Shock on Child of Night, turn 19 | Same Shock and physical target slot. Passing leaves the lifelink creature. Shock spends one red mana and kills it with 2 damage. The removal yields no life change or replacement body in the isolated window. | All four suffixes eventually cast the Shock on `e12`. Three finish 11–19 and the reseeded immediate-Shock arm finishes 9–19. Later life totals reflect the sampled sequence and offer no isolated estimate of lifelink's value. |
| Both, pass vs opposing Shock on Dissenter, turn 13 | Shock `e44` spends one red mana and kills `e12` with 2 damage. Trigger `e59` resolves after its source leaves and creates Zombie `e60`. One pass leaves Dissenter and creates no token. | After immediate Shock, `e60` deals 2 combat damage to the opponent in each sampled suffix. After passing, one suffix later Shocks the Dissenter and the Zombie trades with a Goblin Piker. In the other, the opponent Shocks itself, the Dissenter deals 1 combat damage, and it dies later in combat. That later death produces Zombie `e64` and a surviving Cutthroat trigger. |

All three mechanical expectations held. At these roots, a permanent in the graveyard can no longer attack or contribute to future triggers as that battlefield object. Removing it can still leave a committed ability, a redundant payoff source or a new body. The native ledgers establish payment, damage, object movement and trigger identity. They also show that passing can delay a removal without preventing it. Later attacks, targets and life totals require additional sampled choices. The 16 branches all reached the turn boundary, with no terminal games, unsupported decisions or rejected submissions. None of these cases establish an overall resilience ranking or deck effectiveness.

## Cost and reach

| Work measured | Native submissions | Measured wall time |
| --- | ---: | ---: |
| Recreate four archived prefixes once | 1,578 | 1.050 s |
| Fork 16 branches and run their stochastic suffixes | 2,038 | 1.892 s including 0.6 ms for forks |
| Isolated payment and stack-resolution runs | 30 | Included in harness runtime only |
| Replay eight selected full trajectories and serialize them | 4,178 | 1.786 s |
| Fresh reference, two batches of four starts per configuration | 12,357 | 7.769 s |

The shared-prefix comparison is exact for these 16 branches. Rebuilding the same prefix for each branch would require 8,350 submissions including suffixes. Sharing uses 3,616, saving 4,734 (57%). Timing above excludes catalog setup and the separate uninterrupted/fork equivalence runs. Eight full replay encodings total 3.79 MB. The retained [measurement receipt](evidence/model-c/intervention-measurements.json) is about 23 KB and contains the action parameters, compact event sequences, stop details and state digests. The harness checks every native event and the final state in the selected full replays. No full state traces are checked in.

Fresh `EXTENDED` exploration used engine bases `121000` and `122000`, policy bases `131000` and `132000`, and the same four offsets (0–3) per configuration. All 24 games reached the horizon with no terminal games. Two of eight Both games showed Fanatic fizzles, one per batch. Three games, one in each configuration, logged both an opposing Shock hit on a Dissenter and its death. One Both game logged that pair for a Cutthroat. The Shock hit/death screen matches physical IDs within a trajectory and serves as a candidate count for follow-up. No Child of Night case surfaced under that screen. These small samples demonstrate limited recurrence and cannot estimate the cost of finding matched alternatives or the incidence of the archived scenarios. The shared-prefix savings apply once an informative root is available.

## Reproduction and next increment

Application main `7d0e2321d36319572543afef5a3154ab3b6b1ace`, tested application source `43d8848bfb091e95310c5f6d87e596c2b9d3e5b4`, and clean Argentum app-stable `67524460605edf4fc8113f1588b886f911480449`. The measurement used Temurin 25.0.4.1+1-LTS on Windows 11 amd64, Intel Core i5-9500. The focused Gradle run passed 19 tests, including 17 existing native gameplay tests and both new tests. The full application suite and catalog gate were outside this isolated research verification.

```powershell
.\dev.ps1 test --offline --tests '*NativeInterventionTest' --tests '*NativeGameplayTest'
$testReport = 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.NativeInterventionTest.xml'
[xml]$results = Get-Content -Raw $testReport
$results.SelectSingleNode('/testsuite/system-out').InnerText -split '\r?\n' |
  Where-Object { $_ -match '^MODEL_C_INTERVENTION(_FRESH)? ' }
```

The [headless harness](../src/test/kotlin/scenarios/NativeInterventionTest.kt) contains the ordered populations, exact seed pairs, submission indices, matched suffix seed and native checks. For the next increment, sample eligible disruption windows prospectively, then compare removal before and after a capability is committed. Record whether a pass delayed the same removal and whether the resource was spent on a different target. That addresses the convergence observed here and measures the cost of finding a useful window before attempting broader comparisons among configurations.
