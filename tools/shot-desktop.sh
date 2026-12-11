
# The capture switches this script passes are developer switches, read only in a test build: a shipped build ignores
# them on purpose. Build one here rather than writing an empty capture.
if [ ! -f build/test-build.flag ]; then
  echo "building a test build first: the capture switches are only read there" >&2
  DSX_TEST_BUILD=1 ./build.sh >/dev/null 2>&1 || { echo "the test build failed" >&2; exit 1; }
fi
set -u
# Renders one desktop theme from the running application at 2048x1280 and saves a PNG.
export PATH=/usr/local/bin:/usr/bin:/bin:/opt/instinct/media/bin
JH=$HOME/jdk/jdk-17.0.21.1+2; JFX=$HOME/jfx; LIBS=$HOME/libs
CP="build/ryxo.jar:$(ls $JFX/javafx-*-17.0.13-linux.jar|tr '\n' ':')$(ls $LIBS/*.jar|tr '\n' ':')"
THEME="$1"; OUT="$2"
pkill -x Xvfb 2>/dev/null; sleep 0.5; rm -f /tmp/.X99-lock
Xvfb :99 -screen 0 2700x1800x24 >/tmp/xvfb.log 2>&1 &
sleep 2
DISPLAY=:99 $JH/bin/java -Dprism.order=sw -Dfile.encoding=UTF-8 -Ddsx.capture=1 -cp "$CP" com.dsx.ui.Main \
  --snapshot="$OUT" --snapshot-delay=7 --size=2048x1280 --exit-after-snapshot --view=desktop --desk-theme="$THEME" >/tmp/shot-desk.log 2>&1
pkill -x Xvfb 2>/dev/null
ls -l "$OUT" 2>/dev/null | tail -1
