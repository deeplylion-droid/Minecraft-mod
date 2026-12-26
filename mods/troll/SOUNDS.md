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

# La creatura e l'arena (1.1.0)

I suoni nuovi della **1.1.0** (`creatura_*` e `arena_*`) sono fatti solo di **registrazioni vere**: animali, acqua, asciugamani bagnati, pietre, metallo, tamburi, piatti, i campi elettromagnetici di macchine vere ascoltati con una bobina; nessuno è sintetizzato. Per gli strumenti dell'orchestra ci sono i campioni gratuiti di Versilian Studios (CC0). Stessa preparazione degli altri; il **giro** `arena_ronzio` ha la fine sciolta dentro l'inizio nel punto in cui le due onde combaciano, così riparte senza salti (picco a -2 dB). Anche questi non sono stati ascoltati: spettrogrammi e misure.

## Crediti obbligatori (CC-BY) dei suoni della 1.1.0

- **Tera Mangala** (Didier Poglio), "10 Shamanic & Tribal Ritual Drum Hits (100% Acoustic One-Shots WAV)" (CC-BY 4.0): https://opengameart.org/content/10-shamanic-tribal-ritual-drum-hits-100-acoustic-one-shots-wav. Credito richiesto dall'autore: "Audio by Tera Mangala (Didier Poglio) — https://store.teramangala.com". I colpi gravi sotto morsi, blocchi rotti, pesce a terra, onda, ruggiti, evoluzione e chiusura dell'arena.
- **DailySounds**, "Real Foley SFX: 20 recorded sounds" (CC-BY 4.0): https://opengameart.org/content/real-foley-sfx-20-recorded-sounds. "Sound effects by DailySounds (dailysounds.org)". Il risucchio e il "pop" di `creatura_mangia`, le scariche di `arena_chiude`, l'aria elettrica di `arena_ronzio`.
- **dklon**, "EM Fields Pack 1" (CC-BY 3.0): https://opengameart.org/content/em-fields-pack-1. I ronzii di `arena_chiude`, `arena_apre`, `arena_ronzio`.
- **kurt**, "Stream Sounds" (CC-BY 3.0): https://opengameart.org/content/stream-sounds. La cascata e il torrente di `creatura_onda`, `creatura_richiamo`, `arena_acqua`.

