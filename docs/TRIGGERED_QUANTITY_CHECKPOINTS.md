# Triggered quantity and evaluation checkpoints

The same native amount can mean a measurement of an object at resolution, a value from its previous battlefield visit, or a value already fixed by the triggering event. The shared trigger outcome now retains that relationship beside its existing native expression, effect path, recipient, and branch evidence.

## Baseline and scope

The application baseline was `48708ba6c6d29349553ac271522c03764fd77b7b` and the maintained engine was `0878d800edbec56f0c82dac080ae4fec32816b5f`. The census used the Kenrith pool of 20,143 eligible physical definitions. In retained native action trees it counted 13,450 nonfixed expression paths on 3,665 cards across 7,912 actions. Existing outcome extraction exposed 607 dynamic nonmovement operation relationships on 548 cards. The broad native-tree count includes branches, filters, conditions, and related declarations already available in those trees. The narrower outcome census counts consuming effects. A derived collection movement count is measured separately by the prior collection census.

The baseline exposed 33 source-power outcomes and 61 outcomes reading captured damage. Both families reached several operation types. Of the 607 dynamic outcome quantities, 63 had positive potential under their existing checks and 544 were unresolved. Count-based token and draw checks already accepted some state-dependent counts while comparable life, damage, and counter quantities remained unresolved. State counts, stored collection variables, arithmetic, costs, and nontriggered scopes are deferred. [Frozen source cohort](../src/test/resources/regression/dynamic-quantity-sources.json)

## Evaluation semantics

- A source's or triggering creature's power or toughness can be projected at resolution while the exact object remains on the battlefield. For a supported departure trigger, the relevant characteristic belongs to the departing object. A valid last-known snapshot keeps the original generation. A later permanent with the same entity ID cannot substitute its characteristics.
- A direct damage, life-change, or counter-placement capture is assigned by the native event. Supported matched event shapes supply a strictly positive lower bound. The exact integer remains event-specific. Aggregated damage, batched life loss, and per-counter or batch placements stay outside that proof.
- An interpreted power or toughness reference still has unresolved signed potential as a structural relationship. The application records neither printed stats as observed values nor guaranteed positive outcomes. The consuming native effect retains the rules for zero, negative, prevented, or otherwise unperformed operations.
- A concrete observation reads the existing exact trigger at the top of a supplied native stack when its direct operation and declaration match. It checks the same current object or a matching snapshot. A sampled amount stays separate from target legality and from a successfully delivered effect. Unsequenced, nested and synthesized contexts retain their structural evidence and require separate execution evidence.

The application reuses one interpreter for triggered draw, token creation, counter placement, damage, life change, and sacrifice counts. Historical predefined policy continues to use the established quantity decision. Shared and configured event queries can consume the new proven bound, while target, controller, event, and branch decisions remain independent.

## Native execution

Fireblade Charger gained three power above its base one. The native death trigger dealt four damage, including when Brought Back created a new battlefield visit before the original trigger resolved. The same observer identified the original departing generation in both cases. Darkblast produced a separate zero-power departure, and the trigger resolved without a damage event. The held-out Dreadhorde Butcher declaration uses the same departure checkpoint.

Boulderbranch Golem had six power when its trigger was placed. Giant Growth raised its current power to nine before resolution and the native trigger gained nine life. Righteous Valkyrie used the entering Youthful Valkyrie's three toughness. Its own characteristics stayed separate.

Shock supplied two damage to Wall of Hope, whose trigger gained two life. Sanguine Bond captured that life gain and made the opponent lose two life. Broodhatch Nantuko used the same damage capture to create two Insects after its source died. All Will Be One captured the two counters placed by Earthen Arms and dealt two damage. These are scoped native transactions. The number sampled on a stack object and the later effect or lack of effect were checked separately.

## Configured discovery and runtime

The response-only and all-mode Kenrith exports matched the exact baseline bytes after normalizing the application revision. The same 20,137 nonbasic cards yielded 385 response and 3,193 all-mode confirmed cards. Fireblade Charger's quantity checkpoint is now explained in **Discover → Compose objectives → Configure creature deaths → Responds when qualifying creatures die**, under **Needs evidence**. Its positive amount remains state-dependent.

[Fireblade Charger in the running Explorer](evidence/triggered-quantity-fireblade-charger.jpg)

Both isolated installs used JDK 25, four active processors, and a 1 GiB heap. They ran the same first response and all-mode searches and then repeated both. The measurements preceded the concurrent verification jobs.

