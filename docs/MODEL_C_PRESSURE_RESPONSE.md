# Model C initial pressure-response comparison

This study combines full-sized deck construction, bounded exploration of legal focal choices, and a repeatable external intervention. It exercises the three dimensions in the [adopted Model C direction](OBJECTIVE_MODEL.md). The [predeclared plan](evidence/model-c/pressure-response-hypotheses.md) fixes the substitutions, pressure, branch selection and seed budget. The [measurement receipt](evidence/model-c/pressure-response-measurements.json) retains all game summaries, native excerpts and replay digests.

## Comparison

The original deck is PR #114's [99-card Krenko library](evidence/model-c/commander-populations.json). The protection deck swaps Goblin Piker for Goblin Caves and Goblin Fireslinger for Champion's Helm in their original slots. The land count and commander match. The substitutions give up two Goblin bodies and a repeatable damage activation. Caves requires an attached basic Mountain to raise Goblin toughness. The Helm costs mana to cast and equip, and provides conditional hexproof on a legendary creature. Model A supplies the native definitions and effective Commander eligibility. The existing Model B toughness and hexproof queries evaluate the two candidates before gameplay, with results kept as structural evidence.

The external seat has 97 Mountains, Shock and Lightning Bolt, and uses Niv-Mizzet, Parun for the Commander shell. The opening adjustment puts one real Mountain on the battlefield and parks the spells in exile. It leaves the focal deck at its ordinary native start. Starting on numbered player turn 10, after the first accepted transaction that leaves focal Krenko on the battlefield, the trial artificially transfers the designated parked spell into the external hand. The passive arm transfers neither card. The other arms grant one Shock or one Bolt to compare two and three damage at the same red mana cost. This is a severity comparison. The release gate depends on Krenko's arrival.

The spell remains until cast, moved by the native engine or the run ends. The original exile visit identifies the resource, so a later exile does not replenish it. There are no releases when the condition is never met or the game is over. The external seat waits for an affordable native offer listing Krenko. It passes or uses empty combat declarations in other windows. The shell draws and answers native pending prompts but plays no land or other spell. Legal targets, payment, priority, protection, responses and resolution stay with Argentum. A protected target can prevent the cast, and focal play can remove or change the target before resolution. The external schedule has one target and leaves redirection outside this comparison.

Opening adjustments and release are experimental state transitions. Replays rebuild them deterministically after the same native boundary. They remain separate from native event and submission counts. Each seed supplies identical starts across doses and draws from corresponding card slots across deck configurations. The focal seat samples with the existing unframed offer policy.

## Coverage and limits

The research opt-in adds native fixed-cost Cycling and plain unordered multi-card picks to existing completions. The picker uses native candidates and bounds, samples a legal size and then samples distinct cards of that size. For large supported spaces it samples without enumerating subsets. Its distribution weights sizes equally, so it gives different weights to subsets of different sizes. It refuses constrained, ordered or exceptionally large pools. The usual sampler keeps its historical behavior outside the opt-in. Across the 72 main histories, expanded mode accepted 12 Cycling submissions and 25 multi-card responses. These counts include repeated submissions across matched cells. For seed `231002` both completion modes shared 764 recorded steps. The historical mode stopped on Forgotten Cave Cycling at turn 38 and the expanded mode reached the turn horizon.

The 40-player-turn horizon allows up to 20 turns per seat. Native opponent losses and their turns measure realized closure under this shell. Token production and damage are separate observations, and a configured capability can remain unrealized after a valuable development sequence. Since the shell neither attacks nor blocks, winning lines face deliberately limited resistance. Unsupported or rejected actions truncate the history and are reported apart from native losses.

## Observed pressure response

The four-start pilot encountered both hits in the protection configuration and no pressure opportunities in the original. The fixed main study used twelve starts per cell, split across two independent seed batches. Both batches started the same six configurations and doses. The second batch supplied all the main commander casts and delivered pressure, so observed response frequencies are sensitive to the seeds.

