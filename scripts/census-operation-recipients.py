"""Compare native recipient candidates and interpreted relationships in Discover exports."""
from collections import defaultdict
import json
from pathlib import Path
from runpy import run_path
import sys

nodes = run_path(str(Path(__file__).with_name("census-action-local-quantities.py")))["nodes"]


def census(report):
    native, interpreted = defaultdict(dict), defaultdict(dict)
    for action in report["actions"]:
        root, card, face = (action[key] for key in ("path", "card", "face"))
        if root == "script":
            continue

        def add(family, path):
            native[family][card, face, path] = action["id"]

        if isinstance(action["native"], dict) and action["native"].get("binding") == "ATTACHED" and "trigger" in action["native"]:
            add("Attachment-relative trigger", root + ".trigger")
        for path, node in nodes(action["native"], root):
            path = path.replace("script.spell.spellEffect", "script.spellEffect", 1)
            kind = node.get("type")
            if kind == "ForEach" and node.get("space", {}).get("type") == "IterationSpace.Group":
                add("Group iteration", path)
                add("Group iteration / " + node["body"]["type"], path)
            if kind in {"EnchantedCreature", "EnchantedPermanent", "EquippedCreature", "GroupRef"}:
                add(kind + " / " + path.rsplit(".", 1)[-1], path)
        for row in action.get("groupOperationRecipients", []):
            action_kind = root.removeprefix("script.").partition("[")[0]
            for kind in ("All", row["operation"], row["execution"], row["checkpoint"], "Action / " + action_kind):
                interpreted[kind][card, face, row["operationPath"]] = action["id"]

    def counts(groups):
        return {kind: {"paths": len(rows), "cards": len({key[0] for key in rows}),
                       "actions": len(set(rows.values()))}
                for kind, rows in sorted(groups.items())}
    outcomes = [row for row in report["eventOutcomes"] if row.get("groupCounterRecipient")]
    return {"cards": len(report["mechanicalInputCards"]), "engine": report["argentumCommit"],
            "groupCounterOutcomes": len(outcomes),
            "groupCounterBranchContextsSupported": sum(
                row["groupCounterRecipient"]["context"] == "MATCH" for row in outcomes),
            "distinctLinkedFacts": len({fact for action in report["actions"]
                 for row in action.get("groupOperationRecipients", []) for fact in row["factIds"]}),
            "native": counts(native), "interpreted": counts(interpreted)}


if __name__ == "__main__":
    source, output = map(Path, sys.argv[1:])
    output.write_text(json.dumps(census(json.loads(source.read_bytes())), indent=2) + "\n", encoding="utf-8")
