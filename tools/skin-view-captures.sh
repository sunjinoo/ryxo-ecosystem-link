#!/bin/bash

# The capture switches this script passes are developer switches, read only in a test build: a shipped build ignores
# them on purpose. Build one here rather than writing an empty capture.
if [ ! -f build/test-build.flag ]; then
  echo "building a test build first: the capture switches are only read there" >&2
  DSX_TEST_BUILD=1 ./build.sh >/dev/null 2>&1 || { echo "the test build failed" >&2; exit 1; }
fi
# Captures the twenty built-in skins the Application Skin Library page lists, seven views each, as the jar resources
# that page already reads: app/resources/previews/<id>-<view>.jpg and a line "<id> <view>" in manifest.txt.
# Usage: tools/skin-view-captures.sh [FIRST] [LAST]   (skins, 1-based, in the page's order)
set -u
FIRST=${1:-1}; LAST=${2:-20}
JH=${JH:-$HOME/jdk/jdk-17.0.21.1+2}
CP="build/ryxo.jar:$(ls "$HOME"/jfx/javafx-*-17.0.13-linux.jar | tr '\n' ':')$(ls "$HOME"/libs/*.jar | tr '\n' ':')"
OUT=app/resources/previews
mkdir -p "$OUT"
MAN="$OUT/manifest.txt"
[ -f "$MAN" ] || : > "$MAN"
IDS="ryxo-nexus msi-overdrive obsidian-glass arctic-minimal cyberpunk-circuit aurora-flow graphite-pro royal-violet emerald-intelligence solar-flare midnight-terminal neo-blueprint soft-horizon quantum-interface titanium-edge retro-digital crimson-dominion oceanic-depth monochrome-studio holographic-infinity"
VIEWS="dashboard themes skins files settings studio desktop"
DISPLAY_NUM=$((70 + RANDOM % 6))
Xvfb ":$DISPLAY_NUM" -screen 0 1400x900x24 >/dev/null 2>&1 &
XPID=$!
sleep 2
i=0
for id in $IDS; do
  i=$((i + 1))
  [ "$i" -lt "$FIRST" ] && continue
  [ "$i" -gt "$LAST" ] && break
  for v in $VIEWS; do
    png="/tmp/skinview-$id-$v.png"
    rm -rf "/tmp/dsxSkinView$id"
    DISPLAY=":$DISPLAY_NUM" timeout 45 "$JH/bin/java" -Dprism.order=sw -Ddsx.captureNoEdition=true -Ddsx.home="/tmp/dsxSkinView$id" -cp "$CP" \
      com.dsx.ui.Main --nav="$v" --skin="$id" --size=1280x800 --snapshot="$png" \
      --snapshot-delay=3 --exit-after-snapshot >/dev/null 2>&1
    if [ -f "$png" ]; then
      python3 - "$png" "$OUT/$id-$v.jpg" <<'PY'
import sys
from PIL import Image
Image.open(sys.argv[1]).convert("RGB").save(sys.argv[2], "JPEG", quality=82, optimize=True, progressive=True)
PY
      grep -q "^$id $v$" "$MAN" || echo "$id $v" >> "$MAN"
      echo "$id $v $(stat -c%s "$OUT/$id-$v.jpg")"
    else
      echo "$id $v FAILED"
    fi
    rm -f "$png"
  done
done
kill $XPID 2>/dev/null
