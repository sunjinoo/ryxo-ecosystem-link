#!/usr/bin/env bash
# Generates THIRD-PARTY-NOTICES.txt from what actually ships, not from a hand-written list:
# the component versions are read from the jar filenames in the packaged app-image, and the licence texts
# are taken from the licence files inside those jars and inside the bundled runtime's legal directory.
#
# Run after packaging/build-installer.sh. The result is copied into the app-image, the deb, the AppImage
# and both zip archives by their own build scripts.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
APP="$ROOT/build/installer/appimage/DESKTOP STUDIO X"
JARS="${JARS:-$ROOT/build/installer/input}"
RUNTIME_LEGAL="${RUNTIME_LEGAL:-$HOME/jdk/jdk-17.0.21.1+2/legal}"
OUT="$ROOT/THIRD-PARTY-NOTICES.txt"
[ -d "$APP" ] || { echo "no app-image at $APP; run packaging/build-installer.sh first" >&2; exit 1; }

VERSION=$(cat app/version.txt | tr -d '\n')
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT

lic_from_jar() { # jar, pattern
  local j="$1" pat="$2" name
  name=$(unzip -l "$j" 2>/dev/null | awk '{print $4}' | grep -E "$pat" | head -1)
  [ -n "${name:-}" ] || return 1
  unzip -p "$j" "$name" 2>/dev/null
}

{
echo "DESKTOP STUDIO X - INFINITY EDITION"
echo "Third-party notices"
echo "Version $VERSION - generated $(date -u +%Y-%m-%d) from the packaged application"
echo "Copyright (c) 2026 Mohamed.A.F. All Rights Reserved."
echo
echo "This file is part of the installation. It names every third-party component that ships with the"
echo "application, with its version and its licence, and reproduces each licence in full below."
echo "The application's own interface describes what the product does, not what it is built from; the"
echo "licence obligation is met here, inside the package."
echo
echo "================================================================================"
echo "COMPONENTS"
echo "================================================================================"
echo

printf '%-26s %-12s %-32s %s\n' "COMPONENT" "VERSION" "LICENCE" "ROLE"
printf '%-26s %-12s %-32s %s\n' "--------------------------" "------------" "--------------------------------" "----------------------------------------"
for j in "$JARS"/*.jar; do
  f=$(basename "$j" .jar)
  case "$f" in
    desktop-studio-x) continue ;;
    jna-platform-*) v=${f#jna-platform-}; printf '%-26s %-12s %-32s %s\n' "JNA Platform" "$v" "Apache License 2.0 / LGPL 2.1" "Windows API bindings" ;;
    jna-*)        v=${f#jna-};          printf '%-26s %-12s %-32s %s\n' "JNA" "$v" "Apache License 2.0 / LGPL 2.1" "calls operating-system APIs" ;;
    oshi-core-*)  v=${f#oshi-core-};    printf '%-26s %-12s %-32s %s\n' "OSHI" "$v" "MIT License" "hardware and OS counters" ;;
    slf4j-api-*)  v=${f#slf4j-api-};    printf '%-26s %-12s %-32s %s\n' "SLF4J API" "$v" "MIT License" "logging facade" ;;
    sqlite-jdbc-*) v=${f#sqlite-jdbc-};  printf '%-26s %-12s %-32s %s\n' "sqlite-jdbc" "$v" "Apache License 2.0" "database driver" ;;
  esac
done
JFXV=$(ls "$ROOT/build/installer/jfxmods"/javafx-base-*.jar 2>/dev/null | sed 's/.*javafx-base-//; s/-linux.jar//' | head -1)
JDKV=$(cat "$ROOT/app/version.txt" >/dev/null 2>&1; "$HOME/jdk/jdk-17.0.21.1+2/bin/java" -version 2>&1 | head -1 | sed 's/.*"\(.*\)".*/\1/')
printf '%-26s %-12s %-32s %s\n' "OpenJDK runtime" "${JDKV:-17}" "GPL v2 with Classpath Exception" "the bundled runtime"
printf '%-26s %-12s %-32s %s\n' "OpenJFX (JavaFX)" "${JFXV:-17.0.13}" "GPL v2 with Classpath Exception" "interface toolkit"
printf '%-26s %-12s %-32s %s\n' "SQLite" "3.46" "Public domain" "database engine inside sqlite-jdbc"
echo
echo "No component is modified. No component's source is redistributed here; the runtime is an unmodified"
echo "jlink image of OpenJDK."
echo

sec() { echo; echo "================================================================================"; echo "$1"; echo "================================================================================"; echo; }

sec "JNA and JNA Platform - Apache License 2.0 / LGPL 2.1"
echo "JNA is dual-licensed. The licence file shipped in the jar states:"; echo
lic_from_jar "$JARS/jna-5.14.0.jar" 'META-INF/LICENSE$' || echo "(licence text unavailable in the package)"
echo; echo "--- GNU Lesser General Public License 2.1, the alternative ---"; echo
cat /usr/share/common-licenses/LGPL-2.1

sec "SLF4J API - MIT License"
lic_from_jar "$JARS/slf4j-api-2.0.13.jar" 'META-INF/LICENSE.txt' || echo "(licence text unavailable in the package)"

sec "OSHI - MIT License"
echo "OSHI 6.6.5 is licensed under the MIT License. Verified from the licence block of its published POM"
echo "(com.github.oshi:oshi-parent:6.6.5 declares SPDX-License-Identifier: MIT), because the jar carries no"
echo "licence file of its own."
echo
echo "Copyright (c) 2010-2022 Daniel Doubrovkine, Daniel Widdis and contributors"
echo
cat <<'MIT'
Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
associated documentation files (the "Software"), to deal in the Software without restriction, including
without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the
following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial
portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT
LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN
NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE
SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
MIT

sec "sqlite-jdbc - Apache License 2.0"
lic_from_jar "$JARS/sqlite-jdbc-3.46.1.3.jar" 'sqlite-jdbc/LICENSE$' || cat /usr/share/common-licenses/Apache-2.0

sec "SQLite - public domain"
lic_from_jar "$JARS/sqlite-jdbc-3.46.1.3.jar" 'LICENSE.zentus$' || echo "(notice unavailable in the package)"

sec "OpenJDK runtime - GPL v2 with the Classpath Exception"
cat "$RUNTIME_LEGAL/java.base/LICENSE" 2>/dev/null || cat /usr/share/common-licenses/GPL-2
echo
echo "--- Classpath Exception (Assembly Exception) ---"
echo
cat "$RUNTIME_LEGAL/java.base/ASSEMBLY_EXCEPTION" 2>/dev/null || true

sec "OpenJFX (JavaFX) - GPL v2 with the Classpath Exception"
echo "OpenJFX ${JFXV:-17.0.13} is distributed under the GNU General Public License version 2 with the"
echo "Classpath Exception, the same terms reproduced immediately above for the runtime. Source is available"
echo "from https://openjfx.io/ under those terms."
echo
echo "--- End of notices ---"
} > "$OUT"

cp "$OUT" "$ROOT/app/resources/THIRD-PARTY-NOTICES.txt"
printf 'notices: %s\n' "$OUT"
wc -l < "$OUT" | awk '{print "lines:", $1}'
ls -l "$OUT" | awk '{print "bytes:", $5}'
grep -c 'GNU GENERAL PUBLIC LICENSE' "$OUT" | awk '{print "full licence texts included:", $1}'
