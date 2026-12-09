#!/usr/bin/env bash
# Runs the profile apply checks under a virtual display: switching a profile must really change the
# theme, the widgets and the saved settings. Needs build.sh to have run first.
set -e
cd "$(dirname "$0")"
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
CP="build/ryxo.jar:$(ls "$JFX"/javafx-*-17.0.13-linux.jar | tr '\n' ':')$(ls "$LIBS"/*.jar | tr '\n' ':')"
pkill -x Xvfb 2>/dev/null || true
sleep 0.5; rm -f /tmp/.X98-lock
Xvfb :98 -screen 0 1600x1000x24 >/tmp/xvfb-profiletest.log 2>&1 &
XPID=$!
sleep 2
set +e
DISPLAY=:98 "$JH/bin/java" -Dprism.order=sw -Dfile.encoding=UTF-8 -cp "$CP" com.dsx.selftest.ProfileApplyTest "$@"
RC=$?
DISPLAY=:98 "$JH/bin/java" -Dprism.order=sw -Dfile.encoding=UTF-8 -Ddsx.bundleAssets="$PWD/assets" -cp "$CP" com.dsx.tools.CursorPackTest
RC2=$?
RC=$((RC + RC2))
set -e
kill $XPID 2>/dev/null || true
exit $RC
