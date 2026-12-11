#!/usr/bin/env bash
# Cuts one edition for Windows and packages it.
#
# The edition is cut exactly as build-edition.sh cuts it for Linux: the same master list, the same
# EXCLUDE patterns, the edition baked into the jar, and the app's own edition test must pass before
# anything is packaged. The Windows runtime is linked here from the Windows JDK's jmods with jlink,
# which assembles an image without running any target code, so the runtime holds the real Windows
# binaries. The archive carries the app, that runtime, the Windows JavaFX modules, the launchers and
# the notices and every asset a page reads: the whole product in one file. Nothing is fetched at
# install time, because the publisher ruled out a download during installation: one file per
# edition, installable with no network at all. Setup.cmd inside the archive installs it.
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
COMMIT=$(git rev-parse HEAD 2>/dev/null || echo unknown)
DIST="$ROOT/dist"
# dist/ is gitignored, so a clean clone has none. Without this the cut runs the compile, the edition test, the
# runtime image and the stamped Setup and then fails on its last line, with nowhere to write the zip.
mkdir -p "$DIST"
# The revision in the file name is not a version: every cut gets a name of its own, so a download can always be
# traced back to the cut that made it and two cuts never share a link. PKG_REV is the only thing that changes.
# The default is the build this tree is frozen at, so a cut made without PKG_REV in the environment still names the
# build it came from instead of falling back to 1. It is a marker, not a version: app/version.txt is unchanged, and a
# cut that passes PKG_REV in the environment still overrides this.
PKG_REV="${PKG_REV:-96}"
# The version is read, never typed here. com/dsx/core/AppVersion.VERSION is the one place this build's version is
# written down: the window, the installer name, the build record and the audit tag all read it. A cut carrying its own
# literal could name a package one version while the record inside it said another, which is exactly the drift this
# removes.
APP_VERSION=$(tr -d '\n' < app/version.txt)
[ -n "$APP_VERSION" ] || { echo "refusing to cut: app/version.txt names no version" >&2; exit 1; }
PKG_VERSION="$APP_VERSION-$EDITION.$PKG_REV"
# The record carries the same version, and the jar check below proves the generated AppVersion.class agrees with it.
VERSION=${APP_VERSION%%-*}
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
# The jar has to carry the version this cut is naming, and the constant is compiled into the class, so the class file is
# asked rather than trusted. A jar whose AppVersion says something else would ship a package named one version.
unzip -p build/ryxo.jar com/dsx/core/AppVersion.class | grep -aq "$APP_VERSION" \
  || { echo "refusing to package: the jar's AppVersion.class does not carry $APP_VERSION" >&2; exit 1; }
echo "   jar carries version: $APP_VERSION"
# The gate the reviewer asked for, run on the jar this cut just made rather than on the source: whatever the exclusion
# rule is today, a jar that fails it never becomes a package.
python3 tools/jar-exclusions.py --check build/ryxo.jar > /tmp/jar-gate-win-$EDITION.log 2>&1 \
  || { echo "refusing to package: the jar carries a class the exclusion rule forbids, see /tmp/jar-gate-win-$EDITION.log" >&2; cat /tmp/jar-gate-win-$EDITION.log >&2; exit 1; }
tail -1 /tmp/jar-gate-win-$EDITION.log | sed 's/^/   /'

"$JH/bin/java" -cp "build/classes:build/test-classes:$(ls "$JFX"/javafx-*-17.0.13-*.jar | tr '\n' ':')$(ls "$LIBS"/*.jar | tr '\n' ':')" com.dsx.tools.EditionTest >/tmp/edition-win-$EDITION.log 2>&1 \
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
# media is required too: shipped code (the sound packs and the desktop layer) imports javafx.scene.media, so a tree
# without it would stop with NoClassDefFoundError the first time either loads.
cp "$JFX"/javafx-base-17.0.13-win.jar "$JFX"/javafx-graphics-17.0.13-win.jar \
   "$JFX"/javafx-controls-17.0.13-win.jar "$JFX"/javafx-media-17.0.13-win.jar "$work/lib/"
