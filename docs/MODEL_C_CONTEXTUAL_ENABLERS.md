# Model C contextual enablers and configuration interactions

This study asks whether an existing enabler can improve realization of a known producer and whether the same swap improves broader outcomes. The [predictions committed before gameplay](evidence/model-c/enabler-hypotheses.md) separate native mechanical implications from directional claims derived from earlier games. [Mechanically diverse producers](MODEL_C_DIVERSE_PRODUCERS.md)

| Cell | Three producer slots | Three enchantment slots |
| --- | --- | --- |
| Neither | Hill Giant | Raid Bombardment |
| Enabler | Hill Giant | Fervor |
| Producer | Krenko, Mob Boss | Raid Bombardment |
| Both | Krenko, Mob Boss | Fervor |

All cells use the earlier 28-slot red population and fixed opponent. The enchantment slots replace two Spark Elementals and one Goblin Arsonist in every cell. Three Impact Tremors and the remaining lands and Goblins stay fixed. Hill Giant matches Krenko's mana value and printed 3/3 body, and differs in colored cost, subtype, legendary status and activation. Raid Bombardment and Fervor both cost `{2}{R}`. Fervor gives controlled creatures haste. Raid Bombardment can deal one damage per qualifying attack by a controlled creature of power two or less. Replacing Raid spends the same mana and gives up a live damage route. The four cells compare these exact substitutions, including the replacements' own mechanics. [Population source](evidence/model-c/interaction-populations.json)

The existing Torbran-scoped ongoing-haste objective returns Fervor as `CONFIRMED`, with a matching native `GRANT_KEYWORD` static path. The earlier token objective supplies Krenko's battlefield-count effect and timing path. The discovery products identify the two operations separately. The ability's tap cost, the haste grant's recipient, and the [prior observed gap between Krenko arrivals and activation offers](MODEL_C_DIVERSE_PRODUCERS.md) motivated the test. Torbran is a discovery filter. The gameplay starts are the existing simplified two-player, seven-card, 20-life workloads. [Mechanical and native receipts](evidence/model-c/enabler-measurements.json)

## Evidence and control

Each configuration initializes its own state. Seed indices align across cells within each batch. Every game uses the same fresh `EXTENDED` gameplay policy and an upper boundary of 20 turns or 960 submissions. The new opt-in observer annotates the already-computed native affordable activation offers with physical source, turn, visible Fervor identity and native projected haste. Repeated offer windows with the same turn, source and observed context are consolidated. The earlier lifecycle and stack-ID linkage identifies actual activation, token creation, Tremors damage and token attacks. Observation consumes no gameplay draws. Wider results include independent attack-payoff damage, same-turn attacks without Krenko, native terminal winners and horizon life. Terminal and horizon measures have separate denominators.

The focused native control starts both arms with the same player, four-mana producer in hand, Goblin Piker, Impact Tremors, and seven untapped Mountains. Each arm casts and resolves one of the equal-cost enchantments, then casts and resolves Krenko on the same turn. Under Fervor the native projection shows haste and offers the tap activation. Under Raid Bombardment it shows neither. The Fervor arm executes the offered activation and observes two additional damage beyond Krenko's own entry. The sibling arms keep the prepared root intact. This establishes the permission and immediate payoff in that state. The starting mana is deliberately sufficient to separate the haste mechanism from the cost of assembling it in ordinary games.

## Experimental budget

The four 16-start pilot cells took 4.80–5.96 seconds each after warmup. The combined pilot had four Krenko arrivals, two co-presences, and one same-turn activation. The pilot showed that the combination was reachable and that the joint condition would be sparse. The primary matrix therefore used 48 starts per configuration in each of two independent batches, for 384 starts. Each cell had a 75-second safety cap. A small number of native trace replays per cell verify the extracts and retain examples of other interactions. The pilot is reported separately from the prediction check.

## Prediction results

