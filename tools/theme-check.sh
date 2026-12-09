#!/usr/bin/env bash
# Gates a desktop theme on the two things a theme cannot be finished without: its clock, date and widget text have to
# be readable on its own background, and its widgets have to sit inside the pane and out of the strip the artwork
# reserves for itself. Both are measured from a real render, so a theme that regresses fails here rather than on the
# publisher's eye.
#
# Usage: tools/theme-check.sh 287 286 288 [--size 1000x1200] [--min 5.5]
set -uo pipefail
cd "$(dirname "$0")/.."
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
# The application enforces a minimum window width, so a snapshot taken narrower than that is a cropped image of a
# wider scene: the right-hand cards were outside the captured pixels and measured 1.00:1 against nothing. The render
# size has to be at or above the window the app actually makes.
SIZE="1280x1000"
# The gate requires headroom, not the bare threshold: 4.5:1 is the WCAG AA floor for small text, and a theme that
# measures exactly 4.5 here would fail on a machine whose antialiasing or DPI differs slightly. 5.5:1 keeps a pass
# here a pass there without demanding a slab behind every clock.
MIN="5.5"
THEMES=()
while [ $# -gt 0 ]; do
  case "$1" in
    --size) SIZE="$2"; shift 2 ;;
    --min) MIN="$2"; shift 2 ;;
    *) THEMES+=("$1"); shift ;;
  esac
done
[ ${#THEMES[@]} -eq 0 ] && { echo "usage: theme-check.sh <theme number>..." >&2; exit 2; }
FXCP=$(ls "$JFX"/javafx-*-17.0.13-linux.jar | tr '\n' ':')
CP="build/ryxo.jar:${FXCP}$(ls "$LIBS"/*.jar | tr '\n' ':')"
OUT=$(mktemp -d)
failed=0
for n in "${THEMES[@]}"; do
  pkill -x Xvfb 2>/dev/null; sleep 0.3; rm -f /tmp/.X99-lock
  Xvfb :99 -screen 0 1440x1200x24 >"$OUT/xvfb.log" 2>&1 &
  sleep 1
  rm -f "$OUT/rects-$n.json"
  # A fresh state directory per theme: with the default one the measurement depended on state left behind by
  # earlier runs, and theme 290 measured 2.74:1 in the gate while a fresh render of the same size measured
  # 13.91:1. A gate whose verdict depends on leftovers is not a gate.
  DISPLAY=:99 "$JH/bin/java" -Dprism.order=sw -Ddsx.home="$OUT/home-$n" -Ddsx.debug.bounds=1 -Ddsx.debug.wall=1 -Ddsx.debug.rects="$OUT/rects-$n.json" \
    -cp "$CP" com.dsx.ui.Main --snapshot="$OUT/render-$n.png" --snapshot-delay=7 --exit-after-snapshot \
    --nav=desktop --desk-theme="$n" --size="$SIZE" >"$OUT/run-$n.log" 2>&1
  pkill -x Xvfb 2>/dev/null
  if [ ! -f "$OUT/rects-$n.json" ]; then
    echo "FAIL theme $n: no render was produced"; failed=1; continue
  fi
  echo "== theme $n"
  viewport=$(grep -m1 '^VIEWPORT ' "$OUT/run-$n.log" | cut -d' ' -f2- | tr ' ' ',')
  strip=$(python3 -c "import json,sys;d=json.load(open('tools/theme-artwork.json'))['reserved'];v=d.get('$n');print('%s,%s'%tuple(v) if v else '')")
  extra=()
  [ -n "$viewport" ] && extra+=(--viewport "$viewport")
  [ -n "$strip" ] && extra+=(--reserved "$strip")
  report=$(python3 -W ignore tools/theme-legibility.py "$OUT/render-$n.png" "$OUT/rects-$n.json" --min "$MIN" "${extra[@]}")
  status=$?
  # A failing theme says which element failed, at what ratio, and against which surface, in one line - three times
  # tonight the failing element had to be hunted by hand because only the worst number was printed.
  echo "$report" | grep -E "^(FAIL|worst)" | head -6
  [ "$status" -ne 0 ] && failed=1
done
echo
if [ "$failed" -eq 0 ]; then echo "ALL THEMES PASS"; else echo "AT LEAST ONE THEME FAILS"; fi
exit "$failed"
