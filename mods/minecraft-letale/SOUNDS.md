# Suoni di Minecraft Letale

Tutti i file di `src/main/resources/assets/letale/sounds/` partono da **registrazioni vere** prese da OpenGameArt, con licenza **CC0** o **CC-BY 3.0**. Sono stati tagliati, cambiati di tono e di velocità, filtrati, mescolati: nessun suono è sintetizzato da noi (l'unico suono non registrato è il cuscino delle scoregge di `fart1`, che l'autore della libreria ha fatto con dei circuiti). Tre cose non si trovano registrate nelle librerie gratuite (un contatore Geiger, un monitor cardiaco, un proiettile che fischia): sono fatte con registrazioni vere di altre cose (lo scatto di un interruttore, il tono di linea di un telefono, un bastone di bambù agitato davanti al microfono), come si legge nella tabella. Quattordici eventi usano invece i **suoni di Minecraft** (in fondo), e uno (`sniff`) mescola due file della mod con due suoni di Minecraft.

Preparazione comune: mono, 44,1 kHz, OGG Vorbis q5. Ogni file ha un passa-alto che toglie il rombo che non serve: 18 Hz per l'esplosione nucleare e il colpo mortale, 22 Hz per l'onda d'urto, 28 Hz per la frana, 35 Hz per lo sparo e la roccia che scricchiola, 50 Hz per ossa e sanguisughe, 60 Hz per schegge, vomito e otturatore, 70 Hz per tosse e crepitio, 80 Hz per il respiro, la carica del mirino e il proiettile, 100 Hz per il gas, 150 Hz per il contatore Geiger e il monitor cardiaco, 200 Hz per il bip della bomba. Poi il silenzio è tolto all'inizio e alla fine (tranne nel contatore Geiger, dove anche il primo scatto deve restare), il picco è portato a -1 dB e le varianti più deboli di un evento sono state alzate con un limitatore (al massimo +6 dB: `bullet_whiz1`, `cave_creak2`, `cough2`, `nuke_explosion1`, `rifle_reload1`, `sniper_shot1`, `splinter1`, `splinter3`, `vomit1`), così le varianti hanno lo stesso volume. L'audio non è stato ascoltato (nel sandbox non si sente): è stato controllato con gli spettrogrammi e le misure di volume.

## Crediti obbligatori (CC-BY 3.0)

- **qubodup** (Iwan Gabovitch), "3 Background Crash Explosion Bang Sounds": https://opengameart.org/content/3-background-crash-explosion-bang-sounds (anche GPL; qui usato come CC-BY 3.0). Credito chiesto dall'autore: "3 Explosion Bangs Copyright 2012 Iwan 'qubodup' Gabovitch <http://qubodup.net>". Usato per l'esplosione nucleare e il colpo mortale.
- **InspectorJ** (www.jshaw.co.uk), "Thunder, Very Close, Rain, 01": https://opengameart.org/content/thunder-very-close-rain-01. Credito chiesto dall'autore: "Thunder, Very Close, Rain, 01.wav" by InspectorJ (www.jshaw.co.uk). Usato per il rombo dell'esplosione, dell'onda d'urto, della roccia che scricchiola e della frana.
- **dklon**, "EM Fields Pack 1": https://opengameart.org/content/em-fields-pack-1. Usato per la carica del mirino laser e il crepitio elettrico.
- **dklon**, "Super Foley Pack": https://opengameart.org/content/super-foley-pack. Usato per il vomito.
- **dklon**, "Synthetic Farts": https://opengameart.org/content/synthetic-farts. Due cuscini delle scoregge fatti dall'autore con dei circuiti piegati: usato per il primo peto (`fart1`).
- **Vincent Sevedge** (su OpenGameArt: Tabasco), "Gunshot Sounds": https://opengameart.org/content/gunshot-sounds. Sulla pagina è segnato CC0, ma il file `creativecommons.txt` dentro l'archivio dice CC-BY 3.0 ("Copyright (c) 2009 Vincent Sevedge"): per sicurezza lo citiamo. Usato per l'otturatore del fucile.

