@echo off
rem Il mondo del video: nuovo, nessun suono registrato. Aprilo solo per registrare.
cd /d "%~dp0"
title Sound Mimic - mondo video
java -Xmx4G -jar server.jar nogui --world video
echo.
echo Il server si e' fermato. Se sopra c'e' scritto EULA leggi il punto 2 di LEGGIMI.txt,
echo se c'e' scritto UnsupportedClassVersionError serve Java 25 (adoptium.net).
pause
