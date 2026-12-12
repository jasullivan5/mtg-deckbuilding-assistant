# Model C controlled card substitutions and evidence transfer

This study holds Impact Tremors and the opponent fixed while replacing three producer slots with Dragon Fodder, Krenko's Command, or Hordeling Outburst. It asks whether prior mechanical and gameplay evidence can identify useful contexts in configurations that have not previously been played. The [hypotheses committed before gameplay](evidence/model-c/transfer-hypotheses.md) specify the expected trigger counts, mana constraint, allocation rule, and coverage comparison. [Prior native evidence](MODEL_C_DECISION_EXPLORATION.md)

## Selection and methods

| Producer | Native input and output | Why include it |
| --- | --- | --- |
| Dragon Fodder | `{1}{R}`, sorcery, two 1/1 red Goblin tokens | Previously observed producer reference |
| Krenko's Command | `{1}{R}`, sorcery, two 1/1 red Goblin tokens | New name, same input and output under these populations |
| Hordeling Outburst | `{1}{R}{R}`, sorcery, three 1/1 red Goblin tokens | Additional red mana and one more creature entering |

The existing Model B creature-token query under Krenko, Mob Boss returned all three as `MATCH`. The Model A records identify fixed quantities 2, 2, and 3, a Goblin creature template entering under the caster's control, and the native spell-effect binding. The same discovery export supplies the separate Impact Tremors event-to-damage relationship and opponent recipient. Native gameplay tests whether the context supplies the input, the trigger resolves, and damage occurs. The Commander scopes the discovery query. Gameplay is the same two-player 20-life, seven-card, no-mulligan research environment as before, with no Commander deck validation. [Prior populations](MODEL_C_EXTENDED_GAMEPLAY.md) · [Discovery and gameplay receipts](evidence/model-c/transfer-measurements.json)

Fresh runs spend their wall budget on independent games up to 20 turns and 960 submissions. Informed runs start the same `EXTENDED` policy in groups of eight games and allocate up to two long continuations after eight turns. One place prefers a face-up Impact Tremors under seat 1's control. The remaining place is open to any eligible checkpoint. When none match, both places are unrestricted. Allocation sees public battlefield state at the boundary and uses its own RNG. Gameplay uses the same offers, completions and streams from start to finish. Fresh and informed runs independently initialize each requested deck. Within each configuration the two approaches align by seed. No game state or resulting frequency is transferred across card substitutions.

The opt-in evidence extract retains selected native transactions across a path without retaining full states. A completed witness requires an isolated producer resolution whose entries are all the expected Goblins, a separate set of entry-trigger IDs for each matched consumer, and a one-damage event for each identity on native resolution. The engine reports a cause and consumer identity but does not bind a particular one of several simultaneous tokens to a particular trigger ID. The analysis uses the isolated event batch and multiplicity, without assigning an individual token to a specific trigger. It separately reports absent, incomplete and ambiguous links. Combat damage from a produced token is linked by its entity ID and reported separately. These projections are for retrospective research, never action scoring.

## Native control

For each producer the focused test casts both spells in either order from a common prepared state. Both orders produced the expected number of tokens. With Tremors first, Dragon Fodder and Krenko's Command each produced trigger IDs `e28/e29` and dealt two damage. Hordeling Outburst produced `e29/e30/e31` and dealt three. When the producer resolved first, subsequent Tremors entry produced zero damage from those tokens. The test also observes through the same native action enumerator that the two cheaper spells are affordable with two untapped Mountains, while Hordeling Outburst is unavailable. The control establishes the relationship and two material prerequisites in these states. It does not establish how often a player can assemble either ordering.

## Experimental budget

In the 12-start pilot, fresh Command games took 5.08 seconds and informed games took 1.79 seconds. They found six and two parents with a complete witness. Informed Outburst games took 1.67 seconds and found none. The informed pilots each ran three long continuations. To give the higher-cost producer more opportunity, the matrix used eight seconds per population, approach, and batch. The 24-start aligned audits for the two new producers were measured separately and retained native replays. The timed cells retained compact event evidence without full trace replay.

