# MTG Deckbuilding Assistant

A local Commander research application: choose a supported commander and an objective, run Kotlin discovery, and browse identified mechanics, view verified card images, see relevant card text with brief objective notes and inspect structured evidence fields in Card Discovery. Exact sources, tests and review records remain one level deeper. It explains structural possibilities rather than recommending decks or certifying translations.

## Launch on Windows

Install Git, JDK 25, Node 22.12+ and pnpm 11.25.0. Set JAVA_HOME and PATH; the launcher also recognizes user tools under `~/Tools/mtg-dev-tools`.

```powershell
.\scripts\explorer.ps1
```

Open **http://127.0.0.1:8787** after **Explorer ready** appears. The script builds both layers; catalog startup can take tens of seconds. Stop with **Ctrl+C**. See [guided exercises and API](docs/EXPLORER.md).

**Discover** supports six predefined Commander-scoped searches and flat Include, Require and Exclude compositions. Begin composition with a Commander or explore the integrated Commander-format population first. Configured components cover token creation, counter placement, power and toughness changes or states, keyword changes, creature deaths, mana production, card draw, life gain, noncombat opponent damage, and explicit opponent life loss. [Configured objectives](docs/CONFIGURED_OBJECTIVES.md) · [Composed Discover](docs/COMPOSED_DISCOVER.md)

## Current state and authority

The running application and live Git are the living sources of product direction, implementation guidance, evidence and limitations. Start here for current capabilities; use the linked documents for detail. Former permanent ChatGPT Project attachments and old Project Instructions are retired authorities.

| Available today | Detail and evidence |
| --- | --- |
| Discover: six focused queries, Commander-first and objective-first composition, readable findings and prerequisites | [Explorer](docs/EXPLORER.md) · [Composed Discover](docs/COMPOSED_DISCOVER.md) |
| Commander candidate exploration after an unscoped composition | Inspect own card evidence, compatible card counts, and eligibility or blocking reasons. Apply an eligible candidate to the same expression. [Commander candidates](docs/COMMANDER_CANDIDATE_EXPLORATION.md) |
| Headless Model C research | Sample and replay bounded native gameplay from supplied populations, including full-sized two- and four-seat Commander research workloads. Selected traces retain native choices, events and replayable checkpoints. [Commander feasibility study](docs/MODEL_C_COMMANDER_FEASIBILITY.md) |
| Progress: representation, bounded commander selection, objective reach, scoped trust and historical gains | [Progress](docs/RESEARCH_PROGRESS.md), [global coverage](docs/GLOBAL_COMMANDER_COVERAGE.md), [verification coverage](docs/VERIFICATION_COVERAGE.md) |
| Complete printed-payment comparison and phased examination, including two recorded Explicit tap-payment failures | [Cost fidelity](docs/ACTIVATION_COST_FIDELITY.md), [latest examination](docs/PRODUCT_STUDIO_COST_EXAMINATION.md) |
| Curated fresh native scenarios in **Developer research index** | [Mechanical Verification Lab](docs/MECHANICAL_VERIFICATION_LAB.md); specified positions, not deck simulation |
| Primer: conceptual direction, current limits and future hypotheses | Open **Primer** (`/#primer`); [objective direction](docs/OBJECTIVE_MODEL.md) records precise decisions |

PRs #37–42 merged the Lab and later Progress/trust capabilities. M1/M2 have explicit bounded experience acceptance; later merges and demonstrations do not imply blanket acceptance or independent qualification. [Milestones](docs/EXPLORER_MILESTONES.md) retains the original plan and acceptance history. Current measurements live in Progress and their revision-bound receipts. Global external measurements require an explicit compatible snapshot; see the Progress guide.

The [three working models](docs/OBJECTIVE_MODEL.md) cover Card Integration, Composable Objective Discovery, and Deck Construction and Contextual Evaluation. Headless gameplay research uses controlled two-player populations and bounded Commander games with partial decision coverage. General deck evaluation and Commander performance remain research questions.

| Authority | Home |
| --- | --- |
| The three working models, adopted policies, and evaluation research direction | [OBJECTIVE_MODEL](docs/OBJECTIVE_MODEL.md) |
| Actual responsibilities and engine integration | [ARCHITECTURE](docs/ARCHITECTURE.md), [ENGINE_WORKFLOW](docs/ENGINE_WORKFLOW.md) |
| Current boundaries and unresolved problems | [KNOWN_LIMITATIONS](docs/KNOWN_LIMITATIONS.md), linked focused investigations |
| How Codex works, verifies and delivers | [AGENTS](AGENTS.md), [environment](docs/CODEX_ENVIRONMENT.md), [layout](docs/REPOSITORY_LAYOUT.md) |
| Source/definition/revision-bound evidence | Retained resources, focused reports and original test receipts linked from Progress |

