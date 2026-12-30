#!/bin/bash
# setup.sh <mod folder name> <mod id> <level-type> <seed> [extra jars for everybody...]
# A production-like bench in $SCRATCH/bench/<mod id>: the official Fabric server launcher and two (or three) clients
# started the way a launcher does (Knot, the libraries of the version's JSON), with the built jar + the test mod.
# First: prepare.sh (once), and in $SCRATCH/bench/jars/ the Fabric API jar that players use.
S=${SCRATCH:?}; export JAVA_HOME=${JDK:?}; M=$1; ID=$2; LEVEL=$3; SEED=$4; shift 4
H=/home/user/Minecraft-mod/.claude/skills/mod-minecraft/harness
B=$S/bench; D=$B/$ID; MOD=/home/user/Minecraft-mod/mods/$M
JAR=$(ls -t $MOD/build/libs/$ID-*.jar | grep -v sources | head -1)
API=$(ls -t $B/jars/fabric-api-*.jar | head -1)
echo "jar: $JAR"
# the test mod, with this mod's extra commands (bench/extra/<mod id>.java, if there is one)
cp $([ -f $B/extra/$ID.java ] && echo $B/extra/$ID.java || echo $H/ctest/src/main/java/ctest/Extra.java) $B/ctest/src/main/java/ctest/Extra.java
for f in gradlew gradle; do [ -e $B/ctest/$f ] || cp -r $MOD/$f $B/ctest/; done
(cd $B/ctest && chmod +x gradlew && ./gradlew build --offline -q -PmodJar=$JAR 2>&1 | grep -v "JAVA_\|Note:")
ls -la $B/ctest/build/libs/ctest-1.0.0.jar || exit 1
mkdir -p $D/srv/mods $D/srv/config
[ -f $D/srv/fabric-server-launch.jar ] || cp -r $S/prodsrv/. $D/srv/
echo "eula=true" > $D/srv/eula.txt
touch $D/srv/$ID.debug
sed -e "s/^level-type=.*/level-type=$(echo $LEVEL | sed 's#:#\\\\:#')/" -e "s/^level-seed=.*/level-seed=$SEED/" -e 's/^difficulty=.*/difficulty=normal/' \
    $H/server.properties > $D/srv/server.properties
cp $H/ops.json $D/srv/ops.json
rm -f $D/srv/mods/*.jar
cp $API $JAR "$@" $D/srv/mods/
for c in cliA cliB cliC; do
  mkdir -p $D/$c/mods $D/$c/natives $D/$c/screenshots
  rm -f $D/$c/mods/*.jar
  cp $API $JAR "$@" $B/ctest/build/libs/ctest-1.0.0.jar $D/$c/mods/
  [ -f $D/$c/options.txt ] || cp $H/options.txt $D/$c/options.txt
  sed -i -e 's/^graphicsPreset:.*/graphicsPreset:"custom"/' -e 's/^renderDistance:.*/renderDistance:5/' -e 's/^simulationDistance:.*/simulationDistance:5/' -e 's/^preferredGraphicsBackend:.*/preferredGraphicsBackend:"opengl"/' $D/$c/options.txt
done
sed -i 's/^preferredGraphicsBackend:.*/preferredGraphicsBackend:"vulkan"/' $D/cliA/options.txt   # (needs mesa-vulkan-drivers)
[ -n "$VIEWER_MODS" ] && cp $VIEWER_MODS $D/cliA/mods/   # what the players use (VIEWER_MODS="<sodium.jar> <iris.jar>"): client A looks at the others through them
python3 - $D <<'PY'
import sys,uuid,hashlib
D=sys.argv[1]
for n in ('Mario','Luigi','Wario'):
    h=bytearray(hashlib.md5(('OfflinePlayer:'+n).encode()).digest()); h[6]=h[6]&0x0f|0x30; h[8]=h[8]&0x3f|0x80
    open(D+'/uuid_'+n,'w').write(uuid.UUID(bytes=bytes(h)).hex)
PY
grep "level-type\|level-seed\|difficulty" $D/srv/server.properties; ls $D/srv/mods $D/cliA/mods
tr ':' '\n' < $B/classpath.txt | while read f; do [ -f "$f" ] || echo "MISSING $f"; done | head
