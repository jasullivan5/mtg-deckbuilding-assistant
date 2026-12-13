# Attachment relationships and contextual prerequisites

PR #116 found a native protective path for Goblin Caves while discovery left it unexamined, and left Champion’s Helm unresolved. This investigation adds a shared interpretation for fixed stat changes and direct keyword grants that depend on a bounded Aura or Equipment relationship. The relationship belongs to the card's existing root action. Each contribution points to its native declaration, with a separate recipient selector, condition and continuous evaluation checkpoint. Existing configured power, toughness and keyword queries consume the same evidence. Admission still uses the existing direction, keyword, recipient and duration rules. [Pressure-response evidence](MODEL_C_PRESSURE_RESPONSE.md)

The [Model A direction](OBJECTIVE_MODEL.md) now makes verification, complementary capability recognition, contextual evaluation and outcome explanation explicit reasons to develop reusable interpretation. Any gains in gameplay search efficiency remain a research hypothesis.

## Source and native controls

The [source cohort](../src/test/resources/regression/attachment-context-sources.json) binds snapshot printings and Oracle text to the corresponding native definitions, paths and hashes. The test scenarios are bounded author evidence. They establish specific native behavior and do not change independent qualification.

| Card | Attachment prerequisite | Contribution prerequisite and recipient |
| --- | --- | --- |
| Goblin Caves | Aura can legally enchant a land. | Its current host must be a basic Mountain for Goblin creatures on either side to get +0/+2. The affected group is separate from the land. |
| Goblin Shrine | Aura can legally enchant a land. | Same host predicate and Goblin group, with +1/+0. The separate departure trigger remains its own declaration. |
| Champion's Helm | A native normal equip route costs {1} at sorcery timing and selects a creature you control. | A legal current creature host gets +2/+2. Hexproof independently requires the host to be legendary. The equip targeting restriction governs establishment and host control can later change. |
| Sword of the Animist | Normal equip costs {2}. | +1/+1 to the current creature host. Its attack trigger is separate. |
| Holy Strength and Flight | Aura enchants a creature. | The current host gets +1/+2 or flying respectively. |
| Blackblade Reforged | Native attachment routes remain in the source record. | The land-scaled stat change remains outside the fixed-delta subset. |

The native checkpoints use real casts and equip activations after preparing hands, battlefields and mana. Goblin Caves attached to a Mountain, a Forest and a nonbasic Mountain. Only the basic Mountain enabled the contribution. Goblin Pikers on both sides reached three toughness, while the non-Goblin was unchanged. Sea’s Claim changed the original Mountain to Island without breaking the Caves attachment, and the Goblins returned to one toughness. Stone Rain then removed the host.

Champion's Helm needed both a cast and a paid, legal equip. An opposing target and an unfunded equip were rejected. A nonlegendary host got the stat bonus and lacked hexproof. A legendary host reached five toughness. An opposing Shock was rejected before any control change. Switcheroo then moved control of the equipped host while keeping the attachment and projected hexproof. Shatter removed the Equipment, the host returned to its original toughness, and an opposing Shock could target it.

