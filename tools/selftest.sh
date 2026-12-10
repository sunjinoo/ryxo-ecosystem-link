#!/usr/bin/env bash
# Runs every command in tools/selftest-commands.txt, one JVM per command, from the repo root, and prints one line per
# command plus a summary. This is the runner the list is written for: the list names classes from com.dsx.tools, and
# those live in build/test-classes because build.sh keeps them out of the jar, so the classpath here is
#   build/test-classes : build/ryxo.jar : $LIBS/*.jar : $JFX/javafx-*-linux.jar
# Without the first and the last of those, no test class loads at all - which is what a fresh checkout used to do.
#
# Usage: tools/selftest.sh [--no-build] [name-fragment ...]
#   JH   the JDK home to run with (default: the newest under $HOME/jdk, else java on PATH)
#   LIBS the folder holding the extra jars (default: $HOME/libs)
#   JFX  the folder holding the JavaFX jars (default: $HOME/jfx)
# A name fragment runs only the commands whose line contains it.
set -u
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"
JH="${JH:-$(ls -d "$HOME"/jdk/* 2>/dev/null | sort -V | tail -1)}"
if [ -z "${JH:-}" ] || [ ! -x "$JH/bin/java" ]; then
  JH=$(dirname "$(dirname "$(command -v java)")")
fi
LIBS="${LIBS:-$HOME/libs}"
JFX="${JFX:-$HOME/jfx}"
export JH LIBS JFX
FXCP=$(ls "$JFX"/javafx-*-17.0.13-linux.jar 2>/dev/null | tr '\n' ':')
CP="build/test-classes:build/ryxo.jar:$(ls "$LIBS"/*.jar 2>/dev/null | tr '\n' ':')$FXCP"
export CP

BUILD=1
FILTERS=()
for arg in "$@"; do
  case "$arg" in
    --no-build) BUILD=0 ;;
    *) FILTERS+=("$arg") ;;
  esac
done
if [ "$BUILD" = "1" ] || [ ! -f build/ryxo.jar ] || [ ! -d build/test-classes ]; then
  echo "building the test tree: DSX_TEST_BUILD=1 ./build.sh"
  if ! DSX_TEST_BUILD=1 ./build.sh > build/selftest-build.log 2>&1; then
    echo "the build failed; see build/selftest-build.log"
    tail -20 build/selftest-build.log
    exit 1
  fi
fi

# The list may only name classes that exist. A line naming a package that is gone used to be found by reading a stack
# trace from a runner that had already spent the time; it is found here instead, before anything runs.
MISSING=0
# a test class may be in build/test-classes (everything under com.dsx.tools) or in the jar itself (MediaTest, LayerProbe
# and the other probes live in product packages and ship), so both are asked
"$JH/bin/jar" tf build/ryxo.jar > build/selftest-jar-entries.txt 2>/dev/null || true
while IFS= read -r line; do
  case "$line" in ''|'#'*) continue;; esac
  for cls in $(printf '%s' "$line" | grep -oE 'com\.dsx\.[A-Za-z0-9_.]+' | sort -u); do
    path="build/test-classes/$(printf '%s' "$cls" | tr '.' '/').class"
    if [ ! -f "$path" ] && ! grep -qx "$(printf '%s' "$cls" | tr '.' '/').class" build/selftest-jar-entries.txt; then
      echo "MISSING $cls: the list names it and $path does not exist"
      MISSING=1
    fi
  done
done < tools/selftest-commands.txt
if [ "$MISSING" != "0" ]; then
  echo "the command list names classes the tree does not have; fix the list before running it"
  exit 1
fi

RUNNER=""
if [ -z "${DISPLAY:-}" ] && command -v xvfb-run >/dev/null 2>&1; then
  RUNNER="xvfb-run -a"
fi
mkdir -p build/selftest-logs
pass=0; fail=0; skip=0; failed_lines=""
n=0
while IFS= read -r line; do
  case "$line" in ''|'#'*) continue;; esac
  if [ "${#FILTERS[@]}" -gt 0 ]; then
    match=0
    for f in "${FILTERS[@]}"; do case "$line" in *"$f"*) match=1;; esac; done
    if [ "$match" = "0" ]; then skip=$((skip+1)); continue; fi
  fi
  n=$((n+1))
  log="build/selftest-logs/$(printf '%02d' "$n").log"
  printf '%s\n' "$line" > "$log"
  start=$(date +%s)
  # shellcheck disable=SC2086
  $RUNNER bash -c "$line" >> "$log" 2>&1
  rc=$?
  took=$(( $(date +%s) - start ))
  if [ "$rc" = "0" ]; then
    pass=$((pass+1)); echo "ok   ${took}s  $line"
  else
    fail=$((fail+1)); echo "FAIL rc=$rc ${took}s  $line"; failed_lines="$failed_lines
  $line  (log: $log)"
    grep -E '^(FAIL|  FAIL|refus|Error|Exception)' "$log" | head -6 | sed 's/^/       /'
  fi
done < tools/selftest-commands.txt
echo
echo "selftest: $pass ok, $fail failed, $skip skipped, classpath=$CP"
if [ "$fail" != "0" ]; then
  echo "failed commands:$failed_lines"
  exit 1
fi
