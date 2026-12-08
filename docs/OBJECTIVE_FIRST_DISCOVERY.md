
# Objective-first discovery

## Using Compose objectives

Launch with `.\scripts\explorer.ps1` and open **Discover → Compose objectives**. Leave Commander blank, choose objectives and component roles, and select **Find composed matches**. The result identifies the population used for that run. Choose, change, or clear a commander and search again to apply the changed population. Component roles, parameters, and subject restrictions stay in the editor.

Try including **Create creature tokens** and requiring **Creature**. Doomed Dissenter qualifies through its token trigger and its separate printed type. Select Krenko and search again. In **Outside scope**, Doomed Dissenter retains its black identity and shows why the red deck excludes it. Select Judith to restore the match, or clear Commander to return to the original population. Sol Ring illustrates a known colorless identity, and the alternate-face Delver of Secrets occupies one physical row.

## Population and contract

Both modes begin with the same integrated native physical roots, application extensions, effective format legality and reviewed source-bound corrections. Without a commander, confirmed format legality is sufficient to evaluate a nonbasic root. Cards with unresolved full color identity can be mechanically evaluated. Their incomplete identity stays explicit. Unsupported or nonunique Oracle associations preserve the existing separate native root keys.

A selected commander adds the existing single-commander selection gate and full color-identity subset check. A result outside the deck population has no mechanical decision for that run. The selected-commander workflow continues to use the same physical population and rules.

Schema 1 uses `"commander": null` for Commander-independent requests. Omitting the property or sending a blank name is invalid. The report uses null for the commander, allowed deck color identity and deck eligibility. This distinguishes unassessed eligibility from the evaluated `UNKNOWN` verdict and from an empty allowed identity for a selected colorless commander. The full report and card-detail evidence use the same meaning. The unscoped report additionally retains whether a card's available identity is authoritative. Existing selected-commander request and report fields retain their meanings.

The Kotlin service runs the same extraction settings, objective policies and Include, Require and Exclude evaluation in both populations. The named commander is used for population and report metadata. The mechanics themselves retain their native actor, controller and event bindings. Explorer and the installed `research compose` command use one service. Compact paths and detailed reconstruction retain native action identity and recorded qualification.

## Measurements


The catalog contained **21,699 integrated physical roots**. Effective format legality was confirmed for 21,033, failed for 27 and remained unresolved for 639. Twelve confirmed format-legal basic lands were outside composition, leaving **21,021 mechanically evaluated roots**. Of these, 884 had unresolved full color identity. Kenrith evaluated 20,137 roots, Judith 7,725 and Krenko 4,306. The 884 incomplete identities account for the population difference even under Kenrith's five colors.

| Expression | No commander | Kenrith | Judith | Krenko |
| --- | ---: | ---: | ---: | ---: |
| Create creature tokens | 1,581 | 1,526 | 455 | 241 |
| Configured creature deaths, all contribution modes | 3,301 | 3,197 | 1,414 | 572 |
| Place +1/+1 counters on creatures I control | 994 | 955 | 230 | 102 |
| Grant haste to artifact creatures I control | 140 | 138 | 113 | 105 |
| Contribute to or depend on a controlled creature with power ≥4 | 1,822 | 1,772 | 574 | 297 |
| Create creature tokens and require printed Creature | 846 | 825 | 233 | 112 |
| Configured deaths or grant haste to my artifact creatures | 3,420 | 3,315 | — | — |

Counts are distinct confirmed physical roots. The unrestricted power-4 state result had 1,770 contributing cards and 53 dependent cards, with one in both groups. The composed token and Creature query had 10,778 unresolved and 9,397 evaluated but not selected roots before applying a commander. The full verdict and pathway counts are in the [measurement receipt](evidence/objective-first-measurements.json).

The 19 selected-commander runs reproduced exactly the rows obtained by applying the existing eligibility rules to the corresponding Commander-independent reports. For each in-scope root the comparison checked physical identity, full component evidence and verdicts, compact native pathway references, composition status, color identity and recorded qualification. The comparison used each report's actual allowed color identity and only included authoritative identities. Outside-scope rows retain eligibility evidence and carry no mechanical decision for that run.

The controls included Sol Ring (known colorless), Judith (multicolor), Delver of Secrets (physical front, with no separate Insectile Aberration row), Forest (basic land), Black Lotus (format-ineligible), and Academic Ascent (unresolved format legality). Alela, Artful Provocateur confirms a token-creation contribution in the unscoped query. Its recorded black, blue and white colors are visible with incomplete identity, and all three selected-commander runs leave its deck eligibility unresolved.

### Runtime

Measurements used one Explorer process with JDK 25, `-Xmx1g`, four active processors and sequential HTTP queries. The first query was cold. Later queries reused the process. Expensive verification ran separately. Wall response includes the local HTTP exchange. Extraction is the sum of the bounded walker passes, and reports are measured as bytes downloaded from Explorer. Heap figures are sampled checkpoint use via `jcmd GC.heap_info`, taken after export and any sampled inspection.

| Query and scope | Response | Extraction | Export size | Export time | Sampled heap |
| --- | ---: | ---: | ---: | ---: | ---: |
| Tokens, no commander, first query | 22.61 s | 19.45 s | 14.34 MB | 603 ms | 307 MiB |
| Tokens, Kenrith | 15.55 s | 14.78 s | 13.60 MB | 171 ms | 569 MiB |
| Restricted haste, no commander | 14.89 s | 13.63 s | 14.51 MB | 141 ms | 530 MiB |
| Restricted haste, Judith | 5.15 s | 4.91 s | 11.38 MB | 116 ms | 437 MiB |
| Tokens and printed Creature, no commander | 14.51 s | 13.65 s | 22.62 MB | 246 ms | 541 MiB |
| Tokens and printed Creature, Krenko | 2.84 s | 2.62 s | 12.40 MB | 121 ms | 454 MiB |

