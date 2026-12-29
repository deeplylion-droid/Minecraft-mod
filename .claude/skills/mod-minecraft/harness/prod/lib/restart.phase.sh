# a phase that stops server and clients, takes the new jar and starts them again in the same world: NEWJAR=<jar> RN=<number>
con "stop"; for i in $(seq 1 40); do kill -0 $SPID 2>/dev/null || break; sleep 0.5; done
kill $CA $CB $CC 2>/dev/null; sleep 1.5
for d in $SRV $A $B $C; do cp $NEWJAR $d/mods/; done
LS=$OUT/server$RN.log; (cd $SRV && exec timeout 7200 java -Xmx3G -jar fabric-server-launch.jar nogui < console.in > $LS 2>&1) & SPID=$!
sleep 9; LA=$OUT/mario$RN.log; client $A Mario :77 $LA; CA=$!
sleep 9; LB=$OUT/luigi$RN.log; client $B Luigi :78 $LB; CB=$!
sleep 7; LC=$OUT/wario$RN.log; client $C Wario :79 $LC 854 480; CC=$!
for i in $(seq 1 120); do [ "$(grep -c "joined the game" $LS)" -ge 3 ] && break; sleep 1; done; sleep 5; say "all three are back"
