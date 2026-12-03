# Triggered zone movement and object continuity

In Explorer, open **Discover → Compose objectives → Configure creature deaths**. Choose **Kenrith, the Returned King**, select **Responds when qualifying creatures die**, and inspect **Shivan Phoenix**. Expand **Original objective evidence** for the native instruction and captured-object relationship. [Running Explorer screenshot](evidence/triggered-zone-movement-shivan-phoenix.jpg)

## Source-first scope

Application main was `4ad6bbdc7bfb1c7c2524040139198173aaacd448`. The sibling Argentum fork was clean at `0878d800edbec56f0c82dac080ae4fec32816b5f`. The retained PR #79 legacy reports come from the same application source tree and engine. The configured baseline was rebuilt from the exact merged main revision.

The initial Kenrith census found 3,245 native movement instruction paths on 2,420 cards and 2,690 triggered actions. Of those paths, 1,095 were direct native MoveToZone instructions across 947 cards with 1,041 existing movement facts. MoveCollection supplied 2,080 paths and ExileUntilLeaves another 70. None of these facts had a movement-specific event-outcome link. Missing source-zone evidence occurred on 1,106 fact-bearing paths. Native collections were the largest family, but often combine selection count, intermediate zone, and moved-result membership. A bounded direct effect could expose the native event relationship and exact object binding while leaving the collection and deferred-return interpretations in their existing models.

[Source expectations, Oracle printing coordinates and native hashes](../src/test/resources/regression/triggered-movement-sources.json)

## Shared interpretation

The native instruction still emits its existing movement fact. An added event-outcome row references that fact and carries the captured subject, source zone, requested destination, destination player, original-card requirement and binding checkpoint. The original action supplies the exact target requirement by index and the exact instruction retains placement, entry counters, native restrictions and zone-specific details.

- **Event object** uses the native public arrival for supported zone-change events. The old battlefield object remains the evidence for the triggering characteristics and last control. An eligible becomes-blocked trigger instead captures the particular battlefield attacker.
- **Original source** uses its own captured reference. When this source triggered from its own move to a public zone, the native arrival is the actionable reference. A different object's death does not replace the source.
- **Chosen target** uses the native announcement requirement. It can refer to a different object entirely. A zero-to-one requirement may yield no chosen object. Dynamic or union counts and unsupported target groups retain their prior scope limits.
- **Ordered continuation** references the existing immediate movement link. The first step must happen and the native resolution must authorize the next generation. Delayed and reflexive continuations retain their distinct checkpoints and unresolved semantics.

Battlefield entry retains native owner or ability-controller semantics. The owner names the relevant hand, library or graveyard. Optionality, payment, event guard, replacement, legal targets and actual arrival remain independent. Moving an original card can establish continuity only through its versioned old and new references. The observation helper tests the indicated transition in a single native resolution after the caller identifies the binding on the real stack.

Configured death response now uses these links where the event, target and movement are compatible. A token-only death cannot supply a later move of the original creature card that died. The bounded check applies to the linked object, so an independently chosen card still has its own legality. Legacy removal follows its established projection, and the reanimation and intrinsic-input pathways still use their existing facts.

## Native controls

| Native control | Observed or interpreted relationship |
| --- | --- |
| Luminous Broodmoth and Containment Priest | A borrowed creature died under the ability controller and entered its owner's graveyard. The trigger retained that graveyard generation. It subsequently returned under the owner with a flying counter, or was redirected to exile by Containment Priest. A real creature token triggered Broodmoth but produced no return. The configured filter for a creature without flying remains unresolved. |
| Rancor | Its own battlefield departure supplies the graveyard reference and the instruction returns that card to hand. Exiling it in response invalidates the captured source despite the retained entity ID. |
| Aether Adept | The entering creature and the chosen returning creature were distinct. When the chosen creature blinked in response, the original target did not transfer to its new battlefield visit. A bystander with the same printed name stayed in place. |
| Cunning Evasion | The blocked attacker was captured independently of the blocker. Accepting the choice returned that attacker to hand. Declining left it on the battlefield. |
| Angelic Renewal, Demonic Vigor and Liesa | Optional payment, attachment-relative detection and a distinct delayed trigger remain unresolved in this projection, with native declarations retained. |
| Shivan Phoenix and The Cauldron of Eternity | Held-out controls show a source's own return to hand and an event object's move to the owner's library. Cauldron's activated reanimation remains an independently declared operation. |

## Catalog and Discover results

Across the same 20,143 eligible Kenrith physical cards, the interpreter added 998 event-to-movement records on 884 cards. The records reference 998 existing movement facts. Of these relationships, 529 match on 504 cards, 467 remain unresolved and two are incompatible. No earlier event outcome was amended or removed. The supported paths include 460 named chosen targets, 54 source references and 15 event-object references. Zone-change triggers account for 379 supported relationships, with the rest including attack, step, damage, and becomes-blocked events.

Among the supported paths, 72 move from graveyard to battlefield, 108 from graveyard to hand, 68 from graveyard to exile, 31 from graveyard to library, 79 from battlefield to hand, and 44 from battlefield to exile. The remaining routes include destruction and bounded exile return. Destination evidence identifies 517 owner relationships and 12 ability-controller relationships. Forty rows reference an earlier instruction and its existing movement link. One adjacent continuity relationship is supported and 39 remain unresolved.

