# Action-local captured quantities

The live application baseline is `cd0605883b93d6ba73cef88c131961c457aaa6d6` and the maintained engine is `0878d800edbec56f0c82dac080ae4fec32816b5f`. The Kenrith Discover population contains 20,143 eligible physical definitions. The retained native action trees contain 66 `StoreNumber` paths on 62 cards, 180 numeric variable references on 123 cards, and 139 collection-count references on 121 cards. The 55 direct variable quantities on triggered outcomes are a narrower population. The counts overlap by card and action. The inventory does not count every native writer or prove a relationship between matching names.

Object-property expressions account for 29 explicit stores. Individual objects supply power, toughness and mana value across multiple operation families. The two explicit stores of a collection member's mana value add controls for a selected member and a filtered movement result. These families have useful existing identity evidence. Broader arithmetic, turn tracking, operation-produced counts, choice-produced numbers and alternative writers remain in the native declarations.

## Capture and read

`StoreNumberExecutor` evaluates its input and emits a named numeric output. Argentum's ordered composite threads those outputs into later instructions. Ordinary variable references read the stored number, and a missing slot returns zero. The reserved `_count` suffix reads collection size even if a number with that name exists. The application distinguishes a known capture of zero from an unbound read. Each explicit overwrite in the supported sequence yields its own capture path and identity.

The native action holds the original expressions. The application evidence records the capture path and checkpoint, referenced subject, any exact target requirement or collection stage, and relevant prerequisites. All direct consumers of a shared slot version point to the same capture. The evidence retains Unknown bounds when the subject and checkpoint are understood but the value depends on state. A later consumer reads the number at its own execution checkpoint and does not rerun the expression that produced it.

The supported unit is one ordered composite sequence, including a sequence wholly inside an observed structural branch. A nested sequence, uncertain output, iteration, reflexive or delayed continuation cannot supply a numeric relationship to a later sibling. Branch assumptions are retained. The exact result after a branch join remains unresolved. Numeric relationships are available through existing action evidence and full reports. Objective decisions do not use these records to refresh positive potential, resolve other prerequisites, or establish a successful operation.

### Collection inputs

The Funeral reads the first card from the result of the greatest-mana-value filter. That filter retains ties in native order. It operates on the native movement result and the store reads zero for empty membership. The original chosen targets are a different stage. Native movement can report redirected arrivals in its result, so the application retains the gap between native stored membership and confirmed exile. Stinging Study reads the single selected member of the gathered commander pool. Its capture does not assert the existence of a qualifying commander, the player's selection, or success of either consuming operation.

[Frozen source requirements](../src/test/resources/regression/action-local-quantity-sources.json)

## Reproduction

Run `python scripts/census-action-local-quantities.py <Kenrith predefined death report JSON> <census JSON>` on the same effective catalog. The census deduplicates native declaration paths across retained action trees, and counts emitted capture identities and paths separately.
