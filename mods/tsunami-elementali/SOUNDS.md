# Suoni di Tsunami Elementali

Tutti i suoni vengono da registrazioni vere con licenza **CC0** (pubblico dominio) o dai suoni di Minecraft stesso. Niente è sintetizzato.

## Registrazioni usate

| Sigla | Titolo | Autore | Licenza | Pagina |
|---|---|---|---|---|
| SIR | Sirens and Alarm Noise | aquinn | CC0 | https://opengameart.org/content/sirens-and-alarm-noise |
| JAS | Beach Ocean Waves | jasinski (Freesound 18363), caricato da qubodup | CC0 | https://opengameart.org/content/beach-ocean-waves |
| TRK | Water Waves | transitking (Freesound 11505), caricato da qubodup | CC0 | https://opengameart.org/content/water-waves |
| SPL | Ocean splash | Thimras | CC0 | https://opengameart.org/content/ocean-splash |
| WUX | Rain + Long Thunder | WuxiaScrub | CC0 | https://opengameart.org/content/rain-long-thunder |
| TGS | Storm Arwen 2022 | Tsorthan Grove | CC0 | https://opengameart.org/content/storm-arwen-2022 |
| NEN | Muffled Distant Explosion | NenadSimic | CC0 | https://opengameart.org/content/muffled-distant-explosion |
| RDB | 25 CC0 bang / firework SFX | rubberduck | CC0 | https://opengameart.org/content/25-cc0-bang-firework-sfx |
| RDC | 80 CC0 creature SFX | rubberduck | CC0 | https://opengameart.org/content/80-cc0-creature-sfx |
| RDF | 75 CC0 breaking / falling / hit sfx | rubberduck | CC0 | https://opengameart.org/content/75-cc0-breaking-falling-hit-sfx |
| RDW | 100 CC0 metal and wood SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-metal-and-wood-sfx |

Non serve citarle (CC0), ma le citiamo lo stesso: grazie agli autori.

## File della mod (`assets/tsunami/sounds/`)

Mescolati con uno script Python (numpy) da quelle registrazioni: velocità, filtri, dissolvenze ed eco; OGG Vorbis mono 44,1 kHz.

