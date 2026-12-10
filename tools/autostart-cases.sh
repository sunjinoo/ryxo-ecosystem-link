#!/usr/bin/env bash
# Runs the start-with-the-system cases against a stand-in adapter. It says nothing about a real Windows registry:
# the Windows adapter's own write and read-back is measured on the runner, not here.
set -euo pipefail
cd "$(dirname "$0")/.."
OUT="${TMPDIR:-/tmp}/ryxo-autostart-cases"
rm -rf "$OUT"; mkdir -p "$OUT"
CP="build/classes"
if [ -d build/deps ]; then CP="$CP:$(ls build/deps/*.jar 2>/dev/null | tr '\n' ':')"; fi
"${JAVAC:-javac}" -encoding UTF-8 -cp "$CP" -d "$OUT" \
  app/src/test/java/com/dsx/core/AutostartCases.java
"${JAVA:-java}" -cp "$CP:$OUT" com.dsx.core.AutostartCases
