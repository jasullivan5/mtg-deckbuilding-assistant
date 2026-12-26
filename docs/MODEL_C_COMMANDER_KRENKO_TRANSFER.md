# Model C Commander coverage transfer to Krenko

## Population and method

The study uses the original 99-card Krenko, Mob Boss library in its established order. Effective Commander eligibility and native definitions are checked before execution. The two-seat shell is passive in one condition. In the other it stages the two existing combat defenders at the turn-four boundary and uses the same native blocking policy as the earlier Commander evaluation. This is a test of pressure from defenders with no replenishment and no opposing attacks. [Population](evidence/model-c/commander-populations.json) · [Combat resistance method](COMMANDER_EVALUATION.md#matched-native-combat-resistance)

Model A supplies native action identities and the effects and costs behind them. Model B runs the scoped creature-token, opponent damage and explicit life-loss objectives. The experiment uses the creature-token finding for admission. Activated producers match the discovered action's front-face ability index and native ID. Affordability and supported completions gate the branches. Only subsequent native submission and execution establish what happened. The receipt preserves the discovery verdicts and definition provenance separately.

The integrated evaluator admits four additional families at naturally occurring checkpoints. It compares a command cast or a supported producer cast with another available cast and passing, when available. It also compares supported non-sacrifice producer activations with alternative completions, casts and passing. At a supported attack declaration it varies inclusion of one available token and keeps native mandatory attackers fixed. Branches can follow a newly established producer to an activation or a produced token to combat availability. Selection and continuation use existing seeded coverage allocation and ordinary sampling between explicit choices.

The study runs 12 matched starts per condition with engine base `611000` and policy base `621000`, 40 turns, 1,800 submissions per trajectory, a 60-second broad sampling guard and one full broad replay per cell per allocation. Breadth uses up to 15 roots and 36 submissions per lane. Adaptive uses 10 roots and up to 144 submissions per lane. Both have 2,160 branch submissions available per condition. Each independent ordinary reference spends exactly its integrated arm's work in native submissions, with extra starts to absorb the branch budget. These are two allocations on the same 24 original histories. They provide one paired population and two views of conditional coverage.

The production ledger is opt-in. It records native offers by decision family, accepted cast and activation events, paid mana and tap cost, and resolution evidence. It reuses the ordinary evaluator's exact token-entry payoff linkage and combat controller and timestamp checks. For a direct activated token effect counting the controller's battlefield by type or subtype, it evaluates the native count or aggregate at the demonstrated resolution boundary. Quantities requiring additional decision bindings remain unassigned. Branches inherit the exact prior births of tokens still on the battlefield at the root. The receipt stores this evidence separately from production in the suffix. Entry-trigger announcements before the root can still limit attribution.

## Mechanical interpretation

Dragon Fodder and Krenko's Command are interchangeable at the level of their two-token instruction. Goblin Instigator reaches the same creature-token objective through an entry trigger and leaves a nontoken Goblin body. Those Goblins can feed a later Krenko count. Krenko's tapped activation reads its supported creature subtype aggregate at resolution, so a token can contribute while summoning sick or tapped. Goblin Warchief can change the entry-to-activation delay through haste and casting requirements through its spell discount. Impact Tremors can realize damage from a token's entry without waiting for an attack. Goblin War Strike offers another noncombat route using a Goblin count. These statements describe supported mechanical relationships. The matched results identify which relationships the workload actually exercised.

The prior integrated workflow supplied natural prefixes, opportunity reservoirs, fork and continuation handling, independent sampling, pressure control and shared replay. The transfer adds different mechanical admissions and a production-and-use ledger. Chosen sacrifice payments, death-response matching and commander-zone choices after a death remain in their existing specialist observer. The new ledger binds token birth and use through native resolution and object identities.

## Reproduction

Use JDK 25 and a clean sibling Argentum checkout. Run from the application directory with the production experiment flag. The exact request, source-linked paths and branch and replay budget receipts are kept with this report.

```powershell
$env:MODEL_C_PRODUCTION_COVERAGE = '1'
.\dev.ps1 test --offline --console=plain --tests '*CommanderCoverageTest' --tests '*CommanderEvaluationTest' --tests '*EvaluationAttributionTest' --tests '*NativeGameplayTest' --tests '*CommanderSacrificeConversionTest'
node docs/evidence/model-c/summarize-krenko-transfer.cjs build/test-results/test/TEST-dev.mtg.assistant.scenarios.CommanderCoverageTest.xml docs/evidence/model-c/krenko-transfer-receipt.json
```

[Runnable request](evidence/model-c/krenko-transfer-request.json) · [Comparative receipt](evidence/model-c/krenko-transfer-receipt.json)
