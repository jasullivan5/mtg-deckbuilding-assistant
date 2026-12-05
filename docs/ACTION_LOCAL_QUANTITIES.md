# Action-local captured quantities

The live application baseline is `cd0605883b93d6ba73cef88c131961c457aaa6d6` and the maintained engine is `0878d800edbec56f0c82dac080ae4fec32816b5f`. The Kenrith Discover population contains 20,143 eligible physical definitions. The retained native action trees contain 66 `StoreNumber` paths on 62 cards, 180 numeric variable references on 123 cards, and 139 collection-count references on 121 cards. The 55 direct variable quantities on triggered outcomes are a narrower population. The counts overlap by card and action. The inventory does not count every native writer or prove a relationship between matching names.

Object-property expressions account for 29 explicit stores. Individual objects supply power, toughness and mana value across multiple operation families. The two explicit stores of a collection member's mana value add controls for a selected member and a filtered movement result. These families have useful existing identity evidence. A separate inventory of inspected native result writers found 48 paths on 45 cards, including 22 damage writers and eight counter-payment writers. Arithmetic, turn tracking, operation-produced counts, choice-produced numbers and alternative writers remain in the native declarations.

## Capture and read

`StoreNumberExecutor` evaluates its input and emits a named numeric output. Argentum's ordered composite threads those outputs into later instructions. Ordinary variable references read the stored number, and a missing slot returns zero. The reserved `_count` suffix reads collection size even if a number with that name exists. The application distinguishes a known capture of zero from an unbound read. Each explicit overwrite in the supported sequence yields its own capture path and identity.

The native action holds the original expressions. The application evidence records the capture path and checkpoint, referenced subject, any exact target requirement or collection stage, and relevant prerequisites. All direct consumers of a shared slot version point to the same capture. The evidence retains Unknown bounds when the subject and checkpoint are understood but the value depends on state. A later consumer reads the number at its own execution checkpoint and does not rerun the expression that produced it.

The supported unit is one ordered composite sequence, including a sequence wholly inside a structural branch. A nested sequence, uncertain output, iteration, reflexive or delayed continuation cannot supply a numeric relationship to a later sibling. Branch assumptions are retained. The exact result after a branch join remains unresolved. Numeric relationships are available through existing action evidence and full reports. Objective decisions do not use these records to refresh positive potential, resolve other prerequisites, or establish a successful operation.

### Collection inputs

The Funeral reads the first card from the result of the greatest-mana-value filter. That filter retains ties in native order. It operates on the native movement result and the store reads zero for empty membership. The original chosen targets are a different stage. Native movement can report redirected arrivals in its result, so the application retains the gap between native stored membership and confirmed exile. Stinging Study reads the single selected member of the gathered commander pool. Its capture does not assert the existence of a qualifying commander, the player's selection, or success of either consuming operation.

## Native controls

- A fresh Funeral enters trigger selected Krenko and Kenrith in its controller's graveyard. Native transition events identified their departed object generations. The trigger drew five cards and took five life. Separate native executor checks filtered a zero-valued member and a mixed population, and observed stored values of zero and five respectively.
- An isolated empty Funeral movement returned successfully without writing its named movement result. The following filter rejected the missing collection. Calling the number store on its own with a missing collection recorded zero. Those observations preserve the difference between an unwritten empty movement result and a capture that actually ran. The maintained engine is unchanged.
- Spell Swindle countered Shock on the native stack and made one Treasure. A separate executor checkpoint sampled Kenrith's power at five, then cast Giant Growth. An independent reevaluation of the same game object stored eight. The two captured values supplied life gains of five and eight in separately evaluated branches from the same game state.
- A direct missing numeric read drew zero and produced no stored-number entry. An explicit write of zero produced a slot with the same gameplay result. Structural tests also verified distinct overwrite identities, separated action scopes, branch isolation, backward-compatible ActionEvidence decoding, and the collection-count suffix.

The frozen receipt uses separate native definition metadata and reference printing metadata when the source snapshot lacks the engine's printed identification. This applies to Reanimate and Spell Swindle. The scenarios establish bounded native behavior, without independent translation qualification.

[Frozen source requirements](../src/test/resources/regression/action-local-quantity-sources.json)

## Coverage gained

The same catalog retained 58 of the 66 authored store paths. These include 31 spell captures, 19 triggered captures, seven activated captures and one Saga chapter capture. Eight stores remain outside the traversal. They occur in reflexive actions, iterations and a delayed granted body.