| File | Da | Cosa è stato fatto |
|---|---|---|
| `siren1` | `siren_0.mp3` (SIR), una sirena vera | Una sola salita della sirena (21,66-23,56 s) rallentata a 0,70 (da 646-1044 Hz a 452-731 Hz), poi la stessa al contrario: sale e scende in 5,4 s; passa-alto 180 Hz. |
| `siren2` | `siren_0.mp3` (SIR) | Un'altra salita (23,62-25,18 s) rallentata a 0,58, poi al contrario: 5,4 s. |
| `wave_roar1` | onde di JAS e TRK, `rain-thunder.ogg` (WUX) | Il mare di JAS rallentato a 0,5 (+6 dB sotto 200 Hz), il rombo basso del tuono (solo sotto 380 Hz) e la risacca di TRK a 0,62 (passa-basso 2,5 kHz): 7,5 s. |
| `wave_roar2` | onde di TRK e JAS, `rain-thunder.ogg` (WUX) | Come `wave_roar1` con le registrazioni scambiate e un altro pezzo del tuono: 7,5 s. |
| `wave_hit1` | `cannon_miss_0.ogg` (SPL), `cannon_02.ogg` (RDB), onda di TRK, `bfh1_glass_hit_01.ogg` (RDF), WUX | Lo splash rallentato a 0,55 sopra il colpo di cannone a 0,5 (passa-basso 1,5 kHz), un'onda a 0,62, un colpo di vetro a 0,6 (-10 dB) e il rombo del tuono: 5,2 s. |
| `wave_hit2` | `cannon_miss_0.ogg` (SPL), `cannon_01.ogg` (RDB), onda di JAS, `bfh1_glass_hit_02.ogg` (RDF), WUX | Come `wave_hit1`, splash a 0,5: 5,2 s. |
| `wave_loop` | onde di JAS e TRK, WUX | Il mare a 0,6, la risacca a 0,66 e il rombo del tuono, +4 dB sotto 180 Hz, chiuso in un giro di 10 s con 1 s di dissolvenza incrociata. |
| `flood_loop` | onde di JAS, WUX | Il mare avanti e indietro a 0,5 con il rombo del tuono, passa-basso 950 Hz (come sentito da sotto), giro di 10 s. |
| `flood_recede1` | onde di JAS (al contrario) e TRK, WUX | Un'onda letta al contrario a 0,6 (l'acqua che si ritira), la risacca a 0,75 e il tuono lontano: 5 s. |
| `titan_rise1` | WUX, `storm_arwen_2022.flac` (TGS), onde di JAS | Il rombo del tuono fino a 900 Hz, la tempesta rallentata a 0,5 (passa-basso 2,4 kHz) e il mare a 0,4 (passa-basso 1,8 kHz), +5 dB sotto 120 Hz: 8,5 s. |
| `titan_roar1` | `roar_02.ogg`, `monster_04.ogg`, `monster_07.ogg` (RDC) | Tre versi rallentati a 0,38, 0,42 e 0,55, +5 dB sotto 150 Hz, tre eco (0,28, 0,56 e 0,9 s): 4 s. |
| `titan_roar2` | `monster_07.ogg`, `roar_02.ogg`, `monster_01.ogg` (RDC) | Come `titan_roar1` in un altro ordine: 4 s. |
| `titan_slam1` | `cannon_02.ogg` (RDB), `Muffled Distant Explosion` (NEN), SPL, JAS, WUX | Il cannone a 0,45 (passa-basso 1,8 kHz), il tamburo a 0,62, lo splash a 0,45, il mare a 0,5 e il tuono: 6,5 s. |
| `glass_creak1-3` | `wood_cracking_01-03.ogg` (RDW), `bfh1_glass_hit_01-02.ogg`, `bfh1_glass_breaking_04-06.ogg` (RDF) | Il legno che scricchiola accelerato a 1,25 (passa-alto 700 Hz), un colpo di vetro a 0,45 (-6 dB) e un vetro che si incrina a 0,4 (passa-basso 3 kHz, -14 dB): 1,5-2,4 s. |
| `glass_breach1-2` | `bfh1_glass_breaking_*`, `bfh1_glass_falling_02-03.ogg` (RDF), `cannon_03-04.ogg` (RDB), TRK, SPL | Due vetri che si rompono (a 0,72 e 0,86), i pezzi che cadono, il colpo di cannone a 0,5 (passa-basso 1,5 kHz), l'acqua che entra e lo splash: 4,5 s. |

## Suoni di Minecraft

Gli altri eventi usano i file di Minecraft, a volte con un'altra intonazione (tra parentesi).

