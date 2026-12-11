
# The capture switches this script passes are developer switches, read only in a test build: a shipped build ignores
# them on purpose. Build one here rather than writing an empty capture.
if [ ! -f build/test-build.flag ]; then
  echo "building a test build first: the capture switches are only read there" >&2
  DSX_TEST_BUILD=1 ./build.sh >/dev/null 2>&1 || { echo "the test build failed" >&2; exit 1; }
fi
set -u
# Renders every desktop theme to a PNG for the review gallery.
# usage: capture-themes.sh <display-number> <out-dir> <theme numbers...>
export PATH=/usr/local/bin:/usr/bin:/bin:/opt/instinct/media/bin
JH=$HOME/jdk/jdk-17.0.21.1+2; JFX=$HOME/jfx; LIBS=$HOME/libs
CP="build/ryxo.jar:$(ls $JFX/javafx-*-17.0.13-linux.jar|tr '\n' ':')$(ls $LIBS/*.jar|tr '\n' ':')"
DISP="$1"; OUT="$2"; shift 2
mkdir -p "$OUT"
Xvfb ":$DISP" -screen 0 1400x900x24 >/tmp/xvfb-$DISP.log 2>&1 &
XPID=$!
sleep 1.2
for n in "$@"; do
  key=$(printf "%02d" "$n")
  [ -f "$OUT/$key.png" ] && continue
  DISPLAY=":$DISP" $JH/bin/java -Dprism.order=sw -Dfile.encoding=UTF-8 -Ddsx.capture=1 -cp "$CP" com.dsx.ui.Main \
    --snapshot="$OUT/$key.png" --snapshot-delay=2 --size=1280x720 --exit-after-snapshot --desk-capture="$key" \
    >/tmp/capture-$DISP-$key.log 2>&1
done
kill $XPID 2>/dev/null
ls "$OUT" | wc -l
