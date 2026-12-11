#!/usr/bin/env bash
# Cuts one edition of RYXO Desktop and packages it.
#
# The edition is baked into the jar before packaging, so a Lite build is Lite because of what it contains, not
# because a label was changed. The script proves that by reading the baked edition back out of the jar and by
# running the app's own edition test against it.
#
# Usage: packaging/build-edition.sh <lite|max|infinity> [linux|windows]
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
EDITION="${1:?usage: build-edition.sh <lite|max|infinity> [linux|windows]}"
PLATFORM="${2:-linux}"
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
FULL_VERSION=$(tr -d '\n' < app/version.txt)
# the artifact name carries the edition, so the edition word is not repeated inside the version
VERSION=${FULL_VERSION%%-*}
COMMIT=$(git rev-parse HEAD 2>/dev/null || echo unknown)
DIST="$ROOT/dist"
mkdir -p "$DIST"

echo "== cutting $EDITION for $PLATFORM"
# What this edition is cut without comes from editions.json, through the one generator, never from a hand-written
# list here: a page the matrix grants is carried, and a page it does not grant is not.
EXCLUDES=$(python3 "$ROOT/tools/edition-excludes.py" --edition "$EDITION")
# The linking code is baked into the editions that carry it, and into no other, so a fresh install links with nothing
# provisioned. Refusing to cut an edition that should carry it without the code is the point.
CODE_FILE="${DSX_ECOSYSTEM_CODE_FILE:-$HOME/.ryxo-release/ecosystem-code.txt}"
case "$EDITION" in
  lite) unset ECOSYSTEM_CODE_FILE || true ;;
  *) if [ ! -f "$CODE_FILE" ]; then
       echo "refusing to cut $EDITION: no linking code at $CODE_FILE" >&2
       exit 1
     fi
     export ECOSYSTEM_CODE_FILE="$CODE_FILE" ;;
esac
EDITION="$EDITION" EXCLUDE="$EXCLUDES" ./build.sh

baked=$(unzip -p build/ryxo.jar edition.txt 2>/dev/null || true)
if [ "$baked" != "$EDITION" ]; then
  echo "refusing to package: the jar says '$baked' and this is a $EDITION build" >&2
  exit 1
fi
echo "   jar carries edition: $baked"

# The gate, on the jar this cut just made: a jar that breaks the exclusion rule never becomes an artifact, on any
# platform. Whatever the rule is today, this asks it about the real file.
python3 tools/jar-exclusions.py --check build/ryxo.jar > /tmp/jar-gate-$EDITION.log 2>&1 \
  || { echo "refusing to package: the jar carries a class the exclusion rule forbids, see /tmp/jar-gate-$EDITION.log" >&2; cat /tmp/jar-gate-$EDITION.log >&2; exit 1; }
tail -1 /tmp/jar-gate-$EDITION.log | sed 's/^/   /'

# the edition test proves the component sets; it must pass for this build. It runs on the build tree: it lives in
# com/dsx/tools, and no shipped jar carries that package, so running it out of the jar can only fail.
"$JH/bin/java" -cp "build/classes:build/test-classes:$(ls "$JFX"/javafx-*-17.0.13-*.jar | tr '\n' ':')$(ls "$LIBS"/*.jar | tr '\n' ':')" com.dsx.tools.EditionTest >/tmp/edition-$EDITION.log 2>&1 \
  || { echo "refusing to package: the edition test failed, see /tmp/edition-$EDITION.log" >&2; exit 1; }
echo "   edition test passed"

if [ "$PLATFORM" != "linux" ]; then
  echo "   $PLATFORM packaging is written but must run on a $PLATFORM machine; nothing is produced here" >&2
  exit 2
fi

work="$ROOT/build/edition-$EDITION"
rm -rf "$work"
mkdir -p "$work/ryxo/lib" "$work/ryxo/bin"
"$JH/bin/jlink" --add-modules java.base,java.desktop,java.logging,java.management,java.naming,java.net.http,java.prefs,java.scripting,java.sql,jdk.crypto.ec,jdk.unsupported \
    --strip-debug --no-header-files --no-man-pages --compress=2 --output "$work/ryxo/runtime"
