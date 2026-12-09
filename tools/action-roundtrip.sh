#!/bin/bash
set -u
export PATH=/usr/local/bin:/usr/bin:/bin
AIHOME=/tmp/ai-action; rm -rf $AIHOME; mkdir -p $AIHOME
printf '{"integration":{"allowDesktop":true}}' > $AIHOME/settings.json
export FAKE_MPRIS_LOG=/tmp/fake-mpris.log; rm -f $FAKE_MPRIS_LOG
python3 /downloads/desktop-studio-x/tools/fake-mpris.py > $AIHOME/mpris.log 2>&1 & MP=$!
sleep 1
Xvfb :88 -screen 0 1400x900x24 >/dev/null 2>&1 & XP=$!
sleep 2
if [ -n "${BRIDGE_DIR:-}" ]; then
  # The AI's headless bridge package: the same server, no window.
  cd "$BRIDGE_DIR" || exit 1
  ./start-bridge.sh --data "$AIHOME" --seconds 120 > $AIHOME/app.log 2>&1 & AP=$!
else
  cd /downloads/ai-run3/ryxo-ai-infinity || exit 1
  RYXO_AI_HOME=$AIHOME DISPLAY=:88 ./ryxo-ai > $AIHOME/app.log 2>&1 & AP=$!
fi
ok=0
for i in $(seq 1 60); do ss -ltn 2>/dev/null | grep -q 47211 && { ok=1; break; }; sleep 0.5; done
echo "ai listening=$ok"
if [ "$ok" = 1 ]; then
  cd /downloads/desktop-studio-x
  JH=$HOME/jdk/jdk-17.0.21.1+2
  "$JH/bin/java" -cp "build/ryxo.jar:$(ls "$HOME"/libs/*.jar | tr '\n' ':')" com.dsx.tools.ActionRoundTripTest 47211 infinity "${RECORD:-}"
  echo "--- fake player log"; cat $FAKE_MPRIS_LOG 2>/dev/null | tail -5
  echo "--- ai audit"; tail -4 $AIHOME/audit/integration.log 2>/dev/null
else
  echo "ai never listened:"; tail -8 $AIHOME/app.log
fi
kill $AP $MP $XP 2>/dev/null; sleep 1; kill -9 $AP 2>/dev/null; wait 2>/dev/null
