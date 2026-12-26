#!/bin/bash
# stops the running driver and everything it started (server, clients, Xvfb)
D=$(dirname "$(realpath "$0")")
[ -f $D/driver.pid ] || { echo "no driver"; exit 0; }
P=$(cat $D/driver.pid)
tree() { local c; for c in $(ps -o pid= --ppid $1); do tree $c; echo $c; done; }
K=$(tree $P)
kill $P 2>/dev/null; sleep 0.5
kill $K 2>/dev/null; sleep 6
for p in $K; do kill -0 $p 2>/dev/null && kill -9 $p 2>/dev/null; done
rm -f $D/driver.pid
echo stopped