The application established **24 direct read-to-capture links across 15 cards and 15 actions**, up from zero. They reference 16 distinct captures, five with multiple consumers. Eleven links identify the measured subject. Thirteen identify the exact preceding store while its input remains unresolved. Seven of the linked captures have nonnegative bounds, and none establishes a strictly positive lower bound. Another 17 direct reads have no unique supported preceding store. These are independent counts of declarations, captures, reads and cards.

The linked consumers cover draw, life gain, life loss, damage, counter placement, predefined token creation and stat modification. They occur in spell and triggered actions. The seven activated capture records currently have no supported direct consumer link in this population. The shared code accepts ordered activated effects. Their native consumers involve boundaries such as iteration, conditions or expression forms outside this increment.

Existing outcome verdicts continue to use the established quantity checks. The new action evidence can be inspected separately from those decisions. In the running Explorer, choose **Return our creatures**, select **Reanimate**, and open **Technical investigation → Whole authored ability and related checks**. The recorded target supplies the mana value at the store instruction, and the later life-loss field references that store.

## Reproduction

Run `python scripts/census-action-local-quantities.py <Kenrith predefined death report JSON> <census JSON>` on the same effective catalog. The census deduplicates native declaration paths across retained action trees, and counts emitted capture identities and paths separately.

## Runtime

Both JDK 25 launches used a 1 GiB heap and four active processors. They ran in isolation after Gradle finished. The retained baseline installation `cae0e685ff80cd99ad5f28e83dece1ff06d63f6b` has the same application and test sources as the merged baseline. Both configured exports matched after normalizing the revision. The pool of 20,137 nonbasic eligible cards yielded 385 response findings and 3,193 all-mode findings.

| Kenrith configured query | First run, baseline → candidate | Repeat, baseline → candidate | Export bytes on each |
| --- | ---: | ---: | ---: |
| Responds | 19.197 → 19.913 s | 12.868 → 13.010 s | 13,422,985 |
| All modes | 15.225 → 15.528 s | 13.848 → 13.662 s | 15,880,436 |

The 30 inspected card/query pairs took 3–37 ms at baseline and 3–29 ms on the candidate. The largest sampled used-heap checkpoints were 606,932 KiB and 541,457 KiB. These are GC-dependent samples. They do not measure peak memory or isolate the marginal cost of the new evidence.

## Verification

Application `491128e45aca64f263afa0dd77935041d95b9160` was tested with unchanged maintained Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`.

- `dev.ps1 test :assistant:installDist` passed 1,032 tests across 149 suites and built the installed distribution. The first focused run exposed the unwritten empty-movement slot and a missing predefined Treasure registration in the scenario fixture. The next focused run passed. A superseded full run was stopped before rerunning the final target-slot guard. The production frontend build passed.
- All 18 predefined comparisons match after removing only the additive action evidence fields. Each objective used 7,728 eligible Judith, 4,308 Krenko and 20,143 Kenrith physical cards. The annotated action counts per report are 31, 11 and 65 respectively. Existing evidence, decisions, admissions and qualification were identical. The full Kenrith death report grew by 63,075 bytes, from 204,872,069 to 204,935,144 bytes.
- Fourteen composition and configuration replays preserved the same card populations and recorded qualification. The older comparisons retain the mechanical changes already measured in prior assignments. Both latest retained PR #82 replay reports and all four measured PR #83 configured reports matched after normalizing the application revision.
- `bash scripts/verify.sh catalog` passed in current mode. Legacy whole-report fingerprints still differ from the frozen engine. The installed CLI produced an identical Explorer export, reproduced the retained historical audit byte for byte, and decoded all three relevant cross-card death observations. CLI launch retries corrected a PowerShell alias collision and supplied the original native receipt instead of a derived pair report.
- All 38 selected interface and live Playwright checks passed on the isolated rerun, including the new Reanimate inspection. The first browser run overlapped with other verification jobs, timed out, and was stopped before the isolated rerun.
- Standalone engine suites, the strict historical-engine catalog rerun and browser specs outside the selected interface and live suites were unexecuted. The maintained engine remained clean and unchanged.

[Revision-bound verification receipt](evidence/action-local-quantity-verification.json)

## Product Studio reassessment

This scope is useful when several operations share one captured number, as the Funeral demonstrates. In the measured population, only five newly linked captures feed multiple consumers. Conditional prerequisites are a stronger candidate to investigate next because interpreting a quantity still leaves the action's gate unresolved. Group and attachment-relative recipients address the independent question of which objects can receive an operation. Broader native operation coverage could also extend more cards than another narrow family of numeric writers. Compare those populations and their unresolved decisions before selecting the next increment.
