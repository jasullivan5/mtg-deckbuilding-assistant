# Triggered outcomes and recipients

This Card Integration increment connects existing native effects to the triggering ability's exact event, recipient and operation path. In Explorer, choose **Discover → Compose objectives → Configure creature deaths**, select **Responds when qualifying creatures die**, and inspect Black Market or Fear of Lost Teeth. Original objective evidence shows the native declaration and its prerequisites.

## Baseline and scope

Application main was `2f70dc022c1519f844ef8985fc96caf834efd6e0`. The maintained sibling engine was clean at `0878d800edbec56f0c82dac080ae4fec32816b5f`. The installed baseline evaluated 20,137 Kenrith-eligible nonbasic cards. Its any-creature response component had 1,287 rows, including 258 matches on 228 cards, 994 unresolved rows, and 35 incompatible rows.

The native-path census distinguished opaque root containers from their individual instructions. It found 89 unresolved rows diagnosed at a native fixed counter-placement node, 73 at a zone movement, 32 unresolved bound-variable receiver rows, 38 unresolved entity-property amounts, and 46 rows with trigger guards. These categories overlap. The 199 Composite and 97 Gated placeholders count native enclosing paths. They do not establish what their child instructions do. Selected work reuses placement already measured in counter discovery and addresses native player bindings. Movement, group and attachment recipients, generalized quantity evaluation and continuations remain separate research.

## Interpretation

- A direct native controller-of-triggering-object reference can bind battlefield entry or departure. Entry reads the recipient object's controller at resolution, with the engine's last-known fallback if it left. Departure uses last-known battlefield control. The owner reference is distinct and can bind the card entering a graveyard or the object leaving the battlefield. The proof depends on the native event object. A later visit cannot establish the earlier controller. This bounded interpretation does not generalize to unrelated events or the distinct controller reference in the native player-reference resolver.
- A single unchanged native target declaration can permit a player alternative. For example, Fear of Lost Teeth can damage a legal chosen player. The same instruction may instead damage a creature. Its life gain is a separate operation. A dynamic source-power amount, such as Fireblade Charger's, still has unresolved positive potential.
- Fixed and bounded native counter amounts link the existing placement model to a triggered outcome for the original surviving battlefield source or a single chosen battlefield permanent. The exact counter type, amount, requirements and native path stay available. An original source already in another zone cannot receive the battlefield placement. Unknown membership, guard, prior motion and target binding stay visible.

The source cohort freezes 14 Oracle records, native printing coordinates and source hashes before the production interpretation. Native observations and structural verdicts cover different claims. [Source cohort](../src/test/resources/regression/triggered-outcome-recipient-sources.json)

## Native observations

| Control | Observed result |
| --- | --- |
| Archfiend of the Dross | The borrowed creature died under the sacrifice player's control and went to its owner's graveyard. When the owner controlled the Archfiend, the sacrifice player lost 2 life. When the sacrifice player controlled the Archfiend, the same death did not trigger it. |
| Bloodchief Ascension | With three quest counters, the borrowed creature's owner lost 2 and the trigger controller gained 2 after accepting the choice. With no quest counters, neither happened. The structural guard remains unresolved. |
| Blood Seeker | Accepting the opposing entry trigger reduced the entrant controller's life by 1. Declining left both totals unchanged. A native control change before resolution shifted the loss to the entrant's new controller. |
| Fear of Lost Teeth | The player-target branch reduced the opponent's life by 1. The creature-target branch left that player's life unchanged. Both successful resolutions gained 1 life for the ability controller. |
| Unruly Mob | The surviving source gained one +1/+1 counter after another controlled creature died. Blinking the source in response returned a different object generation and the previously queued trigger placed no counter on it. |

Black Market is an example without another qualifying death-response outcome. The new row places a charge counter on the surviving source. Its later main-phase mana ability remains a separate action. Luminarch Aspirant demonstrates the same placement model on a combat-step trigger with a chosen creature. Cordial Vampire's iteration, Blade of the Bloodchief's attachment and conditional branches, and Fireblade Charger's source-power positivity remain UNKNOWN in their respective dimensions.

## Configured discovery

On the same 20,137 Kenrith-eligible nonbasic cards, any-creature response increased from **228 to 284 matching cards** and **258 to 316 matching rows**. The 58 additional matching rows comprise 44 counter placements and 14 player-damage outcomes. The same 1,105 action identities were examined. Exact action-path pairs increased from 1,268 to 1,302 as previously opaque enclosing nodes gained individual outcome evidence. At the path level, 52 unresolved paths became matching and six new child paths matched. The unresolved response row count fell from 994 to 950. Some older placeholder paths were removed in favor of exact child outcomes, including children that remain unresolved.

The any-creature all-mode population increased from 3,052 to 3,101 matching cards. The response gain is larger than the all-mode gain because some responders already qualified through generation or supply. Archfiend of the Dross retains its opponent-controlled death restriction and stays incompatible with the configured own-creature event even though the affected player is now understood.
