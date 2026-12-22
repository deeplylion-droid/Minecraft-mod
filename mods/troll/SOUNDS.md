# Suoni di Troll

Tutti i file di `src/main/resources/assets/troll/sounds/` partono da **effetti sonori di librerie gratuite** prese da OpenGameArt, con licenza **CC0** o **CC-BY 4.0**. Sono stati tagliati, girati al contrario, cambiati di tono, ripetuti a scatti (stutter), "rovinati" in digitale (riduzione di bit e di campioni con `acrusher` di ffmpeg) e mescolati: nessun suono è stato generato da zero per questa mod.

Attenzione: i suoni "glitch" e da computer sono elettronici già alla fonte. Il rumore del vecchio computer (`RCN`), i fruscii (`QTM`, `ASW`), la risata (`ECL`) e lo spegnimento della macchina (`MPO`) sono registrazioni; gli effetti di Kenney (`KDS`) sono stati suonati dall'autore su un sintetizzatore (KORG microKORG) e registrati; quelli di Packsmithy (`PKS`) sono stati sintetizzati al computer **dall'autore della libreria** (lo dice il suo README). Se si vogliono solo registrazioni acustiche, quelli da cambiare sono i file con `PKS`.

Preparazione comune: mono, 44,1 kHz, OGG Vorbis q5. Ogni file ha un passa-alto a 45 Hz, poi il silenzio è tolto all'inizio e alla fine, il picco è portato a -1 dB; le varianti più deboli di `glitch` sono state alzate con un limitatore, così le tre varianti hanno lo stesso volume. L'audio non è stato ascoltato (nel sandbox non si sente): è stato controllato con gli spettrogrammi e le misure di volume.

## Crediti obbligatori (CC-BY 4.0)

- **Packsmithy (packsmithy.com)**, "Packsmithy SFX Sampler: 30 synthesised sound effects (UI, retro, horror, sci-fi, glitch)": https://opengameart.org/content/packsmithy-sfx-sampler-30-synthesised-sound-effects-ui-retro-horror-sci-fi-glitch. Licenza CC-BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Usato per `glitch1-3`, `scambio`, `rimescola`, `copia_sparisce`, `antivirus_installa`, `antivirus_blocca`, `ripulito`, `ruota_apri`, `ruota_scegli`, `forma_on`, `forma_off` (tagliato, ripetuto a scatti, rovinato in digitale, mescolato con altri suoni).

## Fonti

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| PKS | Packsmithy SFX Sampler | Packsmithy (packsmithy.com) | CC-BY 4.0 | https://opengameart.org/content/packsmithy-sfx-sampler-30-synthesised-sound-effects-ui-retro-horror-sci-fi-glitch |
| RCN | Retro Computer Noise | aquinn | CC0 | https://opengameart.org/content/retro-computer-noise |
| KDS | 63 Digital sound effects (lasers, phasers, space etc.) | Kenney (kenney.nl) | CC0 | https://opengameart.org/content/63-digital-sound-effects-lasers-phasers-space-etc |
| RSF | 50 CC0 Sci-Fi SFX | rubberduck | CC0 | https://opengameart.org/content/50-cc0-sci-fi-sfx |
| QTM | Wind, hit, time morph | qubodup | CC0 | https://opengameart.org/content/wind-hit-time-morph |
| QED | Energy Drain | qubodup | CC0 | https://opengameart.org/content/energy-drain |
| MPO | Machine shutting down | Cough-E | CC0 | https://opengameart.org/content/machine-shutting-down |
| ASW | Swishes Sound Pack | artisticdude | CC0 | https://opengameart.org/content/swishes-sound-pack |
| SSS | Space Ship Shield Sounds | bart | CC0 | https://opengameart.org/content/space-ship-shield-sounds |
| ECL | Evil Cyber Laugh | AppPro | CC0 | https://opengameart.org/content/evil-cyber-laugh |
| THS | Theremin Sci-Fi Sparkles | Zane Little Music | CC0 | https://opengameart.org/content/theremin-sci-fi-sparkles |
| TEL | Teleport (fins, Freesound 172206) | fins, pubblicato su OpenGameArt da diligentcircle | CC0 | https://opengameart.org/content/teleport |

## File per file

