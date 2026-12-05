# Battlefield group recipients for operations

## Scope and baseline

This increment reads direct operations whose native battlefield loop binds its current member as the recipient. The baseline uses the 20,143 eligible physical definitions in Kenrith's predefined death report, with the same population and Argentum revision for the comparison. The census counts unique card, face and native path combinations. A native expression can occur in more than one measured family.

| Baseline candidate | Paths | Physical cards |
| --- | ---: | ---: |
| Native group loops, all body shapes | 1,363 | 1,171 |
| Direct stat-change body | 376 | 351 |
| Direct damage body | 231 | 211 |
| Direct keyword body | 189 | 146 |
| Direct fixed counter placement body | 165 | 154 |
| Composite body | 161 | 153 |
| Direct tap or untap body | 94 | 89 |
| Direct movement body | 26 | 23 |
| Direct dynamic counter placement body | 11 | 11 |
| Enchanted creature in a native target slot | 125 | 104 |
| Equipped creature in a native target slot | 19 | 15 |
| Enchanted permanent in a native target slot | 16 | 13 |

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