## Fonti dei suoni della 1.1.0

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| RWS | 40 CC0 water / splash / slime SFX | rubberduck | CC0 | https://opengameart.org/content/40-cc0-water-splash-slime-sfx |
| RD2 | 100 CC0 SFX #2 | rubberduck | CC0 | https://opengameart.org/content/100-cc0-sfx-2 |
| RDF | 75 CC0 breaking / falling / hit sfx | rubberduck | CC0 | https://opengameart.org/content/75-cc0-breaking-falling-hit-sfx |
| RDW | 100 CC0 metal and wood SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-metal-and-wood-sfx |
| Q5C | 5 break, crunch impacts | Independent.nu (su OpenGameArt: qubodup) | CC0 | https://opengameart.org/content/5-break-crunch-impacts |
| TWB | 40 wet towel club/pound/hit/attack sounds | qubodup | CC0 | https://opengameart.org/content/40-wet-towel-clubpoundhitattack-sounds |
| TWF | 12 wet towel hitting/falling/punching floor sounds | qubodup | CC0 | https://opengameart.org/content/12-wet-towel-hittingfallingpunching-floor-sounds |
| DRK | Liquid Bottle Drink Set | qubodup | CC0 | https://opengameart.org/content/liquid-bottle-drink-set |
| DOR | Door Open, Door Close Set | qubodup | CC0 | https://opengameart.org/content/door-open-door-close-set |
| BUB | Bubble Sound Effects | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/bubble-sound-effects |
| BMM | Mechanical Sounds | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/mechanical-sounds |
| SKF | Skippy Fish Water Sound Collection | jcpmcdonald | CC0 | https://opengameart.org/content/skippy-fish-water-sound-collection |
| BAB | Baby Animals - Sounds Pack | Technopeasant (da registrazioni CC0 di Freesound) | CC0 | https://opengameart.org/content/baby-animals-sounds-pack |
| KIT | Kitten Mew | AntumDeluge | CC0 | https://opengameart.org/content/kitten-mew |
| CAM | Camel Groan | AntumDeluge (registrazione di craigsmith) | CC0 | https://opengameart.org/content/camel-groan |
| GOR | Gorilla Sounds | AntumDeluge (Jordan Irwin); il ruggito è di J0ck0 (https://freesound.org/s/397054/) | CC0 | https://opengameart.org/content/gorilla-sounds |
| REX | T-rex Calls (alligatore, leone e alce) | CaveboyTup | CC0 | https://opengameart.org/content/t-rex-calls |
| SQK | Squeak toy sounds | bart | CC0 | https://opengameart.org/content/squeak-toy-sounds |
| JAS | Beach Ocean Waves | jasinski (Freesound 18363), caricato da qubodup | CC0 | https://opengameart.org/content/beach-ocean-waves |
| TRK | Water Waves | transitking (Freesound 11505), caricato da qubodup | CC0 | https://opengameart.org/content/water-waves |
| SPL | Ocean splash | Thimras | CC0 | https://opengameart.org/content/ocean-splash |
| ELV | old elevator door | sinny | CC0 | https://opengameart.org/content/old-elevator-door |
| CKB | SFX - Circuit breaker | Cleyton Kauffman (soundcloud.com/cleytonkauffman) | CC0 | https://opengameart.org/content/sfx-circuit-breaker |
| VHT | Fantasy Sound Effects (Tinysized SFX) | Vehicle | CC0 | https://opengameart.org/content/fantasy-sound-effects-tinysized-sfx |
| VS2 | 256-Sample Pack of Orchestral Sounds (dalla VSCO 2 Community Edition) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://versilian-studios.com/vsco-community/ |
| VS1 | 50 Orchestral Samples (dalla VSCO 2 Community Edition) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://versilian-studios.com/vsco-community/ |
| TMD | 10 Shamanic & Tribal Ritual Drum Hits (100% Acoustic One-Shots WAV) | Tera Mangala (Didier Poglio) | CC-BY 4.0 | https://opengameart.org/content/10-shamanic-tribal-ritual-drum-hits-100-acoustic-one-shots-wav |
| DSF | Real Foley SFX: 20 recorded sounds | DailySounds (dailysounds.org) | CC-BY 4.0 | https://opengameart.org/content/real-foley-sfx-20-recorded-sounds |
| EMF | EM Fields Pack 1 | dklon | CC-BY 3.0 | https://opengameart.org/content/em-fields-pack-1 |
| KUR | Stream Sounds | kurt | CC-BY 3.0 | https://opengameart.org/content/stream-sounds |

(`ASW` e `MPO`, usati anche qui, sono già nella tabella.)

## File per file (1.1.0)

"A 0,74" vuol dire letto a 0,74 volte la velocità: più lento e più grave.

| File | Da (file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `creatura_morso1-3` (0,37 / 0,42 / 0,44 s) | `bfh1_rock_hit_01`, `bfh1_hit_05`, `bfh1_hit_09` (RDF), `wood_click_f` (VS2), `impactcrunch04`, `03`, `01` (Q5C), `wet_towel_on_body-06`, `-04`, `-02` (TWB), `02_Shaman_Soft_Strike` (TMD), `bubble_02` (RWS), `bubbles-single1`, `single3` (BUB) | Due file di denti che si chiudono: pietra su pietra (a 0,72-0,92, un po' saturata) con uno schiocco di legno, subito all'inizio; 40 ms dopo quello che c'è in mezzo che scrocchia, le labbra bagnate (un asciugamano), un colpo di tamburo e una bollicina. |
| `creatura_mangia1-3` (0,49 / 0,52 / 0,59 s) | `Slurp`, `Mouth_Pop` (DSF), `bubbles-single1-3` (BUB), `bubble_02` (RWS), `swallow-01`, `-05`, `-03` (DRK), `water` (SKF), `02_Shaman_Soft_Strike` (TMD) | Un boccone solo: un risucchio d'acqua, poi il "glup" (bolle vere rallentate a 0,52-0,80, il tono sale) con la gola che inghiotte davvero (a 0,80-0,85); nel 3 due sorsi e un "pop". |
| `creatura_rompe1-2` (1,00 / 1,06 s) | `bfh1_rock_breaking_02`, `_03`, `bfh1_rock_hit_01`, `bfh1_hit_05`, `bfh1_rock_falling_09`, `_01`, `bfh1_falling_02` (RDF), `wood_breaking_01`, `_02` (RDW), `impactcrunch02`, `04`, `01` (Q5C), `02_Shaman_Soft_Strike` (TMD) | Un blocco tra le fauci: pietra e legno che si rompono (a 0,70-0,95), nel 1 un secondo morso a 0,36 s, poi i pezzi che cadono. |
| `creatura_scatto1-2` (0,81 / 0,82 s) | `sfx100v2_loop_water_01` (RD2), `swish-9`, `-7` (ASW), `bubbles` (SKF), `bubble_01` (RWS) | Acqua che scorre letta a velocità variabile (0,50 → 1,55 → 0,45) e filtrata (1,7 kHz e 420 Hz), con tre spinte della coda sempre più deboli; un fruscio a 0,46 sulla prima, le bolle dietro. |
| `creatura_onda` (2,69 s) | `wave_01`, `wave_03` (JAS), `wave_02` (TRK), `cannon_miss_0` (SPL), `splash_02`, `_04`, `_07`, `_11` (RWS), `wet_towel_on_body-05` (TWB), `waterfall3`, `stream4` (KUR), `04_Shaman_Deep_Bass_Drum` (TMD) | Fatta sull'animazione: fino a 0,55 s l'acqua si raccoglie (un'onda letta sempre più veloce, 0,70 → 1,75), a **0,58 s** la coda sbatte (asciugamano a 0,52, tamburo, un grande spruzzo a 0,66), il muro d'acqua corre, a 1,30 s si rompe più lontano, poi la schiuma. |
| `creatura_richiamo` (3,05 s) | `Moo` (BAB), `camel_02` (CAM), `CelloEns_susvib_D2` (VS2), `stream4` (KUR) | Un vitello (allungato 2 volte), una fila di violoncelli e un cammello portati sulla stessa nota e fatti scivolare insieme: da 74 a 119 Hz e poi giù fino a 52, con un tremolio lento (4,3 al secondo); passa-basso 1,5 kHz, un grande spazio (riverbero 2,4 s, echi a 0,52 e 1,02 s) e un filo d'acqua profonda. |
| `creatura_cucciolo1-3` (0,50 / 0,33 / 0,45 s) | `Peeps` (BAB), `squeak toy - squeak2` (SQK), `kitten_mew-1` (KIT), `bubbles-single1-3` (BUB) | 1: due pigolii di pulcino più gravi (a 0,70 e 0,78). 2: un giochino di gomma accelerato, il secondo strillo più acuto (1,35 → 2,05). 3: un miagolio di gattino accelerato che sale e scende (1,65 → 2,35 → 1,75). Sotto, una bollicina. |
| `creatura_ruggito1-2` (2,19 / 2,33 s) | `t-rex_calls` 26,95-29,30, 0,10-1,50 e 42,95-45,60, 36,62-37,90 s (REX), `gorilla_roar`, `gorilla_snarl_04` (GOR), `bubbles-loop1-amp`, `loop2-amp` (BUB), `slime_09` (RWS), `cannon_miss_0` (SPL), `04_Shaman_Deep_Bass_Drum` (TMD) | Animali veri rallentati (leone, alce, alligatore a 0,52-0,92, con il tono che sale e alla fine cade; gorilla a 0,55-0,62), "gargarizzati": il livello di bolle vere fa tremare la voce; bolle, uno spruzzo e un tamburo all'inizio; riverbero 0,9 s. |
| `creatura_cresce` (3,44 s) | `susCymb2_cresc_2.5s`, `windchimes_asc1`, `gong_f`, `CelloEns_susvib_B1`, `_F2`, `ViolaEns_susvib_B2`, `_F3`, `7TbnEns_sus_*`, `SGHorn_sus_*` (VS2), `timpani_2_hit_ff2`, `cymbal_crash1_ff3` (VS1), `bubbles-loop1-amp` (BUB), `wave_01` (JAS), `cannon_miss_0` (SPL), `04_Shaman_Deep_Bass_Drum` (TMD) | Per due secondi tutto sale: un piatto sospeso, le campanelle, le bolle sempre più veloci (0,55 → 2,0), archi che scivolano su di una quarta; un attimo di silenzio e a **2,00 s** il colpo: tamburo, timpano, gong, piatto, uno spruzzo e un accordo di ottoni in si bemolle; riverbero 1,6 s. |
| `creatura_fuori1-3` (0,58 / 0,56 / 0,57 s) | `wet_towel_on_floor-01`, `-06`, `-11`, `-03` (TWF), `wet_towel_on_body-06`, `-22` (TWB), `slime_09`, `_15`, `_16`, `splash_09`, `_10` (RWS), `02_Shaman_Soft_Strike` (TMD) | Un asciugamano bagnato che cade sul pavimento (a 0,82-0,90): il corpo del pesce; 0,20-0,27 s dopo la coda che schiaffeggia; un po' di viscido e qualche goccia. |
| `creatura_potere` (1,07 s) | `KSHarp_D4`, `_B3`, `_C5`, `_B5`, `bell_tree_scrape2` (VS2), `glock_medium_C6_01` (VS1), `bubble_02`, `splash_09` (RWS) | Una bolla che scoppia, quattro note velocissime di arpa e glockenspiel che salgono (una ogni 70 ms, mi bemolle maggiore) e una terza brillante in cima a 0,35 s con le campanelle. |
| `arena_chiude` (2,73 s) | `EM Fields 03`, `07` (EMF), `Plasma_Lighter_Arc`, `Taser_Zap` (DSF), `old_elevator_door` (ELV), `metal_slam_01`, `metal_close_01` (RDW), `qubodup-DoorClose06` (DOR), `clank1` (BMM), `switch on` (CKB), `04_Shaman_Deep_Bass_Drum` (TMD) | Due ronzii veri (198 e 104 Hz) letti sempre più veloci (0,42 → 1,95), con scariche e una porta di ascensore che scorre; a **1,50 s** tonnellate di metallo che si chiudono (cancello, lastra, chiavistello a 0,58-0,75, tamburo) e il campo che resta acceso, ronzando come `arena_ronzio`; riverbero 1,1 s. |
| `arena_apre` (1,83 s) | `switch off` (CKB), `metal_open_01` (RDW), `EM Fields 03`, `07` (EMF), `MachinePowerOff` (MPO), `compressed-air-spray-01` (VHT), `02_Shaman_Soft_Strike` (TMD) | Il chiavistello che torna indietro, i due ronzii che rallentano fino a fermarsi (1,30 → 0,10) con una macchina vera che si spegne, uno sbuffo d'aria. |
| `arena_acqua` (5,77 s) | `waterfall3`, `loudstream`, `stream4` (KUR), `cannon_miss_0` (SPL), `wave_01`, `wave_04` (TRK), `wave_03` (JAS), `splash_07`, `_11`, `bubble_01`, `_02` (RWS), `bubbles-loop1-amp` (BUB), `swim` (SKF), `04_Shaman_Deep_Bass_Drum` (TMD) | Il muro d'acqua che sfonda (0 s), altre due ondate (1,0 e 2,25 s), una cascata e un torrente veri che diventano sempre più scuri man mano che l'acqua sale, alla fine le bolle sopra la testa. |
| `arena_ronzio` (giro, 5,08 s) | `EM Fields 07`, `03` (EMF), `Plasma_Lighter_Arc` (DSF) | I due ronzii a un'ottava di distanza (104 e 209 Hz, passa-basso 620-900 Hz), il più acuto due volte quasi intonato con sé stesso: respirano piano; un filo d'aria elettrica (-23 dB). |
