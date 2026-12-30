#!/bin/bash
# Production-like run: the official server launcher + Mario (Xvfb :77, Vulkan) + Luigi (Xvfb :78, OpenGL), started with Knot.
S=${SCRATCH:?}
D=$S/bench/${ID:?}
SRV=$D/srv; A=$D/cliA; B=$D/cliB; C=$D/cliC
OUT=$D/out-$(date +%H%M%S)
JDK=${JDK:?}
export JAVA_HOME=$JDK PATH=$JDK/bin:$PATH XDG_RUNTIME_DIR=/tmp/xdg-test LIBGL_ALWAYS_SOFTWARE=1
mkdir -p $XDG_RUNTIME_DIR $OUT
echo $$ > $D/driver.pid
say() { echo "[driver $(date +%H:%M:%S)] $*"; }
for r in $A $B $C; do rm -f $r/ftest_cmd.txt; [ -d $r/screenshots ] && mv $r/screenshots $OUT/old-shots-$(basename $r); mkdir -p $r/screenshots; done
[ -d $SRV/world ] && [ "$KEEP_WORLD" != "1" ] && mv $SRV/world $OUT/old-world
LA=$OUT/mario.log; LB=$OUT/luigi.log; LC=$OUT/wario.log; LS=$OUT/server.log
rm -f $SRV/console.in; mkfifo $SRV/console.in
(sleep 7200 > $SRV/console.in) &
KEEP=$!
(cd $SRV && exec timeout 5400 java -Xmx3G -jar fabric-server-launch.jar nogui < console.in > $LS 2>&1) &
SPID=$!
con() { for l in "$@"; do echo "$l" > $SRV/console.in; sleep 0.15; done; }
for i in $(seq 1 900); do grep -q "Done (" $LS 2>/dev/null && break; kill -0 $SPID 2>/dev/null || break; sleep 1; done
grep -q "Done (" $LS || { say "server did not start"; tail -40 $LS; kill $SPID $KEEP; exit 1; }
say "server up"
Xvfb :77 -screen 0 1280x720x24 +extension GLX +render -noreset > $OUT/xvfb77.log 2>&1 &
X1=$!
Xvfb :78 -screen 0 1280x720x24 +extension GLX +render -noreset > $OUT/xvfb78.log 2>&1 &
X2=$!
sleep 2
LVP=$(ls /usr/share/vulkan/icd.d/lvp_icd*.json 2>/dev/null | head -1)
CP=$(cat $S/bench/classpath.txt); INDEX=$(cat $S/bench/assetindex.txt)
client() { # client <dir> <name> <display> <log> [width height]   (with a PulseAudio of his own when /tmp/pa_a, pa_b, pa_c are there: his headphones and his microphone)
  local pa=/tmp/pa_$(case $2 in Mario) echo a;; Luigi) echo b;; *) echo c;; esac)/native
  (cd $1 && [ -S $pa ] && export PULSE_SERVER=unix:$pa ALSOFT_DRIVERS=pulse; VK_ICD_FILENAMES=$LVP DISPLAY=$3 exec timeout 5400 java -Xmx2560M -XX:StackShadowPages=32 --enable-native-access=ALL-UNNAMED \
    --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -Dorg.lwjgl.system.SharedLibraryExtractPath=$1/natives -Djna.tmpdir=$1/natives \
    -Dio.netty.native.workdir=$1/natives -Dminecraft.launcher.brand=test -Dminecraft.launcher.version=1 -cp "$CP" \
    net.fabricmc.loader.impl.launch.knot.KnotClient --username $2 --version fabric-loader-test --gameDir $1 \
    --assetsDir /root/.gradle/caches/fabric-loom/assets --assetIndex $INDEX --uuid $(cat $D/uuid_$2) --accessToken 0 --versionType release \
    --width ${5:-1280} --height ${6:-720} --quickPlayMultiplayer localhost:25565 > $4 2>&1) &
}
client $A Mario :77 $LA; CA=$!
sleep 20
client $B Luigi :78 $LB; CB=$!
if [ "${CLIENTS:-2}" = 3 ]; then
  Xvfb :79 -screen 0 854x480x24 +extension GLX +render -noreset > $OUT/xvfb79.log 2>&1 &
  X3=$!
  sleep 15
  client $C Wario :79 $LC 854 480; CC=$!
fi

