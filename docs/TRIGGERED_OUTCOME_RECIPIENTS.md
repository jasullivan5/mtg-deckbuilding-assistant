# Triggered outcomes and recipients

This Card Integration increment connects existing native effects to the triggering ability's exact event, recipient and operation path. In Explorer, choose **Discover → Compose objectives → Configure creature deaths**, select **Responds when qualifying creatures die**, and inspect Black Market or Fear of Lost Teeth. Original objective evidence shows the native declaration and its prerequisites.

## Baseline and scope

Application main was `2f70dc022c1519f844ef8985fc96caf834efd6e0`. The maintained sibling engine was clean at `0878d800edbec56f0c82dac080ae4fec32816b5f`. The installed baseline evaluated 20,137 Kenrith-eligible nonbasic cards. Its any-creature response component had 1,287 rows, including 258 matches on 228 cards, 994 unresolved rows, and 35 incompatible rows.

The native-path census distinguished opaque root containers from their individual instructions. It found 89 unresolved rows diagnosed at a native fixed counter-placement node, 73 at a zone movement, 32 unresolved bound-variable receiver rows, 38 unresolved entity-property amounts, and 46 rows with trigger guards. These categories overlap. The 193 Composite and 87 Gated placeholders count native enclosing paths. They do not establish what their child instructions do. Selected work reuses placement already measured in counter discovery and addresses native player bindings. Movement, group and attachment recipients, generalized quantity evaluation and continuations remain separate research.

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

## Shared coverage

Across all event anchors on Kenrith's legacy physical-card pool, 1,406 outcome rows were added and 142 amended across 1,407 distinct cards. No existing outcome ID disappeared. These changes include 1,396 placement rows, 146 damage rows and six life-loss rows. Of the changed rows, 781 have locally supported operation, recipient and positive-amount evidence. That count includes 254 wildcard-source battlefield entries and 70 step events. An individual objective still checks event-subject compatibility. Native expressions with unknown positive potential and unsupported prerequisites remain in the detailed census.

The configured response diagnostic count for unresolved bound-variable recipients fell from 32 to four. Fixed counter-placement placeholders were replaced by exact placement rows, including any remaining recipient or checkpoint uncertainty. Unresolved movement diagnostics went from 73 to 79 as some enclosing placeholders gave way to separate child outcomes. Direct movement would be a useful next family to investigate, especially the identity of a chosen card as it crosses a zone or enters a different object generation.

## Legacy Discover and independent composition

The controlled comparison retained all 18 evaluated populations, eligibility records, translation assurance, shared mechanical facts and self-return records. Action identity and native action declarations were unchanged. Affected outcome evidence also updates some nested attachment or granted-ability records. Some other objectives carry more specific support diagnostics without changing admission.

| Commander | Legacy eligible cards | Predefined death matches before | After |
| --- | ---: | ---: | ---: |
| Judith, the Scourge Diva | 7,728 | 698 | 721 |
| Krenko, Mob Boss | 4,308 | 261 | 268 |
| Kenrith, the Returned King | 20,143 | 1,201 | 1,244 |

No legacy admitted card was removed. The five other predefined objectives retained their matched card sets. The predefined death objective still applies its separate removal and opponent-only draw or token policy. Judith now retains both its original death-enhanced removal contribution and the player alternative of the same damage operation. The Kenrith composition of legacy death **Include** and creature-token **Include** gained 39 cards. Four of the 43 additional death matches were already in the token set. The regression keeps the historical membership digest and records the measured additions separately.

## Explorer runtime

Both installations ran on JDK 25 with `-Xmx1g` and four active processors. On each server the response query ran first on a cold process, followed by the all-mode query and then a repeat of each. These are single-run timings on the same machine.

| Search | First baseline → candidate | Repeat baseline → candidate | Export bytes baseline → candidate |
| --- | ---: | ---: | ---: |
| Any-creature response | 22.349 → 21.105 s | 14.414 → 14.543 s | 13,370,624 → 13,374,150 |
| Any-creature all modes | 16.400 → 16.635 s | 14.668 → 14.653 s | 15,827,867 → 15,831,484 |

Eight selected-card inspections per first query ranged from 2–25 ms at baseline and 3–30 ms after the change. The highest sampled used heap after an export was 660,333 KiB at baseline and 571,261 KiB after the change. These are heap snapshots, with no measurement of peak allocation or isolation of the extractor's cost from other server work. The quiet rerun was used for the latency comparison because the first candidate run overlapped catalog, browser and Kotlin checks. Each Explorer used an isolated installed copy of the same versioned libraries for its entire run.

## Verification

The installed application recorded `4076b4b7384f77156dc97ef6fa1cd3960327a915`. The source-identical Kotlin test checkout was `59faaa55ac310b49927a546a99fc4f86cd6fd96b`, with revised test fixtures and no production changes. All native observations and installed runs used the clean maintained engine named above. An independent engine suite was outside the application-only change.

- `dev.ps1 installDist`, `scripts/verify.sh catalog`, and `pnpm build` passed. The current catalog gate returned zero confirmed benchmark mismatches and an empty identical-report diff. Its immutable historical fingerprint comparison returned false. Two separate historical reports decoded and produced zero audit changes. The retained death-interaction receipt decoded on the installed CLI.
- Installed `research compose` and Explorer composition exported identical bytes for the complete configured response report. Black Market's selected evidence also matched. All 18 controlled reports were compared using the same eligible populations.
- `dev.ps1 test --rerun` passed all **980 tests** across 140 suites, including the 12 new focused tests. Three assertions failed on the first run. The fixture assumed the old legacy composition membership, the Judith check expected a single matching reason for the same operation, and Elenda's grouped trigger check expected the other-creature path to remain unresolved. The revised regressions retain the historical membership and require the measured additions, check both Judith reasons, and test Elenda's two native triggers under a condition that excludes the self-death path.
- Six composed or configured examples from PRs #76–78 replayed with identical identities, eligibility, and recorded qualification. The first replay stopped on an exact-report assertion that still depended on the previous legacy coverage. The corrected check found intended mechanical changes only in death-response components. Confirmed intersection cards changed from 155 to 159, the same-event requirement from 11 to 12, and token responses from 36 to 61. Mixed-walker, broad token, and charge-counter confirmation counts remained 2,298, 1,935, and 29 respectively. Unaffected components can carry updated unsupported-record diagnostics as they share the extraction result.
- The first Playwright run passed 41 of 43 tests. The two failing assertions expected the old legacy composition count and used an ambiguous life-gain locator. All three composition and triggered-outcome tests passed on the targeted retry. The retry opened original native evidence in the desktop inspection and checked both outcomes on the 390 px layout. [Black Market desktop](evidence/triggered-outcome-black-market.jpg) · [Fear of Lost Teeth at 390 px](evidence/triggered-outcome-fear-of-lost-teeth.jpg)

[Revision-bound verification receipt](evidence/triggered-outcome-recipient-verification.json)

## Reproduction

Run the same six objectives for each Commander using the installed `discover --commander <name> --objective <id> --json --output <file>` command. Save the same configured any-creature response expression with `research compose --request <file> --output <file>`. Compare the 18 retained reports and the two composition exports with `python scripts/compare-triggered-recipients.py <baseline-report-dir> <candidate-report-dir> <baseline-composition.json> <candidate-composition.json> <receipt.json>`. The comparator counts exact native paths, overlapping unresolved families, unchanged populations and outcome changes across event anchors.
