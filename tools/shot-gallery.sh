#!/usr/bin/env bash

# The capture switches this script passes are developer switches, read only in a test build: a shipped build ignores
# them on purpose. Build one here rather than writing an empty capture.
if [ ! -f build/test-build.flag ]; then
  echo "building a test build first: the capture switches are only read there" >&2
  DSX_TEST_BUILD=1 ./build.sh >/dev/null 2>&1 || { echo "the test build failed" >&2; exit 1; }
fi
# Renders desktop themes at one fixed size for the site gallery.
# Usage: tools/shot-gallery.sh <outdir> <first> <last>
# Writes <outdir>/theme-NNN.png at 1420x900, the same frame for every theme.
set -u
OUTDIR="$1"; FIRST="$2"; LAST="$3"
export PATH=/usr/local/bin:/usr/bin:/bin
JH=$HOME/jdk/jdk-17.0.21.1+2; JFX=$HOME/jfx; LIBS=$HOME/libs
CP="build/ryxo.jar:$(ls $JFX/javafx-*-17.0.13-linux.jar|tr '\n' ':')$(ls $LIBS/*.jar|tr '\n' ':')"
mkdir -p "$OUTDIR"
pkill -x Xvfb 2>/dev/null; sleep 0.4; rm -f /tmp/.X99-lock
Xvfb :99 -screen 0 1600x1000x24 >/tmp/xvfb-gallery.log 2>&1 &
XV=$!
sleep 1.5
for n in $(seq "$FIRST" "$LAST"); do
  num=$(printf "%03d" "$n")
  [ -f "$OUTDIR/theme-$num.png" ] && continue
  DISPLAY=:99 $JH/bin/java -Dprism.order=sw -Dfile.encoding=UTF-8 -Ddsx.capture=1 -cp "$CP" com.dsx.ui.Main \
    --snapshot="$OUTDIR/theme-$num.png" --snapshot-delay=3 --size=1420x900 --exit-after-snapshot --desk-capture="$n" \
    >/tmp/gallery-$num.log 2>&1
  if [ -f "$OUTDIR/theme-$num.png" ]; then echo "ok $num $(stat -c%s "$OUTDIR/theme-$num.png")"; else echo "FAIL $num"; fi
done
pkill -x Xvfb 2>/dev/null
