#!/usr/bin/env python3
"""Writes the component manifest the site and the installers both read.

Every size and hash here is measured from the file on disk. The component list is declared in tools/components.json;
nothing in it is a size or a hash, only the facts a person decides: id, name, description, licence, editions, kind,
platform, and whether it is installable yet.
"""
import argparse
import hashlib
import json
import os
import subprocess
import sys
from datetime import datetime, timezone, timedelta

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REQUIRED = ["id", "name", "description", "licence", "packed_bytes", "unpacked_bytes", "sha256", "editions", "url",
            "available", "kind", "platform", "optional"]
EDITIONS = {"lite", "max", "infinity"}


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def commit():
    try:
        return subprocess.check_output(["git", "-C", ROOT, "rev-parse", "--short", "HEAD"], text=True).strip()
    except Exception:
        return "unknown"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--declaration", default=os.path.join(ROOT, "tools", "components.json"))
    ap.add_argument("--out", default=os.path.join(ROOT, "dist", "manifest.json"))
    ap.add_argument("--product", default="desktop")
    ap.add_argument("--version", default=None)
    ap.add_argument("--base-url", default="")
    args = ap.parse_args()

    with open(args.declaration, encoding="utf-8") as f:
        decl = json.load(f)
    version = args.version or decl.get("version") or "0.0.0"

    records, problems = [], []
    for c in decl["components"]:
        path = os.path.join(ROOT, c["file"]) if c.get("file") else None
        rec = {k: c.get(k) for k in ("id", "name", "description", "licence", "kind", "platform")}
        rec["licence_note"] = c.get("licence_note", "")
        rec["attribution"] = c.get("attribution", "")
        rec["editions"] = c.get("editions", [])
        rec["requires"] = c.get("requires", [])
        rec["optional"] = bool(c.get("optional", False))
        rec["available"] = bool(c.get("available", False))
        rec["availability_note"] = c.get("availability_note", "")
        rec["path"] = c.get("file", "")
        rec["url"] = c.get("url") or (args.base_url.rstrip("/") + "/" + c["file"] if c.get("file") else "")
        if path and os.path.exists(path):
            rec["packed_bytes"] = os.path.getsize(path)
            rec["sha256"] = sha256(path)
            rec["unpacked_bytes"] = int(c.get("unpacked_bytes") or rec["packed_bytes"])
        else:
            rec["packed_bytes"] = 0
            rec["unpacked_bytes"] = 0
            rec["sha256"] = ""
            if rec["available"]:
                problems.append(f"{rec['id']}: marked available but its file is missing ({c.get('file')})")
                rec["available"] = False
                rec["availability_note"] = rec["availability_note"] or "file not built"
        # sha256 and url only exist once a file has been built; an unavailable component says why instead.
        needed = [f for f in REQUIRED if f not in ("sha256", "url") or rec["available"]]
        for field in needed:
            if rec.get(field) in (None, ""):
                problems.append(f"{rec['id']}: missing {field}")
        if not set(rec["editions"]) <= EDITIONS or not rec["editions"]:
            problems.append(f"{rec['id']}: editions must be a non-empty subset of {sorted(EDITIONS)}")
        if not rec["available"] and not rec["availability_note"]:
            problems.append(f"{rec['id']}: unavailable without a note")
        records.append(rec)

    doc = {
        "schema": "ryxo.components/1",
        "product": args.product,
        "version": version,
        "generated": datetime.now(timezone(timedelta(hours=2))).isoformat(timespec="seconds"),
        "source_commit": commit(),
        "components": records,
    }
    os.makedirs(os.path.dirname(args.out), exist_ok=True)
    with open(args.out, "w", encoding="utf-8") as f:
        json.dump(doc, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print(f"manifest: {args.out} — {len(records)} components, {sum(r['packed_bytes'] for r in records)} packed bytes")
    for p in problems:
        print("PROBLEM " + p)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
