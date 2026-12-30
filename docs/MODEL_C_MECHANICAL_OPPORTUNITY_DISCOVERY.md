# Model C — Mechanically informed opportunity discovery

Can the Commander evaluator identify decisions worth comparing using the information available before choosing? This study tests a bounded screen on naturally reached Rishkar and Judith positions and follows native continuations from those positions.

At the same number of gameplay submissions, the screen found realized interactions in both decks that the ordinary reference did not visit. Its continuations exposed mana without a payoff and showed how the choice of a sacrifice payment could preserve a source of later damage. The measured end-to-end time was higher for guided exploration, so the study establishes transfer and a gain per submission only.

## Method

The ordinary sampler supplies every discovery prefix. The screen reads focal decisions, visible battlefield objects, and Argentum’s current offers. It never checks future draws or uses subsequent results to select checkpoints. Model B relationships identify known counter modifiers and sacrifice responses. Native projections and legal offers supply the remaining prerequisites. The screen keeps the first qualifying checkpoint for each family in each seed.

| Signal | Native alternatives | What the screen does not establish |
| --- | --- | --- |
| Counter recipient changes capabilities | Select a creature by role, such as one that would gain a counter-dependent mana ability or one already marked. Allow zero targets when native and useful as the contrast. | The projected grant could be subject to summoning sickness or go unused. A recognized modifier can be present without contributing to a given resolution. |
| Counter-dependent mana can be used before combat | Activate a currently offered mana ability or pass priority. | Passing can enable a later activation. Producing mana does not establish that it was spent or improved the result. |
| A legal sacrifice payment has a recognized response | Pay with the matched permanent, try another payer of the same outlet when offered, or pass. | The response may fail to resolve or its outcome may fail to offset the permanent spent. Only one legal completion per payer is sampled, with opponent-player targeting preferred when offered. |

Argentum validates every submitted action and executes the continuations. The screen compares a bounded set of representatives of visible roles, and ordinary play continues after each selected opening. The ordinary reference repeats the same paired prefixes with the same seeds and spends its remaining submissions on additional ordinary play. Matched sibling windows end at the last common submission across the observed continuations. They share a prefix and initial suffix seed. Later choices and turn boundaries can diverge, so window totals describe conditional continuations. Event and resolution links support more specific attribution where available.

## Rishkar under unopposed play

- **A new grant can produce mana without putting it to work.** At turn 21 of seed 840005, one counter on Bond Beetle gave it Rishkar’s mana ability. One counter on the already marked Reclamation Sage strengthened the Sage while keeping the same mana access. In submissions 432–491, the branches both placed one counter. The Beetle lane produced four Rishkar-granted mana, two from the Beetle itself, versus two from the Sage-only choice. Both lanes recorded zero mana spent and zero combat damage in the window. The new recipient’s grant was realized as mana production, with no observed payoff from spending it.
- **An available activation can be deferred.** At a nearby but separate native checkpoint in the same seed, tapping Reclamation Sage immediately yielded one mana. Passing delayed the first Sage tap by five submissions within the same turn. Over the common window the two paths produced three versus two granted mana and spent six versus four mana in total, with no combat damage either way. The spending receipts alone cannot link the additional expenditure to the opening tap.
- **Identical counter quantities can accompany different combat outcomes.** At turn 24 of seed 840007, Hardened Scales increased Bond Beetle’s placement from one to two counters on either recipient. Putting them on the Beetle led to two combat damage from a countered creature, versus zero when the recipient was Llanowar Elves. Neither lane spent mana in submissions 487–546. This recovers the naturally reached placement position examined in #159 and extends it with a prospective recipient screen. The damage difference is between continuations. It does not isolate the marginal point of power from Hardened Scales.

## Judith under combat resistance

Seed 475001 first qualified on turn 25. Nantuko Husk could sacrifice Persistent Specimen, sacrifice Judith, or pass. Over submissions 561–680, those branches dealt 2, 0, and 1 noncombat damage, spent 8, 12, and 15 mana, and sacrificed 2, 4, and 2 permanents respectively. None dealt combat damage or produced a reported token or explicit life-loss result. The observer traced one damage to Judith’s trigger from the opening Specimen payment and the other to a later Husk payment while Judith was still present. Paying Judith herself also triggered Judith, but the continuation aimed that trigger at a permanent. Passing left sacrifice available and the branch paid two permanents later. The damage totals therefore include subsequent targeting decisions. They cannot isolate the full effect of changing only the payer.

## Budget and interpretation

