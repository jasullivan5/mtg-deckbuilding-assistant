# Integrated Commander deck comparison

This two-seat study compares two independently initialized legal 100-card Krenko, Mob Boss configurations. It combines scoped objective discovery, unframed native sampling, controlled pressure, paid activations, contextual attribution and native closing evidence. The [pre-experiment plan](evidence/model-c/commander-comparison-hypotheses.md) specifies the mechanical expectations and pilot.

## Workloads and external conditions

The reference is the ordered [Commander population](evidence/model-c/commander-populations.json). The alternative changes four existing nonland slots while retaining the same commander and land count.

| Reference | Alternative | Construction trade-off |
| --- | --- | --- |
| Goblin Piker | Goblin Caves | Give up a Goblin body for a toughness increase that needs a basic Mountain attachment. |
| Goblin Fireslinger | Champion's Helm | Give up a Goblin and repeatable direct damage for paid equip, +2/+2 and hexproof on a legendary wearer. |
| Goblin Balloon Brigade | Swiftfoot Boots | Give up a Goblin with a paid evasion option for paid equip, hexproof and haste. |
| Goblin Tunneler | Arcane Signet | Give up a Goblin with a combat evasion activation for repeatable colored mana. |

Both lists pass the existing effective Commander format, full color identity and singleton checks. Scoped Model B queries match the Caves and Helm toughness paths, Helm and Boots hexproof, Boots haste, and the dynamically counted Krenko token path. The red-mana query marks Arcane Signet's Commander-dependent production `UNKNOWN`. The study therefore keeps native mana observations as realized evidence without upgrading that discovery verdict. Prior native [attachment controls](ATTACHMENT_CONTEXT.md) establish the conditions behind the relevant Caves and Helm findings.

Both conditions start the same native two-player game at 40 life, without mulligans. As in the earlier [pressure response study](MODEL_C_PRESSURE_RESPONSE.md), the experimental shell moves one Mountain to the battlefield and parks a physical Lightning Bolt in exile at initialization. At or after player turn 10, the pressure arm releases that Bolt into the shell's hand on the first accepted native submission leaving Krenko on the focal battlefield. The unopposed arm keeps it parked. The released spell persists until spent or moved by native rules. The shell casts it at the first affordable native offer listing Krenko, and otherwise passes or declares empty combat. Legal targeting, response windows, payment, damage, protection and commander transitions use the native engine. The shell does not redirect or replace spent interaction.

The histories match through the release boundary within each deck and seed. Across configurations the same engine seed aligns the ordered opening slots, while different library contents and choices can lead to different later histories. Assigned pressure, release, cast, damage and death are separate observations. An unspent Bolt can reflect protection, target absence, or the stopping boundary.

## Affordability and executability

The opt-in runner records the native refusal of a sampled automatic spell payment and can continue after the specific atomic execution failure `Not enough mana to auto-pay`. It defers that offer for the unchanged priority state and resamples from the remaining offers. After any accepted submission it can consider that offer again. It counts each refusal against the normal action limit and retains it in native replay. Pending decisions, explicit intervention submissions, external scripted actions, and other native refusals keep their ordinary stop behavior. Historical policies keep their original behavior by default.

In the [Scion replay](MODEL_C_SACRIFICE_SLOT_PRESSURE.md), the explicit mana ability still consumes the same physical Scion and makes the Goblin Bombardment cast payable. The deferral changes the sampler's choices only after a refusal. It does not fund the spell or commit to any follow-up. The same opt-in can continue after the corresponding Skirk Prospector boundary if it encounters that refusal. Deferring an entire offer can omit a different legal completion of that offer at the same state. The runner does not claim that a refused completion establishes the impossibility of the card or payment route.

In the alternative pressure history at seed `312005/322005`, Skirk Prospector entered at attempt 212. Native auto-payment refused Sol Ring and Goblin Bushwhacker at 213 and 214. Neither consumed resources. The next sampled submission passed priority and the history continued to a native life-zero opponent loss at attempt 675. This demonstrates continued coverage after a refusal. The later win came from the rest of the sampled gameplay.

## Evaluation evidence

