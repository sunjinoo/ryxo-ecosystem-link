#!/usr/bin/env bash
# Builds the sample plugin and installs it into the app's plugins folder.
set -e
cd "$(dirname "$0")"
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
FXCP=$(ls "$JFX"/javafx-*-17.0.13-linux.jar | tr '\n' ':')
APP="$(pwd)/../build/desktop-studio-x.jar"
OUT=/tmp/sample-hello-panel
rm -rf "$OUT" && mkdir -p "$OUT/classes"
"$JH/bin/javac" --release 17 -cp "$APP:$FXCP" -d "$OUT/classes" samples/hello-panel/src/com/example/hellopanel/HelloPanel.java
"$JH/bin/jar" --create --file "$OUT/hello-panel.jar" -C "$OUT/classes" .
TARGET="${1:-$HOME/.config/desktopstudiox/plugins/hello-panel}"
mkdir -p "$TARGET"
cp samples/hello-panel/plugin.json "$TARGET/"
cp "$OUT/hello-panel.jar" "$TARGET/"
echo "sample plugin installed to $TARGET"