declare -A MARK
waitlog() { # <file> <pattern> <seconds>: waits for a NEW line matching the pattern
  local f=$1 p=$2 key="$1|$2"
  for i in $(seq 1 $(( $3 * 2 ))); do
    local n=$(grep -ac -- "$p" $f 2>/dev/null)
    [ "$n" -gt "${MARK[$key]:-0}" ] && { MARK[$key]=$n; return 0; }
    sleep 0.5
  done
  say "TIMEOUT waiting for '$p' in $(basename $f)"; return 1
}
disp() { case $1 in A) echo :77;; B) echo :78;; *) echo :79;; esac; }
rundir() { case $1 in A) echo $A;; B) echo $B;; *) echo $C;; esac; }
logf() { case $1 in A) echo $LA;; B) echo $LB;; *) echo $LC;; esac; }
win() { DISPLAY=$(disp $1) xdotool search --onlyvisible --name "Minecraft" 2>/dev/null | head -1; }
key() { local W=$(win $1); DISPLAY=$(disp $1) xdotool windowfocus --sync $W 2>/dev/null; DISPLAY=$(disp $1) xdotool key $2; sleep 0.3; }
typeline() { local W=$(win $1); DISPLAY=$(disp $1) xdotool windowfocus --sync $W 2>/dev/null; DISPLAY=$(disp $1) xdotool key t; sleep 0.7; DISPLAY=$(disp $1) xdotool type --delay 40 "$2"; sleep 0.4; }
enter() { DISPLAY=$(disp $1) xdotool key Return; sleep 0.8; }
click() { local W=$(win $1); DISPLAY=$(disp $1) xdotool mousemove --window $W $2 $3; sleep 0.3; DISPLAY=$(disp $1) xdotool click 1; sleep 0.6; }
guiclick() { click $1 $(( $2 * 2 )) $(( $3 * 2 )); }
do_() { local who=$1; shift; local f=$(rundir $who)/ftest_cmd.txt; for i in $(seq 1 50); do [ -f $f ] || break; sleep 0.1; done; for l in "$@"; do echo "$l" >> $f.tmp; done; mv $f.tmp $f; sleep 0.7; }
cmd() { local who=$1; shift; local lines=(); for c in "$@"; do lines+=("cmd $c"); done; do_ $who "${lines[@]}"; }
shot() { do_ $1 "shot $2"; sleep 1.0; }
burst() { do_ $1 "burst $2 $3 $4"; }
status() { do_ $1 status; sleep 0.3; grep -a "\[ctest\] st " $(logf $1) | tail -1 | sed "s/^.*\[ctest\] /[$1] /"; }
button() { grep -a "\[ctest\] screen " $(logf $1) | tail -1 | tr '|' '\n' | grep "button '[^']*$2" | head -1 | awk '{ n=NF; print int($(n-3) + $(n-1)/2), int($(n-2) + $n/2) }'; }
press() { do_ $1 screen; sleep 0.8; local P=$(button $1 "$2"); [ -z "$P" ] && { say "no button '$2'"; return 1; }; guiclick $1 $P; say "$1 pressed '$2' at $P"; }
ask() { do_ $1 "$2"; sleep 0.4; grep -a "\[ctest\] ${2%% *}" $(logf $1) | tail -1 | sed "s/^.*\[ctest\] /[$1] /"; } # ask <who> <command>: the last line the test mod wrote for it
focus() { local W=$(win $1); DISPLAY=$(disp $1) xdotool windowfocus --sync $W 2>/dev/null; }
use() { focus $1; DISPLAY=$(disp $1) xdotool click 3; sleep 0.5; }
hit() { focus $1; DISPLAY=$(disp $1) xdotool click 1; sleep 0.5; }
mdown() { focus $1; DISPLAY=$(disp $1) xdotool mousedown $2; }
mup() { DISPLAY=$(disp $1) xdotool mouseup $2; sleep 0.2; }
down() { focus $1; DISPLAY=$(disp $1) xdotool keydown $2; }
up() { DISPLAY=$(disp $1) xdotool keyup $2; sleep 0.2; }
hold() { down $1 $2; sleep $3; up $1 $2; }
rguiclick() { local W=$(win $1); DISPLAY=$(disp $1) xdotool mousemove --window $W $(( $2 * 2 )) $(( $3 * 2 )); sleep 0.3; DISPLAY=$(disp $1) xdotool click 3; sleep 0.6; }
hover() { local W=$(win $1); DISPLAY=$(disp $1) xdotool mousemove --window $W $(( $2 * 2 )) $(( $3 * 2 )); sleep 0.4; }
srvlast() { grep -a "$1" $LS | tail -${2:-1} | sed 's/^.*INFO\]: //'; }
P() { awk -v a="$1" -v b="$2" 'BEGIN{print a+b}'; }

say "waiting for both players"
waitlog $LS "Mario joined the game" 600 || { tail -40 $LA; }
waitlog $LS "Luigi joined the game" 600 || { tail -40 $LB; }
[ "${CLIENTS:-2}" = 3 ] && { waitlog $LS "Wario joined the game" 600 || tail -40 $LC; }
sleep 10
