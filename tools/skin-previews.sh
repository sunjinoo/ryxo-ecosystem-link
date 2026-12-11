#!/bin/bash

# The capture switches this script passes are developer switches, read only in a test build: a shipped build ignores
# them on purpose. Build one here rather than writing an empty capture.
if [ ! -f build/test-build.flag ]; then
  echo "building a test build first: the capture switches are only read there" >&2
  DSX_TEST_BUILD=1 ./build.sh >/dev/null 2>&1 || { echo "the test build failed" >&2; exit 1; }
fi
# Genuine per-skin captures: one 1280x800 JPEG per application skin, rendered by the real application with that skin
# applied, from a fresh data folder so one skin cannot inherit another's state.
# -Ddsx.captureNoEdition leaves the edition name out of the rail: one capture is shown in every edition, so a picture
# that named the edition it was taken in would tell a buyer on another edition that they are looking at the wrong build.
# Usage: tools/skin-previews.sh [OUTDIR] [FIRST] [LAST] [IDS-FILE]
# With an ids file (one skin id per line, from tools/skin-capture-ids.py) it captures exactly those skins, in that order,
# and skips one that already has a capture, so a set that was interrupted resumes instead of starting again.
set -u
OUT=${1:-/downloads/skin-previews}
FIRST=${2:-1}
LAST=${3:-20}
JH=${JH:-$HOME/jdk/jdk-17.0.21.1+2}
CP="build/ryxo.jar:$(ls "$HOME"/jfx/javafx-*-17.0.13-linux.jar | tr '\n' ':')$(ls "$HOME"/libs/*.jar | tr '\n' ':')"
mkdir -p "$OUT"
if [ "${4:-}" != "" ]; then
  IDS=$(grep -v '^$' "$4")
else
IDS="ryxo-nexus msi-overdrive obsidian-glass arctic-minimal cyberpunk-circuit aurora-flow graphite-pro royal-violet emerald-intelligence solar-flare midnight-terminal neo-blueprint soft-horizon quantum-interface titanium-edge retro-digital crimson-dominion oceanic-depth monochrome-studio holographic-infinity"
fi
DISPLAY_NUM=$((96 + RANDOM % 4))
Xvfb ":$DISPLAY_NUM" -screen 0 1400x900x24 >/dev/null 2>&1 &
XPID=$!
sleep 2
i=0
for id in $IDS; do
  i=$((i + 1))
  [ "$i" -lt "$FIRST" ] && continue
  [ "$i" -gt "$LAST" ] && break
  if [ "${4:-}" != "" ] && [ -f "$OUT/$id.jpg" ]; then continue; fi
  png="/tmp/skin-$id.png"
  rm -rf "/tmp/dsxSkin$id"
  DISPLAY=":$DISPLAY_NUM" timeout 45 "$JH/bin/java" -Dprism.order=sw -Ddsx.captureNoEdition=true -Ddsx.home="/tmp/dsxSkin$id" -cp "$CP" \
    com.dsx.ui.Main --nav=${NAV:-desktop} --skin="$id" --size=1280x800 --snapshot="$png" \
    --snapshot-delay=4 --exit-after-snapshot >/dev/null 2>&1
  if [ -f "$png" ]; then
    python3 - "$png" "$OUT/$id.jpg" <<'PY'
import sys
from PIL import Image
im = Image.open(sys.argv[1]).convert("RGB")
im.save(sys.argv[2], "JPEG", quality=84, optimize=True, progressive=True)
PY
    echo "$id $(stat -c%s "$OUT/$id.jpg")"
  else
    echo "$id FAILED"
  fi
  rm -f "$png"
done
kill $XPID 2>/dev/null
