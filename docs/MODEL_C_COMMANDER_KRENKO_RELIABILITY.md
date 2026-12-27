# Model C Krenko sampling reliability

Four matched batches confirmed occasional ordinary Squee production and narrowed uncertainty about terminal differences. The Squee list recorded two additional opponent losses per condition. The paired intervals still included differences in both directions. Opportunity-centered branching explained when either slot could contribute, and longer follow-up connected several already-established capabilities to damage.

## Design

The comparison uses the original Goblin Piker and Squee, Dubious Monarch libraries from PR #146, with the parked-Bolt reference and live commander Bolt available from turn four. The ordered lists differ in one slot. Mass Hysteria was omitted to concentrate the budget on a documented exposure bottleneck. The Squee slot bundles an additional mana requirement, a different body, haste, attack-triggered production and a graveyard casting route.

The [fixed plan](evidence/model-c/krenko-reliability-plan.json) specifies four disjoint batches of 24 matched engine and proposal seeds per construction and condition. Each scheduled game gets up to 40 turns and 1,800 submissions, with a 60-second sampling guard per cell. We stopped at the scheduled batch ceiling. Each cell has one full broad replay. Every reported branch is replayed through the shared-prefix verifier.

Opportunity-centered breadth uses up to 18 roots and 36 submissions per lane. On the fourth batch, opportunity-centered adaptive and general adaptive each use up to 12 roots and 144 submissions per lane. All cap branch work at 1,728 submissions per cell. Both focused arms start with a reservoir of one root per game and opportunity family. They vary a supported native plain cast against a competing cast and passing, or a legal optional attacker against holding it while retaining mandatory attackers. They reuse existing downstream forks. The focus is set by the explicit evaluation slot, and all ordinary arms use the same unframed proposal policy. The independently restarted ordinary reference reproduces the first 24 histories and spends the branch budget on additional starts, including an explicitly marked partial start if necessary.

Incidence is per started ordinary gameplay history. An affordable native cast offer is a candidate and can still be refused. A cast in the ledger or an accepted opening validates execution. Completed branch siblings can be compared up to the smallest shared number of submissions from their root. The full branch endpoint gives additional reachability evidence at its recorded depth. Denominators for ordinary incidence exclude reference replays, branches and extra budget-truncated reference games.

The receipt records per-batch and cumulative Wilson intervals for observed binary incidence, with paired percentile-bootstrap intervals resampling seed pairs within each condition. For terminal differences it also reports a conservative interval formed from simultaneous exact binomial bounds on the two discordance rates. A seed reused across conditions contributes one pair within each condition. The intervals describe this policy and observation horizon. Interruption sensitivity includes complete-pair counts and extreme terminal bounds when an unsupported or rejected history could have closed. Pooled production is accompanied by medians, the largest trajectory, and sensitivity to removing that trajectory.

## Ordinary sampling

Each row is 96 starts. The receipt retains all 16 population cells and the cumulative estimates at 24, 48, 72 and 96 starts.

| Condition and slot | In hand | Plain cast offered | Cast and established | Games with slot production | Slot tokens | Games with slot damage / damage | Opponent losses | Interrupted |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Parked Bolt, Piker | 32 | 27 | 15 | 0 | 0 | 11 / 81 | 37 | 3 |
| Parked Bolt, Squee | 32 | 23 | 13 | 11 | 30 | 11 / 179 | 39 | 6 |
| Live Bolt, Piker | 33 | 27 | 13 | 0 | 0 | 10 / 85 | 35 | 3 |
| Live Bolt, Squee | 33 | 23 | 14 | 12 | 31 | 12 / 183 | 37 | 7 |

