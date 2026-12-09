# Configured focused objectives

Launch the Explorer with `.\scripts\explorer.ps1` and open **Discover → Compose objectives**. Select a Commander. In a focused component, choose a configured objective such as **Configure power or toughness modification**, select the subject properties, then assign an Include, Require or Exclude role. Select a result and open **Original objective evidence** for the specific action, branch, configuration, decisions and prerequisites.

In counter placement, power or toughness modification, and keyword modification, open **Narrow the recipient** to choose artifact and token status. Both choices describe the same object affected by the ability. **Recipient type → Artifact** still includes any artifact, including artifact creatures. To ask for artifact creatures, choose **Creature** as the recipient type and **Artifact** as its status. A printed Artifact attribute in a separate composition component describes the contributing card. [Subject constraints and examples](SUBJECT_CONSTRAINTS.md)

| Family | Subject properties | Contributions |
| --- | --- | --- |
| Token creation | Any supported token, Creature or Artifact. Any subtype, Treasure or Zombie. Tokens enter under your control. | Supported creation on an individual token variant. A trigger or choice stays part of its prerequisites. |
| Counter placement | +1/+1 or charge counters. Creature or Artifact recipient under your control. | Direct placement and changes to a separate impending placement. Placement on entry stays distinct from instruction or replacement timing. |
| Power or toughness modification | Power or toughness. Increase or decrease. Your creatures, opposing creatures, or either. Any supported duration, until end of turn, or ongoing. | Direct modifiers, fixed static modifiers, qualifying stat counter placements, and increases to a separate qualifying +1/+1 counter placement. |
| Creature keyword modification | Specific battlefield keyword. Grant or remove. Your creatures, opposing creatures, or either. Any supported duration, until end of turn, or ongoing. | Changes from resolving instructions and bounded static abilities. |
| Creature characteristic state | A creature you control with power or toughness at least 1–12. | A pathway that can reach the threshold, a mechanic that requires it, or either. |

## Direct mana production

Choose **Configure mana production** in Compose objectives. Set the mana type and the minimum number of units from one operation. The default matches positive output for you. A color-specific minimum applies to that color within the same native choice. Compose can combine the result with printed attributes, Treasure creation, or another focused objective. [Mana production](MANA_PRODUCTION.md)

## Card draw and life gain

Choose **Configure card draw** or **Configure life gain**. The minimum applies to one direct instruction and one eligible recipient. A qualifying instruction can affect you as the acting player, the ability controller, a legal choice of player, or a member of an explicitly supported all-player effect. Separate draws, gains, costs and other effects are shown independently. [Card draw and life gain](PLAYER_EVENT_OBJECTIVES.md)

## Noncombat damage and explicit life loss

Choose **Configure noncombat opponent damage** or **Configure explicit opponent life loss**. Set a minimum from one instruction affecting one opponent. The damage result retains the actual native source, including a bounded selected permanent. A life-loss result requires a native explicit loss instruction. [Opponent damage and life loss](OPPONENT_PLAYER_EVENTS.md)

## Try these searches

1. Include Treasure and Require Creature token creation. **Magma Opus** can qualify through the activation that creates Treasure and the spell that creates an Elemental. Selecting Creature and Treasure inside a single component instead rejects both paths because neither token meets both properties.
2. Include charge counters on artifacts. **Necrogen Censer** places two charge counters on entry. **Astral Cornucopia** retains an unresolved native CastX amount. **Doubling Season** doubles a separate qualifying placement caused by an effect. **Winding Constrictor** retains the independent player-counter declaration.
3. Include artifact token creation and Require the printed Artifact attribute. **Pirate's Pillage** creates Treasure but its printed card is a sorcery. **Solemn Simulacrum** supplies the printed attribute and has no emitted token-generation path.
4. Include Zombie creature tokens. **Doomed Dissenter** qualifies and **Doomed Traveler** creates a Spirit. Switch to a broader artifact objective and inspect the unresolved copy path on **Scute Swarm**.

5. Include an increase to your creatures' power. **Giant Growth** supplies a temporary bonus, **Goblin Chieftain** supplies an ongoing bonus for other Goblins you control, and **Hardened Scales** adds to a separate counter placement. To find cards with both a power contribution and a counter pathway, make counter placement a Require component. Each component can use a different ability.

6. Include flying grants and add a power-increase Include. **Mighty Leap** can contribute through separate instructions. Switch to opposing hexproof removal to inspect **Shadowspear** and the prerequisite that the permanent already have hexproof.

7. Choose the creature state editor for power 4+. Remove **Depends on the state** to look for threshold-reaching routes like **Rampaging Baloths**. Select only **Depends on the state** to see abilities like **Flamewake Phoenix** and the separate check at each native checkpoint.

## Subject binding and evidence