| Krenko measure, A / B | Krenko and Raid Bombardment | Krenko and Fervor |
| --- | ---: | ---: |
| Krenko entered | 10 / 12 | 9 / 12 |
| Games with any affordable activation | 7 / 9 | 8 / 10 |
| Games with a same-turn activation offer | 0 / 0 | 1 / 5 |
| Games with a same-turn activation | 0 / 0 | 1 / 3 |
| Games with linked production | 7 / 9 | 8 / 9 |
| Tokens produced | 21 / 45 | 22 / 52 |

- **M1 transferred and E1 held.** The native control isolates haste permission. In the fresh matrix Fervor and Krenko ever coexisted in two games in A and six in B. The combined cell observed same-turn offers in one of nine Krenko-arrival histories in A and five of 12 in B. This falls below the preregistered half-of-arrivals boundary in both. In the pilot, physical Krenko `e13` entered on turn 18, received a native offer while Fervor `e19` was present, tapped by the next submission, and created token `e61`. That outcome involved no matched Tremors trigger. [Native offer and resolution witness](evidence/model-c/enabler-measurements.json)
- **E2 held for availability and failed for the predicted production count.** Any activation offer rose from 7 of 10 to 8 of 9 arrivals in A, and from 9 of 12 to 10 of 12 in B. The paired subset where Krenko arrived in both configurations showed one Fervor-only offer per batch and zero Raid-only offers. Among pairs with an offer in both cells, four in B reached it earlier with Fervor and none reached it earlier with Raid. Krenko produced in one additional game in A and the same number in B. The paired subset is descriptive because the enchantment substitution can change which games reach arrival. Aggregate output rose from 66 to 74 tokens. Output per game can increase even if the number of games producing changes little.
- **M2 appeared outside the target interaction.** In a no-Krenko replay (`93007/103007`), Fervor `e18` entered before Mogg Fanatic `e8`, which then attacked on its entry turn. In the Raid reference at the same seed, solo Goblin Piker `e16` triggered Raid `e18` and the linked stack item `e59` dealt one damage. Five Hill Giant histories included an entry-turn attack in the Fervor-only cell, versus zero in the reference. In two combined histories Krenko itself attacked on the entry turn after a native tap offer had appeared. These choices illustrate a competing use of the enabled body. Three combined histories saw a Krenko-produced token attack on its creation turn. [Selected native witnesses](evidence/model-c/enabler-measurements.json)

## Broader gameplay

| Configuration, 96 starts each | Seat 1 / seat 2 wins | 20-turn horizons | Mean opposing life at horizon, A / B | Raid damage / Tremors damage |
| --- | ---: | ---: | ---: | ---: |
| Neither | 0 / 1 | 95 | 16.81 / 17.21 | 7 / 77 |
| Enabler | 0 / 1 | 95 | 16.85 / 17.13 | 0 / 73 |
| Producer | 1 / 2 | 92 | 16.91 / 17.30 | 15 / 121 |
| Both | 1 / 2 | 92 | 16.93 / 17.00 | 0 / 129 |

The combined cell's Krenko-linked Tremors damage increased from 47 to 59 across the two batches. The swap also removed a 15-damage attack payoff in the producer cell. Total counts from these two named enchantment sources were 136 for Producer and 129 for Both, with combat and other sources outside this sum. Both Krenko cells reached the same seat win counts. The horizon averages moved in opposite directions across batches when comparing Both and Producer. Eight terminal games and six of them opposing wins leave a broader benefit unresolved. Of 384 starts, 374 reached the 20-turn horizon and two stopped on unsupported combat prompts. No submission was rejected. The producer and combined cells each had a Tremors chain interrupted by a terminal outcome. [Stop reasons, damage records and replays](evidence/model-c/enabler-measurements.json)

