#!/usr/bin/env bash
# Builds the Windows image: jlink runtime from Windows jmods + the Windows JavaFX jars + a .bat launcher.
# NOT RUN IN THIS PROJECT'S BUILD ENVIRONMENT. There is no Windows machine here, so this path is written and
# unverified. It refuses to pretend: if the Windows jmods are not present it stops and says so.
set -euo pipefail
cd "$(dirname "$0")/.."
WIN_JDK="${WIN_JDK:-}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
VERSION=$(cat app/version.txt | tr -d '\n')
COMMIT=$(git rev-parse --short HEAD 2>/dev/null || echo unknown)

if [ -z "$WIN_JDK" ] || [ ! -d "$WIN_JDK/jmods" ]; then
  echo "Windows jmods not found."
  echo "Set WIN_JDK to a Windows x64 JDK 17 installation (it must contain jmods/), then run again."
  echo "Nothing was built. This is not a failure of the code path; it is a missing toolchain on this machine."
  exit 2
fi

./build.sh
MODS="java.base,java.desktop,java.logging,java.net.http,java.management,java.sql,java.naming,java.xml,java.prefs,java.scripting,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.management,jdk.localedata"
for profile in lite full; do
  work="build/pack-win-$profile"
  rm -rf "$work"; mkdir -p "$work/desktop-studio-x/lib" "$work/desktop-studio-x/bin"
  "$WIN_JDK/bin/jlink" --add-modules "$MODS" --strip-debug --no-header-files --no-man-pages \
      --compress=2 --output "$work/desktop-studio-x/runtime"
  cp build/desktop-studio-x.jar "$work/desktop-studio-x/lib/"
  cp "$LIBS"/*.jar "$work/desktop-studio-x/lib/"
  cp "$JFX"/javafx-base-17.0.13-win.jar "$JFX"/javafx-graphics-17.0.13-win.jar \
     "$JFX"/javafx-controls-17.0.13-win.jar "$work/desktop-studio-x/lib/"
  if [ "$profile" = "full" ]; then
    cp "$JFX"/javafx-media-17.0.13-win.jar "$JFX"/javafx-web-17.0.13-win.jar "$work/desktop-studio-x/lib/" 2>/dev/null || true
  fi
  printf '@echo off\r\nsetlocal\r\nset HERE=%%~dp0..\r\n"%%HERE%%\\runtime\\bin\\java.exe" -cp "%%HERE%%\\lib\\*" com.dsx.ui.Main %%*\r\n' \
      > "$work/desktop-studio-x/bin/desktop-studio-x.bat"
  mkdir -p dist
  out="dist/desktop-studio-x-$VERSION-win-x64-$profile.zip"
  rm -f "$out"
  (cd "$work" && zip -qr "../../$out" desktop-studio-x)
  sha256sum "$out" | awk '{print $1"  "$2}' >> dist/SHA256SUMS.txt
  echo "packaged $out (not executed: no Windows machine in this environment)"
done
