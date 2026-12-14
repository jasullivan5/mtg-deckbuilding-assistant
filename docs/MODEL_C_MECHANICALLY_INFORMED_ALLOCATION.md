# Mechanically informed allocation for gameplay branching

Shared attachment facts identified an equip decision that advanced a real contribution by two turns. The two main batches produced only one directly guided split, so they leave an overall discovery advantage unproven. The [pre-experiment hypotheses and pilot change](evidence/model-c/mechanical-allocation-hypotheses.md) precede the main runs. The [measurement receipt](evidence/model-c/mechanical-allocation-measurements.json) retains opening hands, seeds, work, original and alternative endpoints, split lineage and selected native replay excerpts.

## What the allocator knew

The selector reads the shared front-definition attachment relationship, the ordinary equip route and each supported positive host condition for an ongoing contribution to the attached creature. It checks the condition's predicate against the target's current native projection. When the original action is the same equip activation, the comparison is against its sampled target. Otherwise the comparison is against the current host, with an unattached source contributing no active condition. A changed condition in either direction can qualify. Each proposal uses an affordable native offer and one of its battlefield targets. The probe validates both actual submissions. Unrecognized or unresolved routes receive no mechanical preference.

Champion's Helm and True-Faith Censer exercise the same selector with different conditions and operations. The configured ongoing hexproof and power queries returned MATCH on the conditional declarations and linked them to the same attachment roots consumed by the selector. In prepared controls, either Equip was accepted against a qualifying host or a Goblin Piker. Helm spent one mana and granted hexproof to Krenko. The Piker gained stats and remained targetable. Censer spent two mana and added two power to Prodigal Pyromancer and one to Piker. Both Censer hosts received vigilance. The prepared branches started independently from the same state. Sword of the Animist supplied an unconditional attachment control and stayed outside the conditional selector. [Attachment research](ATTACHMENT_CONTEXT.md) · [Verified native targeting scope](NATIVE_TARGET_CONTROLLER_CORRECTION.md)

The allocation sees the offered actions, original sampled choice and currently public battlefield. It uses no private opponent information, future draws or observed future results. It covers ordinary single-target Equip and positive conditions on that host. Triggered attachments, group payoffs such as Goblin Caves, unsupported conditions, simultaneous prerequisites and effect valuation stay outside the selector.

## Workload and comparison

The ordinary two-seat native games start at 20 life, with seven-card hands, no mulligans and the same unframed EXTENDED policy. These small populations are experimental and include duplicates.

| Seat | Ordered population before the seeded shuffle |
| --- | --- |
| Focal · 28 | 12 Mountain, 3 Champion’s Helm, 3 True-Faith Censer, 3 Goblin Piker, 2 Zurgo Bellstriker, 3 Monastery Swiftspear, 2 Mogg Fanatic |
| Opponent · 29 | 15 Mountain, 3 Shock, 1 Shatter, 3 Raging Goblin, 4 Goblin Piker, 3 Hill Giant |

Independent trajectories keep their sampled path. Both successive arms allow branching at even-numbered start indices, with up to two splits per start. The probe can split on turns 4 through 18. At each accepted split it follows the original action and one alternate, preserving native state and the gameplay random stream after the policy draw. One randomly chosen child may split again on a later turn. Each considered window uses the existing one-in-four probe and at most six alternative proposal draws. The informed arm reserves its early splits for focal equip alternatives on two of every three branchable starts. From turn 13 it can fall back to the ordinary proposal pool when no signal exists. The remaining branchable starts use the ordinary pool throughout. Allocation has its own random stream. A path stops after 23 player turns, at 1,050 native submissions, at a native terminal state or at an execution boundary. Work includes each shared prefix once and completes the current family when the batch reaches its target.

All arms observe the same probe-window domain, including unbranched paths. It excludes play-land and mana draws as well as windows without a supported decision family. A window is a checkpoint encounter and can recur on later turns. The primary discovery unit is an independent start with an observed qualifying attachment. A qualifying attachment needs a native attachment event and a matching post-transaction prerequisite observation. The receipt separately records projected characteristics, inactive and unresolved observations, coarse equipment/host pairs, damage sources to the opposing seat and native losses. Only the checkpoint signal informs live allocation.

