"""Compare retained Discover and composed death response exports on the same native pool."""
import argparse
from collections import Counter, defaultdict
import json
from pathlib import Path


def read(path):
    with path.open(encoding="utf-8-sig") as stream:
        return json.load(stream)


def groups(rows, key):
    result = defaultdict(list)
    for row in rows:
        result[key(row)].append(row)
    return result


def changed_groups(old, new, key):
    before, after = groups(old, key), groups(new, key)
    return sum(before[k] != after[k] for k in before.keys() | after.keys())


def support_key(row):
    return row["actionId"], row["path"], row["nativeType"]


def result_key(row):
    return row["actionId"], row["abilityPath"], row["branch"], row["operation"]


def compare_legacy(before, after):
    for field in ("argentumCommit", "mechanicalInputCards", "eligibility", "translationAssurance", "facts", "selfReturns"):
        assert before.get(field) == after.get(field), field
    before_actions = {a["id"]: a for a in before["actions"]}
    after_actions = {a["id"]: a for a in after["actions"]}
    assert before_actions.keys() == after_actions.keys()
    action_differences = Counter()
    for key, before_action in before_actions.items():
        after_action = after_actions[key]
        changes = {k for k in before_action.keys() | after_action.keys() if before_action.get(k) != after_action.get(k)}
        assert changes <= {"attachment", "grantedAbilities", "grantedTriggers", "temporaryGrants"}, (key, changes)
        action_differences.update(changes)
    old, new = ({r["card"] for r in report["results"] if r["verdict"] == "MATCH"} for report in (before, after))
    return {
        "eligiblePhysicalCards": len(after["mechanicalInputCards"]),
        "changedActionFields": dict(action_differences),
        "changedResultGroups": changed_groups(before["results"], after["results"], result_key),
        "changedOutcomeIds": changed_groups(before.get("eventOutcomes", []), after.get("eventOutcomes", []), lambda row: row["id"]),
        "changedSupportGroups": changed_groups(before["structuralSupport"], after["structuralSupport"], support_key),
        "changedUnsupportedGroups": changed_groups(before["unsupported"], after["unsupported"], support_key),
        "matchedCardsBefore": len(old),
        "matchedCardsAfter": len(new),
        "newAdmissions": sorted(new - old),
        "removedAdmissions": sorted(old - new),
    }


def composed_rows(report):
    return [path for card in report["cards"] if card["scope"] == "ELIGIBLE"
            for term in card["components"] for path in term["paths"] if path.get("deathMode") == "RESPONDS"]


def compare_configured(before, after):
    def scope(report):
        return [(row["identity"], row["scope"], row["recordedQualification"]) for row in report["cards"]]
    assert scope(before) == scope(after)
    assert before["summary"]["request"] == after["summary"]["request"]
    old, new = map(composed_rows, (before, after))
    # Preserve one-to-many changes when an opaque path becomes several interpreted operations.
    def path_key(row):
        return row["actionId"], row["abilityPath"]
    first, second = groups(old, path_key), groups(new, path_key)
    transitions = Counter()
    for k in first.keys() | second.keys():
        a, b = [sorted({p["verdict"] for p in g[k]}) for g in (first, second)]
        if a != b:
            transitions[f"{'+'.join(a) or 'NO_ROW'} to {'+'.join(b) or 'NO_ROW'}"] += 1
    def counts(report, rows):
        return {
            "eligiblePhysicalCards": report["summary"]["evaluatedPhysicalCards"],
            "matchingPhysicalCards": report["summary"]["counts"]["CONFIRMED"],
            "actionIds": len({row["actionId"] for row in rows}),
            "nativeActionPaths": len({path_key(row) for row in rows}),
            "rowVerdicts": dict(Counter(row["verdict"] for row in rows)),
            "matchingOperations": dict(Counter(row["operation"] for row in rows if row["verdict"] == "MATCH")),
        }
    return {"before": counts(before, old), "after": counts(after, new), "pathVerdictChanges": dict(sorted(transitions.items()))}


def compare_shared_outcomes(before, after):
    old = {o["id"]: o for o in before.get("eventOutcomes", [])}
    new = {o["id"]: o for o in after.get("eventOutcomes", [])}
    kinds = Counter()
    bindings = Counter()
    anchors = Counter()
    cards = set()
    for key, outcome in new.items():
        if key in old and old[key] == outcome:
            continue
        cards.add(outcome["card"])
        kinds[outcome["kind"]] += 1
        relation = (outcome.get("playerBinding") or {}).get("relation")
        if relation:
            bindings[relation] += 1
        event = outcome["event"]["trigger"]
        anchor = (event.get("from") or "*") + "→" + (event.get("to") or "*") if event["type"] == "ZoneChangeEvent" else event["type"]
        anchors[anchor] += 1
    return {
        "newOutcomeRows": len(new.keys() - old.keys()),
        "amendedOutcomeRows": sum(old[k] != new[k] for k in old.keys() & new.keys()),
        "removedOutcomeRows": len(old.keys() - new.keys()),
        "distinctCardsWithNewOrAmendedEvidence": len(cards),
        "changedKinds": dict(sorted(kinds.items())),
        "typedBindings": dict(sorted(bindings.items())),
        "changedEventAnchors": dict(sorted(anchors.items())),
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("baseline", type=Path)
    parser.add_argument("candidate", type=Path)
    parser.add_argument("baseline_composed", type=Path)
    parser.add_argument("candidate_composed", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    names = sorted(path.name for path in args.baseline.glob("*.json"))
    assert len(names) == 18 and set(names) == {path.name for path in args.candidate.glob("*.json")}
    comparisons = {}
    for name in names:
        before, after = (read(folder / name) for folder in (args.baseline, args.candidate))
        comparisons[name] = compare_legacy(before, after)
        if name == "kenrith-own-nontoken-creature-deaths.json":
            shared = compare_shared_outcomes(before, after)
        del before, after
    configured = compare_configured(read(args.baseline_composed), read(args.candidate_composed))
    args.output.write_text(json.dumps({"configuredResponses": configured, "sharedOutcomes": shared,
                                      "legacyComparisons": comparisons}, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
