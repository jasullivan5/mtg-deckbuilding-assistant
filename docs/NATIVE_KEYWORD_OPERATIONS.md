# Native keyword operations

## Baseline and scope

The census inventories native effect declarations across the 20,143 effective physical cards in Kenrith's retained export. Its input includes the full extracted action trees for that population, across spells, activated and triggered abilities and other action carriers. It does not filter actions by death or by objective verdict. Counts refer to card, face and path, with actions and physical cards counted independently. Containers are separate from executable leaves. SDK serialization tags identify effect candidates and path intersection identifies existing facts, outcomes and diagnostics. Raw native paths mark gaps in evidence and can include untraversed nested declarations. A diagnostic does not establish that the operation is handled.

| Native family | Paths | Actions | Cards | Fact or event outcome paths |
| --- | ---: | ---: | ---: | ---: |
| Move collection | 4,658 | 3,634 | 3,389 | 4,348 |
| Gather cards | 4,308 | 3,882 | 3,576 | 0 |
| Modify stats | 3,421 | 3,324 | 3,190 | 427 |
| Grant keyword | 3,222 | 2,899 | 2,665 | 0 |
| Draw cards | 2,499 | 2,435 | 2,326 | 1,055 |
| Deal damage | 2,101 | 1,893 | 1,774 | 2,010 |
| Add fixed colored mana | 1,471 | 1,350 | 917 | 0 |
| Tap or untap | 932 | 887 | 851 | 0 |
| Prevent damage with a shield | 192 | 186 | 176 | 0 |
| Remove keyword | 42 | 30 | 30 | 0 |

Keyword granting is the largest measured gap among the underinterpreted state-changing families. GatherCards occurs more often and already has separate collection-stage interpretation, which this fact-or-outcome column does not count. Existing grants and movement can record some nested or attachment details. The baseline held 2,755 grant paths and 40 removal paths with diagnostics and no fact or outcome. Another 467 grant paths and two removal paths appeared solely in native declarations. This increment adds a reusable ability-layer change with explicit gain or loss, capability identity and time boundaries. The 189 prior direct group GrantKeyword paths are part of the candidate population. The 161 composite group-body paths need separate per-instruction binding, including leaves through which the walker already retains local operation evidence. Broader stats, mana, tap and prevention work remains outside this increment.

## Semantics

The shared effect walk places a compact typed keyword operation under the existing action. Its path points to the exact native declaration. The record preserves canonical keyword or ability-flag identity, grant or removal, the resolution instruction checkpoint and the duration boundary when supported. Flying, haste, first strike, hexproof and indestructible retain distinct native identities.

Source-relative, single announced battlefield object and bounded direct group relationships can be bound. Group operations reuse the projected battlefield membership checkpoint from prior work. Membership can be empty and can change before resolution. An action that grants a keyword at resolution creates an ability-layer effect on its actual recipients. A later entrant does not inherit that effect.

A group or target binding can be established while a branch, condition or duration remains unresolved. Native ongoing grant conditions remain on the layer effect and are evaluated by Argentum. They differ from a branch condition checked when the instruction runs. Supported turn-duration grants and removals expire at cleanup. Other durations, deferred or event-relative bindings, filters involving a referenced player or compound shapes, and generalized layering remain open. Argentum can grant to some objects on the stack. That path remains outside the supported recipient subset. An emitted grant event does not establish the eventual projected keyword, which depends on the applicable native effects and state.

Inspection presents the typed operation alongside its authored instructions. Existing objective facts, admission policies and saved diagnostics retain their original meanings.

## Source controls

The [frozen requirements](../src/test/resources/regression/native-keyword-operation-sources.json) retain native paths and hashes, source identities and text, and expected distinctions. Expedite, Bitter Reunion, Shadowspear, Mighty Leap and Archangel Avacyn exercise independent native spell, activation and triggered execution. Restless Spire and Quick Draw retain known operation identity with an unresolved ongoing condition or recipient predicate. Native observations are bounded to these scenarios and do not change independent assurance.

## Reproduction

Run `python scripts/census-native-operations.py REPORT.json ../argentum-engine/mtg-sdk/src/main/kotlin CENSUS.json` on the two unfiltered Kenrith exports. Verification uses the development wrappers and compares the same population on the unchanged engine.

## Coverage gained

The same effective catalog produced 2,099 explicit keyword operation relationships, from zero on the baseline. They cover 1,792 actions across 1,730 physical cards. There are 2,059 grants and 40 removals. The raw native candidate inventory includes branches outside current traversal and remains a separate measure.

| Relationship | Paths |
| --- | ---: |
| Announcement-bound battlefield target | 1,039 |
| Source-relative recipient | 446 |
| Bounded battlefield group | 155 |
| Recipient unresolved | 459 |
| Supported capability, recipient, branch and turn boundary | 1,189 |

The records span 641 spell, 712 activated, 683 triggered, 59 Saga chapter and four Class-level paths. The largest native event anchor families were zone changes, step events and attacks. Among the 910 incomplete relationships, issue categories overlap. There were 711 unresolved branch contexts, 459 unresolved recipient bindings, 220 other duration declarations, 13 unknown capability strings and one ongoing native condition. This work preserves those independent limits. It does not treat an absent fact as mechanical incompatibility or a structurally supported branch as an observed change.

