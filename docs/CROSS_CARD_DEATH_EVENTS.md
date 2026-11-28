# Cross-card death events

The shared evaluator relates a particular activation's sacrifice fact to one independently declared battlefield death trigger. It carries the producer payment path, responder action path, native trigger and the existing `EventOutcome` records. Supported structural witnesses keep the paying player, the victim's prior controller and owner, and the responder's controller distinct. A MATCH describes a possible interaction under those assignments. The required target, chosen payment, real graveyard departure, trigger placement and eventual operations are separate checkpoints. [Frozen printings, rulings and native hashes](../src/test/resources/regression/cross-card-death-sources.json) · [Comprehensive Rules 700.4 and 701.21a](https://media.wizards.com/2026/downloads/MagicCompRules%2020261106.txt)

```powershell
mtg-assistant research death-interaction --producer 'Mogg Fanatic' --responder 'Zulaport Cutthroat' --output pair.json
mtg-assistant research death-interaction --producer 'Mogg Fanatic' --responder 'Blood Artist' --controller OPPONENT --output opposing.json
mtg-assistant research death-event-census --output census.json
```

The pair command accepts a native producer action path and explicit victim, token and owner constraints. `--observations` accepts a revision-bound native scenario receipt. The report carries the receipt's application revision separately and filters observations by exact fact and action IDs, engine revision and the requested assignments.

Native observations require the accepted activation, correct activated stack snapshot, an explicit native sacrifice payment and the same object's actual battlefield departure. The observer binds the responder to the native trigger stack's captured source, controller and triggering object generation. A successful placement can later fizzle. Observed life change, draw and token arrivals are captured on a separate resolution transition. A paid sacrifice redirected to exile supplies no creature death.

The compiled baseline was application `326e7af7f3f981cf78f32068c643521d9405b4f7` with clean sibling Argentum `0878d800edbec56f0c82dac080ae4fec32816b5f`.
