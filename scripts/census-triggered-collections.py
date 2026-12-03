"""Census of triggered collection stages, consumers, and movement links in one Discover export."""

from collections import defaultdict
import json
from pathlib import Path
import sys


def census(report):
    groups = defaultdict(list)
    for action in report["actions"]:
        native = action["native"]
        if not isinstance(native, dict) or not native.get("trigger"):
            continue
        stages = {stage["id"]: stage for stage in action.get("collectionStages", [])}
        card, action_id = action["card"], action["id"]
        for stage in stages.values():
            row = (card, action_id, stage["path"], stage["id"], 0, stage["movementFactIds"])
            groups["stages"].append(row)
            groups[f"stage/{stage['membership']}/{stage['support']}"].append(row)
        for use in action.get("collectionUses", []):
            stage = stages.get(use.get("producerId"), {})
            row = (card, action_id, use["path"], stage.get("id"), 1, use["movementFactIds"])
            groups[f"use/{use['consumer']}"].append(row)
            if stage.get("membership") == "NATIVE_MOVED_RESULT":
                groups[f"result-use/{use['consumer']}/{use['support']}"].append(row)
            if use.get("requiredResultZone"):
                groups["indexed-current-result"].append(row)
            if use["consumer"] == "MOVEMENT":
                maximum = stage.get("maximum")
                bound = "unbounded" if maximum is None else "zero" if maximum == 0 else "one" if maximum == 1 else "multiple"
                groups[f"movement/{bound}/{use['support']}"].append(row)
                if bound == "one":
                    mode = (stage.get("selection") or {}).get("type", stage["membership"])
                    groups[f"singleton-selection/{mode}"].append(row)
    for outcome in report["eventOutcomes"]:
        move = outcome.get("movement") or {}
        binding = move.get("collection")
        if binding is None:
            continue
        row = (outcome["card"], outcome["actionId"], outcome["path"], binding["inputStageId"], 1,
               [outcome["factId"]] if outcome.get("factId") else [])
        verdict = outcome["confidence"]
        groups[f"outcome/{verdict}"].append(row)
        groups[f"anchor/{outcome['event']['trigger']['type']}/{verdict}"].append(row)
        groups[f"route/{move['sourceZone']}-{move['requestedZone']}/{verdict}"].append(row)
        if binding.get("movedResultStageId"):
            groups[f"outcome-with-stored-result/{verdict}"].append(row)
    return {name: {
        "cards": len({row[0] for row in rows}),
        "actions": len({row[1] for row in rows}),
        "paths": len({row[1:3] for row in rows}),
        "stages": len({row[3] for row in rows if row[3]}),
        "consumersOrOutcomes": sum(row[4] for row in rows),
        "facts": len({fact for row in rows for fact in row[5]}),
        "examples": list(dict.fromkeys(row[0] for row in rows))[:8],
    } for name, rows in sorted(groups.items())}


def main():
    source, output = map(Path, sys.argv[1:])
    report = json.loads(source.read_bytes())
    receipt = {"physicalCards": len(report["mechanicalInputCards"]), "engine": report["argentumCommit"],
               "groups": census(report)}
    output.write_text(json.dumps(receipt, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
