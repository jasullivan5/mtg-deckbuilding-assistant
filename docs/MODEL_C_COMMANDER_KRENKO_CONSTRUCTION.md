# Model C Krenko construction sensitivity

The two Krenko packages showed different production and conversion paths within the fixed budget. The available precision did not distinguish terminal performance.

## Prospective comparison

Both lists retain the same commander, mana base, opponent shell and 96 library cards from the established Krenko reference. Each replaces Goblin Firestarter, Goblin Piker and Goblin Heelcutter at their original library positions. This keeps the construction change paired while preserving the ordinary random proposal policy. The original library serves as the construction anchor. The comparison spends its ordinary starts on the two packages.

| Package | Added cards | Native prerequisites and collateral effects |
| --- | --- | --- |
| Haste | Mass Hysteria {R}, Rising of the Day {2}{R}, Urabrask the Hidden {3}{R}{R} | Persistent grants require a resolved permanent. Mass Hysteria also grants opposing creatures haste. Rising adds one power to controlled legendary creatures. Urabrask is a 4/4 body and opposing creatures enter tapped. Two slots are enchantments, and Urabrask is outside the Goblin count. |
| Alternatives | Witty Roastmaster, Squee, Dubious Monarch, and Pashalik Mons at {2}{R} each | Roastmaster is a non-Goblin body and damages each opponent when another creature enters under its controller. Squee adds a Goblin body with haste, an attacking token per attack trigger, and a graveyard cast using {3}{R} and four other cards. Pashalik adds a Goblin body, a Goblin-death damage trigger, and two tokens for {3}{R} and a sacrificed Goblin. |

The shared removed slots cost {R}, {1}{R} and {3}{R}. Firestarter supplied a pre-attack sacrifice for damage, Piker supplied a body, and Heelcutter supplied dash and temporary block prevention. Both packages total nine printed mana across the three slots, with distinct timing, red-pip and body distributions. The existing haste, token, damage and sacrifice cards remain available in both lists. The structural hypothesis was earlier Krenko utilization with persistent haste versus more ways to produce and convert resources through independent cards. The same capabilities can overlap or complement those already present.

Models A and B bound candidate admission before gameplay. The native definitions supply timing, resource and target relationships. Commander-scoped composition matched all three ongoing haste grants, the Squee attack and Pashalik activation token paths, and the Pashalik death and Roastmaster entry damage paths. Every selected printing had effective mono-red Commander eligibility. The receipt retains the exact physical identity and action paths. A structural match establishes a mechanically relevant route for observation.

## Sampling and exploration

The fixed plan uses three disjoint batches of 24 engine and policy seeds per deck and condition. Parked Bolt and live commander Bolt from turn four reuse the previous pressure protocol. Each start has up to 40 turns and 1,800 submissions, with a 60-second sampling guard per cell. Both policies enable native mana completion and fixed-count self-zone payment completion. One broad replay per cell and each conditional branch use native verification. [Fixed plan](evidence/model-c/krenko-construction-plan.json) · [Prior reliability study](MODEL_C_COMMANDER_KRENKO_RELIABILITY.md)

The study assesses a 10 percentage-point terminal difference and a 95% interval half-width of 10 points. A 15-point mechanical incidence difference is considered material when batch direction is stable and paired uncertainty supports it. The ceiling was fixed independently of observed results. Ordinary frequencies count initialized histories, including interrupted histories. Terminal differences use matched seed discordance and conservative simultaneous exact bounds. The receipt keeps batch comparisons, complete-pair sensitivity, worst-case interrupted terminal bounds, and production and damage distributions with largest-start sensitivity.

Each cell uses at most eight adaptive roots and 1,152 branch submissions. A focal reservoir retains one context per game, card and native opportunity family. The engine varies supported plain casts against other casts and passing, and optional attacks against holding a creature while preserving mandatory attackers. At least two root slots remain available for general exploration when eligible contexts exist. Deeper adaptive lanes and existing downstream branches can follow establishment, activation, native payments, recovery and later use. Ordinary comparison games start independently and use the same total native submission count. Only the planned starts enter the ordinary estimates. Related branch endpoints remain conditional witnesses.

## Ordinary construction comparison

| Package and condition | Package in hand / plain offer / entry | Krenko entry / early activation / produced | Krenko tokens | Independent tokens | Opponent losses / without Krenko entry |
| --- | ---: | ---: | ---: | ---: | ---: |
| Haste, parked Bolt | 43 / 33 / 22 | 18 / 10 / 15 | 598 | 136 | 30 / 17 |
| Alternatives, parked Bolt | 45 / 36 / 14 | 17 / 2 / 12 | 595 | 184 | 29 / 19 |
| Haste, live Bolt | 44 / 35 / 23 | 18 / 10 / 8 | 37 | 146 | 24 / 17 |
| Alternatives, live Bolt | 46 / 38 / 15 | 17 / 2 / 2 | 9 | 192 | 26 / 19 |

