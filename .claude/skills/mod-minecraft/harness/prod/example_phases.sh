# The phases of one run: plain bash between lib/head.sh (server and clients up) and lib/tail.sh (errors, screenshots, stop).
# A = Mario (Vulkan), B = Luigi (OpenGL), C = Wario (only with "run.sh ... 3"). Every picture ends in out-<time>/.
con "gamerule minecraft:advance_time false" "time set 6000" "weather clear" "gamemode survival @a" "tp Mario 0.5 100 0.5" # the server console
say "== a menu with real clicks"                      # a line in the driver's log
do_ A "look 0 20"; key A b; sleep 1; shot A a_menu    # do_ = a command of the test mod (ctest), key = xdotool on the window
P=$(button A "Prepara"); [ -n "$P" ] && guiclick A $P # the button with this text, as ctest wrote it (GUI pixels)
waitlog $LS "something the server logs" 30            # waits for a NEW line; counts per pattern, so mind the order
say "== a held button, a burst of pictures"
mdown A 3; sleep 1; burst A a_use 8 2; mup A 3        # right button held; 8 pictures, one every 2 ticks: a_use_01...
status A; ask A "ent pig"                             # what this client knows: where it is, the entities near it
con "summon minecraft:pig ~ ~ ~ {NoAI:1b,attributes:[{id:\"minecraft:max_health\",base:1000}],Health:1000f}"
