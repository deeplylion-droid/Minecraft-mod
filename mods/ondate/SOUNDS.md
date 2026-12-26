# Suoni di Ondate

Tutti i file di `src/main/resources/assets/ondate/sounds/` partono da **registrazioni vere** prese da OpenGameArt, con licenza **CC0** o **CC-BY 4.0**. Sono stati tagliati, cambiati di tono, rallentati o accelerati (come un nastro letto più piano o più veloce) e mescolati: nessun suono è sintetizzato. Le note delle piccole melodie sono le note vere di una kalimba suonate a velocità diverse.

Preparazione comune: mono, 44,1 kHz, OGG Vorbis q5. Ogni file ha un passa-alto (35 Hz per i segnali, 28 Hz per i suoni dei giganti), il silenzio è tolto all'inizio e alla fine e il picco è a -1 dB; i tre passi hanno lo stesso volume (il più debole alzato con un limitatore). `sirena` e `allerta_massima` sono **loop senza salti**: la fine si unisce all'inizio in dissolvenza e i filtri e le eco girano in tondo, quindi non hanno silenzio né dissolvenze ai bordi. L'audio non è stato ascoltato (nel sandbox non si sente): è stato controllato con gli spettrogrammi e le misure di volume.

## Crediti obbligatori (CC-BY 4.0)

- **Tera Mangala** (Didier Poglio), "10 Shamanic & Tribal Ritual Drum Hits (100% Acoustic One-Shots WAV)": https://opengameart.org/content/10-shamanic-tribal-ritual-drum-hits-100-acoustic-one-shots-wav. Credito richiesto dall'autore: "Audio by Tera Mangala (Didier Poglio) — https://store.teramangala.com". Usato per i colpi di tamburo di `ondata_inizio`, `conto_fine`, `vittoria`, `sconfitta` e dei passi giganti.
- **Tera Mangala** (Didier Poglio), "8 Sacred Tibetan Singing Bowl Chimes & Alerts (100% Acoustic WAV)": https://opengameart.org/content/8-sacred-tibetan-singing-bowl-chimes-alerts-100-acoustic-wav. Usato per la campana di `sconfitta`.
- **Kat**, "Scary Echoey Horn Esque Sound" (un didgeridoo vero con riverbero): https://opengameart.org/content/scary-echoey-horn-esque-sound. Usato per i corni di `ondata_inizio`, `vittoria` e `sconfitta`.

