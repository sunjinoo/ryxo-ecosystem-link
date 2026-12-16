#!/usr/bin/env bash
# Cuts one Linux x64 edition: Lite, Max or Infinity.
#
#   PKG_REV=<revision> packaging/build-linux-edition.sh <lite|max|infinity>
#
# Same standard as the Windows cutter: the jar comes from editions.json through the one generator, the edition stamp
# and the version are asked of the jar rather than trusted, the exclusion gate and the edition test run on the jar this
# cut just made, Max and Infinity carry a signed build record that is verified against the fingerprint this build pins,
# and every package leaves a receipt naming the commit it was cut from. Nothing here reaches a network: the engine
# runtime and the model are already on disk and are checked against pinned hashes, never downloaded.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$PWD

EDITION="${1:?usage: build-linux-edition.sh <lite|max|infinity>}"
case "$EDITION" in lite|max|infinity) ;; *) echo "unknown edition '$EDITION'" >&2; exit 2 ;; esac
case "$EDITION" in lite) EDNAME=Lite ;; max) EDNAME=Max ;; *) EDNAME=Infinity ;; esac

JH=${JH:-$HOME/jdk/jdk-17.0.21.1+2}
JFX=${JFX:-$HOME/jfx}
LIBS=${LIBS:-$HOME/libs}
REV=${PKG_REV:?Set PKG_REV to the release build revision}
[[ "$REV" =~ ^[1-9][0-9]*$ ]] || { echo 'Invalid PKG_REV' >&2; exit 1; }
[[ "$(uname -s)-$(uname -m)" == Linux-x86_64 ]] || { echo 'Requires a Linux x64 build host' >&2; exit 1; }
[ -x "$JH/bin/jlink" ] || { echo "no JDK at $JH" >&2; exit 2; }

APP_VERSION=$(tr -d '\r\n' < app/version.txt)
[ -n "$APP_VERSION" ] || { echo "refusing to cut: app/version.txt names no version" >&2; exit 1; }
# The artifact name carries no edition when it is the full set: the user chose one Linux package and a name with no
# suffix, and the owner suppressed the suffix on 2026-12-11. This is a naming override for this artifact, not a
# no-edition mode: the edition is still a required argument, still decides what the cut carries through editions.json,
# and is still recorded as itself in the receipt. Lite and Max keep their edition in the name, because a package with
# no suffix that is not the full set is the one thing this name must never be mistaken for.
case "$EDITION" in
  infinity) PKG_VERSION="$APP_VERSION.$REV"
            SUFFIX_NOTE="suppressed on the user's instruction (2026-12-11); this package is the full feature set (edition $EDITION) and the name carries no edition segment, so the missing word is not a missing edition" ;;
  *)        PKG_VERSION="$APP_VERSION-$EDITION.$REV"
            SUFFIX_NOTE="carried; the edition is in the name" ;;
esac
VERSION=${APP_VERSION%%-*}
# Two commits, named separately, because the code and the cutter are not the same thing: PKG_BASE_COMMIT is the frozen
# commit the code is cut from, and HEAD is the packaging commit that carries this script and the engine pin. The
# record and the receipt name the frozen commit, and the cut refuses unless the only thing between the two commits is
# packaging files - a packaging commit that also carried a code change would make that naming untrue.
BASE=${PKG_BASE_COMMIT:?Set PKG_BASE_COMMIT to the frozen commit the code is cut from}
HEAD_COMMIT=$(git rev-parse HEAD)
git cat-file -e "$BASE^{commit}" 2>/dev/null || { echo "refusing to cut: $BASE is not a commit in this clone" >&2; exit 1; }
git merge-base --is-ancestor "$BASE" "$HEAD_COMMIT" \
  || { echo "refusing to cut: $BASE is not an ancestor of HEAD ($HEAD_COMMIT)" >&2; exit 1; }
TOUCHED=$(git diff --name-only "$BASE".."$HEAD_COMMIT")
if printf '%s\n' "$TOUCHED" | grep -qv '^packaging/'; then
  echo "refusing to cut: $BASE..$HEAD_COMMIT changes files outside packaging/:" >&2
  printf '%s\n' "$TOUCHED" | grep -v '^packaging/' >&2
  exit 1
