"""Inventory authored numeric capture and read paths in a retained Discover export."""

from collections import Counter, defaultdict
import json
from pathlib import Path
import sys


def nodes(value, path):
    if isinstance(value, list):
        for i, child in enumerate(value):
            yield from nodes(child, f"{path}[{i}]")
    if isinstance(value, dict):
        yield path, value
        for key, child in value.items():
            yield from nodes(child, f"{path}.{key}")


def census(report):
    categories = defaultdict(dict)
    producers, consumers = {}, {}
    for action in report["actions"]:
        path = action["path"]
        # The whole-card script duplicates separately retained action trees. Temporary and
        # granted subtrees may also appear under their owning action, so deduplicate native paths.
        if path == "script":
            continue
        owner = (action["card"], action["face"])
        for native_path, node in nodes(action["native"], path):
            native_path = native_path.replace("script.spell.spellEffect", "script.spellEffect", 1)
            label = node.get("type")
            if label == "StoreNumber":
                categories["StoreNumber"][(*owner, native_path)] = node["amount"]["type"]
            if label == "VariableReference":
                kind = "collection-count" if node["variableName"].endswith("_count") else "number-read"
                categories[kind][(*owner, native_path)] = node["variableName"]
        for producer in action.get("quantityCaptures", []):
            producers[producer["id"]] = (action["id"], action["card"], producer)
        for use in action.get("capturedQuantityUses", []):
            consumers[(action["id"], use["path"])] = (action["card"], use)
    bound = [use for _, use in consumers.values() if use.get("captureId")]
    counts = Counter(use["captureId"] for use in bound)
    return {
        "engine": report["argentumCommit"],
        "eligibleCards": len(report["mechanicalInputCards"]),
        "native": {
            family: {
                "paths": len(paths),
                "cards": len({key[0] for key in paths}),
                **({"expressionFamilies": Counter(paths.values())} if family == "StoreNumber" else {}),
            } for family, paths in sorted(categories.items())
        },
        "existingVariableOutcomes": sum(
            row["quantity"]["type"] == "VariableReference" for row in report["eventOutcomes"]
        ),
        "captureRecords": len(producers),
        "boundConsumers": len(bound),
        "unboundConsumers": len(consumers) - len(bound),
        "usedCaptures": len(counts),
        "sharedCaptures": sum(count > 1 for count in counts.values()),
        "boundCards": len({card for card, use in consumers.values() if use.get("captureId")}),
        "boundActions": len({aid for (aid, _), (_, use) in consumers.items() if use.get("captureId")}),
        "boundOperations": Counter(use["operation"] for use in bound),
        "subjectBindings": Counter(p["subject"] for _, _, p in producers.values() if p["id"] in counts),
    }


if __name__ == "__main__":
    export, output = map(Path, sys.argv[1:])
    result = census(json.loads(export.read_bytes()))
    output.write_text(json.dumps(result, sort_keys=True, indent=2) + "\n", encoding="utf-8")
