#!/usr/bin/env bash
# Runs every check the suite has and reports all of them.
#
# It used to start with `set -e`, so the first failing command ended the run: a red SelfTest meant the fifty harnesses
# below it never ran at all, and a defect in one of them could sit there unseen behind a check already known to be stale.
# The harness classes are also deliberately left out of the shipped jar (build.sh strips them, so the package carries no
# test code), and they used to be run from that jar, so every one of them failed with ClassNotFoundException. They are
# compiled into a folder of their own here, and every command runs whatever the ones before it did.
#
# The commands live in tools/selftest-commands.txt, one per line, exactly as written: re-quoting them into this script
# broke every command that carried a quote or a parenthesis of its own.
cd "$(dirname "$0")"
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
LIBS="${LIBS:-$HOME/libs}"
export JH LIBS

HARNESS=build/harness-classes
# The classpath is the script's own, not the caller's. It used to be "$CP" and nothing here set it, so a person running
# ./selftest.sh from an ordinary shell got all 153 commands failing with ClassNotFoundException and no hint why - the
# suite that is supposed to be the last word reporting that the product is broken because a variable was unset.
FXCP="$(ls "$HOME"/jfx/javafx-*-linux.jar 2>/dev/null | tr "\n" ":")"
LIBJARS="$(ls "$LIBS"/*.jar 2>/dev/null | tr "\n" ":")"
if [ -z "$FXCP" ] || [ -z "$LIBJARS" ]; then
  echo "selftest: cannot build the classpath - no JavaFX jars in $HOME/jfx and/or no jars in $LIBS" >&2
  echo "selftest: set JH, LIBS and JFX to the directories this checkout was built against" >&2
  exit 2
fi
export CP="build/test-classes:build/ryxo.jar:$FXCP$LIBJARS"

# A display, brought up here if there is none, and proved alive before a single check runs. A killed Xvfb used to leave
# /tmp/.X99-lock behind and the next one refused to start, which turned three GUI checks red for a reason that had
# nothing to do with the product.
XVFB_PID=""
if [ -z "${DISPLAY:-}" ]; then
  command -v Xvfb >/dev/null 2>&1 || { echo "selftest: no DISPLAY and no Xvfb on this machine; the GUI checks need one" >&2; exit 2; }
  rm -f /tmp/.X99-lock
  Xvfb :99 -screen 0 1920x1080x24 >/tmp/selftest-xvfb.log 2>&1 &
  XVFB_PID=$!
  export DISPLAY=:99
  # Wait until the display actually answers, not merely until its lock file exists: the lock appears before the server
  # accepts a connection, and a check that started in that gap hung instead of failing.
  UP=0
  for _ in $(seq 1 20); do
    if xdpyinfo -display :99 >/dev/null 2>&1; then UP=1; break; fi
    kill -0 "$XVFB_PID" 2>/dev/null || break
    sleep 0.5
  done
  if [ "$UP" != "1" ]; then
    echo "selftest: DISPLAY :99 did not come up (see /tmp/selftest-xvfb.log); the GUI checks cannot run" >&2
    exit 2
  fi
fi
trap '[ -n "$XVFB_PID" ] && kill "$XVFB_PID" 2>/dev/null' EXIT
rm -rf "$HARNESS"; mkdir -p "$HARNESS"
find app/src/main/java/com/dsx/tools -name '*.java' > build/harness-sources.txt
if [ ! -f build/ryxo.jar ]; then
  echo "selftest: build/ryxo.jar is not there - run ./build.sh with DSX_TEST_BUILD=1 first" >&2
  exit 2
fi
if ! "$JH/bin/javac" --release 17 -encoding UTF-8 -cp "build/ryxo.jar:$FXCP$LIBJARS" -d "$HARNESS" @build/harness-sources.txt; then
  echo "the harnesses did not compile, so every check below would report a missing class rather than a result"
  exit 2
fi
if [ ! -f "$HARNESS/com/dsx/tools/SelfTest.class" ]; then
  echo "selftest: the harness classes are missing from $HARNESS after compiling; refusing to report 153 missing classes" >&2
  exit 2
fi

total=0
declare -a failed
while IFS= read -r cmd; do
  [ -z "$cmd" ] && continue
  total=$((total + 1))
  label="$cmd"
  case "$cmd" in
    *com.dsx.*) label="$(printf '%s' "$cmd" | sed 's/.*com\.dsx\.//; s/ .*//')" ;;
  esac
  printf -- '--- %02d %s\n' "$total" "$label"
  if bash -c "${cmd//build\/ryxo.jar:/build\/harness-classes:build\/ryxo.jar:}"; then
    printf '=== ok   %02d %s\n' "$total" "$label"
  else
    failed+=("$(printf '%02d %s' "$total" "$label")")
    printf '=== FAIL %02d %s\n' "$total" "$label"
  fi
done < tools/selftest-commands.txt

echo
echo "commands run: $total   failed: ${#failed[@]}"
for f in "${failed[@]}"; do echo "FAIL $f"; done
if [ ${#failed[@]} -gt 0 ]; then exit 1; fi
echo "the whole suite passed"
