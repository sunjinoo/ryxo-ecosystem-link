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
            dsx.pkg.devTrustFile dsx.pkg.keyFile dsx.cacheRefreshMs ryxo.fps.dir; do
  if grep -rn "System.getProperty(\"$name\"" app/src/main/java --include=*.java | grep -v '/com/dsx/tools/' | grep -q .; then
    echo "FAIL $name is read with System.getProperty in product code, so a shipped build reads it"
    rc=1
  else
    echo "PASS $name is read only through BuildFlags.testProperty"
  fi
done

# The invariant, so a seventeenth property cannot appear: no product code outside BuildFlags may call
# System.getProperty at all, whatever name it is asked for. Looking for the quoted name was not enough - a constant
# indirection, System.getProperty(NAME), walked straight past it - so this looks for the call itself and allowlists the
# one legitimate line by name. The allowlist is one file and one constant, it has to be really there, and a second
# entry is a deliberate act rather than an accident.
allowed_file='app/src/main/java/com/dsx/pkg/PublisherKeys.java'
allowed_name='System.getProperty(EXTRA_PROPERTY'
product_dir="${PRODUCT_DIR:-app/src/main/java}"
if [ "$(grep -c -F "$allowed_name" "$allowed_file")" != "1" ]; then
  echo "FAIL  the allowlist names $allowed_name in $allowed_file and that line is not there exactly once, so the"
  echo "      exemption is invisible: either the line moved or a second one appeared"
  rc=1
else
  echo "PASS  the one allowed read is named: $allowed_file, $allowed_name, behind harnessPresent()"
fi
# The scan is a plain substring match in awk, not a regular expression assembled from a variable: a pattern with an
# unbalanced bracket in it makes grep exit 2 and print nothing, and a pipeline ending in "|| true" then reads as clean.
# The exit status is kept here and anything above "no matches" is a red arm, so a broken scan cannot pass for a tree.
scan="$work/getproperty.txt"
grep -rn 'System\.getProperty(' "$product_dir" --include=*.java > "$scan" 2>"$work/getproperty.err"
scan_status=$?
# The scan is substring matching in awk, not a regular expression assembled from a variable: a pattern with an
# unbalanced bracket in it makes grep exit 2, print nothing, and a pipeline ending in "|| true" then reads as clean.
# What is allowed is visible and short - the JVM's own keys, which say what machine this is rather than what the product
# should do, and the one PublisherKeys line. Anything else, including a constant that hides a name, is a failure.
awk -v f="$allowed_file" -v n="$allowed_name" -v tools="/com/dsx/tools/" \
    -v needle="System.getProperty(" \
    -v allowed_re='^"(os[.]name|os[.]version|os[.]arch|user[.]home|user[.]dir|java[.]home|java[.]class[.]path|java[.]version|java[.]vendor|file[.]encoding|line[.]separator|path[.]separator)"$' '
    {
        if (index($0, tools) > 0) next
        if (index($0, f ":") == 1 && index($0, n) > 0) next
        rest = $0
        allowed = 1
        while ((at = index(rest, needle)) > 0) {
            rest = substr(rest, at + length(needle))
            arg = rest
            sub(/[),].*$/, "", arg)
            gsub(/^[ \t]+|[ \t]+$/, "", arg)
            # every argument on the line has to be allowed: one allowed key must not buy an exemption for the call
            # beside it, which is how a line reading os.name and a hidden name came back clean
            if (arg !~ allowed_re) allowed = 0
        }
        if (!allowed) print $0
    }' "$scan" > "$work/getproperty.stray"
awk_status=$?
if [ "$scan_status" -gt 1 ] || [ "$awk_status" -ne 0 ]; then
  echo "FAIL  the scan for System.getProperty did not run (grep exit $scan_status, awk exit $awk_status), so it says"
  echo "      nothing about the tree:"
  head -5 "$work/getproperty.err"
  rc=1
elif [ ! -s "$scan" ] || [ "$(wc -l < "$scan" | tr -d ' ')" -eq 0 ]; then
  # Nothing to check is red, not green: a scan that read no call at all has not measured the tree, and a tree this size
  # always has the JVM's own reads in it.
  echo "FAIL  the scan found no System.getProperty call anywhere under $product_dir, so it says nothing about the tree"
  rc=1
elif [ -s "$work/getproperty.stray" ]; then
  echo "FAIL  product code outside BuildFlags calls System.getProperty for something that is not a JVM key, so a"
  echo "      shipped build can be told a value from outside:"
  head -20 "$work/getproperty.stray"
  rc=1
else
  echo "PASS  no product code outside BuildFlags calls System.getProperty except for the JVM's own keys"
  echo "      ($(wc -l < "$scan" | tr -d ' ') call(s) found, none outside the allowlist)"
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

# The compiled body, over the whole class rather than one method: product code now calls ownProperty and setOwn too, and
# a getProperty anywhere in this class is the same hole whichever method holds it. A reading of nothing is not a pass:
# javap printing no body means the class was not there to read.
body=$("$JH/bin/javap" -p -c -cp "$work/classes" com.dsx.core.BuildFlags 2>&1)
if ! printf '%s' "$body" | grep -q 'class com.dsx.core.BuildFlags'; then
  echo "FAIL  the compiled BuildFlags could not be read, so the body was never measured:"
  printf '%s\n' "$body" | head -5
  rc=1
else
  refs=$(printf '%s' "$body" | grep -c 'getProperty')
  if [ "$refs" -ne 0 ]; then
    echo "FAIL  the compiled release BuildFlags names getProperty $refs time(s); no method in it may reach a system"
    echo "      property in a shipped build"
    rc=1
  else
    echo "PASS  no method in the compiled release BuildFlags names getProperty: testProperty, ownProperty and setOwn"
    echo "      are all constants and map reads in a shipped build"
  fi
fi

# And the arm above only means something if it can go red. The same class is built here with the test flag true, in
# this work directory and never in the repository, and the arm has to find the call in it.
mkdir -p "$work/testsrc/com/dsx/core" "$work/testclasses"
sed -n '/cat > build\/gen\/com\/dsx\/core\/BuildFlags.java/,/^FLAGS$/p' build.sh \
  | sed '1d;$d' | sed 's/\$test_flag/true/' > "$work/testsrc/com/dsx/core/BuildFlags.java"
if ! grep -q 'TEST_BUILD = true' "$work/testsrc/com/dsx/core/BuildFlags.java"; then
  echo "FAIL  the test-flag-true BuildFlags was not written, so the arm's own failure was never measured"; rc=1
elif ! "$JH/bin/javac" --release 17 -d "$work/testclasses" "$work/testsrc/com/dsx/core/BuildFlags.java" 2>"$work/testjavac.log"; then
  echo "FAIL  the test-flag-true BuildFlags did not compile:"; head -5 "$work/testjavac.log"; rc=1
else
  testrefs=$("$JH/bin/javap" -p -c -cp "$work/testclasses" com.dsx.core.BuildFlags | grep -c 'getProperty')
  if [ "$testrefs" -ge 1 ]; then
    echo "PASS  the body arm can fail: a test-flag-true BuildFlags names getProperty $testrefs time(s), so a reading"
    echo "      of zero in the release build is a measurement and not an empty file"
  else
    echo "FAIL  the body arm cannot fail: even a test-flag-true BuildFlags shows no getProperty, so the zero above"
    echo "      proves nothing"
    rc=1
  fi
fi
exit $rc