| Evento | File di Minecraft (intonazione) |
|---|---|
| `tsunami:arc` | `block/copper_bulb/toggle` (0,6) |
| `tsunami:boss_acido_hurt` | `mob/slime/big1` (0,6), `mob/slime/big2` (0,6), `mob/slime/big3` (0,6), `mob/slime/big4` (0,6) |
| `tsunami:boss_acido_special` | `mob/slime/attack1` (0,4), `mob/slime/attack2` (0,4) |
| `tsunami:boss_acido_voice` | `mob/slime/big1` (0,45), `mob/slime/big2` (0,45), `mob/slime/big3` (0,45), `mob/slime/big4` (0,45) |
| `tsunami:boss_acqua_hurt` | `random/glass1` (0,6), `random/glass2` (0,6), `random/glass3` (0,6) |
| `tsunami:boss_acqua_special` | `block/amethyst/break1` (0,4), `block/amethyst/break2` (0,4), `block/amethyst/break3` (0,4), `block/amethyst/break4` (0,4) |
| `tsunami:boss_acqua_voice` | `mob/guardian/elder_idle1` (0,6), `mob/guardian/elder_idle2` (0,6), `mob/guardian/elder_idle3` (0,6), `mob/guardian/elder_idle4` (0,6) |
| `tsunami:boss_arrive` | `mob/warden/emerge` (0,8) |
| `tsunami:boss_death` | `mob/wither/death` (0,8) |
| `tsunami:boss_glitch_hurt` | `mob/wither/hurt1` (1,4), `mob/wither/hurt2` (1,4), `mob/wither/hurt3` (1,4), `mob/wither/hurt4` (1,4) |
| `tsunami:boss_glitch_special` | `mob/warden/sonic_boom1` (1,4), `mob/warden/sonic_boom2` (1,4), `mob/warden/sonic_boom3` (1,4), `mob/warden/sonic_boom4` (1,4) |
| `tsunami:boss_glitch_voice` | `block/trial_spawner/ambient_ominous1` (0,6), `block/trial_spawner/ambient_ominous2` (0,6), `block/trial_spawner/ambient_ominous3` (0,6), `block/trial_spawner/ambient_ominous4` (0,6), `block/trial_spawner/ambient_ominous5` (0,6) |
| `tsunami:boss_lava_hurt` | `mob/ghast/scream1` (0,5), `mob/ghast/scream2` (0,5), `mob/ghast/scream3` (0,5), `mob/ghast/scream4` (0,5), `mob/ghast/scream5` (0,5) |
| `tsunami:boss_lava_special` | `mob/ghast/charge` (0,6) |
| `tsunami:boss_lava_voice` | `mob/ghast/moan1` (0,5), `mob/ghast/moan2` (0,5), `mob/ghast/moan3` (0,5), `mob/ghast/moan4` (0,5), `mob/ghast/moan5` (0,5), `mob/ghast/moan6` (0,5), `mob/ghast/moan7` (0,5) |
| `tsunami:boss_natura_hurt` | `dig/wood1` (0,4), `dig/wood2` (0,4), `dig/wood3` (0,4), `dig/wood4` (0,4) |
| `tsunami:boss_natura_special` | `mob/ravager/roar1` (0,5), `mob/ravager/roar2` (0,5), `mob/ravager/roar3` (0,5), `mob/ravager/roar4` (0,5) |
| `tsunami:boss_natura_voice` | `mob/creaking/creaking_idle1` (0,45), `mob/creaking/creaking_idle2` (0,45), `mob/creaking/creaking_idle3` (0,45), `mob/creaking/creaking_idle4` (0,45), `mob/creaking/creaking_idle5` (0,45) |
| `tsunami:boss_oro_hurt` | `mob/piglin_brute/hurt1` (0,6), `mob/piglin_brute/hurt2` (0,6), `mob/piglin_brute/hurt3` (0,6), `mob/piglin_brute/hurt4` (0,6) |
| `tsunami:boss_oro_special` | `block/bell/bell_use01` (0,6), `block/bell/bell_use02` (0,6) |
| `tsunami:boss_oro_voice` | `mob/piglin_brute/idle1` (0,6), `mob/piglin_brute/idle2` (0,6), `mob/piglin_brute/idle3` (0,6), `mob/piglin_brute/idle4` (0,6) |
| `tsunami:boss_roar` | `mob/ravager/roar1` (0,6), `mob/ravager/roar2` (0,6), `mob/ravager/roar3` (0,6), `mob/ravager/roar4` (0,6) |
| `tsunami:boss_sabbia_hurt` | `mob/ravager/hurt1` (0,5), `mob/ravager/hurt2` (0,5), `mob/ravager/hurt3` (0,5), `mob/ravager/hurt4` (0,5) |
| `tsunami:boss_sabbia_special` | `mob/ravager/roar1` (0,35), `mob/ravager/roar2` (0,35), `mob/ravager/roar3` (0,35), `mob/ravager/roar4` (0,35) |
| `tsunami:boss_sabbia_voice` | `mob/ravager/idle1` (0,4), `mob/ravager/idle2` (0,4), `mob/ravager/idle3` (0,4), `mob/ravager/idle4` (0,4), `mob/ravager/idle5` (0,4), `mob/ravager/idle6` (0,4), `mob/ravager/idle7` (0,4), `mob/ravager/idle8` (0,4) |
| `tsunami:boss_slam` | `mob/warden/attack_impact_1` (0,7), `mob/warden/attack_impact_2` (0,7), `item/mace/smash_ground_heavy` (0,8) |
| `tsunami:boss_tempesta_hurt` | `mob/breeze/hurt1` (0,5), `mob/breeze/hurt2` (0,5), `mob/breeze/hurt3` (0,5) |
| `tsunami:boss_tempesta_special` | `ambient/weather/thunder1` (0,9), `ambient/weather/thunder2` (0,9), `ambient/weather/thunder3` (0,9) |
| `tsunami:boss_tempesta_voice` | `mob/breeze/idle_air1` (0,4), `mob/breeze/idle_air2` (0,4), `mob/breeze/idle_air3` (0,4), `mob/breeze/idle_air4` (0,4) |
| `tsunami:boss_vuoto_hurt` | `mob/wither/hurt1` (0,6), `mob/wither/hurt2` (0,6), `mob/wither/hurt3` (0,6), `mob/wither/hurt4` (0,6) |
| `tsunami:boss_vuoto_special` | `mob/warden/sonic_boom1` (0,7), `mob/warden/sonic_boom2` (0,7), `mob/warden/sonic_boom3` (0,7), `mob/warden/sonic_boom4` (0,7) |
| `tsunami:boss_vuoto_voice` | `mob/warden/ambient_1` (0,7), `mob/warden/ambient_2` (0,7), `mob/warden/ambient_3` (0,7), `mob/warden/ambient_4` (0,7), `mob/warden/ambient_5` (0,7), `mob/warden/ambient_6` (0,7), `mob/warden/ambient_7` (0,7), `mob/warden/ambient_8` (0,7), `mob/warden/ambient_9` (0,7), `mob/warden/ambient_10` (0,7), `mob/warden/ambient_11` (0,7), `mob/warden/ambient_12` (0,7) |
| `tsunami:build_done` | `block/beacon/power1`, `block/beacon/power2`, `block/beacon/power3` |
| `tsunami:build_start` | `block/beacon/activate` (0,8) |
| `tsunami:build_tick` | `block/copper_bulb/place1` (0,9), `block/copper_bulb/place2` (0,9), `block/copper_bulb/place3` (0,9), `block/copper_bulb/place4` (0,9) |
| `tsunami:buy` | `block/beacon/power1` (1,4), `block/beacon/power2` (1,4), `block/beacon/power3` (1,4) |
| `tsunami:cannon_shot` | `item/crossbow/shoot1` (0,75), `item/crossbow/shoot2` (0,75), `item/crossbow/shoot3` (0,75) |
| `tsunami:coin` | `item/armor/equip_gold1` (1,5), `item/armor/equip_gold2` (1,5), `item/armor/equip_gold3` (1,5), `item/armor/equip_gold4` (1,5), `item/armor/equip_gold5` (1,5), `item/armor/equip_gold6` (1,5) |
| `tsunami:console_open` | `block/vault/activate` (1,2) |
| `tsunami:door_close` | `tile/piston/in` (0,55) |
| `tsunami:door_open` | `tile/piston/out` (0,55) |
| `tsunami:elemental_ambient` | `mob/blaze/breathe1` (0,7), `mob/blaze/breathe2` (0,7), `mob/blaze/breathe3` (0,7), `mob/blaze/breathe4` (0,7) |
| `tsunami:elemental_death` | `mob/blaze/death` (0,6) |
| `tsunami:elemental_hurt` | `mob/blaze/hit1` (0,7), `mob/blaze/hit2` (0,7), `mob/blaze/hit3` (0,7), `mob/blaze/hit4` (0,7) |
| `tsunami:elevator` | `block/beacon/activate` (1,5) |
| `tsunami:elevator_arrive` | `note/bell` (1,2) |
| `tsunami:essence` | `block/amethyst/resonate1` (1,2), `block/amethyst/resonate2` (1,2), `block/amethyst/resonate3` (1,2), `block/amethyst/resonate4` (1,2) |
| `tsunami:glitch` | `note/bit` (1,8), `block/vault/insert_fail` (0,6) |
| `tsunami:glitch_lag` | `block/trial_spawner/ominous_activate` (1,4) |
| `tsunami:gold_shatter` | `random/glass1` (0,7), `random/glass2` (0,7), `random/glass3` (0,7) |
| `tsunami:gold_statue` | `random/anvil_land` (1,6) |
| `tsunami:heal` | `block/conduit/activate` (1,3) |
| `tsunami:keypad` | `random/click` (1,8) |
| `tsunami:keypad_error` | `note/bit` (0,5) |
| `tsunami:mob_acido_ambient` | `mob/slime/small1` (0,7), `mob/slime/small2` (0,7), `mob/slime/small3` (0,7), `mob/slime/small4` (0,7), `mob/slime/small5` (0,7) |
| `tsunami:mob_acido_attack` | `mob/slime/attack1` (0,8), `mob/slime/attack2` (0,8) |
| `tsunami:mob_acido_cast` | `random/fizz` (1,3) |
| `tsunami:mob_acido_death` | `mob/slime/big1` (0,6), `mob/slime/big2` (0,6), `mob/slime/big3` (0,6), `mob/slime/big4` (0,6) |
| `tsunami:mob_acido_hurt` | `mob/slime/big1`, `mob/slime/big2`, `mob/slime/big3`, `mob/slime/big4` |
| `tsunami:mob_acqua_ambient` | `mob/drowned/water/idle1` (0,8), `mob/drowned/water/idle2` (0,8), `mob/drowned/water/idle3` (0,8), `mob/drowned/water/idle4` (0,8) |
| `tsunami:mob_acqua_attack` | `liquid/splash` (0,9), `liquid/splash2` (0,9) |
| `tsunami:mob_acqua_cast` | `item/trident/riptide1` (1,5) |
| `tsunami:mob_acqua_death` | `mob/drowned/water/death1` (0,8), `mob/drowned/water/death2` (0,8) |
| `tsunami:mob_acqua_hurt` | `mob/drowned/water/hurt1` (0,8), `mob/drowned/water/hurt2` (0,8), `mob/drowned/water/hurt3` (0,8) |
| `tsunami:mob_glitch_ambient` | `note/bit` (0,5), `note/bit` (0,8), `note/bit` (1,6) |
| `tsunami:mob_glitch_attack` | `mob/endermen/portal` (1,8) |
| `tsunami:mob_glitch_cast` | `block/beacon/deactivate` (1,8) |
| `tsunami:mob_glitch_death` | `entity/shulker/death1` (1,4), `entity/shulker/death2` (1,4), `entity/shulker/death3` (1,4), `entity/shulker/death4` (1,4) |
| `tsunami:mob_glitch_hurt` | `entity/shulker/hurt1` (1,6), `entity/shulker/hurt2` (1,6), `entity/shulker/hurt3` (1,6), `entity/shulker/hurt4` (1,6) |
| `tsunami:mob_lava_ambient` | `mob/blaze/breathe1` (0,6), `mob/blaze/breathe2` (0,6), `mob/blaze/breathe3` (0,6), `mob/blaze/breathe4` (0,6) |
| `tsunami:mob_lava_attack` | `liquid/lavapop` (0,7) |
| `tsunami:mob_lava_cast` | `mob/ghast/fireball4` (1,1) |
| `tsunami:mob_lava_death` | `mob/blaze/death` (0,6) |
| `tsunami:mob_lava_hurt` | `mob/blaze/hit1` (0,7), `mob/blaze/hit2` (0,7), `mob/blaze/hit3` (0,7), `mob/blaze/hit4` (0,7) |
| `tsunami:mob_natura_ambient` | `mob/creaking/creaking_idle1` (0,7), `mob/creaking/creaking_idle2` (0,7), `mob/creaking/creaking_idle3` (0,7), `mob/creaking/creaking_idle4` (0,7), `mob/creaking/creaking_idle5` (0,7) |
| `tsunami:mob_natura_attack` | `mob/creaking/creaking_attack1` (0,8), `mob/creaking/creaking_attack2` (0,8), `mob/creaking/creaking_attack3` (0,8), `mob/creaking/creaking_attack4` (0,8) |
| `tsunami:mob_natura_cast` | `block/rooted_dirt/break1` (0,7), `block/rooted_dirt/break2` (0,7), `block/rooted_dirt/break3` (0,7), `block/rooted_dirt/break4` (0,7) |
| `tsunami:mob_natura_death` | `mob/creaking/creaking_death` (0,7) |
| `tsunami:mob_natura_hurt` | `dig/wood1` (0,6), `dig/wood2` (0,6), `dig/wood3` (0,6), `dig/wood4` (0,6) |
| `tsunami:mob_oro_ambient` | `block/grindstone/grindstone1` (0,6), `block/grindstone/grindstone2` (0,6), `block/grindstone/grindstone3` (0,6) |
| `tsunami:mob_oro_attack` | `item/spear/attack1`, `item/spear/attack2`, `item/spear/attack3` |
| `tsunami:mob_oro_cast` | `item/armor/equip_gold1` (0,9), `item/armor/equip_gold2` (0,9), `item/armor/equip_gold3` (0,9), `item/armor/equip_gold4` (0,9), `item/armor/equip_gold5` (0,9), `item/armor/equip_gold6` (0,9) |
| `tsunami:mob_oro_death` | `mob/irongolem/death` (1,2) |
| `tsunami:mob_oro_hurt` | `mob/irongolem/hit1` (1,2), `mob/irongolem/hit2` (1,2), `mob/irongolem/hit3` (1,2), `mob/irongolem/hit4` (1,2) |
| `tsunami:mob_sabbia_ambient` | `mob/spider/say1` (1,2), `mob/spider/say2` (1,2), `mob/spider/say3` (1,2), `mob/spider/say4` (1,2) |
| `tsunami:mob_sabbia_attack` | `mob/sheep/shear` (1,2) |
| `tsunami:mob_sabbia_cast` | `mob/llama/spit1` (0,8), `mob/llama/spit2` (0,8) |
| `tsunami:mob_sabbia_death` | `mob/spider/death` (1,1) |
| `tsunami:mob_sabbia_hurt` | `mob/silverfish/hit1` (0,7), `mob/silverfish/hit2` (0,7), `mob/silverfish/hit3` (0,7) |
| `tsunami:mob_tempesta_ambient` | `mob/breeze/idle1` (0,8), `mob/breeze/idle2` (0,8), `mob/breeze/idle3` (0,8), `mob/breeze/idle4` (0,8) |
| `tsunami:mob_tempesta_attack` | `mob/breeze/shoot` (1,3) |
| `tsunami:mob_tempesta_cast` | `item/trident/thunder1` (1,6) |
| `tsunami:mob_tempesta_death` | `mob/breeze/death1` (0,8), `mob/breeze/death2` (0,8) |
| `tsunami:mob_tempesta_hurt` | `mob/breeze/hurt1` (0,9), `mob/breeze/hurt2` (0,9), `mob/breeze/hurt3` (0,9) |
| `tsunami:mob_vuoto_ambient` | `mob/endermen/idle1` (0,5), `mob/endermen/idle2` (0,5), `mob/endermen/idle3` (0,5), `mob/endermen/idle4` (0,5), `mob/endermen/idle5` (0,5) |
| `tsunami:mob_vuoto_attack` | `mob/endermen/portal` (0,6) |
| `tsunami:mob_vuoto_cast` | `mob/warden/sonic_charge1` (1,4), `mob/warden/sonic_charge2` (1,4), `mob/warden/sonic_charge3` (1,4), `mob/warden/sonic_charge4` (1,4) |
| `tsunami:mob_vuoto_death` | `mob/endermen/death` (0,5) |
| `tsunami:mob_vuoto_hurt` | `mob/endermen/hit1` (0,6), `mob/endermen/hit2` (0,6), `mob/endermen/hit3` (0,6), `mob/endermen/hit4` (0,6) |
| `tsunami:power_acid` | `mob/slime/big1` (0,8), `mob/slime/big2` (0,8), `mob/slime/big3` (0,8), `mob/slime/big4` (0,8) |
| `tsunami:power_black_hole` | `mob/warden/sonic_charge1` (0,6), `mob/warden/sonic_charge2` (0,6), `mob/warden/sonic_charge3` (0,6), `mob/warden/sonic_charge4` (0,6) |
| `tsunami:power_cloud` | `random/fizz` (0,6) |
| `tsunami:power_delete` | `block/beacon/deactivate` (1,6) |
| `tsunami:power_fail` | `random/click` (0,5) |
| `tsunami:power_fire` | `mob/ghast/fireball4` (0,9) |
| `tsunami:power_ice` | `random/glass1` (1,6), `random/glass2` (1,6), `random/glass3` (1,6) |
| `tsunami:power_lightning` | `item/trident/thunder1` (0,9), `item/trident/thunder2` (0,9) |
| `tsunami:power_midas` | `block/bell/resonate` (1,5) |
| `tsunami:power_roots` | `block/rooted_dirt/break1` (0,5), `block/rooted_dirt/break2` (0,5), `block/rooted_dirt/break3` (0,5), `block/rooted_dirt/break4` (0,5) |
| `tsunami:power_step` | `mob/endermen/portal` (1,2), `mob/endermen/portal2` (1,2) |
| `tsunami:power_tree` | `mob/creaking/creaking_activate` (0,8) |
| `tsunami:power_volcano` | `random/explode1` (0,6), `random/explode2` (0,6), `random/explode3` (0,6), `random/explode4` (0,6) |
| `tsunami:power_water` | `item/trident/riptide1` (1,4), `item/trident/riptide2` (1,4), `item/trident/riptide3` (1,4) |
| `tsunami:power_worm` | `mob/ravager/roar1` (0,45), `mob/ravager/roar2` (0,45), `mob/ravager/roar3` (0,45), `mob/ravager/roar4` (0,45) |
| `tsunami:quicksand` | `item/brush/brushing_sand1` (0,5), `item/brush/brushing_sand2` (0,5), `item/brush/brushing_sand3` (0,5), `item/brush/brushing_sand4` (0,5) |
| `tsunami:reactor` | `block/beacon/activate` (0,6) |
| `tsunami:room_boost` | `block/beacon/power1` (1,1), `block/beacon/power2` (1,1), `block/beacon/power3` (1,1) |
| `tsunami:round_won` | `ui/toast/challenge_complete` |
| `tsunami:spear_return` | `item/trident/return1` (0,9), `item/trident/return2` (0,9), `item/trident/return3` (0,9) |
| `tsunami:spear_throw` | `item/trident/throw1` (0,8), `item/trident/throw2` (0,8) |
| `tsunami:tornado` | `entity/wind_charge/wind_burst1` (0,5), `entity/wind_charge/wind_burst2` (0,5), `entity/wind_charge/wind_burst3` (0,5) |
| `tsunami:turret_shot` | `entity/shulker/shoot1` (1,3), `entity/shulker/shoot2` (1,3), `entity/shulker/shoot3` (1,3), `entity/shulker/shoot4` (1,3) |
| `tsunami:victory` | `ui/toast/challenge_complete` (0,8) |
| `tsunami:wheel` | `item/spyglass/use` (1,3) |
| `tsunami:worm_burrow` | `block/suspicious_sand/break1` (0,5), `block/suspicious_sand/break2` (0,5), `block/suspicious_sand/break3` (0,5), `block/suspicious_sand/break4` (0,5), `block/suspicious_sand/break5` (0,5), `block/suspicious_sand/break6` (0,5) |
| `tsunami:worm_emerge` | `mob/warden/emerge` (1,15) |
