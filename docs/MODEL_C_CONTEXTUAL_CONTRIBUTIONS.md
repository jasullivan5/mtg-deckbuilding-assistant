# Contextual evaluation from mechanical bindings

The two producer spells behaved as their mechanical facts predict when they resolved. Hordeling Outburst still produced fewer tokens overall in both batches because it was cast less often and first resolved later. Native attribution also separated the token producer's combat contribution from the presence and effect of Impact Tremors. The [hypotheses](evidence/model-c/contextual-contribution-hypotheses.md) and [measurement receipt](evidence/model-c/contextual-contribution-measurements.json) retain the comparison and its provenance.

## What is measured

The Model B creature-token and noncombat player-damage queries identify the exact Model A creation facts and damage declaration. Both producers match a fixed creature-token effect under the caster's control. Impact Tremors matches a controlled creature-entry trigger with a fixed untargeted damage effect on each opponent. The scoped profile records the native declarations, conditions, paths and quantities. Commander eligibility scopes the queries under Krenko, Mob Boss. The gameplay starts use ordinary two-seat research populations with duplicates, seven opening cards, 20 life and no mulligans. [Attachment prerequisite precedent](ATTACHMENT_CONTEXT.md) · [Earlier token transfer](MODEL_C_CARD_TRANSFER.md)

The analyzer reuses the contribution-chain and activation-origin reader used in the transfer and sacrifice studies. It reads verified native replays. A game-level affordable offer marks availability. A physical spell ID links commitment and mana expenditure to an isolated native resolution. Entry events establish the physical token batch. For each matching standing consumer, the analysis requires a corresponding count of distinct native trigger IDs, then isolates those IDs at resolution and checks the linked amount, target and source. Simultaneous entries leave each individual token-to-trigger pairing unresolved. Combat damage links through the originating token ID up to its first departure. A linked event on the loss transaction establishes participation in closing. It leaves counterfactual necessity and the incremental effect of other cards unresolved.

A cast can produce with no payoff on the battlefield, a trigger can stay unresolved at the boundary, or overlapping resolutions can leave attribution ambiguous. An explicit native counter or fizzle supplies separate interruption evidence. A prepared split kept Tremors present and used the same paid Dragon Fodder cast in both arms. Passing let the spell produce two tokens and two triggers. Counterspell stopped the spell before either event while preserving the earlier two-mana payment.

## Comparison

The focal decks use 15 Mountains, one Evolving Wilds, two Mogg Fanatics, two Spark Elementals, one Goblin Arsonist and one Goblin Piker. Three producer and three payoff slots vary. The [established red opponent](evidence/model-c/interaction-populations.json) stays fixed. All cells use independent unframed EXTENDED gameplay through 26 player turns, 1,250 submissions or a native stop. Seed indices match across cells, with each deck initialized separately. The 24-start pilot exposed both chains and supported two 16-start batches per cell. Cell order reverses in batch B.

| Configuration | Starts offered / cast | Mana / casts | Tokens | Linked entry damage | Linked token combat damage | Native opponent losses |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Dragon Fodder + Impact Tremors | 30 / 27 | 98 / 49 | 98 | 60 | 59 | 3 |
| Hordeling Outburst + Impact Tremors | 28 / 20 | 84 / 28 | 84 | 51 | 60 | 2 |
| Dragon Fodder + Goblin Oriflamme | 30 / 28 | 94 / 47 | 94 | 0 | 107 | 2 |

- **Availability and realization.** Eight Outburst histories had an affordable offer and never cast it. Fodder and Tremors had three such histories. Among starts with production, average first production was at turns 14.91 / 15.56 for Outburst and 12.15 / 13.57 for Fodder with Tremors. Every paid main cast reached its fixed token count. The counts describe assembly and use under the sampler.
- **Complementary capabilities.** Fifteen Outburst and 26 Fodder casts produced tokens with no Tremors present. Outburst's linked entry damage was 24 versus Fodder's 20 in A and 27 versus 40 in B. All Tremors damage from all sources of creature entry was 91 and 109 respectively across both batches. The exact producer links explain which portion came from the three substituted slots and when multiple consumers multiplied one production event.
- **Conversion and broader outcomes.** The Oriflamme configuration showed more attributable combat damage from Fodder tokens in both batches. Total logged damage to the opponent was 226, compared with 291 for Fodder and Tremors and 256 for Outburst and Tremors. That aggregate includes other sources and can include self-directed damage. Isolating Oriflamme's incremental effect would require a matched intervention. A produced token participated in all seven observed opponent loss transactions. There were three focal terminal losses, 75 horizon stops and 11 unsupported combat damage decisions. The horizon and terminal samples have different denominators, and the small closing counts leave comparative deck effectiveness unresolved.

### Replayable examples

