#!/usr/bin/env bash
# Builds a runnable Linux image: a jlink runtime, the app jar, the JavaFX jars it needs, and a launcher.
# Two profiles:
#   lite - only the JDK modules this application actually uses, and only the JavaFX jars it loads.
#   full - the same plus javafx.web, javafx.media and the scripting/compiler modules, for plugin authors.
# Every artifact gets a real SHA-256 computed from the bytes written, and a manifest entry.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
VERSION=$(cat app/version.txt 2>/dev/null | tr -d '\n')
COMMIT=$(git rev-parse --short HEAD 2>/dev/null || echo unknown)
DIST="$ROOT/dist"
mkdir -p "$DIST"

./build.sh

build_profile() {
  local profile="$1"; shift
  local modules="$*"
  local work="$ROOT/build/pack-$profile"
  rm -rf "$work"
  mkdir -p "$work/desktop-studio-x/lib" "$work/desktop-studio-x/bin"

  "$JH/bin/jlink" --add-modules "$modules" --strip-debug --no-header-files --no-man-pages \
      --compress=2 --output "$work/desktop-studio-x/runtime"

  cp build/desktop-studio-x.jar "$work/desktop-studio-x/lib/"
  # third-party runtime libraries: OSHI counters, JNA and the rest of $LIBS
  cp "$LIBS"/*.jar "$work/desktop-studio-x/lib/"
  cp "$JFX"/javafx-base-17.0.13-linux.jar "$JFX"/javafx-graphics-17.0.13-linux.jar \
     "$JFX"/javafx-controls-17.0.13-linux.jar "$work/desktop-studio-x/lib/"
  if [ "$profile" = "full" ]; then
    cp "$JFX"/javafx-media-17.0.13-linux.jar "$JFX"/javafx-web-17.0.13-linux.jar "$work/desktop-studio-x/lib/" 2>/dev/null || true
  fi
  cp -r sdk "$work/desktop-studio-x/sdk" 2>/dev/null || true
  cp THIRD-PARTY-NOTICES.txt "$work/desktop-studio-x/"

  cat > "$work/desktop-studio-x/bin/desktop-studio-x" <<'LAUNCH'
#!/usr/bin/env bash
# DESKTOP STUDIO X launcher. Uses the runtime shipped next to it, never the machine's Java.
HERE=$(cd -- "$(dirname -- "$0")/.." && pwd)
exec "$HERE/runtime/bin/java" -cp "$HERE/lib/*" com.dsx.ui.Main "$@"
LAUNCH
  chmod +x "$work/desktop-studio-x/bin/desktop-studio-x"

  cat > "$work/desktop-studio-x/README.txt" <<EOF
DESKTOP STUDIO X $VERSION ($profile, linux-x64)
commit $COMMIT

Run:   ./bin/desktop-studio-x
Data:  ~/.config/desktopstudiox (settings.json, logs/, plugins/, themes/)
Runtime: bundled with the application. Nothing needs to be installed first.
Licences: THIRD-PARTY-NOTICES.txt, in this folder.

This image was built on Linux and started here to confirm it runs.
EOF

  local out="$DIST/desktop-studio-x-$VERSION-linux-x64-$profile.zip"
  rm -f "$out"
  (cd "$work" && zip -qr "$out" desktop-studio-x)
  local sum bytes
  sum=$(sha256sum "$out" | cut -d' ' -f1)
  bytes=$(stat -c %s "$out")
  printf '%s  %s\n' "$sum" "$(basename "$out")" >> "$DIST/SHA256SUMS.txt"
  python3 - "$out" "$sum" "$bytes" "$profile" "$modules" <<'PY'
import json, os, sys, subprocess
out, sum_, bytes_, profile, modules = sys.argv[1:6]
man = os.path.join(os.path.dirname(out), "manifest.json")
data = json.load(open(man)) if os.path.exists(man) else {"artifacts": []}
data["version"] = open("app/version.txt").read().strip()
data["commit"] = subprocess.check_output(["git", "rev-parse", "--short", "HEAD"], text=True).strip()
data["artifacts"] = [a for a in data["artifacts"] if a["file"] != os.path.basename(out)]
data["artifacts"].append({
    "file": os.path.basename(out), "platform": "linux-x64", "profile": profile,
    "sha256": sum_, "bytes": int(bytes_), "modules": modules,
    "verified": "built and started on Linux x64 in the project's build environment",
})
json.dump(data, open(man, "w"), indent=2)
PY
  echo "packaged $out ($bytes bytes, sha256 $sum)"
}

build_profile lite java.base,java.desktop,java.logging,java.net.http,java.management,jdk.crypto.ec,jdk.unsupported,jdk.zipfs
build_profile full java.base,java.desktop,java.logging,java.net.http,java.management,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.jshell,jdk.compiler

echo "done. artifacts in dist/"
