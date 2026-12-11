#!/usr/bin/env bash
# Renders the 300 theme renders at a chosen size, one chunk at a time.
#
# The app draws the theme and snapshots its own window, so a render at 2560x1440 or 3840x2160 is the layout at that
# size - not the 1080p files enlarged. Resumable: each chunk starts at the first theme with no file in OUT, so a killed
# run loses only the chunk in flight.
#
# Usage: tools/render-theme-set.sh WIDTHxHEIGHT OUTDIR [chunk] [--all]
#   tools/render-theme-set.sh 2560x1440 /downloads/renders-2k 20        one chunk of 20 themes
#   tools/render-theme-set.sh 3840x2160 /downloads/renders-4k 20 --all  every remaining theme
# Exit: 0 when the chunk it ran finished, 1 when the build or the capture failed.
set -u
cd "$(dirname "$0")/.."
SIZE="${1:?size, e.g. 2560x1440}"
OUT="${2:?output directory}"
CHUNK="${3:-15}"
ALL=0
[ "${4:-}" = "--all" ] && ALL=1
W="${SIZE%x*}"; H="${SIZE#*x}"
JH="${JH:-$HOME/jdk/jdk-17.0.13+11}"
LIBS="${LIBS:-$HOME/libs}"
JFX="${JFX:-$HOME/jfx}"
CP="build/ryxo.jar:$(ls "$JFX"/javafx-*-17.0.13-linux.jar | tr '\n' ':')$(ls "$LIBS"/*.jar | tr '\n' ':')"

# The capture switches are developer switches and a shipped build ignores them, so a test build is required.
if [ ! -f build/test-build.flag ]; then
  echo "building a test build first: the capture switches are only read there" >&2
  DSX_TEST_BUILD=1 ./build.sh >/dev/null 2>&1 || { echo "the test build failed" >&2; exit 1; }
fi
mkdir -p "$OUT"

next_missing() {
  python3 - "$OUT" <<'PY'
import os, sys
out = sys.argv[1]
for n in range(1, 301):
    if not os.path.exists(os.path.join(out, "theme-%d.jpg" % n)):
        print(n); break
else:
    print(0)
PY
}

while :; do
  NEXT=$(next_missing)
  [ "$NEXT" = "0" ] && { echo "$(date +%H:%M:%S) $SIZE all 300 present in $OUT"; exit 0; }
  END=$(( NEXT + CHUNK - 1 )); [ "$END" -gt 300 ] && END=300
  echo "$(date +%H:%M:%S) $SIZE chunk $NEXT..$END"
  xvfb-run -a -s "-screen 0 ${W}x${H}x24" "$JH/bin/java" -Xmx800m -Dprism.order=sw -Dfile.encoding=UTF-8 \
    -Ddsx.sweepJpg=1 -Ddsx.home="/tmp/sweep-$W" -cp "$CP" com.dsx.ui.Main \
    --size="$SIZE" --view=desktop --sweep-dir="$OUT" \
    --sweep-from="$NEXT" --sweep-to="$END" --sweep-delay=0.05 --exit-after-snapshot
  rc=$?
  echo "$(date +%H:%M:%S) chunk ended rc=$rc files=$(ls "$OUT"/theme-*.jpg 2>/dev/null | wc -l)"
  [ "$rc" -ne 0 ] && exit 1
  [ "$ALL" = "1" ] || exit 0
done
