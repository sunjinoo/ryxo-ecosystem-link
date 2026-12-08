#!/usr/bin/env bash
# Runs the logic and state checks that need no window. Build first: ./build.sh
set -e
cd "$(dirname "$0")"
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
LIBS="${LIBS:-$HOME/libs}"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr '\n' ':')" com.dsx.selftest.SelfTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr ':' ':')" com.dsx.tools.SkinFormTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.EditionTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.StartXTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.NetTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.SensorHubTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.InstalledGamesTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.FrameStatsTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.MangoHudTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.ResourceLimitsTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.WidgetStudioTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.MonitorUniverseTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.ExplorerTest "$@"
