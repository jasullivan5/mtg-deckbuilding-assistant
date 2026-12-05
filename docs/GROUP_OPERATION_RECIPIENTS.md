# Battlefield group recipients for operations

## Scope and baseline

This increment reads direct operations whose native battlefield loop binds its current member as the recipient. The baseline uses the 20,143 eligible physical definitions in Kenrith's predefined death report, with the same population and Argentum revision for the comparison. The census counts unique card, face and native path combinations. A native expression can occur in more than one measured family.

| Baseline candidate | Paths | Actions | Physical cards |
| --- | ---: | ---: | ---: |
| Native group loops, all body shapes | 1,363 | 1,219 | 1,171 |
| Direct stat-change body | 376 | 361 | 351 |
| Direct damage body | 231 | 221 | 211 |
| Direct keyword body | 189 | 148 | 146 |
| Direct fixed counter placement body | 165 | 161 | 154 |
| Composite body | 161 | 159 | 153 |
| Direct tap or untap body | 94 | 90 | 89 |
| Direct movement body | 26 | 24 | 23 |
| Direct dynamic counter placement body | 11 | 11 | 11 |
| Enchanted creature in a native target slot | 125 | 115 | 104 |
| Equipped creature in a native target slot | 19 | 15 | 15 |
| Enchanted permanent in a native target slot | 16 | 14 | 13 |
| Attachment-bound trigger | 162 | 162 | 157 |

Direct battlefield loops offered broader applicability over existing operations. Direct keyword bodies and composite bodies remain outside this increment because they need independent operation or per-instruction analysis. Aura and Equipment references vary among current host lookup, captured event identity and other reference positions. Those remain separate from battlefield groups. Candidate counts are native syntax, including predicates, references and contexts still outside supported interpretation.

The application uses the same bounded native filter recognition as static grants and preserves the location of the exact filter on the declaration. Supported clauses include creature, permanent and artifact types, subtypes, colors, control by the current effect controller or an opponent, and source exclusion. This is an operation at a native instruction, with a different membership checkpoint from ongoing static grant availability.

## Checkpoints and outcomes

The walker records one relationship per direct native body, linked to existing facts when available. Per-member quantity paths retain the native count, amount or stat modifiers. Argentum's projected battlefield and native filter determine membership at loop entry. An empty group is valid. The current source and controller come from the supplied native effect context, and ownership remains independent.

Argentum enumerates once. Its ordinary iteration then records the current member reference for each body execution. Direct damage uses the native simultaneous resolver. Direct moves to the graveyard share native graveyard ordering and departure lookback. Members observed at entry and individual operation outcomes are separate evidence. In particular, the native item queue carries entity IDs, so entry generation alone does not prove the identity used by a later resumed item.

Configured death response can use a direct, ordinary group counter instruction on a supported population the trigger controller controls. Trigger compatibility, quantity, branch prerequisites and legal resolution remain separate. The predefined death projection keeps its existing decision path. Other group operation records are shared mechanical evidence, including bodies whose full effects were previously unresolved.

## Controls

The [source requirements](../src/test/resources/regression/group-operation-recipient-sources.json) record the authored definition, physical printing and Oracle identity, baseline snapshot digest, native source hash and declaration path. The tests use the native catalog. In the scenario driver, pre-existing battlefield objects are established as fixtures and the subsequent activations, spells, trigger placements and resolutions run through Argentum.

- Cordial Vampire binds Vampire permanents the trigger controller controls on resolution. Two same-name Vampires remain separate. A projected type change before resolution can add an otherwise excluded creature and a returned Vampire is represented by its new object generation.
- Cathars' Crusade and held-out Abzan Ascendancy retain controlled-creature recipients under two different entry triggers. Abzan's independent death-token branch remains separate.
- Shrieking Mogg excludes its exact source. Other creatures with the same name on both sides qualify. A source-only position has an empty eligible group.
- Pyroclasm retains separate two-damage outcomes for two creatures, including different survival results. Wrath of God exercises native grouped movement with no regeneration. Damnation provides a negative control whose equivalent printed effect uses a gather-and-move pipeline.

The scenarios are bounded application evidence. They do not change independent source-fidelity qualifications.

## Reproduction

Run `python scripts/census-operation-recipients.py REPORT.json census.json` against the before and after Kenrith exports. The census separates native paths, distinct actions, physical cards, recipient evidence, linked existing facts, and group counter branch contexts. See [development workflow](ENGINE_WORKFLOW.md) for the sibling checkout and verification commands.

## Coverage gained

The native candidate populations stayed identical. Some earlier facts already retained broad iteration filters. The application went from zero explicit group-operation recipient relationships to 568 retained paths across 545 actions and 528 cards. The 568 share the projected-battlefield iteration-entry checkpoint. They span 234 spell, 214 triggered, 102 activated, 16 Saga-chapter and two Class-level paths. These are top-level action records in the retained exports. The native baseline counts syntactic candidates and may include declarations the interpreter does not traverse.

| Operation | Newly bound paths | Actions | Physical cards |
| --- | ---: | ---: | ---: |
| Stat change | 294 | 284 | 277 |
| Fixed counter placement | 112 | 111 | 108 |
| Dynamic counter placement | 9 | 9 | 9 |
| Damage | 93 | 90 | 86 |
| Tap or untap | 51 | 50 | 50 |
| Move to a zone | 9 | 9 | 9 |

