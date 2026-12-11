#!/usr/bin/env bash

# The capture switches this script passes are developer switches, read only in a test build: a shipped build ignores
# them on purpose. Build one here rather than writing an empty capture.
if [ ! -f build/test-build.flag ]; then
  echo "building a test build first: the capture switches are only read there" >&2
  DSX_TEST_BUILD=1 ./build.sh >/dev/null 2>&1 || { echo "the test build failed" >&2; exit 1; }
fi
# Runs the app on a virtual display and screenshots it. Usage: tools/shot.sh out.png [seconds]
set -u
OUT="${1:-/tmp/shot.png}"; WAIT="${2:-8}"; shift 2 2>/dev/null || true; EXTRA=("$@")
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
FXCP=$(ls "$JFX"/javafx-*-17.0.13-linux.jar | tr '\n' ':')
CP="build/ryxo.jar:${FXCP}$(ls "$LIBS"/*.jar | tr '\n' ':')"
pkill -x Xvfb 2>/dev/null; sleep 0.5; rm -f /tmp/.X99-lock
Xvfb :99 -screen 0 1440x900x24 >/tmp/xvfb.log 2>&1 &
XV=$!
python3 - <<'PY2'
import json,os
f=os.path.expanduser('~/.config/ryxo/settings.json')
if os.path.exists(f):
    d=json.load(open(f))
    d.setdefault('app',{})['cleanExit']=True
    d.setdefault('ui',{})['safeMode']=False
    d['ui']['reduceEffects']=False
    json.dump(d,open(f,'w'),indent=2)
PY2
sleep 1
DISPLAY=:99 "$JH/bin/java" -Dprism.order=sw -Dfile.encoding=UTF-8 -cp "$CP" com.dsx.ui.Main --snapshot="$OUT" --snapshot-delay=5 --exit-after-snapshot "${EXTRA[@]}" > /tmp/dsx-run.log 2>&1 &
APP=$!
sleep 12
DISPLAY=:99 true
kill $APP 2>/dev/null
wait $APP 2>/dev/null
pkill -x Xvfb 2>/dev/null
echo "--- app log tail ---"; tail -25 /tmp/dsx-run.log
