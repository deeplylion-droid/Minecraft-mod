#!/bin/bash
# microfoni.sh: one PulseAudio for each test client (A, B, C), with virtual headphones ("spk") and a virtual microphone ("mic").
# Run it before restart.sh: lib/head.sh gives each client its own if the socket /tmp/pa_a|b|c/native is there.
# Then, in the phases:   pa A paplay --device=mic voice.wav      Mario says this in the voice chat (waits until it is over)
#                        pa B parec --device=spk.monitor --file-format=wav out.wav      what Luigi hears (stop it with timeout)
# Needs: apt-get install -y pulseaudio pulseaudio-utils
for x in a b c; do
  if [ -S /tmp/pa_$x/native ] && PULSE_SERVER=unix:/tmp/pa_$x/native pactl info >/dev/null 2>&1; then echo "$x: already there"; continue; fi
  mkdir -p /tmp/pa_$x/{run,state}; chmod 700 /tmp/pa_$x/run
  PULSE_RUNTIME_PATH=/tmp/pa_$x/run PULSE_STATE_PATH=/tmp/pa_$x/state pulseaudio -n --daemonize=yes --exit-idle-time=-1 --use-pid-file=no \
    -L "module-native-protocol-unix socket=/tmp/pa_$x/native auth-anonymous=1" \
    -L "module-null-sink sink_name=spk rate=48000 channels=2" -L "module-null-sink sink_name=mic rate=48000 channels=1" 2>&1 | grep -v root
  sleep 0.6
  PULSE_SERVER=unix:/tmp/pa_$x/native pactl set-default-sink spk
  PULSE_SERVER=unix:/tmp/pa_$x/native pactl set-default-source mic.monitor
  echo "$x: ready"
done