Native events distinguish land drops, mana spent and sacrifice activations that produced mana. Signet mana counts require a native event naming the source. The commander lifecycle distinguishes its first affordable cast offer, first activation offer, paid casts, committed activations, death and recasts. Reused contribution-chain analysis binds a Krenko activation by its native ID, requires an isolated token creation transaction, then links distinct Impact Tremors trigger IDs to their native damage and follows the produced token IDs into combat. Ambiguous creation or outstanding triggers stay visible. Participation in the native loss transaction establishes a contribution to closing. It cannot establish that the contribution was necessary.

Native losses, horizon stops, unresolved prompts and terminal rejections have separate fields. The pass-versus-cast fork represents a pair of reachable suffixes from one checkpoint. Later decisions and differences in random-number consumption limit causal claims beyond the observed native effects.

### Pilot

The four-start pilot per cell used 11,108 native attempts in 14.36 seconds of trajectory time on the final implementation. It produced nine native opponent losses, four cast-and-hit pressure instances and eight payment deferrals across matched histories. One history stopped on a library reorder. These exposures supported retaining the 40-turn bound. At seed `311000` both pressure histories had the shared Goblin King on the battlefield. Bolt hit a four-toughness Krenko on turn 23. It survived and its next three isolated activations produced 6, 12 and 24 Goblins. The opponent lost in both configurations. None of the four substituted slots was seen in those two histories. This is an observed resilience path from existing support in the common deck.

### Main comparison

Each cell has 16 starts in two independent batches. Counts of tokens and attributed damage sum over those starts.

| Configuration | Shell | Starts offered / cast / activated Krenko | Bolt released / hit / killed | Linked tokens / Tremors damage / token combat damage | Native opponent losses | Horizon / curtailed |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Reference | Passive | 14 / 6 / 6 | 0 / 0 / 0 | 200 / 29 / 63 | 9 | 6 / 0 |
| Reference | Bolt | 14 / 6 / 1 | 6 / 6 / 6 | 21 / 0 / 5 | 8 | 7 / 0 |
| Alternative | Passive | 15 / 6 / 6 | 0 / 0 / 0 | 267 / 30 / 102 | 9 | 5 / 2 |
| Alternative | Bolt | 15 / 6 / 0 | 6 / 6 / 6 | 0 / 0 / 0 | 6 | 8 / 2 |

- **Availability and expenditure.** The reference played 143 lands and spent 267 mana unopposed, then 145 lands and 272 mana with Bolt. The alternative played 146 and spent 270, then 151 and 277. These totals include early stops. The alternative saw a substituted card in 12 starts per condition and cast one or more in three starts per condition. Arcane Signet generated six mana unopposed and four with pressure from the recorded native mana-added events. The sample does not isolate an earlier funded Krenko cast attributable to Signet. Standalone sacrifice activations supplied nine mana per condition in the reference and ten in the alternative. Native mana from a sacrificed Goblin consumes a possible production input or attacker.
- **Deployment and resilience.** All twelve main Bolt hits landed on three-toughness commanders. The alternative cast one Boots in each condition, in a matched start that closed without Krenko and never released Bolt. One Caves was cast in the pressured group. No recorded hit expressed its toughness bonus, and no shell wait window showed hexproof. Helm was seen but never cast in the main comparison. The data show a deployment bottleneck in the tested schedule. Native controls establish how the protection can work when deployed.
- **Recovery and closing.** Five of six killed reference commanders and four of six killed alternative commanders returned to the command zone. Reference seed `312003/322003` paid the extra two mana to recast and went on to produce batches of seven and fourteen Goblins. Token combat participated in the loss transaction. The reference also recorded a focal life-zero loss in each condition from the same seed. Four alternative histories stopped at library ordering, repeating two starts across conditions. The unsupported stops and horizon outcomes remain separate from native losses.
- **Configuration interpretation.** Both batches had more reference closures under pressure by one. The unopposed counts matched between decks within each batch. Unopposed production favored the reference in the first batch (158 versus 106) and the alternative in the second (42 versus 161), with nearly equal linked Tremors damage across both batches. Replays and the compact attribution explain how losing the commander reduced production while other cards could still close. The data establish no realized protection advantage for this package in the tested environment. The comparison groups four changes together, and the pressure and censoring counts leave the individual substitutions and relative deck effectiveness unresolved.

### Same-position pressure fork