| Search | First baseline → candidate | Repeat baseline → candidate | Export bytes on each revision |
| --- | ---: | ---: | ---: |
| Responds | 19.861 → 19.596 s | 13.606 → 13.054 s | 13,422,985 |
| All modes | 15.825 → 15.307 s | 13.901 → 13.809 s | 15,880,436 |

The 30 common selected-card inspections ranged from 3–26 ms at baseline and 3–30 ms on the candidate. The largest used-heap checkpoint sample was 508,481 KiB at baseline and 491,255 KiB on the candidate. The samples depend on garbage-collection timing and do not establish peak memory or separate the cost of quantity extraction. The full Kenrith death export grew by 23,324 bytes, from 204,848,745 to 204,872,069 bytes.

## Shared mechanical coverage

The same pool gained **134 quantity relationships across 127 physical cards and 129 actions**. All 134 extend existing outcome records. The authored expression population and the projected outcome identities stayed stable.

| Quantity binding | Existing outcomes with the new relationship | Supported strictly positive lower bounds |
| --- | ---: | ---: |
| Source or triggering object's departure snapshot | 29 | 0 |
| Current projected source or triggering object, with applicable last-known information | 24 | 0 |
| Trigger event's captured damage, life change, or counter placement | 81 | 81 |

The 81 captured amounts include 61 damage, 13 life-change and seven counter-placement relationships. The other 53 retain unresolved sign. The seven consuming operation families are player damage, life gain, life loss, draw, token creation, counter placement and forced sacrifice. The scopes include 44 zone-change, 43 damage-dealt, 18 damage-received, seven counter-placement and several other trigger relationships. Multiple cards and actions contribute to several groups, so their distinct counts overlap.

The next useful boundary is a captured value produced earlier in the same action. The baseline had 55 triggered outcomes using variables across six operation families. The Kenriths' Royal Funeral provides a source-backed test of how one stored maximum can feed both draw and life loss while retaining the exact exile-result population. Confirming that relationship would require explicit capture and consumer identity evidence. Batched event amounts and current-state counting should be investigated separately.

## Reproduction

Run `python scripts/census-triggered-quantities.py <installed Kenrith Discover JSON> <engine mtg-sdk/src/main/kotlin/com/wingedsheep/sdk/scripting/values/DynamicAmount.kt> <receipt JSON>` against the same effective populations. The script counts serialized native SDK quantity nodes and existing projected outcome relationships separately.

## Verification

The production revision under verification is `cae0e685ff80cd99ad5f28e83dece1ff06d63f6b`, with the clean maintained engine at `0878d800edbec56f0c82dac080ae4fec32816b5f`. Both installs used their clean application revisions.

- `dev.ps1 test --rerun` passed 1,020 tests in 147 suites. The final focused run passed 23 tests. The first fixture compilation used a variadic inline `EntityId` parameter. The next run exposed two fixture assumptions. The native Sanguine Bond trigger automatically selected its sole opponent, and Increasing Savagery was unavailable in the maintained catalog. The fixture verifies the recorded player target and uses Earthen Arms for the two-counter placement.
- The installed distribution built successfully. The bootstrap passed its 17 checks and the Oracle snapshot guard passed all three tests.
- All 18 predefined reports across Judith, Krenko and Kenrith matched the retained PR #82 reports after removing only newly added quantity evidence. The merged baseline and the retained comparison build have identical production sources. Result paths, admissions, other mechanical evidence, and qualification were preserved. The Kenrith legacy death report added quantity detail to 32 existing result rows as well as its 134 shared outcome records.
- `scripts/verify.sh catalog` passed the current comparison with zero confirmed benchmark mismatches and an empty identical-report diff. Historical whole-report fingerprints are reported separately and continue to differ from the older frozen engine. The frontend production build and all 37 selected interface and live browser checks passed.
- Fourteen representative composition replays from PRs #76–82 preserved eligible populations and recorded qualifications. Both immediate PR #82 replays were identical after normalizing the application revision. Comparisons against older revisions retain their intervening interpretation gains.

- The installed CLI produced a configured export byte-identical to the Explorer export and reported the departure checkpoint for Fireblade Charger. The historical comparison reproduced the retained audit byte for byte. The cross-card death receipt decoded all three retained observations.

- Verification exercised the unchanged engine through the application suite. Standalone engine SDK and era suites, the strict historical-engine rerun, and browser specs outside the selected interface and live suites were unexecuted.

[Revision-bound verification receipt](evidence/triggered-quantity-verification.json)
