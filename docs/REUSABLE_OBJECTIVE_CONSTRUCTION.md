# Reusable objective construction

## Frozen control cohort

Application baseline `dd62f77b438afe319a663b8acdf3384de39e6876` and Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. The existing regression fixtures below pin Oracle text, printing identity, native source paths and SHA-256 hashes. This experiment reuses those source requirements and prior native observations.

| Existing source fixture | Controls and expected distinctions |
| --- | --- |
| `characteristic-state-sources.json` | Rampaging Baloths has a 4/4 token route. Raise the Alarm creates 1/1s, and Hunted Horror creates qualifying-sized tokens for an opponent. Reanimate can move a qualifying entrant. Bloodghast's self-return does not witness power 4. Craw Wurm's printed power alone is outside focused admission. Flamewake Phoenix requires an existing qualifying creature. Garruk's Uprising also has an entering-creature route, while Garruk's Packleader checks a weaker minimum. |
| `stat-modification-sources.json` | Giant Growth has a fixed temporary toughness increase compatible with an artifact creature. Castle Embereth increases power only. Might of the Masses can increase power, but its dynamic increment leaves the crossing unresolved. Steel Overseer has a group placement; its identical native path should allow comparison of legacy placement context, modern group context, and a threshold witness. |
| `characteristic-modification-sources.json` | Hardened Scales requires a separate placement. Travel Preparations is a held-out direct-placement control. |
| `configured-keyword-sources.json` | Levitation grants flying. Winged Sliver is a held-out restricted ongoing grant. Goblin Chieftain's ongoing haste grant has a Goblin restriction and excludes the source. Its printed haste is independent. |
| `native-keyword-operation-sources.json` | Bitter Reunion can grant haste to controlled artifact creatures. Quick Draw's unresolved recipient cannot become a supported grant through a broader constraint. |

## Representation and scope

A question selects one or more mechanical routes. Each route applies an ordered conjunction of predicates to one existing native pathway. Alternatives can qualify independently. The pathway carries the physical card, face, action, exact instruction and native evidence, together with the original prerequisites. At card level, a supported route yields MATCH, otherwise an unresolved route yields UNKNOWN. Known incompatibility requires evaluated routes, and an empty set is UNEXAMINED.

The [prototype](../src/test/kotlin/discovery/ObjectiveConstruction.kt) reuses the native fact compatibility check for token creation, the bounded battlefield recipient witness for placements, modifiers, keyword changes and dependencies, and the existing signed-amount evidence for stat increases. A token threshold checks the same template as the creation predicate. The artifact constraint extends the native filter in the same recipient witness search. Adding artifact or power as a separate card-level selector would permit different subjects to satisfy one question.

| Question | Route and shared constraints | Policy specific to the relationship |
| --- | --- | --- |
| Create creatures under my control | Creation, controlled creature, positive quantity | Creature status and controller refer to the token entering the battlefield |
| Place +1/+1 counters on my creatures | Direct placement, controlled creature, positive quantity | An independent placement modifier has its own route; it does not initiate placement |
| Increase my creatures' power | Positive power modifier, +1/+1 placement, or a qualifying placement modifier | A modifier must increase a separate qualifying placement; counters have neither turn nor static-effect duration |
| Grant flying to my creatures | Exact grant, controlled creature, supported duration | A grant requires a keyword instruction; intrinsic flying supplies no grant pathway |
| Contribute to controlling a creature with power 4+ | Viable fixed token, qualifying entrant, or bounded crossing | Arrival requires the original creature card; crossing requires a below-threshold example eligible for that same increase |
| Depend on controlling a creature with power 4+ | Controlled-creature subject, native minimum at least 4 | Timing and subject determine whether the prerequisite is a current creature or the entering creature |

The specialized adapter for replacement effects reuses production's bounded positive-contribution checks. The arrival adapter independently evaluates the existing direct-movement facts and correlates the entrant with a characteristic witness. Existing and entering-creature dependency routes retain their native condition and checkpoint. These adapters account for most of the prototype's complexity.

### New executable questions

- **Create a creature token with base power 4+.** Combine the ordinary creation predicates with the fixed template-power check used by state establishment. The question concerns creation, so it does not add the state objective's viable base toughness requirement.
- **Grant haste to artifact creatures I control.** Use the keyword predicate with haste and add the artifact constraint to the creature recipient witness. Bitter Reunion and Goblin Chieftain illustrate unrestricted creature and restricted Goblin grants.
- **Increase the toughness of artifact creatures I control until end of turn.** Combine the same artifact constraint with a toughness increase and turn duration. Giant Growth qualifies through its selected recipient. A static bonus or counter placement supplies no turn-limited path.

The three additions are query declarations using the same clause and route adapters. No additional native relationships or objective evaluators were needed. The constraints rely on the extractor's existing supported shapes. In particular, dynamic token characteristics, unsupported target filters and an unknown starting value can leave a result unresolved.

## Reproduction

Use JDK 25 and the clean sibling Argentum checkout. Run `.\dev.ps1 test --tests '*ObjectiveConstructionTest'` for the source-cohort and correlation checks. The catalog runner is opt-in. Create an init script with the following content and pass its absolute path via `--init-script` to `.\dev.ps1 test --tests '*ObjectiveConstructionCatalogTest'`.

```groovy
gradle.projectsEvaluated {
    gradle.rootProject.findProject(':assistant')?.tasks?.named('test') {
        maxHeapSize = '1g'
        systemProperty('objectiveConstructionOutput',
            new File(project.projectDir, 'generated/objective-construction/catalog.txt').absolutePath)
    }
}
```

The runner batches eligible nonbasic physical cards, records the population fingerprint, and compares the study with the six production configurations using their extraction options. It compares verdicts per card and native pathway, selected policy decisions, native declarations, prerequisite coverage, and source references. It records four-pass extraction time, the prototype's route adaptation and evaluation time, and evaluation plus report projection for production. These measurements describe the experiment. They do not estimate a production speedup. Heap is sampled between queries and the test JVM asserts a 1 GiB maximum.
