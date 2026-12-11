#!/usr/bin/env bash
# Build the single Linux x64 edition with its runtime, assets and local model.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$PWD
JH=${JH:-$HOME/jdk/jdk-17.0.21.1+2}
JFX=${JFX:-$HOME/jfx}
LIBS=${LIBS:-$HOME/libs}
REV=${PKG_REV:?Set PKG_REV to the release build revision}
[[ "$REV" =~ ^[1-9][0-9]*$ ]] || { echo 'Invalid PKG_REV' >&2; exit 1; }
[[ $(uname -s)-$(uname -m) == Linux-x86_64 ]] || { echo 'Requires a Linux x64 build host' >&2; exit 1; }
VERSION=$(tr -d '\r\n' < app/version.txt)
COMMIT=$(git rev-parse HEAD)
NAME="ryxo-$VERSION-infinity.$REV-linux-x64"
DIST=${DIST:-$ROOT/dist}
mkdir -p "$DIST"
DIST=$(cd "$DIST" && pwd)
[[ ! -e "$DIST/$NAME.zip" && ! -e "$DIST/$NAME.txt" ]] || { echo "$NAME was already cut" >&2; exit 1; }
CODE_FILE=${DSX_ECOSYSTEM_CODE_FILE:-$HOME/.ryxo-release/ecosystem-code.txt}
AI_RUNTIME=${DSX_AI_RUNTIME_LINUX:?Point DSX_AI_RUNTIME_LINUX at the pinned llama.cpp Linux x64 CPU runtime}
MODEL="$ROOT/assets/ai-engines/qwen2.5-0.5b-instruct-q5_k_m.gguf"
[[ -s "$CODE_FILE" && -s "$MODEL" && -x "$AI_RUNTIME/llama-cli" ]] || { echo 'Missing local model, runtime, or link provisioning' >&2; exit 1; }
WORK=$(mktemp -d "$DIST/.linux-$REV.XXXXXX")
trap 'rm -rf "$WORK"' EXIT
ldd "$AI_RUNTIME/llama-cli" > "$WORK/llama-ldd.log"
if grep -q 'not found' "$WORK/llama-ldd.log"; then cat "$WORK/llama-ldd.log" >&2; exit 1; fi
JH="$JH" JFX="$JFX" LIBS="$LIBS" ECOSYSTEM_CODE_FILE="$CODE_FILE" \
    FX_PLATFORM=linux EDITION=infinity EXCLUDE= ./build.sh
[[ $(unzip -p build/ryxo.jar edition.txt) == infinity ]] || { echo 'Missing Infinity edition stamp' >&2; exit 1; }
"$JH/bin/java" -cp "build/classes:build/test-classes:$(ls "$JFX"/javafx-*-17.0.13-*.jar | tr '\n' ':')$LIBS/*" com.dsx.tools.EditionTest
# The gate, on the jar this cut just made: a jar that breaks the exclusion rule never becomes an artifact, on any
# platform. Whatever the rule is today, this asks it about the real file.
python3 tools/jar-exclusions.py --check build/ryxo.jar > /tmp/jar-gate-linux-infinity.log 2>&1 \
  || { echo "refusing to package: the jar carries a class the exclusion rule forbids, see /tmp/jar-gate-linux-infinity.log" >&2; cat /tmp/jar-gate-linux-infinity.log >&2; exit 1; }
tail -1 /tmp/jar-gate-linux-infinity.log | sed 's/^/   /'
APP="$WORK/ryxo"
mkdir -p "$APP"/{lib,bin,assets,ai/engine/bin}
MODULES=java.base,java.desktop,java.logging,java.net.http,java.management,java.sql,java.naming,java.xml,java.prefs,java.scripting,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.management,jdk.localedata
"$JH/bin/jlink" --add-modules "$MODULES" --strip-debug --no-header-files --no-man-pages --compress=2 --output "$APP/runtime"
cp build/ryxo.jar "$LIBS"/*.jar "$JFX"/javafx-{base,graphics,controls,media}-17.0.13-linux.jar "$APP/lib/"
cp THIRD-PARTY-NOTICES.txt "$APP/"
for dir in video-wallpapers cursors sounds skins; do
    cp -a "assets/$dir" "$APP/assets/"
done
# Renders are edition-appropriate. This script cuts Infinity, which carries the 4K set; render-set.py refuses rather
# than letting the 1080p set stand in for it.
RENDERS=$(python3 tools/render-set.py --edition "${EDITION:-infinity}" --root "$ROOT") || exit 1
mkdir -p "$APP/assets/renders"
cp "$RENDERS"/*.jpg "$APP/assets/renders/"
mkdir -p "$APP/assets/wallpapers/4K wallpapers"
cp assets/wallpapers-4k/*.jpg "$APP/assets/wallpapers/4K wallpapers/"
cp "$MODEL" "$APP/ai/engine/"
cp -a "$AI_RUNTIME"/llama-cli "$AI_RUNTIME"/lib*.so* "$APP/ai/engine/bin/"
for f in "$AI_RUNTIME"/LICENSE*; do [[ ! -f "$f" ]] || cp "$f" "$APP/ai/engine/bin/"; done
cat > "$APP/bin/ryxo" <<'LAUNCH'
#!/usr/bin/env bash
set -e
HERE=$(cd -- "$(dirname -- "$0")/.." && pwd)
exec "$HERE/runtime/bin/java" -Dfile.encoding=UTF-8 -cp "$HERE/lib/*" com.dsx.ui.Main "$@"
LAUNCH
chmod +x "$APP/bin/ryxo"
cat > "$APP/README.txt" <<README
RYXO $VERSION Infinity for Linux x64, build $REV
Source commit: $COMMIT
Extract this folder and run ./bin/ryxo. The Java runtime is included.
Third-party notices are in THIRD-PARTY-NOTICES.txt.
README
(cd "$WORK" && zip -qry "$NAME.zip" ryxo)
SUM=$(sha256sum "$WORK/$NAME.zip" | cut -d' ' -f1)
BYTES=$(stat -c %s "$WORK/$NAME.zip")
printf '%s\ncommit %s\n%s bytes\nsha256 %s\n' "$NAME.zip" "$COMMIT" "$BYTES" "$SUM" > "$WORK/$NAME.txt"
mv -n "$WORK/$NAME.zip" "$WORK/$NAME.txt" "$DIST/"
cat "$DIST/$NAME.txt"
