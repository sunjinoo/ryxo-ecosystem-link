#!/usr/bin/env python3
"""Checks that a built jar carries no class from com/dsx/tools.

Every class in com/dsx/tools is a self test, a probe or a screenshot helper: they are compiled so the tests can run
here, and they must never ship. The rule is the package, not a name list and not "has a main()" - a helper with no
main() is still a test helper, and a name list only ever agrees with itself.

Run with --check JAR to inspect a jar's actual contents. It exits 1 when any entry from that package is inside, which
is the only question worth asking of a built artifact.
"""
import sys
import zipfile

PACKAGE = "com/dsx/tools/"


def in_jar(jar):
    with zipfile.ZipFile(jar) as z:
        return sorted(n for n in z.namelist() if n.startswith(PACKAGE))


def main():
    if len(sys.argv) < 3 or sys.argv[1] != "--check":
        print("usage: jar-exclusions.py --check JAR", file=sys.stderr)
        return 2
    jar = sys.argv[2]
    inside = in_jar(jar)
    print("classes from %s in %s: %d" % (PACKAGE, jar, len(inside)))
    if inside:
        print("\n".join(inside[:40]))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
