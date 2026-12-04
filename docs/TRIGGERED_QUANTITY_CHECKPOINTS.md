# Triggered quantity and evaluation checkpoints

The same native amount can mean a measurement of an object at resolution, a value from its previous battlefield visit, or a value already fixed by the triggering event. The shared trigger outcome now retains that relationship beside its existing native expression, effect path, recipient, and branch evidence.

## Baseline and scope

The application baseline was `48708ba6c6d29349553ac271522c03764fd77b7b` and the maintained engine was `0878d800edbec56f0c82dac080ae4fec32816b5f`. The census used the Kenrith pool of 20,143 eligible physical definitions. In retained native action trees it counted 13,450 nonfixed expression paths on 3,665 cards across 7,912 actions. Existing outcome extraction exposed 607 dynamic nonmovement operation relationships on 548 cards. The broad native-tree count includes branches, filters, conditions, and related declarations already available in those trees. The narrower outcome census counts consuming effects. A derived collection movement count is measured separately by the prior collection census.

The baseline exposed 33 source-power outcomes and 61 outcomes reading captured damage. Both families reached several operation types. For comparison, count-based token and draw checks already accepted some state-dependent counts while comparable life, damage, and counter quantities remained unresolved. State counts, stored collection variables, arithmetic, costs, and nontriggered scopes are deferred. [Frozen source cohort](../src/test/resources/regression/dynamic-quantity-sources.json)

## Evaluation semantics

- A source's or triggering creature's power or toughness can be projected at resolution while the exact object remains on the battlefield. For a supported departure trigger, the relevant characteristic belongs to the departing object. A valid last-known snapshot keeps the original generation. A later permanent with the same entity ID cannot substitute its characteristics.
- A direct damage, life-change, or counter-placement capture is assigned by the native event. Supported matched event shapes supply a strictly positive lower bound. The exact integer remains event-specific. Aggregated damage, batched life loss, and per-counter or batch placements stay outside that proof.
- An interpreted power or toughness reference still has unresolved signed potential as a structural relationship. The application records neither printed stats as observed values nor guaranteed positive outcomes. The consuming native effect retains the rules for zero, negative, prevented, or otherwise unperformed operations.
- A concrete observation reads the existing exact trigger at the top of a supplied native stack when its direct operation and declaration match. It checks the same current object or a matching snapshot. A sampled amount stays separate from target legality and from a successfully delivered effect. Unsequenced, nested and synthesized contexts retain their structural evidence and require separate execution evidence.

The application reuses one interpreter for triggered draw, token creation, counter placement, damage, life change, and sacrifice counts. Historical predefined policy continues to use the established quantity decision. Shared and configured event queries can consume the new proven bound, while target, controller, event, and branch decisions remain independent.

## Reproduction

Run `python scripts/census-triggered-quantities.py <installed Kenrith Discover JSON> <engine mtg-sdk/src/main/kotlin/com/wingedsheep/sdk/scripting/values/DynamicAmount.kt> <receipt JSON>` against the same effective populations. The script counts serialized native SDK quantity nodes and existing projected outcome relationships separately.
