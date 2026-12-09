#!/usr/bin/env bash
# Builds the application jar. Requires JDK 17 (javac) and the JavaFX 17 jars.
set -e
cd "$(dirname "$0")"
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
# The classifier in the jar names follows the host this runs on: -linux on the development machine,
# -win on Windows. Both are the same published artifacts, so the pattern matches either.
FXCP=$(ls "$JFX"/javafx-*-17.0.13*.jar | tr '\n' ':')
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
