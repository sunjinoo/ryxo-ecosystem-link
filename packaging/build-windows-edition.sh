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
<<<<<<< /tmp/ours.sh
PKG_VERSION="2.0.0-$EDITION.1"
=======
mkdir -p "$DIST"
SETUP_VER="1.0.0"
# The classpath separator follows the host: a Windows JVM wants semicolons, a POSIX one colons.
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) SEP=';' ;;
  *)                    SEP=':' ;;
 esac
PKG_VERSION="1.0.0-$EDITION.1"
>>>>>>> /tmp/mine.sh
NAME="ryxo-$PKG_VERSION-windows-x64"

if [ ! -d "$WIN_JDK/jmods" ]; then
  echo "Windows jmods not found at $WIN_JDK/jmods. Set WIN_JDK to an unpacked Windows x64 JDK 17." >&2
  exit 2
fi

echo "== cutting $EDITION for windows"
# What this edition is cut without comes from editions.json, through the one generator, never from a hand-written
# list here: a page the matrix grants is carried, and a page it does not grant is not.
EXCLUDES=$(python3 "$ROOT/tools/edition-excludes.py" --edition "$EDITION")
# The linking code is baked into the editions that carry it and into no other, exactly as build-edition.sh does, so a
# fresh Windows install links with nothing provisioned. An edition that should carry it is refused without it.
CODE_FILE="${DSX_ECOSYSTEM_CODE_FILE:-$HOME/.ryxo-release/ecosystem-code.txt}"
case "$EDITION" in
  lite) unset ECOSYSTEM_CODE_FILE || true ;;
  *) if [ ! -f "$CODE_FILE" ]; then
       echo "refusing to cut $EDITION: no linking code at $CODE_FILE" >&2
       exit 1
     fi
     export ECOSYSTEM_CODE_FILE="$CODE_FILE" ;;
esac
FX_PLATFORM=win EDITION="$EDITION" EXCLUDE="$EXCLUDES" ./build.sh

baked=$(unzip -p build/ryxo.jar edition.txt 2>/dev/null || true)
if [ "$baked" != "$EDITION" ]; then
  echo "refusing to package: the jar says '$baked' and this is a $EDITION build" >&2
  exit 1
fi
echo "   jar carries edition: $baked"

