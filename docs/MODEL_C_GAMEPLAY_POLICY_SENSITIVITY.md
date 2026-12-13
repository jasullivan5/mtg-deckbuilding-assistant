# Model C gameplay policy sensitivity

This study tests whether frequencies reported under `EXTENDED` survive limited changes to gameplay sampling. The [preregistered hypotheses](evidence/model-c/policy-hypotheses.md) separate local expected effects from context-dependent configuration predictions. The death populations are Payoff-only and Both from the [sacrifice study](MODEL_C_CROSS_MECHANICAL_TRANSFER.md). The red populations are Hordeling Outburst and Krenko, Mob Boss from the [diverse producer study](MODEL_C_DIVERSE_PRODUCERS.md). Each uses its original opponent. The two families preserve their corresponding supports, beneficiaries, casting colors and replacement cards.

| Policy | Treatment of an eligible sampled action |
| --- | --- |
| Reference | Existing `EXTENDED` native offer and completion sampling |
| Payment-aware target | With probability 3/4, reroll a sole permanent target that is also the source of the native `SacrificeSelf` payment. Sample uniformly among other supported targets. |
| Priority retry | With probability 1/2, retry a sampled pass using one uniformly chosen affordable land, spell or nonmana activation offer. Keep the pass if the alternate has no supported completion. |

The opt-in policies apply equally to both seats. Native validation and execution still decide legality. They use the acting player's offer and announced payment or target information. The priority retry never substitutes a mana activation. Combat assignments and pending decisions use the existing sampler. The heuristics preserve the original decision with nonzero probability. They can change later policy RNG consumption even when a gated retry keeps the original. Seed-matched games share initial conditions and define an exact local intervention only when the trace shows an identical prefix or when comparing the two proposals at a single native position.

The established compact token receipts still track source, activation, tokens and downstream effects. The death workload captures entire native transactions selectively for the tracked producer or consumer, and reuses the previous death linker. Selected detailed replays verify those extracts and retain the replaced proposal and executed submission. Other actions are represented by native aggregate counts and stop reasons. This design keeps the measurements out of gameplay selection. Each start retains the original 20-turn and 960-submission ceilings. An affordable offer rejected by the native engine would be reported separately from an unsupported retry that falls back to the original pass.

## Results across sampling policies

| Measure | Reference | Payment-aware target | Priority retry |
| --- | ---: | ---: | ---: |
| Main starts | 192 | 192 | 192 |
| Fanatic fizzles / paid sacrifices in Both, A / B | 11/42 · 7/37 | 3/42 · 2/36 | 7/42 · 12/44 |
| Linked Cutthroat payouts from Fanatic payment in Both, A / B | 9 · 4 | 9 · 5 | 8 · 8 |
| Krenko activated histories, A / B | 8 · 10 | 8 · 8 | 10 · 9 |
| Cast submissions | 2,022 | 2,043 | 2,242 |
| Terminal / full horizon / unsupported | 11 / 173 / 8 | 8 / 179 / 5 | 16 / 150 / 26 |
| Accepted submissions / elapsed seconds | 97,143 / 63.23 | 97,756 / 62.18 | 96,545 / 64.83 |

- **T1 held.** The payment-aware policy reduced Fanatic fizzles in both batches. Across batches the total fell from 18 to five and the self-target subset fell from 17 to four. Linked Cutthroat payouts went from 13 to 14. The narrower behavior of a fizzle with a linked payout appeared twice under reference and once under targeting guidance. This changes the observed frequency while leaving the unusual behavior reachable.
- **P1 split.** Priority retry replaced 1,262 of 2,428 eligible sampled passes. The pass share fell from `73.45% / 73.30%` to `73.03% / 72.70%` in A/B, with 220 more cast submissions across both. Krenko had two additional activated histories in A and one fewer in B. Its token output rose from `51 / 47` to `52 / 90`. More tokens in B arose from fewer producing starts, and its histories with a complete Tremors payoff fell from eight to six. Priority retry supplied more Outburst producing histories (`18 / 19` versus `16 / 15`).
- **C1 held.** Mean first production among producing games remained later for Krenko than Outburst in both batches under all three policies. Gaps in A/B, in numbered turns, were `3.31 / 1.53` for reference, `1.88 / 0.38` for payment-aware and `2.88 / 1.88` for priority. The timing direction survived the tested policies while the size of the gap depended on them.
- **The Cutthroat configuration contrast changed.** Both minus Payoff-only completed life swings were `−5 / −8` for reference, `−5 / −2` for payment-aware and `0 / +5` for priority. The unchanged sampler in these new seeds did not reproduce PR #110's positive batch-A contrast. The guided reversal in B further limits the use of these counts as a configuration ranking. In Payoff-only, the target rule had no eligible proposals. All its compact observations matched reference in both batches.

