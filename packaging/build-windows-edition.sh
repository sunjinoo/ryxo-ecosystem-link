#!/usr/bin/env bash
# Cuts one edition for Windows and packages it.
#
# The edition is cut exactly as build-edition.sh cuts it for Linux: the same master list, the same
# EXCLUDE patterns, the edition baked into the jar, and the app's own edition test must pass before
# anything is packaged. The Windows runtime is linked here from the Windows JDK's jmods with jlink,
# which assembles an image without running any target code, so the runtime holds the real Windows
# binaries. The archive carries the app, that runtime, the Windows JavaFX modules, the launchers and
# the notices; everything else (themes packs, models, optional components) is resolved by the
# installer rather than bundled.
#
# What this build cannot do here: nothing in the archive has been started on Windows. There is no
# Windows machine in this environment.
#
# Usage: packaging/build-windows-edition.sh <lite|max|infinity>
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
EDITION="${1:?usage: build-windows-edition.sh <lite|max|infinity>}"
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
WIN_JDK="${WIN_JDK:-/downloads/winjdk/jdk-17.0.13+11}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
COMMIT=$(git rev-parse --short HEAD 2>/dev/null || echo unknown)
DIST="$ROOT/dist"
PKG_VERSION="1.0.0-$EDITION.1"
NAME="ryxo-$PKG_VERSION-windows-x64"

if [ ! -d "$WIN_JDK/jmods" ]; then
  echo "Windows jmods not found at $WIN_JDK/jmods. Set WIN_JDK to an unpacked Windows x64 JDK 17." >&2
  exit 2
fi

echo "== cutting $EDITION for windows"
case "$EDITION" in
  lite) EXCLUDES="StudioView*.class ThemeStudioView*.class WidgetStudioView*.class ModForgeView*.class IconStudioView*.class GamingView*.class MonitorsView*.class IntegrationView*.class AssistantView*.class AiLink*.class BuildRecord*.class EcosystemLink*.class ActionListener*.class DesktopView*.class AutomationView*.class ClipboardView*.class StartXView*.class LauncherView*.class ProfilesView*.class PluginsView*.class RecoveryView*.class ComponentsView*.class" ;;
  max) EXCLUDES="StudioView*.class ThemeStudioView*.class WidgetStudioView*.class ModForgeView*.class IconStudioView*.class MonitorsView*.class IntegrationView*.class AssistantView*.class AiLink*.class BuildRecord*.class EcosystemLink*.class ActionListener*.class DesktopView*.class AutomationView*.class ClipboardView*.class StartXView*.class LauncherView*.class ProfilesView*.class PluginsView*.class RecoveryView*.class ComponentsView*.class" ;;
  infinity) EXCLUDES="" ;;
  *) echo "unknown edition $EDITION" >&2; exit 2 ;;
esac
EDITION="$EDITION" EXCLUDE="$EXCLUDES" ./build.sh

baked=$(unzip -p build/ryxo.jar edition.txt 2>/dev/null || true)
if [ "$baked" != "$EDITION" ]; then
  echo "refusing to package: the jar says '$baked' and this is a $EDITION build" >&2
  exit 1
fi
echo "   jar carries edition: $baked"

"$JH/bin/java" -cp "build/ryxo.jar:$(ls "$LIBS"/*.jar | tr '\n' ':')" com.dsx.tools.EditionTest >/tmp/edition-win-$EDITION.log 2>&1 \
  || { echo "refusing to package: the edition test failed, see /tmp/edition-win-$EDITION.log" >&2; exit 1; }
echo "   edition test passed"

MODS="java.base,java.desktop,java.logging,java.net.http,java.management,java.sql,java.naming,java.xml,java.prefs,java.scripting,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.management,jdk.localedata"

work="$ROOT/build/pack-win-$EDITION"
rm -rf "$work"
mkdir -p "$work/lib" "$work/bin"
"$JH/bin/jlink" --module-path "$WIN_JDK/jmods" --add-modules "$MODS" \
    --strip-debug --no-header-files --no-man-pages --compress=2 --output "$work/runtime"

cp build/ryxo.jar "$work/lib/"
cp "$LIBS"/*.jar "$work/lib/"
cp "$JFX"/javafx-base-17.0.13-win.jar "$JFX"/javafx-graphics-17.0.13-win.jar \
   "$JFX"/javafx-controls-17.0.13-win.jar "$work/lib/"
cp THIRD-PARTY-NOTICES.txt "$work/"
cp "${ICO:-/downloads/ryxo-brand/ryxo-brand/favicon/favicon.ico}" "$work/ryxo.ico"
cp packaging/windows/README.txt "$work/README.txt"
cp packaging/windows/ryxo.bat "$work/bin/ryxo.bat"
cp packaging/windows/Ryxo.cmd "$work/Ryxo.cmd"
cp packaging/windows/launch-hidden.vbs "$work/bin/launch-hidden.vbs"

for f in "$work/bin/ryxo.bat" "$work/bin/launch-hidden.vbs" "$work/Ryxo.cmd" "$work/README.txt"; do
  python3 - "$f" <<'PY'
import sys
p = sys.argv[1]
b = open(p, 'rb').read().replace(b'\r\n', b'\n').replace(b'\n', b'\r\n')
open(p, 'wb').write(b)
PY
done

out="$DIST/$NAME.zip"
rm -f "$out"
(cd "$work" && zip -qr "$out" .)
size=$(stat -c %s "$out")
sha=$(sha256sum "$out" | awk '{print $1}')
echo "$NAME.zip  $size bytes  sha256 $sha  commit $COMMIT  $(date -u +%Y-%m-%dT%H:%M:%SZ)" | tee "$DIST/$NAME.txt"
grep -v "$NAME.zip" "$DIST/SHA256SUMS.txt" 2>/dev/null > "$DIST/SHA256SUMS.tmp" || true
{ cat "$DIST/SHA256SUMS.tmp" 2>/dev/null || true; echo "$sha  $NAME.zip"; } > "$DIST/SHA256SUMS.txt"
rm -f "$DIST/SHA256SUMS.tmp"
echo "Windows package built. It has not been run: there is no Windows machine here."
