#!/bin/bash
# Cuts each package into parts small enough to travel between agents, writes a manifest naming every part with its
# SHA-256 and the archive it belongs to, and proves the round trip by joining the parts again and comparing the
# joined file's SHA-256 with the archive it came from. Nothing here uploads or changes a package.
#
# Usage: packaging/download-host/split-for-transfer.sh [outdir]   (default /tmp/transfer-parts)
set -e
cd "$(dirname "$0")/../.."
OUT="${1:-/tmp/transfer-parts}"
PART_BYTES=$((18 * 1024 * 1024))
rm -rf "$OUT"; mkdir -p "$OUT"
MAN="$OUT/PARTS-MANIFEST.txt"
: > "$MAN"
echo "RYXO AI 1.0.0 packages, split for transfer" >> "$MAN"
echo "Each archive is cut into parts of at most $PART_BYTES bytes. Join them in the order listed." >> "$MAN"
echo >> "$MAN"
TOTAL=0
for archive in dist/ryxo-ai-*-linux-x64.tar.gz; do
  name=$(basename "$archive")
  want=$(sha256sum "$archive" | cut -d' ' -f1)
  size=$(stat -c%s "$archive")
  stem="$OUT/$name"
  split -b "$PART_BYTES" -d -a 2 --numeric-suffixes=1 "$archive" "$stem.part"
  parts=$(ls -1 "$stem".part* | sort)
  count=$(printf '%s\n' "$parts" | wc -l | tr -d ' ')
  echo "archive: $name" >> "$MAN"
  echo "bytes:   $size" >> "$MAN"
  echo "sha256:  $want" >> "$MAN"
  echo "parts:   $count" >> "$MAN"
  i=0
  for p in $parts; do
    i=$((i + 1))
    printf '  %d  %s  %s bytes  %s\n' "$i" "$(basename "$p")" "$(stat -c%s "$p")" "$(sha256sum "$p" | cut -d' ' -f1)" >> "$MAN"
  done
  joined="$OUT/.joined-$name"
  cat $parts > "$joined"
  got=$(sha256sum "$joined" | cut -d' ' -f1)
  if [ "$got" != "$want" ]; then
    echo "ROUND TRIP FAILED for $name: joined $got expected $want" >&2
    exit 1
  fi
  echo "round trip ok: $name rejoined from $count parts, sha256 $got" >&2
  rm -f "$joined"
  echo "reassemble:" >> "$MAN"
  echo "  cat $(printf '%s ' $(for p in $parts; do basename "$p"; done))> $name" >> "$MAN"
  echo "verify:" >> "$MAN"
  echo "  sha256sum -c SHA256SUMS --ignore-missing" >> "$MAN"
  echo >> "$MAN"
  TOTAL=$((TOTAL + count))
done
echo "total parts: $TOTAL" >> "$MAN"
echo "total parts: $TOTAL" >&2
ls -l "$OUT" | head -20
