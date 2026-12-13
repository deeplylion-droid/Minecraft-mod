# Suoni di Naufraghi

## Dalla 2.1: gabbiani e scimmie nuovi

Nella 2.1 l'utente ha chiesto di togliere i versi sintetizzati di gabbiani e scimmie ("hanno rotto"): i vecchi file restano nella cartella ma il `sounds.json` non li usa più.

**Gabbiani**: registrazioni vere di gabbiani, **CC0** (nessun obbligo), dal pacchetto [Solo Seagull Sound Effects](https://opengameart.org/content/solo-seagull-sound-effects) di Rango Mango su OpenGameArt (tagliate da un video con il permesso di uso libero, come dice la pagina). Cambiamenti: mono 44,1 kHz, filtro passa-alto a 250 Hz, picco a -1 dB, silenzio tolto all'inizio e alla fine, dissolvenza breve, OGG Vorbis.

| File | Originale |
|---|---|
| `seagull_call1.ogg` | `Seagull Ambient 3.wav` |
| `seagull_call2.ogg` | `Seagull Ambient 5.wav` |
| `seagull_call3.ogg` | `Seagull Ambient 6.wav` |
| `seagull_call4.ogg` | `Seagull Ambient 7.wav` |
| `seagull_hit1.ogg` | `Seagull Hit 3.wav` |
| `seagull_hit2.ogg` | `Seagull Death 1.wav` |

Il battito d'ali (`naufraghi:seagull_flap`) è `mob/parrot/fly1-4` di Minecraft (intonazione 0,75).

**Scimmie**: suoni di Minecraft, più acuti.

| Evento | File di Minecraft (intonazione) |
|---|---|
| `naufraghi:monkey_chatter` | `mob/fox/idle1-6` (1,3) |
| `naufraghi:monkey_screech` | `mob/fox/screech1-4` (1,45) |
| `naufraghi:monkey_laugh` | `mob/dolphin/play1-2` (1,25) |
| `naufraghi:monkey_eat` | `mob/fox/eat1-3` (1,3) |
| `naufraghi:monkey_hurt` | `mob/fox/hurt1-4` (1,35) |
| `naufraghi:monkey_death` | `mob/fox/death1-2` (1,3) |

## Dalla 2.1: pirati, faro, tempio, fuga (suoni di Minecraft)

I suoni aggiunti nella 2.1 per i pirati, i cannoni, il faro, il tempio sommerso, la bombola e la partenza della nave sono **suoni di Minecraft stesso**, richiamati dal `sounds.json` con un'intonazione e un volume diversi. Non serve nessun credito esterno.

| Evento | File di Minecraft (intonazione) |
|---|---|
| `naufraghi:tank_low` | `note/bell` (0,6) |
| `naufraghi:tank_full` | `random/fizz` (1,5) |
| `naufraghi:socket_fill` | `block/amethyst/place1` (0,8), `block/amethyst/place2` (0,8), `block/amethyst/place3` (0,8), `block/amethyst/place4` (0,8), `block/vault/insert` (0,8) |
| `naufraghi:seal_open` | `block/end_portal/endportal` (0,7) |
| `naufraghi:seal_grind` | `block/grindstone/grindstone1` (0,5), `block/grindstone/grindstone2` (0,5), `block/grindstone/grindstone3` (0,5), `tile/piston/in` (0,5) |
| `naufraghi:relic_take` | `block/conduit/activate` (0,9) |
| `naufraghi:tide_charge` | `block/conduit/short1` (0,8), `block/conduit/short2` (0,8), `block/conduit/short3` (0,8), `block/conduit/short4` (0,8), `block/conduit/short5` (0,8), `block/conduit/short6` (0,8), `block/conduit/short7` (0,8), `block/conduit/short8` (0,8) |
| `naufraghi:tide_wave` | `item/trident/riptide3` (0,8), `liquid/heavy_splash` (0,7) |
| `naufraghi:tide_hit` | `liquid/splash` (0,8), `liquid/splash2` (0,8) |
| `naufraghi:lamp_light` | `block/beacon/activate` (1,2) |
| `naufraghi:lamp_out` | `block/beacon/deactivate` (1,2) |
| `naufraghi:keg_fuse` | `random/fuse` (1) |
| `naufraghi:musket_shot` | `random/explode1` (1,9), `random/explode2` (1,9), `random/explode3` (1,9), `random/explode4` (1,9) |
| `naufraghi:musket_ricochet` | `item/trident/ground_impact1` (1,7), `item/trident/ground_impact2` (1,7), `item/trident/ground_impact3` (1,7), `item/trident/ground_impact4` (1,7) |
| `naufraghi:flintlock_click` | `random/wood_click` (1,8) |
| `naufraghi:cannon_fire` | `random/explode1` (0,55), `random/explode2` (0,55), `random/explode3` (0,55), `random/explode4` (0,55) |
| `naufraghi:cannon_splash` | `liquid/heavy_splash` (0,8) |
| `naufraghi:pirate_ambient` | `mob/pillager/idle1` (0,85), `mob/pillager/idle2` (0,85), `mob/pillager/idle3` (0,85), `mob/pillager/idle4` (0,85) |
| `naufraghi:pirate_hurt` | `mob/pillager/hurt1` (0,85), `mob/pillager/hurt2` (0,85), `mob/pillager/hurt3` (0,85) |
| `naufraghi:pirate_death` | `mob/pillager/death1` (0,85), `mob/pillager/death2` (0,85) |
| `naufraghi:pirate_taunt` | `mob/pillager/celebrate1` (0,85), `mob/pillager/celebrate2` (0,85), `mob/pillager/celebrate3` (0,85), `mob/pillager/celebrate4` (0,85) |
| `naufraghi:captain_ambient` | `mob/evocation_illager/idle1` (0,7), `mob/evocation_illager/idle2` (0,7), `mob/evocation_illager/idle3` (0,7), `mob/evocation_illager/idle4` (0,7) |
| `naufraghi:captain_hurt` | `mob/evocation_illager/hurt1` (0,7), `mob/evocation_illager/hurt2` (0,7) |
| `naufraghi:captain_death` | `mob/evocation_illager/death1` (0,7), `mob/evocation_illager/death2` (0,7) |
| `naufraghi:ship_bell` | `block/bell/bell_use01` (0,9), `block/bell/bell_use02` (0,9) |
| `naufraghi:ship_sink` | `ambient/underwater/enter1` (0,5), `ambient/underwater/enter2` (0,5), `ambient/underwater/enter3` (0,5), `block/creaking_heart/fall/creaking_heart_fall` (0,5) |
| `naufraghi:powder_door` | `block/iron_door/open1` (0,7), `block/iron_door/open2` (0,7), `block/iron_door/open3` (0,7), `block/iron_door/open4` (0,7) |
| `naufraghi:blade_fit` | `random/anvil_use` (0,8) |
| `naufraghi:coal_load` | `step/stone1` (0,6), `step/stone2` (0,6), `step/stone3` (0,6), `step/stone4` (0,6), `step/stone5` (0,6), `step/stone6` (0,6) |
| `naufraghi:boiler_light` | `fire/ignite` (0,7), `block/blastfurnace/blastfurnace1` (0,8), `block/blastfurnace/blastfurnace2` (0,8), `block/blastfurnace/blastfurnace3` (0,8), `block/blastfurnace/blastfurnace4` (0,8), `block/blastfurnace/blastfurnace5` (0,8) |
| `naufraghi:boiler_roar` | `block/furnace/fire_crackle1` (0,6), `block/furnace/fire_crackle2` (0,6), `block/furnace/fire_crackle3` (0,6), `block/furnace/fire_crackle4` (0,6), `block/furnace/fire_crackle5` (0,6) |
| `naufraghi:steam_hiss` | `random/fizz` (0,6) |
| `naufraghi:reef_blast` | `random/explode1` (0,6), `random/explode2` (0,6), `random/explode3` (0,6), `random/explode4` (0,6) |
| `naufraghi:ship_free` | `block/creaking_heart/fall/creaking_heart_fall` (0,6) |

## Dalla 2.0: suoni di Minecraft

I suoni aggiunti nella 2.0 (nave, relitto, pompa, disegni di Tobia...) non sono file nuovi: sono **suoni di Minecraft stesso**, richiamati dal `sounds.json` della mod con un'intonazione e un volume diversi. Non serve nessun credito esterno.

| Evento | File di Minecraft (intonazione) |
|---|---|
| `naufraghi:wreck_crash` | `random/explode1` (0.5), `random/explode2` (0.5), `random/explode3` (0.5), `random/explode4` (0.5), `mob/zombie/woodbreak` (0.5) |
| `naufraghi:wreck_crunch` | `mob/zombie/woodbreak` (0.6), `block/heavy_core/break1` (0.5), `block/heavy_core/break2` (0.5), `block/heavy_core/break3` (0.5), `block/heavy_core/break4` (0.5) |
| `naufraghi:wreck_creak` | `mob/creaking/creaking_sway1` (0.55), `mob/creaking/creaking_sway2` (0.55), `mob/creaking/creaking_sway3` (0.55), `mob/creaking/creaking_sway4` (0.55) |
| `naufraghi:wreck_locked` | `block/chest/close_locked` (0.8) |
| `naufraghi:wreck_pry` | `mob/zombie/woodbreak` (1.3), `item/axe/strip1` (0.7), `item/axe/strip2` (0.7), `item/axe/strip3` (0.7), `item/axe/strip4` (0.7) |
| `naufraghi:wreck_unlock` | `block/iron_door/open1` (1.2), `block/iron_door/open2` (1.2), `block/iron_door/open3` (1.2), `block/iron_door/open4` (1.2) |
| `naufraghi:wreck_patch` | `dig/wood1` (0.8), `dig/wood2` (0.8), `dig/wood3` (0.8), `dig/wood4` (0.8) |
| `naufraghi:wreck_rivet` | `random/anvil_land` (1.8) |
| `naufraghi:wreck_lights` | `block/copper_bulb/toggle` (0.7) |
| `naufraghi:pump_stroke` | `block/grindstone/grindstone1` (0.6), `block/grindstone/grindstone2` (0.6), `block/grindstone/grindstone3` (0.6) |
| `naufraghi:pump_gush` | `item/bucket/empty1` (0.85), `item/bucket/empty2` (0.85), `item/bucket/empty3` (0.85) |
| `naufraghi:pump_fit` | `block/iron_trapdoor/open1` (0.8), `block/iron_trapdoor/open2` (0.8), `block/iron_trapdoor/open3` (0.8), `block/iron_trapdoor/open4` (0.8) |
| `naufraghi:tar_collect` | `block/honeyblock/slide1` (0.7), `block/honeyblock/slide2` (0.7), `block/honeyblock/slide3` (0.7), `block/honeyblock/slide4` (0.7), `block/mud/step1` (0.6), `block/mud/step2` (0.6), `block/mud/step3` (0.6), `block/mud/step4` (0.6), `block/mud/step5` (0.6), `block/mud/step6` (0.6) |
| `naufraghi:tar_bubble` | `liquid/lavapop` (0.6) |
| `naufraghi:fumarole_hiss` | `random/fizz` (0.5), `liquid/lavapop` (0.4) |
| `naufraghi:drawing` | `item/brush/brushing_generic1` (1.3), `item/brush/brushing_generic2` (1.3), `item/brush/brushing_generic3` (1.3), `item/brush/brushing_generic4` (1.3) |

## Prima della 2.0: suoni sintetizzati

Gli altri suoni (`assets/naufraghi/sounds/*.ogg`: acqua, legno, corde, cocco, squalo, granchio, gabbiano, anaconda, balena, Tobia, giochi...) sono stati sintetizzati con script Python nelle versioni 1.0-1.3, prima della regola "suoni da librerie gratuite". Non hanno crediti da dare. Se si sostituiscono con registrazioni vere (CC0 o CC-BY da Freesound o OpenGameArt), vanno elencate qui con autore, licenza e link.
