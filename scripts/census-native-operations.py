"""Inventory native effect paths and existing evidence in one retained Discover export."""
from collections import defaultdict
import json
from pathlib import Path
import re
from runpy import run_path
import sys

nodes = run_path(str(Path(__file__).with_name("census-action-local-quantities.py")))["nodes"]
CONTAINERS = {"Composite", "ForEach", "Gated", "Modal", "ConditionalOnCollection", "ReflexiveTrigger", "CreateDelayedTrigger"}


def native_types(sdk):
    effects = {
        kind for file in sdk.rglob("*.kt")
        for kind in re.findall(r'@SerialName\("([^"]+)"\)(?:(?!@SerialName).)*?(?=:\s*Effect\b)', file.read_text(encoding="utf8"), re.S)
        if "/effects/" in file.as_posix() and not kind.startswith("Gate.")
    }
    return effects


def census(report, kinds):
    def key(row):
        return row["card"], row["face"], row["path"]
    facts = {key(row) for row in report["facts"] + report["eventOutcomes"]}
    diagnostics = {key(row) for row in report["unsupported"]}
    traversed = {key(row) for row in report["structuralSupport"]}
    families = defaultdict(dict)
    keywords = {}
    for action in report["actions"]:
        root = action["path"]
        if root == "script":
            continue
        for op in action.get("keywordOperations", []):
            keywords[action["card"], action["face"], op["path"]] = (action["id"], op, action["native"])
        for path, node in nodes(action["native"], root):
            kind = node.get("type")
            if kind not in kinds:
                continue
            if root == "script.spell" and not path.startswith("script.spell.spellEffect"):
                continue
            path = path.replace("script.spell.spellEffect", "script.spellEffect", 1)
            families[kind][action["card"], action["face"], path] = action["id"]
    def count(paths):
        return len(paths)
    def distribution(category):
        result = defaultdict(int)
        for action_id, op, native in keywords.values():
            result[category(action_id, op, native)] += 1
        return dict(sorted(result.items()))

    keyword_summary = {
        "paths": len(keywords), "actions": len({a for a, _, _ in keywords.values()}),
        "cards": len({card for card, _, _ in keywords}),
        "byChange": distribution(lambda _, op, __: op["change"]),
        "byRecipient": distribution(lambda _, op, __: op["recipient"]),
        "byBranchSupport": distribution(lambda _, op, __: op["branchSupport"]),
        "byAction": distribution(lambda action, _, __: action.split("|")[-1].split("[")[0]),
        "byTrigger": distribution(lambda _, __, native: native.get("trigger", {}).get("type", "NO_TRIGGER_ON_ACTION")),
        "complete": sum(op["capability"] is not None and op["recipient"] != "UNRESOLVED" and op["expiry"] is not None
                        and op["ongoingConditionPath"] is None and op["branchSupport"] == "MATCH"
                        for _, op, _ in keywords.values()),
        "unknownCapability": sum(op["capability"] is None for _, op, _ in keywords.values()),
        "unknownDuration": sum(op["expiry"] is None for _, op, _ in keywords.values()),
        "ongoingCondition": sum(op["ongoingConditionPath"] is not None for _, op, _ in keywords.values()),
        "unresolvedBranch": sum(op["branchSupport"] != "MATCH" for _, op, _ in keywords.values()),
    }
    return {"keywords": keyword_summary, "population": len(report["mechanicalInputCards"]), "engine": report["argentumCommit"],
            "families": {
                kind: {"container": kind in CONTAINERS, "paths": count(rows),
                       "actions": len(set(rows.values())), "cards": len({row[0] for row in rows}),
                       "factOrOutcome": count(rows.keys() & facts),
                       "diagnosticWithoutFact": count((rows.keys() & diagnostics) - facts),
                       "supportedRecordWithoutFactOrDiagnostic": count((rows.keys() & traversed) - facts - diagnostics),
                       "nativeOnly": count(rows.keys() - facts - traversed - diagnostics)}
                for kind, rows in sorted(families.items(), key=lambda item: (-len(item[1]), item[0]))}}


if __name__ == "__main__":
    source, sdk, destination = map(Path, sys.argv[1:])
    destination.write_text(json.dumps(census(json.loads(source.read_bytes()), native_types(sdk)), indent=2)+"\n", encoding="utf8")
