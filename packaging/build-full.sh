#!/usr/bin/env bash
# Assembles the Full edition tree: the app, both runtimes, both full JDKs, the wallpaper pack, the offline docs
# and the plugin SDK. Every byte here is a real file: no padding, no zero-filled placeholders, no duplicate archives.
# Prints the installed size and a per-component breakdown, which is also written to build/full-composition.txt.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
WIN_JDK="${WIN_JDK:-$(ls -d "$ROOT"/build/toolchain/winjdk/jdk-* 2>/dev/null | head -1 || true)}"
WIN_RT="${WIN_RT:-$ROOT/build/toolchain/winrt}"
VERSION=$(cat app/version.txt | tr -d '\n')
TREE="$ROOT/build/full/ryxo"
rm -rf "$ROOT/build/full"
mkdir -p "$TREE"/{lib,jdk-linux,jdk-win,wallpapers,docs,bin}

./build.sh
# No jar reaches an artifact without the exclusion check: whatever the rule is today, this asks it about the real
# file, and a jar that breaks it never gets copied anywhere.
python3 tools/jar-exclusions.py --check build/ryxo.jar > /tmp/jar-gate-full.log 2>&1 \
  || { echo "refusing to build: the jar carries a class the exclusion rule forbids, see /tmp/jar-gate-full.log" >&2; cat /tmp/jar-gate-full.log >&2; exit 1; }
tail -1 /tmp/jar-gate-full.log | sed 's/^/   /'
./assets/gen-wallpapers.sh >/dev/null

# --- the application and its libraries
cp build/ryxo.jar "$TREE/lib/"
cp "$LIBS"/*.jar "$TREE/lib/"
cp "$JFX"/javafx-base-17.0.13-linux.jar "$JFX"/javafx-graphics-17.0.13-linux.jar \
   "$JFX"/javafx-controls-17.0.13-linux.jar "$JFX"/javafx-media-17.0.13-linux.jar \
   "$JFX"/javafx-web-17.0.13-linux.jar "$TREE/lib/" 2>/dev/null || true
mkdir -p "$TREE/lib/windows"
cp "$JFX"/javafx-base-17.0.13-win.jar "$JFX"/javafx-graphics-17.0.13-win.jar \
   "$JFX"/javafx-controls-17.0.13-win.jar "$JFX"/javafx-media-17.0.13-win.jar \
   "$JFX"/javafx-web-17.0.13-win.jar "$TREE/lib/windows/" 2>/dev/null || true

# --- jlink runtimes, one per platform
MODS="java.base,java.desktop,java.logging,java.net.http,java.management,java.sql,java.naming,java.xml,java.prefs,java.scripting,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.management,jdk.localedata,jdk.jshell,jdk.compiler"
"$JH/bin/jlink" --add-modules "$MODS" --strip-debug --no-header-files --no-man-pages --compress=2 --output "$TREE/runtime-linux"
if [ -n "$WIN_JDK" ] && [ -d "$WIN_JDK/jmods" ]; then
  "$JH/bin/jlink" --module-path "$WIN_JDK/jmods" --add-modules "$MODS" --strip-debug --no-header-files \
      --no-man-pages --compress=2 --output "$TREE/runtime-win"
fi

# --- full JDKs, so a plugin can be compiled without installing Java
cp -r "$JH"/. "$TREE/jdk-linux/"
if [ -n "$WIN_JDK" ] && [ -d "$WIN_JDK" ]; then cp -r "$WIN_JDK"/. "$TREE/jdk-win/"; fi

# --- assets, docs, SDK
cp -r assets/wallpapers/. "$TREE/wallpapers/"
cp -r docs/offline/. "$TREE/docs/"

cat > "$TREE/bin/ryxo" <<'LAUNCH'
#!/usr/bin/env bash
HERE=$(cd -- "$(dirname -- "$0")/.." && pwd)
exec "$HERE/runtime-linux/bin/java" -cp "$HERE/lib/*" com.dsx.ui.Main "$@"
LAUNCH
chmod +x "$TREE/bin/ryxo"
printf '@echo off\r\nsetlocal\r\nset HERE=%%~dp0..\r\n"%%HERE%%\\runtime-win\\bin\\java.exe" -cp "%%HERE%%\\lib\\*;%%HERE%%\\lib\\windows\\*" com.dsx.ui.Main %%*\r\n' \
  > "$TREE/bin/ryxo.bat"

cat > "$TREE/README.txt" <<EOF
Ryxo $VERSION - Full edition

bin/ryxo          start on Linux (uses runtime-linux)
bin/ryxo.bat      start on Windows (uses runtime-win)
jdk-linux/ jdk-win/           full JDK 17 per platform, for compiling plugins
runtime-linux/ runtime-win/   jlink runtimes used by the launchers
lib/                          application jar, JavaFX and OSHI/JNA libraries
wallpapers/                   14 skins x 3 resolutions, generated from each skin
docs/                         user guide, SDK guide, skin reference, requirements matrix
EOF

{
  echo "Ryxo $VERSION - Full edition composition"
  echo
  printf '%-28s %14s\n' "component" "bytes"
  total=0
  for d in lib runtime-linux runtime-win jdk-linux jdk-win wallpapers docs bin; do
    [ -d "$TREE/$d" ] || continue
    b=$(du -sb "$TREE/$d" | cut -f1)
    total=$((total + b))
    printf '%-28s %14d\n' "$d" "$b"
  done
  printf '%-28s %14d\n' "TOTAL installed" "$total"
  echo
  echo "wallpaper files: $(find "$TREE/wallpapers" -name '*.png' | wc -l)"
  echo "docs files:      $(find "$TREE/docs" -type f | wc -l)"
} | tee build/full-composition.txt
