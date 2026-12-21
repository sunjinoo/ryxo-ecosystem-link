#!/bin/bash
# The freeze run, in one command, so the person running it types nothing under time pressure.
#
#   PKG_BASE_COMMIT=<the frozen commit> PKG_REV=<revision> bash packaging/freeze-run.sh
#   PKG_BASE_COMMIT=<sha> PKG_REV=96 bash packaging/freeze-run.sh --dry-run
#
# It cuts the four packages, cuts each of them a second time into a scratch directory and compares the bytes, writes
# the publication sums file, regenerates the manifest at the frozen commit and checks the commit it names, and extracts
# the four jars with their build records and hashes. It never uploads, never deploys, never tags, never touches a
# release. Everything it prints also goes to /tmp/freeze-<revision>.log.
#
# If any step fails the run stops there and says which step, and nothing after it is attempted.
set -uo pipefail
cd "$(dirname "$0")/.."
ROOT=$PWD
VER=$(tr -d '\n' < app/version.txt)
[ -n "$VER" ] || { echo "refusing: app/version.txt names no version" >&2; exit 1; }

DRY=0
[ "${1:-}" = "--dry-run" ] && DRY=1
REV=${PKG_REV:?set PKG_REV (the revision the publisher names)}
BASE=${PKG_BASE_COMMIT:?set PKG_BASE_COMMIT (the frozen commit)}
OUT=${OUT:-/home/sandbox/freeze-$REV}
LOG=/tmp/freeze-$REV.log
: > "$LOG"

say() { echo "$@" | tee -a "$LOG"; }
run() {
  say "\$ $*"
  if [ "$DRY" = "1" ]; then return 0; fi
  "$@" 2>&1 | tee -a "$LOG"
  return "${PIPESTATUS[0]}"
}
die() { say "STOPPED: $*"; exit 1; }

say "== freeze run at revision $REV, frozen commit $BASE, packaging commit $(git rev-parse --short HEAD)"
say "== output $OUT, log $LOG"

# ---- 0. what must be true before the first cut ---------------------------------------------------------------
[ "$DRY" = "1" ] || [ -z "$(git status --porcelain)" ] || die "the tree is not clean"
for v in JH WIN_JDK JFX LIBS; do
  [ -n "${!v:-}" ] || die "$v is not set"
  [ "$DRY" = "1" ] || [ -e "${!v}" ] || die "$v points at ${!v}, which does not exist"
done
for f in "$HOME/.ryxo-release/desktop-release-ed25519.key" "$HOME/.ryxo-release/desktop-release.der" \
         "$HOME/.ryxo-release/ecosystem-code.txt" "$HOME/.ryxo-release/presentmon/PresentMon.exe" \
         "assets/ai-engines/qwen2.5-0.5b-instruct-q5_k_m.gguf"; do
  [ "$DRY" = "1" ] || [ -e "$f" ] || die "pinned input missing: $f"
done
[ "$DRY" = "1" ] || [ -n "${DSX_AI_RUNTIME_LINUX:-}" ] || die "DSX_AI_RUNTIME_LINUX is not set (the unpacked llama.cpp Linux runtime)"
[ "$DRY" = "1" ] || [ -d "${DSX_AI_RUNTIME_LINUX:-/nonexistent}" ] || die "DSX_AI_RUNTIME_LINUX=${DSX_AI_RUNTIME_LINUX:-} is not a directory"
for e in lite max infinity; do
  [ -e "dist/ryxo-$VER-$e.$REV-windows-x64.zip" ] && die "revision $REV already has a $e zip in dist/; a revision is never reused"
done
[ -e "dist/ryxo-$VER.$REV-linux-x64.zip" ] && die "revision $REV already has a linux zip in dist/"
mkdir -p "$OUT" || die "cannot create $OUT"
say "== preflight passed"

# ---- 1. the four cuts ---------------------------------------------------------------------------------------
export PKG_BASE_COMMIT=$BASE
# One build timestamp for the whole run, so the repeat cuts below stay byte identical: BUILD.txt records when the
# package was built, and a wall clock read once per cut would make two cuts of one commit differ by that one line.
export BUILD_TIMESTAMP=${BUILD_TIMESTAMP:-$(date -u +%Y-%m-%dT%H:%M:%SZ)}
for e in lite max infinity; do
  run env PKG_REV="$REV" bash packaging/build-windows-edition.sh "$e" || die "the $e cut failed"
done
run env PKG_REV="$REV" bash packaging/build-linux-edition.sh infinity || die "the Linux cut failed"

