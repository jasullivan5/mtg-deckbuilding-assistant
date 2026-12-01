# Configured creature-death objectives

In Explorer, open **Discover → Compose objectives → Configure creature deaths**. Select any creature, a creature token, or a nontoken creature. The creature must be under your control immediately before moving from the battlefield to the graveyard. A creature's owner can be a different player. You can look for causes, responses, input supply, or any combination of those modes. The same version 1 request works with the installed `research compose` CLI. [Player guide and request format](CONFIGURED_OBJECTIVES.md)

## Mechanical evidence

- **Generation** uses the existing sacrifice and removal pathways. Its subject test checks control, token status and bounded artifact restrictions together on each native filter branch. Movement facts retain the earlier zone of the same selected object. Go for the Throat can destroy your own nonartifact creature. Dictate of Erebos's sacrifice instruction applies to opponents. Damage and toughness changes retain unresolved death feasibility.
- **Response** uses each native trigger outcome. Zulaport Cutthroat retains separate gain and loss rows for one trigger. Grim Haruspex requires another nontoken creature. Nadier's Nightblade can respond to a creature token leaving for the graveyard as part of its broader departure trigger. An intrinsic SELF relationship describes the authored source. A token copy or an independently granted ability needs separate provenance. Recognized death-related triggers with unresolved outcomes can retain an UNKNOWN row, as can trigger branches with unresolved source bindings.
- **Supply** uses positive creature-token creation, intrinsic original-creature return, and direct movement of an original creature card from your graveyard onto the battlefield under your control. The projections share native movement facts and exclude the intrinsic return fact from the direct-reanimation route. Finality can replace a later death. Ordinary creature eligibility, graveyard casting permission, and an implied future sacrifice supply no additional relationship.

Doomed Dissenter has a nontoken self-death response that can also supply a creature token. Liliana, Dreadhorde General has separate generation, response, and supply abilities. Selecting several modes within one component takes their union. Using Include for generation and Require for response asks for both relationships. Combining a death response with a Treasure requirement similarly keeps the two relationships independent.

## Source and execution

The source cohort binds the retained Oracle snapshot, archived representative printing IDs, native set and collector identities, and native file hashes. The source and test fixtures use Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. A native Go for the Throat scenario verifies the controlled Walking Corpse's battlefield-to-graveyard transition and changed object generation. Earlier native sacrifice scenarios cover token and nontoken death, borrowed creatures, distinct responders, token creation, life changes and replacement to exile. Earlier original-card return scenarios cover Skeleton, Bloodghast and Wolfbat's finality barrier. These observations concern their particular game positions. [Source cohort](../src/test/resources/regression/configured-death-sources.json) · [Native death scenarios](CROSS_CARD_DEATH_EVENTS.md) · [Original-creature return scenarios](CREATURE_INPUT_DISCOVERY.md)

## Catalog results

Kenrith evaluated 20,137 Commander-eligible nonbasic physical cards from 21,699 integrated cards. The cells show distinct matching cards, with matching relationship rows in parentheses. Rows can share a card, a native declaration, or both.

| Dying creature | Generates | Responds | Supplies | Any selected mode |
| --- | ---: | ---: | ---: | ---: |
| Any creature | 1,335 (1,437) | 228 (258) | 1,701 (1,816) | 3,052 (3,511) |
| Token | 981 (1,049) | 36 (54) | 1,526 (1,636) | 2,470 (2,739) |
| Nontoken | 1,326 (1,425) | 227 (256) | 178 (180) | 1,692 (1,861) |

The individual modes reproduced the exact union of the combined modes for each subject. The token and nontoken match sets also reproduced the any-creature result. With any creature, 11 cards matched generation and response, 112 matched generation and supply, and 93 matched response and supply. Four matched all three. Selecting generation or response within one component matched 1,552 cards. Making response a separate Require reduced that to 11, including Liliana. A death-response Include and a Treasure Require matched 13, including Pitiless Plunderer. Token input supply with an Artifact Require matched 137.

