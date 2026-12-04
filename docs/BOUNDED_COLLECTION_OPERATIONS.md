# Bounded multiple-member collection operations

The shared walker now links finite triggered collection moves to their exact input stage and existing movement fact. It emits one structural outcome per instruction and retains a separate native result stage when declared. The upper bound describes what the instruction can supply. The native choice still determines actual membership, and individual members can reach different destinations.

## Baseline and scope

Application main was `9031db3a5e744276eab04c10f0a880c9d8d80dac`. The maintained engine was clean at `0878d800edbec56f0c82dac080ae4fec32816b5f`. The merged baseline has the same production sources as build `3f998ccd2c8dcc07cb3c96f12640c6567afe1213`, which generated the retained PR #81 Discover exports. The freeze uses the retained authoritative snapshot and includes native printing locations, Oracle and physical printing identities, source text, native hashes and control expectations. [Frozen source cohort](../src/test/resources/regression/bounded-collection-sources.json)

The Kenrith baseline had 275 movement paths on 257 cards and 270 actions with a supported input binding and a finite upper bound above one. Another 185 paths on 170 cards had a finite multiple-member bound and unresolved bindings. The supported population included 203 direct gathers, 34 required selections, 26 up-to selections, three choose-any-number selections, two random selections, and seven filtered subsets. The sources included 208 library-top gathers, 56 zone gathers, ten chosen-target groups and one battlefield gather. The actual movement instructions comprised 253 ordinary moves and 22 discards. Seven supported input paths declared a native moved result. Indexed consumers with a current-result requirement belonged to the earlier singleton cohort.

Ordinary moves were the most reusable starting point. Library-to-graveyard accounted for 159 supported input bindings. Library-to-exile, hand, and battlefield supplied 27, 18, and nine respectively. The scope keeps the stage's native selection and player information. Unsupported movement types, same-zone ordering, face-down entry, per-card movement filters, unresolved target or branch context, and prior moved-result inputs without independently observed arrivals keep explicit uncertainty. Changed scope does not alter existing movement facts or historical admission policy.

## Native execution

Goblin Ringleader's entry moved two distinct Mogg Fanatics from a bounded library pool without moving the unrelated card to hand. The observed references preserve the two arrivals as separate game objects. Kairi's death selected the mill mode and returned one post-mill spell. An opponent's same-name spell was outside the selected graveyard. An isolated execution of Cavalier of Gales's native selection used a one-card pool and an empty pool against its two-card request. The produced selection reflected actual membership.

The back face of Graveyard Trespasser supplied the actual two-target movement and adjacent creature filter for an isolated native checkpoint test. The ordered exile result contained cards from two owners. The application observed each current exile result in the input to the filter. Argentum's executed predicate then retained the creature alone. The greatest-mana-value filter in The Kenriths' Royal Funeral remains a separate unsupported continuation. Its ordinary exile instruction still has a bounded movement relationship.

The isolated mixed batch with Containment Priest redirected a creature to exile and let a land enter. Argentum stored both IDs in native order. Index zero could not supply a battlefield member and index one still resolved to the land. Removing only the creature transition from the supplied event slice made that member unresolved while retaining the observed land. An unrelated later battlefield visit could not satisfy the old land result. The Destroy regression observed the ordinary member move and the protected member remain where it was, with no generated arrival reference for the protected member.

A separate native battlefield batch returned two same-name lands under different owners' control and preserved both generations. These isolated executor checks supplement the full Ringleader and Kairi scenarios. Kairi's modal path still retains its structural prerequisite uncertainty even though the specific native scenario resolved.

The observer reads one supplied native instruction, alongside optional before-state evidence. A retained departure preserves the original reference, requested and actual destinations, owner, and transition-derived resulting reference. Current zone ownership or battlefield control is sampled only while the same resulting object remains current. The native stored order is a separate list. For supported filter consumers the application reports eligibility of each input slot and the native filter still decides which members it retains. Native result IDs cannot resolve stale or missing generations.

## Shared mechanical coverage

On the same 20,143 Kenrith-eligible physical definitions, the bridge added **459 movement outcomes across 410 cards**, including **192 supported links across 181 cards**. These link existing movement facts to their triggering events, one link per native path. The other 267 retain unresolved dimensions. No prior outcome was amended or removed. Two adjacent filter uses gained exact result bindings, both on Graveyard Glutton, and six supported new moves reference a native stored-result stage.

The supported links include 143 library-to-graveyard, 16 library-to-hand, ten library-to-exile, nine library-to-battlefield, six graveyard-to-exile, three graveyard-to-hand, three hand-to-library, and two battlefield-to-hand paths. The native anchors include 141 zone changes, 15 attacks, 13 steps and four damage events. The unresolved population includes 185 paths with unresolved input bindings, 165 with movement-shape limits, 47 with unresolved condition, payment or continuation context, and seven with unresolved destination player. These groups overlap.

Ultimecia, Time Sorceress accounts for the one bounded movement use with no added response row. Its stage is within the resolution payment at `script.triggeredAbilities[2].effect.then.gate.cost.effects[1].effects[2]`. Its payment and movement records remain available at their existing checkpoints.

## Configured discovery

On the same 20,137 Kenrith-eligible nonbasic cards, configured death responses rose from **373 to 385 cards**, with 407 → 421 matching rows and 1,013 → 1,022 unresolved rows. All modes rose from 3,182 to 3,193 matching cards. Every previous recognized response row and the generation and supply rows were equal. The new movement paths include 14 matching and 23 unresolved death responses. Some previously unresolved diagnostics overlap these new rows.

