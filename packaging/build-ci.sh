#!/usr/bin/env bash
# Builds the application jar and a runnable image on a CI machine, from the commit alone.
#
# The development machine uses pre-downloaded jars under ~/jfx and ~/libs. A CI runner has none of that, so this
# script fetches the same artifacts from Maven Central by pinned version, compiles, and hands the result to
# jpackage. Nothing is invented: every dependency is a published artifact with a version in the list below.
set -euo pipefail
cd "$(dirname "$0")/.."

JFX_VER=17.0.13
OSHI_VER=6.6.5
# oshi-core 6.6.5 calls Kernel32.IsProcessorFeaturePresent, which jna-platform 5.14.0 does not have.
JNA_VER=5.15.0
SLF4J_VER=2.0.13
SQLITE_VER=3.46.1.3

WORK="${WORK:-$PWD/build/ci}"
mkdir -p "$WORK/lib" "$WORK/fx"
MAVEN=https://repo1.maven.org/maven2

fetch() { # url dest
  if [ ! -f "$2" ]; then
    echo "fetching $(basename "$2")"
    curl -fsSL "$1" -o "$2"
  fi
}

fetch "$MAVEN/net/java/dev/jna/jna/$JNA_VER/jna-$JNA_VER.jar"                       "$WORK/lib/jna-$JNA_VER.jar"
fetch "$MAVEN/net/java/dev/jna/jna-platform/$JNA_VER/jna-platform-$JNA_VER.jar"     "$WORK/lib/jna-platform-$JNA_VER.jar"
fetch "$MAVEN/com/github/oshi/oshi-core/$OSHI_VER/oshi-core-$OSHI_VER.jar"           "$WORK/lib/oshi-core-$OSHI_VER.jar"
fetch "$MAVEN/org/xerial/sqlite-jdbc/$SQLITE_VER/sqlite-jdbc-$SQLITE_VER.jar"        "$WORK/lib/sqlite-jdbc-$SQLITE_VER.jar"
fetch "$MAVEN/org/slf4j/slf4j-api/$SLF4J_VER/slf4j-api-$SLF4J_VER.jar"               "$WORK/lib/slf4j-api-$SLF4J_VER.jar"

for m in base graphics controls media web; do
  fetch "$MAVEN/org/openjfx/javafx-$m/$JFX_VER/javafx-$m-$JFX_VER.jar"              "$WORK/fx/javafx-$m-$JFX_VER.jar"
  # platform-specific natives: the classifier matches the host the build runs on
  case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*) CLS=win ;;
    Darwin)               CLS=mac ;;
    *)                    CLS=linux ;;
  esac
  fetch "$MAVEN/org/openjfx/javafx-$m/$JFX_VER/javafx-$m-$JFX_VER-$CLS.jar"         "$WORK/fx/javafx-$m-$JFX_VER-$CLS.jar"
done

CP="$(ls "$WORK"/fx/*.jar | tr '\n' ':')$(ls "$WORK"/lib/*.jar | tr '\n' ':')"
rm -rf build/classes && mkdir -p build/classes
find app/src/main/java -name '*.java' > "$WORK/sources.txt"
javac --release 17 -encoding UTF-8 -cp "$CP" -d build/classes @"$WORK/sources.txt"
cp -r app/resources/* build/classes/
mkdir -p build/classes/META-INF
# The same gate the normal build runs: the tests and probes are compiled here so the self tests can run, and none of
# them may reach the jar.
if [ -d build/classes/com/dsx/tools ]; then
  rm -rf build/classes/com/dsx/tools
fi
jar --create --file build/ryxo.jar --main-class com.dsx.ui.Main -C build/classes .
python3 tools/jar-exclusions.py --check build/ryxo.jar
echo "built build/ryxo.jar ($(stat -c%s build/ryxo.jar 2>/dev/null || wc -c < build/ryxo.jar) bytes)"
# The classpath file must be written in the form the java on this host reads: semicolons and drive-letter
# paths on Windows, colons and plain paths elsewhere. The workflow splits it on semicolons, so it stays unchanged.
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*)
    if command -v cygpath >/dev/null 2>&1; then
      cygpath -w -p "$CP" > "$WORK/classpath.txt"
    else
      printf '%s' "$CP" | sed 's/:/;/g' > "$WORK/classpath.txt"
    fi
    ;;
  *)
    echo "$CP" > "$WORK/classpath.txt"
    ;;
esac