- **271003 / 281003, Outburst and Tremors.** Spell `e20` spent three mana at submission 349. Its resolution at 351 produced `e61–e63`. Tremors `e25` and `e2` each queued three distinct triggers and dealt one damage per trigger across submissions 354–364. The tokens yielded no observed opponent combat damage from this batch, and the game reached the horizon at 14–14.
- **272011 / 282011, paired configurations.** Fodder `e15` created `e61/e62` on submission 384 in each separately initialized history. In the Oriflamme configuration that batch queued no entry payoff and `e62` dealt four damage in the opponent-loss transaction at 721. With Tremors it supplied two earlier entry damage and `e62` dealt one in the loss transaction at 727. A later Fodder in the Tremors game supplied six entry damage and no linked combat damage before that loss. Aggregate life and win counts do not distinguish these routes.
- **272000 / 282000, Outburst and Tremors.** Two casts before Tremors was present contributed two one-damage token hits on the same opponent-loss transaction at 623. The intended chain never formed for those two batches. The production still contributed to closing.

## Zurgo boundary and experimental retention

The PR #120 start `261021/271021` replayed its rejection at submission 514. The native offer had a valid Zurgo blocker and listed a 1-power Raging Goblin and a 2-power Goblin Piker as attackers relevant to the defending seat. The sampler formed a pair with Piker from those two flat lists. In the prepared mixed-power control, native processing accepted Zurgo against Raging Goblin and rejected the Piker assignment with no state changes or events. The lightweight action validator passed the attempted assignment before the combat handler rejected it during execution. This establishes an application completion assumption about the affordance, with native pair legality enforced. The existing surface does not expose all legal pairs and complete block declarations can have collective constraints. This study preserves the rejection and the reference sampling behavior. [PR #120 evidence](MODEL_C_MECHANICALLY_INFORMED_ALLOCATION.md)

The reusable transfer linker remains shared and the new reader is retrospective and opt-in. The earlier guided allocation stays isolated and available for reproducibility. The reused history did not require a replacement or cleanup. The working-model guidance now names evaluation uses for Models A and B and recognizes current sampling as sufficient until a concrete evaluation bottleneck appears. AGENTS records how to retain useful experimental implementation while keeping unadopted strategies isolated.

## Reproduction and next work

Verified application main `e320787341c81811c86c397eaa5f661d60bb0f92`, measured installed source `f7824ea5a94631aa553c3809da87b42188f79cb6`, clean Argentum `0d00b3dbaae99eba0cdc6cff3278499e693ddd13`. The pilot package recorded the main baseline with a dirty suffix during test preparation. Production gameplay and discovery source are identical across the pilot and main application packages. Use Temurin 25 and run from the application root. Use a fresh output directory or retain the prior raw files before rerunning.

~~~powershell
$env:MODEL_C_CONTEXT_PROFILE='1'
.\dev.ps1 installDist --offline ':assistant:test' --tests '*ContextualContributionTest' --tests '*NativeGameplayTest' --tests '*MechanicalAllocationTest'
Remove-Item Env:MODEL_C_CONTEXT_PROFILE

.\docs\evidence\model-c\measure-contextual-contributions.ps1 -Phase pilot
.\docs\evidence\model-c\measure-contextual-contributions.ps1 -Phase matrix
node docs/evidence/model-c/inspect-contextual-contributions.cjs generated/model-c-contextual all
~~~

Main gameplay and verified replay used 64,590 native submissions in 82.50 seconds inside the run windows, including 30.62 seconds of replay. Shared catalog load took 22.07 seconds. The 96 main raw traces and reports occupied 60.56 MB. The interpreter processed both pilot and main receipts in under one second on this machine and produced a 128 KB compact receipt. Host was Windows build 26300, Temurin 25.0.4.1+1-LTS, four visible JVM processors and a 1 GiB CLI heap cap.

The initial focused run passed 24 tests, including scoped discovery, native gameplay references and both Zurgo controls. The interruption and analyzer follow-up at `be9b399d8e0f14123b0bae9f7733c6f7b30be86f` followed with all four focused scenario tests passing. All 24 pilot and 96 main traces verified native replay. The compact receipt regenerated byte for byte, and the historical linker produced identical output on the locally retained transfer inputs. The full application, catalog-wide unchanged-pool and browser gates were outside this research change.

- **Model A.** Seek native event metadata that fills the missing token-to-trigger binding for simultaneous entries. Retain the documented native pair-offer boundary for any future blocker completion work.
- **Model B.** Reuse the existing operation and condition bindings in another narrow evaluation when they describe the same mechanical relationship. Keep structural matches separate from the measured opportunity to use them.
- **Model C.** Apply the same attribution method to a bounded resource-selection example, such as the existing sacrifice outlet and death payoff, and use a matched interruption only where it distinguishes causes. The current sampling yielded enough data to answer the contribution questions in this workload.
