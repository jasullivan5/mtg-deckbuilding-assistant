# Model C focal-deck exploration under controlled pressure

The [adopted direction](OBJECTIVE_MODEL.md) puts the evaluated deck's decisions at the center of Model C. Deck configuration, legal gameplay trajectory and external conditions are separate dimensions. Full multiplayer remains a possible validation reference. This study asks whether a simpler external seat can yield useful local comparisons while leaving focal sequencing to the existing policy. [Pre-experiment expectations](evidence/model-c/focal-pressure-hypotheses.md)

## Environment and comparison

The focal seat uses PR #114's full-sized [Krenko Goblins population](evidence/model-c/commander-populations.json). The engine shuffles its 99-card library, draws a seven-card hand, gives each seat 40 life and puts its commander in the command zone. Mulligans are skipped as in the previous study. The focal seat uses the unchanged unframed `EXTENDED` sampler. Each condition permits at most 32 player turns, 1,600 submissions and ten seconds.

The second seat in the three shell conditions has 49 Mountains, 48 Islands, Lightning Bolt, Counterspell and Niv-Mizzet, Parun as commander. The fixture checks these lists through the existing Commander research eligibility gate. Immediately after initialization, the study moves two Mountains and two Islands into the shell battlefield and puts the two spells in its hand, using the physical cards from that initialization. These moves are artificial setup. They create no land plays, payment or entry events. The resulting opening snapshot is part of replay. The focal deck's hand and library develop through ordinary native transactions.

| Condition | External role |
| --- | --- |
| Passive | Pass at every native priority window. |
| Bolt | Cast the single Bolt at the first affordable native offer that lists battlefield Krenko as a valid target. Pass in other windows. |
| Counter | Cast the single Counterspell at the first affordable native offer that lists the Krenko spell as a valid stack target. Pass in other windows. |
| Full opposing deck | Ordinary two-seat native Commander, with the unchanged Judith sacrifice deck sampled under the same policy as Krenko. |

Native offers supply timing, targets, payment and empty combat declarations. The external rule makes those declarations when combat requires an action instead of offering priority. Native pending decisions, including cleanup and command-zone choices, use the existing completion path. The shell supplies no active threats or resource development from played cards. A native discard can remove a held interaction. All three shell conditions share the same initialized state. The two full decks serve as a seed-matched diagnostic with their own initialization and ordinary resources. The earlier four-seat study provides separate context.

We verify agreed native prefixes across the three shell conditions. At the first divergent choice, the pressure arm must submit its cast and the passive arm must pass. The experiment keeps the same initialization, stack, physical identities and engine RNG across a branch, and records a separate suffix seed. Later actions can legitimately diverge. The fork reconstructs a natural decision and submits an alternate action through the same native processor.

## What the matched histories showed

At engine/policy seeds `212005/222005`, Krenko `e2` cost four mana from the command zone at submission 353 in all three shell conditions. This is the clearest comparison of the two pressure timings.

| Condition | Native sequence after the cast | Subsequent observation |
| --- | --- | --- |
| Passive | Krenko entered at submission 355. | Ability `e212` later resolved on turn 19 and created four Goblins. |
| Bolt | Krenko entered at 355. Bolt `e147` cost one at 357 and dealt three at 359. Krenko moved from battlefield to graveyard and then returned to command. | No activation from that visit. |
| Counter | Counterspell `e105` cost two at 355. It countered the Krenko stack object at 357, which moved to graveyard and then returned to command. | The initial expenditure remained spent and Krenko never entered. |

The pressure arms recovered access to Krenko through the native zone choice in this history. None of the main cases paid for a recast. The existing Commander tax control still demonstrates the native four-to-six mana boundary. These cases show the difference between preventing a battlefield visit, removing a permanent after entry, and preserving later access in the command zone.

In the passive sample, three producing histories yielded 59, 35 and four Goblins. Two finished against the passive shell. The Bolt rule removed Krenko in all four main histories that cast it, and none of those histories activated it. Counterspell was exercised only once despite four Krenko casts. In the other three histories it had already moved from the shell's hand to its graveyard. The Counter arm's 94 Goblins came from two trajectories without a counter; both matched their passive counterparts. An assigned pressure arm and a realized intervention are different experimental units.

### One alternative expenditure under the same pressure

The first passive history that cast the commander in the main seed order was `211000/221000`. The study reconstructs its 323-submission prefix, retains the same Bolt condition, and compares the observed four-mana Krenko cast with the first supported alternative affordable cast from the bounded candidate scan. That alternative was two-mana Krenko's Command. Both choices were accepted by Argentum.

Casting Krenko exposed it to Bolt before an activation. The sorcery resolved and created Goblins `e211` and `e212`. The external rule never used Bolt in that suffix. The first suffix later stopped at an auto-pay rejection. The second reached the horizon without casting Krenko. The payment and the two immediate resolution paths are attributable to the intervention. The later stopping points and life totals depend on additional sampled choices. In the ordinary passive trajectory at the same seed, Krenko entered and was later sacrificed. That is a separate possible use of the body. The comparison leaves open the choices' relative value against an opponent that could redirect removal or block.

