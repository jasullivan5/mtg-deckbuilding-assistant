# Reusable subject constraints

Open **Discover → Compose objectives** and choose a counter, characteristic, or keyword objective. **Narrow the recipient** accepts Any, Artifact, or Nonartifact and Any, Token, or Nontoken. The preview includes both selections. The counter recipient type **Artifact** continues to include artifacts of any permanent type. Its narrower control specifies token status. Select **Creature** and set artifact status separately for an artifact creature.

The schema-version-1 request accepts an optional `subject` with `artifact` and `token` enums. For example, a controlled creature haste grant can use `{"type":"keywords","capability":"HASTE","subject":{"artifact":"ARTIFACT","token":"TOKEN"}}`. Each omitted field defaults to `ANY`. Explicit unrestricted defaults produce the existing canonical key and serialize the same way as omitted defaults. The counter artifact recipient already implies artifact status. An explicit artifact restriction there has the same key, and a nonartifact restriction there is rejected.

A single registered token template or printed permanent must satisfy the combined native and requested constraints under one owner/controller assignment. The witness establishes conditional compatibility. The player still needs a qualifying object in the actual game. A source-relative path uses evidence for its own source. The printed form can witness a nontoken source where its type is known. Unsupported copies and changes to projected types retain uncertainty. Counter replacements still require a separate qualifying placement, and temporary modifiers still require the requested duration.

## Source-backed controls

- **Bitter Reunion** can grant haste to artifact creatures and artifact creature tokens. Its own printed type is enchantment. **Goblin Chieftain** retains its Goblin filter and source exclusion when matched against artifact creatures.
- **Giant Growth** can temporarily increase an artifact creature's toughness. **Travel Preparations** retains its chosen-target requirements. **Steel Overseer** retains its controlled artifact creature restriction and per-recipient quantity.
- **Sandstorm Salvager** and **Kaya, Geist Hunter** qualify for creature token placement. Their token-specific placement cannot qualify through a nontoken witness. **Abzan Ascendancy** retains its group iteration and **Hardened Scales** retains its independent pending-placement requirement.
- **Doubling Season** can modify a separate charge-counter placement from an effect on a qualifying artifact token. **Necrogen Censer** has its own entry placement on the source and supplies no confirmed token-copy route.
- **Animating Faerie** remains unresolved when a negative creature selector and a subsequent animation leave the later creature type unproved by this bounded matcher. An adversarial native-filter test keeps an opponent's creature branch separate from a controlled noncreature artifact branch.

Native expectations and revision-bound observations are retained in the [earlier construction experiment](REUSABLE_OBJECTIVE_CONSTRUCTION.md), [counter consolidation](SHARED_COUNTER_PLACEMENT.md), and [configured objective controls](CONFIGURED_OBJECTIVES.md). The new work constrains those mechanical relationships at query time.