## Results

The first pilot found zero qualifying windows in 11,888 submissions. After the documented population change, the second pilot found qualifying attachments for both cards, one directly guided split and two opponent losses in independent play. The two main seed batches then targeted 16,000 submissions per arm, without tuning the selector. Variant order was reversed in the second batch.

| Seed batch | Allocation | Native submissions | Seconds | Starts / paths | Starts with qualifying attachment | Starts with opponent loss |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| 261000 | Independent | 16,277 | 17.50 | 28 / 28 | 5 | 3 |
| 261000 | Successive | 16,534 | 13.12 | 16 / 32 | 3 | 1 |
| 261000 | Mechanically informed | 16,627 | 12.78 | 19 / 37 | 5 | 2 |
| 262000 | Independent | 16,277 | 11.33 | 28 / 28 | 3 | 2 |
| 262000 | Successive | 16,125 | 12.26 | 16 / 32 | 3 | 1 |
| 262000 | Mechanically informed | 16,933 | 12.71 | 19 / 36 | 4 | 2 |

Independent, successive and informed arms found respectively 2.46, 1.84 and 2.68 qualifying starts per 10,000 submissions. Taking only whole families through the smallest completed work budget in each batch preserved the totals of 8, 6 and 9 qualifying starts. The smallest completed elapsed times were 12.78 and 11.33 seconds. Those time cutoffs yielded 6, 6 and 9 qualifying starts, but let the informed arm spend about 31,600 native submissions compared with 26,300 fresh. JIT, run order and whole-family cutoffs affect the time comparison. The work comparison supplies the stronger reference.

The informed arm found five qualifying starts whose original paths had none, versus two in successive branching. All five informed gains came from ordinary proposals, either from the unrestricted allocation or after the late fallback. The main runs contained just one directly guided split. Fresh, successive and informed play encountered 15, 19 and 12 qualifying windows respectively. Their all-original endpoints matched in every shared start, with 19 matched seeds per batch. The larger number of starts and extra outcomes in the informed arm therefore provide evidence about allocation timing and shared-prefix reuse. They leave the proposed mechanical selector's discovery advantage unproven.

The informed scheme avoided 9,103 hypothetical prefix submissions relative to replaying its leaves independently. The unrestricted successive arm avoided 4,841. The informed arm spent 11.31 seconds in enumeration, 13.56 seconds in native processing and 3.0 ms on fork creation. Signal evaluation and post-transaction checks took 26.8 ms. Some of that time is included in the 30.9 ms probe total. The analogous unrestricted costs were 11.02 seconds, 13.76 seconds, 2.1 ms for forks, and 20.0 ms in shared observation. Wall time includes initialization, observation, probing, validation and endpoint digesting. It excludes one-time extraction, log serialization and separate witness replay.

All arms saw the same five coarse damage-source and combat/effect labels against the opposing seat. At shared seed 261004, unrestricted branching opened paths with Zurgo combat and Shock damage to that seat outside its original path. The informed arm deferred its first split to turn 14 and missed those alternatives. Six informed endpoints lost the opponent from four starts. Two starts needed a branch to reach the loss, and both used ordinary proposals. Fresh reached five opponent-loss starts and unrestricted successive reached two. The one incomplete main path was at fresh seed 261021, where a blocker submission rejected Zurgo Bellstriker blocking a creature above its allowed power threshold. The revised pilot also had one unsupported CombatResolutionDecision. Both remain explicit execution boundaries.

### Native alternatives

