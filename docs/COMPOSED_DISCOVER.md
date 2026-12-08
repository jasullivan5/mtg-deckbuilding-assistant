# Composed Discover

Launch Explorer from the repository with `.\scripts\explorer.ps1` and choose **Discover → Compose objectives**. Set the component roles, then choose **Find composed matches**. Leave Commander blank to explore the integrated Commander-format-legal population or choose a commander to apply the existing deck eligibility checks. You can select, change, or clear the commander and run the same expression again. From an unscoped run, open **Commander candidates** to inspect a candidate’s own objective evidence and compatible pool. Apply a candidate to the completed expression. [Commander candidate exploration](COMMANDER_CANDIDATE_EXPLORATION.md) Select a result to see each inclusion or requirement separately. Open **Original objective evidence** for the native action, branch, decisions, prerequisites and source references.

Use up to two distinct focused objectives and up to two of Creature, Artifact, Land and Printed power at least 4. Focused objectives can be predefined or configured for token creation, counter placement, creature-death contributions, power and toughness modification, creature keyword changes, or creature characteristic states. Include admits any positive component. Every Require needs a positive finding. Exclude removes only a demonstrated match. A missing focused pathway is unexamined. An unresolved exclusion stays visible on a retained card. Basic lands are outside the composed population. [Configured objectives](CONFIGURED_OBJECTIVES.md)

## Try these searches

1. Choose Kenrith and Include both **My nontoken creatures die** and **Create creature tokens**. Inspect Viscera Seer, Pitiless Plunderer, Doomed Dissenter and Doomed Traveler. The last two have independent death and token reasons. Plunderer's Treasure is a death-trigger outcome and fails the creature-token objective.
2. Make **Create creature tokens** a Require. Doomed Dissenter remains. Viscera Seer has an unestablished requirement, while Pitiless Plunderer has an evaluated requirement that fails. The motivating sacrifice and token mechanisms keep their original action paths.
3. Include **Create creature tokens** and **Creature**. Walking Corpse enters by printed type. Inspect its unexamined token objective and separate attribute evidence. Switch to Krenko to see Doomed Dissenter move outside the Commander color scope. Forest is outside the composed population for either Commander.

## Interpretation and provenance

Kotlin starts with the same effective format legality workflow for both populations. A selected commander adds the existing full color-identity assessment. Without one, deck eligibility is unassessed and confirmed format-legal roots with incomplete color identity can still be evaluated mechanically. Evaluation uses native physical roots, 1,024-card slices and existing focused policies. Objectives with identical walker settings share extraction within each slice. Graveyard entries, death-history dependencies and counters retain their own settings. Compact pathway references survive the complete search. Selecting a card evaluates its same focused policies on that root and checks the original references before returning the evidence.

A unique native Oracle ID identifies the physical root where present. Missing or nonunique IDs keep separate native keys and an explicit join limitation. Back and flip aliases are excluded by the existing catalog projection. Compiled upstream data and approved extensions supply characteristics. Type reads the primary printed face for supported layouts. Split types and alternate-face power stay unresolved. Numeric power comes from fixed native base power. Native identity association and recorded translation assurance remain separately inspectable.

An expression describes supported structural membership. Each path retains its own costs, source, effects, conditions and limits. The integrated population excludes source-only cards and cards with unresolved format legality. Commander-scoped runs also exclude cards with unresolved deck eligibility. The search leaves gameplay feasibility, simultaneous execution and deck value unassessed.

## Observed searches

Each row counts distinct physical roots. The integrated population contains 21,699 roots. Kenrith had 20,143 eligible before the basic-land exclusion and 20,137 evaluated. Krenko had 4,308 and 4,306.

| Query | Confirmed | Unresolved | Excluded | Did not qualify | Outside scope | Response |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Kenrith, Include death or tokens | 2,572 | 17,486 | 0 | 79 | 1,562 | 47.7 s |
| Kenrith, same union and Require Creature | 1,682 | 9,770 | 0 | 8,685 | 1,562 | 38.2 s |
| Kenrith, Include death and Require tokens | 155 | 16,208 | 0 | 3,774 | 1,562 | 34.2 s |
| Kenrith, Include death and Exclude printed power ≥4 | 991 | 13,478 | 2,296 | 3,372 | 1,562 | 39.5 s |
| Kenrith, Include tokens or Creature | 12,095 | 7,840 | 0 | 202 | 1,562 | 30.8 s |
| Krenko, Include tokens or Creature | 2,218 | 2,016 | 0 | 72 | 17,393 | 4.2 s |
| Kenrith, repeated union | 2,572 | 17,486 | 0 | 79 | 1,562 | 40.6 s |
| Kenrith, Include counters or Artifact | 2,660 | 16,992 | 0 | 485 | 1,562 | 37.9 s |
| Kenrith, Include counters or tokens | 2,298 | 17,833 | 0 | 6 | 1,562 | 55.0 s |

