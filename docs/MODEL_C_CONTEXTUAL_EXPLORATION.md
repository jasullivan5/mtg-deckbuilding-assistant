# Model C efficient contextual exploration

## Design and budget

The study asks whether replaying the first affordable cast offer for a package card yields more evidence about that package than spending the same native submissions on fresh starts. It keeps the original ordered Rishkar libraries, the seeded minimally framed gameplay policy, and the parked and turn-six Rishkar-targeting Bolt shells. Native action completion is enabled throughout. The pilot uses merged application `e801c1e2b5f3eec082852e4f76a9ef7314242910`. The matched experiment adds the coverage option at `e45d2bfde81ba42e53e4838d218d4d817c1bde0f` and runs both arms inside the same installed evaluator, JAR SHA-256 `9ad2478a54602f18c2d3ff7735f0f19b42fbfeafeff52b22c600d38835349cd6`. Every run uses merged Argentum `c9d40dbc163fb1ea486805b0c542027c98c2f7e4`, which includes activated-ability spending receipts.

The parked-Bolt pilot used four starts per package from engine seeds 840000–840003. Both decks exposed a package card to a plain affordable cast offer in two starts. Two direct cards and one amplification card established. The other amplification card first became available to cast on turn 28 after entering the hand on turn one. The existing mixed coverage policy allocated its two roots per cell to a counter-target prompt and a general permanent cast. It found three package-cast contexts per cell but selected none through that family. Root identification took 67 ms across both cells. The pilot used 5,196 ordinary and 384 branch submissions. Its results stay outside the main comparison.

The main experiment reserves up to four roots per cell and 432 branch submissions for first affordable package casts. That cap gives each alternative several priority windows. It starts eight histories per cell from engine seeds 840004–840011 and proposal seeds 850004–850011, with limits of 30 player turns, 1,000 submissions per start and 60 seconds per cell. Branches open by casting the package card, passing, or casting one available comparator. Native execution and the existing suffix sampler handle subsequent choices.

The minimal reference replays the same initial starts and uses the remaining budget for extra ordinary play. The native-submission budget includes scouting and diagnostics. The timing comparison includes checkpoint identification in broad time and reports replay work separately. The primary coverage unit is a distinct seed and package-card pair with a native battlefield establishment in a cell. That measure can count a conditional establishment once without treating multiple suffixes, or repeated cells, as independent frequencies.

## Coverage and computation

| Package and shell | Ordinary starts with card in hand / affordable plain offer / cast / established | Establishment pairs, focused arm | Establishment pairs, equal-work ordinary | Native submissions per arm |
| --- | ---: | ---: | ---: | ---: |
| Direct, parked Bolt | 4 / 3 / 3 / 3 | 3 | 3 | 5,919 |
| Direct, commander Bolt | 4 / 3 / 2 / 2 | 3 | 2 | 5,989 |
| Amplification, parked Bolt | 4 / 4 / 2 / 2 | 4 | 4 | 5,718 |
| Amplification, commander Bolt | 4 / 4 / 1 / 1 | 4 | 3 | 5,787 |

Half the ordinary starts in each cell exposed a package card in hand. For amplification, every exposed start reached an affordable offer. Selection reduced that to two casts out of four without pressure and one out of four with Bolt. Every selected package cast established. The direct package lost one start before the affordable-offer landmark in each shell. That landmark combines affordability, native timing and the supported cast shape. It does not isolate the cause of the missing offer.

The cast-first lane established its package card at all 14 roots. The focused arm recorded 14 distinct establishments across its ordinary histories and 36 continuations, versus 12 in the equal-work reference. This is 0.60 versus 0.51 per 1,000 native submissions. The net gain was one establishment in each Bolt cell at the same seed, 840005. In the parked amplification cell the two arms tied and found different contexts. The focused arm exposed missed Scales casts at seeds 840008 and 840011. The equal-work reference established both Scales and Evolution in a fresh partial start at seed 840012.

Each arm used 23,413 native submissions. The focused arm used 21,821 broad and 1,592 branch submissions. Identifying package roots cost 31 ms within 16.14 s of broad gameplay. Branching added 1.36 s, for 17.51 s excluding replays, versus 12.50 s for the ordinary reference. This is 0.80 versus 0.96 establishments per measured second. The comparison ran sequentially with reference play following broad and branch play in each cell, so initialization and warm-up can affect that timing. The independent reference reproduced all 32 broad endpoints. Shared branch verification added 5,756 submissions and 1.73 s. Charging those submissions alone brings the focused rate to 0.48 per 1,000, below the reference's 0.51. The full run took 68.49 s including common setup and reporting. [Matched receipt](evidence/model-c/contextual-exploration-receipt.json)