Doomed Dissenter and Bitter Reunion inspection took 14–45 ms across sampled eligible and out-of-scope details. Highest sampled heap use across 26 queries was 619 MiB. The bounded extraction and selected-card reconstruction strategy is unchanged.

### Reproduce a query

Set `"commander": null` in the [schema-1 composition example](COMPOSED_DISCOVER.md#reproduction-and-verification). For HTTP, POST the expression to `/api/v1/composition` and GET `/api/v1/compositions/<runId>/report`. Use `/cards/<index>` under the same run for a card's evidence. All measured expressions are retained in the receipt. To reproduce a scoped comparison, rerun the same terms with the named commander. In the Commander-independent report, take `ELIGIBLE` rows with `identityAuthoritative: true` and a `colorIdentity` subset of the selected `allowedIdentity`. Compare their card indexes, physical identities, component evidence, verdicts and qualification with the selected report's `ELIGIBLE` rows. The comparison uses the existing findings and eligibility metadata.

## Commander exploration follow-up

The candidate browser implements this follow-up on the expanded December catalog. The measurements below describe PR #95's original population. [Commander candidate exploration](COMMANDER_CANDIDATE_EXPLORATION.md)

The existing Commander inventory supplies the bounded single-commander selection gate, blocked configurations and missing or unresolved native associations. The dated source inventory in the [global coverage report](GLOBAL_COMMANDER_COVERAGE.md) recorded 1,466 passing candidates out of 3,436 SDK-identified single candidates. This measurement describes the dated snapshot and the current single-commander selection boundary.

The objective-first findings can already answer two independent questions. On token creation, Krenko's own card has a matching pathway, while Judith and Kenrith are unexamined for that objective. Their permitted pools contain 241, 455 and 1,526 confirmed roots respectively, including the commander root if it matches. Only 29 of the 32 possible color masks occurred among the authoritative token matches. Summing those bins reproduced all three permitted-pool counts. The other 55 Commander-independent token matches had incomplete color identity. Deck suitability, access and performance remain unassessed.

A small next increment would let players browse selectable commanders alphabetically with two separate fields. One shows the commander's own objective contributions. The other shows the number of matching integrated cards within its allowed identity. Grouping evaluated card rows by authoritative color mask enables exact subset counts for at most 32 masks after one mechanical run. Applying the selection gate separately preserves blocked and unresolved candidates. Players could inspect exact own-card evidence and apply a candidate using the existing scope transition. One mechanical extraction can serve the whole browse view. Contextual deck suitability stays unassessed.

## Verification

The application baseline was `359db7c59465049fae063dae5b8b05c6b1bbcf71`. Kotlin, the installed CLI and the isolated runtime used `89d7ccd4292cc36f965c07a27faba19a249e0e4e` on Temurin 25.0.4.1 and the clean Argentum `app-stable` checkout at `0878d800edbec56f0c82dac080ae4fec32816b5f`. The final frontend screenshot build is `034f6d21fbed6891d0c89c1a4f6c4a493885f0c1`. That follow-up changes only the Compose commander field sizing.

- `.\dev.ps1 test --rerun` passed 1,091 tests across 161 classes, with one existing opt-in objective-construction catalog experiment skipped. The full run took 20m 7s.
- `.\dev.ps1 installDist` and `pnpm --dir web build` passed. The installed CLI produced a byte-identical Commander-independent restricted-haste export and the same Bitter Reunion evidence as Explorer.
- All 18 predefined reports for Judith, Krenko and Kenrith matched the unmodified baseline byte for byte. The retained baseline build was `23a5db2dca9f6dd5ccedcf3b25b2b47cbeade995`. Its runtime source and engine match the verified application `main` baseline. The individual report hashes are in the measurement receipt.
- Twenty existing selected-commander configured and composed reports matched their retained reports apart from the application revision field. The cases include counter recipient variants, characteristic and keyword changes, power-4 states and compositions.
- `bash scripts/verify.sh catalog` passed current comparison and benchmarks. Its historical fingerprint comparison reported the same divergence already present on the baseline. The archived reports were preserved.
- The installed `audit diff` decoded the retained Judith token reports and found zero differences. `research death-interaction` decoded the retained Viscera Seer and Pitiless Plunderer observation with unchanged evidence.
- Twenty-three relevant Edge tests passed against running Explorer. They covered interface behavior, existing composition and configured families, and the unscoped → Krenko → Judith → unscoped transition. The transition passed again on the final frontend bundle with the 390 px check.
- An initial unsupported Gradle wrapper task was replaced with the documented entry points. Initial compilation exposed selected-only audit and test callers that needed to require a selected commander. The corrected build passed compilation. The first screenshots showed a clipped commander name on narrow screens. The final bundle uses a flexible field and the recaptured images show the complete name. The browser run targeted Discover. Native execution used the existing Kotlin scenarios.

## Running Explorer

Both views show the same Include and Require expression and its separate reasons. [Desktop without a commander](evidence/objective-first-desktop.jpg) · [390 px after selecting Judith](evidence/objective-first-selected-narrow.jpg)
