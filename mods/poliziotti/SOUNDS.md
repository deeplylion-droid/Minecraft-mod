# Suoni di Poliziotti

Tutti i file di `src/main/resources/assets/poliziotti/sounds/` partono da **registrazioni vere** prese da OpenGameArt, con licenza **CC0** o **CC-BY 3.0**. Sono stati tagliati, cambiati di tono, mescolati: nessun suono è sintetizzato. Sette eventi usano invece i **suoni di Minecraft** (in fondo).

Preparazione comune: mono, 44,1 kHz, OGG Vorbis q5. Ogni file ha un passa-alto a 45 Hz, che toglie il rombo sotto i 40 Hz; il taglio è più alto dove serve: 50 Hz per mazzate e manganello, 60 Hz per giornale e cartone strappato, 80 Hz per frugare, 100 Hz per `arrest_poor3`, 120 Hz per lo spago. Poi il silenzio è tolto all'inizio e alla fine, il picco è portato a -1 dB e le varianti più deboli di un evento sono state alzate con un limitatore, così le varianti hanno lo stesso volume. L'audio non è stato ascoltato (nel sandbox non si sente): è stato controllato con gli spettrogrammi e le misure di volume.

## Crediti obbligatori (CC-BY 3.0)

- **dklon**, "EM Fields Pack 1": https://opengameart.org/content/em-fields-pack-1. Usato per sirena, megafono, laser, scanner e flash.
- **digitl** (Erich Izdepski), "Electricity Sound Effects": https://opengameart.org/content/electricity-sound-effects. Usato per taser e ronzio del laser.
- **Yucchi** (YucchiNyan), "Yucchi's Assorted Sounds 1": https://opengameart.org/content/yucchis-assorted-sounds-1. Usato per pistola ad acqua vuota, cartone e bomboletta spray.
- **joedeshon**, "Slide whistle down": https://freesound.org/people/joedeshon/sounds/79671/. Pubblicato su OpenGameArt da diligentcircle: https://opengameart.org/content/slide-whistle-down. Usato per l'arresto da poveracci.

## Fonti

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| OM1 | Sound Effects Pack | OwlishMedia (su Freesound: owlstorm) | CC0 | https://opengameart.org/content/sound-effects-pack |
| OM2 | 202 More Sound Effects | OwlishMedia | CC0 | https://opengameart.org/content/202-more-sound-effects |
| BME | Electricity Sound Effects | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/electricity-sound-effects-0 |
| BMM | Mechanical Sounds | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/mechanical-sounds |
| DIG | Electricity Sound Effects | digitl (Erich Izdepski) | CC-BY 3.0 | https://opengameart.org/content/electricity-sound-effects |
| EMF | EM Fields Pack 1 | dklon | CC-BY 3.0 | https://opengameart.org/content/em-fields-pack-1 |
| RAD | Radio Noise 1 | Kresiek The Furry (XeonFolf) | CC0 | https://opengameart.org/content/radio-noise-1 |
| SLW | Slide whistle down | joedeshon (su OpenGameArt: diligentcircle) | CC-BY 3.0 | https://opengameart.org/content/slide-whistle-down |
| YUC | Yucchi's Assorted Sounds 1 | Yucchi (YucchiNyan) | CC-BY 3.0 | https://opengameart.org/content/yucchis-assorted-sounds-1 |
| SNJ | 10 Impact/Shield Blocks | StarNinjas | CC0 | https://opengameart.org/content/10-impactshield-blocks |
| LUC | Various Paper Sound Effects | Luckius | CC0 | https://opengameart.org/content/various-paper-sound-effects |
| THW | Thwack Sounds | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/thwack-sounds |
| BAL | Balloon Sounds | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/balloon-sounds |
| Q37 | 37 hits/punches | qubodup | CC0 | https://opengameart.org/content/37-hitspunches |
| Q35 | 35 wooden cracks/hits/destructions | qubodup | CC0 | https://opengameart.org/content/35-wooden-crackshitsdestructions |
| LAL | Various Sound Effects | laleksic | CC0 | https://opengameart.org/content/various-sound-effects |
| TST | Crunch sounds (burnt toast) | cogitollc | CC0 | https://opengameart.org/content/crunch-sounds-burnt-toast |
| CAM | Camera | themightyglider | CC0 | https://opengameart.org/content/camera |
| BRD | Ambient Bird Sounds | isaiah658 | CC0 | https://opengameart.org/content/ambient-bird-sounds |
| SQK | Squeak toy sounds | bart | CC0 | https://opengameart.org/content/squeak-toy-sounds |
| ACC | Accordion Sound | NicholasJudy567 | CC0 | https://opengameart.org/content/accordion-sound |

