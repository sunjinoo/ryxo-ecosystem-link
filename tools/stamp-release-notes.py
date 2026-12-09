#!/usr/bin/env python3
"""Writes the three shipping package names, sizes and checksums into the release note, from the zips themselves.

The note carried `2.0.0-infinity.1`, 96,265,807 bytes and a checksum from a package that no longer exists, because the
numbers were typed by hand when it was written. This reads the three zips and rewrites only those facts, so the page he
reads cannot disagree with the files he downloads. Nothing is deployed here: it edits the note in place.

    python3 tools/stamp-release-notes.py [--notes docs/RELEASE-NOTES-2.0.0-windows.md] [--dry-run]
"""
import argparse, hashlib, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
EDITIONS = ("infinity", "max", "lite")


def find(edition):
    dist = os.path.join(ROOT, "dist")
    names = sorted(n for n in os.listdir(dist) if re.fullmatch(r"ryxo-2\.0\.0-%s\.\d+-windows-x64\.zip" % edition, n))
    if not names:
        return None
    names.sort(key=lambda n: int(re.search(r"\.(\d+)-windows", n).group(1)))
    return os.path.join(dist, names[-1])


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--notes", default=os.path.join(ROOT, "docs", "RELEASE-NOTES-2.0.0-windows.md"))
    ap.add_argument("--dry-run", action="store_true")
    o = ap.parse_args()
    text = open(o.notes, encoding="utf-8").read()
    out = text
    for edition in EDITIONS:
        path = find(edition)
        if path is None:
            print("no package for %s in dist; the note is left as it is" % edition, file=sys.stderr)
            return 1
        size = os.path.getsize(path)
        sha = hashlib.sha256()
        with open(path, "rb") as fh:
            for block in iter(lambda: fh.read(1 << 20), b""):
                sha.update(block)
        name = os.path.basename(path)
        # the name line, the size on it, and the checksum line under it
        pattern = re.compile(r"`ryxo-2\.0\.0-%s[^`]*`, [\d,]+ bytes\n\n    sha256 [0-9a-f]{64}" % edition)
        replacement = "`%s`, %s bytes\n\n    sha256 %s" % (name, format(size, ","), sha.hexdigest())
        if not pattern.search(out):
            print("the note has no block for %s to stamp" % edition, file=sys.stderr)
            return 1
        out = pattern.sub(replacement, out)
        print("%s: %s %s bytes %s" % (edition, name, format(size, ","), sha.hexdigest()[:16] + "..."))
    if o.dry_run:
        print("dry run: the note was not written")
        return 0
    open(o.notes, "w", encoding="utf-8").write(out)
    print("wrote %s" % o.notes)
    return 0


if __name__ == "__main__":
    sys.exit(main())
