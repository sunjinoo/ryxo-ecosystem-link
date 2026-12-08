#!/usr/bin/env bash
# The live media proof: a real MPRIS player on a private session bus, and the app's own MediaSession reading and
# controlling it. Build first: ./build.sh
set -e
cd "$(dirname "$0")/.."
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
LIBS="${LIBS:-$HOME/libs}"
CP="build/ryxo.jar:$(ls "$LIBS"/*.jar | tr '\n' ':')"
LOG=/tmp/fake-mpris.log
: > "$LOG"
dbus-run-session -- bash -c '
  python3 tools/fake-mpris.py &
  PLAYER=$!
  sleep 1.5
  FAKE_MPRIS_LOG='"$LOG"' DSX_MEDIA_LIVE=1 "'"$JH"'/bin/java" -cp "'"$CP"'" com.dsx.desktop.MediaTest
  RC=$?
  kill $PLAYER 2>/dev/null || true
  exit $RC
'
echo "--- what the player received:"
cat "$LOG"