| Configuration | Dose | Krenko casts | Hits / killed by the hit | Producing histories / tokens | Native opponent losses | Horizon / curtailed |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Original | Unopposed | 3 | 0 / 0 | 3 / 31 | 5 | 4 / 3 |
| Original | Shock | 3 | 3 / 0 | 3 / 31 | 5 | 4 / 3 |
| Original | Bolt | 3 | 3 / 3 | 1 / 1 | 4 | 5 / 3 |
| Protection | Unopposed | 3 | 0 / 0 | 3 / 30 | 5 | 4 / 3 |
| Protection | Shock | 3 | 3 / 0 | 3 / 90 | 5 | 4 / 3 |
| Protection | Bolt | 3 | 3 / 3 | 1 / 1 | 4 | 6 / 2 |

Each cell had at least one affordable commander offer in ten of twelve starts. Only three starts per cell converted that availability into a cast. In unopposed games the original configuration played 105 lands and spent 211 mana across all starts. Protection played 104 lands and spent 201 mana. These totals include games that stopped early and describe resource use under the tested policy.

In each pressure cell, the three released spells were cast and hit a three-toughness Krenko. All casts cost the external seat one red mana. Zero main games deployed either substituted card before the hit. Champion's Helm entered on turn 36 in one Bolt history after Krenko had already died, and Goblin Caves did not enter in the main matrix. The increase from 30 to 90 tokens in protection under Shock is dominated by one 77-token replayable path without the new cards on the battlefield. It stopped on a library reorder, so the larger production total neither isolated a protection effect nor converted into another native loss.

Model B reported `UNKNOWN` paths for the Helm's toughness and hexproof, and the scoped queries returned no path for Caves. Both cards passed effective deck eligibility. The missing and unresolved paths remain limits of discovery evidence for this candidate choice.

In protection seed `232005`, an activation and its resolution occurred in response to Bolt. One token was produced. Krenko then died and returned to the command zone without another cast. This shows a contribution preserved before disruption and a recovery option made available. In a prepared control with a real Mountain and a native Goblin Caves cast, the same three-damage Bolt left a five-toughness Krenko on the battlefield. Without Caves it went to the graveyard. The control establishes the conditional protection under this setup.

Both configurations closed five times unopposed and four times under Bolt. Under Bolt the winning histories showed zero Krenko tokens. In original seed `232000`, Shock left Krenko alive at turn 35 and it produced 18 tokens before the opponent lost on turn 39. Bolt killed it in the corresponding history, which still caused an opponent loss on turn 39 without its production. Other damage pathways and attacks can close a game when the focal capability is gone. Conversely, the presence of a developed board or token output alone does not establish closure. Main terminal losses were `LIFE_ZERO` on numbered turns 22–40. An early horizon would omit these outcomes.

### One matched decision under the same Bolt rule

Protection seed `232001/242001` presented a native commander cast after 316 submissions. The reconstructed checkpoint had the same history and native RNG in both branches. With common suffix seed `249001`, the observed option spent four mana on Krenko. Bolt killed it on turn 16. The branch still caused a native opponent life-zero loss on turn 24. The alternate option spent three mana on Raid Bombardment, cast Krenko much later and sacrificed it before the shell cast Bolt. It reached the horizon with the Bolt unspent and the opponent at five life. The initial expenditure and resulting eligibility of the pressure are directly attributable to the choice. The later sequences depend on sampled follow-up decisions. The original sampled trajectory with the four-mana cast reached the horizon, which demonstrates why a win found by a separate suffix is a reachable outcome under additional search.

## Cost and remaining blockers

| Configuration | Unopposed native / focal submissions | Shock native / focal | Bolt native / focal |
| --- | ---: | ---: | ---: |
| Original | 9,363 / 5,271 | 9,376 / 5,277 | 9,773 / 5,528 |
| Protection | 9,240 / 5,191 | 9,317 / 5,232 | 9,885 / 5,585 |

