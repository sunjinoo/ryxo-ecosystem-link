#!/usr/bin/env python3
"""Lists the complete theme skins the capture set should cover, in catalogue order, read from the built jar.

A capture is one screenshot of the application with one skin applied, so it can only honestly represent a complete
skin. A single-part skin shown on its own would look like a whole theme, which it is not.

    python3 tools/skin-capture-ids.py [--limit 119] [--jar build/ryxo.jar] > /tmp/skin-ids.txt
"""
import argparse, os, subprocess, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
HOME = os.path.expanduser("~")
PROBE = """
var all = com.dsx.theme.Themes.all();
for (var t : all) { if (!"component".equals(t.scope)) System.out.println("SKIN " + t.id); }
/exit
"""


def classpath(jar):
    parts = [os.path.join(ROOT, jar)]
    for folder in (os.environ.get("JFX", os.path.join(HOME, "jfx")), os.environ.get("LIBS", os.path.join(HOME, "libs"))):
        if os.path.isdir(folder):
            parts += [os.path.join(folder, f) for f in sorted(os.listdir(folder)) if f.endswith(".jar")]
    return ":".join(parts)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--jar", default="build/ryxo.jar")
    ap.add_argument("--limit", type=int, default=119)
    o = ap.parse_args()
    jh = os.environ.get("JH", os.path.join(HOME, "jdk", "jdk-17.0.21.1+2"))
    probe = os.path.join(ROOT, "build", "skin-ids.jsh")
    open(probe, "w", encoding="utf-8").write(PROBE)
    r = subprocess.run([os.path.join(jh, "bin", "jshell"), "--class-path", classpath(o.jar), "-q", probe],
                       capture_output=True, text=True, cwd=ROOT)
    ids = [l[5:].strip() for l in r.stdout.splitlines() if l.startswith("SKIN ")]
    if not ids:
        print(r.stdout[-1200:], file=sys.stderr)
        print(r.stderr[-1200:], file=sys.stderr)
        raise SystemExit("the jar listed no complete skins")
    for i in ids[:o.limit]:
        print(i)
    print("%d complete skins, %d listed" % (len(ids), min(o.limit, len(ids))), file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