cp THIRD-PARTY-NOTICES.txt "$work/"
cp "${ICO:-$ROOT/assets/brand/dsx.ico}" "$work/ryxo.ico"
cp packaging/windows/README.txt "$work/README.txt"
python3 tools/readme-edition.py "$work/README.txt" $EDITION "$PKG_VERSION"
cp packaging/windows/ryxo.bat "$work/bin/ryxo.bat"
cp packaging/windows/Ryxo.cmd "$work/Ryxo.cmd"
cp packaging/windows/launch-hidden.vbs "$work/bin/launch-hidden.vbs"

# --- the signed build record ------------------------------------------------
# Max and Infinity carry the record: it is the identity the AI side checks before it will pair, and it has to sit where
# the app looks for it. In this layout the jar is lib/ryxo.jar, so the package root is the one place every reader
# reaches: IntegrationView tries the working folder, lib/ and the root; PeerHandshake tries the settings folder, lib/
# and the root; AiAction reads the root.
#
# Every Windows edition carries the record, Lite included. Lite used to be the exception: its jar has no BuildRecord
# class, so nothing in a Lite install could read one and the record was left out. The owner overruled that at 00:21 on
# 2026-12-11 - "a build record in every Windows package, Lite included" - and the earlier Lite decision is cancelled.
# Lite's jar still has no reader (that cut stands), so its record is checked against the jar here, at the cut, and by
# whoever reads the package; it is not an unchecked claim, because the check below is what puts it there or refuses.
KEY="${RYXO_RELEASE_KEY:-$HOME/.ryxo-release/desktop-release-ed25519.key}"
CERT="${RYXO_RELEASE_CERT:-$HOME/.ryxo-release/desktop-release-ed25519.der}"
for f in "$KEY" "$CERT"; do
  [ -f "$f" ] || {
    echo "refusing to cut $EDITION: no release key or certificate at $f, and a package without a build record cannot present an identity" >&2
    exit 1
  }
done
OUT="$work/build-record.json" bash tools/make-build-record.sh "$work/lib/ryxo.jar" "$EDITION" "$VERSION" "$COMMIT" "$KEY" "$CERT"
echo "   build record signed into the package root, edition $EDITION, commit $COMMIT"
# A record that does not verify against the key this build pins is not a package: it looks signed and the AI side
# refuses it, which is worse than a cut that never happened. The pin is read out of the build's own source, so the
# check is against the constant that ships, never against a fingerprint this script was told to expect. Both pin
# forms count: a bare SubjectPublicKeyInfo in OFFICIAL, and a certificate fingerprint in OFFICIAL_CERT_FINGERPRINTS.
REC_JAR_SHA=$(sha256sum "$work/lib/ryxo.jar" | awk '{print $1}')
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
python3 "$REC_CHECK" "$work/build-record.json" "$REC_KEYS" "$EDITION" "$VERSION" "$COMMIT" "$REC_JAR_SHA" || {
  echo "refusing to cut $EDITION: the signed build record does not verify against the fingerprint this build pins" >&2
  exit 1
}

