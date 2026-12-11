#!/usr/bin/env bash
# Proves the trust anchor cannot be moved from outside a shipped build.
#
# Five properties can name a record, a link code, the shared folder, the KDF stretch count and the working-directory
# record candidate: dsx.buildRecord, dsx.ecosystemCode, dsx.sharedDir, dsx.ecosystemKdfIters, dsx.recordCwd. All five are
# read only through BuildFlags.testProperty, and in a release build that method must return the fallback without ever
# calling System.getProperty. This builds BuildFlags exactly as build.sh writes it, with TEST_BUILD false, and asks it for
# each property with the property set: every answer must be the fallback.
#
# The property name strings stay in the callers' constant pools even in a release jar, so "the string is absent from the
# jar" is not a valid proof of anything. The method body is, and that is what this checks.
set -u
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"
JH="${JH:-$(ls -d "$HOME"/jdk/* 2>/dev/null | sort -V | tail -1)}"
[ -x "$JH/bin/javac" ] || { echo "no JDK at $JH"; exit 2; }

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/src/com/dsx/core" "$work/classes"

# The template comes out of build.sh itself, so this test cannot drift from the build it is about.
sed -n '/cat > build\/gen\/com\/dsx\/core\/BuildFlags.java/,/^FLAGS$/p' build.sh \
  | sed '1d;$d' | sed 's/\$test_flag/false/' > "$work/src/com/dsx/core/BuildFlags.java"
grep -q 'TEST_BUILD = false' "$work/src/com/dsx/core/BuildFlags.java" || {
  echo "FAIL the release flag was not written into the generated BuildFlags"; exit 1; }

cat > "$work/src/Gate.java" <<'JAVA'
public final class Gate {
    public static void main(String[] a) {
        String[] names = {"dsx.buildRecord", "dsx.ecosystemCode", "dsx.sharedDir",
                          "dsx.ecosystemKdfIters", "dsx.recordCwd"};
        int bad = 0;
        for (String n : names) {
            String got = com.dsx.core.BuildFlags.testProperty(n, "");
            boolean ok = got.isEmpty();
            if (!ok) bad++;
            System.out.println((ok ? "PASS  " : "FAIL  ") + "a release build ignores -D" + n
                    + (ok ? "" : " (got \"" + got + "\")"));
        }
        // and the flag itself is the constant false, not a runtime read
        if (com.dsx.core.BuildFlags.TEST_BUILD) { bad++; System.out.println("FAIL  TEST_BUILD is true in a release build"); }
        else System.out.println("PASS  TEST_BUILD is false in the jar this test built");
        System.out.println(bad == 0 ? "RELEASE GATE: all checks passed" : "RELEASE GATE: " + bad + " check(s) failed");
        System.exit(bad == 0 ? 0 : 1);
    }
}
JAVA

"$JH/bin/javac" --release 17 -d "$work/classes" "$work/src/com/dsx/core/BuildFlags.java" "$work/src/Gate.java" || {
  echo "FAIL the release BuildFlags did not compile"; exit 1; }

# The five properties are set on the command line, exactly as a launcher script or a stray environment would.
"$JH/bin/java" -Ddsx.buildRecord=/tmp/hostile-record.json -Ddsx.ecosystemCode=aG9zdGlsZQ== \
  -Ddsx.sharedDir=/tmp/hostile-shared -Ddsx.ecosystemKdfIters=1 -Ddsx.recordCwd=1 \
  -cp "$work/classes" Gate
rc=$?

# A property that is gated at the call site is gated for the same reason: the flag has to be what decides, not a raw
# System.getProperty a launcher or an environment can feed. Each name here is one a shipped build must not read, and the
# only place it may appear is BuildFlags.testProperty(...).
for name in dsx.deskTheme dsx.desktopTheme dsx.capture dsx.captureFill dsx.captureScale dsx.captureExperience \
            dsx.captureElements dsx.architect dsx.detail dsx.preview dsx.sweepJpg dsx.deskCapture dsx.startMenuCapture \
            dsx.captureSurfaces dsx.captureLayer dsx.presentation dsx.pickVideoWallpaper dsx.autoApplyVideo \
            dsx.pickWallpaper dsx.pickThemeRender dsx.debug.css dsx.debug.bounds dsx.debug.rects dsx.skin \
            dsx.theme dsx.lang dsx.filesStart dsx.dialog dsx.sheetPalettes dsx.sheetArchetypes dsx.sheetArchOnly \
            dsx.sheetStep dsx.bundleAssets dsx.launchCommand dsx.playbackTest dsx.launcherDirs dsx.lock dsx.aiRoot \
            dsx.pkg.devTrustFile dsx.pkg.keyFile dsx.cacheRefreshMs; do
  if grep -rn "System.getProperty(\"$name\"" app/src/main/java --include=*.java | grep -v '/com/dsx/tools/' | grep -q .; then
    echo "FAIL $name is read with System.getProperty in product code, so a shipped build reads it"
    rc=1
  else
    echo "PASS $name is read only through BuildFlags.testProperty"
  fi
