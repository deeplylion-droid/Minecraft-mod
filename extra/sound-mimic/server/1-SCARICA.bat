@echo off
rem Scarica il server 26.4.1 e le tre mod dai loro siti ufficiali. Si fa una volta sola.
cd /d "%~dp0"
title Sound Mimic - scarico i file
if not exist mods mkdir mods
echo.
echo Scarico il server ufficiale di Fabric per la 26.4.1...
curl -fL --retry 3 -o "server.jar" "https://meta.fabricmc.net/v2/versions/loader/26.4.1/0.20.1/2.0.1/server/jar" || goto errore
echo.
echo Scarico Fabric API...
curl -fL --retry 3 -o "mods\fabric-api-0.170.1+26.4.1.jar" "https://cdn.modrinth.com/data/P7dR8mSH/versions/PBs6hru1/fabric-api-0.170.1%%2B26.4.1.jar" || goto errore
certutil -hashfile "mods\fabric-api-0.170.1+26.4.1.jar" SHA256 | findstr /i "f12968c58ba86ada3840f3cab59db7e695974498b7aa85f7b8c759201a1f977b" >nul || goto errore
echo.
echo Scarico Simple Voice Chat...
curl -fL --retry 3 -o "mods\voicechat-fabric-2.6.28+26.4.1.jar" "https://cdn.modrinth.com/data/9eGKb6K1/versions/yAnufIxa/voicechat-fabric-2.6.28%%2B26.4.1.jar" || goto errore
certutil -hashfile "mods\voicechat-fabric-2.6.28+26.4.1.jar" SHA256 | findstr /i "2fcb7b15313792ce2addab4485d989f27579401cd2ae55178f60bee3406d56cf" >nul || goto errore
echo.
echo Scarico Sound Mimic...
curl -fL --retry 3 -o "mods\soundmimic-1.0.6-26.4-fabric.jar" "https://edge.forgecdn.net/files/10710/547/soundmimic-1.0.6-26.4-fabric.jar" || goto errore
certutil -hashfile "mods\soundmimic-1.0.6-26.4-fabric.jar" SHA256 | findstr /i "30b384c70f5c16996e8c573339ac4281610fe4129e41a2536217d897cdc9a206" >nul || goto errore
echo.
echo FATTO. Ora leggi il punto 2 di LEGGIMI.txt.
pause
exit /b 0
:errore
echo.
echo NON E' ANDATA: un file non si e' scaricato bene. Controlla internet e riprova.
echo Se continua, i link per scaricarli a mano sono in fondo a LEGGIMI.txt.
pause
exit /b 1
