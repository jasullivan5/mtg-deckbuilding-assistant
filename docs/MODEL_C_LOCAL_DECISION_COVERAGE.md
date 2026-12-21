# Local decision coverage for competing resource uses

## Design

Use the Carrier Thrall population and native sampler from PR #130. Reconstruct the naturally sampled roots at seeds 362020 and 362021, including the original Scion self-target. Scan the first 24 fresh starts at engine seeds 382000–382023, using policy seed = engine seed + 10,000. Take the first empty-stack focal main-phase window where the Scion and Bombardment are available and an isolated probe can cast a spell using that Scion's native spent-mana source ID. Stop at the first qualifying start. Screening does not change the original trajectory. A prepared fallback, if needed, stays outside natural incidence and sampling comparisons.

At each root submit the Scion's mana ability, every supported single-target Bombardment completion paying with that physical object, and pass. In the pre-payment state and after producing mana, probe the union of up to 16 plain hand spell completions. Probe unavailable offers too when Argentum supplies a completion. Compare exact submissions before and after, including rejections. Casts using Scion mana can either open an execution path or substitute for other payable mana. Record the native resolution or the actual boundary. Track whether passing retains the same battlefield object at the next boundary. The retained cast branch tests native auto-payment without introducing a voluntary sacrifice.

Use native priority passes to isolate resolution within eight submissions total. Pending decisions stop that path. No unrestricted search beyond those decisions, no pruning based on outcomes. Compare against ordinary suffix sampling with the same native submission budget, forcing only the mana, historical Bombardment, or pass proposal in rotation. Compare reached targets, first-use resource dispositions, exact spent-mana facts and actual effects. Record enumeration and screening separately and exclude witness replay from both timings. Suffix policy seeds start at 476000 and increment for each trial at each root. Both suffix methods share starting state and engine RNG. Reachability under scripted local intervention and frequencies under the sampler answer different questions.

## Findings at identical checkpoints

| Seed and root | Systematic native submissions | Sampled native submissions | Bombardment targets covered, local / sampled | Casts resolved using this Scion's mana, local / sampled |
| --- | ---: | ---: | ---: | ---: |
| 362020, turn 16, after 381 | 23 | 23 | 7 / 1 | 0 / 0 |
| 362021, turn 17, after 377 | 17 | 17 | 5 / 1 | 0 / 0 |
| 382004, turn 11, after 244 | 24 | 24 | 6 / 1 | 1 / 0 |

Both historical root digests matched PR #130. The local sweep covered all 18 offered single-target Bombardment assignments across the three roots. Fifteen dealt damage. All three Scion-target branches paid the cost, then emitted a native fizzle because the sacrifice removed the only target. At `362021`, the old first-target proposal fizzled. Changing only the target could instead remove Goblin Piker or Raging Goblin, or damage either player. The sampled reference fixes the initial Bombardment target, so wider target coverage follows from the design. The sampled suffix remains useful for seeing what happened after that prescribed proposal.

The first naturally encountered mana-to-spell root was `382004/392004`, start five of the bounded screen. Carrier Thrall's Scion `e60` could pay Goblin Bombardment `e3`, stay available after passing, or sacrifice itself for one colorless mana. With no Scion payment, the same cast of Goblin Bombardment `e28` rejected on native auto-payment and retained the Scion. Paying first added one mana from `e60`. The cast named that entity in its native spent-mana sources, resolved, and put `e28` onto the battlefield. The same-budget sampled mana suffix produced the mana and then passed priority. It did not cast the spell within the local horizon. Ending with a second Bombardment establishes its entry and subsequent availability. The explored sequence ends before any use of that second outlet.

Model A distinguishes the Scion's mana ability from Bombardment's creature payment and damage instruction. The prior Model B query also binds Bombardment's sacrifice to a potential Cutthroat death response, conditional on the native death and live responder. The new causal witness uses native payment, damage or spell payment, plus the resulting event and state. A structural relationship supplies the question. It does not give a branch credit for effects without a matching event. [Previously retained mechanical binding](evidence/model-c/competing-resource-uses-receipt.json)

