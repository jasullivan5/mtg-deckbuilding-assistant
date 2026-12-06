# Native keyword operations

## Baseline and scope

The census inventories native effect declarations across the 20,143 effective physical cards in Kenrith's retained export. Its input includes the full extracted action trees for that population, across spells, activated and triggered abilities and other action carriers. It does not filter actions by death or by objective verdict. Counts refer to card, face and path, with actions and physical cards counted independently. Containers are separate from executable leaves. SDK serialization tags identify effect candidates and path intersection identifies existing facts, outcomes and diagnostics. Raw native paths mark gaps in evidence and can include untraversed nested declarations. A diagnostic does not establish that the operation is handled.

| Native family | Paths | Actions | Cards | Fact or event outcome paths |
| --- | ---: | ---: | ---: | ---: |
| Modify stats | 3,421 | 3,324 | 3,190 | 427 |
| Grant keyword | 3,222 | 2,899 | 2,665 | 0 |
| Draw cards | 2,499 | 2,435 | 2,326 | 1,055 |
| Add fixed colored mana | 1,471 | 1,350 | 917 | 0 |
| Tap or untap | 932 | 887 | 851 | 0 |
| Prevent damage with a shield | 192 | 186 | 176 | 0 |
| Remove keyword | 42 | 30 | 30 | 0 |

Keyword granting is the most prevalent measured operation with no matching fact or event outcome in this top-level export. Existing grants and movement can record some nested or attachment details. This increment adds a reusable ability-layer change with explicit gain or loss, capability identity and time boundaries. The 189 prior direct group GrantKeyword paths are part of the candidate population. The 161 composite group-body paths need separate per-instruction binding, including leaves through which the walker already retains local operation evidence. Broader stats, mana, tap and prevention work remains outside this increment.

## Semantics

The shared effect walk places a compact typed keyword operation under the existing action. Its path points to the exact native declaration. The record preserves canonical keyword or ability-flag identity, grant or removal, the resolution instruction checkpoint and the duration boundary when supported. Flying, haste, first strike, hexproof and indestructible retain distinct native identities.

Source-relative, single announced battlefield object and bounded direct group relationships can be bound. Group operations reuse the projected battlefield membership checkpoint from prior work. Membership can be empty and can change before resolution. An action that grants a keyword at resolution creates an ability-layer effect on its actual recipients. A later entrant does not inherit that effect.

A group or target binding can be established while a branch, condition or duration remains unresolved. Native ongoing grant conditions remain on the layer effect and are evaluated by Argentum. They differ from a branch condition checked when the instruction runs. Supported turn-duration grants and removals expire at cleanup. Other durations, deferred or event-relative bindings, filters involving a referenced player or compound shapes, and generalized layering remain open. Argentum can grant to some objects on the stack. That path remains outside the supported recipient subset. An emitted grant event does not establish the eventual projected keyword, which depends on the applicable native effects and state.

Inspection presents the typed operation alongside its authored instructions. Existing objective facts, admission policies and saved diagnostics retain their original meanings.

## Source controls

The [frozen requirements](../src/test/resources/regression/native-keyword-operation-sources.json) retain native paths and hashes, source identities and text, and expected distinctions. Expedite, Bitter Reunion, Shadowspear, Mighty Leap and Archangel Avacyn exercise independent native spell, activation and triggered execution. Restless Spire and Quick Draw retain known operation identity with an unresolved ongoing condition or recipient predicate. Native observations are bounded to these scenarios and do not change independent assurance.

## Reproduction

Run `python scripts/census-native-operations.py REPORT.json ../argentum-engine/mtg-sdk/src/main/kotlin CENSUS.json` on the two unfiltered Kenrith exports. Verification uses the development wrappers and compares the same population on the unchanged engine.
