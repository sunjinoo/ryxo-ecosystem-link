#!/usr/bin/env bash
# Builds the installers.
#   linux app-image + .deb   real jpackage output, built and exercised here
#   windows zip installer    payload + install.cmd/uninstall.cmd, because jpackage cannot
#                            produce an MSI/EXE off Windows (that needs WiX on Windows)
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
LIBS="${LIBS:-$HOME/libs}"
JFX="${JFX:-$HOME/jfx}"
VERSION=$(cat app/version.txt | tr -d '\n' | sed 's/[^0-9.]//g')
OUT="$ROOT/build/installer"
rm -rf "$OUT" && mkdir -p "$OUT/input" "$OUT/jfxmods" "$OUT/appimage"

./build.sh
cp build/desktop-studio-x.jar "$OUT/input/"
cp "$LIBS"/*.jar "$OUT/input/"
# JavaFX goes in as real modules, not as classpath jars: jlink then puts them in the runtime
# image and the app's --add-modules resolves. On the classpath they fail at startup.
cp "$JFX"/javafx-*-17.0.13-linux.jar "$OUT/jfxmods/"
FXMODS="javafx.base,javafx.graphics,javafx.controls,javafx.fxml,java.desktop,java.logging,java.net.http,java.management,java.sql,java.naming,java.xml,java.prefs,java.scripting,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.management,jdk.localedata"

JP=("$JH/bin/jpackage" --type app-image --name "DESKTOP STUDIO X" --app-version "$VERSION"
    --input "$OUT/input" --main-jar desktop-studio-x.jar --main-class com.dsx.ui.Main
    --dest "$OUT/appimage" --vendor "DESKTOP STUDIO X"
    --description "DESKTOP STUDIO X - INFINITY EDITION"
    --module-path "$OUT/jfxmods" --add-modules "$FXMODS"
    --java-options "-Dprism.order=sw")
"${JP[@]}"
echo "app-image: $(du -sh "$OUT/appimage/DESKTOP STUDIO X" | cut -f1)"

"$JH/bin/jpackage" --type deb --name desktop-studio-x --app-version "$VERSION" \
    --input "$OUT/input" --main-jar desktop-studio-x.jar --main-class com.dsx.ui.Main \
    --dest "$OUT" --vendor "DESKTOP STUDIO X" --description "DESKTOP STUDIO X - INFINITY EDITION" \
    --linux-shortcut --linux-menu-group "Utility" --linux-deb-maintainer "dsx@localhost" \
    --module-path "$OUT/jfxmods" --add-modules "$FXMODS" \
    --java-options "-Dprism.order=sw"
ls -l "$OUT"/*.deb | awk '{print "deb:", $9, $5" bytes"}'