The all-mode any-creature query examined 8,782 action identities and 10,399 action and native-path pairs. It emitted 3,511 matching rows, 2,072 incompatible rows, and 5,181 unresolved rows. At card level 3,538 had unresolved evidence without a match, 1,198 had only incompatible rows, and 12,349 had no relevant emitted row. Judith returned 1,336 all-mode matches from 7,725 nonbasic eligible cards. Krenko returned 542 from 4,306.

On Kenrith's shared composition population, the configured nontoken query and the predefined death query shared 1,130 cards. The 562 configured-only cards include 435 with generation evidence and 130 with supply evidence, with overlap. Two new-only cards qualified through response scope. Ordinary compatible destruction and sacrifice explain the generation change. Direct reanimation explains the added supplier family. Thought-Knot Seer and Wanted Scoundrels illustrate including interpreted opponent draw and Treasure outcomes. The 71 legacy-only cards came from legacy removal enhancement or from damage and toughness pathways. Some also retain unresolved configured response or death feasibility. The two objectives keep distinct policies.

The first catalog pass exposed Swift End's omitted movement source zone. Reusing the recorded creature-target branch raised the nontoken result by 28 cards overall. Thirty entered the confirmed set, and two moved to UNKNOWN. Imperial Edict and Wei Assassins collect creatures controlled by a targeted opponent. The corrected query retains the unresolved collection binding. The first live screenshot also exposed the predefined nontoken wording in configured response evidence. The browser assertion now checks the selected token subject.

## Verification

The tested application revision was `36d2daad4f5ebcfc21125a9ce446f4e33977b8d1`, built with Temurin 25.0.4.1 and the pinned clean engine. The baseline was `7afe9542b7e5a3aaca826ebc22fd4d5b65f167ec`. The delivery adds this report and verification receipt to the tested sources.

- `dev.ps1 test --rerun` and `dev.ps1 installDist` passed. The full Kotlin run had 968 tests. The production build used `pnpm --dir web build`. Edge passed 36 interface and live cases, including the new desktop and narrow controls. Three first-pass browser cases failed when a rebuild replaced the installation used by the original Explorer JVM. The final browser suite used the corrected installation without replacing its active jars.
- All 18 existing Discover exports were byte-identical to the pinned baseline across the six objectives. The eligible populations were 7,728 for Judith, 4,308 for Krenko, and 20,143 for Kenrith before the composed basic-land exclusion. The first pass replayed all eight PR #76 and nine PR #77 representative composition exports. Five representative replays repeated on the corrected build. Each matched its retained export after normalizing the application revision.
- The installed CLI and HTTP full exports matched byte for byte. Selected-card evidence also matched. The CLI decoded the historical death and resource receipts. At 1 GiB it compared two independently produced historical full-size Judith reports with zero changes. Existing assurance records retain their original scope.
- The live API rejected empty mode sets, unsupported subjects and unsupported modes. The corrected Kenrith all-mode query took 77.9 seconds cold alongside other verification jobs and 16.1 seconds warm. The export was 15,827,867 bytes. The slowest sampled card inspection was 627 ms. The highest sampled used heap was 585,390 KiB during the 19 configured queries. The runtime heap limit was 1 GiB.

The current catalog gate used `bash scripts/verify.sh catalog`. Its historical fingerprints retain their earlier results. The engine source and registered qualifications stayed unchanged. Separate native engine verification and secondary research browser specs outside the selected coverage were unexecuted. [Counts, checksums and revision-bound evidence](evidence/configured-death-verification.json)

## Open research

Unsupported bindings, trigger conditions, downstream effects and state-based death feasibility remain explicit. The next useful case is a response whose death event is understood but whose outcome is only partly interpreted. Compare a compact cohort of such cases before adding another configurable event family. In particular, confirm where target and recipient binding is the missing link, and where the missing link is a distinct native outcome operation.
