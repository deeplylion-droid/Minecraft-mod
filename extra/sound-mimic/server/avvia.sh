#!/bin/bash
# ./avvia.sh prova   (per i microfoni)      ./avvia.sh video   (solo per registrare)
cd "$(dirname "$0")"; exec java -Xmx4G -jar server.jar nogui --world "${1:-prova}"
