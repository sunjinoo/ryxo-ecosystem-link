#!/usr/bin/env python3
"""The class patterns an edition must be cut without, derived from editions.json and nothing else.

A class is cut only when editions.json does not grant its page, or its capability's classes, to that edition. The
two packaging scripts call this, and EditionExclusionsTest compares their answer with its own reading of the same
file, so a hand-written cut list cannot come back.
"""
import argparse
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
MANIFEST = ROOT / "app/resources/editions.json"


def load():
    return json.loads(MANIFEST.read_text(encoding="utf-8"))


def carried(d, edition_id):
    master = next(e for e in d["editions"] if e.get("master"))
    edition = next((e for e in d["editions"] if e["id"] == edition_id), None)
    if edition is None:
        raise SystemExit("editions.json has no edition '%s'" % edition_id)
    if edition.get("master"):
        return set(master.get("includes", []))
    return set(master.get("includes", [])) - set(edition.get("removes", []))


def cuts(d, edition_id):
    caps = carried(d, edition_id)
    out = set()
    for page in d.get("pages", []):
        if page["capability"] not in caps:
            out.add(page["class"] + "*.class")
    for cap, classes in d.get("capability_classes", {}).items():
        if cap not in caps:
            out.update(c + "*.class" for c in classes)
    return sorted(out)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--edition", required=True)
    ap.add_argument("--json", action="store_true")
    a = ap.parse_args()
    patterns = cuts(load(), a.edition)
    if a.json:
        print(json.dumps(patterns))
    else:
        print(" ".join(patterns))


if __name__ == "__main__":
    main()
