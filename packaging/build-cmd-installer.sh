#!/usr/bin/env bash
# Stamps the Windows installer with the file names and checksums of the published Windows packages and writes the
# downloadable copy into dist/. The checksums come from a SHA256SUMS.txt, by default the one in dist/, and the names
# are the ones that file lists: nothing is typed in by hand, so a stamped name always matches a published file.
# An edition with no line in that file is stamped PENDING, and the installer then does not offer it at all.
#
# Stamp against the release's own file, not the local one, so the installer offers exactly what is downloadable:
#   curl -fsSL <release>/SHA256SUMS.txt -o /tmp/published-SHA256SUMS.txt
#   SUMS_FILE=/tmp/published-SHA256SUMS.txt packaging/build-cmd-installer.sh
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
SRC="$ROOT/packaging/windows/installer.cmd"
OUT="$ROOT/dist/installer.cmd"
SUMS="${SUMS_FILE:-$ROOT/dist/SHA256SUMS.txt}"
VERSION=2.0.0

[ -f "$SUMS" ] || { echo "no checksum file at $SUMS" >&2; exit 1; }

# name_for <edition>: the newest published package for that edition, as listed in the checksum file.
name_for() {
  awk -v ed="$1" -v v="$VERSION" '
    $2 ~ ("^ryxo-" v "-" ed "\\.[0-9]+-windows-x64\\.zip$") {
      n = $2
      sub(/-windows-x64\.zip$/, "", n)
      sub(/^.*\./, "", n)
      rev = n + 0
      if (rev > best) { best = rev; name = $2 }
    }
    END { if (name != "") print name }
  ' "$SUMS"
}

hash_for() {
  awk -v f="$1" '$2==f {print $1; exit}' "$SUMS"
}

LITE_FILE=$(name_for lite)
MAX_FILE=$(name_for max)
INFINITY_FILE=$(name_for infinity)

# stamp <name>: the file name to write and its checksum, or PENDING for both.
stamp_name() {
  if [ -n "$1" ]; then printf '%s' "$1"; else printf '%s' PENDING; fi
}
stamp_hash() {
  if [ -z "$1" ]; then printf '%s' PENDING; return 0; fi
  local h; h=$(hash_for "$1")
  if [ -z "$h" ]; then echo "listed but no checksum: $1" >&2; exit 1; fi
  printf '%s' "$h"
}

LITE_F=$(stamp_name "$LITE_FILE");   LITE_H=$(stamp_hash "$LITE_FILE")
MAX_F=$(stamp_name "$MAX_FILE");     MAX_H=$(stamp_hash "$MAX_FILE")
INF_F=$(stamp_name "$INFINITY_FILE"); INF_H=$(stamp_hash "$INFINITY_FILE")

mkdir -p "$ROOT/dist"
sed -e "s|__LITE_FILE__|$LITE_F|" -e "s|__LITE_SHA__|$LITE_H|" \
    -e "s|__MAX_FILE__|$MAX_F|" -e "s|__MAX_SHA__|$MAX_H|" \
    -e "s|__INFINITY_FILE__|$INF_F|" -e "s|__INFINITY_SHA__|$INF_H|" \
    "$SRC" > "$OUT"

# A placeholder that survived would ship as a literal __NAME__ in the buyer's installer. The pattern needs a letter,
# or the ASCII logo in the banner (runs of underscores) counts as a placeholder.
if grep -n '__[A-Z][A-Z_]*__' "$OUT"; then
  echo "unstamped placeholders left in $OUT" >&2
  exit 1
fi

printf 'installer.cmd stamped against %s\n' "$SUMS"
printf '  Lite      %s  %s\n' "$LITE_F" "$LITE_H"
printf '  Max       %s  %s\n' "$MAX_F" "$MAX_H"
printf '  Infinity  %s  %s\n' "$INF_F" "$INF_H"
ls -l "$OUT" | awk '{print "file:", $9, $5" bytes"}'
sha256sum "$OUT"
