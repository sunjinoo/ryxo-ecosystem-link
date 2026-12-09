#!/usr/bin/env python3
"""Writes the skin count the Theme engine page prints, so the page's numbers can be checked against a build file.

The page lists skins (com.dsx.theme.Themes.all(): the built-in skins plus the packed library plus any the user
saved), which is a different list from the desktop themes the Desktop page lists. This asks the built jar for the
counts and writes them beside the manifests.

    python3 tools/build-skin-count.py [--jar build/ryxo.jar] [--out dist/packages/skin-catalogue.json]
"""
import argparse, json, os, subprocess, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
HOME = os.path.expanduser("~")
PROBE = """
var b = com.dsx.theme.Themes.builtIn();
var l = com.dsx.theme.Themes.library();
var all = com.dsx.theme.Themes.all();
int full = 0, part = 0;
for (var t : all) { if ("component".equals(t.scope)) part++; else full++; }
var parts = new java.util.TreeSet<String>();
for (var t : all) if (t.target != null) parts.add(t.target);
System.out.println("COUNT builtin=" + b.size() + " library=" + l.size() + " total=" + all.size()
  + " full=" + full + " part=" + part + " targets=" + parts.size());
/exit
"""


def classpath(jar):
    jfx = os.environ.get("JFX", os.path.join(HOME, "jfx"))
    libs = os.environ.get("LIBS", os.path.join(HOME, "libs"))
    parts = [os.path.join(ROOT, jar)]
    for folder in (jfx, libs):
        if os.path.isdir(folder):
            parts += [os.path.join(folder, f) for f in sorted(os.listdir(folder)) if f.endswith(".jar")]
    return ":".join(parts)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", default="build/ryxo.jar")
    parser.add_argument("--out", default="dist/packages/skin-catalogue.json")
    options = parser.parse_args()
    jh = os.environ.get("JH", os.path.join(HOME, "jdk", "jdk-17.0.21.1+2"))
    probe = os.path.join(ROOT, "build", "skin-probe.jsh")
    os.makedirs(os.path.dirname(probe), exist_ok=True)
    open(probe, "w", encoding="utf-8").write(PROBE)
    r = subprocess.run([os.path.join(jh, "bin", "jshell"), "--class-path", classpath(options.jar), "-q", probe],
                       capture_output=True, text=True, cwd=ROOT)
    line = next((l for l in r.stdout.splitlines() if l.startswith("COUNT ")), None)
    if not line:
        print(r.stdout[-1500:], file=sys.stderr)
        print(r.stderr[-1500:], file=sys.stderr)
        raise SystemExit("the jar reported no skin counts")
    fields = dict(pair.split("=", 1) for pair in line[6:].split())
    data = {
        "product": "ryxo-desktop",
        "what_this_counts": "application skins listed on the Theme engine page, not desktop themes",
        "source": "com.dsx.theme.Themes.all(), read from the built jar",
        "builtin": int(fields["builtin"]),
        "library": int(fields["library"]),
        "total": int(fields["total"]),
        "full_theme_skins": int(fields["full"]),
        "single_part_skins": int(fields["part"]),
        "targets": int(fields["targets"]),
    }
    out = options.out if os.path.isabs(options.out) else os.path.join(ROOT, options.out)
    with open(out, "w", encoding="utf-8") as handle:
        json.dump(data, handle, indent=2)
        handle.write("\n")
    print("wrote %s: %d skins (%d built in, %d from the library)" % (out, data["total"], data["builtin"], data["library"]))
    return 0


if __name__ == "__main__":
    sys.exit(main())
