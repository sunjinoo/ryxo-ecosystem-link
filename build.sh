#!/usr/bin/env bash
# Builds the application jar. Requires JDK 17 (javac) and the JavaFX 17 jars.
set -e
cd "$(dirname "$0")"
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
# The JavaFX jars carry the platform's natives, so the classifier follows the platform being built. FX_PLATFORM
# overrides it; otherwise a Windows shell (MSYS, MINGW, Cygwin) means win and anything else means linux.
if [ -z "${FX_PLATFORM:-}" ]; then
  case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) FX_PLATFORM=win ;; *) FX_PLATFORM=linux ;; esac
fi
for m in base graphics controls media; do
  if [ ! -f "$JFX/javafx-$m-17.0.13-$FX_PLATFORM.jar" ]; then
    echo "missing JavaFX module for $FX_PLATFORM: $JFX/javafx-$m-17.0.13-$FX_PLATFORM.jar" >&2
    exit 3
  fi
done
FXCP=$(ls "$JFX"/javafx-*-17.0.13-"$FX_PLATFORM".jar | tr '\n' ':')
CP="$FXCP$(ls "$LIBS"/*.jar | tr '\n' ':')"
rm -rf build/classes && mkdir -p build/classes
find app/src/main/java -name '*.java' > build/sources.txt
"$JH/bin/javac" --release 17 -encoding UTF-8 -cp "$CP" -d build/classes @build/sources.txt
cp -r app/resources/* build/classes/
# The linking code ships inside the package for the editions that carry it, so a fresh install links with nothing
# provisioned and no system property set. The property and the file in the data folder stay as overrides.
if [ -n "${ECOSYSTEM_CODE_FILE:-}" ]; then
  cp "$ECOSYSTEM_CODE_FILE" build/classes/ecosystem-code.txt
  echo "baked the linking code from $ECOSYSTEM_CODE_FILE"
fi
if [ -n "${EXCLUDE:-}" ]; then
  # An edition leaves pages out of the package itself: the class files are removed before the jar is made.
  for pat in $EXCLUDE; do
    find build/classes -name "$pat" -print -delete | sed 's/^/  cut /'
  done
fi
if [ -n "${EDITION:-}" ]; then
  printf '%s' "$EDITION" > build/classes/edition.txt
  echo "baking edition: $EDITION"
fi
mkdir -p build/classes/META-INF
"$JH/bin/jar" --create --file build/ryxo.jar --main-class com.dsx.ui.Main -C build/classes .
echo "built build/ryxo.jar"
