#!/usr/bin/env bash
# The page ids this build carries, in the order the shell registers them, against the list in tools/page-ids.txt.
#
# A checker that finds a page by its translated label breaks the day a label changes, so the ids are the stable
# handle: --list-pages prints them and nothing about it is translated. This fails when a page disappears from a
# build, appears without the list being updated, or moves - each of which would silently shrink what a census
# measures.
set -u
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"
JH="${JH:-$(ls -d "$HOME"/jdk/* 2>/dev/null | sort -V | tail -1)}"
[ -x "$JH/bin/java" ] || JH=$(dirname "$(dirname "$(command -v java)")")
LIBS="${LIBS:-$HOME/libs}"
JFX="${JFX:-$HOME/jfx}"
CP="build/ryxo.jar:$(ls "$LIBS"/*.jar 2>/dev/null | tr '\n' ':')$(ls "$JFX"/javafx-*-17.0.13-linux.jar 2>/dev/null | tr '\n' ':')"
ACTUAL=$("$JH/bin/java" -Ddsx.home=/tmp/ryxo-page-ids -cp "$CP" com.dsx.ui.Main --list-pages 2>/dev/null | grep '^page ' | sed 's/^page //')
if [ "$ACTUAL" = "$(cat tools/page-ids.txt)" ]; then
  echo "page ids: $(echo "$ACTUAL" | wc -l) pages, in the order the shell registers them"
  exit 0
fi
echo "FAIL: the pages this build carries are not the list in tools/page-ids.txt"
diff <(echo "$ACTUAL") tools/page-ids.txt
exit 1
