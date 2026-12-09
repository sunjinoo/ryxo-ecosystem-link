#!/usr/bin/env bash
# Proves what a buyer gets on a fresh machine: unpack each package, start it with an empty data folder, and ask the
# packaged jar whether it carries the linking code. Nothing is provisioned and no property is set, so this is the
# state a new install is in.
set -u
cd "$(dirname "$0")/.."
JH="${JH:-$HOME/jdk/jdk-17.0.21.1+2}"
DIST="${DIST:-dist}"
work=$(mktemp -d)
mkdir -p "$work/probe"
cat > "$work/probe/LinkProbe.java" <<'JAVA'
public class LinkProbe {
    public static void main(String[] a) throws Exception {
        try {
            Class<?> c = Class.forName("com.dsx.integration.EcosystemLink");
            Object code = c.getMethod("code").invoke(null);
            System.out.println("EcosystemLink class=present linking-code="
                    + (code == null ? "absent" : "present (" + ((byte[]) code).length + " bytes)"));
        } catch (ClassNotFoundException e) {
            System.out.println("EcosystemLink class=absent linking-code=absent");
        }
    }
}
JAVA
"$JH/bin/javac" -d "$work/probe" "$work/probe/LinkProbe.java" || exit 1
fail=0
for zip in "$DIST"/ryxo-1.0.0-*-linux-x64.zip; do
  edition=$(basename "$zip" | sed 's/ryxo-1.0.0-//; s/-linux-x64.zip//')
  mkdir -p "$work/$edition" "$work/data-$edition"
  unzip -p "$zip" ryxo/lib/ryxo.jar > "$work/$edition/ryxo.jar" || { echo "FAIL  $edition: no jar in the package"; fail=1; continue; }
  line=$("$JH/bin/java" -Ddsx.home="$work/data-$edition" -cp "$work/probe:$work/$edition/ryxo.jar" LinkProbe)
  echo "$edition: $line"
  case "$edition" in
    lite)
      echo "$line" | grep -q "linking-code=absent" || { echo "FAIL  lite carries a linking code"; fail=1; } ;;
    *)
      echo "$line" | grep -q "linking-code=present" || { echo "FAIL  $edition has no linking code on a fresh install"; fail=1; } ;;
  esac
done
rm -rf "$work"
[ "$fail" = 0 ] && echo "LINK CODE IN PACKAGES: every edition ships what it should" || echo "LINK CODE IN PACKAGES: failed"
exit "$fail"