## Configured replay and normal runtime

The configured response and all-mode summary exports matched after normalizing the reported application revision. The same 389 cards were confirmed in response mode and the same 3,197 in all-mode. Boromir and Aerie Mystics gained keyword records in their inspected actions, with no new objective path.

Both runs used JDK 25, a 1 GiB heap, four active processors, the same requests and Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. Measurements ran separately from the test and catalog jobs. Baseline build `6f3f9cdfd010324c3282375ffc3ebd4a6106f191+dirty` has production trees identical to merged main `d1f8ff42923bd97ae8cc3b82793ad111a307ed66`. Its build suffix reflects the earlier report and census edits. Candidate build `1c62fb032a675e40a9ae37e204b5792ff32732a5` is the tested implementation.

| Query | First run before → after | Repeat before → after | Bytes before → after |
| --- | ---: | ---: | ---: |
| Configured death response | 19.57 s → 19.38 s | 13.28 s → 13.03 s | 13,422,931 → 13,422,925 |
| All contribution modes | 15.61 s → 15.07 s | 13.75 s → 13.35 s | 15,880,382 → 15,880,376 |

Boromir inspection was 13 ms on both response runs and 28 ms on both first all-mode runs. Aerie Mystics was 13 → 15 ms in response and 2 → 3 ms in all-mode. The largest used heap sample was 653,889 KiB before and 661,087 KiB after. The samples reflect one before-and-after sequence and are not worst-case measurements.

## Verification

- `dev.ps1 test --rerun` passed 1,053 tests across 153 suites, with zero failures, errors or skips. The focused suite passed all seven checks and the installed CLI built with `dev.ps1 test --tests '*KeywordOperationTest' :assistant:installDist`. The production frontend passed `pnpm build`.
- All 18 regenerated baseline and candidate Discover exports matched after removing the new keyword-operation fields and direct keyword-group records. This preserves prior facts, result scopes, verdicts, mechanical inputs and qualification. The control populations were 7,728 for Judith, 4,308 for Krenko and 20,143 for Kenrith. The baseline report set was rebuilt from the merged-main-equivalent library so it included the final PR #86 group descriptions.
- The initial Boromir browser check found the new keyword projection but expected a sacrifice paraphrase the existing UI does not produce for that card. The corrected browser test opens Technical investigation, checks the visible projection and uses Boromir's displayed sacrifice wording. The browser check is committed at `6c42cf85b60a2b716f9f46e02d3c14ac714d48f9`, with identical application sources to the tested build.
- The source freeze initially looked for Archangel Avacyn by a single-face snapshot name. The frozen row uses its exact two-face printing identity and the front-face text. The source-bound expectation was retained.

- The interface and live Edge suites passed all 41 checks. To inspect the concrete projection, run the predefined creature-death query for Kenrith, look for Boromir, and expand Technical investigation. The screenshot shows the printed sacrifice line, the separate temporary grant and the historically unresolved graveyard relationship. [Running Explorer screenshot](evidence/boromir-keyword-operations.jpg)

- The current catalog gate passed via `bash scripts/verify.sh catalog`. The archived strict historical fingerprint rerun was outside this application change. The installed CLI reproduced the retained historical report comparison byte-for-byte and decoded three historical native death-interaction observations. All 17 bootstrap and three Oracle snapshot checks passed.
- Fourteen older composition comparisons and eight configured comparisons cover PRs #76–86. Against the immediate baseline, all six replayed requests matched after normalizing the build revision. The installed CLI and the running Explorer produced identical configured response exports. The [verification receipt](evidence/native-keyword-operation-verification.json) retains the revisions, counts, replay comparisons and export hash.

## Card Integration reassessment

**Native representation.** The current native registry reported 21,699 authored physical cards and 21,033 cards eligible at the Commander-format gate. Those are application counts. The historical, source-matched global study found 16,927 confident associations among 32,109 source-legal physical identities, with 15,143 missing and 39 uncertain. The dated source study and present native counts have different populations. A useful next measurement is a fresh, frozen whole-format identity comparison, then a small source-reviewed audit of mechanically consequential gaps such as noncreature Commander eligibility forms, missing multi-face definitions and source association conflicts. [Global Commander coverage](GLOBAL_COMMANDER_COVERAGE.md)

**Shared interpretation.** General stat modification has the largest measured remaining reach in the sampled operations. It needs joint power/toughness, time and affected-object evidence, beyond the older lethal-damage or reduction routes. Fixed mana production and ordinary tap/untap offer additional broad families. Complex composite or correlated group recipients are consequential where they block several common operations. Specialized duration and attachment history cases have a narrower immediate reach.

**Source fidelity and verification.** The historical study identified 1,052 effective metadata disagreements, with availability and fidelity measured independently. The source challenge also missed altered mana payment and altered destruction targeting in static checks. Native execution and held-out controls would materially strengthen high-prevalence keyword, stats, payment and timing families. This work adds a small set of bounded observations, with no change to independent qualification. [Verification coverage](VERIFICATION_COVERAGE.md)

Temporary keyword changes give future Composable Objective Discovery candidates an exact capability, affected population and time boundary. A future objective could use those mechanics to find group protection or evasion from actions that match a player's stated requirements. This increment keeps them in shared evidence under the already existing objectives.