The slot reached hand with the same observed incidence in both constructions. Plain casting was offered for Piker in four more matched games per condition, consistent with Squee costing one more mana. All observed slot casts coincided with a plain offer in the same game. The first 24 starts saw a slot in hand in only two parked-Bolt games per list, compared with 9–11 in each later batch. The four-batch estimate for hand access is about one third, with a 95% Wilson range of 25–43% parked and 26–44% live. Squee produced in 2, 2, 3 and 4 games with parked Bolt and 2, 2, 4 and 4 with live Bolt. The resulting incidence ranges are 7–19% and 7–21%. This establishes that the pathway converts occasionally under ordinary sampling and that access alone overstates availability.

Of Squee’s 179 and 183 slot-linked damage, 111 and 113 were tied to its tokens. Squee contributed more pooled slot damage, with zero as the game median in every cell and a maximum of 33 in each Squee condition. The paired mean increase was about one point per start in both conditions. The paired bootstrap intervals still included zero. Whole-deck production was 838/805 tokens parked and 243/255 live in Piker/Squee order. Parked-Bolt seed 771023 made 93 tokens in each list. The medians across all starts were two and three. Commander output fell from 658/600 to 32/26 under live Bolt. Median total mana spent was 14 in each parked cell and 15 in each live cell. The receipt separates damage, production, native payments and exact token links.

| Starts per cell | Paired Squee minus Piker loss incidence, parked | Same difference, live Bolt |
| ---: | ---: | ---: |
| 24 | +4.2 pp [−16.6, +23.8] | +4.2 pp [−16.6, +23.8] |
| 48 | +2.1 pp [−8.7, +12.6] | +2.1 pp [−12.2, +15.8] |
| 72 | 0 pp [−8.5, +8.5] | 0 pp [−10.6, +10.6] |
| 96 | +2.1 pp [−6.0, +9.8] | +2.1 pp [−7.3, +11.1] |

Brackets show conservative 95% intervals for recorded native opponent loss. The four batches contributed Squee-minus-Piker differences of +1, 0, −1 and +2 games under each condition. Only four parked and six live pairs disagreed at the endpoint. Among 90 parked and 89 live pairs that reached the horizon or a native terminal on both sides, the differences were +2 and +3 games. Treating interrupted histories as unknown changes the feasible observed terminal differences to −1 through +8 and −1 through +9 games. The larger sample narrowed uncertainty while leaving the relative construction result inconclusive.

## What exploration added

Focused breadth tested all 23 Squee plain-cast games per condition and established it on the cast fork in each. In the common sibling windows, 12 parked and 13 live cast forks produced tokens. Following the full scheduled lane endpoints added one productive cast fork per condition. Across all fork types, 22 parked and 20 live seed histories supplied a Squee production-and-damage route. Eleven parked and eight live were from seeds where their ordinary histories recorded no Squee production. Piker cast forks also established the slot in all 27 offered games per condition, and branch damage appeared in one parked and two live seeds without ordinary Piker damage. These are counts of seeds with conditional witnesses.

The live-Bolt cell at seed 772004 supplied a natural cast checkpoint at submission 508, turn 25. Ordinary play recorded no Squee production. The Squee fork spent three mana over the next 24 submissions, produced one token and recorded two combat damage from Squee plus one from that token. The Goblin Ringleader fork spent five mana over the same submissions and dealt zero combat damage. Passing spent zero and also dealt zero. These paths demonstrate a resource tradeoff at the checkpoint.

The live-Bolt cell at seed 772006 showed a different consequence. From submission 992, turn 39, Squee produced a token in the common 20 submissions and recorded zero combat damage. Establishing Goblin Smuggler reached a native opponent loss with five combat damage from the developed board. The pass fork recorded zero combat damage in that window. A realized token batch alone left the comparison of downstream outcomes open.

## Cost and allocation

Across the four breadth batches, ordinary discovery used 327,138 native submissions. Branching used 25,329. The independent ordinary reference spent the same 352,467 submissions, reproducing the scheduled ordinary histories and starting ten additional histories per construction and condition, four of them budget cutoffs. Those additional histories offered each slot twice per condition and established neither slot. Their small count limits conclusions about the return from further starts.

