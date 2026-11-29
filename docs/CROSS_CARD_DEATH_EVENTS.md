# Cross-card death events

The shared evaluator relates a particular activation's sacrifice fact to one independently declared battlefield death trigger. It carries the producer payment path, responder action path, native trigger and the existing `EventOutcome` records. Supported structural witnesses keep the paying player, the victim's prior controller and owner, and the responder's controller distinct. A MATCH describes a possible interaction under those assignments. The required target, chosen payment, real graveyard departure, trigger placement and eventual operations are separate checkpoints. [Frozen printings, rulings and native hashes](../src/test/resources/regression/cross-card-death-sources.json) · [Comprehensive Rules 700.4 and 701.21a](https://media.wizards.com/2026/downloads/MagicCompRules%2020261106.txt)

```powershell
mtg-assistant research death-interaction --producer 'Mogg Fanatic' --responder 'Zulaport Cutthroat' --output pair.json
mtg-assistant research death-interaction --producer 'Mogg Fanatic' --responder 'Blood Artist' --controller OPPONENT --observations docs/evidence/cross-card-death-native.json --output opposing.json
mtg-assistant research death-event-census --output census.json
```

The pair command accepts a native producer action path and explicit victim, token and owner constraints. `--observations` accepts a revision-bound native scenario receipt. The report carries the receipt's application revision separately and filters observations by exact fact and action IDs, engine revision and the requested assignments.

Native observations require the accepted activation, correct activated stack snapshot, an explicit native sacrifice payment and the same object's actual battlefield departure. The observer binds the responder to the native trigger stack's captured source, controller and triggering object generation. A successful placement can later fizzle. Observed life change, draw and token arrivals are captured on a separate resolution transition. A paid sacrifice redirected to exile supplies no creature death.

The compiled baseline was application `326e7af7f3f981cf78f32068c643521d9405b4f7` with clean sibling Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`.

## Native controls

| Control | Native observation |
| --- | --- |
| Viscera Seer with Zulaport Cutthroat, Pitiless Plunderer and Grim Haruspex | Sacrificing a Soldier token creates two separately identified Zulaport triggers and one Pitiless trigger. Haruspex excludes it. Sacrificing a nontoken creature adds a separate Haruspex trigger. The respective resolutions record life loss and gain, Treasure creation and draw. |
| Mogg Fanatic with Zulaport Cutthroat | A missing mandatory target prevents activation and payment. With a legal target, Fanatic pays itself. Zulaport's trigger is above Fanatic's activation and resolves first. Fanatic's damage resolves separately. |
| Viscera Seer with Haruspex and Doomed Dissenter | Haruspex excludes its own death. Dissenter's self-bound trigger responds to its own death and creates a Zombie. Zulaport responds in both cases. |
| Mogg Fanatic with opposing Blood Artist and Zulaport Cutthroat | Blood Artist sees an opposing creature death and its own controller announces the target. The separately controlled Zulaport rejects the same event. In a second run, Leyline of Sanctity makes the chosen player illegal before resolution. The recorded Blood Artist trigger fizzles and causes no life change. |
| Viscera Seer with a borrowed creature | The engine rejects the chosen payment while the opponent controls Hill Giant. After Flash Conscription, the payer controls the departing creature and qualifies for Zulaport's trigger. The creature goes to its owner's graveyard. |
| Viscera Seer with Rest in Peace and Pitiless Plunderer | The sacrifice is paid and the creature moves to exile. The graveyard-dependent response is absent. |

The six native scenarios retain 19 response records across nine accepted payments. Fourteen exact trigger placements led to thirteen witnessed resolutions and one fizzle. Five records show excluded responses. The same-name responders had different source generations and stack IDs. A wrong-generation query remains UNKNOWN. A structural matrix separately checks twelve explicit assignments and yields five MATCH, five NO_MATCH and two UNKNOWN evaluations. Those assignments include incompatible source roles and unsupported non-sacrifice and sacrifice-event trigger shapes. [Native receipt](evidence/cross-card-death-native.json)

## Compiled coverage

The installed census walked 21,699 physical definitions once. It counts each independently authored sacrifice fact or candidate trigger, including out-of-scope declarations that explain the UNKNOWN boundary.

| Population | Physical cards | Actions | Declarations | MATCH | NO_MATCH | UNKNOWN |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Sacrifice facts | 1,995 | 2,088 | 2,162 | 129 | 0 | 2,033 |
| Root death-overlapping trigger candidates | 1,149 | 1,184 | 1,184 | 311 | 3 | 870 |

Supported producing declarations include 67 self-sacrifices and 62 single chosen controlled-creature payments. Supported responding declarations include 230 SELF, 51 ANY and 30 OTHER death bindings. Of the 311 bounded responders, 302 accept a controlled nontoken witness and 277 accept a controlled token witness. Thirty accept an opposing nontoken and 24 accept an opposing token. These witness populations overlap. The native response records reuse 150 token, 55 draw, 51 life-gain, 42 life-loss, 43 player-damage and six forced-sacrifice outcome links.

The unmodeled populations include compound or casting payments, nonbattlefield and mana activations, unsupported filters or active zones, native trigger conditions, and effects outside the available event-outcome links. Sacrifice events, batch death events and unrestricted zone changes stay distinct from the bounded graveyard-departure join. Exact attribution requires a unique native transaction with both object generations. Resolution receipts observe the supported outcomes in that resolution transaction. A subsequent activation from a created token would require its own native witness. [Census and native pattern counts](evidence/cross-card-death-census.json)

## Discover and verification

The tested application was `cd4646f606501b820836735512a57b945ef46dbc` on Temurin 25.0.4.1, with clean sibling Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`. The baseline reports use the identical source tree of merged PR #72. All 18 candidate reports match the baseline byte for byte, including eligibility, admissions, verdicts, facts, grants, targets, collections and historical assurance. Judith contributed 7,728 eligible physical cards, Krenko 4,308, and Kenrith 20,143 for each objective. [Full report fingerprints](evidence/cross-card-death-discover.json)

