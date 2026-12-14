# Native targeting after a control change

Application PR #118 preserved a failure on Argentum `67524460605edf4fc8113f1588b886f911480449`. Switcheroo changed the current controller of the creature equipped with Champion's Helm. The former controller could announce Shock, and resolution rejected the target. The original observation remains in the [attachment report](ATTACHMENT_CONTEXT.md).

Hexproof follows the permanent's current controller for both ordinary and source-qualified forms. Shroud prohibits targeting from either side. A spell's target is checked again at resolution, so an intervening control change can invalidate an originally legal target. [Magic Comprehensive Rules](https://media.wizards.com/2026/downloads/MagicCompRules%2020261106.pdf)

## Root cause and correction

A control-changing continuous effect updates the projection while leaving the stored controller component and owner intact. TargetFinder and the legal-action utilities used the stored controller in several permanent target paths. Announcement validation also used stored control for ordinary and qualified hexproof. Resolution already used projected control. Both offer and announcement could therefore agree on the wrong result.

The three native callers now take the target's controller from the existing projection, with the same stored-component fallback as resolution. Timing, resource payment, ownership-based predicates and the shroud check retain their native paths. The related source-kind and opponent-card-type protection helpers already read the projected controller. The change is bounded to the observed battlefield controller reads.

## Native evidence

The independent reproduction used engine test-only commit `c7c24d9d9a5c3afb0e3b0d3dacf2ea1eeacc5498`, whose production source matches app-stable `67524460605edf4fc8113f1588b886f911480449`. Two cases failed on that baseline. Ordinary hexproof and hexproof from red or blue both let the former controller target the transferred permanent and denied matching spells and abilities to the new controller. Both the native offers and submitted actions showed the inversion. Shroud and the legal-announcement resolution control passed on the baseline.

The corrected candidate `aa6dbc4ebf42f8568f36a265332c601e01d25393` passed all 495 focused and related native tests. The representative controls use Shock and Prodigal Sorcerer for spells and activated abilities. The test gives each actor priority on a separate copy of the same empty-stack state, and the qualified fixture adds a native red-or-blue hexproof component directly. Giant Growth supplies a nonmatching green source for qualified hexproof. Rejected attempts preserve the complete starting state and emit no events, covering mana, cards and tapped resources together. An independent Shock announced legally before a control change still fizzles without damage if Switcheroo changes the target's controller while Shock waits on the stack.

## Application compatibility

The application baseline was `7d543116ffeb058ba51633e8bbb0bb9ac9621c06`. The coordinated application test source was `6a192e11f3b0403f4ed9e900861b7502f5cd6db2`. The strengthened attachment scenario requires the former controller's offer and direct cast to reject the target without state changes. It also requires the new controller's offer and cast to accept it.

The application package identifies engine candidate `aa6dbc4ebf42f8568f36a265332c601e01d25393` with implementation fingerprint `7f8bdcc7f994015af87a09e98a1d3ac533bebc8a93094638d0226eacbe68ffb0`.

The full Kotlin compatibility suite finished in 28m 16s with 1,147 passes, zero failures and one opt-in Objective Construction catalog experiment skipped. All five attachment-contribution scenarios passed. The verification used the focused native suite, with the full Argentum test suite and manually dispatched hosted workflows outside this run.

Bootstrap checks passed in Git Bash (17) and Windows PowerShell (12, with 5 Bash-only skips). The Oracle snapshot checks (3) and catalog comparison helper checks (5) passed.

The current catalog gate passed for all six Judith and Krenko queries with zero confirmed benchmark mismatches and an empty self-diff. The frozen whole-report fingerprints from engine `4133241856227d1d36269e92aaba633bbaf93f5c` differed. The gate retains the distinction in `generated/verification/catalog/comparison-summary.json`.

The Explorer production build passed, followed by 8 fixture tests and 18 live Edge tests. The live health endpoint reported the exact application and engine revisions above. The first live run failed two viewport variants of a Primer assertion that still expected wording replaced by `1775498`. The one-line test refresh in `a976bd314e13c915a7ab463011840cdbaddca07b` passed the full rerun against the same package.

## Reproduction

Use Temurin 25.0.4.1+1-LTS. The native command runs from the isolated engine checkout. Check out `c7c24d9d9a5c3afb0e3b0d3dacf2ea1eeacc5498` separately and run `just test-class ProjectedTargetControllerTest --offline --no-daemon --max-workers=2 --build-cache` to reproduce the two expected failures.

```bash
just test-class ProjectedTargetControllerTest --tests '*Target*Test' --tests '*Hexproof*Test' --tests '*SourceKindProtectionTest' --tests '*ControllerGrantFollowsProjectedControllerTest' --offline --no-daemon --max-workers=2 --build-cache
```

From the application checkout on Windows, set the candidate variables only for verification.

```powershell
$env:ARGENTUM_ENGINE_DIR = (Resolve-Path ../argentum-target-controller).Path
$env:ARGENTUM_CANDIDATE_REVISION = 'aa6dbc4ebf42f8568f36a265332c601e01d25393'
.\scripts\bootstrap.ps1 -NoBuild
.\dev.ps1 installDist --offline ':assistant:test' --rerun
```

Run the following checks with that same build. On Windows, set `MTG_TEST_BASH` to the Git Bash executable for the Bash bootstrap checks. Follow the [Explorer fixture and live browser procedure](EXPLORER.md#verification-and-reproduction) and verify both revisions at `/api/v1/health`.

```bash
python3 scripts/test-bootstrap.py
python3 scripts/test-oracle-snapshot.py
bash scripts/check-catalog.sh
```

The candidate environment variables can then be unset. Normal application builds continue to follow a clean engine app-stable.

Review the engine correction before accepting the dependent application assertions. The next useful gameplay check is a narrow attachment checkpoint with projected control and response timing. This run supplies revision-bound behavior evidence and confers no independent card qualification.