## Matched-time results

| Producer | Fresh / informed starts | Fresh / informed 20-turn endpoints | Fresh / informed parents with a complete chain | Fresh / informed linked damage |
| --- | ---: | ---: | ---: | ---: |
| Dragon Fodder | 52 / 136 | 49 / 31 | 17 / 12 | 50 / 38 |
| Krenko's Command | 59 / 143 | 54 / 31 | 21 / 13 | 64 / 42 |
| Hordeling Outburst | 59 / 144 | 55 / 29 | 19 / 15 | 75 / 59 |
| All, about 48 seconds per approach | 170 / 423 | 158 / 91 | 57 / 40 | 189 / 139 |

**The visible cue did not improve witness yield.** Fresh found 1.19 independent games with a complete witness per second, compared with 0.83 for informed allocation. It found more witness parents in all six matched cells. The informed policy still started 253 more games and began 102 long continuations, 44 with the cue. It observed 50 complete and one interrupted chain, versus 68 complete chains in fresh play. Fresh also observed producer-token combat damage in 51 distinct games compared with 38 informed games. Informed runs reached three terminal results and fresh reached one. Both had five unsupported combat prompts, six deadline stops, and zero rejected submissions. Life at the 20-turn horizon and a small number of terminal outcomes do not support population rankings.

**The mana difference carried into ordinary play.** Fresh Outburst resolved in 29 of 59 starts versus 46 of 59 for Command. The mean observed resolution turns in batches A/B were `16.07 / 14.06` for Outburst, `12.78 / 13.44` for Command, and `12.32 / 13.21` for Fodder. The pooled Outburst count includes fewer games with a resolution but more linked damage than either cheaper producer, consistent with multiple triggers from one spell. Mean opposing life in fresh Command versus Outburst changed from `14.15 / 14.56` in A to `14.29 / 13.50` in B. Those values condition on reaching the imposed horizon and combine all damage sources.

**A complete witness is narrower than a consequential outcome.** Informed Outburst seeds `82055/92055` produced three tokens while Impact Tremors `e12` and `e28` were present on turn 19. Six trigger IDs were emitted. Five resolved for one each, leaving the opponent at zero and the last trigger unresolved. This is attributable terminal damage and an interrupted chain by the audit definition. The failed ordering control produces zero triggers. In sampled games, 81 fresh and 80 informed producer resolutions had no observed matching trigger. The receipt tracks absence of native linkage separately from proof that the card was unavailable or that the consumer was absent in a specific state. [Native witnesses](evidence/model-c/transfer-measurements.json)

**Computational cost.** Fresh and informed executed 86,372 and 109,124 accepted native submissions in their respective 48-second budgets. They took about 19.1 and 19.2 seconds in enumeration and 28.3 and 27.9 seconds in native processing. The higher informed throughput accompanies more short play. It does not imply faster mechanics or more attributable evidence. The matrix ran in one Windows 11 JVM using Temurin `25.0.4.1+1-LTS`, an Intel i5-9500, four visible JVM processors, and a 1 GiB heap cap. Peak sampled heap was about 652 MiB for fresh and 651 MiB for informed. Raw timed receipts used roughly 0.32–0.49 MB per fresh cell and 0.29–0.39 MB per informed cell. Loading the shared catalog took about 21 seconds outside the budgets. [Per-cell receipts](evidence/model-c/transfer-measurements.json)

## What informed allocation missed

The aligned audits independently ran all 24 starts to the longer boundary for each new configuration. All 12 selected continuations matched their fresh counterparts. For the 36 unselected checkpoints, the compact event extracts matched the corresponding fresh prefixes. Extending those prefixes in fresh play exposed complete chains in 17 of the 36 histories. Of those 17, 14 lacked a visible Tremors at the checkpoint and three already had one. Seventeen unselected histories later dealt player combat damage with produced tokens. These two groups can overlap.