# ---- 2. the repeat cuts, compared byte for byte, in priority order -------------------------------------------
# Priority, set by the publisher on 11 December: Infinity Windows, then Linux, then Max, then Lite - the flagship
# first, then the two packages nobody has ever reproduced. A package that is not repeat-cut is never claimed as
# reproducible anywhere; REPEAT_SKIP names the ones to leave out when the clock is short, and the run records them.
REPEAT_ORDER=${REPEAT_ORDER:-"infinity linux max lite"}
REPEAT_SKIP=${REPEAT_SKIP:-}
SKIPPED=""
REPEATED=""
for item in $REPEAT_ORDER; do
  case " $REPEAT_SKIP " in *" $item "*) SKIPPED="$SKIPPED $item"; continue ;; esac
  REPEATED="$REPEATED $item"
  case "$item" in
    infinity) zip="ryxo-$VER-infinity.$REV-windows-x64.zip"; cutter="bash packaging/build-windows-edition.sh infinity" ;;
    max)      zip="ryxo-$VER-max.$REV-windows-x64.zip";      cutter="bash packaging/build-windows-edition.sh max" ;;
    lite)     zip="ryxo-$VER-lite.$REV-windows-x64.zip";     cutter="bash packaging/build-windows-edition.sh lite" ;;
    linux)    zip="ryxo-$VER.$REV-linux-x64.zip";            cutter="bash packaging/build-linux-edition.sh infinity" ;;
    *) die "unknown repeat target $item" ;;
  esac
  say "== repeat cut: $item"
  run env DIST="$OUT/repeat-$item" PKG_REV="$REV" $cutter || die "the $item repeat cut failed"
  run cmp "$OUT/repeat-$item/$zip" "dist/$zip" || die "$item is not reproducible: the two cuts differ"
  [ "$DRY" = "1" ] || say "   $item repeat cut is byte identical"
done
if [ -n "$SKIPPED" ]; then
  say "== NOT repeat-cut:${SKIPPED} - determinism is not claimed for these"
else
  say "== all four packages were repeat-cut and are byte identical"
fi
[ "$DRY" = "1" ] || printf 'repeat-cut:%s\nnot repeat-cut:%s\n' \
  "$(echo $REPEATED | tr ' ' ',')" "$(echo ${SKIPPED:-none} | tr ' ' ',')" >> "$OUT/hashes.txt"

# ---- 3. the publication sums --------------------------------------------------------------------------------
run env DIST=dist OUT="$OUT/SHA256SUMS.txt" packaging/make-publish-sums.sh \
  "ryxo-$VER-lite.$REV-windows-x64.zip" "ryxo-$VER-max.$REV-windows-x64.zip" \
  "ryxo-$VER-infinity.$REV-windows-x64.zip" "ryxo-$VER.$REV-linux-x64.zip" \
  || die "the publication sums file could not be written"

# ---- 4. the manifest, generated at the frozen commit and checked by the commit it names ---------------------
if [ "$DRY" != "1" ]; then
  BUILD_JAR_SHA=$(sha256sum build/ryxo.jar 2>/dev/null | cut -d' ' -f1)
  say "== build/ryxo.jar at manifest time: ${BUILD_JAR_SHA:-absent}"
fi
run git checkout -q "$BASE" || die "could not check out the frozen commit $BASE"
run python3 tools/build-manifest.py --out "$OUT/manifest.json" || die "the manifest could not be generated"
if [ "$DRY" != "1" ]; then
  named=$(python3 -c "import json,sys;print(json.load(open('$OUT/manifest.json'))['source_commit'])")
  want=$(git rev-parse --short "$BASE")
  [ "$named" = "$want" ] || die "the manifest names $named and the frozen commit is $want"
  say "== the manifest names the frozen commit $named"
fi
run git checkout -q - || die "could not return to the packaging commit"

# ---- 5. the four jars, their build records and every hash ---------------------------------------------------
if [ "$DRY" != "1" ]; then
  mkdir -p "$OUT/jars"
  : > "$OUT/hashes.txt"
  for spec in "lite:ryxo-$VER-lite.$REV-windows-x64.zip" "max:ryxo-$VER-max.$REV-windows-x64.zip" \
              "infinity:ryxo-$VER-infinity.$REV-windows-x64.zip" "linux:ryxo-$VER.$REV-linux-x64.zip"; do
    e=${spec%%:*}; zip=${spec#*:}
    unzip -o -q "dist/$zip" "lib/ryxo.jar" -d "$OUT/jars/$e" || die "could not extract lib/ryxo.jar from $zip"
    cp "$OUT/jars/$e/lib/ryxo.jar" "$OUT/jars/${zip%.zip}--ryxo.jar"
    rm -rf "$OUT/jars/$e"
    unzip -o -q "dist/$zip" "build-record.json" -d "$OUT/jars/$e-record" 2>/dev/null
    [ -f "$OUT/jars/$e-record/build-record.json" ] && mv "$OUT/jars/$e-record/build-record.json" "$OUT/jars/${zip%.zip}--build-record.json"
    rmdir "$OUT/jars/$e-record" 2>/dev/null
    {
      printf '%s\n' "$zip"
      printf '  package %s bytes  sha256 %s\n' "$(stat -c%s "dist/$zip")" "$(sha256sum "dist/$zip" | cut -d' ' -f1)"
      printf '  jar     %s bytes  sha256 %s\n' "$(stat -c%s "$OUT/jars/${zip%.zip}--ryxo.jar")" "$(sha256sum "$OUT/jars/${zip%.zip}--ryxo.jar" | cut -d' ' -f1)"
      jsha=$(sha256sum "$OUT/jars/${zip%.zip}--ryxo.jar" | cut -d' ' -f1)
      [ "$jsha" = "${BUILD_JAR_SHA:-none}" ] && printf '  this is the jar the manifest describes as desktop.core\n'
    } | tee -a "$OUT/hashes.txt"
  done
  cp "$OUT/SHA256SUMS.txt" "$OUT/SHA256SUMS-publish.txt" 2>/dev/null
fi

say "== done: packages in dist/, everything else in $OUT"
say "== nothing was uploaded, deployed or tagged"
[ "$DRY" = "1" ] && say "== this was a dry run: no command was executed"
exit 0
