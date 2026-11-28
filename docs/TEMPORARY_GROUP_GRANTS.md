# Temporary group grants at resolution

The shared temporary-grant walker retains the native group declaration and the receiving-source ability body. The group variant records the exact native filter and separate filter and execution-checkpoint verdicts. A structural MATCH describes a possible relationship. At execution, a group can be empty or have several recipients. The declaration's controller restriction applies to membership when the grant is created.

A completed direct untargeted spell or ordinary ability can furnish the grant executor's input checkpoint. The observer uses Argentum's own battlefield-filter helper with the captured resolving source and controller. It checks the full multiset of matching native grant entries for one additional entry per expected object and verifies exact battlefield generations. The result records the resolution and each observed recipient, controller and native entry. A completed empty group has a witness with no members.

The per-recipient observer uses the recorded generation and current native grant store. Later entrants or characteristic and control changes cannot rewrite the original membership. Later activation still uses the recipient's current controller, native cost and targets. Equal runtime entries retain their multiplicities and make exact supplier attribution UNKNOWN. Cleanup and stack persistence reuse the single-recipient lifecycle.

Ordered effects may alter the battlefield before granting the ability. The engine exposes no intermediate grant checkpoint in the paired transaction, so those instructions retain UNKNOWN concrete membership. Saga paths, changed spell text, off-path bindings and durations beyond end of turn stay bounded in the same way. The compiled baseline was application `3423d900102a94c1df30cc18d4f98403ae90a110` with clean Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. [Frozen printings, rulings and native hashes](../src/test/resources/regression/temporary-group-grant-sources.json) · [Comprehensive Rules 611.2c and 611.3a](https://media.wizards.com/2026/downloads/MagicCompRules%2020261106.txt)

## Native observations

| Control | Observation |
| --- | --- |
| Gruesome Slaughter | The native resolution creates entries for the caster's Memnite and Palladium Myr. It excludes a colored creature and an opposing Memnite. Two activations tap the individual recipients and deal one and two damage from their own sources. A later native Memnite gets Cryptolith Rite's static grant and no Slaughter grant. Cleanup ends use of the Slaughter ability. A separate resolution completes with an empty group. |
| Characteristics and controller | Blind Seer makes a previously granted Palladium Myr blue. Flash Conscription changes its controller. The same object keeps the ability and the new controller activates it. Cloudshift renews the object and removes the grant. The already-stacked activation retains its captured source and resolves independently. |
| Lorehold Apprentice | The first real magecraft trigger creates two Spirit entries and excludes an unrelated creature. One Spirit taps and deals one damage. A later Lantern Kami has no earlier grant. The next magecraft resolution moves the two original counts from one to two and the new member's count from zero to one. A native activation succeeds with equal entries present, and exact supplier attribution is UNKNOWN. The accompanying Run Wild resolves with its original single-recipient semantics. |
| Sorin, Vampire Lord | The native loyalty activation creates a grant on the caster's Vampire Nighthawk. Its tap ability changes control of an opposing creature. Cleanup removes the ability grant and the changed projected controller persists. |
| Firja's Retribution | The native chapter II creates an entry for the existing Angel. A later Angel has no earlier grant. The current observer retains UNKNOWN exact chapter creation. |
| Shade's Breath | The native spell changes the caster's creature to a black Shade and adds an entry. It excludes the opposing creature. The current observer retains UNKNOWN exact intermediate membership for the ordered instruction. |

The seven native scenarios assert six attributed group resolutions, including one empty group, and nine per-recipient additions. Five native activations have exact recipient and supplier attribution. One further accepted activation has ambiguous supplier attribution. Three recipient entries have attributed cleanup expiry, and one native stack obligation survives renewal. The two structural tests verify the frozen hashes, exact paths and filters, unknown durations, nested body isolation and backward-compatible serialization. These controls establish bounded evidence. They preserve existing source-fidelity and qualification decisions.


## Compiled coverage

The fresh baseline and candidate censuses ran from installed builds at 1 GiB. Both cover 21,699 physical cards and 22,487 authoring containers. They agree on all 11 authored group declarations across 10 physical cards and 10 authoring containers. The candidate keeps all 11 rows, including the back face of Vorinclex. Both existing single-recipient inventories agree exactly.

| Group declaration evidence | Baseline | Candidate |
| --- | ---: | ---: |
| Traversed declarations | 0 | 11 |
| Supported native group filters | 0 | 11 |
| Bounded resolution-time creation paths | 0 | 5 |
| Nested ability bodies with mechanical facts | 0 | 6 |

The five creation paths are Divergent Growth, Gruesome Slaughter, Lorehold Apprentice, Psychic Trance and Sorin. Nine declarations use end of turn. The other six paths retain UNKNOWN exact membership, including two with `UntilYourNextTurn` and four end-of-turn declarations whose Saga or ordered execution checkpoint is outside the observer. The census retains the exact paths and reasons for all 11 declarations. The five structurally supported paths are a separate unit from the six native resolution observations.

## Discover and verification

The tested application was `306d6228a2bbad8bc4fdc093496579d8b0b94fbb` on Temurin 25.0.4.1 with clean sibling Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. The branch is based on merged PR #71. The baseline exports and census use the same application tree content.

| Commander | Eligible physical cards | Group records added per objective |
| --- | ---: | ---: |
| Judith, the Scourge Diva | 7,728 | 3 |
| Krenko, Mob Boss | 4,308 | 1 |
| Kenrith, the Returned King | 20,143 | 10 |

All 18 comparisons match the prior report fields, including effective eligibility, verdicts, admissions, intrinsic actions, earlier grant records, target and collection evidence, and historical assurance. Added bodies stay nested under their group instruction. The same group records appear across each commander's six objectives.

The Windows bootstrap installed the exact candidate CLI. Seventeen bootstrap guards and three Oracle snapshot guards passed. `bash scripts/verify.sh catalog` passed with zero confirmed benchmark mismatches and an empty self-diff. The installed command compared distinct full-size baseline and candidate Judith token reports at its default 1 GiB heap and returned zero recorded changes. Historical fingerprints retain their original comparison basis.

The first focused run exposed two fixture issues. Ray of Command was absent from the integrated catalog, so the corrected fixture uses Flash Conscription. For Sorin's control outcome, the corrected test reads projected control instead of the raw controller component. All 18 focused checks passed on rerun.

The complete `dev.ps1 test --rerun` suite passed 928 tests across 130 classes with zero failures or skips. The build includes the seven native scenarios and two structural tests. The production frontend compiled and eight interface checks passed.

All 18 live Edge tests passed. Explorer health confirmed the tested application and engine revisions, and `jcmd` measured a 1,073,741,824 byte maximum heap. A real Kenrith run returned group paths and filters for Firja's Retribution, Lorehold Apprentice, Shade's Breath and Sorin. It retained Gruesome Slaughter's pre-existing UNKNOWN deck eligibility. The returned grant records kept UNKNOWN source fidelity and their granted body facts stayed outside the intrinsic list.

[Verification receipt](evidence/temporary-group-grants-verification.json) · [Compiled group census and exact paths](evidence/temporary-group-grants-inventory.json) · [All 18 Discover comparisons](evidence/temporary-group-grants-discover.json)

## Next research question

Direct Saga provenance is the strongest next bounded check. Firja's chapter is already covered by real native execution and isolates the missing chapter-to-instruction binding with familiar end-of-turn semantics. The ordered family needs a reliable intermediate-state checkpoint before its membership can be observed. Additional durations and broader causal composition can build on those narrower witnesses.
