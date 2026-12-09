#!/usr/bin/env python3
"""Writes the desktop theme catalogue as build data, so no page has to carry a theme count a person typed.

The list lives in code (com.dsx.desktop.DesktopThemes.ALL, the same list the desktop view and the theme picker read),
so the only honest source for a count is that list. This asks the built jar for it and writes the numbers beside the
manifests, where the site can read them like any other build data.

    python3 tools/build-theme-catalogue.py [--planned 300] [--jar build/ryxo.jar] [--out dist/packages/theme-catalogue.json]

Run it against the full Infinity jar at packaging time, never an edition build: a Lite jar has pages cut out of it,
so asking a Lite jar for the catalogue would write a count that describes the wrong product.
"""
import argparse, json, os, subprocess, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
HOME = os.path.expanduser("~")

PROBE = """
var all = com.dsx.desktop.DesktopThemes.ALL;
for (var t : all) System.out.println("T " + t.number + "|" + t.nameEn + "|" + t.key());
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
    parser.add_argument("--planned", type=int, default=300,
                        help="how many desktop themes the product plans to ship")
    parser.add_argument("--jar", default="build/ryxo.jar")
    parser.add_argument("--out", default="dist/packages/theme-catalogue.json")
    options = parser.parse_args()
    jh = os.environ.get("JH", os.path.join(HOME, "jdk", "jdk-17.0.21.1+2"))
    probe = os.path.join(ROOT, "build", "theme-probe.jsh")
    os.makedirs(os.path.dirname(probe), exist_ok=True)
    with open(probe, "w", encoding="utf-8") as handle:
        handle.write(PROBE)
    result = subprocess.run([os.path.join(jh, "bin", "jshell"), "--class-path", classpath(options.jar), "-q", probe],
                            capture_output=True, text=True, cwd=ROOT)
    themes = []
    for line in result.stdout.splitlines():
        if not line.startswith("T "):
            continue
        number, name, key = (line[2:].split("|") + ["", ""])[:3]
        themes.append({"number": int(number), "name": name, "key": key})
    if not themes:
        print(result.stdout[-2000:], file=sys.stderr)
        print(result.stderr[-2000:], file=sys.stderr)
        raise SystemExit("the jar reported no desktop themes")
    themes.sort(key=lambda t: t["number"])
    numbers = [t["number"] for t in themes]
    catalogue = {
        "product": "ryxo-desktop",
        "source": "com.dsx.desktop.DesktopThemes.ALL, read from the built jar",
        "built": len(themes),
        "planned": options.planned,
        "outstanding": max(0, options.planned - len(themes)),
        "highest_number": max(numbers),
        "core": sum(1 for n in numbers if n <= 275),
        "deep": sum(1 for n in numbers if n > 275),
        "numbers": numbers,
        "themes": themes,
    }
    out = options.out if os.path.isabs(options.out) else os.path.join(ROOT, options.out)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8") as handle:
        json.dump(catalogue, handle, indent=2, ensure_ascii=False)
        handle.write("\n")
    print("wrote %s: built %d of %d planned, %d outstanding, highest number %d"
          % (out, catalogue["built"], catalogue["planned"], catalogue["outstanding"], catalogue["highest_number"]))
    return 0


if __name__ == "__main__":
    sys.exit(main())
