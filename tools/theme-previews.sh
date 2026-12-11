#!/bin/bash

# The capture switches this script passes are developer switches, read only in a test build: a shipped build ignores
# them on purpose. Build one here rather than writing an empty capture.
if [ ! -f build/test-build.flag ]; then
  echo "building a test build first: the capture switches are only read there" >&2
  DSX_TEST_BUILD=1 ./build.sh >/dev/null 2>&1 || { echo "the test build failed" >&2; exit 1; }
fi
# Genuine per-theme captures for the site: one 1280x800 JPEG per theme, compressed for the web.
# Usage: tools/theme-previews.sh FROM TO [OUTDIR]
set -u
FROM=${1:?from}; TO=${2:?to}; OUT=${3:-/downloads/theme-previews}
SIZE=${SIZE:-1280x800}
SCREEN=${SCREEN:-1400x900}
Q=${Q:-82}
JH=${JH:-$HOME/jdk/jdk-17.0.21.1+2}; LIBS=${LIBS:-$HOME/libs}
CP="build/ryxo.jar:$(ls "$HOME"/jfx/javafx-*-17.0.13-linux.jar | tr '\n' ':')$(ls "$LIBS"/*.jar | tr '\n' ':')"
mkdir -p "$OUT"
DISPLAY_NUM=$((90 + RANDOM % 8))
Xvfb ":$DISPLAY_NUM" -screen 0 ${SCREEN}x24 >/dev/null 2>&1 &
XPID=$!
sleep 2
for n in $(seq "$FROM" "$TO"); do
  png="/tmp/preview-$n.png"
  DISPLAY=":$DISPLAY_NUM" timeout 45 "$JH/bin/java" -Dprism.order=sw -Ddsx.home="/tmp/dsxPrev$n" -cp "$CP" \
    com.dsx.ui.Main --nav=desktop --desk-theme="$n" --size=$SIZE --snapshot="$png" \
    --snapshot-delay=4 --exit-after-snapshot >/dev/null 2>&1
  if [ -f "$png" ]; then
    python3 - "$png" "$OUT/theme-$n.jpg" <<'PY'
import sys
from PIL import Image
src, dst = sys.argv[1], sys.argv[2]
im = Image.open(src).convert("RGB")
im.save(dst, "JPEG", quality=int(__import__("os").environ.get("Q","82")), optimize=True, progressive=True)
PY
    printf '%s %s\n' "$n" "$(stat -c%s "$OUT/theme-$n.jpg")"
  else
    printf '%s FAILED\n' "$n"
  fi
  rm -f "$png"
done
kill "$XPID" 2>/dev/null