- **Pilot 260102, after submission 292.** The ordinary choice cast Goblin Piker. The informed alternative equipped Champion's Helm e3 to Zurgo e8, and native resolution recorded a 4/4 host with hexproof. The next split compared Shatter with passing after submission 314. Both descendants had already received the Helm contribution. That subsequent choice can change persistence independently of the commitment to equip.
- **Main 261002, after submission 322.** A late fallback compared passing with casting True-Faith Censer. Only the cast suffix later equipped Censer to Monastery Swiftspear with the Human gate active. The cast incurred its cost and put the card on the stack. Later choices established the attachment.
- **Main 262008, after submission 421.** The ordinary choice spent one red on Zurgo. The guided choice tapped two Mountains and activated Censer `e19` on Swiftspear `e25`. Native resolution attached it on turn 17 at submission 424. The original path reached the same physical attachment on turn 19 at submission 476 and later attached another Censer. Selection accelerated a real contribution by two numbered turns and 52 submissions. Both suffixes stopped at the turn limit. Their later life totals also reflect subsequent choices.

A matching condition can make an alternative mechanically informative even if no lasting advantage follows. Correlated descendants show outcomes reachable from a shared prefix. The start counts and finite-budget results leave strategic value, frequency under competent play and general exploration efficiency unresolved.

## Next increment

- **Model A.** Preserve ordinary equip and conditional host bindings as reusable facts. The next useful native check is the exact Zurgo blocker offer and submission mismatch before any broader targeting or combat change.
- **Model B.** Keep conditional compatibility separate from whether the equipment, its host and the payment coincide in a live decision. The two existing configured queries supplied suitable bounded evidence for this study.
- **Model C.** Preserve independent starts for breadth and use the attachment signal for targeted explanation. If testing search efficiency again, compare mechanical reservation against a reference that defers the same fraction of splits to the same turn range without consulting mechanics. This isolates the timing change under which most of the extra evidence appeared. Choose a workload whose pilot yields several direct signal-driven splits before raising the budget.

## Reproduction and verification

Application main `96c061ca1a9c324c6e67099f0325cb1947da5a2d`, measured source `fb3143ba55b71ad49300629c2b9cb8d7cba5f207`, and clean Argentum app-stable `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The engine seed is the batch seed plus the independent-start index. The policy seed adds 10,000 and the allocation seed adds 20,000. On Windows with JDK 25, run these commands from the application root and read the XML before another test invocation replaces it.

~~~powershell
$env:MODEL_C_MECHANICAL_RUN='pilot'
.\dev.ps1 test --offline --tests '*MechanicalAllocationTest'

$env:MODEL_C_MECHANICAL_RUN='main'
.\dev.ps1 test --offline --tests '*MechanicalAllocationTest' --tests '*NativeGameplayTest' `
    --tests '*SuccessiveBranchingTest' --tests '*ExplorationDecisionCoverageTest' `
    --tests '*AttachmentContributionScenarioTest'
Get-Content build/test-results/test/TEST-dev.mtg.assistant.scenarios.MechanicalAllocationTest.xml |
    Select-String 'MECHANICAL_(FACTS|CONTROL|ROOT|REPLAY)'

$env:MODEL_C_MECHANICAL_RUN='guided-witness'
.\dev.ps1 test --offline --tests '*MechanicalAllocationTest'
Get-Content build/test-results/test/TEST-dev.mtg.assistant.scenarios.MechanicalAllocationTest.xml |
    Select-String 'MECHANICAL_REPLAY'
Remove-Item Env:MODEL_C_MECHANICAL_RUN
~~~

The focused main command passed 29 tests across five suites in 3m 28s. The targeted replay passed all four study tests in 2m. The receipt retains 30 selected path replays across the pilots, main batches and targeted check. Replaying and serializing them took about 8.50 seconds and produced 14.87 MB in memory. The compact receipt is about 253 KB. The targeted check reproduced the main seed's exact splits and endpoints. The original-path audit compared every native submission, result and event for the selected families. The cross-arm receipt comparison checked original endpoint digests, and prefix work reconciled with every retained branch family.

Measured with Temurin 25.0.4.1+1-LTS on Windows build 26300, with four visible JVM processors and a 2 GiB test heap cap. Shared interpretation, eligibility, discovery policies, native gameplay completion and engine source stayed outside the change. The full application, catalog-wide comparison and browser gates were unexecuted.
