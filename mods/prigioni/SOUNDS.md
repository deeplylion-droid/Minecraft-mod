# Suoni di Prigioni

Tutti i file di `src/main/resources/assets/prigioni/sounds/` partono da **registrazioni vere** prese da OpenGameArt, con licenza **CC0**, **CC-BY 3.0** o **CC-BY 4.0**. Sono stati tagliati, cambiati di tono e di velocità, filtrati, mescolati: nessun suono è sintetizzato. Anche le sirene sono la registrazione di una sirena vera, letta a velocità variabile perché segua la curva giusta (whoop, sirena antiaerea, bitonale dei pompieri). Nessun evento usa i suoni di Minecraft.

Preparazione comune: mono, 44,1 kHz, OGG Vorbis q5. Ogni file che non è un giro ha un passa-alto a 45 Hz (35 Hz per i colpi di fucile, 40 Hz per le raffiche della torretta, 18 Hz per l'esplosione atomica); il silenzio è tolto all'inizio e alla fine e il picco è portato a -1 dB. Le varianti più deboli di un evento sono state alzate con un limitatore, così le varianti hanno lo stesso volume. I dodici **giri** (segnati "giro" nella tabella: `alarm`, `raid_alarm`, `riot`, `bus_engine`, `van_engine`, `plane_engine`, `fire_siren`, `water_spray`, `build`, `phone_ring`, `laser_hum`, `jetpack`) si ripetono senza stacco: il punto di chiusura è quello in cui la fine assomiglia di più all'inizio, con una dissolvenza incrociata, e filtri ed eco passano anche loro attraverso la giuntura. L'audio non è stato ascoltato (nel sandbox non si sente): è stato controllato con gli spettrogrammi, le misure di volume e un controllo numerico delle giunture dei giri.

## Crediti obbligatori (CC-BY)

- **Gregor Quendel**, "Free Crowd Cheering Sounds" (CC-BY 4.0): https://opengameart.org/content/free-crowd-cheering-sounds (www.gregorquendel.com). Un pezzo di "03 - Strong cheering - I", tagliato e mescolato, per il tifo dei prigionieri (`crowd_cheer`).
- **Little Robot Sound Factory**, "Coins Sound Effects Library" (CC-BY 3.0): https://opengameart.org/content/coins-sound-effects-library, www.littlerobotsoundfactory.com. Monete che cadono (`Coins_Pouring_00` e `_05`), tagliate, per la paga grossa (`cash_big`).
- **qubodup** (Iwan Gabovitch), "Car Engine Loop 96kHz, 4s" (CC-BY 3.0, anche GPL; qui usato come CC-BY 3.0): https://opengameart.org/content/car-engine-loop-96khz-4s. Rallentato, per il motore del pullman e del furgone.
- **kurt**, "Engine Sound" (CC-BY 3.0): https://opengameart.org/content/engine-sound. Solo i bassi, per il rombo di pullman, furgone, aereo, atterraggio e jetpack.
- **jakobthiesen** (Freesound 188423), giro fatto da **AntumDeluge**, "Airplane Prop Loop" (CC-BY 3.0): https://opengameart.org/content/airplane-prop-loop. Per i motori dell'aereo e l'atterraggio.
- **Mike Koenig** ("Tires Squealing", Soundbible), montato da **qubodup**: "Car Tire Skid Squealing" (CC-BY 3.0): https://opengameart.org/content/car-tire-skid-squealing. Lo stridio delle gomme all'atterraggio.
- **qubodup**, "Car tire squeal skid loop" (CC-BY 3.0), da una registrazione di audible-edge (Freesound 71739, CC0): https://opengameart.org/content/car-tire-squeal-skid-loop. Ancora le gomme all'atterraggio.
- **Yucchi** (YucchiNyan), "Yucchi's Assorted Sounds 1" (CC-BY 3.0): https://opengameart.org/content/yucchis-assorted-sounds-1. La bomboletta spray (`Spray.ogg`) dentro l'estintore.
- **dklon**, "EM Fields Pack 1" (CC-BY 3.0): https://opengameart.org/content/em-fields-pack-1. Il ronzio vero di un campo elettromagnetico per la barriera laser, le scosse e il flash della foto segnaletica.
- **joedeshon**, "Slide whistle down": https://freesound.org/people/joedeshon/sounds/79671/. Pubblicato su OpenGameArt da diligentcircle (CC-BY 3.0): https://opengameart.org/content/slide-whistle-down. Il fischio della bomba che cade.

## Fonti

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| SIR | Sirens and Alarm Noise | aquinn | CC0 | https://opengameart.org/content/sirens-and-alarm-noise |
| CRS | Crowd Shouting/Speaking Ambience | StarNinjas | CC0 | https://opengameart.org/content/crowd-shoutingspeaking-ambience |
| HAE | Male Grunt/Yelling sounds | HaelDB | CC0 (anche OGA-BY 3.0) | https://opengameart.org/content/male-gruntyelling-sounds |
| GRU | grunts of male death and pain | thebardofblasphemy | CC0 | https://opengameart.org/content/grunts-male-death-and-pain |
| GQC | Free Crowd Cheering Sounds | Gregor Quendel | CC-BY 4.0 | https://opengameart.org/content/free-crowd-cheering-sounds |
| WDN | Well Done (applausi registrati da lui) | qubodup | CC0 (dal 2024: il nome del file dice ancora "CCBY3") | https://opengameart.org/content/well-done |
| OM1 | Sound Effects Pack | OwlishMedia (su Freesound: owlstorm) | CC0 | https://opengameart.org/content/sound-effects-pack |
| OM2 | 202 More Sound Effects | OwlishMedia | CC0 | https://opengameart.org/content/202-more-sound-effects |
| RD1 | 100 CC0 SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-sfx |
| RD2 | 100 CC0 SFX #2 | rubberduck | CC0 | https://opengameart.org/content/100-cc0-sfx-2 |
| RDB | 25 CC0 bang / firework SFX | rubberduck | CC0 | https://opengameart.org/content/25-cc0-bang-firework-sfx |
| RDF | 75 CC0 breaking / falling / hit sfx | rubberduck | CC0 | https://opengameart.org/content/75-cc0-breaking-falling-hit-sfx |
| RDW | 100 CC0 metal and wood SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-metal-and-wood-sfx |
| QEL | Car Engine Loop 96kHz, 4s | qubodup (Iwan Gabovitch) | CC-BY 3.0 (anche GPL) | https://opengameart.org/content/car-engine-loop-96khz-4s |
| KRT | Engine Sound (registrato guidando) | kurt | CC-BY 3.0 | https://opengameart.org/content/engine-sound |
| PAU | Engine sounds(2) | pauliuw | CC0 | https://opengameart.org/content/engine-sounds2 |
| PRP | Airplane Prop Loop | jakobthiesen (Freesound 188423), giro di AntumDeluge | CC-BY 3.0 | https://opengameart.org/content/airplane-prop-loop |
| GGB | Car Sound Effects Pack (Low Quality) | GGBotNet | CC0 | https://opengameart.org/content/car-sound-effects-pack-low-quality |
| SKD | Car Tire Skid Squealing | Mike Koenig (Soundbible), montato da qubodup | CC-BY 3.0 | https://opengameart.org/content/car-tire-skid-squealing |
| SQL | Car tire squeal skid loop | qubodup, da audible-edge (Freesound 71739) | CC-BY 3.0 | https://opengameart.org/content/car-tire-squeal-skid-loop |
| ELV | old elevator door | sinny | CC0 | https://opengameart.org/content/old-elevator-door |
| YUC | Yucchi's Assorted Sounds 1 | Yucchi (YucchiNyan) | CC-BY 3.0 | https://opengameart.org/content/yucchis-assorted-sounds-1 |
| LRS | Coins Sound Effects Library | Little Robot Sound Factory | CC-BY 3.0 | https://opengameart.org/content/coins-sound-effects-library |
| BMM | Mechanical Sounds | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/mechanical-sounds |
| BME | Electricity Sound Effects (un piccolo generatore Tesla) | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/electricity-sound-effects-0 |
| EMF | EM Fields Pack 1 | dklon | CC-BY 3.0 | https://opengameart.org/content/em-fields-pack-1 |
| LAL | Various Sound Effects | laleksic | CC0 | https://opengameart.org/content/various-sound-effects |
| XYL | Children's Xylophone | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/childrens-xylophone |
| KAL | Kalimba Two-Notes | railkill | CC0 | https://opengameart.org/content/kalimba-two-notes |
| DRB | Doorbell ring (la registrazione "Doorbell-old-tring" di Wikimedia Commons) | qubodup | CC0 | https://opengameart.org/content/doorbell-ring |
| CHT | Modern Ringtone [Chirptone] (fatta con il pigolio vero di un pulcino) | Zane Little Music | CC0 | https://opengameart.org/content/modern-ringtone-chirptone |
| KEY | Keyboard Soundpack #1 [Typing and Single Keystrokes] | unicaegames | CC0 | https://opengameart.org/content/keyboard-soundpack-1-typing-and-single-keystrokes |
| MCB | 7 mechanical clicks and buzzes | qubodup | CC0 | https://opengameart.org/content/7-mechanical-clicks-and-buzzes |
| CAM | Camera | themightyglider | CC0 | https://opengameart.org/content/camera |
| BAL | Balloon Sounds | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/balloon-sounds |
| FFL | The Free Firearm Sound Library | Ben Jaszczak, Brian Nelson, Kevin Heras, Matthew Nanney (su OpenGameArt: bart) | CC0 | https://opengameart.org/content/the-free-firearm-sound-library |
| SNC | 10 Clicks and Switches | StarNinjas | CC0 | https://opengameart.org/content/10-clicks-and-switches |
| WRK | 68 Workshop Sounds | bart | CC0 | https://opengameart.org/content/68-workshop-sounds |
| MIN | Metal Interactions | qubodup | CC0 | https://opengameart.org/content/metal-interactions |
| SCR | Scrapes (un oggetto trascinato su un blocco di cemento) | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/scrapes |
| THW | Thwack Sounds | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/thwack-sounds |
| SLW | Slide whistle down | joedeshon (su OpenGameArt: diligentcircle) | CC-BY 3.0 | https://opengameart.org/content/slide-whistle-down |
| NEN | Muffled Distant Explosion | NenadSimic | CC0 | https://opengameart.org/content/muffled-distant-explosion |
| WUX | Rain + Long Thunder | WuxiaScrub | CC0 | https://opengameart.org/content/rain-long-thunder |

## File per file

| File | Da (file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `alarm1` (giro, 3,00 s) | `siren_0.mp3` (SIR) | Il tono di una sirena vera (26,28-30,26 s) letto a velocità variabile: un "whoop" che sale di un'ottava (da 400 a 800 Hz in 0,56 s), quattro per giro; sotto il tono che vibra della stessa registrazione (16,30-17,75 s, -11 dB) per la raspa da clacson. Saturazione, banda 160-6500 Hz, eco corta (47/89/151 ms). |
| `raid_alarm1` (giro, 6,00 s) | `siren_0.mp3` (SIR) | Lo stesso tono piegato su un ululato lento da sirena antiaerea (sale in 2,5 s, resta, scende), due toni a una terza minore (470 e 559 Hz); saturazione leggera, banda 120-2600 Hz ed eco lunghe (190/430/780 ms), come sentita da lontano. |
| `fire_siren1` (giro, 3,72 s) | `siren_0.mp3` (SIR) | Bitonale dei pompieri (587 e 440 Hz, 0,62 s per tono, tre volte): due trombe un po' stonate tra loro (+0,6%) e una terza tromba un'ottava sotto (da 3,53-5,02 s, -14 dB); saturazione, banda 150-5200 Hz, eco 85/170/260 ms. |
| `riot1` (giro, 5,00 s) | `crowd_shouting_0.ogg` (CRS), metalli di RDW e RDF, `3yell9`, `yell2`, `2yell11` (HAE) | La folla che grida (3,0-8,6 s) con i colpi sulle sbarre ogni 0,5 s (ogni colpo sono 2-3 colpi di metallo insieme, a velocità 0,78-1,02, più uno doppio ogni quattro), due pezzi di metallo che cadono e tre urla arrabbiate (a 0,9-0,95, passa-basso 3,8 kHz, -7 dB); riverbero 1,3 s, limitatore. |
| `riot_end1` (4,20 s) | `crowd_shouting_0.ogg` (CRS), `attention-whistle.wav` (OM1), `death pain grunts.wav` (GRU) | La folla (10,0-14,6 s) che si spegne in fretta, un brusio della stessa registrazione (18,0-22,6 s, passa-basso 900 Hz), il fischietto della guardia (come `whistle1`, 1,05 s) e due lamenti (10,06-12,29 s a 0,84 e 23,88-25,72 s a 0,78, passa-basso 2,2 kHz); riverbero 1,3 s. |
| `bus_engine1` (giro, 4,38 s) | `engine-loop-1.wav` (QEL), `enginehum3.ogg` (KRT), `engine_sound.mp3` (PAU) | Il motore d'auto rallentato a 0,6 (un diesel grosso), sotto i bassi del motore di KRT (da 4,0 s, sotto 260 Hz, -3 dB) e PAU rallentato a 0,72 (banda 250-2600 Hz, -10 dB); saturazione leggera, +3 dB a 70 Hz. |
| `bus_horn1` (0,84 s) | `Car_Horn.ogg` (GGB), un clacson d'auto vero | Abbassato a 0,78 e a 0,93 e sommato (due trombe a una terza, più gravi di un'auto); due colpi di 0,2 e 0,38 s; riverbero corto. |
| `bus_door1` (1,19 s) | `sfx100v2_air_02.ogg` (RD2), `old_elevator_door.mp3` (ELV), `metal_close_01.ogg` (RDW), `Car_Door_Close.ogg` (GGB) | Lo sfiato d'aria rallentato a 0,82 ("pshhh"), la porta che si ribalta (ELV 0,25-0,95 s accelerato a 1,35, -11 dB), poi il "clack" della chiusura (metallo con passa-basso 2,5 kHz e porta d'auto con passa-basso 1,8 kHz). |
| `van_engine1` (giro, 3,47 s) | `engine-loop-1.wav` (QEL), `engine_sound.mp3` (PAU), `enginehum.ogg` (KRT) | Il motore d'auto rallentato a 0,8, PAU a 0,92 (banda 150-3500 Hz, -7 dB) e i bassi di KRT (sotto 420 Hz, -8 dB); saturazione leggera. |
| `van_door1` (1,45 s) | `old_elevator_door.mp3` (ELV), `Car_Door_Close.ogg` (GGB), `metal_open_01.ogg` (RDW) | La porta che scorre sulla guida (ELV 0,15-1,3 s accelerato a 1,18), poi il colpo della porta d'auto e lo scatto del fermo (passa-basso 4 kHz, -14 dB). |
| `plane_engine1` (giro, 4,49 s) | `airplane_prop.flac` (PRP), `enginehum3.ogg` (KRT) | L'elica due volte, la seconda a 0,983 (due motori che battono tra loro, -2 dB), sotto i bassi di KRT (sotto 200 Hz, -9 dB); banda 40-9000 Hz. |
| `plane_touchdown1` (3,99 s) | `skid-piece.wav` (SKD), `tires_squal_loop.wav` (SQL), `airplane_prop.flac` (PRP), `enginehum3.ogg` (KRT), `Car_Hood_Close.ogg` (GGB) | Il colpo del carrello (cofano d'auto con passa-basso 500 Hz), due stridii di gomme (SKD com'è e a 0,9), un pezzo di SQL (a 0,95, -8 dB), i motori che rallentano (da 1 a 0,82 volte) e il rombo della pista (KRT sotto 300 Hz); riverbero 1,2 s. |
| `water_spray1` (giro, 3,89 s) | `tap-water-1.wav` (OM1), `sfx100v2_loop_water_01.ogg` e `_03.ogg`, `sfx100v2_air_01.ogg` (RD2) | Un getto d'acqua vero (2,0 s in poi) con due scrosci d'acqua (-3 e -6 dB) e il sibilo di uno sfiato d'aria (sopra 2,5 kHz, -12 dB); +2 dB a 3,5 kHz. |
| `extinguisher1-2` (1,27 / 1,20 s) | `sfx100v2_air_01.ogg`, `_02.ogg` (RD2), `Spray.ogg` (YUC) | Aria compressa vera rallentata a 0,9 (1) o a 0,86 (2) con la bomboletta sopra (a 0,85; nel 2 due volte, a 0,75 e 0,95); nel 1 anche il colpo della valvola (primi 0,25 s di `air_02` a 0,7). +3 dB a 900 Hz, riverbero corto. |
| `cash1-3` (0,56 / 1,23 / 0,95 s) | `bell_01.ogg`, `bell_02.ogg` (RD1), `Money_32`, `Money_18`, `Money_16` (OM2), `lightclunk1.wav` (BMM), `drawer_open.wav` (LAL) | Il "ding" di un campanello vero con soldi veri: 1 la leva della cassa, il ding e le monete; 2 il cassetto, il ding un po' più alto (1,06) e altri soldi; 3 le monete e il ding più alto (1,12). Nel 2 e nel 3 i picchi delle monete sono smussati, così le tre varianti suonano uguali. Riverbero 0,5 s. |
| `cash_big1` (2,67 s) | `bell_01.ogg` (RD1), `drawer_open.wav` (LAL), `Coins_Pouring_00.wav`, `_05.wav` (LRS), `Money_32.wav` (OM2) | Ding, cassetto, poi le monete che cadono a cascata per quasi due secondi (due registrazioni, la seconda dissolta) e i soldi in mano alla fine; riverbero 0,6 s. |
| `build1` (giro, 5,21 s) | `sfx100v2_loop_construction_site.ogg` (RD2), `workshop - wood hammering`, `drill long`, `metal hammering` (WRK), `bfh1_rock_falling_02`, `_03` (RDF) | Il cantiere sotto (-9 dB), sopra sei martellate su legno, il trapano (1,45 s), sassi che cadono e tre colpi su metallo; riverbero 0,7 s che gira con il giro, limitatore. |
| `upgrade_done1` (2,40 s) | `child's_xylophone-2.wav` (XYL), `bell_01.ogg` (RD1), `kalimba.wav` (KAL) | La scala che sale su uno xilofono giocattolo (accelerata a 1,2), poi il campanello (-7 dB) e la kalimba un'ottava sopra (0,33-0,92 s, -9 dB) insieme come nota finale; riverbero 0,9 s. |
| `phone_ring1` (giro, 2,30 s) | `chirptone.wav` (CHT), `Phone_vibrate.wav` (OM1) | La suoneria (primi 1,72 s) con la vibrazione di un telefono vero sotto (0,55-1,8 s, -13 dB); il resto del giro è la pausa tra due squilli. Riverbero corto che gira con il giro. |
| `phone_tap1-2` (0,09 / 0,08 s) | `tap.wav` (OM1), il colpetto vero di un dito | 0,17-0,32 s, alzato a 1,4 / 1,75, passa-alto 700 Hz. |
| `phone_pickup1` (0,47 s) | `switch_on.wav` (LAL), `Phone1.wav` (OM2) | Lo scatto dell'interruttore (-8 dB) e i bip veri dei tasti di un telefono (solo il tono, 1044-2347 Hz) in salita: do-mi-sol-si-re. |
| `phone_hangup1` (0,62 s) | `Phone1.wav` (OM2), `switch_off.wav` (LAL) | Gli stessi bip in discesa (re-sol-do), poi lo scatto dell'interruttore (-8 dB). |
| `shutter1-2` (0,66 / 0,93 s) | `Camera_01.wav` (OM2), `EM Fields 07.WAV` (EMF), `photo.ogg` (CAM), `balloon_pop.flac` (BAL) | 1: lo scatto (0,02-0,45 s) con il fischio di ricarica del flash (solo il sibilo di EMF, letto da 1,6 a 3,4 volte, -15 dB). 2: lo scatto di CAM (primi 0,88 s) con un palloncino che scoppia (primi 0,12 s, alzato a 1,7, banda 300-5000 Hz, -12 dB) come "pop" del flash. Riverbero 0,4 s. |
| `turret_shot1-3` (0,75 / 0,76 / 0,59 s) | `P_32P.wav`, `C_29P.wav`, `G_33P.wav` (FFL), `lightclunk2.wav` (BMM) | Raffiche vere: 1 PPSh (4 colpi, accelerata a 1,05), 2 AK-47 (4 colpi, a 1,22), 3 Carl Gustav M45 (3 colpi, a 1,12), con l'eco del poligono e una dissolvenza di 0,45 s; sotto il primo colpo un piccolo clunk meccanico (passa-alto 400 Hz, -16 dB); +2 dB a 3,5 kHz. |
| `turret_turn1-2` (0,64 / 0,75 s) | `robotics1.wav`, `robotics2.wav` (OM1), `click.4`, `click.2` (SNC) | Il ronzio vero di un servo (0,06-0,62 s / 0,03-0,62 s a 0,9) che finisce con un clic (preso intorno al suo picco, rallentato a 0,8, -10 dB); passa-alto 250 Hz, riverbero corto. |
| `rifle_shot1-3` (0,68 / 0,44 / 0,78 s) | `D_32P.wav`, `U_14P.wav`, `C_28P.wav` (FFL) | Colpi singoli veri: 1 AR-15, 2 SKS, 3 AK-47, con la loro eco del poligono (tagliati a 1,3 s con dissolvenza dagli ultimi 0,55 s); +2 dB a 110 Hz. |
| `laser_hum1` (giro, 3,99 s) | `EM Fields 04.WAV`, `05.WAV`, `07.WAV` (EMF) | Il ronzio a 124 Hz di EMF 04 (8,75-10,0 s: un secondo che si chiude su sé stesso, ripetuto), quello più brillante di EMF 05 (7,0-12,7 s, livello reso costante, passa-basso 6 kHz, -8 dB) e il sibilo a 1624 Hz di EMF 07 (-16 dB); pulsazione lenta (otto per giro, ±10%), +3 dB a 124 Hz, passa-basso 5 kHz. |
| `laser_zap1-2` (0,36 / 0,37 s) | `spark.wav`, `continuousspark.wav` (BME), `EM Fields 04.WAV`, `05.WAV`, `07.WAV` (EMF) | Scintille vere con il ronzio di EMF saturato (1: EMF 04 una quinta sopra; 2: EMF 05); nel 1 il sibilo di EMF 07 che scende da 2 a 0,6 volte ("pew", -11 dB). Riverbero corto, picchi delle scintille smussati. |
| `electric1-2` (0,91 / 0,80 s) | `EM Fields 04.WAV` (EMF), `spark.wav`, `continuousspark.wav` (BME) | Il ronzio a 124 Hz saturato forte ("ZZZT") con una scintilla all'inizio e un crepitio fatto di singole scintille prese da `continuousspark` (45-50 al secondo, a velocità 0,8-1,3). 1: una scossa lunga. 2: tre scosse (0 / 0,24 / 0,48 s). |
| `cell_door_open1-2` (2,47 / 1,86 s) | `lock_open_01`, `metal_close_01` (RDW), `old_elevator_door.mp3` (ELV), `key_open_01`, `metal_09` (RD1), `door_creak_open.wav` (LAL), `metal_interaction2.wav` (MIN) | 1: la serratura, la porta a sbarre che scorre (ELV 0,85-2,85 s a 0,92) e il clunk quando si ferma (passa-basso 3 kHz, -8 dB). 2: la chiave, il cigolio (0,08-0,72 s rallentato a 0,72), le sbarre che tremano (-8 dB) e il colpo alla fine (passa-basso 2,5 kHz, -7 dB). Riverbero da corridoio di 1,1 s. |
| `cell_door_close1-2` (1,65 / 1,87 s) | `old_elevator_door.mp3` (ELV), `metal_slam_01`, `metal_close_01` (RDW), `metal_05`, `slam_05`, `metal_08`, `key_open_02` (RD1), `door_creak_close.wav` (LAL) | 1: la porta che scorre veloce (ELV 1,25-1,95 s a 1,2), lo sbattere contro il telaio (con la fine di ELV, 2,03-2,9 s) e le sbarre che suonano (-11 dB). 2: il cigolio (0,15-0,9 s a 0,8, -6 dB), lo sbattere, le sbarre e la chiave girata mezzo secondo dopo (-7 dB). Riverbero da corridoio di 1,2 s. |
| `door_break1-2` (1,80 / 1,47 s) | `slam_02`, `slam_06` (RD1), `metal_hit_01`, `metal_falling_01`, `metal_falling_02` (RDW), `bang_01`, `bang_04` (RDB), `bfh1_metal_hit_04`, `bfh1_metal_falling_02`, `_04`, `bfh1_breaking_02`, `bfh1_rock_breaking_01`, `bfh1_rock_falling_03`, `_09` (RDF) | Un colpo enorme (sbattere, colpo di metallo e uno scoppio rallentato a 0,8 / 0,75), la porta che cade (metalli che cadono) e pezzi di cemento, più piano; +3 dB a 120 Hz, riverbero 1,3 s. |
| `cuffs1-2` (0,38 / 0,55 s) | `workshop - ratchet2`, `ratchet1` (WRK), `Key_Lock_Door_30`, `_11` (OM2), `keys_01`, `keys_04` (RDW) | Il cricchetto vero di un attrezzo accelerato a 1,45-1,5 (1: una passata; 2: due scatti corti), poi lo scatto di una serratura, con una catenella sotto (-13 / -14 dB); passa-alto 300 Hz. |
| `baton1-3` (0,34 / 0,45 / 0,49 s) | `thwack-06`+`-03`, `-07`+`-02`, `-09`+`-05` (THW) | Un colpo secco con uno sordo sotto (-4 dB), nel 2 e 3 rallentati a 0,9 / 0,95; +3 dB a 150 Hz, riverbero corto. |
| `whistle1-2` (1,30 / 1,24 s) | `attention-whistle.wav` (OM1), un fischio vero fatto con la bocca | 0,17-0,63 s, tono alzato di 1,47 volte e allungato senza cambiarlo, trillo da fischietto (vibrato e tremolo a 31 ± 3 Hz), passa-alto 900 Hz, +3 dB a 2,9 kHz. 1: un fischio lungo (0,85 s). 2: uno corto e uno più lungo che cala alla fine. Riverbero 0,9 s. |
| `spoon_dig1-3` (1,02 / 1,18 / 0,97 s) | `scrape-3`, `-6`, `-7`, `-4` (SCR), `bfh1_rock_falling_06`, `_07`, `_08` (RDF) | Passate su un blocco di cemento (1: una lunga; 2: due; 3: due insieme, la seconda a -9 dB) e briciole che cadono (passa-basso 6 kHz, -14 dB). |
| `nuke_whistle1` (3,73 s) | `79671__joedeshon__slide-whistle-down-01.wav` (SLW), `sfx100v2_air_01.ogg` (RD2) | Solo il canale destro (il sinistro è saturato), allungato undici volte senza cambiare il tono e poi letto sulla curva di una bomba che cade (da 1450 a 620 Hz in 3 s), volume reso uniforme e poi in crescendo; sotto l'aria che sibila sempre più forte (primo secondo dello sfiato allungato, banda 400-3500 Hz, -13 dB). Si ferma di colpo a 3 s: l'impatto è `nuke_boom`. Riverbero 1,2 s. |
| `nuke_boom1` (7,31 s) | `NenadSimic - Muffled Distant Explosion.wav` (NEN), `cannon_02.ogg`, `bang_03.ogg` (RDB), `rain-thunder.ogg` (WUX) | NEN rallentato a 0,7, il cannone a 0,5 (-2 dB) e lo scoppio a 0,6 (-3 dB), lo schiocco del cannone attutito dalla distanza (banda 300-4000 Hz, -9 dB) e il rombo di un tuono lungo (21,25-28,6 s a 0,82, solo sotto 380 Hz, -3 dB); riverbero 2 s, +3 dB a 60 Hz, dissolvenza dagli ultimi 2,4 s. |
| `jetpack1` (giro, 2,86 s) | `sfx100v2_air_01.ogg`, `_02.ogg` (RD2), `enginehum3.ogg` (KRT) | Aria compressa vera rallentata a 0,55 (diventa un ruggito), letta avanti e poi all'indietro (così il livello resta costante senza tagli), un secondo sfiato a 0,62 (-4 dB) e i bassi di KRT (sotto 180 Hz, -4 dB); +4 dB a 180 Hz, saturazione leggera. |
| `crowd_cheer1` (4,30 s) | `03 - Strong cheering - I.mp3` (GQC), `Well Done CCBY3.flac` (WDN), `wolf-whistle.wav`, `attention-whistle.wav` (OM1) | Il tifo (9,0-13,2 s) con applausi (-2 dB), un fischio di approvazione (-4 dB) e un altro fischio (a 1,12, -10 dB); riverbero 1 s, picchi degli applausi smussati così il tifo viene avanti. |
| `bell1` (2,96 s) | `doorbell-old-tring.ogg` (DRB), un vecchio campanello elettrico | I primi 3 s, come la campanella di una mensa o di una scuola; passa-alto 200 Hz, riverbero 1,1 s. |
| `search1-2` (1,14 / 1,27 s) | `Cloth_02` ... `Cloth_07` (OM2), `keys_02.ogg` (RDW) | 1: quattro pacche sui vestiti sopra un fruscio (-9 dB). 2: si fruga nelle tasche: fruscio, un tintinnio di chiavi (-10 dB) e due pacche. |
| `typing1-2` (1,48 / 1,49 s) | `human_vel-004.wav`, `human_vel-007.wav` (KEY), battitura vera su una tastiera | 1,5 s dal primo tasto, passa-alto 150 Hz, picchi dei tasti più forti smussati. |
| `ui_error1` (0,50 s) | `buzzerr-01.flac` (MCB), un ronzatore vero | Rallentato a 0,82, due volte (0,16 e 0,27 s): "bzz-bzzz"; banda 150-7000 Hz. |
