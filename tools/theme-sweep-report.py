#!/usr/bin/env python3
"""Reads the chunk logs in build/sweep/ and reports the sweep as counts, not as anyone's arithmetic.

Buckets, per the publisher's rule of 2026-12-08:
  below 4.5  - must fix. WCAG AA is 4.5:1 for normal text, so below it is text a person cannot read.
  4.5 to 5.5 - shade. Fix where it is a colour change, leave the rest.
  above 5.5  - pass. The gate's own floor, with headroom so a pass here stays a pass on another machine.

Usage: python3 tools/theme-sweep-report.py [--json]
"""
import glob, json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def read():
    rows = {}
    for path in sorted(glob.glob(os.path.join(ROOT, "build", "sweep", "c-*.log"))):
        theme = None
        for line in open(path, encoding="utf-8", errors="replace"):
            m = re.match(r"^== theme (\d+)", line)
            if m:
                theme = int(m.group(1))
                continue
            m = re.search(r"worst contrast ([\d.]+):1", line)
            if m and theme is not None:
                rows[theme] = float(m.group(1))
    return rows


def main():
    rows = read()
    must = sorted((n, r) for n, r in rows.items() if r < 4.5)
    shade = sorted((n, r) for n, r in rows.items() if 4.5 <= r < 5.5)
    passed = sorted(n for n, r in rows.items() if r >= 5.5)
    out = {"measured": len(rows), "pass": len(passed), "must_fix": must, "shade": shade,
           "missing": [n for n in range(1, max(rows) + 1) if n not in rows] if rows else []}
    os.makedirs(os.path.join(ROOT, "build", "sweep"), exist_ok=True)
    json.dump(out, open(os.path.join(ROOT, "build", "sweep", "results.json"), "w"), indent=1)
    if "--json" in sys.argv:
        print(json.dumps(out))
        return 0
    print("measured %d  pass %d  must-fix %d  shade %d" % (len(rows), len(passed), len(must), len(shade)))
    print("must fix:", ", ".join("%d %.2f" % (n, r) for n, r in must) or "none")
    print("shade:", ", ".join("%d %.2f" % (n, r) for n, r in shade) or "none")
    if out["missing"]:
        print("gaps in the measured range:", out["missing"])
    return 0


if __name__ == "__main__":
    sys.exit(main())
