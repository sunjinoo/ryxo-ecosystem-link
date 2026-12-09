#!/usr/bin/env python3
"""Checks a component manifest against the files it describes: required fields, editions, and every hash re-measured."""
import hashlib
import json
import os
import sys

REQUIRED = ["id", "name", "description", "licence", "packed_bytes", "unpacked_bytes", "sha256", "editions", "url",
            "available", "kind", "platform", "optional"]
EDITIONS = {"lite", "max", "infinity"}
failures = 0


def check(what, ok):
    global failures
    print(("PASS  " if ok else "FAIL  ") + what)
    if not ok:
        failures += 1


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def main(path, root):
    doc = json.load(open(path, encoding="utf-8"))
    check("schema is ryxo.components/1", doc.get("schema") == "ryxo.components/1")
    check("product, version, generated and source_commit present",
          all(doc.get(k) for k in ("product", "version", "generated", "source_commit")))
    comps = doc.get("components", [])
    check(f"manifest carries components: {len(comps)}", len(comps) > 0)
    ids = [c.get("id") for c in comps]
    check("component ids are unique", len(ids) == len(set(ids)))
    for c in comps:
        needed = [f for f in REQUIRED if f not in ("sha256", "url") or c.get("available")]
        missing = [f for f in needed if f not in c]
        check(f"{c.get('id')}: all required fields present" + (f" (missing {missing})" if missing else ""), not missing)
        check(f"{c.get('id')}: editions are a non-empty subset", bool(c.get("editions")) and set(c["editions"]) <= EDITIONS)
        check(f"{c.get('id')}: unavailable records carry a note",
              c.get("available") or bool(c.get("availability_note")))
        if c.get("available") and c.get("sha256"):
            rel = c.get("path") or c.get("url", "").split("/")[-1]
            candidate = os.path.join(root, rel)
            if os.path.exists(candidate):
                check(f"{c.get('id')}: sha256 matches the file", sha256(candidate) == c["sha256"])
                check(f"{c.get('id')}: packed_bytes matches the file", os.path.getsize(candidate) == c["packed_bytes"])
            else:
                check(f"{c.get('id')}: file present for an available record ({rel})", False)
    print(f"manifest-check: {failures} failed")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "dist/manifest.json",
                  sys.argv[2] if len(sys.argv) > 2 else "."))
