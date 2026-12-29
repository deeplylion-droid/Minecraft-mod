# the platform where the powers are tried
PIG='{NoAI:1b,Silent:1b,PersistenceRequired:1b,attributes:[{id:"minecraft:max_health",base:1000},{id:"minecraft:knockback_resistance",base:0}],Health:1000f'
pig() { con "summon minecraft:${4:-pig} $1 $2 $3 $PIG,Tags:[\"t\",\"${5:-p}\"]}"; } # pig x y z [type] [tag]
hp() { con "data get entity @e[tag=$1,limit=1] Health"; sleep 0.4; srvlast "has the following entity data" 1; }
place() { con "execute as $1 run tp @s $2 $3 $4 $5 $6"; }
ready() { con "elementi ricariche"; sleep 0.2; }
power() { key $1 z; }
second() { down $1 Shift_L; sleep 0.15; key $1 z; up $1 Shift_L; }
# film <client> <name> <frames> <every ticks>: starts a burst without waiting (the action comes right after)
film() { local f=$(rundir $1)/ftest_cmd.txt; for i in $(seq 1 50); do [ -f $f ] || break; sleep 0.05; done; echo "burst $2 $3 $4" > $f.tmp; mv $f.tmp $f; }
wild() { con "summon minecraft:${4:-pig} $1 $2 $3 {Silent:1b,PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:1000},{id:\"minecraft:movement_speed\",base:${6:-0}}],Health:1000f,Tags:[\"t\",\"${5:-p}\"]}"; } # wild x y z type tag speed