Rishkar used the established amplification construction with the unopposed shell and seeds 840005–840007. Judith used the existing sacrifice construction with combat resistance and seeds 475000–475002. Each cell used three broad starts, a maximum of three roots, 384 branch submissions, and one audited broad trace. Turn ceilings were 30 and 32 respectively. These seed ranges were selected from prior studies. The experiment measures discovery and continuation on those positions. A frequency estimate for fresh gameplay would require independently allocated starts.

All six broad starts reached the turn limit and matched the ordinary reference digests. The matched reference used one further seed per cell to consume the extra 384 submissions. Branches used two or three immediate alternatives at each checkpoint. A checkpoint difference is conditional on the native prefix and the sampled suffix. The broad and extra ordinary starts describe only what the minimally framed policy happened to visit in this sample.

| Cell | Broad + branch submissions | Ordinary submissions | Realized interaction types, guided / ordinary | Guided broad / screen alone / branch / branch replay | Ordinary |
| --- | ---: | ---: | ---: | --- | ---: |
| Rishkar | 2,082 + 384 | 2,466 | 4 / 3 | 4,732 / 18 / 691 / 546 ms | 2,312 ms |
| Judith | 2,213 + 384 | 2,597 | 2 / 0 | 4,849 / 11 / 532 / 383 ms | 2,238 ms |

Realized interaction types count distinct counter modifier or provider–recipient grant keys and native sacrifice payment–response–outcome keys within each cell. Rishkar’s gain was grant use by Bond Beetle. Judith’s gains were two payments traceable to Judith dealing damage. The screen found three Rishkar roots and one Judith root. All nine continuations stopped at their allocated checkpoint without recorded native rejections or unsupported-action cutoffs.

Screen time is included in broad time. The full guided path including replay took 5,969 ms for Rishkar and 5,764 ms for Judith. Broad time includes trace replay (352 and 293 ms respectively), and branch replay required another 1,304 and 944 submissions. No native diagnostic probes were needed. Timings cover the evaluator stages and exclude catalog and process startup. Because the reference ran second in each process and the guided arm retained extra evidence, these runs establish a gain at equal gameplay submissions, with no demonstrated runtime advantage. They do not isolate the cost of the screen from cold-start and observation costs.

## Use and limits

A deckbuilder could use these comparisons to ask whether another counter recipient would actually produce usable mana, whether a strengthened body is better positioned to connect, and whether a cheaper sacrifice payment leaves the response engine available for another activation. These are sequencing and construction questions to test. They do not rank the constructions or establish typical outcomes.

This pilot covers a positive counter threshold, an immediately usable mana grant, and recognized sacrifice payments on a stable board. It misses joint multi-target decisions, mana payment choices during spell casting, capability-establishing casts, intersections that require several preparatory moves, and pressure interventions at the discovered root. Native responses are sampled by role and only at the first eligible root in a seed. Matching by submission count gives equal opportunity to continue under the budget, while milestones and turns can still diverge.

The next useful comparison is to reuse discovered roots while stopping alternatives at a shared gameplay milestone, such as the next combat or the end of the next focal turn. Add transaction-level linkage from generated mana to an actual payment where the native event data supports it. To test throughput, compare under the same warmed wall-clock budget with alternating execution order and explicit replay costs.

## Reproduction

Application source was at `ac019a5fe88c9d6b52a035785d4ae6a50ce26bf5` and Argentum was at `c9d40dbc163fb1ea486805b0c542027c98c2f7e4`. The runtime revision carries `+dirty` because the report and receipt script were in progress. The application source matched the commit.

The [compact receipt](evidence/model-c/mechanical-opportunity-receipt.json) contains exact application and engine revisions, population inputs, engine and policy seeds, prefix and path digests, native openings, and outcomes. The [request and receipt script](evidence/model-c/mechanical-opportunities.cjs) uses the established Commander populations. From the repository root with the matching application built and Argentum configured, run:

```powershell
$experiment = 'generated/mechanical-opportunities'
New-Item -ItemType Directory -Force $experiment | Out-Null
foreach ($deck in 'rishkar', 'judith') {
    node docs/evidence/model-c/mechanical-opportunities.cjs $deck |
        Set-Content -Encoding utf8NoBOM "$experiment/$deck.request.json"
    & build/install/mtg-assistant/bin/mtg-assistant.bat research commander-evaluate `
        --request "$experiment/$deck.request.json" --output "$experiment/$deck.result.json"
}
node docs/evidence/model-c/mechanical-opportunities.cjs summarize `
    "$experiment/rishkar.result.json" "$experiment/judith.result.json"
```
