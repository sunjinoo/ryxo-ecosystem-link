#!/usr/bin/env bash
set -u
cd "$(dirname "$0")/.."
JH="$HOME/jdk/jdk-17.0.21.1+2"; JFX="$HOME/jfx"; LIBS="$HOME/libs"
OUT=build/installer
rm -rf "$OUT"; mkdir -p "$OUT/input" "$OUT/jfxmods" "$OUT/appimage"
cp build/desktop-studio-x.jar "$OUT/input/"
cp "$LIBS"/*.jar "$OUT/input/"
cp "$JFX"/javafx-*-17.0.13-linux.jar "$OUT/jfxmods/"
"$JH/bin/jpackage" --type app-image --name DSX --app-version 2.0.0 \
  --input "$OUT/input" --main-jar desktop-studio-x.jar --main-class com.dsx.ui.Main \
  --dest "$OUT/appimage" --vendor "DESKTOP STUDIO X" \
  --module-path "$OUT/jfxmods" \
  --add-modules javafx.base,javafx.graphics,javafx.controls,javafx.media,javafx.web \
  --java-options "-Dprism.order=sw" 2>&1 | grep -v '^[[:space:]]*at ' | head -12
echo "--- image:"; du -sh "$OUT/appimage/DSX" 2>/dev/null