LIBCP=$(ls "$LIBS"/*.jar | tr '\n' "$SEP")
"$JH/bin/java" -cp "build/ryxo.jar$SEP$LIBCP" com.dsx.tools.EditionTest >/tmp/edition-win-$EDITION.log 2>&1 \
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
   "$JFX"/javafx-controls-17.0.13-win.jar "$JFX"/javafx-media-17.0.13-win.jar "$work/lib/"
cp THIRD-PARTY-NOTICES.txt "$work/"
cp "${ICO:-$ROOT/assets/brand/dsx.ico}" "$work/ryxo.ico"
cp packaging/windows/README.txt "$work/README.txt"
python3 tools/readme-edition.py "$work/README.txt" $EDITION "$PKG_VERSION"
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


# The assets this edition carries go inside the package, in assets/ beside lib/, which is where
# com.dsx.core.BundleAssets looks first. The ladder is the same one build-edition.sh uses for Linux: the theme
# renders in every edition, the wallpapers one resolution up per edition, the video wallpapers in the editions
# that show the animated desktop. A file that is not there is simply not carried; nothing is invented.
case "$EDITION" in
  lite) RESOLUTIONS="1920x1080" ;;
  max)  RESOLUTIONS="2560x1440" ;;
  *)    RESOLUTIONS="1920x1080 2560x1440 3840x2160" ;;
esac
if [ -d assets/renders ]; then
  mkdir -p "$work/assets/renders"
  cp assets/renders/*.jpg "$work/assets/renders/" 2>/dev/null || true
fi
if [ -d assets/wallpapers ]; then
  for d in assets/wallpapers/*/; do
    theme=$(basename "$d")
    mkdir -p "$work/assets/wallpapers/$theme"
    for r in $RESOLUTIONS; do
      [ -f "$d$theme-$r.png" ] && cp "$d$theme-$r.png" "$work/assets/wallpapers/$theme/"
    done
  done
fi
if [ "$EDITION" != "lite" ] && [ -d assets/video-wallpapers ]; then
  mkdir -p "$work/assets/video-wallpapers"
  cp assets/video-wallpapers/* "$work/assets/video-wallpapers/" 2>/dev/null || true
fi
if [ -d "$work/assets" ]; then
  echo "   assets: $(find "$work/assets" -type f | wc -l) files, $(du -sb "$work/assets" | cut -f1) bytes, resolutions: $RESOLUTIONS"
fi

# The tree must carry everything the app needs to reach a window; a missing piece is a failed cut, not a package.
for need in bin/ryxo.bat bin/launch-hidden.vbs Ryxo.cmd runtime/bin/java.exe runtime/bin/javaw.exe runtime/bin/server/jvm.dll \
    runtime/lib/modules lib/ryxo.jar lib/javafx-base-17.0.13-win.jar lib/javafx-graphics-17.0.13-win.jar \
    lib/javafx-controls-17.0.13-win.jar lib/javafx-media-17.0.13-win.jar lib/oshi-core-6.6.5.jar \
    lib/sqlite-jdbc-3.46.1.3.jar lib/slf4j-api-2.0.13.jar lib/jna-5.15.0.jar lib/jna-platform-5.15.0.jar; do
  [ -f "$work/$need" ] || { echo "refusing to package: $need is missing from the tree" >&2; exit 1; }
done
echo "   tree complete: runtime image, JavaFX incl. media, JNA and platform 5.15.0, oshi, sqlite, slf4j"

out="$DIST/$NAME.zip"
rm -f "$out"
(cd "$work" && zip -qr "$out" .)
size=$(stat -c %s "$out")
sha=$(sha256sum "$out" | awk '{print $1}')
echo "$NAME.zip  $size bytes  sha256 $sha  commit $COMMIT  $(date -u +%Y-%m-%dT%H:%M:%SZ)" | tee "$DIST/$NAME.txt"
<<<<<<< /tmp/ours.sh
# The checksum file carries this version and no other. It used to keep every name it had ever written, so it
# listed files from earlier cuts that nobody could download, and the download page would have carried those
# names and those checksums as if they were real.
VERSION_BASE="${PKG_VERSION%%-*}"
grep -E "^[0-9a-f]{64}  ryxo-$VERSION_BASE-[^ ]+$" "$DIST/SHA256SUMS.txt" 2>/dev/null > "$DIST/SHA256SUMS.tmp" || true
grep -v "  $NAME.zip$" "$DIST/SHA256SUMS.tmp" > "$DIST/SHA256SUMS.keep" || true
{ cat "$DIST/SHA256SUMS.keep"; echo "$sha  $NAME.zip"; } > "$DIST/SHA256SUMS.txt"
rm -f "$DIST/SHA256SUMS.tmp" "$DIST/SHA256SUMS.keep"
# Every line must name a file that is really in dist: a checksum for a name nobody can download is worse than none.
while read -r sum name; do
  [ -n "$name" ] || continue
  [ -f "$DIST/$name" ] || { echo "refusing to write checksums: $name is not in $DIST" >&2; exit 1; }
done < "$DIST/SHA256SUMS.txt"
echo "Windows package built. It has not been run: there is no Windows machine here."
=======
grep -v "$NAME.zip" "$DIST/SHA256SUMS.txt" 2>/dev/null > "$DIST/SHA256SUMS.tmp" || true
{ cat "$DIST/SHA256SUMS.tmp" 2>/dev/null || true; echo "$sha  $NAME.zip"; } > "$DIST/SHA256SUMS.txt"
rm -f "$DIST/SHA256SUMS.tmp"

# --- the single Setup file ---------------------------------------------------
# One installer per edition. Inno Setup packs the tree above into one .exe that installs it for the user;
# nothing is downloaded at install time and nothing is split into parts. ISCC is the Inno Setup compiler, which
# only exists on Windows, so anywhere else this stage says so and leaves the tree and the zip above as they are.
ISCC="${ISCC:-$(command -v iscc 2>/dev/null || true)}"
SETUP="$DIST/Ryxo-$SETUP_VER-$EDITION-setup.exe"
if [ -z "$ISCC" ]; then
  echo "Inno Setup (iscc) is not on this machine: no Setup file was produced for $EDITION."
  echo "Windows package built. It has not been run: there is no Windows machine here."
  exit 0
fi
win() { if command -v cygpath >/dev/null 2>&1; then cygpath -w "$1"; else printf '%s' "$1"; fi; }
# The defines below start with a slash; without this the shell would rewrite them as paths.
export MSYS2_ARG_CONV_EXCL='*'
echo "== packing the $EDITION Setup file"
"$ISCC" /Qp \
    "/Dedition=$EDITION" "/Dverfile=$SETUP_VER" "/Dsrc=$(win "$work")" \
    "/Doutdir=$(win "$DIST")" "/Dico=$(win "$work/ryxo.ico")" \
    packaging/windows/ryxo-setup.iss
unset MSYS2_ARG_CONV_EXCL
if [ ! -f "$SETUP" ]; then
  echo "the Setup file was not produced at $SETUP" >&2
  exit 1
fi
ssize=$(stat -c %s "$SETUP")
ssha=$(sha256sum "$SETUP" | awk '{print $1}')
echo "$(basename "$SETUP")  $ssize bytes  sha256 $ssha  commit $COMMIT  $(date -u +%Y-%m-%dT%H:%M:%SZ)" | tee "$DIST/Ryxo-$SETUP_VER-$EDITION-setup.txt"
grep -v "$(basename "$SETUP")" "$DIST/SHA256SUMS.txt" 2>/dev/null > "$DIST/SHA256SUMS.tmp" || true
{ cat "$DIST/SHA256SUMS.tmp" 2>/dev/null || true; echo "$ssha  $(basename "$SETUP")"; } > "$DIST/SHA256SUMS.txt"
rm -f "$DIST/SHA256SUMS.tmp"
echo "Setup file built: it has not been run here."
>>>>>>> /tmp/mine.sh