fi
COMMIT=$BASE
# One JDK does everything here - javac compiles the classes and jlink builds the runtime - so the identity is read
# from that JDK's own release file and written into the receipt, the same way the Windows cutter names its two.
jdk_id() { sed -n 's/^IMPLEMENTOR_VERSION="\(.*\)"/\1/p' "$1/release" 2>/dev/null | tr -d '\r' | head -1; }
JDK_ID=$(jdk_id "$JH")
[ -n "$JDK_ID" ] || { echo "refusing to cut: cannot read IMPLEMENTOR_VERSION from $JH/release" >&2; exit 1; }
# The one timestamp a rebuild can agree on is the commit's own time.
EPOCH=$(git show -s --format=%ct "$COMMIT" 2>/dev/null || true)
[ -n "$EPOCH" ] || { echo "refusing to cut: cannot read the commit time of $COMMIT" >&2; exit 1; }
NAME="ryxo-$PKG_VERSION-linux-x64"
DIST=${DIST:-$ROOT/dist}
mkdir -p "$DIST"
DIST=$(cd "$DIST" && pwd)
[[ ! -e "$DIST/$NAME.zip" && ! -e "$DIST/$NAME.txt" ]] \
  || { echo "$NAME was already cut; an existing revision is never overwritten" >&2; exit 1; }

echo "== cutting $EDITION for linux x64 ($PKG_VERSION, commit $COMMIT)"

# What this edition is cut without comes from editions.json through the one generator, never from a hand-written list.
EXCLUDES=$(python3 "$ROOT/tools/edition-excludes.py" --edition "$EDITION")
CODE_FILE="${DSX_ECOSYSTEM_CODE_FILE:-$HOME/.ryxo-release/ecosystem-code.txt}"
case "$EDITION" in
  lite) unset ECOSYSTEM_CODE_FILE || true ;;
  *) if [ ! -f "$CODE_FILE" ]; then
       echo "refusing to cut $EDITION: no linking code at $CODE_FILE" >&2
       exit 1
     fi
     export ECOSYSTEM_CODE_FILE="$CODE_FILE" ;;
esac