The main runs had zero native rejections and zero unsupported alternatives on priority retry. Priority's 26 unsupported trajectories all stopped on native combat prompts, compared with eight for reference and five for payment-aware. The extra terminal outcomes occurred alongside less complete horizon coverage. Seat-1 terminal wins were two, two and seven. All three policies showed seven native action classes and 37 event classes. Every cell's coarse projected outcomes were distinct. These measures miss fine-grained sequence differences. Horizon life comparisons and sparse terminal counts leave competent play and overall configuration value unresolved. [Cell summaries and native stopping reasons](evidence/model-c/policy-measurements.json)

## Which choices changed

At the PR #110 witness seeds `96007/106007`, the reference and payment-aware runs shared 392 submissions and their events. On the next action, the reference Fanatic `e2` targeted itself. The alternative targeted permanent `e19`. Both paid the same sacrifice and enqueued the same Cutthroat trigger. The reference damage fizzled. The retargeted ability resolved against the existing Cutthroat and produced another death trigger. That preserves the immediate death payoff and spends a different future resource. A matrix reference history at `99014/109014` still had its linked fizzle under the payment-aware policy. These examples distinguish a change in frequency from removal of the behavior.

After 82 common submissions at `99000/109000` in Both, priority retry replaced the opponent's pass with a Shock aimed at its caster. The native cast paid mana and chose the self target. The pass replacement was observable and accepted, with no improvement in the target choice asserted. The two suffixes later reached different stop types, with intervening decisions between the replacement and those stops. [Exact aligned native intervention receipts](evidence/model-c/policy-measurements.json)

## Cost and recommendation

The fixed-count cells used comparable measured totals on Temurin `25.0.4.1+1-LTS`, Windows 11, Intel i5-9500, four visible JVM processors and a 1 GiB heap cap. Retry selection itself took 28 ms for payment-aware and 32 ms for priority across their respective cells. Replay accounted for 5.65–6.00 seconds per policy, with 98 detailed traces across the matrix. Raw receipts used about 18.8–20.5 MB per policy and sampled peak heap ranged from 613 to 636 MiB. Shared catalog load and warmup were outside the cell totals. Equal starting counts and similar wall costs make the visible yield comparison useful without interpreting timing differences as a speedup. For the same 48 Both starts per policy, the experiment observed 13, 14 and 16 exact paid-death payouts in about 16.81, 15.24 and 16.54 seconds respectively. The absolute counts are small and the priority runs lose more downstream coverage to unsupported prompts.

Retain the reference when carrying configuration evidence forward. Report reliable mechanical relationships separately from policy-sensitive frequencies, and repeat important configuration contrasts under at least two sampling policies. For the next experiment, isolate a small number of exact-priority positions and branch one announced choice under a fixed suffix policy. This would let a comparison identify which outcomes changed because of retargeting or passing and which came from subsequent stochastic sequencing. The current study supports keeping these policies as pressure tests rather than choosing a new general baseline.

## Budget and reproduction

The eight-start pilot used Both and Krenko across all three policies. The Both reference paid 12 Fanatic sacrifices and observed five fizzles. The payment-aware pilot paid 12 and observed zero fizzles in that small seed range. Each pilot cell took roughly three seconds after warmup. This supported 24 starts in each configuration, policy and seed-batch cell, with a 60-second wall guard. The matrix uses the same starting count (576 policy runs across 192 matched openings), with native work and wall throughput reported separately. It rotates the policy order and reverses configuration order in batch B. Selected replay overhead is measured inside cell wall time.

Application main `39c8c1dbdd02e8749fe0e4fa0a61b721a2558093`, preregistration `5f42d8e`, gameplay implementation and pilot package `3e51af89e7a82b3bb6db9b52594715035cf77bd1`, measured build `8450563a80aef9e12c119df1361a21991431eedb`, Argentum app-stable `67524460605edf4fc8113f1588b886f911480449`. Engine / gameplay seed bases are `98000/108000` for pilot, `99000/109000` for A, and `100000/110000` for B. A sample adds its zero-based index to both bases. The reference and historical witness checks use `96002/106002` and `96007/106007` from PR #110 and are kept outside the new batch totals.

```powershell
.\dev.ps1 installDist --offline ':assistant:test' --tests '*NativeGameplayTest'
.\docs\evidence\model-c\measure-policy.ps1 -Phase pilot
.\docs\evidence\model-c\measure-policy.ps1 -Phase matrix -Samples 24
node docs/evidence/model-c/inspect-policy.cjs
```

Run from the application root with JDK 25 in `JAVA_HOME` and an unused output directory. All 17 focused tests passed. The first focused test attempted to select a unique self-sacrifice offer. Its position also contained Evolving Wilds. Restricting the fixture to a targeted sacrifice corrected the check without changing the runtime. The historical reference rerun matched the recorded final state digest and replayed its native steps. Running the earlier death analyzer on its archived inputs regenerated the previous receipt byte-for-byte. The matrix's 98 traces and all three historical checks passed native replay and extract comparison. The full application and catalog-wide gates were outside this isolated research change. [Compact receipts and trace excerpts](evidence/model-c/policy-measurements.json)
