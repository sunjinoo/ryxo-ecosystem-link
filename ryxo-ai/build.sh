#!/usr/bin/env bash
# Builds RYXO AI. Needs a JDK 17 or newer, the JavaFX 17 jars and PDFBox.
# Run tools/fetch-deps.sh once to put the jars in $HOME/jfx and $HOME/libs.
set -e
cd "$(dirname "$0")"
if [ -z "${JH:-}" ]; then
  JH=$(ls -d "$HOME"/jdk/jdk-2* "$HOME"/jdk/jdk-17* 2>/dev/null | head -1 || true)
fi
if [ -z "${JH:-}" ] && [ -n "${JAVA_HOME:-}" ]; then JH="$JAVA_HOME"; fi
if [ -z "${JH:-}" ]; then echo "No JDK found. Set JH=/path/to/jdk"; exit 1; fi
JFX="${JFX:-$HOME/jfx}"
LIBS="${LIBS:-$HOME/libs}"
# The classpath is built from absolute paths in the form this machine's tools expect, and handed to javac in an
# argument file, so neither the separator nor a shell's path translation can quietly drop an entry. On Windows that
# means C:\... paths joined with ';'; elsewhere POSIX paths joined with ':'.
SEP=$(bash "$(dirname "$0")/tools/cpsep.sh")
natpath() {
  if command -v cygpath >/dev/null 2>&1; then cygpath -w "$1"; else printf '%s' "$1"; fi
}
CP=""
JARS=0
for j in "$JFX"/javafx-*.jar "$LIBS"/*.jar; do
  if [ -f "$j" ]; then CP="${CP:+$CP$SEP}$(natpath "$j")"; JARS=$((JARS + 1)); fi
done
echo "dependencies: $JARS jars, javafx from $(natpath "$JFX"), libs from $(natpath "$LIBS"), separator '$SEP'"
case "$CP" in
  *javafx*) ;;
  *) echo "no JavaFX jars found in $(natpath "$JFX") (run tools/fetch-deps.sh)"; exit 1 ;;
esac
# The output directory comes first: everything below writes into it, and a fresh checkout has none.
mkdir -p build
rm -rf build/classes && mkdir -p build/classes
find app/src/main/java -name '*.java' > build/sources.txt
printf '%s' "$CP" > build/classpath.txt
printf -- '-cp\n%s\n--release\n17\n-encoding\nUTF-8\n' "$CP" > build/javac.args
"$JH/bin/javac" @build/javac.args -d build/classes @build/sources.txt
cp -r app/resources/* build/classes/
# The linking code is baked in at build time from a file kept outside the repository, the way the Desktop package
# carries its own. A code inside a downloadable package can be extracted by anyone who has the package: it stops an
# accidental cross-app link and a casual mismatch, not a determined local attacker. What protects the command path is
# the session token and the per-line edition and fingerprint checks, never the linking code.
CODE="${RYXO_ECOSYSTEM_CODE_FILE:-}"
if [ -z "$CODE" ]; then
  for candidate in "$HOME/.config/ryxo/ecosystem-code.txt" "/downloads/ecosystem-code-2d7c33dc.txt"; do
    if [ -f "$candidate" ]; then CODE="$candidate"; break; fi
  done
fi
if [ -n "$CODE" ] && [ -f "$CODE" ]; then
  cp "$CODE" build/classes/ecosystem-code.txt
  echo "linking code: baked in from a file outside the repository"
else
  echo "linking code: none found, this build cannot link (set RYXO_ECOSYSTEM_CODE_FILE)"
fi
# The self-test is a development tool, not part of the product: it leaves the jar so the shipped application carries
# no test code, and the jar stops pulling in what only the tests need (an http server, for one).
rm -rf build/test-classes && mkdir -p build/test-classes/com/ryxo/ai
if [ -d build/classes/com/ryxo/ai/test ]; then mv build/classes/com/ryxo/ai/test build/test-classes/com/ryxo/ai/; fi
"$JH/bin/jar" --create --file build/ryxo-ai.jar --main-class com.ryxo.ai.ui.Launcher -C build/classes .
echo "built build/ryxo-ai.jar with $(wc -l < build/sources.txt) source files"
