#!/bin/bash
# live.sh <mod id> <seconds> < phases     runs these phases on the live bench and prints what they say (waits at most <seconds>)
# live.sh <mod id> stop                   ends the live bench
D=${SCRATCH:?}/bench/$1; L=$(ls -t $D/driver_live*.log | head -1)
[ "$2" = stop ] && { touch $D/queue/stop; echo "stopping"; exit 0; }
N=$(date +%H%M%S)_$RANDOM; cat > $D/queue/$N.tmp; bash -n $D/queue/$N.tmp || exit 1; mv $D/queue/$N.tmp $D/queue/$N.sh
for i in $(seq 1 $(( $2 * 2 ))); do grep -q "<< $N" $L && break; sleep 0.5; done
sed -n "/>> $N/,\$p" $L | grep -v ">> $N\|<< $N"
grep -q "<< $N" $L || echo "(still running)"
