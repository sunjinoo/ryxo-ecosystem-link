#!/usr/bin/env bash
# Stamps the Windows installer with the checksums of the published Windows packages and writes the
# downloadable copy into dist/. The checksums come from dist/SHA256SUMS.txt, which is computed from the
# bytes; if a package is not there, the installer is stamped PENDING and its menu says the package is not
# published instead of failing obscurely at download time.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
SRC="$ROOT/packaging/windows/installer.cmd"
OUT="$ROOT/dist/installer.cmd"
# SUMS_FILE lets the installer be stamped against what is actually published (the download host's
# SHA256SUMS.txt) instead of the local build output, so a package that is not downloadable is offered
# as "not published" rather than as a link that would fail.
SUMS="${SUMS_FILE:-$ROOT/dist/SHA256SUMS.txt}"

hash_for() {
  if [ -f "$SUMS" ]; then
    awk -v f="$1" '$2==f {print $1}' "$SUMS" | head -1
  fi
}

FULL=$(hash_for "ryxo-2.0.0.1-infinity.1-windows-x64-full.zip")
LITE=$(hash_for "ryxo-2.0.0.1-infinity.1-windows-x64-lite.zip")
[ -n "${FULL:-}" ] || FULL=PENDING
[ -n "${LITE:-}" ] || LITE=PENDING

mkdir -p "$ROOT/dist"
sed -e "s|__FULL_SHA__|$FULL|" -e "s|__LITE_SHA__|$LITE|" "$SRC" > "$OUT"
printf 'installer.cmd stamped: full=%s lite=%s\n' "$FULL" "$LITE"
ls -l "$OUT" | awk '{print "file:", $9, $5" bytes"}'
sha256sum "$OUT"