**Native targeting discrepancy after control transfer.** The former controller’s Shock could be announced against the equipped creature even though Argentum projected hexproof and the new controller. The independent branch recorded Shock listing the creature and accepting the cast, followed by a native fizzle with no damage. At that checkpoint the stored controller and caster were `e0` and the projected controller was `e1`. The announcement validator reads the stored controller component. Resolution checks the projected controller. The source and application retain the conditional hexproof relationship and the scenario records this engine defect separately. [Native announcement validator](https://github.com/jasullivan5/argentum-engine/blob/67524460605edf4fc8113f1588b886f911480449/rules-engine/src/main/kotlin/com/wingedsheep/engine/mechanics/targeting/TargetValidator.kt#L684) · [Native resolution validator](https://github.com/jasullivan5/argentum-engine/blob/67524460605edf4fc8113f1588b886f911480449/rules-engine/src/main/kotlin/com/wingedsheep/engine/mechanics/stack/ResolutionTargetValidator.kt#L338)

The same facts distinguish several opportunities for a later checkpoint probe. Caves can have a legal landing spot while its group bonus is inactive. Helm can upgrade a nonlegendary host while leaving it targetable. Removing a host can switch off an entire group contribution. The current-state helper asks Argentum about attachment legality, evaluates the recorded native host condition, and checks the supplied recipient separately. Native state projections and submitted actions established the actual effects above. These checks supply explanatory context and leave decision selection to future experiments.

## Unchanged populations

The same exact physical identities, effective eligibility and objective requests were used on both revisions. The [comparison receipt](evidence/attachment-context-comparison.json) lists the population digests, all card verdict changes and matching pathway totals. These are per-objective counts and can overlap. No previously matching card or pathway was lost. The unrelated death and token controls retained identical candidate rows.

| Commander and eligible population | Ongoing query | Matching cards before → after |
| --- | --- | ---: |
| Krenko · 4,843 | Increase own toughness | 16 → 156 |
| Krenko · 4,843 | Grant own hexproof | 1 → 5 |
| Krenko · 4,843 | Increase opposing toughness | 1 → 137 |
| Krenko · 4,843 | Grant opposing hexproof | 0 → 4 |
| Kenrith · 22,446 | Increase own power | 188 → 655 |
| Kenrith · 22,446 | Grant own flying | 11 → 85 |
| Krenko · 4,843 | Nontoken death control | 292 → 292 |
| Krenko · 4,843 | Creature token control | 278 → 278 |

Goblin Caves went from unexamined to matching toughness for both controllers. Champion's Helm went from UNKNOWN to MATCH on both of its relevant declarations. Cartouche of Zeal stayed outside the opposing-toughness match because its enchant restriction requires a creature you control. Ordinary Equipment can remain attached after a control change, so an opposing-host match represents that possible ongoing contribution even when the equip activation targets your own creature.

Favor of Jukai changed from NO_MATCH to UNKNOWN for ongoing power. The baseline saw its duration-limited channel effect. The candidate also exposes the ongoing conditional modification, with its artifact-or-creature enchant restriction still unresolved. The new rows measure structural coverage and require separate native observation for each card's realized effect.

## Boundaries and next increment

The bounded recipient shapes include exact attached-creature filters and existing supported battlefield groups gated by a basic-land host. Supported attached-host conditions are positive printed-characteristic predicates in the existing bounded filter family, including legendary. A native witness can establish compatibility without establishing that a deck can assemble the resources or sustain the attachment. Complex equip restrictions, dynamic stats, attached keyword removal, layered condition interactions and unsupported enchant requirements remain outside the verified subset. The context observer is scoped to a front-definition source and reports necessary prerequisites separately from final native characteristics.

- **Model A.** Review the announcement and resolution discrepancy against the exact native sequence in this study. Keep source, host and recipient bindings independent when extending the interpretation.
- **Model B.** Favor of Jukai provides a concrete next case for a bounded union enchant restriction. Expand beyond fixed deltas when an objective has a bounded native quantity witness.
- **Model C.** Use the native checkpoints to identify when the host, gate and affected group exist together. A future allocation comparison can test whether those observations find more attributable opportunities at matched cost. This study establishes the signals and does not measure that gain.

## Reproduction

Baseline application `b2c537e5a847036e8efd4786d9369ef645669ba8`. Final tested and measured candidate `64221034304a919901c22872806067ed590b5d28`. Clean Argentum app-stable `67524460605edf4fc8113f1588b886f911480449` on both. The runs used Temurin 25.0.4.1+1-LTS on Windows with the normal installed-CLI defaults. The installed candidate reports the tested commit with a `+dirty` suffix from pending report and comparison-script edits. The measured Kotlin source was committed. Use a fresh output directory from the candidate root.

```powershell
git worktree add --detach ../mtg-attachment-context-baseline b2c537e5a847036e8efd4786d9369ef645669ba8
Push-Location ../mtg-attachment-context-baseline
.\dev.ps1 installDist --offline
Pop-Location
.\dev.ps1 installDist --offline ':assistant:test'

$root = Join-Path (Get-Location) 'generated/attachment-context'
New-Item -ItemType Directory -Force "$root/baseline", "$root/candidate" | Out-Null
$cells = Get-Content docs/evidence/attachment-context-requests.json -Raw | ConvertFrom-Json -AsHashtable
foreach ($cell in $cells.GetEnumerator()) {
    $request = "$root/$($cell.Key).json"
    $cell.Value | ConvertTo-Json -Depth 12 | Set-Content -Encoding utf8 $request
    & ../mtg-attachment-context-baseline/build/install/mtg-assistant/bin/mtg-assistant.bat research compose --request $request --output "$root/baseline/$($cell.Key).json"
    & ./build/install/mtg-assistant/bin/mtg-assistant.bat research compose --request $request --output "$root/candidate/$($cell.Key).json"
}
python scripts/compare-attachment-context.py "$root/baseline" "$root/candidate" "$root/comparison.json"
```

The final distribution build and default full application suite passed in 17 minutes 12 seconds. JUnit recorded 1,147 passes, zero failures, and one skip across 173 suites. The skipped production-population objective-construction experiment requires an explicit `objectiveConstructionOutput` property. The four unchanged-population CLI comparisons above passed independently. Browser automation and the standalone engine suite were outside this run.

The earlier complete run at `9b97c25` exposed a changed keyword-removal expectation for Starforged Sword. The final source limits the new keyword projection to grants and preserves the existing removal assertions. Earlier test fixture attempts exposed priority sequencing errors before the isolated control verified the native announcement discrepancy. Re-run the native scenarios alone with `.\dev.ps1 test --offline --tests '*AttachmentContributionScenarioTest'`.
