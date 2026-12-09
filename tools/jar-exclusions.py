#!/usr/bin/env python3
"""Prints the test and tool harnesses that must not be in a shipped jar, one class name per line.

A harness is a class in com/dsx/tools that has a main() and is not named anywhere outside that package. The four
classes there that are not harnesses stay: ClipboardStore and ClipboardWatcher are product code, and EditionTest and
WidgetStudioTest are called by the application itself, so they are named outside the package and are kept by the same
rule that drops the others.

Run with --check to have it exit 1 if any harness class is still in a jar given as the second argument.
"""
import glob
import os
import re
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app", "src", "main", "java")
TOOLS = os.path.join(SRC, "com", "dsx", "tools")


def harnesses():
    everything = {}
    for path in glob.glob(os.path.join(SRC, "**", "*.java"), recursive=True):
        with open(path, encoding="utf-8") as f:
            everything[path] = f.read()
    in_package = {}
    for path in sorted(glob.glob(os.path.join(TOOLS, "*.java"))):
        in_package[os.path.basename(path)[:-5]] = path

    # Kept: anything named by code outside com/dsx/tools, and anything a kept class names - transitively, because
    # EditionTest lives in this package and calls ExportCatalogue at run time. A harness that another kept class needs
    # is not a harness, it is a dependency.
    keep = set()
    changed = True
    while changed:
        changed = False
        for name, path in in_package.items():
            if name in keep:
                continue
            if not re.search(r"public static void main\s*\(", everything[path]):
                continue
            needed = False
            for other, text in everything.items():
                other_name = os.path.basename(other)[:-5]
                if other.startswith(TOOLS + os.sep) and other_name not in keep:
                    continue
                if re.search(r"\b" + re.escape(name) + r"\b", text):
                    needed = True
                    break
            if needed:
                keep.add(name)
                changed = True
    # Everything in the package without a main() is product code or a helper and stays as well.
    out = []
    for name, path in in_package.items():
        if name in keep:
            continue
        if not re.search(r"public static void main\s*\(", everything[path]):
            continue
        out.append(name)
    return sorted(out)


def main():
    names = harnesses()
    if len(sys.argv) > 2 and sys.argv[1] == "--check":
        jar = sys.argv[2]
        inside = []
        with zipfile.ZipFile(jar) as z:
            entries = z.namelist()
            for n in names:
                prefix = "com/dsx/tools/" + n
                for e in entries:
                    if e == prefix + ".class" or e.startswith(prefix + "$"):
                        inside.append(e)
        print("harnesses in the tree: %d, in %s: %d" % (len(names), jar, len(inside)))
        if inside:
            print("\n".join(sorted(inside)[:20]))
            return 1
        return 0
    print("\n".join(names))
    return 0


if __name__ == "__main__":
    sys.exit(main())
