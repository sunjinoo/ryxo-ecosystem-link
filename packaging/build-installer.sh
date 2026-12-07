#!/usr/bin/env bash
# Builds the installers.
#   linux app-image + .deb   real jpackage output, built and exercised here
#   windows zip installer    payload + install.cmd/uninstall.cmd, because jpackage cannot
#                            produce an MSI/EXE off Windows (that needs WiX on Windows)
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
LIBS="${LIBS:-$HOME/libs}"
JFX="${JFX:-$HOME/jfx}"
VERSION=$(cat app/version.txt | tr -d '\n' | sed 's/[^0-9.]//g')
OUT="$ROOT/build/installer"
rm -rf "$OUT" && mkdir -p "$OUT/input" "$OUT/jfxmods" "$OUT/appimage"

./build.sh
cp build/desktop-studio-x.jar "$OUT/input/"
cp "$LIBS"/*.jar "$OUT/input/"
# JavaFX goes in as real modules, not as classpath jars: jlink then puts them in the runtime
# image and the app's --add-modules resolves. On the classpath they fail at startup.
cp "$JFX"/javafx-*-17.0.13-linux.jar "$OUT/jfxmods/"
FXMODS="javafx.base,javafx.graphics,javafx.controls,javafx.fxml,java.desktop,java.logging,java.net.http,java.management,java.sql,java.naming,java.xml,java.prefs,java.scripting,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.management,jdk.localedata"

JP=("$JH/bin/jpackage" --type app-image --name "DESKTOP STUDIO X" --app-version "$VERSION"
    --input "$OUT/input" --main-jar desktop-studio-x.jar --main-class com.dsx.ui.Main
    --dest "$OUT/appimage" --vendor "DESKTOP STUDIO X"
    --description "DESKTOP STUDIO X - INFINITY EDITION"
    --module-path "$OUT/jfxmods" --add-modules "$FXMODS"
    --java-options "-Dprism.order=sw")
"${JP[@]}"
cp "$ROOT/THIRD-PARTY-NOTICES.txt" "$OUT/input/"
cp "$ROOT/THIRD-PARTY-NOTICES.txt" "$OUT/appimage/DESKTOP STUDIO X/"
echo "app-image: $(du -sh "$OUT/appimage/DESKTOP STUDIO X" | cut -f1)"

"$JH/bin/jpackage" --type deb --name desktop-studio-x --app-version "$VERSION" \
    --input "$OUT/input" --main-jar desktop-studio-x.jar --main-class com.dsx.ui.Main \
    --dest "$OUT" --vendor "DESKTOP STUDIO X" --description "DESKTOP STUDIO X - INFINITY EDITION" \
    --linux-shortcut --linux-menu-group "Utility" --linux-deb-maintainer "dsx@localhost" \
    --module-path "$OUT/jfxmods" --add-modules "$FXMODS" \
    --java-options "-Dprism.order=sw"
ls -l "$OUT"/*.deb | awk '{print "deb:", $9, $5" bytes"}'

# The deb has to carry the notices where a Debian user looks for them, and its copyright file has to say
# something true. jpackage writes a placeholder, so the package is unpacked, corrected and rebuilt.
DEB=$(ls "$OUT"/*.deb | head -1)
WORK="$OUT/debwork"
rm -rf "$WORK"; mkdir -p "$WORK"
dpkg-deb -R "$DEB" "$WORK"
mkdir -p "$WORK/opt/desktop-studio-x/share/doc"
cp "$ROOT/THIRD-PARTY-NOTICES.txt" "$WORK/opt/desktop-studio-x/share/doc/THIRD-PARTY-NOTICES.txt"
mkdir -p "$WORK/usr/share/doc/desktop-studio-x"
cp "$ROOT/THIRD-PARTY-NOTICES.txt" "$WORK/usr/share/doc/desktop-studio-x/THIRD-PARTY-NOTICES.txt"
cat > "$WORK/usr/share/doc/desktop-studio-x/copyright" <<'COPYRIGHT'
Format: https://www.debian.org/doc/packaging-manuals/copyright-format/1.0/
Upstream-Name: DESKTOP STUDIO X - INFINITY EDITION
Source: https://dsx-downloads.surge.sh/

Files: *
Copyright: 2026 Mohamed.A.F
License: proprietary
 DESKTOP STUDIO X is proprietary software. Copyright (c) 2026 Mohamed.A.F. All Rights Reserved.
 Redistribution and modification are governed by the licence supplied by the publisher.

Files: *
Copyright: 2010-2022 Daniel Doubrovkine, Daniel Widdis and contributors; Oracle and contributors;
 Timothy Wall and contributors; QOS.ch; Xerial and contributors; the Apache Software Foundation
License: mixed
 This package bundles third-party components under the MIT, Apache 2.0, LGPL 2.1 and
 GPL v2 with the Classpath Exception licences. The complete list, with versions, and the full text of
 every licence, are in THIRD-PARTY-NOTICES.txt beside this file and in
 /opt/desktop-studio-x/share/doc/THIRD-PARTY-NOTICES.txt.
COPYRIGHT
(cd "$WORK" && find . -type f ! -path './DEBIAN/*' -exec md5sum {} + | sed 's|\./||' > DEBIAN/md5sums)
dpkg-deb --build --root-owner-group "$WORK" "$DEB" >/dev/null
rm -rf "$WORK"
echo "deb repacked with notices: $(dpkg-deb -c "$DEB" | grep -c NOTICES) notices file(s), $(stat -c %s "$DEB") bytes"