The comparison enchantment also benefited from Krenko. In a retrospective replay of `94003/104003`, Krenko's Goblin `e62` attacked alone on turn 20. Raid Bombardment `e16` enqueued ability `e69`, which dealt one damage to the opponent. At the same seed in the independently initialized Fervor cell, an affordable haste-enabled tap offer appeared for newly entered Krenko `e27` on turn 16. That body attacked instead. These are distinct contributions in two configurations. The sampled histories do not isolate an unconditional effect of swapping either enchantment. The two witness reruns were selected for observed Raid damage and a solo token attack, and both reproduced their original compact observations. [Alternate payoff and tap-offer witnesses](evidence/model-c/enabler-measurements.json)

The main matrix took 119.55 seconds and accepted 190,698 submissions. Enumeration accounted for 47.39 seconds and native processing 64.28 seconds. It replayed 32 detailed traces in 6.10 seconds, with extracts matching the native event streams. Raw receipts were 1.65–2.68 MB per cell and peak sampled heap was about 527 MiB. The run used Temurin `25.0.4.1+1-LTS`, Windows 11, an Intel i5-9500, four visible JVM processors and a 1 GiB heap cap. Shared catalog load took about 22 seconds. Observer cost is included in wall time without a separate overhead comparison.

## Cumulative reuse

The native haste fact identifies a legal timing change. The earlier gameplay added the evidence that every history with an activation offer made at least one activation and that several Krenko arrivals never reached such an offer. That narrowed this experiment to the acquisition of an offer, with a separate prediction for whether a local timing gain would increase the number of games that produce. Reusing the lifecycle, stack-ID and consumer links meant changing only the opt-in offer context and adding a focused control for the static effect. The existing Model A and B queries, action sampling, and PR #108 evidence analyzer required no changes. The evidence shows concrete reuse of existing checks. Analyst time and a counterfactual selection process without prior evidence were outside the measurement.

Use the same four-cell design for a different complementary relationship, such as a sacrifice outlet and a death-triggered payoff. Keep availability, commitment, and resolution separate. Specify one competing use or replacement payoff in advance, as Raid Bombardment exposed here. This would test whether the research method transfers to a new family while leaving Impact Tremors as a historical control.

## Reproduction

Application main `792bb2a502bcdae3d4d85044cec3a11bd6369cae`, preregistration `d8a8ebd`, and Argentum app-stable `67524460605edf4fc8113f1588b886f911480449`. The discovery export used installed application `a654b9da8814aab41f8a44621037ef290e5b1478`. The measured runner was packaged at `1a2c47ffd537b0cb4cf0542030c8a9a44b5b4698` and contains the research changes at `7d243f79dcd8db690678018bc1a3df09b04631a5`. Discovery code is unchanged across these revisions.

From the application root with JDK 25 in `JAVA_HOME` and an unused output directory:

```powershell
.\dev.ps1 installDist --offline ':assistant:test' --tests '*NativeGameplayTest'
New-Item -ItemType Directory -Force generated/model-c-enablers
Copy-Item docs/evidence/model-c/fervor-objective.json generated/model-c-enablers/haste-request.json
.\build\install\mtg-assistant\bin\mtg-assistant.bat research compose --request generated/model-c-enablers/haste-request.json --output generated/model-c-enablers/fervor-discovery.json --card Fervor
.\docs\evidence\model-c\measure-enablers.ps1 -Phase pilot
.\docs\evidence\model-c\measure-enablers.ps1 -Phase matrix -Samples 48
.\docs\evidence\model-c\measure-enablers.ps1 -Phase witness
node docs/evidence/model-c/inspect-enablers.cjs
```

The engine and gameplay seed bases are `92000/102000` for the pilot, `93000/103000` for A and `94000/104000` for B. Each start adds its sample index to both seeds. Batch B reverses the order of the cells in the shared JVM. The witness replays use `94003/104003` and `94007/104007`. All 15 focused gameplay tests passed on the final run. The first run's control used raw zone placement, which did not establish the projected static effect. Casting and resolving each enchantment through Argentum corrected the fixture. The prior producer-study analyzer regenerated its receipt byte-for-byte. The full application and catalog-wide gates were outside this isolated research change. [Run receipts and selected witnesses](evidence/model-c/enabler-measurements.json)
