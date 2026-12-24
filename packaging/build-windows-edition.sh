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
# Two commits, named separately, the same way the Linux cutter names them: PKG_BASE_COMMIT is the frozen commit the
# code is cut from, and HEAD is the packaging commit that carries this script. Unset, a cut is simply HEAD, which is
# what a plain cut from a working tree is. Set, the cut refuses unless the only thing between the two commits is under
# packaging/: a packaging commit that also carried a code change would make the receipt's frozen commit untrue, and the
# receipt is the only thing that says what was built. Both SHAs are printed, because a reader needs the pair.
HEAD_COMMIT=$(git rev-parse HEAD 2>/dev/null || echo unknown)
COMMIT=${PKG_BASE_COMMIT:-$HEAD_COMMIT}
if [ "$COMMIT" != "$HEAD_COMMIT" ]; then
  git cat-file -e "$COMMIT^{commit}" 2>/dev/null \
    || { echo "refusing to cut: PKG_BASE_COMMIT $COMMIT is not a commit in this clone" >&2; exit 1; }
  git merge-base --is-ancestor "$COMMIT" "$HEAD_COMMIT" \
    || { echo "refusing to cut: PKG_BASE_COMMIT $COMMIT is not an ancestor of HEAD ($HEAD_COMMIT)" >&2; exit 1; }
  TOUCHED=$(git diff --name-only "$COMMIT".."$HEAD_COMMIT")


  # A build-time checker is not shipped code: tools/check-edition-record.py runs during the cut and lands in no
  # package, so a change to it cannot make the receipt's frozen commit untrue. Anything else outside packaging/
  # still refuses, which is the point of the gate.
  CHECKER_TOUCHED=$(printf '%s\n' "$TOUCHED" | grep -x 'tools/check-edition-record.py' || true)
  if [ -n "$CHECKER_TOUCHED" ]; then
    echo "   note: tools/check-edition-record.py differs between $COMMIT and $HEAD_COMMIT; it is a build-time checker and ships in no package"
    TOUCHED=$(printf '%s\n' "$TOUCHED" | grep -vx 'tools/check-edition-record.py' || true)
  fi
  if printf '%s\n' "$TOUCHED" | grep -qv '^packaging/'; then
    echo "refusing to cut: $COMMIT..$HEAD_COMMIT changes files outside packaging/:" >&2
    printf '%s\n' "$TOUCHED" | grep -v '^packaging/' >&2
    exit 1
  fi
fi
# The suite must have run on the tree being cut, in one unbroken pass over the whole list. A green run over a tree
# that was edited halfway through is what produced a candidate whose record said one thing and whose package said
# another, so the tree hash the suite recorded is compared with the tree hash of the commit being cut, and the cut
# stops when they differ. Every invocation leaves a line; every line must name the same tree, carry no filter, and
# the ranges together must cover the list from 1 to its last command with no gap and no overlap.
SUITE_RECEIPT="${SUITE_RECEIPT:-.suite-trees}"
CUT_TREE=$(git rev-parse "$COMMIT^{tree}" 2>/dev/null || echo unknown)
if [ ! -f "$SUITE_RECEIPT" ]; then
  echo "refusing to cut: no suite receipt at $SUITE_RECEIPT, so nothing here says which tree the suite ran on" >&2
  exit 1
