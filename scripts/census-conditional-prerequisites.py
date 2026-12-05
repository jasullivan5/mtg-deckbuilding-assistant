"""Inventory conditional declaration paths and guarded outcomes in a retained Discover export."""

from collections import Counter, defaultdict
import json
from pathlib import Path
from runpy import run_path
import sys

nodes = run_path(str(Path(__file__).with_name("census-action-local-quantities.py")))["nodes"]


def under(path, branch):
    return path == branch or path.startswith((branch + ".", branch + "["))


def census(report):
    native = defaultdict(set)
    guarded = defaultdict(set)
    measured = Counter()
    cards, measured_actions, linked_facts, linked_outcomes = set(), set(), set(), set()
    outcomes = defaultdict(list)
    for outcome in report["eventOutcomes"]:
        outcomes[outcome["actionId"]].append(outcome)
    for action in report["actions"]:
        root = action["path"]
        if root == "script":
            continue
        card, face = action["card"], action["face"]

        def add(kind, path, branch=None):
            native[kind].add((card, face, path))
            if branch:
                for outcome in outcomes[action["id"]]:
                    if under(outcome["path"], branch):
                        guarded[(kind, outcome["confidence"], outcome["kind"])].add(outcome["id"])

        for path, value in nodes(action["native"], root):
            path = path.replace("script.spell.spellEffect", "script.spellEffect", 1)
            gate = value.get("gate")
            if isinstance(gate, dict) and gate.get("type", "").startswith("Gate."):
                condition = gate.get("condition")
                kind = gate["type"]
                if condition:
                    kind += "/" + condition["type"]
                    if condition["type"] == "Compare":
                        kind += "/" + condition["left"]["type"]
                add(kind, path + ".gate", path + ".then")
                if value.get("otherwise"):
                    add(kind, path + ".gate", path + ".otherwise")
            for key in ("interveningIf", "triggerRestriction", "activationCondition", "activationRestriction"):
                condition = value.get(key)
                if isinstance(condition, dict):
                    add(key + "/" + condition["type"], path + "." + key, path + ".effect")
            if value.get("type") in {"ActivationOnlyIfCondition", "CastOnlyIfCondition"}:
                add(value["type"] + "/" + value["condition"]["type"], path + ".condition")
            if value.get("type") in {"ConditionalOnCollection", "PayOrSuffer"}:
                add(value["type"], path, path)
        for row in action.get("populationPrerequisites", []):
            cards.add(card)
            measured_actions.add(action["id"])
            measured["records"] += 1
            measured["checkpoint/" + row["checkpoint"]] += 1
            measured["falseBranches"] += row.get("whenFalsePath") is not None
            for key in ("trueLinks", "falseLinks"):
                links = row.get(key, {})
                measured["factLinks"] += len(links.get("factIds", ()))
                measured["outcomeLinks"] += len(links.get("eventOutcomeIds", ()))
                linked_facts.update(links.get("factIds", ()))
                linked_outcomes.update(links.get("eventOutcomeIds", ()))
    return {
        "eligibleCards": len(report["mechanicalInputCards"]),
        "engine": report["argentumCommit"],
        "declarations": {key: {"paths": len(rows), "cards": len({row[0] for row in rows})}
                         for key, rows in sorted(native.items())},
        "guardedOutcomes": {"/".join(key): len(rows) for key, rows in sorted(guarded.items())},
        "populationPrerequisites": {"cards": len(cards), "actions": len(measured_actions),
            "distinctFacts": len(linked_facts), "distinctOutcomes": len(linked_outcomes),
            "qualifiedIndependentPopulationOutcomes": sum(
                o.get("independentPopulationPrerequisite") is not None for o in report["eventOutcomes"]
            ), **measured},
    }


if __name__ == "__main__":
    source, output = map(Path, sys.argv[1:])
    output.write_text(json.dumps(census(json.loads(source.read_bytes())), indent=2) + "\n", encoding="utf-8")
