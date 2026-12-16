# Contextual resource expenditure

Goblin Bombardment supplies a fixed effect and a genuine resource choice. Its native activated ability consumes one controlled creature and deals one damage to any target. The existing death query locates the cost on its exact activation path. Doomed Dissenter has a native death-triggered token operation. Zulaport Cutthroat has native loss and gain operations when it or another controlled creature dies. These bindings explain why the two resources differ while they are available. [Contextual contribution study](MODEL_C_CONTEXTUAL_CONTRIBUTIONS.md) · [Sacrifice and death transfer](MODEL_C_CROSS_MECHANICAL_TRANSFER.md)

## Design

The focal 28-card population has eight Mountains, eight Swamps and four each of Bombardment, Dissenter and Cutthroat. The opponent is the red population from the [controlled intervention fixture](MODEL_C_CONTROLLED_INTERVENTIONS.md). This is a two-player deck-origin study with seven opening cards, 20 life, no mulligans and draws under the existing EXTENDED gameplay variant. The opt-in expanded research sampler uses the same single-sacrifice affordance already used for Commander to choose a physical payment for eligible non-Commander activations. Complex payments stay outside this support.

Scan engine seeds 280000 through 280031, with policy seeds offset by 10,000. Stop after three distinct starts with a qualifying opportunity. For each start, take the first naturally occurring empty-stack focal priority window where the same Bombardment can target the opponent, exactly one Cutthroat is present, and either named creature can pay the native cost. Choose the first offered physical copy of each resource when several qualify. The screening callback observes the offers while the baseline plays its own decisions. Reconstruct each chosen prefix and confirm that uninterrupted and unchanged checkpoint continuations agree.

From that identical native state, compare paying Dissenter, paying Cutthroat, and passing. Each paid arm keeps the opposing player as its target. First let the original stack settle through native passes to isolate immediate consequences without voluntary responses. Then run two separate ordinary suffixes from the original checkpoint with common policy seeds 606001 and 606002. Samples stop after 24 player turns, 1,100 cumulative submissions or a native boundary. Replaying each suffix verifies its native actions, events and final state. Changing an action can change subsequent decisions and RNG consumption even under a common policy seed.

The isolated expectations are one point of Bombardment damage and one Cutthroat life swing in each paid arm. Dissenter payment should also establish a Zombie and preserve Cutthroat. Cutthroat payment should preserve Dissenter and commit Cutthroat's own death trigger before losing its future availability. Pass should retain both original creatures without paying the cost or committing either effect. Later contributions are tracked through source and stack identities, then checked against native resolution and combat events. Availability at the checkpoint describes a capability in that state. Its strategic value depends on later opportunities and decisions.

## Observations

Both prescribed expenditures produced the same isolated life totals at every root. The Doomed Dissenter payment committed its replacement trigger alongside the standing Cutthroat's drain. The Cutthroat payment committed its own drain and preserved the Dissenter. All six committed Bombardment abilities resolved against the same opponent for one damage. Passing returned without consuming either source.

| Engine seed / prefix | Starting life | After either expenditure | Final life with Dissenter payment | Final life with Cutthroat payment | Final life after passing |
| --- | --- | --- | --- | --- | --- |
| 280007 / 203 | 20–19 | 21–17 | 14–14 / 7–16 | 13–15 / 6–17 | 0–16 / 0–16 |
| 280010 / 542 | 16–18 | 17–16 | 18–14 / 17–14 | 17–16 / 15–15 | 15–17 / 17–14 |
| 280011 / 424 | 12–18 | 13–16 | 8–15 / 10–15 | 6–16 / 9–16 | 8–16 / 10–16 |

Life totals are focal/opponent, with suffix policy seeds 606001 and 606002 in that order. Two pass suffixes from the first root ended with a native focal loss. The remaining 16 suffixes reached the horizon. No focal opponent losses were observed.

At seed `280007` with suffix policy seed `606002`, paying Dissenter `e17` at submission 204 queued the existing Cutthroat's drain. The still-available Cutthroat `e6` then paid a second activation at 206 and queued its own drain. The two drains resolved at 208 and 214, even though `e6` had already left. Dissenter's Zombie `e63` appeared at 212, then paid for an independently resolved point of damage to `e54` at 219. In the Cutthroat-first branch, the surviving Dissenter was consumed at 206, still produced a Zombie, and that Zombie paid for the same later damage target. The two routes differ in which abilities were live at the first payment, with an observable extra drain in the Dissenter-first suffix. The first prescribed action establishes the immediate commitment. The later payments and targets are sampled decisions.

At seed `280010` with suffix `606002`, the Dissenter branch converted the Zombie `e67` into another point of opponent damage at 562. The pass branch later sacrificed both original bodies and used its replacement Zombie against a different target. It reached the same final life totals, 17–14. The replay distinguishes these paths even when the aggregate is identical.

For these three starts, retaining the Cutthroat and creating a Zombie gave a route to another contribution that remains invisible in the isolated life totals. Later voluntary actions also used resources in ways that were available in both arms. Passing preserved both original bodies at the checkpoint and could still incur the same costs later. The sampled ending totals describe reachability under these choices and streams. They cannot estimate the future value of either body or evaluate the best choice for the deck.

## Reproduction

Use JDK 25 and clean Argentum app-stable from the application root. The experiment is opt-in.

~~~powershell
$env:MODEL_C_RESOURCE_STUDY='1'
.\dev.ps1 test --offline --tests '*ResourceExpenditureTest' --tests '*NativeGameplayTest' --tests '*NativeInterventionTest'
Remove-Item Env:MODEL_C_RESOURCE_STUDY
Select-String -Path 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.ResourceExpenditureTest.xml' -Pattern 'RESOURCE_'
~~~

Application main `9fb78b4442967d9b0fd54ae64595e9ff4da6f3d1`, measured study source `a1e3c6c6eff38bf8be45ddc315f8a86fb14ffc28`, and clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The final focused command passed 21 tests, including the opt-in payment check and existing replay and intervention regressions. All 18 suffixes replayed. The experiment scanned 12 starts and 7,507 screening submissions, with one unsupported decision stop, and used another 4,283 submissions in the stochastic suffixes. Test-harness screening, control work and replays took 14.93 seconds with Temurin 25 on Windows. The full application, catalog and browser gates were outside this isolated research change. [Compact replay receipt](evidence/model-c/resource-expenditure-measurements.json)

The next bounded comparison should hold a later sacrifice opportunity fixed and test which retained resources can supply it after each initial payment. That would distinguish effects of payment order from the later stochastic sequence while keeping the existing native checkpoint method.