## Fonti

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| AQN | Sirens and Alarm Noise | aquinn | CC0 | https://opengameart.org/content/sirens-and-alarm-noise |
| TMD | 10 Shamanic & Tribal Ritual Drum Hits (100% Acoustic One-Shots WAV) | Tera Mangala (Didier Poglio) | CC-BY 4.0 | https://opengameart.org/content/10-shamanic-tribal-ritual-drum-hits-100-acoustic-one-shots-wav |
| TMB | 8 Sacred Tibetan Singing Bowl Chimes & Alerts (100% Acoustic WAV) | Tera Mangala (Didier Poglio) | CC-BY 4.0 | https://opengameart.org/content/8-sacred-tibetan-singing-bowl-chimes-alerts-100-acoustic-wav |
| KAT | Scary Echoey Horn Esque Sound | Kat | CC-BY 4.0 | https://opengameart.org/content/scary-echoey-horn-esque-sound |
| NEN | Muffled Distant Explosion | NenadSimic | CC0 | https://opengameart.org/content/muffled-distant-explosion |
| OM2 | 202 More Sound Effects | OwlishMedia | CC0 | https://opengameart.org/content/202-more-sound-effects |
| CEM | Tick and Tock | cemkalyoncu | CC0 | https://opengameart.org/content/tick-and-tock |
| BMM | Metal Impact Sounds | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/metal-impact-sounds |
| KAL | Kalimba Two-Notes | railkill | CC0 | https://opengameart.org/content/kalimba-two-notes |
| RD1 | 100 CC0 SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-sfx |
| RD2 | 100 CC0 SFX #2 | rubberduck | CC0 | https://opengameart.org/content/100-cc0-sfx-2 |
| RC2 | 80 CC0 creture SFX #2 | rubberduck | CC0 | https://opengameart.org/content/80-cc0-creture-sfx-2 |
| RBF | 75 CC0 breaking / falling / hit sfx | rubberduck | CC0 | https://opengameart.org/content/75-cc0-breaking-falling-hit-sfx |
| QWD | Well Done | qubodup | CC0 (il nome del file dice "CCBY3", la pagina dice CC0) | https://opengameart.org/content/well-done |
| MIE | Earthquake and Open sesame | mieki256 | CC0 | https://opengameart.org/content/earthquake-and-open-sesame |
| WUX | Rain + Long Thunder | WuxiaScrub | CC0 | https://opengameart.org/content/rain-long-thunder |
| GOR | Gorilla Sounds | AntumDeluge (Jordan Irwin); il ruggito è di J0ck0 (https://freesound.org/s/397054/) | CC0 | https://opengameart.org/content/gorilla-sounds |
| TRE | tree chop fall thud | kheetor | CC0 | https://opengameart.org/content/tree-chop-fall-thud |

## File per file

| File | Da (file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `sirena` (loop, 6,00 s) | `siren_0.mp3` (AQN), il tono che sale lentamente (26,28-30,26 s) | Letto a velocità variabile così che il tono faccia l'ululato di una sirena antiaerea: sale in 2 s da 256 a 610 Hz, resta 1,15 s, poi scende; sopra lo stesso tono una quinta più in alto (-9 dB). Saturazione, banda 130-5200 Hz, eco corta (37-173 ms) come in un cortile di cemento. |
| `allerta_massima` (loop, 5,58 s) | `siren_0.mp3` (AQN), il tono (26,28-30,26 s) e il ronzio "phaser" (16,30-17,75 s) | Nove "whoop" che salgono di un'ottava (230-460 Hz, più lo stesso un'ottava sopra a -4 dB), uno ogni 0,62 s, con il ronzio sopra (-9 dB); sotto, un ululato lento un'ottava più basso della `sirena` (-7 dB). Saturazione forte, banda 90-4800 Hz, eco 41-131 ms. |
| `ondata_inizio` (3,30 s) | `03_Shaman_Kettle_Drum.wav` e `04_Shaman_Deep_Bass_Drum.wav` (TMD), `NenadSimic - Muffled Distant Explosion.wav` (NEN), `Massive Horn.wav` (KAT) | Colpo dei due tamburi (il secondo rallentato a 0,85) con la parte bassa dell'esplosione lontana (sotto 260 Hz); 0,38 s dopo il corno: il didgeridoo (2,0-4,7 s) letto a 1,3 volte (95 Hz) con una piccola salita di tono all'inizio, più un secondo corno una quinta sopra (-13 dB). Eco 73-240 ms, limitatore +2 dB. |
| `conto` (0,23 s) | `Phone2.wav` (OM2), il bip vero di una tastiera di telefono (1976 Hz), `tick2.wav` (CEM) | Bip rallentato a 0,6 (1186 Hz), primi 0,17 s; un tic di orologio sotto (passa-alto 600 Hz, -12 dB); eco cortissima. |
| `conto_fine` (1,56 s) | `Phone2.wav` (OM2), `bing1.wav` (BMM), `03_Shaman_Kettle_Drum.wav` (TMD) | Lo stesso bip allungato a 0,75 s senza cambiare il tono (1976 Hz), più alto di quelli del conto; lo stesso un'ottava sotto (-10 dB), un colpo di metallo (-9 dB) e il tamburo (passa-basso 3 kHz, -4 dB). Sfuma da 0,8 a 1,6 s. |
| `ondata_finita` (1,21 s) | `kalimba.wav` (KAL), `bell_01.ogg` (RD1) | Le due note vere (Do4, Sol4) più la nota Sol4 suonata 1,32 volte più veloce (Do5) 0,26 s dopo: Do-Sol-Do. Un campanello sopra (passa-alto 900 Hz, -16 dB), eco corta, limitatore +4 dB. |
| `vittoria` (4,35 s) | `07_Shaman_Triple_Accent.wav` e `03_Shaman_Kettle_Drum.wav` (TMD), `kalimba.wav` (KAL), `Massive Horn.wav` (KAT), `bell_03.ogg` (RD1), `Well Done CCBY3.flac` (QWD) | Rullata, poi l'arpeggio Do-Mi-Sol-Do-Mi fatto con la nota Sol4 della kalimba a velocità diverse; colpo di tamburo e due corni (Do3 e Sol2: il didgeridoo letto a 1,79 e 1,34 volte); campana (-14 dB) e applausi veri da 0,85 s (-7 dB) con un Sol5 della kalimba sopra. Eco, limitatore +3 dB. |
| `sconfitta` (4,54 s) | `kalimba.wav` (KAL), `04_252Hz_Mani_Bowl_Hit.wav` (TMB), `01_Shaman_Low_Drum_Hit.wav` (TMD), `Massive Horn.wav` (KAT) | Tre note che scendono, Sol4-Mi♭4-Do4 (la nota Sol4 a velocità 1 / 0,79 / 0,66); a 1,15 s la campana tibetana a metà velocità (126 Hz), il tamburo basso (passa-basso 1,5 kHz) e un Do2 del corno (letto a 0,9 volte) che sale piano e sfuma. Eco, limitatore +2,5 dB. |
| `boss_arriva` (7,19 s) | `shake.flac` (MIE), `sfx100v2_thunder_01.ogg` (RD2), `rain-thunder.ogg` (WUX), `gorilla_roar.flac` (GOR), `roar_04.ogg` e `roar_05.ogg` (RC2) | Il terremoto (solo sotto 170 Hz) che cresce in 2 s; un tuono rallentato a 0,72 (passa-basso 900 Hz, -6 dB) e il tuono lungo (19,2-25,2 s, passa-basso 500 Hz, -9 dB); a 1,55 s il ruggito: i tre ruggiti rallentati a 0,58 / 0,5 / 0,55 e messi uno sull'altro, passa-basso 1,7 kHz, +5 dB a 220 Hz, eco lunga (230/510/860 ms) come se fosse lontano. Nessun verso di un film o di un altro gioco. |
| `passo_gigante1-3` (1,37-1,44 s) | `stomp_01.ogg` (RC2), `04_Shaman_Deep_Bass_Drum`, `01_Shaman_Low_Drum_Hit`, `09_Shaman_Resonant_Echo_Hit` (TMD), `chop-tree-fall.ogg` (TRE), `bfh1_hit_02`, `bfh1_hit_07`, `bfh1_rock_falling_01/03/09` (RBF), `shake.flac` (MIE) | Il tonfo: il pestone rallentato (0,62 / 0,55 / 0,68) con un tamburo rallentato (0,7 / 0,62 / 0,66), passa-basso 900 Hz, con una coda più corta. Lo schianto sul terreno: 1) l'albero che tocca terra (1,62-2,25 s, passa-basso 2,4 kHz), 2) e 3) due colpi pesanti rallentati a 0,8 e 0,7 (-8 dB). Sassi che cadono 0,09 s dopo (-19 dB), una coda di terremoto (solo sotto 140 Hz, -9 dB), eco 67/139 ms. `passo_gigante2` alzato di 0,6 dB con un limitatore. |

