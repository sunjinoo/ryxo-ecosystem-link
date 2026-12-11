#!/usr/bin/env bash
# Writes the sums file a visitor is pointed at: exactly the artifacts this release publishes, one line each.
#
#   DIST=dist OUT=dist/publish/SHA256SUMS.txt packaging/make-publish-sums.sh <zip name>...
#
# The working dist/SHA256SUMS.txt keeps a line for every zip still sitting in dist/, which is right for the machine and
# wrong for a visitor: it would name packages that are not on the host. This file is the publication one, and it carries
# nothing but the named artifacts. Every line is taken from the receipt the cut wrote, then checked against the bytes on
# disk, so a line here can only say what a cut actually produced: a receipt that disagrees with its own archive stops
# the run rather than being copied.
set -euo pipefail
DIST=${DIST:-dist}
OUT=${OUT:-$DIST/publish/SHA256SUMS.txt}
[ "$#" -ge 1 ] || { echo "usage: make-publish-sums.sh <zip name>..." >&2; exit 2; }

mkdir -p "$(dirname "$OUT")"
: > "$OUT"
for name in "$@"; do
  zip="$DIST/$name"
  rec="$DIST/${name%.zip}.txt"
  [ -f "$zip" ] || { echo "refusing: $zip is not in $DIST" >&2; exit 1; }
  [ -f "$rec" ] || { echo "refusing: no receipt at $rec, and a line without one would be a typed hash" >&2; exit 1; }
  # Both receipts name the package hash with "sha256 <hex>"; the Windows receipt has it inline on its first line and
  # the Linux receipt on a line of its own, and the jar hash that follows never matches first.
  want=$(grep -o 'sha256 [0-9a-f]\{64\}' "$rec" | head -1 | cut -d' ' -f2)
  [ -n "$want" ] || { echo "refusing: $rec carries no sha256 for the package" >&2; exit 1; }
  got=$(sha256sum "$zip" | cut -d' ' -f1)
  if [ "$got" != "$want" ]; then
    echo "refusing: $zip hashes $got and its receipt says $want" >&2
    exit 1
  fi
  printf '%s  %s\n' "$want" "$name" >> "$OUT"
done
echo "wrote $OUT, $(grep -c . "$OUT") line(s), each checked against its receipt and its file"
cat "$OUT"