`scripts/bootstrap.ps1` installed the exact candidate CLI. Seventeen bootstrap guards and three Oracle snapshot guards passed. The current catalog gate passed with zero confirmed benchmark mismatches. Its historical exact fingerprints continue to refer to their original engine and benchmark. The installed 1 GiB CLI decoded and compared distinct full-size Judith token reports and returned an equal population with zero changes.

The production frontend build, eight interface tests and all 18 live Edge tests passed. The live tests exercised Mogg Fanatic's native payment and target rejection, among other controls. Explorer health identified the exact pair and `jcmd` measured a 1,073,741,824-byte maximum heap. The new pair relationship is exposed through the installed research CLI. Six installed pair checks exercised structural verdicts and selected native observations.

The initial Kotlin compile needed an explicit null check for the sacrifice event. A focused token run then exposed a lookup that required a separate owner component. The observer now reads the same card-owner field Argentum uses to construct the departure. The next run found that the local scenario registry lacked the predefined Treasure; the corrected fixture registers the native templates and observes both Treasure arrivals. Windows guard tests passed after using Git Bash, and live Explorer checks passed on the explicit loopback listener after the first health poll timed out.

Two overlapping Gradle invocations collided while finalizing their shared test-result binaries. The isolated `dev.ps1 test --rerun` completed successfully with 936 passing tests across 132 classes and zero failures, errors or skips. Its `+dirty` build metadata reflects edits limited to two documentation files. Production and test sources match the clean installed revision. The isolated run reproduced the native receipt's placement and resolution verdicts. Existing source-fidelity and qualification records retain their original scope. [Verification and retry receipt](evidence/cross-card-death-verification.json)

## Next research question

Trace one observed resource into a separate legal payment. Pitiless Plunderer already supplies the creation checkpoint and native Treasure identity. Its actual mana activation and use in a paid cost would test whether the application can preserve resource identity and consumption through a different event family.