# The model and the program that runs it. The model is the same file the Windows cutter ships and is held to the
# size and hash docs/AI-ENGINES.md records for it; the runtime is not in the repository, so it is held to
# packaging/linux/ai-runtime-linux.pin, one sha256 per file, made from the pinned llama.cpp Linux x64 CPU build.
MODEL=""
ENGINE_DIR=""
if [ "$EDITION" = infinity ]; then
  MODEL="$ROOT/assets/ai-engines/qwen2.5-0.5b-instruct-q5_k_m.gguf"
  ENGINE_DIR=${DSX_AI_RUNTIME_LINUX:?Point DSX_AI_RUNTIME_LINUX at the pinned llama.cpp Linux x64 CPU runtime}
  PIN="$ROOT/packaging/linux/ai-runtime-linux.pin"
  [ -f "$MODEL" ] || { echo "refusing to cut infinity: no model at $MODEL" >&2; exit 1; }
  [ -f "$PIN" ] || { echo "refusing to cut infinity: no runtime pin at $PIN" >&2; exit 1; }
  ENGINE_NAME=$(basename "$MODEL")
  WANT_SHA=$(awk -v n="$ENGINE_NAME" '$1=="File:" && $2==n {f=1; next} f && $1=="SHA-256:" {print $2; exit}' docs/AI-ENGINES.md 2>/dev/null || true)
  WANT_BYTES=$(awk -v n="$ENGINE_NAME" '$1=="File:" && $2==n {f=1; next} f && $1=="Size:" {print $2; exit}' docs/AI-ENGINES.md 2>/dev/null | tr -d ',' || true)
  [ -n "$WANT_SHA" ] && [ -n "$WANT_BYTES" ] \
    || { echo "refusing to cut infinity: docs/AI-ENGINES.md records no size and SHA-256 for $ENGINE_NAME" >&2; exit 1; }
  GOT_SHA=$(sha256sum "$MODEL" | awk '{print $1}'); GOT_BYTES=$(stat -c %s "$MODEL")
  [ "$GOT_SHA" = "$WANT_SHA" ] && [ "$GOT_BYTES" = "$WANT_BYTES" ] \
    || { echo "refusing to cut infinity: the model is $GOT_BYTES bytes sha256 $GOT_SHA, docs/AI-ENGINES.md records $WANT_BYTES bytes sha256 $WANT_SHA" >&2; exit 1; }
  echo "   model matches docs/AI-ENGINES.md: $WANT_BYTES bytes, sha256 $WANT_SHA"
  # The runtime is staged with its symlinks resolved, so the package carries regular files only, and then every file
  # of the staged set is held to the pin: a runtime that drifted, or grew a file nobody pinned, is not the build this
  # package is supposed to carry.
  STAGE=/tmp/engine-stage-$EDITION
  rm -rf "$STAGE"; mkdir -p "$STAGE"; cp -aL "$ENGINE_DIR"/. "$STAGE"/
  ( cd "$STAGE" && find . -type f | sed 's|^\./||' | LC_ALL=C sort ) > /tmp/engine-files-$EDITION.txt
  grep -v '^#' "$PIN" | awk 'NF>=2 {print $2}' | sed 's|^\./||' | LC_ALL=C sort > /tmp/engine-pinned-$EDITION.txt
  if ! diff -u /tmp/engine-pinned-$EDITION.txt /tmp/engine-files-$EDITION.txt > /tmp/engine-diff-$EDITION.txt; then
    cat /tmp/engine-diff-$EDITION.txt >&2
    echo "refusing to cut infinity: the runtime at $ENGINE_DIR does not match $PIN" >&2
    exit 1
  fi
  while read -r sha rel; do
    [[ "$sha" == \#* || -z "${rel:-}" ]] && continue
    got=$(sha256sum "$STAGE/$rel" | awk '{print $1}')
    [ "$got" = "$sha" ] || { echo "refusing to cut infinity: $rel is sha256 $got, pinned $sha" >&2; exit 1; }
  done < <(grep -v '^#' "$PIN")
  [ -x "$STAGE/llama-cli" ] || { echo "refusing to cut infinity: no llama-cli in $ENGINE_DIR" >&2; exit 1; }
  echo "   runtime matches the pin: $(wc -l < /tmp/engine-files-$EDITION.txt) file(s)"
fi

FX_PLATFORM=linux EDITION="$EDITION" EXCLUDE="$EXCLUDES" ./build.sh

# --- one jar per commit, not one jar per cut --------------------------------
# Same rule as the Windows cutter: every mtime in the tree is set to the commit's own time, the jar is made again from
# that tree with the command build.sh used, and the two entries jar writes itself (META-INF/ and its manifest) get the
# same DOS time, so two cuts of one commit produce one jar.
find build/classes -exec touch -h -d "@$EPOCH" {} +
"$JH/bin/jar" --create --file build/ryxo.jar --main-class com.dsx.ui.Main -C build/classes .
python3 - build/ryxo.jar "$EPOCH" <<'PYJARSTAMP'
import struct, sys, time

path, epoch = sys.argv[1], int(sys.argv[2])
t = time.localtime(epoch)
dos_time = (t.tm_hour << 11) | (t.tm_min << 5) | (t.tm_sec // 2)
dos_date = ((t.tm_year - 1980) << 9) | (t.tm_mon << 5) | t.tm_mday
data = bytearray(open(path, "rb").read())
local = central = 0
i = 0
while True:
    i = data.find(b"PK\x03\x04", i)
    if i < 0:
        break
    struct.pack_into("<HH", data, i + 10, dos_time, dos_date)
    csize = struct.unpack_from("<I", data, i + 18)[0]
    nlen, elen = struct.unpack_from("<HH", data, i + 26)
    i += 30 + nlen + elen + csize
    local += 1
i = 0
while True:
    i = data.find(b"PK\x01\x02", i)
    if i < 0:
        break
    struct.pack_into("<HH", data, i + 12, dos_time, dos_date)
    i += 46
    central += 1
open(path, "wb").write(data)
print("   jar entry times set to the commit's time: %d local, %d central" % (local, central))
PYJARSTAMP

baked=$(unzip -p build/ryxo.jar edition.txt 2>/dev/null || true)
if [ "$baked" != "$EDITION" ]; then
  echo "refusing to package: the jar says '$baked' and this is a $EDITION build" >&2
  exit 1
fi
echo "   jar carries edition: $baked"
unzip -p build/ryxo.jar com/dsx/core/AppVersion.class | grep -aq "$APP_VERSION" \
  || { echo "refusing to package: the jar's AppVersion.class does not carry $APP_VERSION" >&2; exit 1; }
echo "   jar carries version: $APP_VERSION"

python3 tools/jar-exclusions.py --check build/ryxo.jar > /tmp/jar-gate-linux-$EDITION.log 2>&1 \
  || { echo "refusing to package: the jar carries a class the exclusion rule forbids, see /tmp/jar-gate-linux-$EDITION.log" >&2
       cat /tmp/jar-gate-linux-$EDITION.log >&2; exit 1; }
tail -1 /tmp/jar-gate-linux-$EDITION.log | sed 's/^/   /'

"$JH/bin/java" -cp "build/classes:build/test-classes:$(ls "$JFX"/javafx-*-17.0.13-*.jar | tr '\n' ':')$(ls "$LIBS"/*.jar | tr '\n' ':')" \
    com.dsx.tools.EditionTest >/tmp/edition-linux-$EDITION.log 2>&1 \
  || { echo "refusing to package: the edition test failed, see /tmp/edition-linux-$EDITION.log" >&2; exit 1; }
echo "   edition test passed"

MODS="java.base,java.desktop,java.logging,java.net.http,java.management,java.sql,java.naming,java.xml,java.prefs,java.scripting,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.management,jdk.localedata"
work="$ROOT/build/pack-linux-$EDITION"
top="$work/$NAME"
rm -rf "$work"
mkdir -p "$top/lib" "$top/bin" "$top/assets"
"$JH/bin/jlink" --add-modules "$MODS" --strip-debug --no-header-files --no-man-pages --compress=2 \
    --output "$top/runtime"

cp build/ryxo.jar "$top/lib/"
cp "$LIBS"/*.jar "$top/lib/"
cp "$JFX"/javafx-base-17.0.13-linux.jar "$JFX"/javafx-graphics-17.0.13-linux.jar \
   "$JFX"/javafx-controls-17.0.13-linux.jar "$JFX"/javafx-media-17.0.13-linux.jar "$top/lib/"
cp THIRD-PARTY-NOTICES.txt "$top/"

# --- the signed build record ------------------------------------------------
# Max and Infinity carry the record in the package root, the folder every reader reaches with the jar in lib/. Lite
# carries none: its jar has no BuildRecord class, so a record there would be an unchecked claim in a file.
if [ "$EDITION" != lite ]; then
  KEY="${RYXO_RELEASE_KEY:-$HOME/.ryxo-release/desktop-release-ed25519.key}"
  CERT="${RYXO_RELEASE_CERT:-$HOME/.ryxo-release/desktop-release-ed25519.der}"
  for f in "$KEY" "$CERT"; do
    [ -f "$f" ] || { echo "refusing to cut $EDITION: no release key or certificate at $f, and a package without a build record cannot present an identity" >&2; exit 1; }
  done
  OUT="$top/build-record.json" bash tools/make-build-record.sh "$top/lib/ryxo.jar" "$EDITION" "$VERSION" "$COMMIT" "$KEY" "$CERT"
  REC_JAR_SHA=$(sha256sum "$top/lib/ryxo.jar" | awk '{print $1}')
  REC_KEYS=$(find app/src -name PublisherKeys.java | head -1)
  REC_CHECK=$(mktemp)
cat > "$REC_CHECK" <<'PYVER'
import base64, hashlib, json, os, re, subprocess, sys, tempfile

rec, keys_src, edition, version, commit, jar_sha = sys.argv[1:7]


def die(msg):
  print("refusing to cut: " + msg, file=sys.stderr)
  sys.exit(1)


source = open(keys_src).read()
m = re.search(r'OFFICIAL\s*=\s*\{(.*?)\};', source, re.S)
official = re.findall(r'"([A-Za-z0-9+/=]{20,})"', m.group(1)) if m else []
m = re.search(r'OFFICIAL_CERT_FINGERPRINTS\s*=\s*\{(.*?)\};', source, re.S)
certs = [x.lower() for x in re.findall(r'"([0-9a-fA-F]{64})"', m.group(1))] if m else []
if not official and not certs:
  die("PublisherKeys.java pins no publisher key and no certificate fingerprint, so a record this cut signs cannot"
      " be checked by the app that ships with it")
pinned_keys = {hashlib.sha256(base64.b64decode(k)).hexdigest(): k for k in official}

r = json.loads(open(rec).read())
for field, want in (("edition", edition), ("version", version), ("source_commit", commit), ("jar_sha256", jar_sha)):
  if r.get(field) != want:
      die("the record's %s is %r, and this cut is %r" % (field, r.get(field), want))
der = base64.b64decode(r["publicKey"])
sig = base64.b64decode(r["signature"])
body = ('{"product":"%s","edition":"%s","version":"%s","source_commit":"%s","jar_sha256":"%s"}'
      % (r["product"], r["edition"], r["version"], r["source_commit"], r["jar_sha256"])).encode()
d = tempfile.mkdtemp()
for name, data in (("body", body), ("sig", sig), ("der", der)):
  open(os.path.join(d, name), "wb").write(data)

# The key inside whatever the record carried, as DER: a certificate's public key, or the DER itself when it is already
# a SubjectPublicKeyInfo.
is_cert = subprocess.run(["openssl", "x509", "-inform", "DER", "-in", os.path.join(d, "der"), "-noout"],
                       capture_output=True).returncode == 0
if is_cert:
  subprocess.run("openssl x509 -inform DER -in %s/der -pubkey -noout 2>/dev/null | openssl pkey -pubin -outform DER -out %s/spki"
                 % (d, d), shell=True, check=True)
else:
  open(os.path.join(d, "spki"), "wb").write(der)
spki = open(os.path.join(d, "spki"), "rb").read()
record_fp = hashlib.sha256(der).hexdigest()
key_fp = hashlib.sha256(spki).hexdigest()
if record_fp not in certs and key_fp not in pinned_keys:
  die("the record's identity is not one this build pins: record %s, key %s, pinned keys %s, pinned certificates %s"
      % (record_fp, key_fp, list(pinned_keys), certs))

subprocess.run(["openssl", "pkey", "-pubin", "-inform", "DER", "-in", os.path.join(d, "spki"),
              "-pubout", "-out", os.path.join(d, "pub.pem")], check=True, capture_output=True)
v = subprocess.run(["openssl", "pkeyutl", "-verify", "-rawin", "-pubin", "-inkey", os.path.join(d, "pub.pem"),
                  "-in", os.path.join(d, "body"), "-sigfile", os.path.join(d, "sig")], capture_output=True)
if v.returncode != 0:
  v = subprocess.run(["openssl", "dgst", "-sha256", "-verify", os.path.join(d, "pub.pem"),
                      "-signature", os.path.join(d, "sig"), os.path.join(d, "body")], capture_output=True)
if v.returncode != 0:
  die("the signature on the record does not verify with the key it carries: " + v.stderr.decode().strip())
print("   record verifies: key fingerprint %s pinned in this build, record fingerprint %s, source_commit %s"
    % (key_fp, record_fp, r["source_commit"]))
PYVER
  python3 "$REC_CHECK" "$top/build-record.json" "$REC_KEYS" "$EDITION" "$VERSION" "$COMMIT" "$REC_JAR_SHA" || {
    echo "refusing to cut $EDITION: the signed build record does not verify against the fingerprint this build pins" >&2
    exit 1
  }
fi

# --- the whole product, inside the one folder -------------------------------
# Every asset a page reads through BundleAssets ships in the layout the app reads it from: assets/renders/theme-N.jpg,
# assets/wallpapers/<group>/<file>, assets/video-wallpapers/<clip>.mp4 beside its poster. An asset that exists in the
# repository and has a surface ships, so no page opens onto an empty shelf.
# The renders are edition-appropriate, the same way the Windows cutter stages them: this package is Infinity, so it
# carries the 4K set, and tools/render-set.py refuses rather than letting the 1080p set stand in for it.
python3 tools/render-set.py --edition "$EDITION" --root "$ROOT" --stage "$top/assets/renders" || exit 1
if [ -d assets/wallpapers-4k ]; then
  mkdir -p "$top/assets/wallpapers/4K wallpapers"
  cp assets/wallpapers-4k/*.jpg "$top/assets/wallpapers/4K wallpapers/"
fi
case "$EDITION" in
  lite) ;;
  *) if [ -d assets/video-wallpapers ]; then
       mkdir -p "$top/assets/video-wallpapers"
       cp assets/video-wallpapers/*.mp4 assets/video-wallpapers/*.jpg "$top/assets/video-wallpapers/"
     fi ;;
esac
if [ -d assets/cursors ]; then mkdir -p "$top/assets/cursors"; cp -r assets/cursors/. "$top/assets/cursors/"; fi
if [ -d assets/sounds ]; then mkdir -p "$top/assets/sounds"; cp -r assets/sounds/. "$top/assets/sounds/"; fi
if [ -d assets/skins ]; then mkdir -p "$top/assets/skins"; cp assets/skins/*.jpg "$top/assets/skins/"; fi
echo "   assets: $(find "$top/assets" -type f | wc -l) files, $(du -sb "$top/assets" | cut -f1) bytes"

# --- the local engine -------------------------------------------------------
# Infinity carries the model in ai/engine and the program that runs it in ai/engine/bin, which is exactly where
# AiPaths.runtimeProgram looks on Linux. libgomp.so.1 is shipped beside llama-cli because the pinned build links it
# and its RUNPATH is $ORIGIN; OpenSSL is not shipped, it is a system library the README states as a requirement.
ENGINE_BYTES=""; ENGINE_SHA=""
if [ -n "$MODEL" ]; then
  mkdir -p "$top/ai/engine/bin"
  cp "$MODEL" "$top/ai/engine/"
  cp -a "$STAGE"/. "$top/ai/engine/bin/"
  GOMP=$(ldd "$STAGE/llama-cli" | awk '/libgomp\.so/{print $3; exit}')
  [ -n "$GOMP" ] && [ -f "$GOMP" ] || { echo "refusing to cut infinity: llama-cli needs libgomp.so.1 and it was not found" >&2; exit 1; }
  cp "$GOMP" "$top/ai/engine/bin/"
  echo "   engine libgomp shipped: $(basename "$GOMP") sha256 $(sha256sum "$GOMP" | awk '{print $1}')"
  # One manifest line per file, made from what was copied, so a check can hold the package to exactly what it carries.
  ( cd "$top/ai/engine" && find . -type f ! -name manifest.sha256 -print0 | LC_ALL=C sort -z | xargs -0 -r sha256sum ) \
      > "$top/ai/engine/manifest.sha256"
  ENGINE_BYTES=$(stat -c %s "$MODEL"); ENGINE_SHA=$(sha256sum "$MODEL" | awk '{print $1}')
  echo "   engine: ai/engine/$(basename "$MODEL") $ENGINE_BYTES bytes sha256 $ENGINE_SHA; runtime $(find "$top/ai/engine/bin" -type f | wc -l) file(s), $(du -sb "$top/ai/engine" | cut -f1) bytes"
fi

# --- the launcher -----------------------------------------------------------
# The runtime and the libraries sit beside bin/, not inside it, so both paths are built from bin/'s parent. A
# portable copy keeps its data beside the launcher and the app reads that from -Ddsx.home, the same way the Windows
# launcher does. No network call of any kind is made here or by the app.
cat > "$top/bin/ryxo" <<'LAUNCH'
#!/usr/bin/env bash
# Starts RYXO from this folder with the runtime it carries.
set -e
HERE=$(cd -- "$(dirname -- "$0")/.." && pwd)
DSXHOME=""
[ -d "$HERE/data" ] && DSXHOME="-Ddsx.home=$HERE"
exec "$HERE/runtime/bin/java" -Dfile.encoding=UTF-8 $DSXHOME -cp "$HERE/lib/*" com.dsx.ui.Main "$@"
LAUNCH
chmod +x "$top/bin/ryxo"

if [ -n "$MODEL" ]; then
  EDITION_BLURB="every page and every editor, the AI engine and its model, and the full theme and skin set."
  ENGINE_BLURB="The AI engine is llama.cpp (MIT) and the model is Qwen2.5 0.5B Instruct (Apache 2.0); both licences are in ai/engine/bin/."
  GCC_BLURB="The GCC runtime it needs (libgomp.so.1) is included in ai/engine/bin/."
  # The full set is the one Linux package, and its name carries no edition, so the README says what it is rather than
  # naming an edition that is not in the file name. The receipt names the edition the jar carries.
  EDITION_LINE="This package is the full feature set: $EDITION_BLURB"
elif [ "$EDITION" = max ]; then
  EDITION_BLURB="everything Lite has, plus gaming mode and its pages."
  ENGINE_BLURB="This edition carries no AI engine and no model."
  GCC_BLURB=""
  EDITION_LINE="This is the $EDNAME edition: $EDITION_BLURB"
else
  EDITION_BLURB="the desktop, its editors and its pages."
  ENGINE_BLURB="This edition carries no AI engine and no model."
  GCC_BLURB=""
  EDITION_LINE="This is the $EDNAME edition: $EDITION_BLURB"
fi
cat > "$top/README.txt" <<README
RYXO $VERSION for Linux x64, build $PKG_VERSION
Source commit: $COMMIT

Extract this folder and run ./bin/ryxo. The Java runtime and the modules it needs are inside this
folder. Nothing is downloaded at any point, before, during or after the first start.

$EDITION_LINE

Requirements on the machine: a Linux x64 desktop with OpenSSL 3 (libssl.so.3 and libcrypto.so.3),
which current distributions ship. OpenSSL is not bundled: it is a system library with its own
security updates, and a copy inside this package would go stale. $GCC_BLURB

Third-party notices are in THIRD-PARTY-NOTICES.txt. $ENGINE_BLURB
README

PKGROOT="$top"
# --- BUILD.txt: the package says what it is -------------------------------------------------------------------
# Four lines, in this order, and nothing else reads them: the commit this package was built from, when it was built, the
# version and the edition. The commit is read from git at build time - the frozen commit when PKG_BASE_COMMIT is set,
# never a pasted value - and a working tree that is not clean says so on that line, because a clean sha over a dirty
# tree is worse than no sha at all. The evidence line in a verification run and the report both read these four keys.
BUILD_TS=${BUILD_TIMESTAMP:-$(date -u +%Y-%m-%dT%H:%M:%SZ)}
DIRTY=""
if [ -n "$(git status --porcelain 2>/dev/null)" ]; then DIRTY=" dirty"; fi
{
  printf 'commit=%s%s\n' "$COMMIT" "$DIRTY"
  printf 'built=%s\n' "$BUILD_TS"
  printf 'version=%s\n' "$PKG_VERSION"
  printf 'edition=%s\n' "$EDITION"
} > "$PKGROOT/BUILD.txt"
echo "   BUILD.txt: commit ${COMMIT}${DIRTY}, built $BUILD_TS, $PKG_VERSION, $EDITION"

# The same fixed mtime on every file, so the archive bytes depend on the files and not on when the cut ran.
find "$work" -exec touch -h -d "@$EPOCH" {} +
(cd "$work" && zip -qry "$NAME.zip" "$NAME")
SUM=$(sha256sum "$work/$NAME.zip" | cut -d' ' -f1)
BYTES=$(stat -c %s "$work/$NAME.zip")
JARSUM=$(sha256sum "$top/lib/ryxo.jar" | cut -d' ' -f1)
RECORD=$( [ -f "$top/build-record.json" ] && echo present || echo absent )
{
  printf '%s\nedition %s\n' "$NAME.zip" "$EDITION"
  printf 'edition in the name: %s\ncommit %s\n' "$SUFFIX_NOTE" "$COMMIT"
  [ "$HEAD_COMMIT" = "$COMMIT" ] || printf 'packaging commit %s\n' "$HEAD_COMMIT"
  printf '%s bytes\nsha256 %s\njar sha256 %s\nbuild record %s\n' "$BYTES" "$SUM" "$JARSUM" "$RECORD"
  printf 'jdk %s (compile and runtime)  source date %s\n' "$JDK_ID" "$EPOCH"
} > "$work/$NAME.txt"
mv -n "$work/$NAME.zip" "$work/$NAME.txt" "$DIST/"

# The sums file is the one list a visitor is told to check, so it has to name every package in dist/, not only the
# Windows ones: this cutter writes its own line, from the sha256 of the bytes it just moved into dist/ - the same
# number the receipt above carries, never a typed one. Existing lines are kept only while the file they name is still
# there, and this archive never gets a second line.
SUMS="$DIST/SHA256SUMS.txt"
: > "$SUMS.new"
if [ -f "$SUMS" ]; then
  while IFS= read -r line; do
    f=$(printf '%s\n' "$line" | awk '{print $2}')
    if [ -z "$f" ]; then continue; fi
    if [ "$f" = "$NAME.zip" ]; then continue; fi
    if [ ! -f "$DIST/$f" ]; then continue; fi
    printf '%s\n' "$line" >> "$SUMS.new"
  done < "$SUMS"
fi
printf '%s  %s\n' "$SUM" "$NAME.zip" >> "$SUMS.new"
mv "$SUMS.new" "$SUMS"
echo "   sums: $(grep -c . "$SUMS") line(s) in $SUMS"
cat "$DIST/$NAME.txt"
echo "Linux package cut. It has not been run by this script: run it and check it before shipping."