The main starts took 46.55 s in aggregate and used 56,954 native submissions including four rejections, with 32,084 on the focal seat. Enumeration took 21.84 s and processing 23.88 s. The experimental boundary took 0.023 s. The pilot took 20.31 s for 24 starts. The previous 32-turn study reported 4,719 submissions for 16 passive starts and 6,720 for 16 full-deck starts. It used different seeds, pressure and completion support. This study measures the cost of greater progression and leaves the full-deck timing comparison to the earlier experiment.

The branch reconstructed 316 submissions once and avoided repeating that prefix for the second suffix. The two suffixes used 270 and 717 submissions. Reconstruction took 0.226 s, the alternative search took 0.003 s with one native validation, and the suffixes took 1.018 s combined. Ten replay witnesses took 4.33 s and serialized to 8.51 MB in memory. The committed receipt keeps their digests and excerpts in about 75 KB. These replay and diagnostic costs sit outside the main timing. Peak resident memory was outside the measurement scope.

Thirteen main histories stopped on `ReorderLibraryDecision` and four on rejected auto-payment. Each is counted at its actual boundary, with shared seeds causing repeated stops across cells. Seed `232004` reproduced the same rejection after 689 submissions. The native offer marked a one-red Goblin Motivator cast affordable with no auto-tap preview. The offered Skirk Prospector mana ability required sacrificing a Goblin. Both the original and isolated retry returned “Not enough mana to auto-pay”. This identifies an engine offer and completion gap to verify. The picker leaves constrained and ordered decisions unsupported.

## Next increment

- **Model A.** Preserve an exact native payment rejection and validate the card and cost path in a focused scenario before changing the solver or treating the offer as invalid. Continue verifying the native protection mechanics used to anchor comparisons.
- **Model B.** Investigate the unresolved attachment and conditional toughness pathways exposed by the scoped discovery queries. Use confirmed structural paths and explicit gaps when choosing a second controlled configuration, with native controls for the gaps that matter.
- **Model C.** Prioritize bounded library reordering alongside targeted payment verification. Then test how earlier access to protection or a later disruption window changes the realized exposure. Retain the same unopposed reference and the later closing window. The two layouts were indistinguishable on the recorded opponent-loss counts, and another large batch of the same setup would address exposure less directly than a focused comparison that changes when protection can be deployed.

## Reproduction

Application main `edb8a41277a3f81a59935ec4876ab5985b3f8979`, measured source `27af2f0926b3d29185fdde0f373ea4a3696541ba`, clean Argentum app-stable `67524460605edf4fc8113f1588b886f911480449`. The run uses Temurin 25.0.4.1+1-LTS on Windows 11 amd64 with an Intel Core i5-9500, four enabled JVM processors and the existing 2 GiB test heap cap. Pilot base `230000` has four offsets. Main bases `231000` and `232000` each have six offsets. The policy seed is the engine seed plus 10,000. Each trajectory has a 1,800-submission guard and a ten-second wall guard. The branch uses selection seed `249002` and suffix seed `249001`.

```powershell
.\dev.ps1 test --offline --tests '*PressureResponseTest' --tests '*FocalPressureTest' --tests '*NativeGameplayTest' --tests '*CommanderGameplayTest'
[xml]$result = Get-Content -Raw 'build/test-results/test/TEST-dev.mtg.assistant.scenarios.PressureResponseTest.xml'
$result.SelectSingleNode('/testsuite/system-out').InnerText -split '\r?\n' |
    Where-Object { $_ -match '^MODEL_C_RESPONSE_(RUN|REPLAY|BRANCH|DISCOVERY|CONTROL|PAYMENT|COVERAGE) ' }
pnpm -C web build
```

The four-suite run passed 23 tests on `c6a96c4af23de19ebf2cd06b51cebce5eeea4a8c`. The two pressure-response tests also passed on the measured source above, and the Primer production build passed. The study changes an opt-in research execution path, and verification covers that path and the related historical suites.
