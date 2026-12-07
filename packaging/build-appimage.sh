#!/usr/bin/env bash
# Builds the AppImage: the format that runs on essentially every Linux distribution without a package
# manager, because the jlink runtime and the JavaFX modules are inside the image.
#
# Needs appimagetool (downloaded once into /tmp/appimg) and the app-image that build-installer.sh produces.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
APP="$ROOT/build/installer/appimage/Ryxo"
VERSION=$(cat app/version.txt | tr -d '\n' | sed 's/[^0-9.]//g')
OUT="$ROOT/dist"
NAME="ryxo-${VERSION}-infinity.1-linux-x64"
AIT="${AIT:-/tmp/appimg/squashfs-root/AppRun}"

[ -x "$AIT" ] || { echo "appimagetool not extracted; expected $AIT" >&2; exit 1; }
[ -d "$APP" ] || { echo "no app-image at $APP; run packaging/build-installer.sh first" >&2; exit 1; }

WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
DIR="$WORK/AppDir"
mkdir -p "$DIR/usr/bin" "$DIR/usr/lib" "$DIR/usr/share/applications" "$DIR/usr/share/icons/hicolor/256x256/apps"

cp -a "$APP/bin/." "$DIR/usr/bin/"
cp -a "$APP/lib/." "$DIR/usr/lib/"
chmod +x "$DIR/usr/bin/Ryxo"

# a plain name for the command line; the jpackage launcher keeps its display name
cat > "$DIR/usr/bin/ryxo" <<'LAUNCH'
#!/bin/sh
exec "$(dirname "$0")/Ryxo" "$@"
LAUNCH
chmod +x "$DIR/usr/bin/ryxo"

cat > "$DIR/ryxo.desktop" <<DESK
[Desktop Entry]
Type=Application
Name=Ryxo
GenericName=Desktop customiser
Comment=Customise the desktop: skins, wallpapers, widgets, window frames
Exec=ryxo
Icon=ryxo
Terminal=false
Categories=Utility;Settings;DesktopSettings;
StartupWMClass=com.dsx.ui.Main
DESK
cp "$DIR/ryxo.desktop" "$DIR/usr/share/applications/"

cp "${ICON:-/downloads/ryxo-brand/ryxo-brand/png/icon-256.png}" "$DIR/ryxo.png"
cp "$DIR/ryxo.png" "$DIR/usr/share/icons/hicolor/256x256/apps/ryxo.png"
cp "$DIR/ryxo.png" "$DIR/.DirIcon"
cp "$ROOT/THIRD-PARTY-NOTICES.txt" "$DIR/THIRD-PARTY-NOTICES.txt"

cat > "$DIR/AppRun" <<'RUN'
#!/bin/sh
HERE=$(dirname "$(readlink -f "$0")")
export PATH="$HERE/usr/bin:$PATH"
exec "$HERE/usr/bin/Ryxo" "$@"
RUN
chmod +x "$DIR/AppRun"

mkdir -p "$OUT"
ARCH=x86_64 APPIMAGE_EXTRACT_AND_RUN=1 "$AIT" --no-appstream "$DIR" "$OUT/$NAME.AppImage"
chmod +x "$OUT/$NAME.AppImage"
ls -l "$OUT/$NAME.AppImage" | awk '{print "appimage:", $9, $5" bytes"}'
sha256sum "$OUT/$NAME.AppImage"
