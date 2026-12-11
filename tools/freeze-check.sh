#!/usr/bin/env bash
# One command for a freeze report: build, suite and gate in a single invocation, with the build's exit code printed, so
# a result can be quoted as one block instead of three claims from three moments.
#
# The three are different things and are named separately here, because they have been confused before:
#   build  - ./build.sh with DSX_TEST_BUILD=1, the tree that the suite then runs against
#   suite  - tools/selftest.sh over tools/selftest-commands.txt: the product's own tests
#   gate   - tools/release-gate-test.sh: the trust anchor, the compiled release BuildFlags and nothing else
#
# Usage: tools/freeze-check.sh [logfile] [--suite-from N] [--suite-to M] [--no-build]
#   A machine with a command timeout shorter than the suite needs can run it in segments into the same log:
#     tools/freeze-check.sh build/freeze.log --suite-from 1 --suite-to 60
#     tools/freeze-check.sh build/freeze.log --suite-from 61 --suite-to 114 --no-build
#   --no-build is allowed here only because the first segment recorded the build's exit code in the same log, and it
#   still refuses when the tree is newer than build/ryxo.jar.
# Exit: 0 only when the build succeeded, no suite command failed, and the gate passed.
set -u
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"
LOG="build/freeze-$(git rev-parse --short HEAD 2>/dev/null || echo nogit).log"
[ $# -gt 0 ] && [ "${1#--}" = "$1" ] && { LOG="$1"; shift; }
SUITE_ARGS=()
SKIP_BUILD=0
while [ "$#" -gt 0 ]; do
  case "$1" in
    --suite-from) SUITE_ARGS+=(--from "${2:-1}"); shift 2 ;;
    --suite-to) SUITE_ARGS+=(--to "${2:-9999}"); shift 2 ;;
    --no-build) SKIP_BUILD=1; shift ;;
    *) shift ;;
  esac
done
mkdir -p "$(dirname "$LOG")"
: > "$LOG"

say() { printf '%s\n' "$*" | tee -a "$LOG"; }

SHA=$(git rev-parse HEAD 2>/dev/null || echo "no commit")
BRANCH=$(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo "no branch")
DIRTY=$(git status --porcelain 2>/dev/null | wc -l | tr -d ' ')
# A JDK that has javac, not merely the newest directory under ~/jdk: build.sh takes the newest, and on a machine where
# that one is a JRE the build fails with "javac: No such file or directory" before anything is measured.
if [ -z "${JH:-}" ] || [ ! -x "${JH}/bin/javac" ]; then
  for d in $(ls -d "$HOME"/jdk/* 2>/dev/null | sort -V -r); do
    if [ -x "$d/bin/javac" ]; then JH="$d"; break; fi
  done
  export JH
fi
if [ -z "${JH:-}" ] || [ ! -x "${JH}/bin/javac" ]; then
  echo "no JDK with javac found under $HOME/jdk; set JH"; exit 2
fi

say "=== freeze check"
say "jdk      $JH"
say "commit   $SHA"
say "branch   $BRANCH"
say "dirty    $DIRTY file(s) modified in the working tree"

# 1. Build. Its exit code is part of the record: a build that failed leaves the classes from the last one that worked,
#    and everything after this line would then be measuring code that no longer compiles.
if [ "$SKIP_BUILD" = "1" ]; then
  BUILD_RC=0
  say "build    skipped (--no-build): the build exit code for this log is the one recorded above"
else
DSX_TEST_BUILD=1 ./build.sh >> "$LOG" 2>&1
BUILD_RC=$?
fi
say "build    exit $BUILD_RC"
if [ "$BUILD_RC" -ne 0 ]; then
  say "REFUSED  the tree did not build, so the suite and the gate were not run: a green suite on stale classes is not a"
  say "         result. Last lines of the build:"
  tail -5 "$LOG" | sed 's/^/         /'
  exit 1
fi

# 2. Suite. No --no-build: the build above just ran, and the runner refuses stale classes anyway.
tools/selftest.sh --no-build "${SUITE_ARGS[@]}" >> "$LOG" 2>&1
SUITE_RC=$?
SUITE_LINE=$(grep -E '^selftest: [0-9]+ ok' "$LOG" | tail -1)
say "suite    exit $SUITE_RC  ${SUITE_LINE:-no summary line: the suite did not finish}"

# 3. Gate.
tools/release-gate-test.sh >> "$LOG" 2>&1
GATE_RC=$?
GATE_PASS=$(grep -c '^PASS' "$LOG")
GATE_FAIL=$(grep -c '^FAIL' "$LOG")
say "gate     exit $GATE_RC  $GATE_PASS PASS, $GATE_FAIL FAIL (trust anchor only; it does not run any test)"

if [ "$SUITE_RC" -eq 0 ] && [ "$GATE_RC" -eq 0 ]; then
  say "RESULT   build ok, suite ok, gate ok - commit $SHA"
  say "log      $LOG"
  exit 0
fi
say "RESULT   NOT a pass: build ok=$([ "$BUILD_RC" -eq 0 ] && echo yes || echo no) suite ok=$([ "$SUITE_RC" -eq 0 ] && echo yes || echo no) gate ok=$([ "$GATE_RC" -eq 0 ] && echo yes || echo no)"
say "log      $LOG"
exit 1