fi
SUITE_OUT=$(awk -v cut="$CUT_TREE" '
  { for (i = 1; i <= NF; i++) { split($i, kv, "="); v[kv[1]] = kv[2] } }
  {
    if (v["tree"] != cut) { printf "ERR the suite ran on tree %s and this cut is tree %s\n", v["tree"], cut; bad = 1; exit }
    if (v["filters"] != "none") { printf "ERR one invocation ran a filtered list (%s), so it is not a pass over the whole suite\n", v["filters"]; bad = 1; exit }
    if (v["failed"] != "0") { printf "ERR an invocation recorded %s failed command(s)\n", v["failed"]; bad = 1; exit }
    printf "RANGE %s %s\n", v["from"], v["to"]
  }
  END { if (bad) exit 1 }' "$SUITE_RECEIPT") || { echo "refusing to cut: $(printf '%s\n' "$SUITE_OUT" | sed -n 's/^ERR //p' | head -1)" >&2; exit 1; }
SUITE_CHECK=$(printf '%s\n' "$SUITE_OUT" | sed -n 's/^RANGE //p')
SUITE_TOTAL=$(awk '{for (i=1;i<=NF;i++){split($i,kv,"="); if (kv[1]=="total") print kv[2]}}' "$SUITE_RECEIPT" | head -1)
if ! printf '%s\n' "$SUITE_CHECK" | sort -n | awk -v total="$SUITE_TOTAL" '
    BEGIN { expect = 1 }
    { if ($1 != expect) { printf "the invocations leave a gap at line %d (next range starts at %d)\n", expect, $1 > "/dev/stderr"; exit 1 }
      if ($2 < $1) { printf "an invocation recorded an empty range\n" > "/dev/stderr"; exit 1 }
      expect = $2 + 1 }
    END { if (expect != total + 1) { printf "the invocations stop at line %d of %d\n", expect - 1, total > "/dev/stderr"; exit 1 } }'; then
  echo "refusing to cut: the suite receipt does not cover the whole command list" >&2
  exit 1
fi
echo "   suite tree: $CUT_TREE, covered by $(wc -l < "$SUITE_RECEIPT" | tr -d ' ') invocation(s) over $SUITE_TOTAL commands, none failed"

DIST="${DIST:-$ROOT/dist}"
# dist/ is gitignored, so a clean clone has none. Without this the cut runs the compile, the edition test, the
# runtime image and the stamped Setup and then fails on its last line, with nowhere to write the zip.
mkdir -p "$DIST"
# The revision in the file name is not a version: every cut gets a name of its own, so a download can always be
# traced back to the cut that made it and two cuts never share a link. PKG_REV is the only thing that changes.
PKG_REV="${PKG_REV:-1}"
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

# --- the two JDKs must be one build -----------------------------------------
# The class files come from JH's javac and the runtime image from WIN_JDK's jlink, and a cut where those two are
# different builds cannot be reproduced by anyone: measured at eb1c6e0, a 17.0.13 javac against a 17.0.21.1 jlink put
# 62 different class files and 94 different runtime files into the same package. The identity is read from each JDK's
# own release file, never typed here, and a mismatch stops the cut unless DSX_ALLOW_JDK_MISMATCH=1 asks for it with
# the warning attached.
# The Windows JDK's release file uses CRLF, so the carriage return is stripped before the two are compared; a
# trailing \r made two identical builds compare unequal.
jdk_id() { sed -n 's/^IMPLEMENTOR_VERSION="\(.*\)"/\1/p' "$1/release" 2>/dev/null | tr -d '\r' | head -1; }
JH_ID=$(jdk_id "$JH")
WIN_ID=$(jdk_id "$WIN_JDK")
[ -n "$JH_ID" ] && [ -n "$WIN_ID" ] \
  || { echo "refusing to cut: cannot read IMPLEMENTOR_VERSION from $JH/release or $WIN_JDK/release" >&2; exit 1; }
if [ "$JH_ID" != "$WIN_ID" ]; then
  echo "refusing to cut: JH is $JH_ID and WIN_JDK is $WIN_ID, and a package built by two JDK builds cannot be reproduced" >&2
  [ "${DSX_ALLOW_JDK_MISMATCH:-}" = "1" ] || exit 1
  echo "   WARNING: carrying on with two different JDKs because DSX_ALLOW_JDK_MISMATCH=1; this cut is NOT reproducible" >&2
  # The warning goes into the receipt as well: a cut that could not be reproduced must not be able to look as if it
  # could once the terminal has scrolled away.
  JDK_MISMATCH=1
fi
# The one timestamp a rebuild can agree on is the commit's own time.
EPOCH=$(git show -s --format=%ct "$COMMIT" 2>/dev/null || true)
[ -n "$EPOCH" ] || { echo "refusing to cut: cannot read the commit time of $COMMIT" >&2; exit 1; }

echo "== cutting $EDITION for windows ($JH_ID, source date $EPOCH)"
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

# --- one jar per commit, not one jar per cut --------------------------------
# jar stamps every entry with the file's mtime, so the same sources made a different jar on every cut and the receipt's
# sha256 named the cut instead of the source. Every mtime in the tree is set to the commit's own time and the jar is
# made again from the same tree with the same command build.sh used, so two cuts of one commit produce one jar.
find build/classes -exec touch -h -d "@$EPOCH" {} +
"$JH/bin/jar" --create --file build/ryxo.jar --main-class com.dsx.ui.Main -C build/classes .
# Two entries are written by jar itself rather than copied from the tree - META-INF/ and META-INF/MANIFEST.MF - and
# they carry the time the archive was made, which is the last thing that made two cuts of one commit differ (measured:
# exactly four bytes, the DOS minute field of those two entries, local and central). Every entry's DOS time is set to
# the commit's time here, so the jar is a function of its contents and nothing else.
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

# --- PresentMon -------------------------------------------------------------
# The frame-time reader the Hardware page starts, at <install>\lib\PresentMon.exe, which is the one folder
# PresentMonProvider looks in (the jar's own directory). It is not in the repository, so the pinned copy is kept
# beside the release key and every file of it is checked against packaging/windows/presentmon.pin before it is copied:
# a cut cannot ship a different build of it under that name. All three editions carry it, because frame rate is not a
# Lite-only feature, and its licence and third-party notice go into the package's notices rather than a folder of
# their own.
PM_DIR="${DSX_PRESENTMON_DIR:-$HOME/.ryxo-release/presentmon}"
PM_PIN="$ROOT/packaging/windows/presentmon.pin"
[ -f "$PM_PIN" ] || { echo "refusing to cut: no PresentMon pin at $PM_PIN" >&2; exit 1; }
while read -r want bytes name; do
  case "$want" in ''|\#*) continue ;; esac
  f="$PM_DIR/$name"
  [ -f "$f" ] || { echo "refusing to cut: no $name in $PM_DIR" >&2; exit 1; }
  got=$(sha256sum "$f" | awk '{print $1}')
  size=$(stat -c %s "$f")
  [ "$got" = "$want" ] && [ "$size" = "$bytes" ] \
    || { echo "refusing to cut: $name is $size bytes sha256 $got, and $PM_PIN pins $bytes bytes sha256 $want" >&2; exit 1; }
done < "$PM_PIN"
cp "$PM_DIR/PresentMon.exe" "$work/lib/PresentMon.exe"
# MIT asks for the notice to travel with the binary. It travels twice: in THIRD-PARTY-NOTICES.txt with the rest, and
# here beside the program, which is where someone redistributing this folder would look for it.
cp "$PM_DIR/LICENSE.txt" "$work/lib/LICENSE-PresentMon.txt"
cp "$PM_DIR/THIRD_PARTY.txt" "$work/lib/THIRD-PARTY-PresentMon.txt"
python3 - "$work/THIRD-PARTY-NOTICES.txt" "$PM_DIR" <<'PYPM'
import sys
notices, d = sys.argv[1], sys.argv[2]
lic = open(d + "/LICENSE.txt", encoding="utf-8", errors="replace").read().rstrip("\n")
third = open(d + "/THIRD_PARTY.txt", encoding="utf-8", errors="replace").read().rstrip("\n")
t = open(notices, encoding="utf-8", errors="replace").read()
marker = "--- End of notices ---"
section = ("PresentMon 2.6.1 (the frame-time reader the Hardware page starts, lib/PresentMon.exe) is distributed\n"
           "under the MIT License. Copyright (C) 2017-2024 Intel Corporation. Source and terms:\n"
           "https://github.com/GameTechDev/PresentMon/tree/v2.6.1\n\n"
           "--- PresentMon LICENSE.txt ---\n" + lic + "\n\n"
           "--- PresentMon THIRD_PARTY.txt ---\n" + third + "\n\n")
if marker in t:
    head, tail = t.split(marker, 1)
    t = head + section + marker + tail
else:
    t = t + "\n" + section
open(notices, "w", encoding="utf-8").write(t)
print("   notices: PresentMon 2.6.1 licence and third-party text added, %d bytes in THIRD-PARTY-NOTICES.txt" % len(t))
PYPM
echo "   PresentMon 2.6.1 at lib/PresentMon.exe, $(stat -c %s "$work/lib/PresentMon.exe") bytes, sha256 $(sha256sum "$work/lib/PresentMon.exe" | awk '{print $1}')"
cp "${ICO:-$ROOT/assets/brand/dsx.ico}" "$work/ryxo.ico"
cp packaging/windows/README.txt "$work/README.txt"
python3 tools/readme-edition.py "$work/README.txt" $EDITION "$PKG_VERSION"
cp packaging/windows/ryxo.bat "$work/bin/ryxo.bat"
cp packaging/windows/Ryxo.cmd "$work/Ryxo.cmd"
cp packaging/windows/launch-hidden.vbs "$work/bin/launch-hidden.vbs"
# The mode table Setup.cmd calls before it offers a menu. It is generated from install-modes.json by
# tools/gen-install-modes.py, and the Setup refuses to run without it: a package that lost it exits 2 on the
# buyer's machine before it installs anything, so it is copied here and required below.
cp packaging/windows/install-modes.cmd "$work/install-modes.cmd"

# --- the signed build record ------------------------------------------------
# Max and Infinity carry the record: it is the identity the AI side checks before it will pair, and it has to sit where
# the app looks for it. In this layout the jar is lib/ryxo.jar, so the package root is the one place every reader
# reaches: IntegrationView tries the working folder, lib/ and the root; PeerHandshake tries the settings folder, lib/
# and the root; AiAction reads the root.
#
# Lite carries the record too. The publisher cancelled the earlier Lite exception on 11 December: a Lite install cannot
# read the record itself, because its jar carries no BuildRecord class, but the record is signed at the cut, checked
# against the jar it names, and can be verified by anyone holding the pinned key.
if false; then
  :
else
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
fi

# --- the whole product, inside the one file ---------------------------------
# Every asset a page reads through BundleAssets ships in the package, in the layout the app reads it from:
# assets/renders/theme-N.jpg, assets/wallpapers/<group>/<file>, assets/video-wallpapers/<clip>.mp4 beside its poster.
# A page that reads an asset the package does not carry shows "this build carries no ..." - a real surface with
# nothing in it - so an asset that exists in the repo and has a surface ships.
# The renders are edition-appropriate: Lite 1080p, Max 2K, Infinity 4K, chosen by tools/render-set.py, which refuses
# when the edition's own set is missing or short instead of falling back to the 1080p one.
python3 tools/render-set.py --edition "$EDITION" --root "$ROOT" --stage "$work/assets/renders" || exit 1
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
# What the Setup requires of the record: Max and Infinity carry one and must find it naming their jar; Lite carries
# none, and its Setup skips the check rather than demanding a file that is not there.
# Every Windows edition carries a record and its Setup requires one that names the jar beside it. Lite used to be the
# exception; the owner cancelled that at 00:21 on 2026-12-11.
RECORD_REQUIRED=1
# The stamped Setup is a batch file whose subroutines sit among the code that runs. Five defects of one family shipped
# in it tonight - a guard that did not leave, a call whose label followed it, a print that fell into the next block -
# so the cut runs the fixer's own sweep as well as this script's lint, and refuses to stamp a script either rejects.
python3 tools/check-batch-structure.py || {
  echo "refusing to cut: Setup.cmd has a label reachable by falling out of the line above it" >&2
  exit 1
}
JAR_SHA=$(sha256sum build/ryxo.jar | awk '{print $1}')
# One installer, one source. Two copies of this file have already drifted once, and the package shipped the copy that
# was missing the mode include while the other copy was being fixed. A cut that stamps a Setup.cmd differing from the
# frozen commit refuses unless PKG_SETUP_PATCHED names the change it carries, so a divergence is a decision in the
# receipt rather than an accident in the tree.
if ! git show "$COMMIT:packaging/windows/Setup.cmd" | cmp -s - packaging/windows/Setup.cmd; then
  if [ -z "${PKG_SETUP_PATCHED:-}" ]; then
    echo "refusing to cut: packaging/windows/Setup.cmd differs from $COMMIT, and PKG_SETUP_PATCHED is not set." >&2
    echo "  Either cut from the commit that carries the change, or set PKG_SETUP_PATCHED to the reason it differs." >&2
    echo "  The file differs by:" >&2
    git diff "$COMMIT" -- packaging/windows/Setup.cmd | sed -n '1,40p' | sed 's/^/    /' >&2
    exit 1
  fi
  echo "   Setup.cmd differs from $COMMIT by a declared change: $PKG_SETUP_PATCHED"
fi
echo "   Setup.cmd source sha256 $(sha256sum packaging/windows/Setup.cmd | awk '{print $1}')"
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

for f in "$work/bin/ryxo.bat" "$work/bin/launch-hidden.vbs" "$work/Ryxo.cmd" "$work/README.txt" "$work/Setup.cmd" "$work/install-modes.cmd"; do
  python3 - "$f" <<'PY'
import sys
p = sys.argv[1]
b = open(p, 'rb').read().replace(b'\r\n', b'\n').replace(b'\n', b'\r\n')
open(p, 'wb').write(b)
PY
done

# The tree must carry everything the app needs to reach a window; a missing piece is a failed cut, not a package.
for need in bin/ryxo.bat bin/launch-hidden.vbs Ryxo.cmd Setup.cmd install-modes.cmd build-record.txt runtime/bin/java.exe runtime/bin/javaw.exe runtime/bin/server/jvm.dll \
    runtime/lib/modules lib/ryxo.jar lib/javafx-base-17.0.13-win.jar lib/javafx-graphics-17.0.13-win.jar \
    lib/javafx-controls-17.0.13-win.jar lib/javafx-media-17.0.13-win.jar lib/oshi-core-6.6.5.jar \
    lib/sqlite-jdbc-3.46.1.3.jar lib/slf4j-api-2.0.13.jar lib/jna-5.15.0.jar lib/jna-platform-5.15.0.jar \
    assets/renders/theme-1.jpg assets/renders/theme-300.jpg; do
  [ -f "$work/$need" ] || { echo "refusing to package: $need is missing from the tree" >&2; exit 1; }
done
# The record is present in every Windows edition, Lite included. The publisher cancelled the earlier Lite exception on
# 11 December: there is no edition that skips the record and no edition that refuses one.
# Two files, and both are required: the signed JSON the app reads, and the plain text beside it that the installer
# prints with `type` instead of parsing JSON in batch. A package with one and not the other has a record a person
# cannot read or an installer with nothing to print.
for rec_file in build-record.json build-record.txt; do
  [ -f "$work/$rec_file" ] || { echo "refusing to package: the signed build record $rec_file is missing from the tree" >&2; exit 1; }
done
# A record only means something where the package can check it: the classes that read it must be in the jar it ships
# beside, and its version must be the version the jar was built as. Max used to ship the record with the verifier cut.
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

# The mode table now decides what the install removes, so a table that disagrees with the tree is a package that
# prunes the wrong folders and says so on a user's screen. Two checks: the table is what install-modes.json says
# (the generator's own comparison), and every group it names is a folder this package carries, or is optional and
# named as absent in the cut log.
python3 tools/gen-install-modes.py --check || {
  echo "refusing to package: the mode table is not what install-modes.json says" >&2
  exit 1
}
while IFS='|' read -r gid gpath greq; do
  [ -n "$gid" ] || continue
  [ -n "$gpath" ] || continue
  gposix="${gpath//\\//}"
  if [ -d "$work/$gposix" ]; then
    echo "   mode group $gid -> $gposix present"
  elif [ "$greq" = "1" ]; then
    echo "refusing to package: the mode table names group $gid at $gposix, it is required, and the tree has no such folder" >&2
    exit 1
  else
    echo "   mode group $gid -> $gposix absent in this edition (optional)"
  fi
done < <(python3 - <<'PYGEN'
import re
t = open("packaging/windows/install-modes.cmd", encoding="utf-8").read()
paths = dict(re.findall(r'set "GROUP_([A-Z0-9_]+)_PATH=([^"]*)"', t))
req = dict(re.findall(r'set "GROUP_([A-Z0-9_]+)_REQUIRED=([^"]*)"', t))
for gid in sorted(paths):
    print("%s|%s|%s" % (gid.lower(), paths[gid], req.get(gid, "0")))
PYGEN
)

# The asset copy above rebuilds the tree, so the record is signed into the finished tree immediately before the zip:
# signing earlier put it in a tree that the copy then replaced, which is how a package shipped without one.
KEY="${RYXO_RELEASE_KEY:-$HOME/.ryxo-release/desktop-release-ed25519.key}"
CERT="${RYXO_RELEASE_CERT:-$HOME/.ryxo-release/desktop-release-ed25519.der}"
for f in "$KEY" "$CERT"; do
  [ -f "$f" ] || { echo "refusing to cut $EDITION: no release key or certificate at $f" >&2; exit 1; }
done
OUT="$work/build-record.json" bash tools/make-build-record.sh "$work/lib/ryxo.jar" "$EDITION" "$VERSION" "$COMMIT" "$KEY" "$CERT" >/dev/null
for rec_file in build-record.json build-record.txt; do
  [ -f "$work/$rec_file" ] || { echo "refusing to package: $rec_file could not be written into the finished tree" >&2; exit 1; }
done
echo "   build record signed into the finished tree, edition $EDITION"

# A class an edition does not carry must not be named by a class it does. A reference to a missing class is not a
# warning at cut time: it is a NoClassDefFoundError on a buyer's machine the first time the referencing class loads,
# and the link work depends on exactly this - Lite has no BuildRecord and no SelfCheck, so the bridge reads the record
# as JSON and takes the running folder from its own code source. This proves it on the built jar rather than trusting
# the source, and it refuses the cut rather than describing it.
if [ "$EDITION" = "lite" ]; then
  JARX=/tmp/ryxo-lite-jar-check
  rm -rf "$JARX"; mkdir -p "$JARX"
  (cd "$JARX" && unzip -q "$work/lib/ryxo.jar")
  for cls in com/dsx/integration/BuildRecord com/dsx/integration/SelfCheck com/dsx/tools/SelfCheck; do
    if [ -f "$JARX/$cls.class" ]; then
      echo "   lite carries $cls, so a reference to it is not a missing class"
      continue
    fi
    hits=$(grep -rl --include='*.class' -F "$cls" "$JARX" | sed "s|$JARX/||" | head -5 || true)
    if [ -n "$hits" ]; then
      echo "refusing to cut: Lite does not carry $cls and these classes reference it: $hits" >&2
      rm -rf "$JARX"
      exit 1
    fi
    echo "   lite: $cls is not in the jar and no class in it references it"
  done
  rm -rf "$JARX"
elif [ "$EDITION" = "max" ]; then
  # Max carries the record check and removes the bridge, so the classes it must have are the record's and the classes
  # it must not call are the bridge's.
  JARX=/tmp/ryxo-jar-check
  rm -rf "$JARX"; mkdir -p "$JARX"
  (cd "$JARX" && unzip -q "$work/lib/ryxo.jar")
  for cls in com/dsx/integration/BuildRecord com/dsx/integration/SelfCheck; do
    if [ -f "$JARX/$cls.class" ]; then
      echo "   max carries $cls"
    else
      echo "refusing to cut: max carries the record check but $cls is not in the jar" >&2
      rm -rf "$JARX"
      exit 1
    fi
  done
  callers=$(grep -rlE --include='*.class' 'com/dsx/integration/DesktopBridge|com\.dsx\.integration\.DesktopBridge' "$JARX" | sed "s|$JARX/||" | grep -v '^com/dsx/integration/' | head -5 || true)
  echo "   max: the bridge is called from outside the integration package by: ${callers:-nothing}"
  rm -rf "$JARX"
else
  # The other side of the same check. An edition that carries the link must carry both halves of it in the jar: the
  # bridge that writes and reads ryxo-link.json, and the view that shows what arrived. Proving the classes are there
  # is the only thing a cut can prove; whether the card draws is the runner's question.
  JARX=/tmp/ryxo-jar-check
  rm -rf "$JARX"; mkdir -p "$JARX"
  (cd "$JARX" && unzip -q "$work/lib/ryxo.jar")
  # The startup write is the point of the link: the file has to exist before any window, so the AI side can find
  # Desktop without a person pressing anything here first. A jar that carries the bridge and the view but nothing
  # outside the integration package that calls it has the classes and not the behaviour, so the caller is required
  # too, and named in the cut log.
  callers=$(grep -rlE --include='*.class' 'com/dsx/integration/DesktopBridge|com\.dsx\.integration\.DesktopBridge' "$JARX" | sed "s|$JARX/||" | grep -v '^com/dsx/integration/' | head -5 || true)
  if [ -z "$callers" ]; then
    echo "refusing to cut: $EDITION carries the bridge but no class outside com/dsx/integration calls it, so nothing writes the link file at startup" >&2
    rm -rf "$JARX"
    exit 1
  fi
  echo "   $EDITION: the bridge is called from outside the integration package by: $callers"
  # Two strings the link depends on, checked in the built jar because a source file that says the right thing and a
  # class that does not is the difference between a link that finds the other app and one that reports it missing.
  # The two halves were looking in different folders and each said "not installed"; the search list now covers both
  # application data folders under every spelling, and the sidebar lays its items out in a two-column grid so all of
  # them are inside the window at 1080p.
  for want in "RYXO AI" "APPDATA" "LOCALAPPDATA" "nav-grid" "TilePane"; do
    if grep -rq --include='*.class' -F "$want" "$JARX"; then
      echo "   $EDITION jar carries the string [$want]"
    else
      echo "refusing to cut: $EDITION jar carries no [$want], which this build's link and sidebar depend on" >&2
      rm -rf "$JARX"
      exit 1
    fi
  done
  for cls in com/dsx/integration/DesktopBridge com/dsx/ui/views/IntegrationView com/dsx/integration/BuildRecord com/dsx/integration/SelfCheck; do
    if [ -f "$JARX/$cls.class" ]; then
      echo "   $EDITION carries $cls"
    else
      echo "refusing to cut: $EDITION carries the link but $cls is not in the jar" >&2
      rm -rf "$JARX"
      exit 1
    fi
  done
  rm -rf "$JARX"
fi

PKGROOT="$work"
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

out="$DIST/$NAME.zip"
rm -f "$out"
# The same fixed mtime on every file, so the archive bytes depend on the files and not on when the cut ran.
find "$work" -exec touch -h -d "@$EPOCH" {} +
(cd "$work" && zip -qr "$out" .)
# The artifact is what ships, so the artifact is what is checked: a record that sat in the tree and did not make it
# into the zip is the same defect as one that was never signed. This refuses the zip, not the tree.
unzip -l "$out" > /tmp/ryxo-zip-list.txt 2>/dev/null || { echo "refusing to publish: $NAME.zip cannot be listed" >&2; rm -f "$out"; exit 1; }
for rec_file in build-record.json build-record.txt; do
  grep -q " $rec_file\$" /tmp/ryxo-zip-list.txt || {
    echo "refusing to publish: $NAME.zip carries no $rec_file" >&2
    rm -f "$out"
    exit 1
  }
done
rm -f /tmp/ryxo-zip-list.txt
size=$(stat -c %s "$out")
sha=$(sha256sum "$out" | awk '{print $1}')
{
  echo "$NAME.zip  $size bytes  sha256 $sha  commit $COMMIT  $(date -u +%Y-%m-%dT%H:%M:%SZ)"
  [ "$HEAD_COMMIT" = "$COMMIT" ] || echo "packaging commit $HEAD_COMMIT"
  if [ "${JDK_MISMATCH:-0}" = "1" ]; then
    echo "NOT REPRODUCIBLE: cut with two JDK builds (JH $JH_ID, WIN_JDK $WIN_ID) under DSX_ALLOW_JDK_MISMATCH=1"
  else
    echo "jdk $JH_ID (JH and WIN_JDK)  source date $EPOCH  jar sha256 $(sha256sum "$work/lib/ryxo.jar" | awk '{print $1}')"
  fi
  # Which installer this package carries, in the artifact rather than in a report: the stamped Setup.cmd and the mode
  # table it reads. Two copies of the installer drifted once and the package shipped the wrong one, and this line is
  # what makes that answerable from the file itself.
  echo "setup sha256 $(sha256sum "$work/Setup.cmd" | awk '{print $1}')  install-modes.cmd sha256 $(sha256sum "$work/install-modes.cmd" | awk '{print $1}')"
} | tee "$DIST/$NAME.txt"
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
