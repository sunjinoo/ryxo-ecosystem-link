#!/usr/bin/env bash
# Runs the app on a virtual display and screenshots it. Usage: tools/shot.sh out.png [seconds]
set -u
OUT="${1:-/tmp/shot.png}"; WAIT="${2:-8}"; shift 2 2>/dev/null || true; EXTRA=("$@")
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
FXCP=$(ls "$JFX"/javafx-*-17.0.13-linux.jar | tr '\n' ':')
CP="build/desktop-studio-x.jar:${FXCP}$(ls "$LIBS"/*.jar | tr '\n' ':')"
pkill -f 'Xvfb :99' 2>/dev/null; sleep 0.5
Xvfb :99 -screen 0 1440x900x24 >/tmp/xvfb.log 2>&1 &
sleep 1.5
DISPLAY=:99 "$JH/bin/java" -Dprism.order=sw -Dfile.encoding=UTF-8 "${EXTRA[@]}" -cp "$CP" com.dsx.ui.Main > /tmp/dsx-run.log 2>&1 &
APP=$!
sleep "$WAIT"
DISPLAY=:99 scrot "$OUT" 2>/dev/null
kill $APP 2>/dev/null
wait $APP 2>/dev/null
pkill -f 'Xvfb :99' 2>/dev/null
echo "--- app log tail ---"; tail -25 /tmp/dsx-run.log
