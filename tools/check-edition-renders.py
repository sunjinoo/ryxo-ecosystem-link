#!/usr/bin/env python3
"""Reads the theme renders out of a built package and says whether they are the edition's own resolution.

The roadmap asks for Lite 1080p, Max 2K and Infinity 4K, and the failure this guards against is silent: a package that
carries the 1080p set still shows a full theme gallery, still renders, and only looks wrong to someone who knows what
a 4K theme should look like. So this reads the pixels of the file that actually ships.

    tools/check-edition-renders.py --package dist/ryxo-max-100.zip --edition max
    tools/check-edition-renders.py --package /tmp/work --edition infinity     (a staged folder works too)

Exit 0 when every render in the package is the expected size and the count is right, 1 otherwise.
"""
import argparse
import os
import struct
import sys
import zipfile

# What each edition is supposed to carry. One table, so the answer cannot drift between the cut and the check.
EXPECTED = {"lite": (1920, 1080), "max": (2560, 1440), "infinity": (3840, 2160)}
# Every edition carries the same number of renders; the count comes from the 1080p set in the repo, not from a constant.
COUNT_FROM = "assets/renders"


def jpeg_size(data):
    """Width and height out of a JPEG, from its SOF marker. No image library, so the case runs anywhere."""
    i = 2
    while i < len(data) - 9:
        if data[i] != 0xFF:
            i += 1
            continue
        marker = data[i + 1]
        if marker in (0xD8, 0xD9) or 0xD0 <= marker <= 0xD7 or marker == 0x01:
            i += 2
            continue
        length = struct.unpack(">H", data[i + 2:i + 4])[0]
        if marker in (0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF):
            height, width = struct.unpack(">HH", data[i + 5:i + 9])
            return width, height
        i += 2 + length
    return None


def renders(package):
    """(name, bytes-reader) for every theme render in the package, whichever kind of package it is."""
    if os.path.isdir(package):
        out = []
        for base, _dirs, files in os.walk(package):
            for f in files:
                if f.startswith("theme-") and f.endswith(".jpg"):
                    path = os.path.join(base, f)
                    out.append((os.path.relpath(path, package), path, None))
        return out, None
    if zipfile.is_zipfile(package):
        zf = zipfile.ZipFile(package)
        out = []
        for n in zf.namelist():
            if "/theme-" in n and n.endswith(".jpg"):
                out.append((n, None, zf))
        return out, zf
    raise SystemExit("check-edition-renders: %s is neither a folder nor a zip" % package)


def expected_count(root):
    base = os.path.join(root, COUNT_FROM)
    return len([f for f in os.listdir(base) if f.startswith("theme-") and f.endswith(".jpg")]) if os.path.isdir(base) else 0


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--package", required=True)
    ap.add_argument("--edition", required=True)
    ap.add_argument("--root", default=".")
    a = ap.parse_args()
    if a.edition not in EXPECTED:
        raise SystemExit("check-edition-renders: unknown edition '%s'" % a.edition)
    want = EXPECTED[a.edition]
    want_count = expected_count(a.root) or 300
    entries, zf = renders(a.package)
    failures = 0

    def say(ok, what):
        nonlocal failures
        print(("PASS " if ok else "FAIL ") + what)
        if not ok:
            failures += 1

    say(len(entries) == want_count, "%s carries %d theme renders (expected %d)" % (a.edition, len(entries), want_count))
    # Every file, not a sample: a set can be complete in count and wrong in size for the ones that were re-rendered.
    wrong = []
    for name, path, archive in entries:
        data = archive.read(name) if archive else open(path, "rb").read()
        size = jpeg_size(data)
        if size != want:
            wrong.append((name, size))
    say(not wrong, "every render is %dx%d" % want if not wrong else
        "every render is %dx%d - %d are not, first: %s" % (want[0], want[1], len(wrong), wrong[:3]))
    if zf:
        zf.close()
    print("ALL PASS" if failures == 0 else "%d FAILED" % failures)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