The independent death and token sets had 1,201 and 1,526 confirmed cards. Their 155 shared roots produced a 2,572-card union. Requiring Creature kept 1,682 of those cards. Scute Swarm retained the original unresolved token branches. Grim Haruspex retained its nontoken requirement.

In the power trial, 210 of the otherwise confirmed death cards were excluded by known power. Absolving Lammasu illustrates that exclusion. The 244 retained death matches with unestablished power include Abzan Ascendancy. Tarmogoyf's variable power and Delver of Secrets' alternate-face power also remain unresolved in the selector controls.

Hardened Scales kept its original conditional placement-modification evidence. Sol Ring qualified through Artifact. The composition carries no evidence that a counter placement is supplied by another result. The Llanowar Elves check kept the catalog original separate from the historical same-name token record.

The live JVM reported a 1 GiB maximum. The largest sampled heap use after a query was 567 MiB. The first union took 47.7 s and its warm repeat took 40.6 s with byte-identical reports. The two-setting query finished in 55.0 s. These samples ran alongside other verification jobs and measure checkpoint use rather than peak allocation.

## Reproduction and verification

The headless command and Explorer use the same Kotlin service. Set `"commander": null` for a Commander-independent run. Null deck eligibility and allowed identity mean those checks were unassessed. An empty allowed identity belongs to a selected colorless commander. Existing selected-commander requests retain their schema and meaning.

```json
{
  "schemaVersion": 1,
  "commander": "Kenrith, the Returned King",
  "terms": [
    {"role": "INCLUDE", "component": {"type": "focused", "objective": "own-nontoken-creature-deaths"}},
    {"role": "INCLUDE", "component": {"type": "focused", "objective": "create-creature-tokens"}}
  ]
}
```

```powershell
.\build\install\mtg-assistant\bin\mtg-assistant.bat research compose --request expression.json --output composition.json
.\build\install\mtg-assistant\bin\mtg-assistant.bat research compose --request expression.json --output dissenter.json --card "Doomed Dissenter"
```

The installed application and Kotlin tests used clean source `5e4a3934456e0c69711e908f4db100b82760cd4d` with unchanged Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f` on Temurin 25.0.4.1. The complete suite passed 954 tests across 136 classes. The installed CLI, 17 bootstrap guards, three snapshot guards, current catalog gate and production frontend build passed. The catalog gate checks current benchmarks. It recorded the expected difference from the older full-report fingerprints.

All 18 legacy reports matched merged main byte for byte. These comparisons covered each of the six objectives for Judith, the Scourge Diva (7,728 eligible roots), Krenko, Mob Boss (4,308) and Kenrith, the Returned King (20,143). The installed 1 GiB CLI decoded the two separately retained full-size Judith token reports and reported zero changes. The legacy death-interaction and resource-chain commands accepted their retained native receipts. The composed API, headless export and warm export agreed byte for byte. The selected-card CLI matched the HTTP evidence payload, and 31 focused inspections matched all original retained evidence fields.

All 45 interface and live Edge cases passed across the initial run and two targeted retries on the same application build. Test revision `5bcea6bb75e37f4e7708625362f198079c0ac56e` retains the corrected assertions. The first narrow test matched only part of the visible attribute reason. The legacy keyboard test initially skipped the new accessible mode controls. Both corrected checks passed. Earlier in development, a cold union completed in 87.7 s at 1 GiB while verification ran. That full verification run was stopped after the extraction-sharing improvement. The reported query measurements and Kotlin suite use the subsequent clean build. [Verification commands and receipt](evidence/composed-discover-verification.json)

[Pre-implementation controls and native hashes](../src/test/resources/regression/composed-discovery-controls.json) · [Eighteen focused report fingerprints](evidence/composed-discover-legacy.json) · [Query and runtime measurements](evidence/composed-discover-runtime.json)

## Running Explorer

[Desktop overlap](evidence/composed-desktop.jpg) · [390 px attribute inclusion](evidence/composed-narrow.jpg)

![Composed Discover showing both objective reasons for Doomed Dissenter](evidence/composed-desktop.jpg)

## Product Studio follow-up

[Objective-first workflow, verification and next steps](OBJECTIVE_FIRST_DISCOVERY.md)
