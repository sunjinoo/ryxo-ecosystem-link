#!/usr/bin/env bash
# The Linux launcher must put only the jars this build shipped on the classpath.
#
# A Linux upgrade is a person unzipping a newer package over an older folder, which merges: a jar the newer package
# does not ship stays on disk. With a wildcard on the classpath the app then loads a larger edition's code, and the
# failure shows up later as a crash in a class nobody can explain. This builds a package folder with a stale jar in
# lib, writes the launcher with the build's own script, and asks a real JVM two things: can it find the application,
# and can it find the stale class. The answers come from the JVM, not from reading the launcher.
set -uo pipefail

ROOT=$(cd -- "$(dirname -- "$0")/.." && pwd)
JH=${JH:-$HOME/jdk/jdk-17.0.21.1+2}
JAVA="$JH/bin/java"
JAVAC="$JH/bin/javac"
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
FAIL=0
pass() { echo "PASS $1"; }
fail() { echo "FAIL $1"; FAIL=$((FAIL + 1)); }

APP="$WORK/app"
mkdir -p "$APP/lib" "$APP/runtime/bin" "$WORK/probe/src/stale" "$WORK/probe/classes"
cp "$ROOT/build/ryxo.jar" "$APP/lib/ryxo.jar"
cp "$(ls "$HOME"/libs/jna-5.15.0.jar)" "$APP/lib/jna-5.15.0.jar"
ln -s "$JAVA" "$APP/runtime/bin/java"

# 1. the launcher the build writes, from the jars the build shipped
bash "$ROOT/packaging/write-linux-launcher.sh" "$APP" runtime/bin/java || fail "the launcher could not be written"
[ -x "$APP/bin/ryxo" ] && pass "the launcher is written and executable" || fail "the launcher is missing"

# 2. now the upgrade: an older, larger package's jar is left behind in lib
mkdir -p "$WORK/stale/stale"
cat > "$WORK/stale/stale/Marker.java" <<'JAVA'
package stale;
public final class Marker { public static final String NOTE = "a jar from a larger edition"; }
JAVA
"$JAVAC" -d "$WORK/stale/classes" "$WORK/stale/stale/Marker.java" || fail "the stale class could not be built"
(cd "$WORK/stale/classes" && "$JH/bin/jar" cf "$APP/lib/javafx-media.jar" stale) || fail "the stale jar could not be packed"
[ -f "$APP/lib/javafx-media.jar" ] && pass "a stale jar from a larger edition sits in lib"

# 3. ask the JVM the launcher would start
cat > "$WORK/probe/src/CpProbe.java" <<'JAVA'
public final class CpProbe {
    public static void main(String[] a) {
        System.out.println("CLASSPATH " + System.getProperty("java.class.path"));
        try {
            Class.forName("com.dsx.ui.Main");
            System.out.println("APP yes");
        } catch (Throwable t) {
            System.out.println("APP no " + t);
        }
        try {
            Class.forName("stale.Marker");
            System.out.println("STALE yes");
        } catch (Throwable t) {
            System.out.println("STALE no");
        }
    }
}
JAVA
"$JAVAC" -d "$WORK/probe/classes" "$WORK/probe/src/CpProbe.java" || fail "the probe could not be built"

CP=$(sed -n 's/^CP="\(.*\)"$/\1/p' "$APP/bin/ryxo")
[ -n "$CP" ] && pass "the launcher carries a named classpath" || fail "the launcher has no classpath line"
CP_REAL=${CP//\$HERE/$APP}
OUT=$("$JAVA" -cp "$CP_REAL:$WORK/probe/classes" CpProbe 2>&1)
echo "$OUT" | grep -q '^APP yes' && pass "the named classpath still finds the application" \
    || fail "the named classpath does not find the application: $OUT"
echo "$OUT" | grep -q '^STALE no' && pass "the stale jar's class is not on the classpath" \
    || fail "the stale jar's class was loadable: $OUT"
case "$CP" in
    *'*'*) fail "the classpath still carries a wildcard: $CP" ;;
    *) pass "the classpath names jars, not a folder" ;;
esac

echo "$( [ "$FAIL" -eq 0 ] && echo ALL PASS || echo "$FAIL FAILED" )"
exit $([ "$FAIL" -eq 0 ] && echo 0 || echo 1)
