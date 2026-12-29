#!/bin/bash
# restart.sh <mod folder> <mod id> <level> <clients> [extra jars]: builds the mod, waits for the old live bench to end, sets up and starts a new one
S=${SCRATCH:?}; M=$1; ID=$2; LEVEL=$3; N=$4; shift 4; B=$S/bench; D=$B/$ID
(cd /home/user/Minecraft-mod/mods/$M && timeout 150 ./gradlew build --offline -q 2>&1 | grep -v "JAVA_\|Note:" | grep -A3 "error:\|FAILED" | head -30)
for i in $(seq 1 60); do [ -f $D/driver.pid ] || break; sleep 1; done
[ -f $D/driver.pid ] && $D/stop.sh
$B/setup.sh $M $ID $LEVEL ${SEED:-8675309} "$@" 2>&1 | grep "jar:\|error\|MISSING"
K=$(ls $D/driver_live*.log 2>/dev/null | wc -l); cp $B/lib/live.phases.sh $D/live$((K+1)).sh
$B/run.sh $ID $D/live$((K+1)).sh $N
