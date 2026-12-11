#!/bin/bash

# The capture switches this script passes are developer switches, read only in a test build: a shipped build ignores
# them on purpose. Build one here rather than writing an empty capture.
if [ ! -f build/test-build.flag ]; then
  echo "building a test build first: the capture switches are only read there" >&2
  DSX_TEST_BUILD=1 ./build.sh >/dev/null 2>&1 || { echo "the test build failed" >&2; exit 1; }
fi
# Captures the whole-window picture the Themes page shows under a library skin's drawn preview:
# one 1280x800 JPEG per skin, into OUTDIR, named <id>.jpg, which is what SkinCapture.library reads from the package's
# skins/ folder. Resumes: a skin that already has a picture in OUTDIR is skipped, so an interrupted set continues
# instead of starting again.
#
# -Ddsx.captureNoEdition leaves the edition name out of the rail. One picture is shown in every edition, so a picture
# that named the edition it was taken in tells a buyer on Lite or Infinity that they are looking at another build.
#
# Usage: tools/library-skin-captures.sh OUTDIR [COUNT] [IDS-FILE]
set -u
OUT=${1:?outdir}
COUNT=${2:-20}
IDS_FILE=${3:-}
JH=${JH:-$HOME/jdk/jdk-17.0.21.1+2}; LIBS=${LIBS:-$HOME/libs}
CP="build/ryxo.jar:$(ls "$HOME"/jfx/javafx-*-17.0.13-linux.jar | tr '\n' ':')$(ls "$LIBS"/*.jar | tr '\n' ':')"
DELAY=${DELAY:-2.5}
mkdir -p "$OUT"
if [ -n "$IDS_FILE" ]; then
  IDS=$(grep -v '^$' "$IDS_FILE")
else
  IDS=$(ls assets/skins/*.jpg | sed 's|.*/||; s|\.jpg$||')
fi
DISPLAY_NUM=$((80 + RANDOM % 8))
Xvfb ":$DISPLAY_NUM" -screen 0 1400x900x24 >/dev/null 2>&1 &
XPID=$!
sleep 2
trap 'kill "$XPID" 2>/dev/null' EXIT
done_n=0
for id in $IDS; do
  [ "$done_n" -ge "$COUNT" ] && break
  [ -f "$OUT/$id.jpg" ] && continue
  png="/tmp/libskin-$id.png"
  rm -rf "/tmp/dsxLibSkin$id"
  DISPLAY=":$DISPLAY_NUM" timeout 40 "$JH/bin/java" -Dprism.order=sw -Ddsx.captureNoEdition=true \
    -Ddsx.home="/tmp/dsxLibSkin$id" -cp "$CP" \
    com.dsx.ui.Main --nav=desktop --skin="$id" --size=1280x800 --snapshot="$png" \
    --snapshot-delay="$DELAY" --exit-after-snapshot >/dev/null 2>&1
  if [ -f "$png" ]; then
    python3 - "$png" "$OUT/$id.jpg" <<'PY'
import sys
from PIL import Image
Image.open(sys.argv[1]).convert("RGB").save(sys.argv[2], "JPEG", quality=84, optimize=True, progressive=True)
PY
    echo "$id $(stat -c%s "$OUT/$id.jpg")"
    rm -f "$png"
  else
    echo "$id FAILED"
  fi
  done_n=$((done_n + 1))
done
echo "captured this run: $done_n, total in $OUT: $(ls "$OUT" | wc -l)"
