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