The creature state configuration uses `{"type":"creature-state","characteristic":"POWER","threshold":4,"modes":["CONTRIBUTES","DEPENDS"]}`. These values are the defaults. The comparison is at least, and the subject is one creature you control. A stricter native minimum can imply the selected state. A weaker native minimum cannot establish that dependency. The selected modes are alternatives. Use two components to require both. [Creature state results and verification](CONFIGURED_CREATURE_STATES.md)

The keyword component uses `{"type":"keywords","capability":"FLYING","modification":"GRANT","recipient":"CONTROLLED","duration":"ANY"}`. These values are the defaults. The capability list uses exact supported native keyword identities. Creature control and restrictions, keyword, direction, and duration must agree on one pathway. Ongoing results come from supported static abilities. Inspect exact action paths and conditions in **Original objective evidence**. [Keyword configuration results and verification](CONFIGURED_KEYWORD_OBJECTIVES.md)

The characteristic configuration uses `{"type":"characteristics","characteristic":"POWER","direction":"INCREASE","recipient":"CONTROLLED","duration":"ANY"}`. These values are the defaults. Within this component the selected characteristic, direction, recipient and duration apply to one contribution. A printed creature witnessing a known native filter establishes a possible recipient. The actual creature, controller, conditions and timing must still qualify in play. Counters qualify for **Any supported duration** and can remain on an object across turns. They have no duration of their own. [Characteristic modification results and verification](CHARACTERISTIC_MODIFICATION_OBJECTIVES.md)

Choose **Configure creature deaths** to investigate a creature you control moving from the battlefield to the graveyard. Select any creature, a creature token, or a nontoken creature. The three contribution modes are selected by default. Each selected mode can qualify a card by itself. For both a cause and a response, use two focused components and make the response a **Require**. Those components evaluate independent abilities or operations.

- **Causes qualifying creatures to die** uses supported sacrifice, destruction and other direct graveyard movements. Go for the Throat can affect your own nonartifact creature. Actual destruction and graveyard arrival depend on the game state.
- **Responds when qualifying creatures die** follows the native triggered ability and each supported outcome. Grim Haruspex requires another nontoken creature you control. Zulaport Cutthroat retains separate life-loss and life-gain outcomes on the same trigger.
- **Supplies or replenishes qualifying creatures** uses creature-token creation, original self-return, and bounded direct reanimation. Doomed Dissenter can respond to its own death and supply a creature token with the same ability. A future death of that token has its own prerequisites.

The version 1 configured component takes `{"type":"deaths","token":"NONTOKEN","modes":["GENERATES","RESPONDS"]}` as its configuration. `token` defaults to `ANY`. Omitted modes default to all three. Mode order does not change objective identity. The predefined death objective retains its specialized policy and independent identity.

The same Kotlin composition service owns evaluation for the Explorer and CLI. The typed configuration adds a component form to the existing version 1 contract. Its canonical key identifies the family and parameters. The two exact predefined equivalents share their predefined IDs for duplicate detection. Independent objectives keep distinct component indices, while the same-type and subtype checks within a token component use one native creation variant.

The walker supplies native card types and subtypes for explicit token effects and registered predefined templates. An artifact creature contributes to both type queries. A selected creature subtype or copied characteristic can remain unknown, with known native overrides retained. Subject predicates read typed native characteristics. Charge and +1/+1 counter queries share existing placement and modifier records. Artifact matching keeps one recipient and its controller through each supported native branch, including artifact creatures. A controlled recipient and the player who places the counters remain separate.

The extension adds queryable properties to already traversed mechanics. Traversal coverage, native definitions, execution evidence and qualification are carried over. Token modifiers, unsupported creation nodes, loosely bound recipient predicates and unknown quantities or guards remain outside confirmed coverage. **UNKNOWN** reflects a retained unresolved pathway. **UNEXAMINED** means the query emitted no relevant pathway.

## Catalog results

Kenrith evaluated **20,137 eligible nonbasic physical roots** out of 21,699 integrated roots. The token queries evaluated 2,520 distinct authored creation paths across 2,433 actions. The counter queries evaluated 2,549 placement or modifier paths across 2,466 actions. Counts describe the interpreted population at the tested revisions.

| Subject | Matching cards | Matching paths | Incompatible paths | Unresolved paths | Unexamined cards | Placement / modifier paths |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Any supported token | 1,935 | 2,111 | 28 | 381 | 17,863 | — |
| Creature token | 1,526 | 1,636 | 565 | 319 | 17,863 | — |
| Artifact token | 558 | 601 | 1,630 | 289 | 17,863 | — |
| Treasure token | 183 | 191 | 2,086 | 243 | 17,863 | — |
| Zombie creature token | 95 | 100 | 2,200 | 220 | 17,863 | — |
| +1/+1 on creatures | 819 | 861 | 801 | 887 | 17,891 | 845 / 16 |
| +1/+1 on artifacts | 375 | 396 | 1,577 | 576 | 17,891 | 381 / 15 |
| Charge on artifacts | 29 | 33 | 2,480 | 36 | 17,891 | 27 / 6 |

