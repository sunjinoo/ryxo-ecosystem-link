#!/usr/bin/env bash
# Compiles the reference peer from the contract document and runs the compatibility cases against the real product code.
#
# The peer is compiled with nothing but the JDK on its classpath, so a case that passes says the document alone was
# enough to build the other side. The cases run on a test build: the identity half needs -Ddsx.trustedKeysFile, which a
# shipped jar ignores on purpose.
set -eu
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"
JH="${JH:-$(ls -d "$HOME"/jdk/* 2>/dev/null | sort -V | tail -1)}"
if [ -z "${JH:-}" ] || [ ! -x "$JH/bin/java" ]; then JH=$(dirname "$(dirname"$(command -v java)")"); fi
LIBS="${LIBS:-$HOME/libs}"
JFX="${JFX:-$HOME/jfx}"
FXCP=$(ls "$JFX"/javafx-*-17.0.13-linux.jar 2>/dev/null | tr '\n' ':')

if [ ! -f build/ryxo.jar ] || [ ! -d build/test-classes ]; then
  echo "building the test tree first"
  DSX_TEST_BUILD=1 ./build.sh > build/contract-tests-build.log 2>&1 || { tail -20 build/contract-tests-build.log; exit 1; }
fi

PEER=build/reference-peer
CASES=build/contract-cases
rm -rf "$PEER" "$CASES"; mkdir -p "$PEER" "$CASES"
"$JH/bin/javac" -encoding UTF-8 -d "$PEER" tools/reference-peer/ReferencePeer.java
"$JH/bin/javac" -encoding UTF-8 -cp "build/ryxo.jar:$FXCP$LIBS/*" -d "$CASES" \
  app/src/main/java/com/dsx/tools/ContractCompatTest.java
"$JH/bin/java" -cp "$CASES:build/ryxo.jar:$FXCP$LIBS/*" com.dsx.tools.ContractCompatTest "$PEER"
