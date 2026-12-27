# Model C Krenko disruption and recovery

Earlier activation sometimes preserved production through a lethal Bolt. Native branches also demonstrated continued damage from retained tokens and a paid commander recast. The Mass Hysteria list had one extra ordinary game with Krenko production under Bolt, entirely from one matched seed where an existing Goblin Chieftain also granted haste and raised toughness. The evidence supports the timing mechanism and leaves a construction advantage unresolved.

## Method

The comparison retains both ordered libraries from PR #144. Mass Hysteria replaces Goblin Piker in the modified deck. It can make a newly entered commander eligible to tap while still summoning sick and also changes the availability of early attacks. The slot gives up a 2/1 Goblin, a tribal count input and a potential sacrifice resource. Both constructions keep their other haste sources. This study asks when the haste window helps under removal, with no assumption that haste, an earlier activation or a recast improves the outcome.

The `UNOPPOSED` and `COMMANDER_BOLT` shells start with the same staged Mountain and parked physical Bolt. In the removal arm, the existing rule releases that Bolt after the first accepted transaction leaving the commander in play at or after turn four. The opposing shell submits it at the first supported affordable opportunity against the commander. Priority, native targets, damage, state-based actions, the command-zone prompt, tax and all subsequent plays use Argentum. Both shells otherwise pass and make empty combat declarations.

The opt-in observer distinguishes exposure, attempted submission, accepted cast, hit, fizzle, countering and a resolution without a confirmed hit. It records the targeted battlefield visit from the submitted native action, any departure of that visit during the outstanding threat, and the tracked token visits and other permanents left on the battlefield. A departure in the same transaction as Bolt damage has that evidence grade. Production after a loss is separated into an older activation of the lost visit, production from a newly established commander visit, independent production and unattributed output. The recovery interval ends at a confirmed token batch that joins a new visit's activation to its native stack identity. Command return, paid recast and entry are separate milestones. A cutoff with no recovery supplies an observed limit.

Natural forks vary supported actions before Bolt is cast, while it is on the stack, at the native command-zone choice, and at an available command recast. The focal policy is ordinary between explicit submissions. Early choices can yield the same outcome later. Sibling comparisons retain both a shared submission span and the latest common completed player turn. Ordinary game frequencies come from the original starts. Conditional siblings share history and supply reachability evidence.

The request uses 18 matched starts per cell with engine seeds `701000–701017` and policy seeds `711000–711017`. Each history is bounded by 40 player turns, 1,800 submissions and a 60-second sampling guard per cell. Adaptive allocation has 14 roots and up to 2,800 extra submissions per cell. The independently restarted ordinary reference spends the same native work as its integrated arm, including any supplemental starts required to spend that budget. Each cell audits one full broad trajectory and all explored branches through existing replay verification.

## Ordinary trajectories

The stage columns count games. The totals describe output observed before each history's terminal or cutoff. Each cell has 18 original histories.

| Construction and condition | Commander entered / ready / produced | Released / cast / commander lost | Krenko tokens | Total tokens / median / largest game | Opponent losses |
| --- | ---: | ---: | ---: | ---: | ---: |
| Piker, parked Bolt | 6 / 5 / 5 | 0 / 0 / 0 | 187 | 238 / 2.5 / 84 | 6 |
| Piker, live Bolt | 6 / 2 / 1 | 6 / 5 / 5 | 6 | 63 / 2.5 / 10 | 5 |
| Hysteria, parked Bolt | 6 / 5 / 5 | 0 / 0 / 0 | 139 | 189 / 2.5 / 84 | 6 |
| Hysteria, live Bolt | 6 / 3 / 2 | 6 / 5 / 4 | 12 | 68 / 2.5 / 10 | 5 |

Two original games, one per construction, reached release without an observed cast. Releases occurred on player turns 18–40. The ten accepted Bolts were cast two to six submissions after release and hit two to six submissions after casting, within the same player turn. One hit left the original commander visit intact. In that Hysteria history, seed 701003, Krenko entered on turn 30 with Goblin Chieftain and Mass Hysteria established. It resolved six tokens with Bolt still on the stack and survived three damage at four toughness. In the baseline trajectory for that seed, it entered on turn 24, died and produced zero. The later variant entry coexisted with redundant haste and enhanced toughness. The event sequence explains the observed survival and gives no isolated marginal effect for Mass Hysteria.

All ordinary Krenko production under disruption resolved with Bolt on the stack. Neither list resolved a Krenko batch before release, between release and cast, or after Bolt settled in its original histories. Both had a separate Fervor history that produced in response and then lost Krenko. Across the nine original losses, tracked tokens survived the loss in eight games. Both constructions dealt 19 post-loss damage from retained token visits across three games apiece. Independent named producers supplied 13 tokens in three baseline loss histories and 10 in two modified loss histories. One commander returned to command. No original history recast after the tracked loss or resumed Krenko production.

The extra ordinary starts supplied a fizzle case in both lists at seed 701019. The targeted commander visit left before settlement, so the fizzle and loss are separate outcomes. Those starts still supplied no verified recovery. A zero recovery incidence among five and four original losses leaves broad uncertainty. The cell-specific Wilson upper bounds are 43% and 49%.

Seed 701003 accounts for the entire paired difference in Krenko production in each condition. The variant had 48 fewer Krenko tokens in that unopposed pair and six more under Bolt. The remaining 17 pairs tied on commander output in each condition. Relative to each construction's parked control, five paired seeds produced fewer Krenko tokens under Bolt and thirteen tied. Omitting each cell's largest commander contribution leaves 106 versus 0 baseline and 58 versus 6 variant in parked versus live conditions. This sensitivity preserves the observed pressure effect and makes the sparse basis of the construction contrast explicit.

