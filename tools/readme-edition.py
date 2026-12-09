#!/usr/bin/env python3
"""Names the edition and the build in the README a Windows package ships.

The same README.txt goes into all three editions, and its first two lines used to say "INFINITY EDITION" and
"build infinity.1" in every one of them, so a Lite zip told the reader it was something it was not. The
packaging scripts call this after copying it.

    readme-edition.py <readme> <edition> <version>

<version> is the package version, such as 2.0.0-lite.1.
"""
import sys


def main():
    if len(sys.argv) != 4:
        print(__doc__.strip().splitlines()[-1], file=sys.stderr)
        return 2
    path, edition, version = sys.argv[1:4]
    with open(path, encoding="utf-8") as f:
        lines = f.read().replace("\r\n", "\n").split("\n")
    if len(lines) < 2:
        print("readme-edition: %s has no header to name" % path, file=sys.stderr)
        return 1
    lines[0] = "Ryxo - " + edition.upper() + " EDITION"
    lines[1] = "Version " + version + " - Windows x64"
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))
    print("   README names " + edition + ", version " + version)
    return 0


if __name__ == "__main__":
    sys.exit(main())