# --- the whole product, inside the one file ---------------------------------
# Every asset a page reads through BundleAssets ships in the package, in the layout the app reads it from:
# assets/renders/theme-N.jpg, assets/wallpapers/<group>/<file>, assets/video-wallpapers/<clip>.mp4 beside its poster.
# A page that reads an asset the package does not carry shows "this build carries no ..." - a real surface with
# nothing in it - so an asset that exists in the repo and has a surface ships.
# The renders are edition-appropriate: Lite 1080p, Max 2K, Infinity 4K, chosen by tools/render-set.py, which refuses
# when the edition's own set is missing or short instead of falling back to the 1080p one.
RENDERS=$(python3 tools/render-set.py --edition "$EDITION" --root "$ROOT") || exit 1
mkdir -p "$work/assets/renders"
cp "$RENDERS"/*.jpg "$work/assets/renders/"
if [ -d assets/wallpapers-4k ]; then
  mkdir -p "$work/assets/wallpapers/4K wallpapers"
  cp assets/wallpapers-4k/*.jpg "$work/assets/wallpapers/4K wallpapers/"
fi
case "$EDITION" in
  lite) ;;
  *) if [ -d assets/video-wallpapers ]; then
       mkdir -p "$work/assets/video-wallpapers"
       cp assets/video-wallpapers/*.mp4 assets/video-wallpapers/*.jpg "$work/assets/video-wallpapers/"
     fi ;;
esac
if [ -d assets/cursors ]; then mkdir -p "$work/assets/cursors"; cp -r assets/cursors/. "$work/assets/cursors/"; fi
if [ -d assets/sounds ]; then mkdir -p "$work/assets/sounds"; cp -r assets/sounds/. "$work/assets/sounds/"; fi
# the Theme engine library captures: one whole-window screenshot per skin that has one, read at runtime through
# BundleAssets from the package's own assets folder, the same way renders, wallpapers and sounds are
if [ -d assets/skins ]; then mkdir -p "$work/assets/skins"; cp assets/skins/*.jpg "$work/assets/skins/"; fi
echo "   assets: $(find "$work/assets" -type f | wc -l) files, $(du -sb "$work/assets" | cut -f1) bytes"

# --- the local engine -------------------------------------------------------
# Infinity is the edition that carries a model; Lite and Max carry none at all. The file is the one the record
# names, copied whole, and the Setup verifies it by size and by sha256 after the copy, so a truncated engine is
# refused instead of installed. The three values stay empty for the editions with no engine, and the Setup skips
# every engine check when they are empty rather than passing it by accident.
ENGINE_FILE=""; ENGINE_SHA=""; ENGINE_BYTES=""; ENGINE_POSIX=""; ENGINE_RUNTIME=""
ENGINE_MANIFEST=""
if [ "$EDITION" = "infinity" ]; then
  ENGINE_SRC="$ROOT/assets/ai-engines/qwen2.5-0.5b-instruct-q5_k_m.gguf"
  [ -f "$ENGINE_SRC" ] || { echo "refusing to cut infinity: no engine at $ENGINE_SRC" >&2; exit 1; }
  # The model must be the one the docs record, byte for byte, or the cut stops here. Setup verifies the engine against
  # the hash stamped into it, so without this check a wrong or truncated file is stamped with its own hash, installs
  # cleanly and ships a model nobody chose.
  ENGINE_DOC="$ROOT/docs/AI-ENGINES.md"
  ENGINE_NAME=$(basename "$ENGINE_SRC")
  ENGINE_WANT_SHA=$(awk -v n="$ENGINE_NAME" '$1=="File:" && $2==n {f=1; next} f && $1=="SHA-256:" {print $2; exit}' "$ENGINE_DOC" 2>/dev/null || true)
  ENGINE_WANT_BYTES=$(awk -v n="$ENGINE_NAME" '$1=="File:" && $2==n {f=1; next} f && $1=="Size:" {print $2; exit}' "$ENGINE_DOC" 2>/dev/null | tr -d ',' || true)
  if [ -z "$ENGINE_WANT_SHA" ] || [ -z "$ENGINE_WANT_BYTES" ]; then
    echo "refusing to cut infinity: $ENGINE_DOC records no size and SHA-256 for $ENGINE_NAME" >&2
    exit 1
  fi
  ENGINE_GOT_SHA=$(sha256sum "$ENGINE_SRC" | awk '{print $1}')
  ENGINE_GOT_BYTES=$(stat -c %s "$ENGINE_SRC")
  if [ "$ENGINE_GOT_SHA" != "$ENGINE_WANT_SHA" ] || [ "$ENGINE_GOT_BYTES" != "$ENGINE_WANT_BYTES" ]; then
    echo "refusing to cut infinity: the engine at $ENGINE_SRC is $ENGINE_GOT_BYTES bytes sha256 $ENGINE_GOT_SHA, and $ENGINE_DOC records $ENGINE_WANT_BYTES bytes sha256 $ENGINE_WANT_SHA" >&2
    exit 1
  fi
  echo "   engine matches $ENGINE_DOC: $ENGINE_WANT_BYTES bytes, sha256 $ENGINE_WANT_SHA"
  mkdir -p "$work/ai/engine"
  cp "$ENGINE_SRC" "$work/ai/engine/"
  ENGINE_POSIX='ai/engine/qwen2.5-0.5b-instruct-q5_k_m.gguf'
  ENGINE_FILE='ai\engine\qwen2.5-0.5b-instruct-q5_k_m.gguf'
  ENGINE_SHA=$(sha256sum "$ENGINE_SRC" | awk '{print $1}')
  ENGINE_BYTES=$(stat -c %s "$ENGINE_SRC")
  echo "   engine: $ENGINE_FILE, $ENGINE_BYTES bytes, sha256 $ENGINE_SHA"
  # The program that runs the model. It lives in ai/engine/bin beside the weights because llama.cpp loads its DLLs
  # from its own folder on Windows, and the app looks for it exactly there (AiPaths.runtimeProgram). It is not in the
  # repository: a release build takes it from a llama.cpp Windows CPU build, unpacked outside the tree, and refuses
  # to cut an edition whose assistant could not answer rather than shipping one that cannot.
  RUNTIME_SRC="${DSX_AI_RUNTIME:-$HOME/.ryxo-release/ai-bin/bin}"
  [ -f "$RUNTIME_SRC/llama-cli.exe" ] || {
    echo "refusing to cut infinity: no llama-cli.exe in $RUNTIME_SRC (set DSX_AI_RUNTIME to the folder that holds it)" >&2
    exit 1
  }
  mkdir -p "$work/ai/engine/bin"
  cp "$RUNTIME_SRC"/* "$work/ai/engine/bin/"
  ENGINE_RUNTIME=1
  # One line per file for the Setup: the size and the sha256 of every program file, checked before and after the copy.
  # The list is made from what was actually copied, never typed, so it cannot drift from the package.
  ENGINE_MANIFEST="$(mktemp)"
  : > "$ENGINE_MANIFEST"
  ( cd "$work" && find ai/engine/bin -type f | LC_ALL=C sort ) | while IFS= read -r rel; do
    win="$(printf '%s' "$rel" | tr '/' '\\')"
    bytes="$(stat -c %s "$work/$rel")"
    sha="$(sha256sum "$work/$rel" | awk '{print $1}')"
    {
      printf 'if not "%%RT_RC%%"=="0" goto :check_runtime_done\n'
      printf 'set "RT_CUR=%s"\n' "$win"
      printf 'if not exist "%%RT_ROOT%%\\%s" set "RT_RC=1"\n' "$win"
      printf 'if not "%%RT_RC%%"=="0" goto :check_runtime_done\n'
      printf 'for %%%%f in ("%%RT_ROOT%%\\%s") do if not "%%%%~zf"=="%s" set "RT_RC=1"\n' "$win" "$bytes"
      printf 'if not "%%RT_RC%%"=="0" goto :check_runtime_done\n'
      printf 'call :hash_matches "%%RT_ROOT%%\\%s" "%s"\n' "$win" "$sha"
      printf 'set "RT_HASH=%%ERRORLEVEL%%"\n'
      printf 'if not "%%RT_HASH%%"=="0" set "RT_RC=%%RT_HASH%%"\n'
    } >> "$ENGINE_MANIFEST"
  done
  echo "   runtime: $(find "$work/ai/engine/bin" -type f | wc -l) file(s), $(du -sb "$work/ai/engine/bin" | cut -f1) bytes, sha256 listed per file"
fi

# --- the Setup the buyer runs -----------------------------------------------
# Stamped here, from the jar that is actually in the package: the edition name, the version, this cut's own name and
# the jar's checksum, so a folder that lost or damaged a file is refused instead of installed. Setup.cmd makes no
# network call of any kind, and a literal placeholder left in it is a failed cut.
case "$EDITION" in lite) EDNAME=Lite ;; max) EDNAME=Max ;; *) EDNAME=Infinity ;; esac
# Every Windows edition carries a record and its Setup requires one that names the jar beside it. Lite used to be the
# exception; the owner cancelled that at 00:21 on 2026-12-11.
RECORD_REQUIRED=1
# The stamped Setup is a batch file whose subroutines sit among the code that runs. Five defects of one family shipped
# in it tonight - a guard that did not leave, a call whose label followed it, a print that fell into the next block -
# so the cut refuses to stamp a script in which any called label can be reached by falling out of the line above it.
python3 tools/check-batch-structure.py || {
  echo "refusing to cut: Setup.cmd has a label reachable by falling out of the line above it" >&2
  exit 1
}
JAR_SHA=$(sha256sum build/ryxo.jar | awk '{print $1}')
sed -e "s|__EDITION__|$EDNAME|g" -e "s|__VERSION__|$APP_VERSION|g" \
    -e "s|__BUILD__|$PKG_VERSION|g" -e "s|__JAR_SHA__|$JAR_SHA|g" \
    -e "s|__RECORD_REQUIRED__|$RECORD_REQUIRED|g" \
    packaging/windows/Setup.cmd > "$work/Setup.cmd"
python3 - "$work/Setup.cmd" "$ENGINE_FILE" "$ENGINE_SHA" "$ENGINE_BYTES" "$ENGINE_RUNTIME" "$ENGINE_MANIFEST" <<'PYSTAMP'
import os, sys
p, f, sha, size, runtime, manifest = sys.argv[1:7]
t = open(p, newline='').read()
t = t.replace('__ENGINE_FILE__', f).replace('__ENGINE_SHA__', sha).replace('__ENGINE_BYTES__', size)
t = t.replace('__ENGINE_RUNTIME__', runtime)
lines = ''
if manifest and os.path.exists(manifest):
    lines = open(manifest, newline='').read().rstrip('\n')
if not lines:
    lines = 'rem this edition carries no runtime program'
t = t.replace('rem __ENGINE_RUNTIME_MANIFEST__', lines)
open(p, 'w', newline='').write(t)
PYSTAMP
if grep -n '__[A-Z][A-Z_]*__' "$work/Setup.cmd"; then
  echo "refusing to package: an unstamped placeholder is left in Setup.cmd" >&2
  exit 1
fi
echo "   Setup.cmd stamped for $EDNAME $APP_VERSION ($PKG_VERSION), jar sha256 $JAR_SHA"
# A caller's environment must not change what the Setup does. The checksum is made by certutil.exe and the shortcut by
# wscript.exe, both plain programs in System32; a cmdlet or a module would make the answer depend on PSModulePath, which
# is how a clean run failed once. A shipped Setup that reaches for PowerShell is a failed cut.
grep -v '^rem' "$work/Setup.cmd" > /tmp/ryxo-setup-norems.txt || true
if grep -qiE 'powershell|get-filehash|get-childitem|new-object|invoke-' /tmp/ryxo-setup-norems.txt; then
  rm -f /tmp/ryxo-setup-norems.txt
  echo "refusing to package: Setup.cmd calls PowerShell or a cmdlet, which a caller's environment can break" >&2
  exit 1
fi
rm -f /tmp/ryxo-setup-norems.txt
# Three guards, each the durable form of a defect that actually shipped. A variable used but never set expands to
# nothing: the .7 Setup printed its destination correctly and handed an empty one to the copy, because one line read
# %STAGE_DIR% and the copy read %STAGE%. A count taken from a directory listing: three versions of step 3 judged a
# good copy by a number and were wrong. A value read in the same block that set it: %VAR% there is expanded when the
# block is parsed, before it runs. All three lived inside the PowerShell branch above until the .10 cut, so they only
# ran when PowerShell had already been found - which is how the .7 Setup used %STAGE% and was packaged anyway.
if ! python3 packaging/setup-lint.py "$work/Setup.cmd"; then
  exit 1
fi

for f in "$work/bin/ryxo.bat" "$work/bin/launch-hidden.vbs" "$work/Ryxo.cmd" "$work/README.txt" "$work/Setup.cmd"; do
  python3 - "$f" <<'PY'
import sys
p = sys.argv[1]
b = open(p, 'rb').read().replace(b'\r\n', b'\n').replace(b'\n', b'\r\n')
open(p, 'wb').write(b)
PY
done

# The tree must carry everything the app needs to reach a window; a missing piece is a failed cut, not a package.
for need in bin/ryxo.bat bin/launch-hidden.vbs Ryxo.cmd Setup.cmd runtime/bin/java.exe runtime/bin/javaw.exe runtime/bin/server/jvm.dll \
    runtime/lib/modules lib/ryxo.jar lib/javafx-base-17.0.13-win.jar lib/javafx-graphics-17.0.13-win.jar \
    lib/javafx-controls-17.0.13-win.jar lib/javafx-media-17.0.13-win.jar lib/oshi-core-6.6.5.jar \
    lib/sqlite-jdbc-3.46.1.3.jar lib/slf4j-api-2.0.13.jar lib/jna-5.15.0.jar lib/jna-platform-5.15.0.jar \
    assets/renders/theme-1.jpg assets/renders/theme-300.jpg; do
  [ -f "$work/$need" ] || { echo "refusing to package: $need is missing from the tree" >&2; exit 1; }
done
# The record is present in every Windows edition. There is no edition that skips it and no edition that refuses it,
# because the rule is about the product, not about one cut: every Windows package carries one.
[ -f "$work/build-record.json" ] || { echo "refusing to package: the signed build record is missing from the tree" >&2; exit 1; }
# A record only means something where the package can check it: the classes that read it must be in the jar it ships
# beside, and its version must be the version the jar was built as. Max used to ship the record with the verifier cut.
# Lite's jar carries no BuildRecord class (that cut stands), so the record is checked against the jar rather than by
# the app; Max and Infinity must still carry the classes that read it.
if [ "$EDITION" = "lite" ]; then
  python3 tools/check-edition-record.py --jar "$work/lib/ryxo.jar" --edition "$EDITION" \
    --record "$work/build-record.json" || exit 1
else
  python3 tools/check-edition-record.py --jar "$work/lib/ryxo.jar" --edition "$EDITION" --require-verifier \
    --record "$work/build-record.json" || exit 1
fi
if [ "$EDITION" = "infinity" ]; then
  [ -f "$work/$ENGINE_POSIX" ] || { echo "refusing to package: the engine is missing from the tree" >&2; exit 1; }
  [ "$(stat -c %s "$work/$ENGINE_POSIX")" = "$ENGINE_BYTES" ] || { echo "refusing to package: the engine in the tree is the wrong size" >&2; exit 1; }
  echo "   engine in the tree: $(stat -c %s "$work/$ENGINE_POSIX") bytes"
fi
echo "   tree complete: runtime image, JavaFX incl. media, JNA and platform 5.15.0, oshi, sqlite, slf4j"

out="$DIST/$NAME.zip"
rm -f "$out"
(cd "$work" && zip -qr "$out" .)
# The artifact is the thing that ships, so the artifact is what is checked: a record that sat in the tree and did not
# make it into the zip is the same defect as one that was never signed. This arm is why the Lite package could not be
# published without a record again - it refuses the zip, not the tree.
for rec_file in build-record.json build-record.txt; do
  unzip -l "$out" | grep -q " $rec_file$" || {
    echo "refusing to publish: $NAME.zip carries no $rec_file" >&2
    rm -f "$out"
    exit 1
  }
done
size=$(stat -c %s "$out")
sha=$(sha256sum "$out" | awk '{print $1}')
echo "$NAME.zip  $size bytes  sha256 $sha  commit $COMMIT  $(date -u +%Y-%m-%dT%H:%M:%SZ)" | tee "$DIST/$NAME.txt"
# The checksum file carries this version and no other. It used to keep every name it had ever written, so it
# listed files from earlier cuts that nobody could download, and the download page would have carried those
# names and those checksums as if they were real.
VERSION_BASE="${PKG_VERSION%%-*}"
grep -E "^[0-9a-f]{64}  ryxo-$VERSION_BASE-[^ ]+$" "$DIST/SHA256SUMS.txt" 2>/dev/null > "$DIST/SHA256SUMS.tmp" || true
grep -v "  $NAME.zip$" "$DIST/SHA256SUMS.tmp" > "$DIST/SHA256SUMS.keep" || true
# Drop any line whose file is not in dist: a cleaned dist must not leave a checksum behind for a name nobody can
# download, and a stale line used to stop the cut here after the package had already been built.
while read -r sum name; do
  [ -n "$name" ] || continue
  [ -f "$DIST/$name" ] || continue
  echo "$sum  $name"
done < "$DIST/SHA256SUMS.keep" > "$DIST/SHA256SUMS.live"
{ cat "$DIST/SHA256SUMS.live"; echo "$sha  $NAME.zip"; } > "$DIST/SHA256SUMS.txt"
rm -f "$DIST/SHA256SUMS.live"
rm -f "$DIST/SHA256SUMS.tmp" "$DIST/SHA256SUMS.keep"
# Every line must name a file that is really in dist: a checksum for a name nobody can download is worse than none.
while read -r sum name; do
  [ -n "$name" ] || continue
  [ -f "$DIST/$name" ] || { echo "refusing to write checksums: $name is not in $DIST" >&2; exit 1; }
done < "$DIST/SHA256SUMS.txt"
echo "Windows package built. It has not been run: there is no Windows machine here."