On the configured 20,137-card nonbasic population, response matches increased from **284 to 358 cards** and **316 to 390 outcome rows**. The 171 explicit movement-response rows comprise 74 matches, 92 unresolved rows and five incompatibilities. Unresolved response rows overall fell from 950 to 926 as some placeholders gained exact movement paths. All-mode confirmed cards increased from **3,101 to 3,167**. Every prior recognized response row, including counter and player-binding results, and every generation and supply row was identical in the compared exports. No configured confirmed card was removed.

All 18 predefined-objective comparisons preserved the eligible pools, exact result-path identities and verdicts, shared facts, self-return records, and historical assurance. The predefined death objective retained 721 Judith, 268 Krenko and 1,244 Kenrith matches. Native action identities and declarations are identical. Some action-local attachment and grant projections include the new outcomes. Existing result changes are limited to local support and interpretation diagnostics, plus one state-dependency record in each of the Judith and Kenrith reports.

## Explorer runtime

Tests used isolated installed applications, JDK 25 with four active processors and the regular 1 GiB heap. On each server, the response search ran first from a cold process, followed by all modes and then a repeat of each. Each timing is one observed request on this machine.

| Configured search | First baseline → candidate | Repeat baseline → candidate | Export bytes baseline → candidate |
| --- | ---: | ---: | ---: |
| Responds | 25.591 → 21.786 s | 14.950 → 13.447 s | 13,374,150 → 13,387,291 |
| All modes | 19.889 → 16.156 s | 15.832 → 14.771 s | 15,831,484 → 15,844,729 |

The 16 common selected-card inspections ranged from 3–28 ms at baseline and 3–24 ms after the change. The highest sampled used heap after an export was 578,960 KiB at baseline and 564,363 KiB after the change. These snapshots do not measure peak allocation. The two maintained exports grew by about 13 KiB each. This comparison does not isolate the extractor's cost from other work in a query.

## Verification

The complete Kotlin suite, controlled Discover comparisons, catalog gate and runtime sample used installed application `8e523cc04221420888952d9d55232294d165fb1a`. The final Explorer installation `4a0c10985fecfbddf57bc01232edb5979ba38959` adds only zone-label wording to production code. The engine stayed clean at the revision above. An independent engine suite was outside this application-only change.

- `dev.ps1 test --rerun` passed all **992 tests** across 142 suites, including 12 new focused tests. The first focused run reported failures for a summoning-sick attacker fixture and a projection assertion added after compilation began. After rebuilding, a held-out Broodmoth assertion exposed the existing unsupported keyword filter. The revised control checks that uncertainty and uses Cauldron to demonstrate the token versus original-card distinction. All 15 focused movement and explanation tests passed on the final Explorer revision.
- Windows bootstrap validation, the 17 bootstrap tests, three snapshot tests, the installed distribution and production frontend build passed. The current catalog gate found zero confirmed benchmark mismatches and an empty identical-report diff. The older immutable whole-report fingerprints are different from current output.
- The installed CLI's configured export matched the HTTP export byte for byte. The selected Shivan Phoenix evidence also matched. The candidate and exact baseline produced identical audit output for a pair of historical reports, and the candidate decoded three retained cross-card death observations.
- The isolated Explorer passed **34 interface, live, composition and focused configuration checks**. The first all-file browser run was stopped after three failures when concurrent verification made the research worker time out or stay busy. The isolated retry covered the standing interface and live suites and the relevant focused specs. The remaining separate feature specs from the broader run were outside the retry.
- Eight composition and configuration comparisons against PRs #76–79 preserved card identities, eligibility and recorded qualification. The first replay request timed out while verification jobs overlapped. The isolated retry reproduced PR #79's changes to the older legacy death intersection and left the mixed-walker, broad-token and charge confirmation counts intact. Against PR #79, the configured same-event requirement rose from 12 to 18 confirmed cards and token response from 61 to 62, with zero removals. The additional token response is Scrap Trawler. A qualifying artifact creature token can trigger an independently chosen artifact-card return, with the native lower-mana-value requirement still applied to the target.

[Revision-bound verification receipt](evidence/triggered-zone-movement-verification.json)

## Reproduction and remaining gaps

Run the same six legacy objectives for each Commander using installed `discover --commander <name> --objective <id> --json --output <file>`. Run the same configured any-creature response and all-mode requests with `research compose --request <file> --output <file>` or the Explorer composition API. Use `python scripts/compare-triggered-movement.py <before-Kenrith-death-report> <after-Kenrith-death-report> <receipt.json>` for the all-anchor movement census and `scripts/compare-triggered-recipients.py` for same-pool report comparisons. The census compares native paths, facts, event outcomes and overlapping unresolved classifications rather than counting each path as a distinct card.

The largest remaining movement family is collection consumption. A bounded next question is which event-triggered instructions consume exactly one selected or native moved-result member with an established current ObjectRef. General payment, attached-object relationships and separate continuations are also unresolved here.
