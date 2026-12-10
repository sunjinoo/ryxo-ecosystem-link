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
FXCP="$(ls "$HOME"/jfx/javafx-*-linux.jar 2>/dev/null | tr "\n" ":")"
rm -rf "$HARNESS"; mkdir -p "$HARNESS"
find app/src/main/java/com/dsx/tools -name '*.java' > build/harness-sources.txt
if ! "$JH/bin/javac" --release 17 -encoding UTF-8 -cp "build/ryxo.jar:$FXCP$(ls "$LIBS"/*.jar | tr "\n" ":")" -d "$HARNESS" @build/harness-sources.txt; then
  echo "the harnesses did not compile, so every check below would report a missing class rather than a result"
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
