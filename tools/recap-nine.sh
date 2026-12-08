#!/usr/bin/env bash
# Captures app pages at 2560x1778 in English from the default Linux profile.
# Usage: tools/recap-nine.sh OUTDIR [--fresh] VIEW...
# --fresh wipes ~/.config/ryxo and warms the app once, so every capture comes from the same first-run state.
set -u
OUT="$1"; shift
FRESH=0
if [ "${1:-}" = "--fresh" ]; then FRESH=1; shift; fi
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
FXCP=$(ls "$JFX"/javafx-*-17.0.13-linux.jar | tr '\n' ':')
CP="build/ryxo.jar:${FXCP}$(ls "$LIBS"/*.jar | tr '\n' ':')"
mkdir -p "$OUT"
pkill -x Xvfb 2>/dev/null; sleep 0.5; rm -f /tmp/.X99-lock
Xvfb :99 -screen 0 2560x1778x24 >/tmp/xvfb.log 2>&1 &
sleep 1
shot() { # view, outfile
  DISPLAY=:99 "$JH/bin/java" -Dprism.order=sw -Dfile.encoding=UTF-8 -cp "$CP" com.dsx.ui.Main \
    --snapshot="$2" --snapshot-delay=6 --exit-after-snapshot --nav="$1" --size=2560x1778 --lang=en \
    > "/tmp/dsx-$1.log" 2>&1
  echo "$1 -> $2 $(stat -c%s "$2" 2>/dev/null || echo MISSING)"
}
if [ "$FRESH" = "1" ]; then
  rm -rf "$HOME/.config/ryxo"
  shot dashboard /tmp/warm.png   # first run writes its own profile; this frame is discarded
fi
for v in "$@"; do shot "$v" "$OUT/$v.png"; done
pkill -x Xvfb 2>/dev/null
