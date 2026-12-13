# Product direction and the three working models

This document records adopted product direction, the working discovery model, and the research direction for deck evaluation. Current capabilities are listed in the [README](../README.md#current-state-and-authority). Implementation details and evidence live in [Architecture](ARCHITECTURE.md) and [Known limitations](KNOWN_LIMITATIONS.md).

| Model | Core question |
| --- | --- |
| Card Integration | What does this card do, and how confidently do we understand it? |
| Composable Objective Discovery | Which cards relate to what the player wants to accomplish? |
| Deck Construction and Contextual Evaluation | How reliably and effectively does a particular deck accomplish those goals? |

Card Integration supplies native definitions, interpreted relationships, and evidence. Discovery queries that understanding for objective relevance. Deck evaluation uses it to study a particular configuration under explicit assumptions. Each downstream model reuses the same mechanical interpretation and Argentum rules.

Balance trustworthy foundational improvements with meaningful experiments in higher-level models. Exercise a higher-level question on a bounded, understood population whenever it can produce useful evidence. Comprehensive coverage of any model is unnecessary before exercising another. Let experiment results guide which foundational gaps to address.

## A. Card Integration

Establish what cards do, recognize reusable relationships in their mechanics, and determine how much confidence the evidence supports.

- **Identity and native representation.** Bind the correct physical card and face, Oracle rules, characteristics, and source requirements. Represent abilities in the maintained Argentum engine, preserving costs, effects, conditions, targets, choices, timing, quantities, zones, ownership, control, and causal dependencies.
- **Shared mechanical interpretation.** Extract reusable facts and relationships independently of a particular objective. Examples include requirements, conditional outcome selection, parameter changes, event-to-operation relationships, and counter-placement replacement. Preserve the affected operation and its ability or branch, the condition or other prerequisite, the evaluation checkpoint, the quantity, restrictions, and exact native and source evidence. Develop relationship families through demonstrated cases. The same family can support several objective-relative contributions.
- **Verification and trust.** Distinguish catalog availability, native representability, fidelity to source, observed native execution, the application's structural interpretation, and independent qualification. Preserve provenance, the scope of each observation, and unresolved behavior. A native definition, a passed scenario, and a structural match each support a bounded claim. Whole-card qualification requires separate evidence.

Interpretation is outcome-neutral. A condition may select, enable, or suppress an operation regardless of whether the outcome helps a deck. Keep a direct dies trigger separate from a check of earlier death history, and a replacement of an impending operation separate from a response to the completed event. A Treasure token can be a later input to mana production. Creating it records a token operation. The subjects of such mechanics include cards, tokens, counters, players, resources, and permissions, each with its own properties and rules.

Improvements to shared interpretation should add understanding across previously integrated cards as well as future objectives. [Building-block research](OBJECTIVE_BUILDING_BLOCKS.md) · [Conditional causal evidence](CONDITIONAL_CAUSAL_DISCOVERY.md) · [Triggered operations evidence](TRIGGERED_OPERATIONS_DISCOVERY.md) · [Translation assurance](TRANSLATION_RELIABILITY.md)

Prioritize mechanical interpretation when it enables useful reusable facts, corrects materially inaccurate facts, resolves consequential objective-discovery uncertainty, or supports a defined verification or contextual evaluation need. Unsupported native structures alone are insufficient justification for further interpretation. Choose the level of detail needed for the question and leave concrete execution to Argentum.

## B. Composable Objective Discovery

Let players define what they want to accomplish and discover cards and commanders with relevant mechanical relationships. The working model has two component types:

- A **focused objective** finds rules-text-supported causal contributions to one precise event, state, or modification.
- An **attribute selector** finds candidates by characteristics such as type, subtype, color, mana cost, name, and printed power or toughness.

| Focused anchor | Contribution modes |
| --- | --- |
| Event | Generates the event, responds to the event, supplies inputs |
| State | Contributes to the state, depends on the state |
| Modification | Provides the modification, is subject to the modification |

These modes describe contributions relative to the chosen anchor and can overlap on one card or ability. The shared relationship families supply the detailed evidence. For example, original-creature self-return can supply an input to a later death. A direct instruction can initiate counter placement. Hardened Scales modifies a separate qualifying placement. Placing a counter, changing power, and reaching a power threshold ask different mechanical questions. Shared eligibility for an objective establishes neither a complete interaction nor contextual value. [Creature-input evidence](CREATURE_INPUT_DISCOVERY.md) · [Counter placement evidence](COUNTER_PLACEMENT_DISCOVERY.md)

### Focused admission and basic lands

Adopted product policy requires at least one qualifying causal relationship supported by the card's rules text. Printed characteristics can establish whether a rules-text mechanic applies. Characteristics alone cannot qualify a card, and an unrelated printed ability does not supply the missing relationship. Apply no further categorical exclusion based on card strength, ordinary mechanics, interaction, or assumed strategic purpose.

Explicit product policy excludes basic lands from all discovery results, including attribute-selector results. A future deck assembler can still use basic lands in a legal mana base.

Today's focused queries use their existing objective-specific policies, including the specialized creature-death admission and its historical removal pathway. Composed Discover applies the adopted basic-land exclusion. Legacy focused results retain their original card scope. PRs #48 and #49 merged their research records. Earlier role proposals, distinctive-contribution criteria, ordinary-capability and interaction hypotheses, and experimental selector results retain their original findings and evidence. [Contribution research](CONTRIBUTION_VALIDATION.md) · [Admission assessment](OBJECTIVE_ADMISSION_PRINCIPLES.md) · [Selection and composition experiment](SELECTION_COMPOSITION.md)

### Composition

- **Include** adds matching candidates.
- **Require** restricts the result to candidates that satisfy the component.
- **Exclude** removes matching candidates.

The intended result is **(Include A OR Include B) AND Require C AND Require D, excluding E**. Preserve candidate identity, overlapping inclusion reasons, uncertainty, and provenance across the operations. Production Discover implements a flat subset with up to two focused objectives and two printed attribute selectors. Focused components can use predefined objectives or configure token creation, counter placement, creature-death contributions, power and toughness modifications, creature keyword changes, creature characteristic states, or direct mana production. A death component can accept generation, response, or input supply as alternative contributions to one event. Separate components can require independent relationships. [Composed Discover](COMPOSED_DISCOVER.md) · [Configured objectives](CONFIGURED_OBJECTIVES.md)

The executable objective construction experiment compared shared constraints with existing event, modification, and state configurations. It recommends sharing placement context and recipient predicates while keeping each objective's contribution policy explicit. [Reusable objective construction](REUSABLE_OBJECTIVE_CONSTRUCTION.md)

### Commander exploration

Commander-first and objective-first are equally valid entry points in the intended system.

- **Commander-first** starts with a commander, inspects its recognized mechanics, and explores related objectives and selectors.
- **Objective-first** starts by constructing objectives and discovering relevant cards and commander candidates, then selects a commander.

Selecting a commander applies the commander-selection gate and deck color-identity constraints while preserving the underlying objectives. Selection is optional during exploration and required before assembling a complete Commander deck. Guided exploration should suggest connections grounded in recognized mechanical capabilities. A shared noun or complementary candidate list is insufficient evidence for a card-to-card interaction.

Today the six predefined single-objective queries use a selected commander. Compose objectives can begin with the integrated Commander-format-legal population and apply a commander later without changing the expression. After an unscoped run, candidate browsing shows a commander’s own component evidence and the confirmed integrated card population permitted by its full color identity. [Commander candidate exploration](COMMANDER_CANDIDATE_EXPLORATION.md)

## C. Deck Construction and Contextual Evaluation

Investigate three complementary dimensions: alternative deck configurations, alternative legal gameplay trajectories, and controlled external conditions. Concentrate gameplay decision exploration on the deck being evaluated. Test whether mechanically valid external conditions and pressure can provide useful contextual evidence at lower cost than simulating complete opposing decks. Full multiplayer simulation remains a supplementary instrument and a possible validation reference. The usefulness and representativeness of simplified conditions are open questions. Vary one dimension at a time when it helps attribute an observed difference.

Use native outcomes and retrospective evidence to discover contextual relationships empirically. Begin with minimally framed exploration. Effective sequencing, resource expenditure, timing and other decisions are research outputs. Observe events, states, outcomes and gaps in coverage before adding guidance, and let relevant intermediate observations emerge as the evidence develops.

Treat strategic or mechanical framing, including guidance drawn from earlier experiments, as a testable hypothesis. Compare it with a minimally framed reference at comparable computational budgets and inspect which paths and outcomes it expands or suppresses. Models A and B may guide experiments and explain results when the evidence demonstrates their usefulness.

Distinguish mechanical possibility, observed reachable outcomes, frequencies under the stated policy and conditions, and demonstrated contextual effectiveness. A horizon observation, terminal result, or objective achievement can inform the research without establishing performance under competent play. [Native gameplay baseline](MODEL_C_NATIVE_GAMEPLAY.md) · [Enumeration and combat study](MODEL_C_EXPLORATION_EFFICIENCY.md) · [Extended gameplay and card interactions](MODEL_C_EXTENDED_GAMEPLAY.md) · [Continuation budget study](MODEL_C_CONTINUATION_ALLOCATION.md) · [Checkpoint branching study](MODEL_C_CHECKPOINT_BRANCHING.md) · [Decision-centered exploration](MODEL_C_DECISION_EXPLORATION.md) · [Controlled card substitutions](MODEL_C_CARD_TRANSFER.md) · [Mechanically diverse producers](MODEL_C_DIVERSE_PRODUCERS.md) · [Contextual enablers](MODEL_C_CONTEXTUAL_ENABLERS.md) · [Sacrifice and death transfer](MODEL_C_CROSS_MECHANICAL_TRANSFER.md) · [Gameplay policy sensitivity](MODEL_C_GAMEPLAY_POLICY_SENSITIVITY.md) · [Controlled interventions](MODEL_C_CONTROLLED_INTERVENTIONS.md) · [Prospective intervention discovery](MODEL_C_PROSPECTIVE_INTERVENTIONS.md) · [Commander gameplay feasibility](MODEL_C_COMMANDER_FEASIBILITY.md) · [Focal-deck pressure](MODEL_C_FOCAL_DECK_PRESSURE.md)
