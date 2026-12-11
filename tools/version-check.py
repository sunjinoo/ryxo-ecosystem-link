#!/usr/bin/env python3
"""One authoritative version string, and the build fails when an artifact disagrees with it.

The authority is com.dsx.core.AppVersion.VERSION, because it is the constant the application itself compiles in: the
window, the installer, the build-record check and the audit tag all read it, and a record is refused when its version
field disagrees with it. Anything that ships a version string must carry that base version, optionally followed by the
edition and revision that name the cut (2.0.0-infinity.1 is the 2.0.0 build, infinity edition, revision 1).

Usage: tools/version-check.py [--quiet]
Exit 0 when every shipped string agrees with AppVersion.VERSION, 1 with a line per disagreement.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "app/version.txt"

# Files that ship or describe a cut, with the shape of the version each one states.
ARTIFACTS = [
    ("app/resources/THIRD-PARTY-NOTICES.txt", r"^Version ([0-9][^\s]*)"),
    ("packaging/windows/README.txt", r"^Version ([0-9][^\s]*)"),
]


def authority():
    """app/version.txt: the one line build.sh generates AppVersion.VERSION from and every packaging script reads."""
    text = SOURCE.read_text(encoding="utf-8").strip()
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", text):
        raise SystemExit("refusing: app/version.txt must be one plain version like 2.0.0, and it says %r" % text)
    return text


def base(version):
    """The product version without the edition and revision suffix: 2.0.0-infinity.1 -> 2.0.0."""
    return version.split("-", 1)[0]


def main(argv):
    quiet = "--quiet" in argv
    want = authority()
    bad = 0
    for rel, pattern in ARTIFACTS:
        path = ROOT / rel
        if not path.is_file():
            print("FAIL  %s is missing, so its version cannot be checked" % rel)
            bad += 1
            continue
        found = None
        for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
            m = re.match(pattern, line)
            if m:
                found = m.group(1)
                break
        if found is None:
            print("FAIL  %s states no version, so nothing proves which build it belongs to" % rel)
            bad += 1
        elif base(found) != want:
            print("FAIL  %s says %s and AppVersion.VERSION says %s: two version strings in one artifact"
                  % (rel, found, want))
            bad += 1
        elif not quiet:
            print("ok    %s: %s (product version %s)" % (rel, found, want))
    if bad == 0:
        print("VERSION CHECK: every shipped string agrees with AppVersion.VERSION %s" % want)
        return 0
    print("VERSION CHECK: %d disagreement(s)" % bad)
    return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