In **Discover → Compose objectives → Configure creature deaths**, select only **Responds when qualifying creatures die** and inspect Unlucky Witness. Its exact death-triggered movement can exile up to two members from the library. The evidence shows the collection stage and native move. Later permission to play a card remains a separate unresolved operation.

[Unlucky Witness in the running Explorer](evidence/bounded-collection-unlucky-witness.jpg)

## Explorer runtime

Both installations ran JDK 25 with four active processors and a 1 GiB heap. Each process ran the same first response and all-mode searches, followed by one repeat of each. Tests and other expensive checks ran afterward. The baseline metadata has a `+dirty` suffix because the new source fixture had been written before installation metadata was captured. Its Kotlin production sources were identical to the merged baseline, and Kotlin compilation was up to date.

| Search | First baseline → candidate | Repeat baseline → candidate | Export bytes baseline → candidate |
| --- | ---: | ---: | ---: |
| Responds | 21.820 → 21.443 s | 14.075 → 13.540 s | 13,416,658 → 13,422,985 |
| All modes | 17.911 → 17.173 s | 14.563 → 14.828 s | 15,874,096 → 15,880,436 |

Across 30 common selected-card inspections, timings were 4–66 ms at baseline and 3–30 ms on the candidate. The largest used-heap snapshot among the four checkpoints was 495,400 KiB at baseline and 392,675 KiB on the candidate. These are GC-dependent samples. They do not measure peak allocation or isolate the cost of extracting and retaining the new evidence. The full legacy Kenrith death export grew by 1,804,372 bytes, from 203,044,373 to 204,848,745.

## Reproduction

Run `python scripts/census-triggered-collections.py <Kenrith-death-report.json> <receipt.json>` on an installed Discover export. The census keeps paths, actions, stages, movement facts, consumers and cards as separate units. Compare the same effective populations with `scripts/compare-triggered-recipients.py`.

## Verification

The application was tested at `46b26556e59404aa94e5b7325550672a48d28baf` against unchanged engine `0878d800edbec56f0c82dac080ae4fec32816b5f`.

- `dev.ps1 test --rerun` passed 1,009 tests in 145 suites. The first focused collection run passed 41 tests. An additional native scenario initially treated Kairi's pending mode choice as an activation failure. The fixture now submits the actual choice, and the six-case native rerun passed.
- All 18 predefined Discover exports matched their baseline result rows, eligible populations, intrinsic facts, self-return evidence and historical assurance. The only existing action changes were two added current-result zone requirements on the back-face filter paths where applicable.
- The installed distribution built successfully. The first baseline install inherited unrelated Git credential entries with empty values that Gradle's Java child process could not pass intact. The successful retry left those unrelated entries out of the build environment and used the standard engine branch and origin checks. The first guard run picked the system Bash, which could not open the Windows fixture paths. The explicit Git for Windows Bash retry passed all 17 guards. The three Oracle snapshot checks passed.
- `scripts/verify.sh catalog` passed the current gate with zero confirmed benchmark mismatches and an empty identical-report diff. The frozen whole-report fingerprints from the historical engine remain different, as reported separately by the gate. The production frontend build passed.
- The selected Edge interface and live suite passed 34 checks on its first run. Unlucky Witness's assertion was corrected to use the rendered replacement condition at `4d85c7f92419ed312485758252d7e155c3940bd1`. Brazen Upstart's assertion was scoped to the singleton outcome at `ce4b6c7969a4075b76c353c69c1ac7e06af209e1` after the added unresolved outcome produced a second matching label. Both targeted reruns passed, covering all 36 checks on the same installed production build.
- Twelve composition replays from PRs #76–81 preserved eligible populations and recorded qualifications. Changes to component interpretation were confined to configured response or historical death evidence. Against the immediate PR #81 baseline, the token-response replay held at 62 confirmed cards. The include-generation plus require-response replay rose from 18 to 19. Yavimaya Elder already had a recognized sacrifice path and now also has a supported death-triggered library-to-hand collection path.
- The installed CLI's configured response export was byte-identical to the Explorer report. The selected-card CLI output retained Unlucky Witness's exact collection stage. The installed CLI decoded the supported historical Discover pair with a byte-identical audit diff to the baseline, and it retained all three observations from the existing cross-card death receipt.
- The verification scope covered the unchanged engine through the application suite. Separate native SDK and era suites, strict replay against the historical engine, and browser specs outside the selected coverage set were unexecuted.

[Revision-bound verification receipt](evidence/bounded-collection-verification.json)

## Product Studio reassessment

Dynamic quantities derived from exact objects or events offer the strongest next candidate for investigation. The Kenriths' Royal Funeral illustrates the leverage. Its selected objects and exile are understood, while the greatest observed mana value still gates the draw and life loss. That capability would also reach damage, counters and tokens beyond collections. A short quantity census should precede choosing an implementation scope.

Conditional prerequisites are also consequential. They account for part of the 47 unresolved context paths here and affect entire operations even when their recipients are understood. Group and attachment-relative recipient work would improve attribution in those specific families. Additional operation families or native source-fidelity work should start from measured gaps and reproducible native discrepancies. Further collection work would chiefly address filtered moves and complex continuations, with fewer currently demonstrated reusable moved-result consumers.
