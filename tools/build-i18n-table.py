#!/usr/bin/env python3
"""Build a content translation table from numbered translation files.

The keys are never retyped: the script recomputes the same key order the audit uses (the keys the code asks
for, in the order the Arabic table lists them) and joins each index to the translation supplied for it. That
keeps a table free of typos in keys, which is the failure that silently drops a translation.

    python3 tools/build-i18n-table.py es /downloads/i18n-work/es-1-200.tsv [more files...]
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app", "src", "main", "java")
AR = os.path.join(ROOT, "app", "resources", "i18n", "ar.tsv")
T_CALL = re.compile(r'T\.(?:t|fmt)\(\s*"((?:[^"\\]|\\.)*)"')


def used_keys():
    seen = []
    for base, _, files in os.walk(SRC):
        for f in files:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(base, f), encoding="utf-8").read()
            for m in T_CALL.finditer(text):
                k = m.group(1).replace('\\"', '"').replace("\\\\", "\\")
                if k and k not in seen:
                    seen.append(k)
    return seen


def main():
    if len(sys.argv) < 3:
        raise SystemExit(__doc__)
    code = sys.argv[1]
    used = set(used_keys())
    order = []
    for line in open(AR, encoding="utf-8"):
        line = line.rstrip("\n")
        if not line or line.startswith("#"):
            continue
        k = line.split("\t")[0]
        if k in used and k not in order:
            order.append(k)

    translations = {}
    for path in sys.argv[2:]:
        for line in open(path, encoding="utf-8"):
            line = line.rstrip("\n")
            if not line or line.startswith("#"):
                continue
            idx, _, value = line.partition("\t")
            if not idx.strip().isdigit():
                raise SystemExit("bad index in %s: %r" % (path, line[:40]))
            i = int(idx.strip())
            if i < 1 or i > len(order):
                raise SystemExit("index %d is outside 1..%d" % (i, len(order)))
            if "\t" in value:
                raise SystemExit("a translation may not contain a tab: %r" % value[:40])
            translations[i] = value

    out = os.path.join(ROOT, "app", "resources", "i18n", code + ".tsv")
    rows = []
    for i, k in enumerate(order, 1):
        if i in translations and translations[i].strip():
            rows.append(k + "\t" + translations[i])
    with open(out, "w", encoding="utf-8") as f:
        f.write("\n".join(rows) + "\n")
    print("%s: %d of %d keys translated" % (out, len(rows), len(order)))
    gaps = [i for i in range(1, len(order) + 1) if i not in translations]
    if gaps:
        print("still missing indices: " + ", ".join(str(i) for i in gaps[:40])
              + (" ..." if len(gaps) > 40 else ""))


if __name__ == "__main__":
    main()
