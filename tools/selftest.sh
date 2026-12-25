#!/usr/bin/env bash
# Runs every command in tools/selftest-commands.txt, one JVM per command, from the repo root, and prints one line per
# command plus a summary. This is the runner the list is written for: the list names classes from com.dsx.tools, and
# those live in build/test-classes because build.sh keeps them out of the jar, so the classpath here is
#   build/test-classes : build/ryxo.jar : $LIBS/*.jar : $JFX/javafx-*-linux.jar
# Without the first and the last of those, no test class loads at all - which is what a fresh checkout used to do.
#
# Usage: tools/selftest.sh [--no-build] [--from N] [--to N] [name-fragment ...]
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

# The tree this run describes. A green suite over a tree that was edited halfway through - or over a tree that was
# never the one cut - proves nothing about a package, so the hash of the tree is written into a receipt that the
# cutter reads. The receipt is per invocation and it is appended to, never overwritten: a suite that ran in four
# chunks leaves four lines and the cutter requires all four to name the same tree and to cover the whole list.
RECEIPT="${SUITE_RECEIPT:-$ROOT/.suite-trees}"
DIRTY=$(git status --porcelain 2>/dev/null | wc -l | tr -d ' ')
if [ "${DIRTY:-0}" != "0" ]; then
  echo "REFUSED  the tree has $DIRTY uncommitted change(s), so a green run here would describe no commit at all:"
  git status --porcelain 2>/dev/null | head -5 | sed 's/^/  /'
  echo "  commit or stash them, or the run is a run over a tree nobody can name"
  exit 4
fi
SUITE_TREE=$(git rev-parse HEAD^{tree} 2>/dev/null || echo unknown)
SUITE_COMMIT=$(git rev-parse HEAD 2>/dev/null || echo unknown)
TOTAL=0
while IFS= read -r _line; do
  case "$_line" in ''|'#'*) continue;; esac
  TOTAL=$((TOTAL+1))
done < tools/selftest-commands.txt

BUILD=1
FROM=1
TO=9999
FILTERS=()
while [ "$#" -gt 0 ]; do
  case "$1" in
    --no-build) BUILD=0; shift ;;
    --from) FROM="${2:-1}"; shift 2 ;;
    --to) TO="${2:-9999}"; shift 2 ;;
    *) FILTERS+=("$1"); shift ;;
  esac
done
# --no-build trusts what is in build/, and a build that failed leaves the classes from the last one that worked: the
# suite then reports a green run against code that no longer compiles. Refuse rather than measure stale classes.
# A package jar is not the tree. build.sh writes build/test-build.flag for a test jar and deletes it for a package
# jar, and the cutter rebuilds build/ryxo.jar as a package build - so after any cut, --no-build would measure a jar
# with no test flag and no ecosystem code in it. Three tests answered differently on the same commit because of
# exactly that, and a suite that answers differently on the same tree is worse than a red one: it teaches everyone to
# re-run until green. The flag is the cheap test of which jar is in build/.
if [ "$BUILD" = "0" ] && [ ! -f build/test-build.flag ]; then
  echo "REFUSED  build/ryxo.jar is not a test build, so --no-build would measure a package jar rather than the tree:"
  echo "  build/test-build.flag is missing, which is what a cut leaves behind"
  echo "  run DSX_TEST_BUILD=1 ./build.sh first, or drop --no-build"
  exit 3
fi
if [ "$BUILD" = "0" ] && [ -f build/ryxo.jar ]; then
  # app/resources/i18n/coverage.txt is written by the i18n coverage check itself, so it is newer than the jar after every
  # run and would make the next run refuse. It is generated, not source.
  newer=$(find app/src/main/java app/resources -newer build/ryxo.jar -type f 2>/dev/null \
            | grep -v 'app/resources/i18n/coverage.txt' | head -3)
  if [ -n "$newer" ]; then
    echo "REFUSED  build/ryxo.jar is older than the tree, so --no-build would measure stale classes:"
    printf '  %s\n' $newer
    echo "  run ./build.sh (DSX_TEST_BUILD=1) first, or drop --no-build"
    exit 3
  fi
fi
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

# One virtual display for the whole run, not one per command.
#
# xvfb-run -a per command leaked its server: a suite that exits through System.exit does not always let xvfb-run's
# trap run, and a full sweep left 50 Xvfb processes behind. That is a harness fault, and it also made a shard's exit
# code unreadable - the caller reaped the leftovers and reported a failure for a run whose every command passed.
# The display is started once here and killed on the way out, whatever the reason for leaving.
RUNNER=""
XVFB_PID=""
if [ -z "${DISPLAY:-}" ] && command -v Xvfb >/dev/null 2>&1; then
  for d in 99 98 97 96 95 94 93 92 91 90; do
    if [ ! -e "/tmp/.X${d}-lock" ]; then
      Xvfb ":$d" -screen 0 1400x900x24 -nolisten tcp >/dev/null 2>&1 &
      XVFB_PID=$!
      sleep 1
      if kill -0 "$XVFB_PID" 2>/dev/null; then
        export DISPLAY=":$d"
        break
      fi
      XVFB_PID=""
    fi
  done
fi
if [ -n "$XVFB_PID" ]; then
  cleanup_display() { kill "$XVFB_PID" 2>/dev/null; wait "$XVFB_PID" 2>/dev/null; }
  trap cleanup_display EXIT INT TERM