Each row contains 72 starts. Hand, offer, entry and production are game-level counts. Early activation means a native activation while Krenko was still summoning sick and had haste. Haste increased the observed early activation incidence by 11.1 percentage points in each condition, below the 15-point threshold. Its conservative interval ran from −1.6 to +22.2 points. Across the three batches the counts were 5, 4 and 1 for haste versus 0, 1 and 1 for alternatives. Eight haste-list games per condition recorded an early ready window with a package grant present. Both constructions also reached early activations using shared routes. Among histories with a first production, the median was turn 26 versus 27 unopposed and turn 29 versus 31.5 under Bolt. Those last medians use different realized subsets.

Independent token output was larger for the alternatives list in each batch and condition. The paired mean differences were +0.67 tokens per start unopposed (paired bootstrap 95% interval +0.13 to +1.29) and +0.64 under Bolt (+0.17 to +1.15). Frequency was closer, at 43 versus 47 games unopposed and 45 versus 49 live. The median was two independent tokens in every cell. Excluding the largest independent producer trajectory in each case leaves totals of 127 versus 166 unopposed and 137 versus 178 live. The inserted cards made 42 and 35 tokens across eight games per condition, with batch incidence of 3, 3 and 2. Package-linked damage occurred in 11 and 12 alternative-list games, totaling 136 and 145. Per-card damage can overlap when a payoff uses a token from another package card. Median mana spent was about 14 in all four cells.

Live Bolt was cast in 16 games per list and killed Krenko in the hit transaction in 14 per list. Including later tracked commander departures gives 16 and 15 loss histories. The haste list preserved more Krenko output under this pressure. Its total was 37 versus nine, with paired mean difference of 0.39 tokens per start (bootstrap interval 0.10 to 0.74 in the haste direction). All 24 haste-list Krenko tokens counted after commander loss came from exact activations already submitted before the loss in five games. Recovery activations added zero verified tokens. Independent production after observed loss totaled 16 versus 32 tokens. The decks both closed after observed commander loss in seven games. Unopposed Krenko output was much larger and concentrated, with maximum per-trajectory commander production of 109 and 145 tokens and zero as the per-start median. Total tokens after removing each cell’s largest trajectory were 625 versus 632 unopposed and 170 versus 187 live.

| Condition | Alternative-minus-haste opponent loss difference by 24-start batch | Pooled difference | Conservative paired 95% interval |
| --- | --- | ---: | ---: |
| Parked Bolt | −2, +2, −1 games | −1.4 pp | −18.7 to +16.1 pp |
| Live Bolt | 0, +3, −1 games | +2.8 pp | −13.3 to +18.5 pp |

Both intervals include differences in both directions and exceed the 10-point precision target, with half-widths of 17.4 and 15.9 points. Within each construction, live Bolt changed recorded opponent losses from 30 to 24 for haste and 29 to 26 for alternatives. The paired pressure intervals for each list include zero. The observed relative ordering shifted, with a small terminal contrast and broad uncertainty under both conditions. Among the 69 pairs per condition where both histories completed, the alternative-minus-haste differences were +1 and +4 games. Extreme outcomes for interrupted histories give bounds of −2 through +2 games unopposed and +1 through +5 live in the observed sample. Eight of 288 scheduled histories stopped at the existing unsupported face-up offer, one per haste cell and three per alternatives cell. All 288 scheduled histories started. The recorded ordinary interruptions were unsupported face-up offers.

## Native paths and competing decisions

Both live-Bolt decks closed in seed 791003 through different observed paths. In the haste list, Rising of the Day had resolved before a still-sick Krenko activated at submission 546. Bolt killed Krenko at 550. The queued ability resolved at 553 and created five tokens. Those tokens dealt 27 combat damage before the opponent loss. The alternatives list never produced through Krenko. Squee and Pashalik each made four tokens, and the deck closed after commander loss with damage traced to independently created tokens. These are established routes in the paired histories. Earlier actions and the shared cards also contributed to the outcomes.

At parked-Bolt seed 792014, Mass Hysteria was present when the newly resolved Krenko became ready at submission 725. Immediate activation produced five tokens within 12 submissions. Casting Hordeling Outburst first spent three additional mana, made three independent Goblins, and was followed by an eight-token Krenko activation in the same window. Passing also led to a five-token activation. The fork shows how early access can interact with a decision to develop the board, even within a single turn.

At a natural live-Bolt fork in the alternatives list (791021, turn 12, submission 227), casting Squee produced a token and three slot-linked damage in the common 24 submissions. The Dragon Fodder alternative and passing also yielded damage during that span. The lanes recorded 11, two and four total combat damage respectively. In a separate parked-Bolt lineage (791003, submission 470), three completions of the same native Pashalik target prompt each produced four tokens within 24 submissions. Only the player-target line recorded one opponent damage from Pashalik. Production and target realization can vary independently.

In live-Bolt seed 791015, Roastmaster established after its cast fork at checkpoint 649. The common 36-submission window recorded no slot damage. The longer 60-submission lane captured one native Roastmaster damage. This shows what continuation can resolve after establishment. In haste seed 791003 without Bolt, Urabrask and Shared Animosity yielded nine combat damage each in the common 24-submission window, and passing yielded three. Urabrask’s body and wider haste grant left multiple plausible contributors to that damage.

