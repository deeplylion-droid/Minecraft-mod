#!/bin/bash
# Come 1-SCARICA.bat, per un server Linux o Mac.
set -e; cd "$(dirname "$0")"; mkdir -p mods
echo "Scarico il server ufficiale di Fabric per la 26.4.1..."; curl -fL --retry 3 -o "server.jar" "https://meta.fabricmc.net/v2/versions/loader/26.4.1/0.20.1/2.0.1/server/jar"
echo "Scarico Fabric API..."; curl -fL --retry 3 -o "mods/fabric-api-0.170.1+26.4.1.jar" "https://cdn.modrinth.com/data/P7dR8mSH/versions/PBs6hru1/fabric-api-0.170.1%2B26.4.1.jar"
echo "f12968c58ba86ada3840f3cab59db7e695974498b7aa85f7b8c759201a1f977b  mods/fabric-api-0.170.1+26.4.1.jar" | sha256sum -c -
echo "Scarico Simple Voice Chat..."; curl -fL --retry 3 -o "mods/voicechat-fabric-2.6.28+26.4.1.jar" "https://cdn.modrinth.com/data/9eGKb6K1/versions/yAnufIxa/voicechat-fabric-2.6.28%2B26.4.1.jar"
echo "2fcb7b15313792ce2addab4485d989f27579401cd2ae55178f60bee3406d56cf  mods/voicechat-fabric-2.6.28+26.4.1.jar" | sha256sum -c -
echo "Scarico Sound Mimic..."; curl -fL --retry 3 -o "mods/soundmimic-1.0.6-26.4-fabric.jar" "https://edge.forgecdn.net/files/10710/547/soundmimic-1.0.6-26.4-fabric.jar"
echo "30b384c70f5c16996e8c573339ac4281610fe4129e41a2536217d897cdc9a206  mods/soundmimic-1.0.6-26.4-fabric.jar" | sha256sum -c -
echo "Fatto. Ora: ./avvia.sh prova   oppure   ./avvia.sh video"