elif [ -z "${DISPLAY:-}" ] && command -v xvfb-run >/dev/null 2>&1; then
  RUNNER="xvfb-run -a"
fi
mkdir -p build/selftest-logs
pass=0; fail=0; skip=0; failed_lines=""; skipped_lines=""; partial_lines=""
n=0
while IFS= read -r line; do
  case "$line" in ''|'#'*) continue;; esac
  if [ "${#FILTERS[@]}" -gt 0 ]; then
    match=0
    for f in "${FILTERS[@]}"; do case "$line" in *"$f"*) match=1;; esac; done
    if [ "$match" = "0" ]; then skip=$((skip+1)); continue; fi
  fi
  n=$((n+1))
  if [ "$n" -lt "$FROM" ] || [ "$n" -gt "$TO" ]; then skip=$((skip+1)); continue; fi
  log="build/selftest-logs/$(printf '%02d' "$n").log"
  printf '%s\n' "$line" > "$log"
  # A suite must not be able to see what another suite wrote. A pair record left in the data root by one command made
  # the next one answer from a link that was live, which is how AiEngineTest read red in one environment and green in
  # another for the same bytes. Every command therefore gets its own empty HOME and XDG directories, checked empty
  # before it starts and removed after it ends. The working directory stays the repository root because the command list
  # names fixtures relative to it, and no shipped code reads a build record from the working directory any more.
  iso="build/selftest-run/$(printf '%03d' "$n")"
  rm -rf "$iso"; mkdir -p "$iso/home" "$iso/xdg-data" "$iso/xdg-config"
  notempty=0
  for d in home xdg-data xdg-config; do [ -z "$(ls -A "$iso/$d" 2>/dev/null)" ] || notempty=1; done
  if [ "$notempty" != "0" ]; then
    echo "FAIL $iso is not empty before the command runs"
    fail=$((fail+1)); continue
  fi
  start=$(date +%s)
  # shellcheck disable=SC2086
  HOME="$iso/home" XDG_DATA_HOME="$iso/xdg-data" XDG_CONFIG_HOME="$iso/xdg-config" $RUNNER bash -c "$line" >> "$log" 2>&1
  rc=$?
  rm -rf "$iso"
  took=$(( $(date +%s) - start ))
  if [ "$rc" = "0" ]; then
    # A command that answers SKIP did nothing. Counting it as ok makes a test that ran nothing look like a test that
    # passed, which is the failure this suite has paid for most: PublishedCacheTest refuses to run outside a test build
    # and says so in those words, and its exit code is 0 either way.
    # Skipped means it did nothing: a SKIP marker with no PASS line beside it. A command that ran its checks and then
    # skipped a part of itself (MediaTest without DSX_MEDIA_LIVE) is ok, and is named as partly skipped so the number
    # is not quietly flattered in either direction.
    if grep -qE '^SKIP  ' "$log" && ! grep -qE '^PASS  ' "$log"; then
      skip=$((skip+1)); echo "SKIP ${took}s  $line"
      skipped_lines="$skipped_lines
  $line  (log: $log)"
    elif grep -qE '^SKIP  ' "$log"; then
      pass=$((pass+1)); echo "ok*  ${took}s  $line  (partly skipped: $(grep -cE '^SKIP  ' "$log") line(s))"
      partial_lines="$partial_lines
  $line  (log: $log)"
    else
      pass=$((pass+1)); echo "ok   ${took}s  $line"
    fi
  else
    fail=$((fail+1)); echo "FAIL rc=$rc ${took}s  $line"; failed_lines="$failed_lines
  $line  (log: $log)"
    grep -E '^(FAIL|  FAIL|refus|Error|Exception)' "$log" | head -6 | sed 's/^/       /'
  fi
done < tools/selftest-commands.txt
# Everything the tree carries that this list cannot run is named here with its reason. A test that is silently absent
# from a list reads as a test that does not exist, and the difference between "not run" and "not listed" is the
# difference between a fact and a hole.
notrun=0
if [ -f tools/selftest-not-run.txt ]; then
  while IFS=$'\t' read -r cls reason; do
    case "$cls" in ''|'#'*) continue;; esac
    notrun=$((notrun+1))
    echo "NOT RUN $cls: $reason"
  done < tools/selftest-not-run.txt
fi
echo
FLT=none
if [ "${#FILTERS[@]}" -gt 0 ]; then FLT="${FILTERS[*]}"; fi
printf 'tree=%s commit=%s from=%s to=%s total=%s ok=%s failed=%s filters=%s at=%s\n' \
  "$SUITE_TREE" "$SUITE_COMMIT" "$FROM" "$TO" "$TOTAL" "$pass" "$fail" "$FLT" "$(date -u +%Y-%m-%dT%H:%M:%SZ)" >> "$RECEIPT"
echo "selftest: tree $SUITE_TREE (commit $SUITE_COMMIT), lines $FROM..$TO of $TOTAL, recorded in $RECEIPT"
echo "selftest: $pass ok, $fail failed, $skip skipped, $notrun not run (reasons above), classpath=$CP"
echo "selftest: every command ran with its own empty HOME and XDG directories, removed afterwards"
if [ -n "$partial_lines" ]; then
  echo "commands that ran and skipped part of themselves, counted as ok:$partial_lines"
fi
if [ -n "$skipped_lines" ]; then
  echo "skipped commands, which did nothing and are not counted as ok:$skipped_lines"
fi
if [ "$fail" != "0" ]; then
  echo "failed commands:$failed_lines"
  exit 1
fi