Broad work took 316.5 seconds, including 137.9 for enumeration, 0.37 for checkpoint discovery, 5.12 for observation and 6.21 for scheduled broad replays (13,384 submissions). Branching took 37.8 seconds, including 9.67 for enumeration and 0.72 for observation. Shared branch verification took another 62.7 seconds and 118,222 submissions, compared with 566,757 separate replay submissions, a 79% reduction. Ordinary reference execution took 285.7 seconds, including 7.60 for observation. Diagnostics submitted no probes in this study. The per-cell timers exclude catalog setup and serialization. Independent CLI runs had a cold first cell, and ordinary reference execution followed the integrated arm in each cell.

On the fourth batch, breadth and deeper focused coverage selected the same 40 focal cast and attack contexts across the four cells. Longer lanes exposed conditional contributions at shared roots. In parked-Bolt seed 774005, from Squee cast checkpoint 810, breadth ran 12 submissions. The deeper lane with the same prefix and suffix seed reached one token at submission 17 and five linked or direct combat damage at submission 22. In two Piker roots, breadth ran 36 submissions and deeper exploration reached two damage at submission 59 parked or 58 live. Neither focused allocation reached a fourth-batch native opponent loss in a branch, so added depth mainly helped connect establishment to utilization.

| Fourth-batch allocation | Branch submissions / seconds | Shared branch replay submissions / seconds | Branch endpoints | Seeds with Piker damage, parked / live | Seeds with Squee production and damage, parked / live |
| --- | ---: | ---: | ---: | ---: | ---: |
| Focused breadth | 6,408 / 9.8 | 31,716 / 16.6 | 279 | 2 / 2 | 5 / 4 |
| Focused adaptive | 6,857 / 8.8 | 22,968 / 11.6 | 232 | 5 / 4 | 6 / 4 |
| General adaptive | 6,864 / 9.1 | 26,795 / 13.5 | 171 | 0 / 1 | 2 / 2 |

Each allocation independently ran the same 80,976 broad submissions. Scheduled broad replays added 3,362 submissions per arm, and the equal-submission ordinary references ran for 66.5–67.8 seconds. General adaptive established Squee in branches from one seed and Piker in none. It also exposed methods outside the compared slot. In the baseline live-Bolt cell, only general adaptive observed Krenko’s Command token production and Impact Tremors noncombat damage among the three branch collections. These are separate source observations. All three fourth-batch branch allocations reached zero native opponent losses. Across the four breadth batches, 1,070 of 1,088 branch endpoints met a decision cutoff, five reached the turn horizon, 11 reached a native terminal and two were rejected.

For a prospective single-slot comparison, define the sample ceiling and required precision in advance. Spend the initial budget on independently initialized matched batches and retain a game-level opportunity funnel. Allocate short native forks to naturally observed slot offers and relevant alternatives. Extend selected lanes only where the next attack, resolved payment or resource use can answer the comparison. Keep some general exploration for other deck relationships. The focused adaptive arm cost less in shared-prefix verification on this cohort and revealed additional utilization. The ordinary batches improved estimates of availability and rare contributions. The remaining terminal uncertainty and sampled-policy scope leave small construction differences unresolved.

## Integrity

The original policy reproduced both PR #146 stops in a five-start Squee audit. Seed 751002 stopped after 224 submissions at a native mana-source prompt. The enabled policy reached a terminal at 571. Seed 751004 again rejected the Balloon Brigade activation at submission 546. Its rejection is an execution failure from the native payment path. The opt-in sampler retained the atomic refusal and reached its turn horizon at 932 submissions. The other three audit digests matched between policies. Audit rows reuse historical seeds and are outside the estimates.

The completion policy samples between the native auto-payment suggestion and an explicit refusal when available. The sampler leaves mandatory prompts without a supported suggestion unresolved. For the known activation failure it only defers an unchanged-state, event-free native rejection of a selected auto-payment offer when another offer remains. The procedure keeps all submitted rejections in the receipt. Every payment still goes through native validation. Existing requests retain their historical behavior.

