"""Count native quantity declarations and projected trigger relationships from one Discover export."""

from collections import defaultdict
import json
from pathlib import Path
import re
import sys


def population(rows):
    return {
        "cards": len({row[0] for row in rows}),
        "actions": len({row[1] for row in rows}),
        "paths": len({row[1:3] for row in rows}),
        "operationRelationships": len({(row[1], row[3]) for row in rows}),
        "records": len(rows),
    }


def quantity_types(sdk):
    declaration = sdk.read_text(encoding="utf-8").split("sealed interface DynamicAmount", 1)[1]
    return set(re.findall(r'@SerialName\("([^"]+)"\)', declaration))


def referent(expression):
    family = expression.get("type")
    if family == "EntityProperty":
        return expression.get("entity", {}).get("type", "object")
    if family == "ContextProperty":
        return expression.get("key", "event context")
    if "collectionName" in expression or "collections" in expression:
        return "collection"
    if "player" in expression or "scope" in expression:
        return "player"
    return "state or expression"


def census(report, types):
    native_groups, outcome_groups = defaultdict(list), defaultdict(list)

    def visit(action, node, path, consumer, consumer_type):
        if isinstance(node, list):
            for index, child in enumerate(node):
                visit(action, child, f"{path}[{index}]", consumer, consumer_type)
        if not isinstance(node, dict):
            return
        label = node.get("type")
        if label in types:
            row = (action["card"], action["id"], path, consumer)
            native_groups["all"].append(row)
            native_groups[f"expression/{label}/{referent(node)}"].append(row)
            native_groups[f"consumer/{consumer_type}"].append(row)
        elif label:
            consumer, consumer_type = path, label
        for key, child in node.items():
            if isinstance(child, (dict, list)):
                visit(action, child, f"{path}.{key}", consumer, consumer_type)

    for action in report["actions"]:
        visit(action, action["native"], action["path"], action["path"], "action")
    for operation in report["eventOutcomes"]:
        expression = operation["quantity"]
        if expression["type"] == "Fixed" or operation["kind"] == "MOVE_OBJECT":
            continue
        kind = operation["kind"]
        row = (operation["card"], operation["actionId"], operation["path"], operation["id"])
        label = expression["type"]
        subject = referent(expression)
        outcome_groups["dynamic"].append(row)
        outcome_groups[f"baseline/{label}/{subject}/{kind}/{operation['positiveQuantity']}"].append(row)
        binding = operation.get("quantityEvidence")
        if binding is None:
            continue
        outcome_groups["interpreted"].append(row)
        outcome_groups[f"checkpoint/{binding['checkpoint']}/{binding['subject']}"].append(row)
        outcome_groups[f"measure/{binding['measure']}/{kind}"].append(row)
        outcome_groups[f"event/{operation['event']['trigger']['type']}"].append(row)
        positive = (binding["bounds"].get("lower") or 0) > 0
        outcome_groups["positive" if positive else "sign-unresolved"].append(row)
    return {
        "engine": report["argentumCommit"],
        "eligiblePhysicalCards": len(report["mechanicalInputCards"]),
        "nativeNonfixedNodesByGroup": {key: population(rows) for key, rows in sorted(native_groups.items())},
        "triggeredQuantitiesByGroup": {key: population(rows) for key, rows in sorted(outcome_groups.items())},
    }


if __name__ == "__main__":
    export, sdk, output = map(Path, sys.argv[1:])
    result = census(json.loads(export.read_bytes()), quantity_types(sdk) - {"Fixed"})
    output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
