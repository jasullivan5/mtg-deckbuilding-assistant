"""Compare composed discovery on identical physical populations and record changed verdicts."""
import argparse
from collections import Counter
from hashlib import sha256
import json
from pathlib import Path


def read(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def digest(value):
    return sha256(json.dumps(value, sort_keys=True, ensure_ascii=False, separators=(",", ":")).encode()).hexdigest()


def population(report):
    keys = ("index", "card", "identity", "scope", "colorIdentity", "commanderLegality", "deckEligibility",
            "recordedQualification", "identityAuthoritative")
    return [tuple(card.get(key) for key in keys) for card in report["cards"]]


def compare(before, after, controls):
    old, new = before["summary"], after["summary"]
    for key in ("argentumCommit", "request", "scopeCounts", "integratedPhysicalCards", "evaluatedPhysicalCards"):
        assert old[key] == new[key], key
    entries = population(before)
    assert entries == population(after), old["request"]
    terms = []
    for i, term in enumerate(new["request"]["terms"]):
        counts, pathway_counts = [Counter(), Counter()], [Counter(), Counter()]
        changes = {}
        for left, right in zip(before["cards"], after["cards"], strict=True):
            if left["scope"] != "ELIGIBLE":
                continue
            a, b = left["components"][i], right["components"][i]
            for index, item in enumerate((a, b)):
                counts[index][item["verdict"]] += 1
                pathway_counts[index].update(path["verdict"] for path in item["paths"])
            assert a["verdict"] != "MATCH" or b["verdict"] == "MATCH", (term, left["card"])
            old_matches = {path["actionId"] + "|" + path["abilityPath"] for path in a["paths"] if path["verdict"] == "MATCH"}
            new_matches = {path["actionId"] + "|" + path["abilityPath"] for path in b["paths"] if path["verdict"] == "MATCH"}
            assert old_matches <= new_matches, (term, left["card"], sorted(old_matches - new_matches))
            if a["verdict"] != b["verdict"]:
                changes[left["card"]] = f'{a["verdict"]} -> {b["verdict"]}'
            if controls:
                assert left == right, left["card"]
        terms.append({"term": term["component"], "cardsBefore": counts[0], "cardsAfter": counts[1],
                      "pathsBefore": pathway_counts[0], "pathsAfter": pathway_counts[1], "changedCards": changes})
    return {"baseline": old["applicationRevision"], "candidate": new["applicationRevision"], "engine": new["argentumCommit"],
            "populationSha256": digest(entries), "commander": new["commander"],
            "physicalCards": new["integratedPhysicalCards"], "evaluatedCards": new["evaluatedPhysicalCards"], "terms": terms}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline", "candidate", "output"):
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    cells = {}
    for source in sorted(args.baseline.glob("*.json")):
        cells[source.stem] = compare(read(source), read(args.candidate / source.name), source.stem == "krenko-controls")
    assert set(cells) == {"kenrith-broad", "krenko-protection", "krenko-opposing", "krenko-controls"}
    args.output.write_text(json.dumps(cells, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