The fresh ordinary samples had three unsupported face-up starts per construction and pressure cell, all on the same three engine seeds. Squee had three further interrupted starts parked and four live when the native self-zone cast offer required four graveyard exiles. The native offer used the self-zone permission. The engine supplied the fixed-count picker metadata. The existing sampler completed that payment shape only for escape. The follow-up `countedSelfZonePayment` option reuses the sampled fixed-count payment handler for this offer shape. It is separate from the measured cohort. The receipt and terminal sensitivity preserve the original interruptions.

Token damage now carries the exact native token visit checked against the damage event snapshot. Evidence joins require that token in the producing batch as well as the submission clock. All relevant inherited batches are retained across a fork, and the legacy submission-only projection emits only unambiguous clocks. When a native transaction supplies multiple possible resolutions without a reliable source binding, the entry remains observed with unresolved producer attribution. The focused regression checks distinct token visits at a shared submission and a stale timestamp. The receipt generator also checks two distinct batches at the same clock.

## Reproduction and verification

The study’s application base was `aedd94699dc4113fc5d5260591c1893e81f4e0ac`, the merge of PR #146. The production source was commit `5628a3567190b115783b4d9860c1a19353a713df` with source tree `c859b4bff6f040dc3ac7aafcb340344292792955`. The install recorded a `+dirty` suffix while the report tooling was in progress. The production sources matched the commit. The installed application JAR SHA-256 was `c464c1e3c0564cf9342d26728e4dbf6fc6e4df832423228b37ff5275e220260d`. Argentum was clean at `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The receipt records the engine implementation digest and exact proposal policy.

Use JDK 25 and a new output directory. The receipt reports host timings, which vary on re-execution.

```powershell
.\dev.ps1 installDist --offline
$study = "generated/krenko-reliability"
$tool = "docs/evidence/model-c/krenko-reliability.cjs"
node $tool prepare $study
$inputs = Get-ChildItem "$study/*.request.json" | Sort-Object @{ Expression = {
    if ($_.BaseName -like "mana-*") { 0 } else { 1 }
} }, Name
foreach ($scenarioFile in $inputs) {
    $result = Join-Path $study ($scenarioFile.Name.Replace(".request.json", ".result.json"))
    & .\build\install\mtg-assistant\bin\mtg-assistant.bat research commander-evaluate --request $scenarioFile.FullName --output $result
    if ($LASTEXITCODE -ne 0) { throw "Evaluation failed for $($scenarioFile.Name)" }
}
node $tool summarize $study "$study/receipt.json"
```

The compact receipt regenerated byte for byte with SHA-256 `05b81e1d55344ebc6f31f52ce3c6b96f0e9623736c12065991b17e0c93b35d68`. The report checks cover all 1,491 comparative branch endpoints, exact ordinary reproduction and retained replay boundaries. The updated join also regenerated PR #146’s historical receipt byte for byte from its retained native output.

The focused application run at `86561a5e5b7fa0e07e36a318a7e5369a93ee4dcd` passed 30 tests with no skips. It covered native mana prompts, token visit identity, shared replay and the opt-in self-zone payment from checkpoint 853 of Squee seed 771011. The resumed sampler paid the native offer with four distinct graveyard exiles, cast Squee, and replayed the accepted transaction. Earlier runs at `2786e09` and `a8197bd` each had one failing checkpoint test. The fixture now uses the evaluator’s token registry and its forkable policy stream. The full suite was outside this run.

```powershell
.\dev.ps1 test --offline --console=plain --tests "*CommanderEvaluationTest" --tests "*EvaluationAttributionTest" --tests "*NativeGameplayTest" --tests "*CommanderSacrificeConversionTest"
```

[Comparative receipt](evidence/model-c/krenko-reliability-receipt.json)
