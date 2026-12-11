#!/usr/bin/env bash
# Signs the desktop build record that the AI side verifies before it will grant Full.
#
# The record is one line of JSON over exactly five fields, signed with the release key kept outside this repository,
# and carrying the public certificate so the AI side can check the signature and compare its fingerprint against the
# one pinned in its own build. Nothing here claims public trust: the trust is the pinned fingerprint.
#
# The signature follows the key, the way BuildRecord.signatureAlgorithm does on the reading side: an Ed25519 key signs
# Ed25519 over the body's bytes, an RSA key signs SHA256withRSA. The release key is Ed25519; the RSA pair is kept as a
# documented fallback and still produces a record that verifies.
#
# Usage: tools/make-build-record.sh <jar> <edition> <version> <commit> [key] [cert]
set -euo pipefail
cd "$(dirname "$0")/.."
JAR="${1:?usage: make-build-record.sh <jar> <edition> <version> <commit> [key] [cert]}"
EDITION="${2:?edition}"
VERSION="${3:?version}"
COMMIT="${4:?commit}"
KEY="${5:-$HOME/.ryxo-release/desktop-release-ed25519.key}"
# The full sha, not the short one: a short sha is ambiguous and cannot be checked out, so a record carrying one names
# a build nobody can reproduce.
case "$COMMIT" in
  [0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f]) ;;
  *) echo "refusing to sign a record with a commit that is not the full 40-hex sha: $COMMIT" >&2; exit 1 ;;
esac
CERT="${6:-$HOME/.ryxo-release/desktop-release-ed25519.der}"
OUT="${OUT:-dist/build-record-$EDITION.json}"

[ -f "$JAR" ] || { echo "no such jar: $JAR" >&2; exit 1; }
[ -f "$KEY" ] || { echo "no release key at $KEY" >&2; exit 1; }
[ -f "$CERT" ] || { echo "no certificate at $CERT" >&2; exit 1; }

JAR_SHA=$(sha256sum "$JAR" | cut -d' ' -f1)
BODY=$(printf '{"product":"RYXO Desktop","edition":"%s","version":"%s","source_commit":"%s","jar_sha256":"%s"}' \
        "$EDITION" "$VERSION" "$COMMIT" "$JAR_SHA")
TMP=$(mktemp)
printf '%s' "$BODY" > "$TMP"
# Ed25519 signs the message itself; there is no digest step, and asking openssl for one fails outright.
if openssl pkey -in "$KEY" -noout -text 2>/dev/null | head -1 | grep -qi 'ed25519'; then
  SIG=$(openssl pkeyutl -sign -rawin -inkey "$KEY" -in "$TMP" | base64 -w0)
  ALG=Ed25519
else
  SIG=$(openssl dgst -sha256 -sign "$KEY" -out /dev/stdout "$TMP" | base64 -w0)
  ALG=SHA256withRSA
fi
PUB=$(base64 -w0 "$CERT")
rm -f "$TMP"
mkdir -p "$(dirname "$OUT")"
printf '{"product":"RYXO Desktop","edition":"%s","version":"%s","source_commit":"%s","jar_sha256":"%s","publicKey":"%s","signature":"%s"}\n' \
    "$EDITION" "$VERSION" "$COMMIT" "$JAR_SHA" "$PUB" "$SIG" > "$OUT"
# The lines a person should read, written here from the same values that were just signed, beside the JSON. The
# installer prints this file with `type` instead of parsing JSON in batch: two attempts at that parsing shipped a
# printer that printed nothing, once on a record split across lines and once on a field search that expanded to
# nothing. A generated text file cannot disagree with the record it sits beside, and check-edition-record.py proves
# that it does not, field by field, at the cut.
OUT_TXT="${OUT%.json}.txt"
{
  printf 'build source_commit: %s\n' "$COMMIT"
  printf 'build edition: %s\n' "$EDITION"
  printf 'build version: %s\n' "$VERSION"
  printf 'build jar_sha256: %s\n' "$JAR_SHA"
} > "$OUT_TXT"
echo "record: $OUT"
echo "  printed by the installer from $OUT_TXT"
echo "  edition $EDITION  version $VERSION  commit $COMMIT"
echo "  jar_sha256 $JAR_SHA"
echo "  signature $ALG"
echo "  key fingerprint sha256 $(sha256sum "$CERT" | cut -d' ' -f1)"