done

# The invariant, so a seventeenth property cannot appear: no product code outside BuildFlags may read a dsx.* system
# property at all. A name added tomorrow fails here before anyone remembers to add it to the list above, which is what
# makes the list a fact about the code rather than a list of names somebody maintained.
stray=$(grep -rn 'System\.getProperty("dsx\.' app/src/main/java --include=*.java | grep -v '/com/dsx/tools/' || true)
if [ -n "$stray" ]; then
  echo "FAIL  product code outside BuildFlags reads a dsx.* system property, so a shipped build reads it from outside:"
  printf '%s\n' "$stray"
  rc=1
else
  echo "PASS  no product code outside BuildFlags reads a dsx.* system property"
fi

# The CI build compiles the same product, so it must compile the same BuildFlags. Its copy used to be hand-written and
# would have gone stale the moment the class gained a method - which is what happened tonight, when the class gained
# setOwn and ownProperty and the CI build would have failed on a method that was not there. The class now comes out of
# build.sh itself, and this arm compares the two blocks so a second hand-written copy cannot creep back.
want=$(sed -n '/cat > build\/gen\/com\/dsx\/core\/BuildFlags.java <<FLAGS/,/^FLAGS$/p' build.sh | sed '1d;$d')
got=$(sed -n '/cat > build\/gen\/com\/dsx\/core\/BuildFlags.java <<FLAGS/,/^FLAGS$/p' packaging/build-ci.sh | sed '1d;$d')
if [ -n "$want" ] && [ "$want" = "$got" ]; then
  echo "PASS  packaging/build-ci.sh generates the same BuildFlags as build.sh, character for character"
else
  echo "FAIL  packaging/build-ci.sh generates a different BuildFlags from build.sh, so one of them will not compile"
  rc=1
fi

# The trust anchor itself: dsx.trustedKeysFile may name extra publisher keys and certificate fingerprints, so a shipped
# build must not read it. It is read in PublisherKeys inside a harnessPresent() guard, and that guard is the compiled
# test flag and nothing else.
if grep -q 'System.getProperty("dsx.trustedKeysFile"\|System.getProperty(EXTRA_PROPERTY' app/src/main/java/com/dsx/pkg/PublisherKeys.java \
   && grep -q 'harnessPresent()' app/src/main/java/com/dsx/pkg/PublisherKeys.java \
   && grep -A8 'private static boolean harnessPresent' app/src/main/java/com/dsx/pkg/PublisherKeys.java | grep -q 'return com.dsx.core.BuildFlags.TEST_BUILD;'; then
  echo "PASS  dsx.trustedKeysFile is read only behind harnessPresent(), which is BuildFlags.TEST_BUILD"
else
  echo "FAIL  dsx.trustedKeysFile is not behind the compiled test flag, so a shipped build could trust a key named from outside"
  rc=1
fi
if grep -rln 'dsx.trustedKeysFile' app/src/main/java --include=*.java | grep -v 'com/dsx/pkg/PublisherKeys.java' | grep -v '/com/dsx/tools/' | grep -q .; then
  echo "FAIL  dsx.trustedKeysFile is read somewhere other than PublisherKeys"
  rc=1
else
  echo "PASS  dsx.trustedKeysFile is named only in PublisherKeys outside the test tools"
fi

# The method body, read from the class this test compiled: no call to System.getProperty survives the release flag.
body=$("$JH/bin/javap" -p -c -cp "$work/classes" com.dsx.core.BuildFlags | sed -n '/testProperty/,/^$/p')
if printf '%s' "$body" | grep -q 'getProperty'; then
  echo "FAIL BuildFlags.testProperty still calls System.getProperty in a release build"; rc=1
else
  echo "PASS BuildFlags.testProperty returns the fallback and never calls System.getProperty in a release build"
fi
exit $rc
