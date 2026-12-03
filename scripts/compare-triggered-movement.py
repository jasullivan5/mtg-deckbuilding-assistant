"""Count native movement instructions and event links in same-pool Discover exports."""

import argparse
from collections import Counter, defaultdict
import json
from pathlib import Path


OPERATIONS = {"MoveToZone", "MoveCollection", "ExileUntilLeaves", "ExileWithAurasNotingCounters"}


def declarations(node, path):
    if isinstance(node, dict):
        if node.get("type") in OPERATIONS:
            yield path, node
        for field, child in node.items():
            yield from declarations(child, f"{path}.{field}")
    elif isinstance(node, list):
        for index, child in enumerate(node):
            yield from declarations(child, f"{path}[{index}]")


def census(report):
    facts, outcomes, groups = defaultdict(list), defaultdict(list), defaultdict(list)
    for fact in report["facts"]:
        if fact["kind"] == "MOVE_OBJECT":
            facts[fact["actionId"], fact["path"]].append(fact)
    for outcome in report["eventOutcomes"]:
        if outcome["kind"] == "MOVE_OBJECT":
            outcomes[outcome["actionId"], outcome["path"]].append(outcome)
    for action in report["actions"]:
        ability = action["native"]
        if not isinstance(ability, dict):
            continue
        trigger = ability.get("trigger")
        if not trigger:
            continue
        for root in ("effect", "elseEffect"):
            for path, effect in declarations(ability.get(root), f"{action['path']}.{root}"):
                key = action["id"], path
                movement_facts, links = facts[key], outcomes[key]
                target = effect.get("target", {}).get("type", "COLLECTION" if effect["type"] == "MoveCollection" else "OTHER")
                tags = ["all", f"anchor/{trigger['type']}", f"operation/{effect['type']}", f"target/{target}"]
                tags += ["with-facts" if movement_facts else "without-facts", "with-outcome" if links else "without-outcome"]
                if movement_facts and any(f.get("sourceZone") is None for f in movement_facts):
                    tags.append("unresolved-source-zone-on-facts")
                if movement_facts and any(f.get("destinationZone") is None for f in movement_facts):
                    tags.append("unresolved-destination-on-facts")
                if any(f.get("destinationController") in (None, "UNKNOWN") for f in movement_facts):
                    tags.append("unresolved-destination-player-on-facts")
                if any(f.get("unresolved") or f["confidence"] == "UNKNOWN" for f in movement_facts):
                    tags.append("unresolved-fact")
                if any(ability.get(k) for k in ("interveningIf", "triggerRestriction", "controlledByTriggeringEntityController")):
                    tags.append("trigger-condition")
                if action.get("linkedMovements"):
                    tags.append("action-has-existing-movement-link")
                if any(link["movement"].get("linkedMovementId") for link in links):
                    tags.append("linked-earlier-instruction")
                for link in links:
                    move = link["movement"]
                    tags += [f"bound-route/{move.get('sourceZone')}-{move['requestedZone']}", f"destination-player/{move['player']}"]
                for tag in set(tags):
                    groups[tag].append((action["card"], key, movement_facts, links))
    return {tag: {
        "cards": len({row[0] for row in rows}),
        "actions": len({row[1][0] for row in rows}),
        "declarations": len(rows),
        "facts": sum(len(row[2]) for row in rows),
        "outcomes": dict(Counter(link["confidence"] for row in rows for link in row[3])),
        "cardsWithMatchedOutcome": len({row[0] for row in rows if any(link["confidence"] == "MATCH" for link in row[3])}),
    } for tag, rows in sorted(groups.items())}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("before", "after", "output"):
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    before, after = (json.loads(path.read_bytes()) for path in (args.before, args.after))
    for field in ("argentumCommit", "mechanicalInputCards", "eligibility", "facts", "selfReturns", "translationAssurance"):
        assert before[field] == after[field], field
    args.output.write_text(json.dumps({"physicalCards": len(after["mechanicalInputCards"]),
        "engine": after["argentumCommit"], "before": census(before), "after": census(after)}, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