## File per file

| File | Da (file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `whistle1-3` | `attention-whistle.wav` (OM1), un fischio vero fatto con la bocca | Tono alzato di circa 1,5 volte (circa 2,8 kHz), trillo da fischietto (vibrato e tremolo a 26-34 Hz), passa-alto 900 Hz. 1: un fischio lungo. 2: due fischi corti. 3: il tono cala alla fine. |
| `megaphone1-3` | `EM Fields 07.WAV` (EMF), il sibilo vero di un campo elettromagnetico (1,6 kHz) | Tenute solo le righe del sibilo, letto a velocità variabile così che il tono faccia il "whoop" da megafono (400-1250 Hz); banda 500-3800 Hz, +6 dB a 1,8 kHz, saturazione, eco corta. 1: due whoop. 2: un whoop lungo che tremola. 3: tre colpi di tromba. |
| `siren1-3` | `EM Fields 07.WAV` (EMF) | Stesso sibilo, piegato sulle curve di una sirena: 1 sale e scende (620-1480 Hz), 2 yelp veloce, 3 bitonale 880/660 Hz. Banda 450-6500 Hz, saturazione, eco 90/170 ms. |
| `taser_fire1-3` | `balloon_pop.flac` (BAL), `spark.wav` e `continuousspark.wav` (BME), `electricFX.mp3` (DIG) | Scoppio di palloncino alzato di 1,6-2,1 volte (primi 0,1 s), scintilla, crepitio ripetuto con piccole variazioni di velocità, scarica elettrica sotto (passa-alto 1500 Hz, -12 dB). |
| `taser_buzz1-3` | `continuousspark.wav` e `spark.wav` (BME), `electricFX.mp3` (DIG) | Crepitio di 1,8-2,3 s, scarica elettrica sotto (-9 dB), cinque scintille a caso sopra. |
| `baton_zap1-3` | `spark.wav` e `continuousspark.wav` (BME), `hit05`, `hit11`, `hit17` (Q37) | Scintilla e crepitio, poi il colpo (passa-basso 3,5 kHz) 25 ms dopo. |
| `newspaper_hit1-3` | `thwack-03`, `-06`, `-07` (THW), `Paper Crushed - 2.wav` (LUC), `crumples2.wav` (OM1) | Colpo secco più il fruscio della carta (primi 0,22 s, passa-alto 1200 Hz, -5 dB). |
| `water_squirt1-4` | `spray-bottle.wav` (OM1) | Quattro spruzzi dal file, rallentati a 0,78-0,85, passa-basso 9 kHz. |
| `water_empty1-3` | `GCTriggerOn`, `GCTriggerTwice`, `GCTriggerOff` (YUC), `spray-bottle.wav` (OM1) | Scatti del grilletto di plastica; in 1 e 2 un ultimo spruzzo debolissimo. |
| `cuff_click1-3` | `squeakyclick1.wav`, `mechanical1.wav` (BMM), `lock.wav`, `lock_pick.wav` (LAL) | 1: cricchetto alzato di 1,25 volte più lo scatto della serratura. 2: meccanismo alzato di 1,15 volte. 3: grimaldello (1,28-1,64 s) alzato di 1,35 volte più lo scatto. |
| `string_tie1-3` | `Cloth_03`, `Cloth_04`, `Cloth_05`, `Cloth_07` (OM2), `blanket-movement-6`, `blanket-movement-4` (OM1) | Fruscio di stoffa accelerato di 1,3-1,45 volte più uno strattone finale. |
| `cardboard1-4` | `impact.10`, `.8`, `.6`, `.4` (SNJ), `CardboardCrackle1`, `CardboardCrackle3` (YUC) | Colpi su un cartone (primi 0,5 s); in 2 e 4 uno scricchiolio di cartone sotto. |
| `cardboard_rip1-3` | `Paper Ripped - 1.wav` (LUC), `CardboardCrackle1`, `CardboardCrackleMany` (YUC) | Strappo rallentato a 0,65-0,9 (in 2 in due tempi), con lo scricchiolio del cartone. |
| `camera_flash1-3` | `Camera_01`, `Camera_02` (OM2), `photo.ogg` (CAM), `EM Fields 07.WAV` (EMF) | 1 e 3: lo scatto com'è. 2: scatto più il fischio di ricarica del flash (sibilo alzato di 1,6-3,5 volte, -15 dB). |
| `spray1-3` | `Spray.ogg` (YUC), `pill-bottle.wav` (OM1) | Bomboletta allungata a 1,6-1,9 s (pezzi della parte costante uniti in dissolvenza); in 1 e 3 prima la si scuote (-6 dB), in 3 il dito scivola via un attimo. |
| `smoke_bomb1-3` | `balloon_pop.flac` (BAL), `Nasal_Spray.wav` (OM2), `kettle-boil.wav` (OM1) | Scoppio, sbuffo rallentato a 0,6-0,8, poi il vapore del bollitore (40-46 s, passa-alto 700-900 Hz) che si spegne. |
| `punch1-4` | `hit09`, `hit12`, `hit32`, `hit26` (Q37) | Primi 0,6 s. I file 19-37 del pacchetto sono saturati: usati solo quelli puliti. |
| `bat_hit1-3` | `thwack-02`, `-05`, `-06` (THW), `hit.wav` (OM1), `crack07`, `crack08`, `impactwood23` (Q35) | Colpo sordo più un "toc" di legno cortissimo (20-25 ms). |
| `dizzy1-2` | `birds-isaiah658_0.ogg` (BRD), `bell.wav` (LAL) | Cinguettii (0,35-1,40 s e 9,85-11,05 s, banda 1,8-9 kHz) alzati di 1,2 volte, con due tintinnii di campanello alzati di 1,6-2 volte. |
| `donut_crunch1-4` | `crunch_7` ... `crunch_10` (TST), `crack08` (Q35) | Morsi di pane tostato rallentati a 0,92; in 1 e 3 un piccolo crack sopra (-9 dB). |
| `rummage1-3` | `computer-pack-away.wav` (OM1), `drawer_open.wav`, `pickup_keys.wav` (LAL), `Plastic_06.wav` (OM2) | Tre pezzi di "mettere via le cose" (1,4-2,6 / 2,8-4,1 / 4,2-5,5 s) con un cassetto, delle chiavi o della plastica. |
| `alarm1-3` | `Phone2.wav`, `Kitchen_10.wav` (OM2) | Tenuto solo il tono del bip (1977 Hz e 1517 Hz), ripetuto a ritmo d'allarme con toni alzati (1,26 / 1,5 / 1,6 volte), saturazione. |
| `radio_static1-3` | `radio_noise_loop.wav` (RAD), rumore vero di una radio scanner | Tre pezzi (3,0 / 17,5 / 31,0 s), passa-alto 250 Hz, picchi dei click smussati, cali della portante e scrocchi di squelch all'inizio e alla fine. |
| `radio_beep1-3` | `Phone2.wav`, `Phone1.wav`, `Kitchen_10.wav` (OM2), `radio_noise_loop.wav` (RAD) | Bip (solo il tono) seguito o circondato dallo squelch della radio. 1: due bip. 2: i toni che salgono del telefono, accelerati di 1,12 volte. 3: un bip di fine messaggio. |
| `badge_shine1-2` | `bell.wav` (LAL) | Tenute solo le due parziali che suonano (3,26 e 7,96 kHz). 1: alzato di 1,25 volte, con il suono al contrario come "swish" prima. 2: tre "ding" sovrapposti (1,5 / 2,0 / 1,78 volte). |
| `laser_on1-2` | `switch_on.wav` (LAL), `spark.wav`, `continuousspark.wav` (BME), `EM Fields 04.WAV` e `07.WAV` (EMF) | Interruttore, scintilla, ronzio che prende velocità (da 0,18 a 1 volta) e sibilo che sale. |
| `laser_hum` | `electricFX.mp3` (DIG), `EM Fields 04.WAV` e `07.WAV` (EMF) | Ronzio di rete a 120 Hz (13,2-17,0 s, passa-basso 3 kHz) con il ronzio a 124 Hz (-7 dB) e un filo di sibilo (-24 dB); fine e inizio uniti in dissolvenza (0,3 s), 3,3 s. |
| `scanner_pulse1-2` | `EM Fields 07.WAV` (EMF), `bell.wav` (LAL) | Sibilo che sale, poi un "ping" del campanello (solo le parziali, abbassato a 0,62/0,55, corto) con eco a 230/460/690 ms. |
| `arrest_poor1` | `79671__joedeshon__slide-whistle-down-01.wav` (SLW) | Solo il canale destro (il sinistro è saturato). |
| `arrest_poor2` | `accordion_squeeze.mp3` (ACC) | Quattro spremute di fisarmonica, ognuna un semitono più bassa ("wah wah wah waaah"); l'ultima allungata di 1,4 volte con vibrato; passa-basso 6 kHz. |
| `arrest_poor3` | `squeak toy - squeak3.wav` (SQK) | Quattro squittii di un giocattolo di gomma, sempre più lenti (1 / 0,9 / 0,78 / 0,6), come se perdesse l'aria. |

## Eventi con suoni di Minecraft

Questi eventi non hanno file nella mod: il `sounds.json` richiama i file di Minecraft stesso con un'intonazione diversa. Non servono crediti.

| Evento | File di Minecraft (intonazione) |
|---|---|
| `poliziotti:string_snap` | `entity/leashknot/break` (1,25 / 1,5 / 1,7) |
| `poliziotti:glass_smash` | `random/glass1` (0,95), `random/glass2` (1,0), `random/glass3` (0,9) |
| `poliziotti:laugh` | `entity/witch/ambient1` (0,95), `entity/witch/ambient4` (0,9), `entity/witch/celebrate` (1,0), `mob/villager/yes2` (1,2) |
| `poliziotti:villager_scared` | `mob/villager/hit1` (1,4), `mob/villager/hit2` (1,5), `mob/villager/no1` (1,45), `mob/villager/no3` (1,35) |
| `poliziotti:chicken_attack` | `mob/chicken/hurt1` (1,25), `mob/chicken/hurt2` (1,35), `mob/chicken/say2` (1,5), `mob/chicken/say3` (1,45) |
| `poliziotti:dog_bark` | `mob/wolf/big/bark1` (1,0), `mob/wolf/big/bark2` (0,95), `mob/wolf/big/bark3` (1,0), `mob/wolf/angry/growl1` (0,9) |
| `poliziotti:arrest_rich` | `ui/toast/challenge_complete` (1,0 e 1,06, volume 0,9): è stereo, quindi si sente uguale entro 16 blocchi, senza attenuazione |