## Cost, progression and coverage

The four-start pilot took 3.02–3.47 s per condition and exercised both forms of pressure. The two main batches each ran eight starts per condition. Stops below distinguish the 32-turn horizon from a native terminal outcome. The remaining stops were unsupported offers, unsupported decisions, or one rejected submission per condition. The pilot, witness replays and checkpoint experiment are outside the main timings.

| Condition | Horizon / terminal | Native submissions / focal submissions | Mean stop turn | Commander casts / producing histories | Wall time |
| --- | ---: | ---: | ---: | ---: | ---: |
| Passive | 1 / 2 | 4,719 / 2,636 | 14.4 | 4 / 3 | 5.06 s |
| Bolt | 3 / 0 | 4,960 / 2,782 | 15.2 | 4 / 0 | 5.07 s |
| Counter | 1 / 2 | 4,718 / 2,636 | 14.4 | 4 / 2 | 4.98 s |
| Full opposing deck | 2 / 0 | 6,720 / 3,360 | 16.8 | 3 / 2 | 8.40 s |

The shell put about 56% of native submissions on the focal seat versus 50% for the full-deck duel. The passive condition delivered about 521 focal submissions per second versus 400 in the full-deck diagnostic, while progressing fewer player turns and executing fewer focal submissions per start. The passive runs used 2.63 s for native enumeration and 2.30 s for execution, versus 4.03 and 4.20 s for full-deck runs. Both still enumerate priority, and the passive condition spent 1,982 submissions on external passes. Lower elapsed cost came with different progression and opponents. Main-run peak heap pool sums were 768–792 MiB in a test JVM capped at 2 GiB with four available processors. The older four-seat study realized one producing history in 16 corrected long pods, where each Krenko seat had at most eight turns. A 32-player-turn duel allows up to 16 per seat, so the pod count supplies context for reach and coverage.

Reconstructing the shared prefix for the branch took 0.244 s. Native alternative checking took one extra submission. The two forks avoided one extra 323-submission prefix, and their suffixes cost 27 and 368 submissions over 0.536 s combined. Six full replays totaled 4.09 MB and took 2.23 s outside the timings. The retained receipt is about 75 KB.

Selection boundaries dominated the shell runs. In each condition, five starts stopped on Forgotten Cave cycling and seven on unsupported decisions. Two of the latter were **external** cleanup prompts to discard two from nine. Other prompts included focal two-card discards, a Goblin Recruiter library selection and choosing mana sources. The full-deck diagnostic also exposed mode choices and combat damage assignment. Two external effects resolving correctly in this study leave broader protection, replacement, political and competing-threat behavior unevaluated. Early external mana, no blockers and a single fixed target make the effect of this pressure legible and limit its representativeness. The extra passive production histories and terminal outcomes do not measure overall deck effectiveness.

## What to develop next

- **Model A.** Use these contextual traces to identify the highest-value native coverage and fidelity questions. Verify the corresponding card mechanics and offer metadata with version-bound controls before adding findings to reusable knowledge.
- **Model B.** Use existing mechanical relationships to propose a small focal configuration comparison, such as a repeatable creature producer with alternative two-mana token sources or protection. Retain the established contextual conditions and vary the configuration independently.
- **Model C.** First address the frequent selection and Cycling boundaries with bounded native completions. Then vary when affordable disruption is available and whether it can legally redirect. Compare some of the same decision contexts against ordinary full-deck play to test how much the shell distorts them. This is groundwork for empirical sequencing research while the minimally framed policy remains the reference.

## Reproduction

Application main `fcbc47f19b08a51f673dbb77b48593521b7f3a3a`, focal study source `58837c526f292b1424cedef7c08289ce43584853`, clean Argentum app-stable `67524460605edf4fc8113f1588b886f911480449`. Measured with Temurin 25.0.4.1+1-LTS, Windows 11 amd64 and Intel Core i5-9500. The test runs a separate four-start pilot at `210000`, then eight starts each at `211000` and `212000`. These are engine seed bases, with policy bases 10,000 higher. It rotates condition order by seed offset. The fork uses suffix seed `239001` and alternative-completion seed `239002`.

```powershell
.\dev.ps1 test --offline --tests '*FocalPressureTest' --tests '*CommanderGameplayTest' --tests '*NativeGameplayTest' --tests '*NativeInterventionTest' --tests '*ProspectiveInterventionTest'
[xml]$results = Get-Content -Raw 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.FocalPressureTest.xml'
$results.SelectSingleNode('/testsuite/system-out').InnerText -split '\r?\n' |
    Where-Object { $_ -match '^MODEL_C_FOCAL_(RUN|WITNESS|BRANCH) ' }
pnpm -C web build
```

The [receipt](evidence/model-c/focal-pressure-measurements.json) records the exact seeds and work estimates per history, separate replay timings, branches and native event excerpts. The complete witness replays are verified by the harness against the initialized shell and native actions. The checked-in receipt keeps hashes and excerpts.

All 24 focused native tests passed, and the Primer passed the TypeScript and Vite build. Full application and catalog gates were outside this isolated research verification.