The historical roots exposed no supported immediate hand casts before or after Scion mana. The first fresh root exposed one concrete cast to test in both states. Native enumeration marked that cast affordable before and after. The rejection and successful isolated payment distinguish affordability from direct executability. These roots answer different contextual questions. Additional coverage helps identify whether a given cost can advance a concrete mechanical effect, and includes the downside of discarding the original resource. It does not establish how often a player would choose the sequence or how useful it would be across a deck's ordinary games.

## Prepared substitution control

Rebuild the natural seed 382004 prefix and move Mountain `e23` directly from the focal library to the battlefield. This artificial provisioning is outside the natural counts. The root already has a red mana floating. From the identical prepared state, the retained branch auto-pays for Bombardment with the red mana and one land tap, and leaves the Scion in play. The other branch sacrifices the Scion, spends its mana on the same cast, and leaves the provisioned Mountain untapped. Both branches put the same physical Bombardment into play. Replaying each native submission from the prepared root produced the same actions, events and final state. This is a resource substitution. The natural branch opened a cast the evaluator could otherwise only advertise as affordable.

## Coverage boundaries

The scope contains one named expenditure family, its native single-target choices, the Scion's fixed mana ability, pass, and plain hand casts. Up to sixteen complete casts are tried in both states. No qualifying cast was omitted by that cap in this run. Compound costs, multi-target spell completion, post-cast voluntary sequences, and arbitrary combat choices are outside the local sweep. Each isolation path stops on a settled stack, pending decision, rejection, terminal, or eight-submission boundary. The baseline sampled nine bounded suffixes, with one per initial arm at each root. It can discover later sampled actions, but repeated passes consume the same native submission budget as explicit interventions.

The comparison establishes immediate trade-offs and one executable payment-to-effect chain. The natural screening stopped at the first qualifying start. Neither the resulting 18 target cases nor the nine correlated sampled suffixes supply deck-level gameplay probabilities. The next useful comparison would hold the extension budget fixed across several naturally feasible expenditures, then vary later response coverage to see where the attribution stops being useful.

## Cost and verification

Across the three roots, each method used 64 attempted native submissions. The systematic method made six offer enumerations and produced 26 local leaves. The sampled method inspected 55 offer windows over nine suffixes. Local work took 88.3 ms and sampled work took 72.9 ms on the verification host. Those short timings exclude screening and replay and do not establish a speed advantage. Natural discovery used 3,134 ordinary submissions and three additional probes in 3.46 s. Replaying all 26 local leaves, nine representative sampled paths, and three unchanged continuations from initialization took 7.05 s. The prepared control adds two independent re-executions from its artificial root. Replay and finding a natural case cost substantially more than the local native submissions. [Compact receipt](evidence/model-c/local-decision-coverage-receipt.json)

The focused Kotlin command passed 21 tests at application `eacd7e6f9bff9e4d7e25e74712c3f6ee80714927`, based on merged PR #130 at `958a10f6687b79f3058f9c3640b56818bba2b381`, with clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. It exercised both new opt-in tests, the existing native initialization control, and native sampler regressions. This increment changes no production code. Full application, browser and catalog-wide verification were outside this scope.

```powershell
$env:MODEL_C_LOCAL_RESOURCE = '1'
.\dev.ps1 test --rerun --offline --console=plain --tests '*LocalResourceCoverageTest' --tests '*CompetingResourceUsesTest' --tests '*NativeGameplayTest'
$x = [xml](Get-Content (Get-ChildItem build/test-results/test -Filter '*LocalResourceCoverageTest.xml').FullName -Raw)
($x.SelectNodes('//system-out') | ForEach-Object InnerText) -split "`n" | Where-Object { $_ -match '^LOCAL_' }
```

The receipt stores the exact actions, independent starting seeds, original and final state digests, per-path native observations and the prepared setup. To reconstruct a sampled suffix, its policy seed is `476000 + its zero-based position` in that root's sampled array.

The [contextual substitution follow-up](MODEL_C_CONTEXTUAL_CARD_SUBSTITUTION.md) measures window incidence across matched deck histories and varies targets and completions in the stochastic reference.