## Conditional findings

- **Activating in response preserved a batch after lethal removal.** In baseline seed 701006 at submission 936 on turn 40, with Fervor active, the activation resolved five tokens at 939 before Bolt killed Krenko at 941. Passing led to the same commander visit dying with no additional production. Nine tracked tokens were present at the first loss, versus four at the second. Through the end of turn 40 and the common 27 submissions, those retained resources dealt five versus three token combat damage.
- **An older ability could resolve after the commander died.** In the modified construction at seed 701006, checkpoint 929 on turn 40, activating before Bolt was cast put the ability below Bolt. Bolt killed Krenko at 937 and the older activation resolved four tokens at 940. Passing first led to an activation above Bolt and five tokens before death. Across the common 24 submissions, the four-token line dealt five token combat damage and the five-token line dealt zero. The alternative casting Goblin Heelcutter also led to a post-loss batch from the older commander visit. Subsequent native decisions varied, so timing and batch size each describe the reachable sequence without isolating their independent effects on damage.
- **A fizzle could coincide with loss of the capability.** In baseline seed 701000 at 866, an explicit Goblin Bombardment response spent Krenko as a cost. Bolt fizzled. Passing let Bolt hit and kill the same visit. Both lines lost the commander. At the separate command-zone fork in seed 701013 at 543, returning Krenko and leaving it in the graveyard both yielded three token combat damage over 96 common submissions. Only one route reopened casting eligibility.
- **Paid recovery and independent closing were both reachable.** In baseline seed 701003 at 789 on turn 34, recasting cost six mana, established a new visit and produced ten tokens at 799. The recast line and the Goblin Tunneler line each reached opponent life zero in the common 18 submissions. Their token combat damage was 14 and two respectively. Passing did not reach a loss within that window. A second recast witness in the same seed produced nine tokens. The witnesses share a natural history and do not establish an ordinary recovery rate.

At matched native work, integrated exploration added a survived hit and recovered production to the baseline pressure evidence, and a post-loss resolution from the old visit to the Hysteria evidence. Ordinary sampling supplied the variant fizzle case that branching missed. The study confirms that established haste can make a live response available, that production can survive loss of the producer, and that rebuilding competes with other ways to finish. It leaves open whether the Hysteria substitution improves recovery across starts or against other removal.

## Cost, incomplete histories and integrity

| Construction and condition | Native submissions per arm | Branch submissions | Broad / branch / branch replay seconds | Ordinary seconds |
| --- | ---: | ---: | ---: | ---: |
| Piker, parked Bolt | 17,409 | 2,539 | 22.38 / 4.25 / 5.15 | 15.07 |
| Piker, live Bolt | 17,895 | 2,704 | 12.91 / 3.80 / 5.05 | 14.13 |
| Hysteria, parked Bolt | 17,405 | 2,698 | 12.18 / 3.16 / 3.54 | 13.88 |
| Hysteria, live Bolt | 17,485 | 2,571 | 11.60 / 3.21 / 4.24 | 13.30 |

The 288 conditional paths used 10,512 branch submissions. Shared replay verified 32,281 submissions against 174,947 for separate replays, an 81.5% submission reduction. Model B setup and serialization are outside per-arm timings. Broad timings include one full replay per cell. Root discovery took 0.01–0.04 seconds per cell. All four ordinary references reproduced their 18 original starts and used three additional starts. The receipt retains stop reasons for both methods.

The original cohort included four unsupported face-up offers and two activation mana rejections. All stopped before exposure. Seed 701005 exposed the same unsupported `Turn face-up ({R})` action in all four cells. The sampler lacks a completion for that native action. Seed 701016 rejected Battle Cry Goblin's native `{1}{R}` activation in both Hysteria conditions. The fixed mana cost and rejected native submission are identified. The receipt does not establish why the offer and payment disagreed. Two correlated baseline conditional paths at seed 701017 also stopped on a face-up offer. Omitting seeds 701005 and 701016 from all four ordinary cells leaves commander token totals and opponent loss counts unchanged. All four cells and the branch failures remain in the receipt. No legality or sampling change was needed to answer the bounded disruption questions.

## Reproduction

Use JDK 25 with application revision `919defa9a4230e51ab11589afedce299f2107257` and clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`.

```powershell
$env:MODEL_C_COMMANDER_RECOVERY = '1'
.\dev.ps1 test --offline --console=plain --tests '*CommanderCoverageTest' --tests '*CommanderEvaluationTest' --tests '*EvaluationAttributionTest' --tests '*NativeGameplayTest' --tests '*CommanderSacrificeConversionTest'
node docs/evidence/model-c/summarize-krenko-recovery.cjs build/test-results/test/TEST-dev.mtg.assistant.scenarios.CommanderCoverageTest.xml docs/evidence/model-c/krenko-recovery-receipt.json
```

[Runnable request](evidence/model-c/krenko-recovery-request.json) · [Comparative receipt](evidence/model-c/krenko-recovery-receipt.json)

The focused run reported 32 passing tests, including the opt-in recovery workload, native replay and the existing haste control. The receipt regenerated byte for byte, and both ordered lists matched PR #144. Five historical opt-in studies returned early with their flags unset. The full application suite was outside the run.
