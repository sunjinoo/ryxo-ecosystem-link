"""Packs a jpackage app image into an installer: the program, then the compressed payload, then a 16-byte footer.

The footer is the payload's length and a marker, both little-endian 64-bit, so the installer can find its payload in
its own file without a resource compiler ever holding it.
"""
import argparse
import hashlib
import os
import shutil
import struct
import sys
import zipfile

MARKER = 0x5259584F50415931  # "RYXOPAY1"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--image", required=True)
    ap.add_argument("--setup", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--zip", default=None)
    a = ap.parse_args()

    zip_path = a.zip or (a.out + ".payload.zip")
    files = 0
    total = 0
    with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as z:
        for root, dirs, names in os.walk(a.image):
            dirs.sort()
            for name in sorted(names):
                path = os.path.join(root, name)
                rel = os.path.relpath(path, a.image).replace(os.sep, "/")
                z.write(path, rel)
                files += 1
                total += os.path.getsize(path)
    print("payload: %d files, %d bytes raw, %d bytes zipped" % (files, total, os.path.getsize(zip_path)))

    shutil.copyfile(a.setup, a.out)
    with open(zip_path, "rb") as payload, open(a.out, "ab") as exe:
        shutil.copyfileobj(payload, exe, 1024 * 1024)
        exe.write(struct.pack("<QQ", os.path.getsize(zip_path), MARKER))

    size = os.path.getsize(a.out)
    digest = hashlib.sha256()
    with open(a.out, "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            digest.update(chunk)
    print("installer: %d bytes, sha256 %s" % (size, digest.hexdigest()))
    return 0


if __name__ == "__main__":
    sys.exit(main())