There are 179 distinct existing fact links and 69 triggered counter outcomes with a group recipient reference. Thirty-nine retain independently supported branch contexts, before intersecting the actual event or checking positive quantity. Other outcomes can have a supported recipient while their effect or trigger remains unresolved. No member count or outcome total is assumed from these relationships.

## Configured discovery and runtime

Kenrith's Any-death response query moves two cards from unresolved to confirmed structural potential. Cordial Vampire affects controlled Vampire permanents when its any-creature death trigger resolves. Light of the Legion has a self-death trigger and affects controlled white creatures. The discovery changes are limited to those counter paths. The all-mode query gains the same two cards.

The before and after services ran in isolation on JDK 25 with a 1 GiB heap, four active processors and the same requests and 20,143 eligible cards. The baseline installed application identifies itself as `30f178193413273c4065b0fc4b495c7bb966c04d`. Its production source is identical to merged main `3a4b49101d99040c826a6e5c592dc6afc8d595de`. The candidate application is `849cf48e07a464e0436abb00fab154b4d83fef04`. Both use Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`.

| Kenrith query, Any token status | Confirmed before → after | First run before → after | Repeat before → after | Export bytes before → after |
| --- | ---: | ---: | ---: | ---: |
| Responds | 387 → 389 | 19.98 s → 20.43 s | 13.17 s → 13.15 s | 13,422,955 → 13,422,925 |
| All contribution modes | 3,195 → 3,197 | 16.35 s → 15.35 s | 14.24 s → 13.86 s | 15,880,406 → 15,880,376 |

Cordial Vampire's inspection took 27 ms → 29 ms after the first response query and 14 ms on both builds after the first all-mode query. Across four post-query samples, the largest used heap was 535,033 KiB before and 534,796 KiB after. These are sampled heap values and a single timing sequence per build.

## Verification

- `dev.ps1 test --rerun` passed 1,046 Kotlin tests in 152 suites on the measured application. All 18 predefined reports matched after excluding the new optional recipient fields. The effective populations were 7,728 Judith cards, 4,308 Krenko cards and 20,143 Kenrith cards. Existing verdicts, facts, grant and attachment evidence, and historical assurance matched.
- The real API review exposed a misleading unresolved warning on an independently supported group outcome. Presentation revision `6f3f9cdfd010324c3282375ffc3ebd4a6106f191` removes that warning and uses recipient-first wording. The seven group tests and ten Explorer API tests passed again on that revision, including its HTTP-to-CLI parity suite. The installed distribution and production frontend built successfully. Explorer identifies this build with a `+dirty` suffix because the report and census script were being updated. The Kotlin and frontend sources at build time matched the committed revision.
- The first focused run exposed two fixture errors. Viscera Seer is a Vampire, and the selected Damnation definition uses a collection pipeline. The corrected native execution uses Hill Giant as the starting non-Vampire, retains Damnation as a negative and adds Wrath of God as the direct-loop movement control. A wrapper lock-access failure was retried using the installed build cache.

- The production build and 40 interface and live Edge tests passed. The group-specific browser test inspected Cordial Vampire in a real configured result and captured its resolution and per-member explanation.
- `bash scripts/verify.sh catalog` passed the current catalog gate. The optional older frozen-engine fingerprints still differ and a strict archived-engine replay was outside this application change. The installed CLI decoded the historical comparison byte-for-byte and retained three prior native death-interaction observations.
- The default Windows Bash executable failed to open the Windows fixture paths in `scripts/test-bootstrap.py`. The retry with Git for Windows Bash passed all 17 bootstrap tests, and `scripts/test-oracle-snapshot.py` passed.

- Fourteen comparisons with retained PRs #76–82 reports and six configured comparisons with PRs #83–85 held scope and recorded qualification fixed. Against the immediate predecessor, four of the six unique older queries matched, the same-event requirement kept both affected cards unresolved overall, and the token response query confirmed Cordial Vampire. Its event and recipient are separate. Light of the Legion's own death remains incompatible with a token-only event.
- In the presentation build, the new response export matched the installed CLI byte-for-byte. The actual Explorer API returned the intended separate group descriptions for Cordial Vampire and Light of the Legion. The [revision-bound verification receipt](evidence/group-operation-recipient-verification.json) records the exact builds, populations, timings, replay deltas and source evidence.

To inspect the result, launch the Explorer with `scripts/explorer.ps1`, open **Compose objectives**, select Kenrith and configure **My creatures die** with only the response mode. Search the results for **Cordial Vampire**. [Running Explorer screenshot](evidence/cordial-vampire-group-recipients.jpg)

## Product Studio reassessment

Broader native operation coverage has stronger measured leverage than expanding group filters immediately. The 189 keyword-body paths and 161 composite-body paths identify large populations that still need operation or branch interpretation. Attachment work is promising where the engine exposes a clean current-host or event-captured identity. A separate census of missing or mismatched high-impact definitions would help balance shared interpretation with card representation and source fidelity. Keep each of those decisions tied to source-backed native controls and independent assurance.
