#!/usr/bin/env python3
"""Stages the theme renders for each edition and checks the pixels that land, without needing a release key.

A Windows package cannot be cut on this machine: the cut refuses at the build record when no release key is present,
and that check runs before any asset is staged. So this drives the same staging step the cut drives -
tools/render-set.py --stage - for each edition and reads the files that land, which is the part of the package that
carries the resolution. check-edition-renders.py reads a finished package the same way when there is one.

    python3 tools/check-render-staging.py [ROOT]

Exit 0 when Lite stages 1080p, Max 2K and Infinity 4K, and when a short set refuses to stage at all.
"""
import importlib.util
import os
import shutil
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = sys.argv[1] if len(sys.argv) > 1 else os.path.dirname(HERE)

spec = importlib.util.spec_from_file_location("renders", os.path.join(HERE, "check-edition-renders.py"))
renders = importlib.util.module_from_spec(spec)
spec.loader.exec_module(renders)

failures = 0


def check(what, ok, detail=""):
    global failures
    print(("PASS " if ok else "FAIL ") + what + ("" if ok else "  " + detail))
    if not ok:
        failures += 1


def stage(edition, dest, root=ROOT):
    return subprocess.run([sys.executable, os.path.join(HERE, "render-set.py"), "--edition", edition,
                           "--root", root, "--stage", dest], capture_output=True, text=True)


tmp = tempfile.mkdtemp(prefix="render-stage-")
try:
    for edition, want in renders.EXPECTED.items():
        dest = os.path.join(tmp, edition, "renders")
        r = stage(edition, dest)
        check("%s stages without complaint" % edition, r.returncode == 0, r.stderr.strip())
        if r.returncode != 0:
            continue
        files = [f for f in os.listdir(dest) if f.startswith("theme-") and f.endswith(".jpg")]
        check("%s stages %d renders" % (edition, len(files)), len(files) == 300, "got %d" % len(files))
        wrong = []
        for f in files:
            size = renders.jpeg_size(open(os.path.join(dest, f), "rb").read())
            if size != want:
                wrong.append((f, size))
        check("%s stages only %dx%d renders" % (edition, want[0], want[1]), not wrong, str(wrong[:3]))

    # Lite must not be handed another edition's set even when the 1080p set is the one that is missing.
    short = os.path.join(tmp, "short-root")
    os.makedirs(os.path.join(short, "assets"))
    # The 1080p set stays complete, so the expected count is the real one; only the 4K set is short.
    os.symlink(os.path.join(ROOT, "assets", "renders"), os.path.join(short, "assets", "renders"))
    os.makedirs(os.path.join(short, "assets", "renders-4k"))
    for f in sorted(os.listdir(os.path.join(ROOT, "assets", "renders-4k")))[:3]:
        shutil.copy(os.path.join(ROOT, "assets", "renders-4k", f), os.path.join(short, "assets", "renders-4k", f))
    r = stage("infinity", os.path.join(tmp, "short-out"), short)
    check("a short 4K set refuses to stage", r.returncode != 0, "it staged anyway")
    check("the refusal names the counts", "needs 300 theme renders" in (r.stderr or "") and "holds 3" in (r.stderr or ""),
          (r.stderr or "").strip())
finally:
    shutil.rmtree(tmp, ignore_errors=True)

print("ALL PASS" if failures == 0 else "%d FAILED" % failures)
sys.exit(1 if failures else 0)
