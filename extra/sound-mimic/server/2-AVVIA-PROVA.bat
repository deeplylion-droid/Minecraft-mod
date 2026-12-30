@echo off
rem Il mondo per provare i microfoni: qui si puo rovinare tutto.
cd /d "%~dp0"
title Sound Mimic - mondo prova
java -Xmx4G -jar server.jar nogui --world prova
echo.
echo Il server si e' fermato. Se sopra c'e' scritto EULA leggi il punto 2 di LEGGIMI.txt,
echo se c'e' scritto UnsupportedClassVersionError serve Java 25 (adoptium.net).
pause