Confirmed Treasure creation was a subset of artifact-token creation, which was a subset of supported any-token creation. Zombie creature paths also stayed within the creature results. The same-token Creature-and-Treasure question found no confirmed match and retained its unresolved variants. Separate components for Treasure and Creature found 15 cards. The Treasure-or-charge union found 212, and requiring printed Artifact of artifact-token producers found 82. Krenko had 4,306 eligible nonbasic roots and 101 matches for the same Treasure-or-charge union. The color restriction excluded Pitiless Plunderer.

Remaining diagnostic records include 71 Amass nodes, five chosen-permanent copy nodes, four chosen-counter-kind nodes and 77 collection-counter nodes in the same eligible population. The receipt preserves the native-type counts, including partial entries that can overlap with evaluated paths. [Equivalence and diagnostic counts](evidence/configured-objective-verification.json)

The frozen controls bind authored source paths, normalized native hashes and retained Oracle source records. Walking Ballista's native counter instructions remain useful structurally, while its unresolved identity keeps it outside this effective catalog population. Power Conduit retains separate option paths and an unresolved modal context. The initial Astral Cornucopia hypothesis did not match the existing positive-amount predicate. The fixed Necrogen Censer control was added from a separate source review. [Frozen control cohort](../src/test/resources/regression/configured-objective-sources.json)

## Request and verification

Save this version 1 request and pass it to `mtg-assistant research compose --request expression.json --output composition.json`. Add `--card "Magma Opus"` for detailed evidence on that card.

```json
{
  "schemaVersion": 1,
  "commander": "Kenrith, the Returned King",
  "terms": [
    {"role": "INCLUDE", "component": {"type": "configured", "configuration": {"type": "tokens", "tokenType": "ANY", "subtype": "TREASURE"}}},
    {"role": "REQUIRE", "component": {"type": "configured", "configuration": {"type": "tokens", "tokenType": "CREATURE", "subtype": "ANY"}}}
  ]
}
```

For counters, use `{"type":"counters","counter":"CHARGE","recipient":"ARTIFACT"}` inside the configured component. The controller is fixed by each family's contract.

The installed runtime used application `ee5e769810e0403ff23c3cc51352bde0dcec6145` and clean Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f` on JDK 25. The final installed build and full Kotlin suite at revision `70b8444e2232a13fd63dfc66b895c6f0ab111407` passed **960 tests** across 137 classes. The installed distribution, bootstrap and snapshot guards, current catalog gate, historical decoding and production frontend passed. The gate ran on the structural measurement build and the final headless reports reproduced its input bytes. The historical fingerprint equality check remains false against the older fingerprint set.

All **18** legacy Discover reports were byte-identical to the merged baseline. All **eight** representative PR #76 compositions matched after normalizing the application revision. On the same 20,137 roots, the configured equivalents matched both original confirmed populations and every retained path reference, verdict and branch. The inspected Doomed Dissenter and Hardened Scales result evidence also matched exactly. CLI and HTTP exports matched byte for byte on both builds, and the selected-card CLI agreed with Explorer.

At a verified 1 GiB maximum heap, the cold and warm two-token requests took 42.7 s and 19.7 s and produced identical exports. The independent Treasure/Creature query took 29.9 s and the cross-family query took 46.3 s. Inspected-card requests took at most 140 ms. Exports were 11.5–21.8 MB. The largest sampled post-query heap use was 536 MiB. Samples reflect checkpoints during concurrent verification. [Runtime measurements](evidence/configured-objective-runtime.json)

All 30 primary, composition and configured-objective Edge tests passed. The configured desktop and narrow tests were repeated on the final installed build after a wording correction for opponent-created tokens. The two final reports matched their earlier structural outputs after normalizing the revision. The updated Primer passed its desktop and narrow browser checks after rebuilding the frontend. The first installation invocation lacked its shell JDK environment and was repeated with Temurin 25. The initial full test run was stopped after the live Astral Cornucopia probe identified the unresolved amount. The focused suite passed with the frozen supplement. The intermediate full run was then superseded by the final full run after the opponent-controller explanation correction. The full engine suite and secondary research browser specs were outside this application-only verification. [Verification receipt](evidence/configured-objective-verification.json) · [Legacy comparisons](evidence/configured-objective-legacy.json)

[Desktop token composition](evidence/configured-tokens-desktop.jpg) · [390 px counter inspection](evidence/configured-counters-narrow.jpg)

## Product Studio review

The next decision is whether the subject controls explain the player's intended question clearly enough, especially for choosing a token subtype and separating counter coverage from printed type. The unresolved copy and recipient cases offer concrete examples when assessing whether to broaden subject predicates or improve underlying interpretation before adding another family.