In the alternatives list, seed 792015 closed on turn 36 in both conditions. Roastmaster dealt ten damage linked to Krenko’s token entries without Bolt. The live-Bolt history recorded zero Krenko tokens. It instead linked three Roastmaster damage to Mogg War Marshal and Goblin Rabblemaster births, plus two Roastmaster damage without a resolved producer. The same payoff could convert tokens from either source. This dependency changed with pressure even when the recorded terminal result stayed the same.

## Cost and evaluation sensitivity

The physical study used 288 planned starts, 96 root checkpoints and 427 conditional endpoints. The 72 focal roots and 24 general roots included cast witnesses for every package member. Conditional endpoints included 403 decision cutoffs, 19 turn cutoffs, three native terminals and two native auto-payment rejections. The two Roastmaster attack siblings at live-Bolt seed 792006 both reached a native opponent loss, including the hold line. The available body and the already developed board supported several closing sequences.

Broad sampling used 243,554 native submissions and branching used 13,455. Independent ordinary references spent the same 257,009 submissions per combined arm. They added 24 histories beyond the matched starts, with 12 final budget cuts, nine games offering a package card, five package establishments and one game with package damage. This marginal comparison is small. It gives a direct check on additional starts under the same native work budget.

The broad stage took 233.5 seconds, including 102.2 for enumeration, 3.94 for observation, 0.30 for discovery and 4.55 for scheduled broad replays. Branching took 17.4 seconds, including 4.80 for enumeration and 0.39 for observation. Diagnostics submitted no extra probes. Independently restarted ordinary references took 203.4 seconds. Shared branch verification took 28.3 seconds and 56,134 submissions, compared with 240,386 separate replay submissions, a 76.6% reduction. These stage timers exclude catalog setup and serialization.

The evaluator distinguished differences in how the two packages supplied and converted resources under Bolt. A package-level shift in average independent production persisted across the batches, and the native witnesses show ordinary and conditional commander-dependent and independent paths. Terminal histories frequently closed without establishing Krenko, using cards common to both lists as well as package cards. Late establishment, many horizon cutoffs, overlapping ways to close and a modest number of discordant terminal pairs limited construction discrimination. For a decision that turns on a small change in terminal incidence, this budget and policy leave too much uncertainty. For a decision about where production comes from or how it reaches a payoff under this pressure, the combination of matched sampling and targeted native replay provides actionable mechanical evidence.

## Reproduction and verification

The application base was `c4229053bcc8706906f3affc26e37082986837ec`, the merge of PR #147. Gameplay and prospective discovery ran on application `d038921f53bb73691ca89e5a1d9fc40921931f90` and clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The installed application JAR SHA-256 was `664d3f440f68461a3b22807b0048678f9c62bcd5e078e8dacaeb16fa2debf1c0`. The receipt contains the engine implementation digest, evaluator policy and stage timings.

Use JDK 25, Node 24 and an unused output directory. Timing values depend on the host.

```powershell
.\dev.ps1 installDist --offline
$studyDir = "generated/krenko-construction"
$receiptTool = "docs/evidence/model-c/krenko-construction.cjs"
$cli = ".\build\install\mtg-assistant\bin\mtg-assistant.bat"
node $receiptTool prepare $studyDir
foreach ($queryName in @("haste", "alternatives")) {
    & $cli research compose --request "$studyDir/$queryName.request.json" --output "$studyDir/$queryName.result.json"
    if ($LASTEXITCODE -ne 0) { throw "Discovery failed for $queryName" }
}
node $receiptTool validate $studyDir
if ($LASTEXITCODE -ne 0) { throw "Candidate validation failed" }
foreach ($batch in @(791000, 792000, 793000)) {
    & $cli research commander-evaluate --request "$studyDir/$batch.request.json" --output "$studyDir/$batch.result.json"
    if ($LASTEXITCODE -ne 0) { throw "Evaluation failed for batch $batch" }
}
node $receiptTool summarize $studyDir "$studyDir/receipt.json"
```

The focused application run passed 30 tests at the production revision above. Its build recorded a dirty marker from the in-progress report files. The experimental CLI build used the clean revision. The CLI verified all 427 conditional endpoints and 12 full ordinary replays. The comparative receipt regenerated byte for byte with SHA-256 `b7dc8bb0ef6e88147d88d0c6a5a271fa33cb875d2c2fe6b1942ac94499c8aafa`. The shared statistics changes also regenerated PR #147’s retained receipt byte for byte from its native results. The full application suite was outside this run.

```powershell
.\dev.ps1 test --offline --console=plain --tests "*CommanderEvaluationTest" --tests "*EvaluationAttributionTest" --tests "*NativeGameplayTest" --tests "*CommanderSacrificeConversionTest"
```

[Comparative receipt](evidence/model-c/krenko-construction-receipt.json)