## Fonti

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| Q3B | 3 Background Crash Explosion Bang Sounds | qubodup (Iwan Gabovitch), botti di Capodanno registrati da lui | CC-BY 3.0 | https://opengameart.org/content/3-background-crash-explosion-bang-sounds |
| IJT | Thunder, Very Close, Rain, 01 | InspectorJ | CC-BY 3.0 | https://opengameart.org/content/thunder-very-close-rain-01 |
| EMF | EM Fields Pack 1 | dklon | CC-BY 3.0 | https://opengameart.org/content/em-fields-pack-1 |
| DKF | Super Foley Pack | dklon | CC-BY 3.0 | https://opengameart.org/content/super-foley-pack |
| TAB | Gunshot Sounds | Vincent Sevedge (Tabasco) | CC-BY 3.0 (sulla pagina CC0) | https://opengameart.org/content/gunshot-sounds |
| FFL | The Free Firearm Sound Library | Ben Jaszczak, Brian Nelson, Kevin Heras, Matthew Nanney (su OpenGameArt: bart) | CC0 | https://opengameart.org/content/the-free-firearm-sound-library |
| NEN | Muffled Distant Explosion | NenadSimic | CC0 | https://opengameart.org/content/muffled-distant-explosion |
| WUX | Rain + Long Thunder | WuxiaScrub | CC0 | https://opengameart.org/content/rain-long-thunder |
| TGS | Storm Arwen 2022 | Tsorthan Grove | CC0 | https://opengameart.org/content/storm-arwen-2022 |
| RDB | 25 CC0 bang / firework SFX | rubberduck | CC0 | https://opengameart.org/content/25-cc0-bang-firework-sfx |
| RDC | 80 CC0 creature SFX | rubberduck | CC0 | https://opengameart.org/content/80-cc0-creature-sfx |
| RDM | 25 CC0 mud sfx | rubberduck | CC0 | https://opengameart.org/content/25-cc0-mud-sfx |
| RDF | 75 CC0 breaking / falling / hit sfx | rubberduck | CC0 | https://opengameart.org/content/75-cc0-breaking-falling-hit-sfx |
| RD1 | 100 CC0 SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-sfx |
| RD2 | 100 CC0 SFX #2 | rubberduck | CC0 | https://opengameart.org/content/100-cc0-sfx-2 |
| OM1 | Sound Effects Pack | OwlishMedia (su Freesound: owlstorm) | CC0 | https://opengameart.org/content/sound-effects-pack |
| OM2 | 202 More Sound Effects | OwlishMedia | CC0 | https://opengameart.org/content/202-more-sound-effects |
| AMC | Old Man Cough | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/old-man-cough |
| FHS | Sick Noises | frosty ham | CC0 | https://opengameart.org/content/sick-noises |
| ZLB | Fleshy Bone Break/Snap SFX | Zane Little Music | CC0 | https://opengameart.org/content/fleshy-bone-breaksnap-sfx |
| Q35 | 35 wooden cracks/hits/destructions | Independent.nu (su OpenGameArt: qubodup) | CC0 | https://opengameart.org/content/35-wooden-crackshitsdestructions |
| Q5C | 5 break, crunch impacts | Independent.nu (su OpenGameArt: qubodup) | CC0 | https://opengameart.org/content/5-break-crunch-impacts |
| Q8W | 8 wet squish, slurp impacts | Independent.nu (su OpenGameArt: qubodup) | CC0 | https://opengameart.org/content/8-wet-squish-slurp-impacts |
| QSW | Swish - bamboo stick weapon swhoshes | qubodup (Iwan Gabovitch) | CC0 | https://opengameart.org/content/swish-bamboo-stick-weapon-swhoshes |
| SNC | Cave In | StarNinjas | CC0 | https://opengameart.org/content/cave-in |
| LAL | Various Sound Effects | laleksic | CC0 | https://opengameart.org/content/various-sound-effects |
| BME | Electricity Sound Effects | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/electricity-sound-effects-0 |
| RAD | Radio Noise 1 | Kresiek The Furry (XeonFolf) | CC0 | https://opengameart.org/content/radio-noise-1 |
| DKP | Synthetic Farts | dklon | CC-BY 3.0 | https://opengameart.org/content/synthetic-farts |
| LFA | Gastric Distress | LFA, fatti con la bocca e con le mani | CC0 | https://opengameart.org/content/gastric-distress |
| QSN | Genuine Sneeze Sound | qubodup (Iwan Gabovitch) | CC0 | https://opengameart.org/content/genuine-sneeze-sound |
| ZSN | Sneeze | zarokima | CC0 | https://opengameart.org/content/sneeze |
| QVS | 15 vocal male strain/hurt/pain/jump sounds | qubodup (Iwan Gabovitch) | CC0 | https://opengameart.org/content/15-vocal-male-strainhurtpainjump-sounds |
| FVI | Insect Sounds | fvcalderan | CC0 | https://opengameart.org/content/insect-sounds |

