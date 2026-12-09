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
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$HOME"/jfx/javafx-*-linux.jar 2>/dev/null | tr "\n" ":")$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.LayoutStudioTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.IntegrationLinkTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.BuildRecordTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.MonitorUniverseTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.UninstallInventoryTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.InstallModesTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.LimitsReportTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.DesktopArchitectTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.LaunchHandshakeTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.ExplorerTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.desktop.MediaTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.WidgetMenuTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.ElementThemeTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$HOME"/jfx/javafx-*-linux.jar 2>/dev/null | tr "\n" ":")$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.ClockShapeTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$HOME"/jfx/javafx-*-linux.jar 2>/dev/null | tr "\n" ":")$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.WidgetBoundsTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.ThemeContrastTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.SkinDistinctTest "$@"
"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr "\n" ":")" com.dsx.tools.WeatherLocalisationTest "$@"

# The component manifest the site and the installers share: regenerate it and re-measure every hash.
python3 tools/build-manifest.py >/dev/null
python3 tools/manifest-check.py dist/manifest.json .
