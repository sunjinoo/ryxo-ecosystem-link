#!/usr/bin/env bash
# Runs the edition test against the build tree, before the jar is made.
#
# It used to be run out of the shipped jar, which cannot work: the edition test lives in com/dsx/tools, and no shipped
# jar carries that package. Verification runs on the build tree; the jar is what it verifies.
set -e
cd "$(dirname "$0")/.."
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
FX_PLATFORM="${FX_PLATFORM:-linux}"
FXCP=$(ls "$JFX"/javafx-*-17.0.13-"$FX_PLATFORM".jar | tr '\n' ':')
[ -d build/classes ] || { echo "no build/classes: run ./build.sh first" >&2; exit 2; }
"$JH/bin/java" -Dprism.order=sw -cp "build/classes:build/test-classes:$FXCP$(ls "$LIBS"/*.jar | tr '\n' ':')" com.dsx.tools.EditionTest "$@"