## File per file

| File | Da (file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `nuke_beep1` | `Phone2.wav` (OM2), il bip vero di una tastiera (1981 Hz) | Allungato di 1,45 volte senza cambiare il tono: 0,19 s. |
| `nuke_beep2` | `Kitchen_10.wav` (OM2), il bip di un elettrodomestico | 0,24-0,49 s; tenuti solo il tono (1518 Hz) e le sue armoniche, poi alzato a 1981 Hz come l'altro: 0,19 s. |
| `geiger1-3` | `sfx100v2_switch_01.ogg` (RD2), lo scatto di un interruttore | Tenuti i primi 3 ms dello scatto (coda tagliata, passa-alto 700 Hz) e ripetuti a intervalli casuali come gli scatti di un contatore vero: in media 30, 40 e 50 al secondo, mai due entro 4 ms, volume ±1 dB. 0,6 / 0,8 / 1,0 s. |
| `nuke_explosion1` | `qubodup-BangLong.ogg` (Q3B), `NenadSimic - Muffled Distant Explosion.wav` (NEN, il colpo di un tamburo di legno basso con il suo riverbero), `bang_03.ogg` (RDB), `rain-thunder.ogg` (WUX) | Lo scoppio rallentato a 0,62 (più una copia sopra 300 Hz per lo schiocco), il tamburo rallentato a 0,55, `bang_03` rallentato a 0,5 e sotto il rombo del tuono (da 20,6 s, solo sotto 420 Hz, rallentato a 0,7); compressore leggero: 5,9 s. |
| `nuke_explosion2` | `cannon_02.ogg` (RDB), `qubodup-BangMid.ogg` (Q3B), `Muffled Distant Explosion` (NEN), `Thunder, Very Close, Rain, 01.wav` (IJT) | Il cannone rallentato a 0,55, lo scoppio a 0,58 (più la copia sopra 300 Hz), il tamburo a 0,62 e il rombo del tuono (solo sotto 380 Hz, a 0,72); compressore leggero: 5,4 s. |
| `nuke_wind1-2` | `storm_arwen_2022.flac` (TGS), `rain-thunder.ogg` (WUX), `Thunder, Very Close, Rain, 01.wav` (IJT) | Due raffiche vere della tempesta (da 50,6 e 57,4 s) lette a velocità che cala (da 1,35 e 1,25 a 0,9 e 0,85: il vento arriva e passa), +5 dB a 180 Hz, -3 dB a 4 kHz; sotto il rombo di un tuono (WUX in 1, IJT in 2; solo sotto 300 Hz, rallentato a 0,6): 3,5 s. |
| `sniper_charge1` | `EM Fields 07.WAV` e `EM Fields 04.WAV` (EMF), `switch_01.ogg` (RD1) | Tenute solo le righe del sibilo vero di un campo elettromagnetico (1,62 kHz e armoniche), letto a velocità che cresce da 0,30 a 1,48 (il tono sale da circa 490 Hz a 2,4 kHz) e sempre più forte; sotto il ronzio di EM Fields 04 (passa-basso 3 kHz, sempre più veloce, -14 dB); alla fine lo scatto dell'interruttore (60 ms, passa-alto 900 Hz, -9 dB): 1,5 s. |
| `sniper_charge2` | `EM Fields 07.WAV` e `EM Fields 03.wav` (EMF), `switch_01.ogg` (RD1) | Un altro pezzo dello stesso sibilo, che sale a gradini (0,32, 0,5, 0,78, 1,15, 1,62 volte); sotto EM Fields 03 (passa-basso 4 kHz, da 0,6 a 1,5 volte, -13 dB); lo stesso scatto alla fine: 1,6 s. |
| `sniper_shot1` | `M_26P.wav`, `M_21P.wav` (FFL), un Mosin Nagant | Lo sparo registrato a media distanza (2,4 s, con la sua eco) più lo stesso fucile registrato da vicino (primi 0,6 s, -8 dB); +4 dB a 95 Hz; quattro eco tardive più scure del colpo stesso (da 0,23 a 0,94 s, passa-basso 2,5 kHz, da -20 a -30 dB); +6 dB con un limitatore veloce: 1,8 s. |
| `sniper_shot2` | `W_24P.wav`, `W_29P.wav` (FFL), un Tikka T3 | Come `sniper_shot1`: 2,1 s. |
| `sniper_shot3` | `E_18P.wav`, `E_25P.wav` (FFL), un Arisaka | Come `sniper_shot1`: 2,1 s. |
| `bullet_whiz1` | `swosh-39.flac` (QSW), un bastone di bambù agitato davanti al microfono; `M_21P.wav` (FFL) | Il sibilo (0,03-0,40 s), passa-alto 1,2 kHz, +10 dB a 8,8 kHz, letto a velocità che cala da 1,35 a 0,62 (il tono scende come quello di un proiettile che ti passa accanto); davanti lo schiocco del proiettile, i primi 25 ms dello sparo da vicino (passa-alto 2,5 kHz, -9 dB): 0,34 s. |
| `bullet_whiz2` | `swosh-37.flac` (QSW) | Un altro sibilo (0,08-0,44 s, +10 dB a 8,4 kHz, da 1,45 a 0,65 volte), senza schiocco: 0,31 s. |
| `rifle_reload1` | `mosin.wav` (TAB), un Mosin Nagant vero | 4,56-5,40 s: l'otturatore aperto, tirato, spinto e chiuso; passa-alto 150 Hz, riduzione del fruscio (FFT) e un espansore che abbassa il fruscio tra uno scatto e l'altro: 0,8 s. |
| `rifle_reload2` | `mosin.wav` (TAB) | Due pezzi (10,12-10,70 s e 11,15-11,50 s) uniti in dissolvenza, con la stessa pulizia: 0,9 s. |
| `cough1` | `cough1.wav` (OM1) | 0,06-1,1 s, rallentato a 0,94: 0,9 s. |
| `cough2` | `old-man-cough.flac` (AMC) | 2,44-3,62 s: 1,1 s. |
| `cough3` | `sickness.wav` (FHS) | 4,13-5,16 s, rallentato a 0,95: 1,0 s. |
| `splinter1-3` | `crack04`, `crack05`, `crack08` (Q35) | Il legno che si spacca (circa 0,4 s), accelerato a 1,08 / 1,08 / 1,05: 0,3-0,4 s. |
| `bone_crack1` | `Wet Break 9.wav` (ZLB), `crack09` (Q35) | L'osso che si spezza nella carne più uno schiocco di legno rallentato a 0,78 (-2 dB), passa-basso 8 kHz: 0,35 s. |
| `bone_crack2` | `crack07` (Q35), `Wet Break 2.wav` (ZLB) | Lo schiocco rallentato a 0,72 con lo scricchiolio umido sotto (-5 dB), passa-basso 8 kHz: 0,3 s. |
| `bone_crack3` | `impactcrunch01` (Q5C), `bfh1_wood_breaking_04.ogg` (RDF) | Uno scrocchio con il legno che si rompe rallentato a 0,78 (-3 dB), passa-basso 8 kHz: 0,4 s. |
| `vomit1` | `burble_01`, `burp_02`, `spit_02` (RDC), `mud_04`, `mud_02` (RDM) | Gorgoglio, conato (il rutto rallentato a 0,8), sputo (a 0,9), poi lo schizzo per terra (due tonfi di fango): 1,6 s. |
| `vomit2` | `cough_01`, `burp_01` (RDC), `spittakes.wav` (DKF), `mud_19` (RDM) | Un colpo di tosse (a 0,85), il conato (rutto a 0,76), lo spruzzo di una sputacchiata (0,36-1,2 s, passa-basso 5 kHz) e il fango: 1,35 s. |
| `leech_attach1` | `impactsplat07` (Q8W) | Accelerato a 1,1: 0,4 s. |
| `leech_attach2` | `impactsplat08` (Q8W), `mud_06.ogg` (RDM) | Lo schiaffo umido accelerato a 1,05 con il fango sotto (-8 dB): 0,3 s. |
| `leech_attach3` | `mud_08.ogg` (RDM), `impactsplat03` (Q8W) | Il fango con lo schiaffo umido accelerato a 1,15 (-6 dB): 0,3 s. |
| `static_crackle1` | `continuousspark.wav`, `spark.wav` (BME), `radio_noise_loop.wav` (RAD), `EM Fields 04.WAV` (EMF) | Scintille vere (5 prese dal crepitio continuo, più la scarica grande) ripetute a caso, sempre più fitte (da 5 a 70 al secondo) e più forti (da -20 a -2 dB), ognuna a velocità 0,75-1,4; sotto il fruscio della radio (12-17 s, accelerato a 1,5, passa-alto 400 Hz, da -34 a -14 dB) e il ronzio di EM Fields 04 (passa-basso 5 kHz, sempre più veloce, da -30 a -15 dB): 3,0 s. |
| `static_crackle2` | `continuousspark.wav`, `spark.wav` (BME), `radio_noise_loop.wav` (RAD), `EM Fields 07.WAV` (EMF) | Le stesse scintille (da 6 a 80 al secondo), la radio da 31-36 s (accelerata a 1,6) e il sibilo di EM Fields 07 (solo le righe, letto da 0,22 a 0,42 volte: un fischio basso che sale): 2,8 s. |
| `cave_creak1` | `grind_stone.wav` (LAL), `bfh1_rock_falling_01.ogg` (RDF), `rain-thunder.ogg` (WUX) | La pietra che stride rallentata a 0,55 (passa-basso 2,2 kHz), sassolini che cadono dopo 1 s (passa-alto 400 Hz, -9 dB), un filo di rombo del tuono (solo sotto 180 Hz, -10 dB): 2,3 s. |
| `cave_creak2` | `door_creak_close.wav`, `floor_creak3.wav` (LAL), `sfx100v2_stones_02.ogg` (RD2), `Thunder, Very Close, Rain, 01.wav` (IJT) | Il cigolio di una porta rallentato a 0,4 (passa-basso 1,6 kHz: diventa un gemito della roccia), lo scricchiolio di un pavimento a 0,6 (-8 dB), sassi dopo 1,45 s (passa-alto 400 Hz, -9 dB), il rombo del tuono (solo sotto 180 Hz, -12 dB): 2,3 s. |
| `cave_rumble1` | `cave_in_-_starninjas_0.ogg` (SNC, lenticchie versate in una pentola), `bfh1_rock_breaking_02.ogg`, `bfh1_rock_falling_03.ogg` (RDF), `rain-thunder.ogg` (WUX) | Il crollo (0,2-2,4 s) rallentato a 0,6 (passa-basso 3 kHz), la roccia che si rompe (a 0,7) e che cade (a 0,8), il rombo del tuono (solo sotto 160 Hz, a 0,55): 3,3 s. |
| `cave_rumble2` | `cave_in_-_starninjas_0.ogg` (SNC), `bfh1_rock_falling_01.ogg` (RDF), `sfx100v2_stones_01.ogg` (RD2), `Thunder, Very Close, Rain, 01.wav` (IJT) | Un altro pezzo del crollo (2,0-4,1 s) a 0,62 (passa-basso 2,6 kHz), la roccia che cade (a 0,78), i sassi (a 0,8), il rombo del tuono (solo sotto 160 Hz, a 0,55): 2,9 s. |
| `gas_hiss1` | `sfx100v2_air_01.ogg` (RD2), uno sfiato d'aria | 0,02-2,6 s con il volume reso costante (lo sfiato che si spegne diventa una perdita continua), passa-basso 11 kHz: 2,5 s. |
| `gas_hiss2` | `sfx100v2_air_02.ogg` (RD2) | La parte costante ripetuta avanti e al contrario con dissolvenze di 0,25 s, rallentata a 0,9, passa-basso 10 kHz: 2,2 s. |
| `flatline1` | `Phone3.wav` (OM2), il tono di linea vero di un telefono (425 Hz) | Tenuto solo il tono, alzato di 2,2 volte (circa 935 Hz), tagliato in tre bip di 0,12 s ogni 0,86 s e poi il tono fisso di 2,35 s che si spegne in 0,5 s: 4,9 s. |
| `death_hit1` | `qubodup-BangShort.ogg` (Q3B), `Muffled Distant Explosion` (NEN) | Il tamburo rallentato a 0,78 con lo scoppio rallentato a 0,36 (passa-basso 900 Hz): un colpo sordo e profondo con la sua coda; compressore: 3,3 s. |
| `death_hit2` | `bang_03.ogg` (RDB), `Muffled Distant Explosion` (NEN) | Lo scoppio rallentato a 0,42 (passa-basso 700 Hz) e il tamburo a 0,68 (passa-basso 1,5 kHz), più un'eco da stanza fatta con i bassi del suono stesso (10 ripetizioni tra 61 e 643 ms); compressore: 3,7 s. |
| `wake_gasp1` | `gasp1.wav` (OM1), un respiro vero | Il respiro dentro (0,08-0,62 s) e quello fuori (1,18-1,78 s) avvicinati, con una riduzione del fruscio (FFT): 1,0 s. |
| `wake_gasp2` | `freakedbreath.wav` (OM1) | 0,18-1,2 s, con una riduzione del fruscio: 0,7 s. |

| `sneeze1` | `sneeze.flac` (QSN), uno starnuto vero | Solo lo "ciù" (da 0,27 s), passa-alto 70 Hz: 0,55 s. |
| `sneeze2` | `sneeze.ogg` (ZSN) | Solo lo "ciù" (da 0,39 s): 0,3 s. |
| `sneeze3` | `sneeze.flac` (QSN) | Come `sneeze1`, accelerato a 1,12: 0,5 s. |
| `sneeze_ah1` | `sneeze.flac` (QSN) | Il respiro prima dello starnuto (0-0,27 s), due volte: il secondo 0,55 s dopo, accelerato a 1,07 ("ah... AH..."): 0,8 s. |
| `sneeze_ah2` | `sneeze.ogg` (ZSN) | Lo stesso con il respiro dell'altro starnuto (0,11-0,31 s), il secondo a 1,08: 0,7 s. |
| `sniff1` | `nose.ogg` (RDC) | Passa-alto 150 Hz: 0,3 s. |
| `sniff2` | `breath.ogg` (RDC) | I primi 0,32 s, accelerati a 1,15: 0,26 s. |
| `fart1` | `whoopee_1.wav` (DKP) | +8 dB con un limitatore: 0,35 s. |
| `fart2` | `gastricdistress.wav` (LFA) | 2,06-3,04 s, passa-alto 40 Hz: 1,0 s. |
| `fart3` | `gastricdistress.wav` (LFA) | 11,90-13,16 s (tre di fila), +4 dB con un limitatore: 1,3 s. |
| `fart4` | `gastricdistress.wav` (LFA) | 8,37-8,88 s: 0,5 s. |
| `accident1` | `gastricdistress.wav` (LFA), `impactsplat01` e `impactsplat02` (Q8W) | Il pezzo lungo (4,40-6,70 s, dissolvenza di 0,25 s) con due schiaffi umidi dopo 0,35 s (-5 dB) e 1,6 s (-8 dB), +3 dB con un limitatore: 2,5 s. |
| `accident2` | `gastricdistress.wav` (LFA), `impactsplat02` (Q8W) | 0,02-1,26 s, poi 16,97-17,66 s (-2 dB) e lo schiaffo umido dopo 0,25 s (-5 dB): 1,7 s. |
| `stomach1-3` | `mud_18`, `mud_11`, `mud_03`, `mud_19`, `mud_14` (RDM), `gastricdistress.wav` (LFA) | Da 4 a 6 bolle di fango rallentate a 0,5 (un'ottava sotto) e scurite (passa-basso 1,1 kHz), sopra un brontolio: un pezzo di Gastric Distress (13,25-14,35 / 11,90-12,70 / 18,14-19,05 s) rallentato a 0,42, passa-basso 650 Hz, -4 dB: 2,6 / 1,9 / 2,3 s. |
| `hiccup1-3` | `slightscream-02`, `-08`, `-12` (QVS) | Solo l'inizio della voce (170 ms dal primo suono), accelerato a 1,45, dissolvenza di 60 ms: un "hic!" di 0,13 s. |
| `ouch1-3` | `slightscream-01`, `-03`, `-11` (QVS) | Accelerati a 1,04: 0,4 / 0,5 / 0,25 s. |
| `flies1` | `insect0.ogg` (FVI) | Lo stesso ronzio due volte, il secondo 0,6 s dopo (-2 dB), dissolvenze morbide, passa-alto 200 Hz: 1,35 s. |
| `flies2` | `insect2.ogg`, `insect5.ogg` (FVI) | Uno dopo l'altro (il secondo dopo 0,5 s, -1 dB): 1,0 s. |
| `piece_pop1` | `plop_02.ogg`, `spring_03.ogg` (RD1) | Il "plop" con la molla dopo 50 ms (-4 dB), +7 dB con un limitatore: 0,4 s. |
| `piece_pop2` | `plop_01.ogg`, `spring_04.ogg` (RD1) | Il "plop" con la molla accelerata a 1,15 dopo 40 ms (-5 dB), +8 dB con un limitatore: 0,33 s. |
| `piece_bonk1` | `hit_01.ogg`, `spring_03.ogg` (RD1) | Il colpo con la molla a 1,4 (-8 dB), +5 dB con un limitatore: 0,28 s. |
| `piece_bonk2` | `hit_03.ogg`, `spring_04.ogg` (RD1) | Il colpo con la molla a 1,6 (-9 dB): 0,24 s. |
| `reattach1` | `impactsplat03` (Q8W), `plop_02.ogg` (RD1) | I primi 0,45 s dello schiaffo umido e il "plop" dopo 0,3 s (-3 dB): 0,46 s. |
| `reattach2` | `impactsplat01` (Q8W), `plop_01.ogg` (RD1) | I primi 0,4 s e il "plop" rallentato a 0,9 dopo 0,26 s (-3 dB): 0,4 s. |
| `leper_bell1-3` | `bell_01.ogg`, `bell_02.ogg`, `bell_03.ogg` (RD1), una campanella vera | Passa-alto 150 Hz; il primo +3 dB con un limitatore: 1,2 / 0,4 / 1,3 s (il terzo è la campanella scossa). |

## Eventi con suoni di Minecraft

Questi eventi non hanno file nella mod: il `sounds.json` richiama i file di Minecraft stesso con un'intonazione diversa. Non servono crediti.

| Evento | File di Minecraft (intonazione) |
|---|---|
| `letale:scope_in` | `item/spyglass/use` (0,9 / 1,0 / 0,8) |
| `letale:heartbeat` | `mob/warden/heartbeat_1` (1,0), `heartbeat_2` (1,0), `heartbeat_3` (1,05), `heartbeat_4` (0,95) |
| `letale:infected_groan` | `mob/zombie/say1` (1,2), `mob/zombie/say2` (1,25), `mob/zombie/say3` (1,15), `mob/zombie_villager/say1` (1,1) |
| `letale:leech_burn` | `random/fizz` (1,2 / 1,0 / 0,85) |
| `letale:blood_moon` | `event/raid/raidhorn_01` (0,75), `raidhorn_02` (0,7), `raidhorn_03` (0,8) |
| `letale:rabid_snarl` | `mob/hoglin/angry1` (1,15), `mob/hoglin/angry4` (1,2), `mob/wolf/classic/growl1` (0,75), `mob/pig/say1` (0,6) |
| `letale:egg_burst` | `mob/turtle/egg/egg_break1` (0,8), `egg_break2` (0,75), `mob/slime/big1` (0,8), `mob/slime/big2` (0,9) |
| `letale:web_shot` | `mob/llama/spit1` (1,3 e 1,5), `mob/llama/spit2` (1,2) |
| `letale:enderman_toss` | `mob/endermen/scream1` (0,9), `scream3` (0,85), `portal` (1,0), `portal2` (0,9) |
| `letale:flask_break` | `random/glass1` (1,1), `random/glass2` (1,2), `random/glass3` (1,15) |
| `letale:heart_unlock` | `random/levelup` (1,1 e 1,25), `block/amethyst/resonate1` (1,0), `block/amethyst/resonate2` (1,1) |
| `letale:run_start` | `block/bell/bell_use01` (0,55), `block/bell/bell_use02` (0,5) |
| `letale:victory` | `ui/toast/challenge_complete` (1,0): è stereo, quindi si sente uguale, senza attenuazione |
| `letale:itch` | `item/brush/brushing_generic1-4` (1,35): il pennello dell'archeologia, come una grattata |
| `letale:sniff` | oltre ai due file della mod, `mob/fox/sniff1` e `sniff3` (0,72) |