cp build/ryxo.jar "$work/ryxo/lib/"
cp "$LIBS"/*.jar "$work/ryxo/lib/"
cp "$JFX"/javafx-base-17.0.13-linux.jar "$JFX"/javafx-graphics-17.0.13-linux.jar "$JFX"/javafx-controls-17.0.13-linux.jar "$work/ryxo/lib/"
cp THIRD-PARTY-NOTICES.txt "$work/ryxo/"

# The wallpaper set ships inside the package, in assets/ beside the application folder, and the themes page reads it
# from there rather than from the site. Only assets a surface shows go in: the wallpapers have a picker, so they ship.
if [ "${RYXO_SKIP_ASSETS:-0}" != "1" ] && [ -d assets/wallpapers ]; then
  # The size ladder the publisher set: 1080p in Lite, 1440p in Max, all three resolutions in Infinity. Every edition
  # carries real wallpapers and the ladder is the difference, not a label.
  case "$EDITION" in
    lite) RESOLUTIONS="1920x1080" ;;
    max) RESOLUTIONS="2560x1440" ;;
    *) RESOLUTIONS="1920x1080 2560x1440 3840x2160" ;;
  esac
  mkdir -p "$work/ryxo/assets/wallpapers"
  for d in assets/wallpapers/*/; do
    theme=$(basename "$d")
    mkdir -p "$work/ryxo/assets/wallpapers/$theme"
    for r in $RESOLUTIONS; do
      [ -f "$d$theme-$r.png" ] && cp "$d$theme-$r.png" "$work/ryxo/assets/wallpapers/$theme/"
    done
  done
  # The theme renders are edition-appropriate: Lite 1080p, Max 2K, Infinity 4K. The set is chosen by
  # tools/render-set.py, which refuses when the edition's own set is missing or short rather than falling back to the
  # 1080p one - a fallback would ship Max and Infinity with renders that are not theirs and still look finished.
  RENDERS=$(python3 tools/render-set.py --edition "$EDITION" --root "$ROOT") || exit 1
  if [ -d "$RENDERS" ]; then
    mkdir -p "$work/ryxo/assets/renders"
    cp "$RENDERS"/*.jpg "$work/ryxo/assets/renders/" 2>/dev/null || true
  fi
  # Video wallpapers are the animated desktop, so the editions that carry them ship the clips inside the same file.
  case "$EDITION" in
    lite) ;;
    *) if [ -d assets/video-wallpapers ]; then
         mkdir -p "$work/ryxo/assets/video-wallpapers"
         cp assets/video-wallpapers/*.mp4 "$work/ryxo/assets/video-wallpapers/" 2>/dev/null || true
       fi ;;
  esac
  # Cursor packs are theme parts, so they ship where the app reads them: a pack that is not in the package would be
  # a part the Studio offers and cannot apply.
  if [ -d assets/cursors ]; then
    mkdir -p "$work/ryxo/assets/cursors"
    cp -r assets/cursors/. "$work/ryxo/assets/cursors/"
  fi
  if [ -d assets/sounds ]; then
    mkdir -p "$work/ryxo/assets/sounds"
    cp -r assets/sounds/. "$work/ryxo/assets/sounds/"
  fi
  echo "   assets: $(find "$work/ryxo/assets" -type f | wc -l) files, $(du -sb "$work/ryxo/assets" | cut -f1) bytes, resolutions: $RESOLUTIONS"
fi

# The build record is signed against the jar that actually ships, in the package, before the zip is made. Without the
# key the package still builds, and it says so rather than shipping a record that would not verify.
KEY="${RYXO_RELEASE_KEY:-$HOME/.ryxo-release/desktop-release.key}"
CERT="${RYXO_RELEASE_CERT:-$HOME/.ryxo-release/desktop-release.der}"
if [ "$EDITION" = "lite" ]; then
  # Lite ships no build record at all, so this cut never signs one for it. It used to sign whatever edition was asked
  # for, which put a record in the Lite package that Lite has no class to read.
  [ ! -e "$work/ryxo/build-record.json" ] || {
    echo "refusing to package: a Lite package carries no build record, and one is in the tree at build-record.json" >&2
    exit 1
  }
  echo "   lite ships no build record"
elif [ -f "$KEY" ] && [ -f "$CERT" ]; then
  OUT="$work/ryxo/build-record.json" bash tools/make-build-record.sh "$work/ryxo/lib/ryxo.jar" "$EDITION" "$VERSION" "$COMMIT" "$KEY" "$CERT" >/dev/null
  echo "   build record signed for $EDITION against the shipped jar"
else
  echo "   no release key at $KEY: this package ships with no build record" >&2
fi
# A record only means something where the package can check it: the classes that read it must be in the jar it ships
# beside, and its version must be the version the jar was built as. Max used to ship the record with the verifier cut.
if [ -f "$work/ryxo/build-record.json" ]; then
  python3 tools/check-edition-record.py --jar "$work/ryxo/lib/ryxo.jar" --edition "$EDITION" --require-verifier \
    --record "$work/ryxo/build-record.json" || exit 1
else
  python3 tools/check-edition-record.py --jar "$work/ryxo/lib/ryxo.jar" --edition "$EDITION" || exit 1
fi
cat > "$work/ryxo/bin/ryxo" <<'LAUNCH'
#!/usr/bin/env bash
# RYXO launcher. Uses the runtime shipped next to it, never the machine's Java.
HERE=$(cd -- "$(dirname -- "$0")/.." && pwd)
exec "$HERE/runtime/bin/java" -cp "$HERE/lib/*" com.dsx.ui.Main "$@"
LAUNCH
chmod +x "$work/ryxo/bin/ryxo"

name="ryxo-${VERSION}-${EDITION}-linux-x64"
# The archive is removed first: zip adds to an existing file, so a second cut of the same edition used to merge
# into the previous one and the reported size was the sum of both cuts, not the package.
rm -f "$DIST/$name.zip"
( cd "$work" && zip -qr "$DIST/$name.zip" ryxo )
sha=$(sha256sum "$DIST/$name.zip" | cut -d' ' -f1)
size=$(stat -c%s "$DIST/$name.zip")
# The checksum line for this package is replaced, not appended: a second cut of the same edition must not leave the
# previous cut's hash behind for someone to compare a file against.
{ grep -v "  $name.zip\$" "$DIST/SHA256SUMS.txt" 2>/dev/null || true
  printf '%s  %s\n' "$sha" "$name.zip"; } > "$DIST/SHA256SUMS.tmp"
mv "$DIST/SHA256SUMS.tmp" "$DIST/SHA256SUMS.txt"
echo "$name.zip  $size bytes  sha256 $sha  commit $COMMIT  $(date -u +%Y-%m-%dT%H:%M:%SZ)" | tee "$DIST/$name.txt"
