# A live bench: server and clients stay up and take phases one file at a time from <mod id>/queue (written by live.sh).
mkdir -p $D/queue $D/done; rm -f $D/queue/*
say "== live: ready"
while [ ! -f $D/queue/stop ]; do
  for f in $(ls $D/queue/*.sh 2>/dev/null | sort); do
    say ">> $(basename $f .sh)"; source $f; mv $f $D/done/; say "<< $(basename $f .sh)"
  done
  sleep 0.4
done
rm -f $D/queue/stop; say "== live: over"