## Suoni di Minecraft che vanno bene al posto di qualcuno di questi

Se si preferisce un suono di Minecraft stesso (nessun file, nessun credito): `minecraft:event.raid.horn` (il corno dei raid) al posto di `ondata_inizio`, `minecraft:ui.toast.challenge_complete` al posto di `vittoria`, `minecraft:entity.player.levelup` al posto di `ondata_finita`, `minecraft:block.note_block.hat` / `minecraft:block.note_block.pling` al posto di `conto` / `conto_fine`, `minecraft:entity.ravager.step` o `minecraft:entity.warden.step` (con un tono basso) al posto dei passi.

# La casa di vetro negli abissi (1.1.0)

I suoni nuovi della **1.1.0** (la casa di vetro che scende nella fossa) sono fatti solo di **registrazioni vere**: un paranco a catena, ferro e ghisa colpiti, l'oceano, cascate e rubinetti, ghiaccio e vetro che si rompono, cardini e legno che cigolano, animali, il respiro di una persona, strumenti veri; nessuno è sintetizzato. Per gli strumenti dell'orchestra ci sono i campioni gratuiti di Versilian Studios (CC0). Stessa preparazione degli altri. I **giri** (`abisso_discesa`, `abisso_ambiente`, `falla`, `allarme_abisso`) hanno la fine sciolta dentro l'inizio, riverbero e filtri che girano in tondo e l'inizio messo nel punto più pulito del cerchio: ripartono senza salti (picco a -2 dB). Anche questi non sono stati ascoltati: spettrogrammi e misure.

