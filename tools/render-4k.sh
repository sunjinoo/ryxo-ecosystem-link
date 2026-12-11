#!/usr/bin/env bash

# The capture switches this script passes are developer switches, read only in a test build: a shipped build ignores
# them on purpose. Build one here rather than writing an empty capture.
if [ ! -f build/test-build.flag ]; then
  echo "building a test build first: the capture switches are only read there" >&2
  DSX_TEST_BUILD=1 ./build.sh >/dev/null 2>&1 || { echo "the test build failed" >&2; exit 1; }
fi
# Renders the 4K theme set in resumable chunks. Each chunk is its own process, so an out-of-memory kill costs only the
# chunk in flight, and a restart continues from the first theme that has no file yet.
set -u
cd "$(dirname "$0")/.."
OUT="${OUT:-/downloads/renders-4k-ship}"
DN="${DISPLAY_NUM:-96}"
CHUNK="${CHUNK:-15}"
HEAP="${HEAP:-900m}"
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
CP="build/ryxo.jar:$(ls "$JFX"/javafx-*-17.0.13-linux.jar | tr '\n' ':')$(ls "$LIBS"/*.jar | tr '\n' ':')"
mkdir -p "$OUT"
Xvfb ":$DN" -screen 0 3840x2160x24 >/tmp/xvfb-$DN.log 2>&1 &
sleep 3
while :; do
  NEXT=$(python3 - "$OUT" <<'PY'
import os, sys
out = sys.argv[1]
for n in range(1, 301):
    if not os.path.exists(os.path.join(out, "theme-%d.jpg" % n)):
        print(n); break
else:
    print(0)
PY
)
  [ "$NEXT" = "0" ] && { echo "$(date +%H:%M:%S) all 300 present"; break; }
  END=$(( NEXT + CHUNK - 1 )); [ "$END" -gt 300 ] && END=300
  echo "$(date +%H:%M:%S) chunk $NEXT..$END"
  DISPLAY=":$DN" "$JH/bin/java" -Xmx"$HEAP" -Dprism.order=sw -Dfile.encoding=UTF-8 \
    -Ddsx.sweepJpg=1 -Ddsx.home=/tmp/sweep4k -cp "$CP" com.dsx.ui.Main \
    --size=3840x2160 --view=desktop --sweep-dir="$OUT" \
    --sweep-from="$NEXT" --sweep-to="$END" --sweep-delay=0.4 --exit-after-snapshot >> /tmp/render4k.log 2>&1
  echo "$(date +%H:%M:%S) chunk ended rc=$? files=$(ls "$OUT"/theme-*.jpg 2>/dev/null | wc -l)"
done
echo "$(date +%H:%M:%S) finished, files=$(ls "$OUT"/theme-*.jpg 2>/dev/null | wc -l)"