## What the decisions realized

| Ordinary cell, eight starts each | Mana spent receipts | Counters added / banked | Bound grant mana produced | Opponent combat damage / from counter-bearing creatures |
| --- | ---: | ---: | ---: | ---: |
| Direct, parked Bolt | 240 | 39 / 36 | 21 | 118 / 69 |
| Direct, commander Bolt | 244 | 39 / 36 | 2 | 152 / 93 |
| Amplification, parked Bolt | 205 | 36 / 32 | 12 | 94 / 65 |
| Amplification, commander Bolt | 208 | 37 / 33 | 0 | 118 / 75 |

At direct seed 840005, casting Duskshell Crawler, casting Quirion Beastcaller and passing spent 2, 2 and 0 in the matched window (428, 464]. Crawler added one counter and dealt no opponent combat damage in that window. The other openings added zero and dealt three damage. At the amplification offer on the same seed, Branching Evolution, Beastcaller and passing spent 3, 2 and 0 in (428, 452]. No lane placed a counter. The Evolution and pass lanes dealt three damage from the board that was already present. These are within-root contrasts. The later actions can differ, and the two constructions have different window lengths. None of these lanes produced observed Rishkar-granted mana in the window.

All eight amplification cast-first windows recorded zero placements despite establishing the enchantment. In ordinary play, Hardened Scales established at submission 101 on turn 6 at seed 840007. A Bond Beetle placement at 489 on turn 24 requested one counter for Llanowar Elves and put on two. The native attribution bound one increment to Scales. This was the same matched seed in both shells, and Bolt did not release there. That gap between installation and use is the main barrier left by the focused method. The fixed-target prompt count covers a narrower family than all native placements. Unbound placement amounts remain unresolved.

Bolt killed Rishkar in three direct starts and two amplification starts. At 840005 both constructions lost their commander and recorded zero grant mana under Bolt, versus ten direct and seven amplification in the parked shell. The remaining deck still placed five counters in each Bolt run. These are paired histories under controlled pressure with different downstream actions. The mana column covers separately submitted, attributable production and cannot establish later expenditure or every automatic use. Combat damage from a counter-bearing creature includes its printed power. The increased damage in the Bolt cells gives no estimate of a general removal benefit.

The direct package supplied an immediate realized placement in its selected windows. The amplification package established more often when forced, but it needs another compatible placement before that investment can produce a measured return. This panel supports checking for independently available placements and timing windows when considering amplifier slots. It leaves package-level effectiveness and combat conversion unresolved. The next experiment should branch at an already funded placement with a live modifier, then follow the recipient through its next legal attack or mana-use window. More first-cast continuations at the same horizon would mostly measure establishment again.

All 32 fresh starts reached the turn limit. The branch and ordinary reference paths reached their configured endpoints with zero native rejections or unsupported stops.

## Focused verification

All 29 focused application tests passed on the merged engine. The Bill controls each recorded five mana for automatic payment, explicit source selection and floating-pool payment. The four-mana rejection had no receipt. The prepared Rishkar doubling used one separately produced green and recorded five mana spent. The receipt generator checked first-offer and replay lineage, matched budgets and modifier reconciliation, and regenerated the retained receipt byte for byte. The experiment required no engine changes.

## Reproduction

Use JDK 25, Node 24 and the normal clean sibling engine workflow at the stated engine revision. For an isolated exact-revision checkout, use `ARGENTUM_ENGINE_DIR` and `ARGENTUM_CANDIDATE_REVISION`. Use a fresh output directory.

```powershell
.\dev.ps1 installDist
$run = 'generated/contextual-exploration'
New-Item -ItemType Directory -Force $run | Out-Null
$tool = 'docs/evidence/model-c/contextual-exploration.cjs'
foreach ($arm in 'pilot', 'study') {
    node $tool $arm > "$run/$arm.request.json"
    & .\build\install\mtg-assistant\bin\mtg-assistant.bat research commander-evaluate --request "$run/$arm.request.json" --output "$run/$arm.result.json"
    if ($LASTEXITCODE -ne 0) { throw "Evaluation failed for $arm" }
}
node $tool summarize "$run/pilot.result.json" "$run/study.result.json" > "$run/receipt.json"
.\dev.ps1 test --tests '*CommanderResourceInvestmentTest' --tests '*CounterPlacementScenarioTest' --tests '*NativeActionCompletionTest' --tests '*CommanderEvaluationTest'
```
