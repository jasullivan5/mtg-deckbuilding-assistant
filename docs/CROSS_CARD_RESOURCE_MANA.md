# Cross-card resource production and mana payment

The resource report links an existing token creation fact to the independently registered Treasure template and a selected consumer's printed cost. Its structural verdict concerns a single possible contribution. For example, a black choice can contribute one unit to `{B}{B}`, which still requires a second unit. An additional sacrifice remains a separate obligation. [Frozen native definitions and source requirements](../src/test/resources/regression/resource-mana-sources.json) · [Wizards' Treasure rules update](https://magic.wizards.com/en/news/announcements/edge-eternities-update-bulletin)

```powershell
mtg-assistant research resource-chain --producer 'Pitiless Plunderer' --consumer 'Sign in Blood' --color BLACK --output chain.json
mtg-assistant research resource-mana-census --output census.json
```

The observation path reuses the already verified death payment, trigger and resolution. For a supported direct creation instruction it records the new token's battlefield generation, controller and owner. A subsequent native ability proves the tap, sacrifice and departure, followed by mana resolution and the colored pool addition. A resulting unit tag is separate evidence. The token's entity ID is associated with its earlier generation through that activation.

The later ordinary cast has separate acceptance, pool-spending and source-attribution evidence. An exact claim requires a matched color and quantity delta, a fully tagged bucket for each spent color, agreement with the native cast's recorded source IDs, and a unique earlier production witness for each contributing Treasure. The before/after pool snapshots are native records. Any later spell outcome depends on its own resolution.

The baseline is application `e8481c449d154de320544b31595eb1f234f5d631` with clean sibling Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. The structural census covers compiled creation facts, printed spell costs and standalone activated mana costs. Observed payments use explicit ordinary `FromPool` casts. Compound activated costs, context-dependent effective costs, restricted mana, source aggregation without a consistent tagged delta and attribution across mana-emptying boundaries remain outside this observed family.
