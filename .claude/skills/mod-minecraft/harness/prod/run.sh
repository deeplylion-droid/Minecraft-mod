#!/bin/bash
# run.sh <mod id> <phases file> [clients]: head + phases + tail, in the background, one bench at a time (log: bench/<mod id>/driver_<phases>.log)
S=${SCRATCH:?}; ID=$1; F=$2; N=${3:-2}; D=$S/bench/$ID; L=$S/bench/lib
NAME=$(basename $F .sh)
cat $L/head.sh $([ -f $D/common.sh ] && echo $D/common.sh) $F $L/tail.sh > $D/run_$NAME.sh
cp $L/stop.sh $D/stop.sh; chmod +x $D/*.sh
bash -n $D/run_$NAME.sh || exit 1
cd $D && (SCRATCH=$S ID=$ID CLIENTS=$N flock $S/forge-clients.lock bash $D/run_$NAME.sh > $D/driver_$NAME.log 2>&1 &)
echo "started: $D/driver_$NAME.log"
