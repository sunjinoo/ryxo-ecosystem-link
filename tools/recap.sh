set -u
export PATH=/usr/local/bin:/usr/bin:/bin:/opt/instinct/media/bin
JH=$HOME/jdk/jdk-17.0.21.1+2; JFX=$HOME/jfx; LIBS=$HOME/libs
CP="build/ryxo.jar:$(ls $JFX/javafx-*-17.0.13-linux.jar|tr '\n' ':')$(ls $LIBS/*.jar|tr '\n' ':')"
pkill -x Xvfb 2>/dev/null; sleep 0.5; rm -f /tmp/.X99-lock
Xvfb :99 -screen 0 2700x1800x24 >/tmp/xvfb.log 2>&1 &
sleep 2
VIEWS="dashboard themes studio desktop gaming automation plugins assistant system settings about"
for v in $VIEWS; do
  DISPLAY=:99 $JH/bin/java -Dprism.order=sw -Dfile.encoding=UTF-8 -Ddsx.capture=1 -cp "$CP" com.dsx.ui.Main \
    --snapshot=/downloads/site-shots/lin-raw/$v.png --snapshot-delay=4 --size=2048x1280 --exit-after-snapshot --view=$v >/tmp/rl-$v.log 2>&1
  echo "captured $v"
done
pkill -x Xvfb 2>/dev/null
for v in $VIEWS; do
  [ -s /downloads/site-shots/lin-raw/$v.png ] && python3 tools/site-shots.py /downloads/site-shots/lin-raw/$v.png /downloads/site-shots/linux/$v.png --frame bare >/dev/null
done
echo composed
