#!/bin/bash
# Uploads one build's four packages and its checksum file to the public download release.
#
#   RELEASE_ID=474914635 PKG_REV=96 bash packaging/upload-release-assets.sh
#   RELEASE_ID=474914635 PKG_REV=96 bash packaging/upload-release-assets.sh --dry-run
#
# This is a publication step and it runs only on the publisher's word. It does not create a release, move a tag, or
# touch an existing asset except the plain `SHA256SUMS.txt`, which it replaces deliberately (GitHub has no rename) and
# whose old bytes it prints first so the replacement is reversible in principle.
#
# Every upload is checked against the bytes on disk: the size the API reports back must equal the file's size, and the
# digest the API computes must equal the sha256 measured here. A mismatch stops the run.
set -uo pipefail
cd "$(dirname "$0")/.."
REPO=${REPO:-sunjinoo/ryxo-downloads}
RELEASE_ID=${RELEASE_ID:?set RELEASE_ID}
REV=${PKG_REV:?set PKG_REV}
TOKEN=${TOKEN_FILE:-$HOME/.vault/github-pat-39b78a/password}
DRY=0
[ "${1:-}" = "--dry-run" ] && DRY=1
PAT=$(cat "$TOKEN")
API="https://api.github.com/repos/$REPO"
UP="https://uploads.github.com/repos/$REPO/releases/$RELEASE_ID/assets"

say() { echo "$@"; }
api() { curl -s -H "Authorization: Bearer $PAT" -H "Accept: application/vnd.github+json" "$@"; }

FILES="ryxo-2.0.0-lite.$REV-windows-x64.zip ryxo-2.0.0-max.$REV-windows-x64.zip ryxo-2.0.0-infinity.$REV-windows-x64.zip ryxo-2.0.0.$REV-linux-x64.zip"
SUMS="$HOME/freeze-$REV/SHA256SUMS.txt"

for f in $FILES; do
  [ -f "dist/$f" ] || { say "STOPPED: dist/$f does not exist"; exit 1; }
done
[ -f "$SUMS" ] || { say "STOPPED: $SUMS does not exist (the publication sums file)"; exit 1; }

say "== release $RELEASE_ID in $REPO, build $REV"
say "== assets already on the release:"
api "$API/releases/$RELEASE_ID" | python3 -c "import json,sys; d=json.load(sys.stdin); print('\n'.join(sorted(a['name'] for a in d['assets'])))" > /tmp/assets-before.txt
wc -l < /tmp/assets-before.txt | xargs -I{} echo "   {} assets"
for f in $FILES "SHA256SUMS-2.0.0-$REV.txt"; do
  grep -qxF "$f" /tmp/assets-before.txt && { say "STOPPED: $f is already an asset on this release; nothing was uploaded"; exit 1; }
done

upload() { # path, name
  local path=$1 name=$2 size sha got_size got_sha url
  size=$(stat -c%s "$path"); sha=$(sha256sum "$path" | cut -d' ' -f1)
  say "== uploading $name ($size bytes, sha256 $sha)"
  if [ "$DRY" = "1" ]; then say "   would POST $path to $UP?name=$name"; return 0; fi
  api --http1.1 -H "Expect:" -X POST -H "Content-Type: application/octet-stream" --data-binary @"$path" "$UP?name=$name" > /tmp/upload-$name.json
  got_size=$(python3 -c "import json;print(json.load(open('/tmp/upload-$name.json'))['size'])" 2>/dev/null)
  got_sha=$(python3 -c "import json;print(json.load(open('/tmp/upload-$name.json')).get('digest','').split(':')[-1])" 2>/dev/null)
  url=$(python3 -c "import json;print(json.load(open('/tmp/upload-$name.json')).get('browser_download_url',''))" 2>/dev/null)
  [ "$got_size" = "$size" ] || { say "STOPPED: the API reports $got_size bytes for $name and the file is $size"; exit 1; }
  [ "$got_sha" = "$sha" ] || { say "STOPPED: the API computes sha256 $got_sha for $name and the file is $sha"; exit 1; }
  say "   ok  $size bytes  $got_sha"
  say "   $url"
}

for f in $FILES; do upload "dist/$f" "$f"; done
upload "$SUMS" "SHA256SUMS-2.0.0-$REV.txt"

# the plain name: print what is there now, delete it, upload the new bytes under the same name
OLD_ID=$(api "$API/releases/$RELEASE_ID/assets?per_page=100" | python3 -c "import json,sys
for a in json.load(sys.stdin):
    if a['name']=='SHA256SUMS.txt': print('%s %s %s' % (a['id'], a['size'], a.get('digest','').split(':')[-1]))" | head -1)
if [ -n "$OLD_ID" ]; then
  say "== replacing SHA256SUMS.txt; the old asset was: id/size/sha256 = $OLD_ID"
  if [ "$DRY" = "1" ]; then
    say "   would DELETE asset ${OLD_ID%% *} and upload the new bytes under the same name"
  else
    api -X DELETE "$API/releases/assets/${OLD_ID%% *}" -o /dev/null -w '   delete status %{http_code}\n'
    upload "$SUMS" "SHA256SUMS.txt"
  fi
else
  say "== there is no SHA256SUMS.txt asset to replace; uploading a fresh one"
  upload "$SUMS" "SHA256SUMS.txt"
fi

say "== done. Nothing was linked from the site by this script: the pages are a separate, deliberate step."