`sigillante` e `colpo_sonar` sono suoni di Minecraft (il blocco di miele che si rompe e l'urlo sonico del Warden) con un'altra intonazione.

## Crediti obbligatori (CC-BY) dei suoni della 1.1.0

- **Tera Mangala** (Didier Poglio), i tamburi e le campane tibetane già citati sopra: usati anche per i colpi gravi di `abisso_fermo`, `abisso_fondo`, `vetro_cede`, `colpo_vetro`, `sonar` e per il suono che sprofonda di `luce_spegne` (`01_240Hz_Manipuri_Bowl_Hit`).
- **Kat**, il didgeridoo già citato sopra: usato anche in `mostro_lontano2`.
- **kurt**, "Stream Sounds" (CC-BY 3.0): https://opengameart.org/content/stream-sounds. L'acqua di `abisso_discesa`, `abisso_ambiente`, `abisso_fondo`, `falla`, `vetro_cede`.
- **Alba MacKenna** (Alba_Mac), "Voice Pack│Universal Spurts" (CC-BY 4.0): https://opengameart.org/content/voice-pack%E2%94%82universal-spurts. Il respiro di `affanno1-2`.

## Fonti dei suoni della 1.1.0

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| WIN | Chain winch sounds | bart | CC0 | https://opengameart.org/content/chain-winch-sounds |
| IRN | 33 metal clang sounds from cast iron pans | bart | CC0 | https://opengameart.org/content/33-metal-clang-sounds-cast-iron-pans |
| WRK | 68 Workshop Sounds | bart | CC0 | https://opengameart.org/content/68-workshop-sounds |
| GMR | underwater or space engine rumble (l'oceano in un giorno di vento, solo la parte bassa) | gmason | CC0 | https://opengameart.org/content/underwater-or-space-engine-rumble |
| BUB | Bubble Sound Effects | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/bubble-sound-effects |
| RWS | 40 CC0 water / splash / slime SFX | rubberduck | CC0 | https://opengameart.org/content/40-cc0-water-splash-slime-sfx |
| RDW | 100 CC0 metal and wood SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-metal-and-wood-sfx |
| RDB | 25 CC0 bang / firework SFX | rubberduck | CC0 | https://opengameart.org/content/25-cc0-bang-firework-sfx |
| OM1 | Sound Effects Pack | OwlishMedia (su Freesound: owlstorm) | CC0 | https://opengameart.org/content/sound-effects-pack |
| LAL | Various Sound Effects | laleksic | CC0 | https://opengameart.org/content/various-sound-effects |
| HIN | Creaky Door Hinge Spooky | w.forster.1 | CC0 | https://opengameart.org/content/creaky-door-hinge-spooky |
| TRC | Tree Creaking | AntumDeluge (registrazione di Department64) | CC0 | https://opengameart.org/content/tree-creaking |
| ICE | Ice breaking/shattering | IgnasD | CC0 | https://opengameart.org/content/ice-breakingshattering |
| TWG | Glass Break | Till Behrend, caricato da TinyWorlds | CC0 | https://opengameart.org/content/glass-break |
| SPL | Ocean splash | Thimras | CC0 | https://opengameart.org/content/ocean-splash |
| CAM | Camel Groan | AntumDeluge (registrazione di craigsmith) | CC0 | https://opengameart.org/content/camel-groan |
| BEA | Bear Growls | AntumDeluge | CC0 | https://opengameart.org/content/bear-growls |
| REX | T-rex Calls (alligatore, leone e alce) | CaveboyTup | CC0 | https://opengameart.org/content/t-rex-calls |
| VS2 | 256-Sample Pack of Orchestral Sounds (dalla VSCO 2 Community Edition) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://versilian-studios.com/vsco-community/ |
| KUR | Stream Sounds | kurt | CC-BY 3.0 | https://opengameart.org/content/stream-sounds |
| ALB | Voice Pack│Universal Spurts | Alba MacKenna (Alba_Mac) | CC-BY 4.0 | https://opengameart.org/content/voice-pack%E2%94%82universal-spurts |

(`TMD`, `TMB`, `KAT`, `NEN`, `OM2`, `RD2` e `RBF`, usati anche qui, sono già nella tabella.)

## File per file (1.1.0)

"A 0,46" vuol dire letto a 0,46 volte la velocità: più lento e più grave.

| File | Da (file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `abisso_discesa` (giro, 6,00 s) | `winch - Marker #8` (WIN), `cast iron clangs - Marker #9`, `#12`, `#18`, `#25` (IRN), `workshop - machine`, `dragging metal` (WRK), `loudstream`, `waterfall3` (KUR), `deep_rumble` (GMR), `bubbles-loop2-amp` (BUB) | Quattordici denti dell'argano (gli scatti veri di un paranco, a 0,46-0,50) uno ogni 0,43 s circa, mai alla stessa distanza; ogni due risponde la ruota (ghisa a 0,42, passa-basso 1,3 kHz). Sotto il motore (una macchina vera a metà velocità), le catene che strisciano, l'acqua che scorre dietro il vetro (passa-basso 0,7-1,5 kHz) e l'oceano; riverbero 1,6 s. |
| `abisso_fermo` (3,36 s) | `metal_slam_01`, `metal_close_01` (RDW), `04_Shaman_Deep_Bass_Drum` (TMD), `manhole_open` (LAL), `cast iron clangs - Marker #33`, `#32`, `#18` (IRN), `gong_f` (VS2), `winch - Marker #7`, `#5` (WIN) | Il freno: cancello, lastra e tamburo (a 0,46-0,62); lo scafo che suona (ghisa a 0,30-0,34: note da 120 a 700 Hz) con un gong sotto; le ultime maglie della catena a 0,36, 0,66 e 0,92 s; la fossa che risponde a 0,70, 1,40 e 2,10 s, sempre più scura. |
| `abisso_fondo` (3,74 s) | `Muffled Distant Explosion` (NEN), `bang_03` (RDB), `04_Shaman_Deep_Bass_Drum`, `01_Shaman_Low_Drum_Hit` (TMD), `metal_slam_01` (RDW), `bfh1_falling_02`, `_04`, `_06`, `bfh1_rock_falling_09`, `_03`, `bfh1_glass_hit_01`, `_02` (RBF), `waterfall3` (KUR), `bubbles-loop1-amp` (BUB) | Il tonfo (tutto sotto 520 Hz, a 0,45-0,80), l'altro lato della casa che si posa a 0,36 s, la sabbia che si alza e ricade (terra e sassi a 0,40-0,50, 260-2200 Hz) fino a 2 s, i vetri che tremano appena, le bolle; echi a 0,95 e 1,80 s. |
| `abisso_ambiente` (giro, 8,00 s) | `deep_rumble`, `underwater_or_space_engine` (GMR), `stream4` (KUR), `bubbles-loop1-amp`, `loop2-amp`, `single3` (BUB) | L'oceano vero sotto 200 Hz e un torrente tra 110 e 800 Hz che vanno e vengono piano, bolle lontane (a 0,38-0,50, passa-basso 0,7-0,9 kHz) in uno spazio enorme (riverbero 2,8 s). |
| `scricchiolio1-4` (1,98 / 1,89 / 2,03 / 1,69 s) | `creaky_door_hinge` (HIN), `door_creak_close`, `grind_metal` (LAL), `tree_creak` (TRC), `susCymb1_bow_16`, `susCymb1_bow_5`, `susCymb2_bowed_5` (VS2), `cast iron clangs - Marker #18`, `#12`, `#25`, `#9` (IRN), `bfh1_wood_hit_02`, `bfh1_wood_breaking_03` (RBF) | Letti a velocità variabile, così il tono scivola come il metallo sotto carico. 1: un cardine (0,66 → 0,52) che va a scatti sempre più lenti, un lamento (piatto suonato con l'archetto, a 0,27-0,40) e un colpo a 1,45 s. 2: il cigolio di una porta portato alla voce di uno scafo (0,26 → 0,37 → 0,20). 3: legno che cede a colpetti sempre più fitti (0,62 → 1,45) e il colpo grosso a 1,43 s. 4: il cardine al contrario, uno strappo a 0,54 s e il lamento che risponde. Riverbero 1,3 s. |
| `vetro_crepa1-4` (1,11 / 1,20 / 0,85 / 1,83 s) | `LedasLuzta`, `2`, `33`, `4`, `5` (ICE), `bfh1_glass_breaking_01`, `_04`, `bfh1_glass_hit_01`, `_02` (RBF), `clang_glass` (LAL) | I singoli scricchiolii del ghiaccio e del vetro, ritagliati e rimessi in fila (a 0,7-1,2). 1: tic, tic tic, crac (0,47 s). 2: una crepa che corre piano sul vetro e si ferma a 0,90 s. 3: due secchi (0 e 0,36 s). 4: sedici piccole crepe sempre più fitte, come una ragnatela, e l'ultima. |
| `vetro_cede1-3` (2,28 / 2,31 / 2,24 s) | `glass_breaking` (TWG), `bfh1_glass_breaking_01`, `_06`, `_04`, `bfh1_glass_hit_02`, `bfh1_glass_falling_01-04`, `bfh1_hit_02` (RBF), `LedasLuzta33` (ICE), `cannon_miss_0` (SPL), `waterfall3`, `loudstream` (KUR), `04_Shaman_Deep_Bass_Drum`, `03_Shaman_Kettle_Drum` (TMD) | La lastra che esplode (a 0,66-0,93) con un tamburo sotto, 0,1 s dopo il mare che entra (un grande spruzzo a 0,60-0,72 e una cascata), gli ultimi pezzi che cadono a 0,6 e 1,0 s; riverbero 0,8 s. |
| `falla` (giro, 5,00 s) | `tap-water-1`, `tap-water-2` (OM1), `sfx100v2_loop_water_02` (RD2), `waterfall3` (KUR), `splash_09`, `_10` (RWS) | Un getto a pressione (due rubinetti veri, uno a 0,72) che spinge in modo irregolare, le gocce che piovono sul pavimento, un po' di cascata sotto i 900 Hz. |
| `sonar` (3,61 s) | `Vibes_soft_C5` (VS2), `02_Shaman_Soft_Strike` (TMD) | La barra di un vibrafono vero, che è un tono quasi puro, a 1,12 (1170 Hz), con una copia appena scordata che la fa tremolare; il fondo che risponde a 1,25 e 2,35 s; riverbero 3,6 s. |
| `allarme_abisso` (giro, 3,80 s) | `Sum_SHTrumpet_sus_A#3`, `_D4` (VS2), `workshop - drill long` (WRK) | Il clacson di immersione, "a-OO-ga" due volte e una pausa: due trombe vere lette a velocità variabile (165 → 418 → 190 Hz), saturate e strette in una tromba di metallo (190-5200 Hz, risonanze a 1,15 e 2,6 kHz), con il motore di un trapano vero che fa vibrare il volume; stanza di 0,9 s. |
| `aria_poca` (0,45 s) | `Phone2` (OM2) | Il bip vero di un tasto di telefono, due volte: a 0,80 (1580 Hz) e a 0,60 (1185 Hz, dopo 0,165 s). |
| `affanno1-2` (1,96 / 2,13 s) | `(gasp)_02`, `(breathing)_panicked`, `(breathing)_injured`, `(gasp)_05` (ALB), `bubbles-loop2-amp` (BUB) | Un respiro vero sentito da dentro la maschera (170-2700 Hz, risonanze a 430 e 1150 Hz, eco cortissima) con qualche bolla. 1: un sussulto e poi respiri troppo veloci. 2: due respiri lunghi e rotti e un ultimo sussulto. |
| `mostro_lontano1-3` (4,63 / 4,57 / 4,82 s) | `t-rex_calls` 4,6-7,6 e 15,6-18,5 s (REX), `camel_01` 2,94-3,25 s (CAM), `CelloEns_susvib_F2`, `Tuba3_sfz_A#1` (VS2), `bear_01`, `bear_02` (BEA), `Massive Horn` 6-12 s (KAT) | 1: una gola che batte sempre più lenta (alligatore, 0,75 → 0,36) e un lamento che sale e scende: il grido in fondo al lamento di un cammello, allungato 7 volte, a 0,34 → 0,50 → 0,24, con i violoncelli sotto. 2: due soffi enormi, il secondo più lungo (due orsi a 0,22-0,44, didgeridoo e tuba che scivolano giù). 3: lo stesso grido più acuto (0,62 → 0,95 → 0,30) che scende piano, e qualcosa di grave che risponde. Tutto passa-basso (1,1-1,9 kHz), con le pareti della fossa che rispondono a 1,2 e 2,3 s. |
| `colpo_vetro1-3` (0,98 / 1,07 / 1,07 s) | `04_Shaman_Deep_Bass_Drum`, `01_Shaman_Low_Drum_Hit`, `09_Shaman_Resonant_Echo_Hit` (TMD), `bfh1_hit_02`, `_07`, `bfh1_glass_breaking_01`, `_06`, `bfh1_glass_falling_03`, `_01`, `_04` (RBF), `metal_slam_01` (RDW), `cast iron clangs - Marker #14`, `#16`, `#13` (IRN) | Un colpo pesante nell'acqua (tamburi e impatti a 0,38-0,86, sotto 560 Hz), la lastra che rimbomba (vetro a 0,34-0,40, sotto 2,2 kHz) e i vetri che vibrano nella cornice; nel 2 un secondo tocco a 0,19 s. |
| `luce_spegne` (3,99 s) | `01_240Hz_Manipuri_Bowl_Hit` (TMB), `CelloEns_susvib_E1`, `_B1` (VS2), `underwater_or_space_engine` (GMR) | Una grande campana tibetana senza il colpo, che cresce fino a 0,85 s e poi sprofonda di più di un'ottava (1,0 → 0,42) con i violoncelli; si scurisce più in fretta di quanto cali (700 poi 240 Hz) e alla fine resta solo il rombo del fondo. |
