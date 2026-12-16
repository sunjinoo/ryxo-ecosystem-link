#!/usr/bin/env bash
# Writes bin/ryxo for a Linux package, naming the jars this build shipped.
#
# The launcher used to put the whole lib folder on the classpath with a wildcard. A Linux upgrade is a person
# unzipping a newer package over an older folder, which merges rather than replaces: a jar the newer package does not
# ship stays on disk, and with a wildcard the app loads it. That is a smaller edition running a larger edition's code.
# Naming the jars here means an upgrade by unzipping can only ever load what the build put there.
#
# Usage: write-linux-launcher.sh <app folder> <java relative to the app folder> [extra java arguments...]
#        LAUNCHER_PRELUDE=<file> inserts those lines before the exec, for a launcher that decides something first.
set -euo pipefail

APP=${1:?the app folder}
JAVA=${2:?the java binary, relative to the app folder}
shift 2

LIST=""
for jar in "$APP"/lib/*.jar; do
    [ -e "$jar" ] || continue
    name=$(basename "$jar")
    if [ -z "$LIST" ]; then
        LIST="\$HERE/lib/$name"
    else
        LIST="$LIST:\$HERE/lib/$name"
    fi
done
[ -n "$LIST" ] || { echo "write-linux-launcher: no jars in $APP/lib" >&2; exit 1; }

mkdir -p "$APP/bin"
{
    echo '#!/usr/bin/env bash'
    echo 'set -e'
    echo 'HERE=$(cd -- "$(dirname -- "$0")/.." && pwd)'
    if [ -n "${LAUNCHER_PRELUDE:-}" ]; then cat "$LAUNCHER_PRELUDE"; fi
    echo "CP=\"$LIST\""
    printf 'exec "$HERE/%s" -Dfile.encoding=UTF-8' "$JAVA"
    for extra in "$@"; do printf ' %s' "$extra"; done
    echo ' -cp "$CP" com.dsx.ui.Main "$@"'
} > "$APP/bin/ryxo"
chmod +x "$APP/bin/ryxo"
