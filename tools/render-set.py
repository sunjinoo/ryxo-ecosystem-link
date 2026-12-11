#!/usr/bin/env python3
"""Which theme render set an edition stages, and a refusal when that set is not there.

The roadmap asks for edition-appropriate renders: Lite 1080p, Max 2K, Infinity 4K. A cut that cannot find its own set
must not fall back to the 1080p one, because that is exactly how Max and Infinity would ship renders that are not
theirs and still look finished. The expected count comes from the 1080p set, so a theme added to one set and not the
others cannot pass unnoticed either.

    tools/render-set.py --edition max        prints assets/renders-2k
    exit 1                                   the set is missing, empty, or short
"""
import argparse
import pathlib

SETS = {"lite": "assets/renders", "max": "assets/renders-2k", "infinity": "assets/renders-4k"}


def choose(root, edition):
    """The directory to stage, or a message saying why this edition cannot be cut."""
    if edition not in SETS:
        return None, "unknown edition '%s' (known: %s)" % (edition, ", ".join(sorted(SETS)))
    base = root / "assets" / "renders"
    want = len(list(base.glob("theme-*.jpg")))
    if want == 0:
        return None, "the 1080p set %s holds no theme renders, so no other set can be checked against it" % base
    chosen = root / SETS[edition]
    have = [p for p in chosen.glob("theme-*.jpg") if p.stat().st_size > 0]
    if len(have) != want:
        return None, ("%s needs %d theme renders and %s holds %d; a cut must not fall back to another edition's "
                      "resolution" % (edition, want, chosen, len(have)))
    return chosen, None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--edition", required=True)
    ap.add_argument("--root", default=".")
    ap.add_argument("--stage", metavar="DIR", help="copy the chosen set's renders into DIR and say how many landed")
    a = ap.parse_args()
    chosen, why = choose(pathlib.Path(a.root), a.edition)
    if why:
        raise SystemExit("render-set: " + why)
    if a.stage:
        import shutil
        dest = pathlib.Path(a.stage)
        dest.mkdir(parents=True, exist_ok=True)
        files = sorted(chosen.glob("theme-*.jpg"))
        for f in files:
            shutil.copy2(f, dest / f.name)
        landed = len([p for p in dest.glob("theme-*.jpg") if p.stat().st_size > 0])
        if landed != len(files):
            raise SystemExit("render-set: staged %d of %d renders into %s" % (landed, len(files), dest))
        print("%s -> %s (%d renders)" % (chosen, dest, landed))
    else:
        print(chosen)


if __name__ == "__main__":
    main()