For example, at audit seeds `84000/94000`, neither new configuration showed Tremors at the eight-turn checkpoint. Both fresh traces went on to produce linked damage on turn 11. Command and Outburst each followed its expected token and trigger count. One unselected Outburst history at `84005/94005` later produced two full chains and reached a terminal game with opposing life at −3. The informed run also reached the separate terminal game at `82055/92055`, from an opening the corresponding timed fresh cell did not reach. The reference audits expose coverage costs in the examined seed range. They do not estimate outcomes beyond it, or isolate the effect of the public preference from the effect of allocating depth to a subset of starts. Fourteen detailed traces in the audits replayed and their event extracts matched native events. Raw audited receipts used 0.98–2.37 MB, with 0.24–0.76 seconds per audit measured in native replay. [Aligned audit receipts](evidence/model-c/transfer-measurements.json)

## What can be reused

The Model A and B results located both new producers and specified their input characteristics before gameplay. The same event-identity test established the interaction across both substitutions, with no producer-specific gameplay policy or separate mechanic implementation. For the two rules-equivalent producers, all 57 aligned seed pairs across pilot and fresh batches had identical compact projections after accounting for the producer name. The comparison checks stop, turn, life, battlefield sizes, submission and native event counts, casts, and linked chains. It provides a contextual control inside these test populations. The independently initialized physical identities and full states remain specific to each configuration.

Forecasting when the prerequisites appear was harder. A point-in-time observation of the consumer missed later setups and some histories that already had the consumer. To test cumulative research next, retain the relationship and its native evidence as a reusable assay, and evaluate new producers with distinct enabling conditions such as repeatable activation or delayed creation. Preserve a fresh sample for coverage. If testing another allocation cue, compare against random continuation with the same depth allocation so the cue's effect can be measured separately. Keep interrupted chains, alternative token uses, and outcomes outside the known interaction visible. This study measured evidence yield and reuse of the assay. It did not separately time analyst effort or validate predictive transfer of deck value.

## Reproduction

Application main `6c25eac0e7c5a61c47d00be0193b29b9e9d25980`, preregistration `c5e760f`, measured gameplay source `873c34c169dc6680092cc8a10eede674619f4651`, and Argentum app-stable `67524460605edf4fc8113f1588b886f911480449`. The initial Model A and B snapshot was obtained using the installed PR #106 build `b8c6ef4e0362d996a10404a9d6d5b7f30fd01d13`. The Kotlin diff through the measured build touches only research, so the same query can be reproduced using the current build.

From the application root with JDK 25 in `JAVA_HOME` and a fresh output directory:

```powershell
.\dev.ps1 installDist --offline ':assistant:test' --tests '*NativeGameplayTest'
New-Item -ItemType Directory -Force generated/model-c-transfer
.\build\install\mtg-assistant\bin\mtg-assistant.bat discover --commander 'Krenko, Mob Boss' --objective create-creature-tokens --json --output generated/model-c-transfer/producer-discovery.json
.\docs\evidence\model-c\measure-transfer.ps1 -Phase pilot
.\docs\evidence\model-c\measure-transfer.ps1 -Phase matrix -Seconds 8 -AuditSamples 24
node docs/evidence/model-c/inspect-transfer.cjs
```

Seed bases for engine / gameplay policy / allocator were `81000/91000/101000` for pilot, `82000/92000/102000` for A, `83000/93000/103000` for B, and `84000/94000/104000` for the aligned audits. Each independent game adds its sample index to the engine and policy seed. Fresh requests have no allocation seed. Same-seed comparisons between different populations initialize independently and compare observed projections. Wall deadlines make the count of timed starts machine-dependent.

All 13 focused native gameplay tests passed. The new tests verify native payment availability, exact trigger IDs, observed damage in both orderings, unchanged control roots, and the unrestricted allocation slot. The production catalog, discovery behavior, and rules engine are outside the change. The full application and catalog-wide gates were outside this isolated research check. [Compact measurements and native evidence](evidence/model-c/transfer-measurements.json)