Reference seed `312000/322000` reached a legal Bolt offer after 574 native attempts. The two forks shared the native state, RNG and prefix and used the same suffix policy seed. Casting immediately spent one red mana at attempt 575, then dealt three damage and killed Krenko at 577. Passing advanced the phase and delayed the same cast by two submissions. Krenko died to the same damage on the same player turn. Both forks produced a native life-zero opponent loss on turn 31 without a Krenko recast. The immediate-cast fork closed with Goblin Guide, Goblin Arsonist and a token. The pass fork included a twelve-damage Goblin Rabblemaster hit. The immediate intervention changed timing and expenditure, while the later differences in attack composition also depended on the sampled suffix.

## Readiness

The current tools can validate complete lists, explain candidate capabilities, compare resource use under repeatable conditions, and retain attributable examples of lost production, recovery and alternate closing routes. Here that supports a concrete construction question about paying for early commander protection versus preserving Goblin bodies and independent routes to close. The current study leaves the protection package's practical benefit unresolved because it rarely deployed and never affected the main Bolt hits.

Before integrating an evaluation workflow into the application, test one protection or recovery slot at a time with a second pressure window timed to distinguish setup from recovery. Retain a common independent-start reference and check whether the same conclusions survive a modest resisting opponent. Resolve or clearly expose the remaining library-choice and executable-payment boundaries, and carry unsupported and curtailed coverage through any comparison. Model B should retain commander-dependent mana as an explicit knowledge gap until it can bind the query to the configured commander. A practical workflow should take a validated ordered deck list and return repeatable observations with denominators and replays before presenting comparative conclusions to users.

The main matrix used 52,013 attempts including ten deferrals, across 49.96 seconds of trajectory time. Enumeration and native processing took 22.45 and 26.15 seconds respectively, and the artificial boundary took 0.018 seconds. The fork reused 574 attempts and added 120 and 128 suffix attempts. The per-history timings exclude catalog initialization, verification replays and evidence serialization. The run used Windows on an Intel Core i5-9500 with Temurin 25.0.4.1, four enabled JVM processors and a 2 GiB test heap cap.

## Reproduction

Application main was `8c99252c3f073cce2ffc9bf48b2e6a847b7ea4f3`, measured application source `6e379a638d30e4a5305f6eb22eef48db77ea446e`, and clean sibling Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The runner uses unframed EXTENDED with the established expanded completions. Each history is bounded by 40 numbered player turns after initialization, 1,800 attempted submissions and a 15-second safety guard. The pilot uses seeds `311000–311003`. The main batches use `312000–312007` and `313000–313007`. Each policy seed is the engine seed plus 10,000. Both branches use suffix policy seed `319001`.

```powershell
$xml = 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.CommanderDeckComparisonTest.xml'
$env:MODEL_C_COMMANDER_COMPARISON = 'pilot'
.\dev.ps1 test --offline --rerun --tests '*CommanderDeckComparisonTest' --tests '*ExplorationDecisionCoverageTest'
Copy-Item $xml 'generated/commander-comparison-pilot.xml'
$env:MODEL_C_COMMANDER_COMPARISON = 'main'
.\dev.ps1 test --offline --rerun --tests '*CommanderDeckComparisonTest' --tests '*NativeGameplayTest' --tests '*CommanderGameplayTest' --tests '*SuccessiveBranchingTest' --tests '*SacrificeSlotPressureTest'
node docs/evidence/model-c/summarize-commander-comparison.cjs generated/commander-comparison.json generated/commander-comparison-pilot.xml $xml
```

The XML contains per-history wall, enumeration, execution and boundary timings. Selected full authoritative native replays are regenerated in `generated/model-c-commander-comparison/`. The [tracked receipt](evidence/model-c/commander-comparison-measurements.json) keeps the 80 compact histories, ten ordinary replay digests, two replayed forks and scoped discovery results. The repeated pilot regenerated the combined receipt byte for byte.

All 27 tests in the main command and all three tests in the pilot and decision-coverage command passed. The focused suites exercise the Commander eligibility gate, default native sampling and replay, opt-in Scion recovery and fork isolation, and the prepared Prospector and library-order controls. Full application, catalog and browser verification were outside this isolated research change. The application discovery and eligibility policies were not changed.