The user owns goals and acceptance; Product Studio examines direction and evidence; Codex implements explicitly approved assignments. Hands-on review is optional when useful. The [native Explicit tap-payment correction](docs/TAP_PAYMENT_CORRECTION.md) merged separately in engine PR #7 and application PR #44, preserving historical failures. The [counter-placement increment](docs/COUNTER_PLACEMENT_DISCOVERY.md) extends application interpretation and Discover on the unchanged engine.

The [JDK 25 integration amendment](docs/JDK25_INTEGRATION_2026-11-18.md) records the current verified application/engine pair, restored upstream tooling, 1 GiB runtime and coordinated draft PRs. The [original native consolidation delivery](docs/NATIVE_CONSOLIDATION_2026-11-18.md) preserves the JDK 21 history, twelve retired duplicate scripts, source/assurance records and earlier discovery changes.

## Two sibling repositories

```text
MTG Deckbuilding R&D/
  mtg-deckbuilding-assistant/   # this application
  argentum-engine/             # maintained fork, normally clean on app-stable
```

The application uses the sibling [maintained engine](https://github.com/jasullivan5/argentum-engine) on **app-stable**. New engine work requires native and application compatibility checks before merging there. Each build/report records the actual SHA as provenance; there is no dependency-pin adoption step. The retired nested checkout has been removed. See [engine workflow](docs/ENGINE_WORKFLOW.md).

## Current objectives

| Objective ID | Bounded question |
|---|---|
| own-nontoken-creature-deaths | Selected death generation, intrinsic creature-input replenishment, death-enhanced removal and supported triggered operations ([input supply](docs/CREATURE_INPUT_DISCOVERY.md), [triggered operations](docs/TRIGGERED_OPERATIONS_DISCOVERY.md)) |
| reanimate-own-creatures | Direct movement of original creature cards from our graveyard to our battlefield |
| create-creature-tokens | Creature-token creation under our control with type, quantity and controller prerequisites |
| creature-died-this-turn | Supported checks that use death history to control availability or choose an outcome ([implementation and evidence](docs/CONDITIONAL_CAUSAL_DISCOVERY.md)) |
| stock-own-graveyard | Conditional creature-card arrivals in our graveyard through supported sacrifice, mill and discard routes |
| place-plus-one-counters | Direct +1/+1 counter placement on creatures we control and supported replacements that change such placement ([implementation and evidence](docs/COUNTER_PLACEMENT_DISCOVERY.md)) |

Commander legality and full color identity precede mechanical extraction. Unknown eligibility and unsupported structures remain explicit. A structural match, a passed scenario, independently qualified translation and strategic value are separate claims. See [limitations](docs/KNOWN_LIMITATIONS.md).

## Build, tests and CLI

Use the application wrappers; the sibling engine owns Gradle settings. Git, JDK 25, Bash and Python 3 support the headless tools. Existing work is never reset or silently switched.

```powershell
.\scripts\bootstrap.ps1
.\dev.ps1 test
.\dev.ps1 installDist
.\build\install\mtg-assistant\bin\mtg-assistant.bat commander inspect 'Judith, the Scourge Diva' --json
```

Bash: `bash scripts/bootstrap.sh`, `./dev test`, `bash scripts/verify.sh full`. See the [complete local verification procedure](docs/ENGINE_WORKFLOW.md#complete-local-verification) for engine, browser and comparison checks. Update the local stable engine deliberately with `.\scripts\setup.ps1 -Update`, then rebuild. Generated reports belong under ignored `generated/`.

## Current documentation

- [Focused/basic selection and add/restrict research prototype](docs/SELECTION_COMPOSITION.md) — standalone CLI evidence; production Discover admission is unchanged.

- [Verification coverage and fidelity challenge](docs/VERIFICATION_COVERAGE.md)

- [Repository layout and historical export](docs/REPOSITORY_LAYOUT.md)
- [Agent instructions](AGENTS.md), [architecture](docs/ARCHITECTURE.md), [environment](docs/CODEX_ENVIRONMENT.md)
- [Explorer launch/evaluation](docs/EXPLORER.md) and [milestones](docs/EXPLORER_MILESTONES.md)
- [Native card authoring](docs/COMMANDER_AUTHORING.md), [translation assurance](docs/TRANSLATION_RELIABILITY.md)
- [Eligibility](docs/ELIGIBILITY_CORRECTIONS.md), [identity](docs/ORACLE_IDENTITY.md), [coverage tools](docs/CARD_COVERAGE.md)
- [Third-party notices](THIRD_PARTY_NOTICES.md)

Completed experiments and obsolete handoffs have been exported. Their instructions and counts are historical, not new assignments. Current tests and CI do not require the export folder.