| File | Da (file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `glitch1` | `glitch-transitions-data-scramble.wav` (PKS), `computer-noise_0.mp3` 13,05-13,50 s (RCN) | Lo scramble com'è, sotto il rumore del computer (passa-alto 250 Hz, 5 bit, -7 dB), poi l'ultimo pezzetto (45 ms) ripetuto tre volte sempre più basso (1 / 0,9 / 0,78). 0,48 s. |
| `glitch2` | `glitch-transitions-digital-tear.wav` (PKS), `computer-noise_0.mp3` 76,60-76,95 s (RCN) | Lo strappo con il rumore del computer a pezzetti di 22 ms rimescolati (alcuni al contrario, 4 bit, -6 dB); nella seconda metà il suono è tagliato a scatti (ogni 45 ms). 0,47 s. |
| `glitch3` | `glitch-transitions-glitch-hit.wav` (PKS), `weird_05.ogg` (RSF) | Il colpo ripetuto quattro volte (intonazioni 1 / 1 / 0,84 / 1,19, ogni volta più debole) sopra la scarica di rumore (6 bit, -7 dB). 0,49 s. |
| `scambio` | `60009__qubodup__swosh_22.flac` (QTM), `phaseJump2.mp3` (KDS), `glitch-transitions-glitch-hit.wav` (PKS) | Il fruscio al contrario (accelerato a 1,08) e poi dritto ("vai e torna"), un salto di fase sotto (-8 dB), due colpi glitch alla fine (1 e 1,25). 0,59 s. |
| `lag` | `qubodup-slomo1.wav` (QTM), `computer-noise_0.mp3` 2,95-4,20 s (RCN) | Fruscio al contrario con i dati del computer sotto (passa-alto 400 Hz, -10 dB), letto a velocità crescente (0,55 → 1,9: un nastro che si riavvolge), flanger; poi l'ultimo pezzetto (70 ms) ripetuto quattro volte sempre più basso. 1,00 s. |
| `invertiti` | `qubodup-megaswosh1.wav` (QTM), `phaserUp1.mp3` e `phaserDown1.mp3` (KDS) | Il fruscio al contrario con un flanger lento, un phaser che sale all'inizio (-9 dB) e uno che scende alla fine (-7 dB). 0,69 s. |
| `fantasma` | `phaseJump1.mp3` (KDS), `teleport_02.ogg` 0,3-1,3 s (RSF) | Salto di fase rallentato a 0,72 con flanger (rigenerazione 40%) ed eco a 60/130 ms; sotto il soffio del teletrasporto (passa-basso 4,5 kHz, flanger, -5 dB). 0,98 s. |
| `rimescola` | `computer-noise_0.mp3` 2,95-3,60 s (RCN), `mobile-app-ui-keyboard.wav` (PKS), `terminal_04.ogg` (RSF) | I bip del computer a pezzetti di 28 ms rimescolati (alcuni al contrario o ripetuti), 6 bit al 50%, tre tasti sopra, un clic finale. 0,75 s. |
| `copia` | `phaserUp3.mp3` (KDS), `172206__fins__teleport.wav` (TEL) | Phaser che sale, raddoppiato 55 ms dopo un po' più acuto (1,06: la copia), il teletrasporto accelerato a 1,12 (-9 dB), eco a 75 ms. 0,60 s. |
| `copia_sparisce` | `mobile-app-ui-error.wav` e `glitch-transitions-glitch-hit.wav` (PKS), `swish-13.wav` (ASW) | Il ronzio d'errore tagliato a scatti (ogni 50 ms), il colpo glitch rovinato (4 bit, -6 dB), poi un "pop": il fruscio cortissimo accelerato a 1,6. 0,24 s. |
| `invisibile_on` | `phaserDown3.mp3` (KDS), `Sparkle 6.wav` (THS) | Phaser che scende con lo scintillio del theremin rallentato a 0,8 (-6 dB); nella seconda metà una copia rovinata (6 bit, campioni ogni 6) prende il posto del suono pulito mentre sparisce. 0,86 s. |
| `invisibile_off` | `Sparkle 6.wav` (THS), `phaserUp1.mp3` (KDS) | Lo scintillio al contrario (0,9) che cresce, poi il phaser che sale. 0,97 s. |
| `fluttua` | `Big Sparkle 3.wav` 0,12-1,85 s (THS), `qubodup-slomo1.wav` (QTM) | Il theremin che sale ondeggiando, accelerato a 1,12, con il fruscio lento sotto (passa-basso 2,5 kHz, -12 dB). 1,52 s. |
| `antivirus_installa` | `computer-noise_0.mp3` 33,18-34,00 s (RCN), `scifi-ui-confirm.wav` (PKS) | I bip a due toni del computer (passa-alto 300 Hz) che lavora, poi il suono di conferma. 1,38 s. |
| `antivirus_blocca` | `zap2.mp3` 0-0,55 s (KDS), `space shield sounds - 4.wav` 0-0,7 s (SSS), `glitch-transitions-glitch-hit.wav` (PKS) | La scarica con il ronzio dello scudo (-3 dB) e il colpo glitch al contrario e rovinato (-9 dB) che rimbalza. 0,58 s. |
| `ripulito` | `glitch-transitions-digital-tear.wav` (PKS), `computer-noise_0.mp3` 76,6-77,4 s (RCN), `MachinePowerOff.ogg` (MPO), `qubodup-PowerDrain.flac` (QED) | Lo strappo e il rumore del computer rimescolato all'inizio, poi la macchina che si spegne (+2 dB) con l'energia che cala (-3 dB), e alla fine cinque scatti sempre più bassi (1 → 0,45) e più deboli. 2,80 s. |
| `ruota_apri` | `phaserUp5.mp3` (KDS), `glitch-transitions-glitch-hit.wav` 0-0,05 s (PKS) | Phaser corto accelerato a 1,25 con un filo di glitch (5 bit, -10 dB). 0,17 s. |
| `ruota_scegli` | `highUp.mp3` (KDS), `retro-ui-click.wav` (PKS) | Il primo bip (120 ms) accelerato a 1,1 con un clic sotto (-10 dB). 0,11 s. |
| `forma_on` | `glitch-transitions-digital-tear.wav` (PKS), `weird_01.ogg` (RSF), `evil cyber laugh.wav` (ECL) | Strappo e scarica di rumore (-4 dB), poi la risata (7 bit al 35%) che nel primo mezzo secondo esce a scatti (ogni 60 ms). 2,91 s. |
| `forma_off` | `glitch-transitions-digital-tear.wav` (PKS), `phaserDown2.mp3` (KDS) | Lo strappo al contrario che cresce e il phaser che scende, 6 bit al 30%. 0,46 s. |
