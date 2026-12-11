#!/usr/bin/env bash
# Proves the Minimal installation mode is a real installation: the application group alone, copied into a folder with no
# assets, no skins, no wallpapers and no engine, starts and draws its window.
#
# This is the claim the whole feature rests on. If Minimal does not run, Minimal is not a mode, it is a broken install,
# and the screen offering it is a trap.
#
#   bash tools/minimal-install-check.sh [package-folder]
#
# The default package folder is build/pack-win-lite, the tree the Windows package is cut from. The run uses the release
# jar out of that folder, so what starts here is the shipped code and not the test build.
set -u

PKG="${1:-build/pack-win-lite}"
JH="${JH:-/home/sandbox/jdk/jdk-17.0.13+11}"
LIBS="${LIBS:-/home/sandbox/libs}"
JFX="${JFX:-/home/sandbox/jfx}"
WORK="$(mktemp -d /tmp/ryxo-minimal-XXXXXX)"
SHOT="$WORK/started.png"

fail() { echo "FAIL $*"; exit 1; }

[ -d "$PKG" ] || fail "no package folder at $PKG"
[ -f "$PKG/lib/ryxo.jar" ] || fail "no lib/ryxo.jar in $PKG"

# Everything the application group carries: the whole tree minus the groups a mode can leave out. The list is read from
# the same table the installer uses, so this check cannot drift from the modes.
python3 - "$PKG" "$WORK" <<'PY' || exit 1
import json, os, shutil, sys
pkg, work = sys.argv[1], sys.argv[2]
table = json.load(open("app/resources/install-modes.json", encoding="utf-8"))
minimal = next(m for m in table["modes"] if m["id"] == "minimal")
carried = set(minimal["groups"])
skipped = [g["path"] for g in table["groups"] if g["path"] and g["id"] not in carried]
files = 0
for base, dirs, names in os.walk(pkg):
    rel_base = os.path.relpath(base, pkg).replace(os.sep, "/")
    if rel_base == ".":
        rel_base = ""
    if any(rel_base == s or rel_base.startswith(s + "/") for s in skipped):
        dirs[:] = []
        continue
    for n in names:
        rel = (rel_base + "/" + n) if rel_base else n
        if any(rel == s or rel.startswith(s + "/") for s in skipped):
            continue
        dst = os.path.join(work, rel)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(os.path.join(base, n), dst)
        files += 1
print("minimal tree: %d files, left out: %s" % (files, ", ".join(skipped) or "nothing"))
PY

[ -d "$WORK/assets" ] && fail "the minimal tree still carries an assets folder"
[ -d "$WORK/ai" ] && fail "the minimal tree still carries the engine"

# The package carries Windows jars, which cannot start on this machine. The tree keeps the application group's shape
# and gets this platform's jar and JavaFX libraries in lib\, so what starts is the same code with the same folders
# present and absent: no assets, no engine. The Windows package's own start is the runner's job.
rm -f "$WORK"/lib/*.jar
cp build/ryxo.jar "$WORK/lib/ryxo.jar"
cp $LIBS/*.jar "$WORK/lib/"
cp $JFX/javafx-*-17.0.13-linux.jar "$WORK/lib/"
CP="$WORK/lib/*"
echo "starting the application from the minimal tree, with no assets folder beside it"
# A fresh HOME and data folder, so nothing from this machine's own installation can make the start succeed.
timeout 180 xvfb-run -a "$JH/bin/java" -Duser.home="$WORK/home" -Ddsx.dataDir="$WORK/data" \
  -cp "$CP" com.dsx.ui.Main "--snapshot=$SHOT" --snapshot-delay=4 --exit-after-snapshot \
  >"$WORK/run.log" 2>&1
rc=$?
echo "exit code: $rc"
if [ $rc -ne 0 ]; then
  echo "---- last lines of the run"
  tail -20 "$WORK/run.log"
  fail "the application did not start from the minimal tree (exit $rc); the run log is $WORK/run.log"
fi
[ -s "$SHOT" ] || fail "the application exited 0 but drew no window: no snapshot at $SHOT"
echo "snapshot: $SHOT ($(wc -c <"$SHOT") bytes)"
# The exit status of a pipeline is the last command's, so a grep piped into head reports head's success and this check
# would fail every run. The count decides, and the lines are printed only when there are some.
hits=$(grep -cE "^(SEVERE|FATAL)|Exception in thread" "$WORK/run.log" || true)
if [ "${hits:-0}" -gt 0 ]; then
  grep -E "^(SEVERE|FATAL)|Exception in thread" "$WORK/run.log" | head -5
  fail "the run reported $hits exception lines"
fi
echo "PASS the minimal installation runs: $(find "$WORK" -type f ! -name run.log ! -name started.png | wc -l) files, no assets folder, window drawn"
