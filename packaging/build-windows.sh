#!/usr/bin/env bash
# Builds the Windows package: a Windows runtime image, the application, the Windows JavaFX modules,
# a launcher and the notices, zipped so it runs from wherever it is unpacked.
#
# The runtime image is linked here, on Linux, from the Windows JDK's jmods. jlink does not run any
# target code: it assembles an image out of the jmods you point it at, so the resulting runtime holds
# the real Windows binaries (java.exe, javaw.exe, the DLLs). That is why this build is possible from
# this machine at all.
#
# What this build cannot do here, and does not pretend to:
#   - jpackage for Windows (an .exe or .msi) needs WiX and the Windows toolchain; it cannot run on Linux.
#   - Nothing produced here has been started. There is no Windows machine in this environment, so every
#     file below is compiled, assembled and inspected, not executed.
#
# WIN_JDK must point at an unpacked Windows x64 JDK 17 of the same version as the build JDK, because
# jlink links a runtime from its jmods/ directory.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
WIN_JDK="${WIN_JDK:-}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
VERSION=$(cat app/version.txt 2>/dev/null | tr -d '\n')
PKG_VERSION=2.0.0-infinity.1
COMMIT=$(git rev-parse --short HEAD 2>/dev/null || echo unknown)
DIST="$ROOT/dist"

if [ -z "$WIN_JDK" ] || [ ! -d "$WIN_JDK/jmods" ]; then
  echo "Windows jmods not found."
  echo "Set WIN_JDK to an unpacked Windows x64 JDK 17 (it must contain jmods/), then run again."
  echo "Nothing was built. That is a missing toolchain on this machine, not a failure of the code."
  exit 2
fi

./build.sh
mkdir -p "$DIST"

LITE_MODS="java.base,java.desktop,java.logging,java.net.http,java.management,java.sql,java.naming,java.xml,java.prefs,java.scripting,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.management,jdk.localedata"
FULL_MODS="$LITE_MODS,jdk.jshell,jdk.compiler,jdk.javadoc"

build_profile() {
  local profile="$1" mods="$2"
  local work="$ROOT/build/pack-win-$profile"
  rm -rf "$work"
  mkdir -p "$work/lib" "$work/bin"

  "$JH/bin/jlink" --module-path "$WIN_JDK/jmods" --add-modules "$mods" \
      --strip-debug --no-header-files --no-man-pages --compress=2 --output "$work/runtime"

  cp build/ryxo.jar "$work/lib/"
  cp "$LIBS"/*.jar "$work/lib/"
  cp "$JFX"/javafx-base-17.0.13-win.jar "$JFX"/javafx-graphics-17.0.13-win.jar \
     "$JFX"/javafx-controls-17.0.13-win.jar "$work/lib/"
  if [ "$profile" = "full" ]; then
    cp "$JFX"/javafx-media-17.0.13-win.jar "$JFX"/javafx-web-17.0.13-win.jar "$work/lib/"
  fi
  cp THIRD-PARTY-NOTICES.txt "$work/"
  cp "${ICO:-$ROOT/assets/brand/dsx.ico}" "$work/ryxo.ico"
  cp packaging/windows/README.txt "$work/README.txt"
python3 tools/readme-edition.py "$work/README.txt" infinity "$PKG_VERSION"
  cp packaging/windows/ryxo.bat "$work/bin/ryxo.bat"
  cp packaging/windows/Ryxo.cmd "$work/Ryxo.cmd"
cp packaging/windows/launch-hidden.vbs "$work/bin/launch-hidden.vbs"

  # the launcher, the diagnostics launcher and the README must carry Windows line endings
  for f in "$work/bin/ryxo.bat" "$work/bin/launch-hidden.vbs" "$work/Ryxo.cmd" "$work/README.txt"; do
    python3 - "$f" <<'PY'
import sys
p = sys.argv[1]
b = open(p, 'rb').read().replace(b'\r\n', b'\n').replace(b'\n', b'\r\n')
open(p, 'wb').write(b)
PY
  done

  local out="$DIST/ryxo-$PKG_VERSION-windows-x64-$profile.zip"
  rm -f "$out"
  # the tree sits at the root of the zip: the installer moves the unpacked folder straight into place
  (cd "$work" && zip -qr "$out" .)
  local size sha
  size=$(stat -c %s "$out")
  sha=$(sha256sum "$out" | awk '{print $1}')
  echo "packaged $out ($size bytes, sha256 $sha)"
  grep -v "windows-x64-$profile.zip" "$DIST/SHA256SUMS.txt" 2>/dev/null > "$DIST/SHA256SUMS.tmp" || true
  { cat "$DIST/SHA256SUMS.tmp" 2>/dev/null || true; echo "$sha  $(basename "$out")"; } > "$DIST/SHA256SUMS.txt"
  rm -f "$DIST/SHA256SUMS.tmp"
}

WANT="${1:-both}"
[ "$WANT" = "both" ] || [ "$WANT" = "lite" ] || [ "$WANT" = "full" ] || { echo "usage: build-windows.sh [lite|full|both]"; exit 2; }
[ "$WANT" = "full" ] || build_profile lite "$LITE_MODS"
[ "$WANT" = "lite" ] || build_profile full "$FULL_MODS"
echo "Windows packages built. None of them has been run: there is no Windows machine here."
