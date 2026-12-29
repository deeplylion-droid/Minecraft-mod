# Suoni di Catena

Tutti i file di `src/main/resources/assets/catena/sounds/` partono da **registrazioni vere** prese da librerie gratuite: OpenGameArt (licenza **CC0**, **CC-BY 3.0** o **CC-BY 4.0**) e, per gli strumenti musicali, i campioni gratuiti di Versilian Studios (**CC0**). Sono stati tagliati, cambiati di tono e di velocità, filtrati, mescolati: nessun suono è sintetizzato. Nessun evento usa i suoni di Minecraft.

**La catena** è fatta maglia per maglia: 55 scatti singoli ritagliati dalle registrazioni di un paranco a catena vero, 19 di una catenella, più ferro battuto e un'incudine. Ogni suono ne mette in fila da 4 a 60 a velocità diverse, più fitti dove la catena corre e più radi dove si ferma.

Fanfare, sirena, trombone triste, sax e campane sono fatti con **note singole di strumenti veri** messe una per una, con ritmi e successioni inventati per questa mod: nessuna melodia conosciuta (le campane suonano a turno dalla più alta alla più bassa e poi a coppie scambiate, come nei campanili inglesi).

Preparazione comune: mono, 44,1 kHz, OGG Vorbis q5. Ogni file ha il silenzio tolto all'inizio e alla fine e il picco a -1 dB; le varianti più deboli di un evento sono state alzate con un limitatore, così hanno lo stesso volume. I **giri** (`catena_trascina`, `catena_appeso`, `estrazione`, `scossa_ronzio`) hanno la fine sciolta dentro l'inizio e il riverbero che passa sopra la giunzione, così ripartono senza salti; il loro picco è a circa -1,5 / -2 dB. Gli ambienti (riverbero) sono un effetto aggiunto. In `sounds.json` cinque file più pieni degli altri hanno un volume più basso (`rivali`, `scoreggia1`, `scoreggia2`, `riconciliazione`, `scambio`).

L'audio non è stato ascoltato (nel sandbox non si sente): le scelte vengono da spettrogrammi e misure (durata, livello, inviluppo, frequenze, note).

## Crediti obbligatori (CC-BY)

- **dklon**, "Body Hitting Ground" (CC-BY 3.0): https://opengameart.org/content/body-hitting-ground. I corpi che cadono (`strattone`, `ammucchiata`).
- **dklon**, "EM Fields Pack 1" (CC-BY 3.0): https://opengameart.org/content/em-fields-pack-1. Il ronzio della corrente (`scossa`, `scossa_ronzio`).
- **Axelated**, "Rusty valve sfx pack" (CC-BY 4.0): https://opengameart.org/content/rusty-valve-sfx-pack. Una valvola arrugginita, rallentata: il gancio che geme (`catena_appeso`).
- **Gregor Quendel**, "Free Crowd Cheering Sounds" (CC-BY 4.0): https://opengameart.org/content/free-crowd-cheering-sounds (www.gregorquendel.com). Pezzi di "03 - Strong cheering - I", "04 - Strong cheering - II - Short" e "05 - Soft cheering - I", tagliati e mescolati, per il pubblico (`vittoria`, `partenza`, `ammucchiata`).
- **LeeZH**, "Applause" (CC-BY 3.0): https://opengameart.org/content/applause. Tagliato dal suono finale del gioco *Yo Frankie!* della Blender Foundation (https://opengameart.org/content/endgame). Gli applausi di `vittoria`.

## Fonti

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| VS2 | 256-Sample Pack of Orchestral Sounds (dalla VSCO 2 Community Edition) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://versilian-studios.com/vsco-community/ |
| VS1 | 50 Orchestral Samples (dalla VSCO 2 Community Edition) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://versilian-studios.com/vsco-community/ |
| VCS | Versilian Community Sample Library (VCSL) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://github.com/sgossner/VCSL |
| WIN | Chain winch sounds | bart | CC0 | https://opengameart.org/content/chain-winch-sounds |
| T58 | 58 Random Sound Effects | TokyoGeisha | CC0 | https://opengameart.org/content/58-random-sound-effects |
| RPG | 80 CC0 RPG SFX | rubberduck | CC0 | https://opengameart.org/content/80-cc0-rpg-sfx |
| CLG | Metal clang sounds | bart | CC0 (credito gradito) | https://opengameart.org/content/metal-clang-sounds |
| RDW | 100 CC0 metal and wood SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-metal-and-wood-sfx |
| RDF | 75 CC0 breaking / falling / hit sfx | rubberduck | CC0 | https://opengameart.org/content/75-cc0-breaking-falling-hit-sfx |
| RD1 | 100 CC0 SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-sfx |
| RDB | 25 CC0 bang / firework SFX | rubberduck | CC0 | https://opengameart.org/content/25-cc0-bang-firework-sfx |
| RDM | 25 CC0 mud sfx | rubberduck | CC0 | https://opengameart.org/content/25-cc0-mud-sfx |
| KEN | 50 RPG sound effects | Kenney (www.kenney.nl) | CC0 | https://opengameart.org/content/50-rpg-sound-effects |
| VHT | Fantasy Sound Effects (Tinysized SFX) | Vehicle | CC0 | https://opengameart.org/content/fantasy-sound-effects-tinysized-sfx |
| VHA | Fantasy Accessory SFX Library | Vehicle | CC0 | https://opengameart.org/content/fantasy-accessory-sfx-library |
| ASW | Swishes Sound Pack | artisticdude | CC0 | https://opengameart.org/content/swishes-sound-pack |
| DKB | Body Hitting Ground (un libro grosso avvolto in un asciugamano) | dklon | CC-BY 3.0 | https://opengameart.org/content/body-hitting-ground |
| WRK | 68 Workshop Sounds | bart | CC0 | https://opengameart.org/content/68-workshop-sounds |
| HIN | Creaky Door Hinge Spooky | w.forster.1 | CC0 | https://opengameart.org/content/creaky-door-hinge-spooky |
| AXV | Rusty valve sfx pack | Axelated | CC-BY 4.0 | https://opengameart.org/content/rusty-valve-sfx-pack |
| BMI | Metal Impact Sounds | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/metal-impact-sounds |
| BOW | Bowling Ball Rolling | qubodup | CC0 | https://opengameart.org/content/bowling-ball-rolling |
| SPR | Spring sounds (la molla di una porta) | bart | CC0 (credito gradito) | https://opengameart.org/content/spring-sounds |
| EMF | EM Fields Pack 1 | dklon | CC-BY 3.0 | https://opengameart.org/content/em-fields-pack-1 |
| BME | Electricity Sound Effects (un piccolo generatore Tesla) | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/electricity-sound-effects-0 |
| TWG | Glass Break | Till Behrend, caricato da TinyWorlds | CC0 | https://opengameart.org/content/glass-break |
| CEL | Door Lock Sounds | Cough-E | CC0 | https://opengameart.org/content/door-lock-sounds |
| GQC | Free Crowd Cheering Sounds | Gregor Quendel | CC-BY 4.0 | https://opengameart.org/content/free-crowd-cheering-sounds |
| WDN | Well Done (applausi registrati da lui) | qubodup | CC0 (dal 2024: il nome del file dice ancora "CCBY3") | https://opengameart.org/content/well-done |
| DRB | Doorbell ring (la registrazione "Doorbell-old-tring" di Wikimedia Commons) | qubodup | CC0 | https://opengameart.org/content/doorbell-ring |
| LZA | Applause (dal gioco *Yo Frankie!*) | LeeZH | CC-BY 3.0 | https://opengameart.org/content/applause |
| BHN | Bicycle Horn | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/bicycle-horn |
| SQK | Squeak toy sounds | bart | CC0 | https://opengameart.org/content/squeak-toy-sounds |
| BAL | Balloon Sounds | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/balloon-sounds |
| Q8W | 8 wet squish, slurp impacts | Independent.nu (su OpenGameArt: qubodup) | CC0 | https://opengameart.org/content/8-wet-squish-slurp-impacts |
| LFA | Gastric Distress | LFA, fatti con la bocca e con le mani | CC0 | https://opengameart.org/content/gastric-distress |
| LUC | Various Paper Sound Effects | Luckius | CC0 | https://opengameart.org/content/various-paper-sound-effects |

## File per file

"A 0,74" vuol dire letto a 0,74 volte la velocità: più lento e più grave. I dB sono i livelli dentro il miscuglio.

| File | Da (file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `manetta1-2` (0,73 / 0,77 s) | `handcuffs-metal-lock-02`, `-01` (VHT), `metal_close_01`, `lock_open_01` (RDW), `metalLatch` (KEN), `clang - Marker #4` (CLG), due scatti di `winch` (WIN), `Small_Chain_Rattle_01` (T58) | I denti di una manetta vera rallentati (0,74 e 0,60) e poi il "clac" di un ferro molto più grosso, a **0,36 s** (1) e **0,26 s** (2): la chiusura di uno sportello di metallo con il chiavistello e una maglia del paranco a 0,50; due maglie che dondolano alla fine; riverbero 0,45 s. |
| `catena_passo1-5` (0,41 / 0,36 / 0,46 / 0,35 / 0,47 s) | `chain_01`, `_02`, `_03` (RPG), scatti singoli di `winch` (WIN), `Small_Chain_Rattle_01` (T58) | Una catenella rallentata (0,58-0,74) molto piano sotto, e sopra da quattro a otto maglie una ogni 45-115 ms, sempre più deboli; passa-alto 260 Hz e acuti ammorbiditi. |
| `catena_tesa1-4` (0,47 / 0,65 / 0,43 / 0,58 s) | `clang - Marker #3`, `#4`, `#1`, `#2`, `#8` (CLG), `Anvil_Hit3`, `Anvil_Hit2` (VCS), scatti di `winch` (WIN) | Un colpo di ferro grosso (a 1,22-1,42) soffocato in pochi centesimi di secondo, perché una catena non risuona come una campana, un'incudine a 0,55-0,62 e una maglia a 0,72; poi quattro-sei maglie che tremano sempre più piano. |
| `catena_trascina` (giro, 4,60 s) | `workshop - dragging metal`, `workshop - rummaging through nails` (WRK), scatti di `winch` (WIN), `Small_Chain_Rattle_01` (T58) | Ferro trascinato per terra (solo le passate piene, a 0,80) con due strattoni a ogni giro, chiodi rimescolati a 0,62 come ghiaia, e le maglie che battono più fitte quando si tira. |
| `catena_appeso` (giro, 6,00 s) | `creaky_door_hinge` (HIN), `valve` 7,1-7,8, 23,3-24,0 e 32,8-33,2 s (AXV), scatti di `winch` (WIN), `Small_Chain_Rattle_01` (T58) | Un dondolio lento: il cardine che scricchiola all'andata (0,60) e al ritorno (0,56), la valvola arrugginita a 0,36-0,52 come il gancio che geme, e le maglie che si assestano una dopo l'altra; riverbero 0,9 s. |
| `catena_cade1-2` (1,43 / 1,43 s) | Scatti di `winch` (WIN), `Small_Chain_Rattle_01` (T58), `clang - Marker #10`, `#9` (CLG), `metal_falling_01`, `_02` (RDW), `chain_03` (RPG) | Una quarantina di maglie a 0,55-0,92 che arrivano a terra prima fitte e poi rade, cinque colpi bassi di ferro (il peso del mucchio) e due registrazioni di ferraglia che cade a 0,62-0,72. Nella 2 il mucchio cade in due volte. |
| `strattone1-3` (0,82 / 0,77 / 0,90 s) | Scatti di `winch` (WIN), `chain_02` (RPG), `swish-12`, `-4`, `-6` (ASW), `clang - Marker #5`, `#2`, `#6` (CLG), `Anvil_Hit3`, `Anvil_Hit2` (VCS), `body_hits` (DKB) | La catena corre (maglie sempre più vicine e più acute, con un fruscio), poi lo schianto a **0,15 / 0,12 / 0,19 s**: ferro grosso, incudine a mezza velocità, un corpo che sbatte; sei maglie che tremano dopo. |
| `estrazione` (giro, 4,04 s) | `snareNew_roll_fff1` (VS1) | È `lotteria_rullo` di Soldi: il rullo di un rullante vero (5,0-9,3 s della registrazione), livello costante; riverbero 0,5 s. |
| `estratto1-2` (1,03 / 1,01 s) | `snareNew_hit_fff1`, `cymbal_crash1_ff3`, `timpani_2_hit_ff2` (VS1), `Snare3M_flamSN_v5`, `cymbal_crash2_f2`, `TomL_HitS_v4` (VS2), `lock_01`, `lock_02` (RPG), `metalLatch` (KEN), `UnlockDoor` (CEL), scatti di `winch` (WIN) | Il colpo che ferma il rullo: rullante, timpano, tamburo basso e piatto; il piatto viene fermato con la mano quando si chiude il **lucchetto**, a 0,61 s (1) e 0,56 s (2). |
| `partenza` (2,16 s) | `bang_02`, `shot_02` (RDB), `04 - Strong cheering - II - Short` (GQC), `Well Done` (WDN) | Lo sparo dello starter con due echi (0,21 e 0,36 s) e la tribuna che si alza da 0,13 s: pubblico (5,35-8,4 s della registrazione) e un gruppetto che applaude. |
| `imprevisto` (1,64 s) | `Main_SirenWhistle-005`, `vibraslap_rr1` (VCS), `doorbell-old-tring` (DRB), `7TbnEns_sus_*`, `7TbnEns_stac_*`, `SHTrumpet_sus_*` (VS2), `snareNew_hit_fff1`, `timpani_2_hit_ff2` (VS1) | Una sirena a mano che sale e scende sopra un vecchio campanello, poi due accordi stonati di tromboni e trombe (0,60 e **0,82 s**): il secondo scivola giù di quattro semitoni mentre il vibraslap trema. |
| `imprevisto_fine` (1,25 s) | `KSHarp_*`, `Vibes_soft_*`, `triangle3_hit_mp` (VS2), `glock_medium_C6_01` (VS1) | Quattro note d'arpa e glockenspiel che salgono (re, fa diesis, la, re) e a 0,36 s l'accordo di re maggiore del vibrafono con il triangolo; riverbero 0,8 s. |
| `corta` (1,66 s) | Scatti singoli e `winch - Marker #9` (WIN), `Small_Chain_Rattle_01` (T58), `clang - Marker #3` (CLG), `Anvil_Hit3` (VCS) | I denti del paranco sempre più veloci (da 10 a 37 al secondo) e un po' più acuti, con il paranco vero accelerato da 1 a 1,75 sotto; a **1,08 s** la catena arriva in fondo: "clang". |
| `elastico1-3` (0,69 / 0,51 / 0,82 s) | `JBCtbss_pizz_C2`, `_E1` (VS2), `door spring - Region #1`, `#3`, `#6` (SPR), `spring_05`, `_07`, `_08` (RD1) | Una corda di contrabbasso pizzicata e letta a velocità che ondeggia (12, 15 e 9 volte al secondo, tre-quattro semitoni) con il timbro che si apre e si chiude insieme: "bo-oi-oi-oing". Dietro, la molla di una porta che vibra. |
| `scossa1-3` (0,54 / 0,58 / 0,83 s) | `paralyzer-discharge-01`, `-02` (VHT), `spark`, `continuousspark` (BME), `EM Fields 04` (EMF) | Le scariche di uno storditore vero a 0,75-1,55, con lo schiocco di una scintilla all'inizio e il ronzio della corrente sotto. 1: una scarica che cala. 2: due di fila (0 e 0,21 s). 3: sale sempre di più e scoppia a 0,59 s. |
| `scossa_ronzio` (giro, 4,40 s) | `EM Fields 04`, `05` (EMF), `paralyzer-discharge-01`, `-02` (VHT) | Il ronzio di un campo elettrico (124 Hz e le sue armoniche) che respira, il disturbo di un altro sopra, e una decina di piccole scariche che saltano tra le maglie. |
| `palla1-3` (1,37 / 1,61 / 0,73 s) | `thud3`, `bong1` (BMI), `workshop - thuds` (WRK), `bfh1_rock_hit_01` (RDF), `clang - Marker #9` (CLG), `qubodup-bowling_roll` (BOW), scatti di `winch` (WIN) | Ferro pieno che cade sulla pietra: tre colpi insieme a 0,62-0,80, quasi senza risonanza. 1: cade, rimbalza tre volte e rotola un po'. 2: un colpo e una rotolata lunga (una palla da bowling a 0,55-1,05) con la catena dietro. 3: un colpo secco accanto a un piede. |
| `divorzio` (2,45 s) | `dishes_01`, `_02`, `_03` (RD1), `bfh1_glass_breaking_03`, `_04`, `_06`, `bfh1_glass_falling_02`, `_03` (RDF), `wood_slam_01`, `_03` (RDW), `glass_breaking` (TWG), `metalPot1` (KEN), `swish-9`, `-7` (ASW), `coin-spin-fall-02` (VHA) | Una lite: un piatto contro il muro (0 s), un bicchiere (0,50 s), una pentola (0,86 s), tutta la pila dei piatti (1,28 s) e un piatto che gira su sé stesso finché si ferma (una moneta a 0,52); un fruscio prima dei lanci; riverbero 0,55 s. Nessuna voce. |
| `riconciliazione` (3,00 s) | `TB_hit_*` (VCS), campane tubolari | Sei campane a turno, una ogni 0,16 s: prima dalla più alta alla più bassa, poi a coppie scambiate; a 1,92 s tre insieme e il rintocco grande; ogni colpo è più secco dell'originale, riverbero di chiesa 1,6 s. |
| `scambio` (2,41 s) | `BrettTenor_NV_Main_*` (VCS), `SHTrumpet_sus_*`, `TomL_HitS_v3`, `susCymb1_hit_stick_mp2` (VS2) | Un sax tenore pigro che scivola dentro la prima nota (sol) e scende a gradini (mi, mi bemolle, re, do), poi una tromba con la sordina a ventosa (un filtro che si apre e si chiude) che risponde "uà... uààà" a 1,30 e 1,57 s; sotto, un tamburo e un piatto appena toccati. |
| `ammucchiata` (2,36 s) | `BrettSaxello_SusNV_MainSpirit_F#3`, `_A#3` (VCS), `tube-plastic-whoosh-01` (VHT), `Well Done` (WDN), `05 - Soft cheering - I` (GQC), `body_hits` (DKB), `impactsplat03`, `07` (Q8W), `wood_slam_02` (RDW), scatti di `winch` (WIN), `squeak toy - squeak2` (SQK) | La trombetta di carta delle feste è un'ancia vera (un sax piccolo, il "saxello") saturata e stretta tra 420 e 4600 Hz, con la nota che schizza su e poi si affloscia, due volte (0 e 0,62 s). Gente che esulta; sei corpi che cadono uno sull'altro sempre più in fretta (0,70, 0,93, 1,10, 1,23, 1,33 s) e l'ultimo, il più pesante, a 1,47 s; dal fondo del mucchio, a 1,78 s, lo squittio di un giochino di gomma. |
| `pancia1-3` (2,62 / 1,90 / 2,30 s) | `mud_18`, `mud_11`, `mud_03`, `mud_19`, `mud_14` (RDM), `gastricdistress` (LFA) | Sono `stomach1-3` di Minecraft Letale: bolle di fango rallentate a 0,5 e scurite, sopra un brontolio rallentato a 0,42. |
| `scoreggia1-4` (0,70 / 0,96 / 1,26 / 0,49 s) | `gastricdistress` (LFA) | 1: 10,37-11,10 s della registrazione. 2, 3 e 4: `fart2`, `fart3` e `fart4` di Minecraft Letale (2,06-3,04, 11,90-13,16 e 8,37-8,88 s), pareggiate con un limitatore. |
| `cacca1-2` (0,73 / 0,67 s) | `plop_01`, `plop_02` (RD1), `mud_08`, `_11`, `_13`, `_18` (RDM), `impactsplat07` (Q8W), `bottle-glass-uncork-02` (VHA) | Uno "sguish" di fango e poi il "plop" rallentato (0,60-0,70), a 0,17 s (1) e 0,14 s (2). Nella 1 il tappo di una bottiglia a 0,52 dà il fondo; nella 2, a 0,47 s, ne cade un'altra piccola. |
| `colpa1-2` (0,35 / 0,38 s) | `wood-bowl-put-wood-03`, `-11` (VHA), `bookPlace1`, `bookPlace2`, `metalLatch` (KEN), `wood_slam_01`, `wood_hit_08` (RDW), `Darbuka_02` (VS2), `Paper Crushed - 2` (LUC) | Sono `timbro1-2` di Soldi: colpi di legno e di un libro posato, rallentati a 0,72-0,86, con un tamburo sotto e la molla del timbro. |
| `morte_insieme` (2,12 s) | Scatti di `winch` (WIN), `clang - Marker #10` (CLG), `7TbnEns_sus_*` (VS2), `Euph1_vib-solo_A#2` (VS1) | La catena che cade in un mucchio (0-0,85 s) e tre note di tromboni ed eufonio con la sordina: fa, re bemolle, si bemolle (0,50, 0,79 e 1,06 s), l'ultima che trema e si sgonfia. |
| `rinascita` (0,68 s) | `bottle-glass-uncork-03` (VHA), `balloon_pop` (BAL), `Pop_01`, `Pop_02` (T58), `chain_01` (RPG), scatti di `winch` (WIN), `Small_Chain_Rattle_01` (T58) | "Pop!" (un tappo, un palloncino e due schiocchi insieme) e undici maglie che si srotolano in mezzo secondo, sempre più acute (0,78 → 1,39). |
| `rivali` (0,98 s) | `bicycle-horn-1` (BHN) | La trombetta di gomma di una bicicletta: due colpi corti (0 e 0,16 s) e uno lungo che si affloscia (0,36 s). Il lungo è la parte ferma del corto ripetuta in fase, poi letta sempre più lenta. |
| `tappa` (1,28 s) | `7TbnEns_stac_*`, `7TbnEns_sus_*`, `SHTrumpet_sus_*` (VS2), `snareNew_hit_fff1`, `cymbal_crash1_ff3`, `timpani_3_hit_fff4`, `glock_medium_C6_01` (VS1) | "Taa, ta-ta, TAAA" in re maggiore: accordi a 0, 0,22 e 0,32 s e quello lungo a **0,43 s**, con timpano, piatto e due note di glockenspiel; riverbero 0,8 s. |
| `vittoria` (5,99 s) | `7TbnEns_*`, `SHTrumpet_sus_*`, `Tuba3_sfz_A#0`, `cymbal_crash2_f2` (VS2), `timpani_*`, `snareNew_*`, `cymbal_crash1_ff3` (VS1), `03 - Strong cheering - I` (GQC), `applause` (LZA) | La fanfara finale di Soldi rifatta senza la pioggia di monete: si bemolle (0, 0,36, 0,54 s), mi bemolle (0,72 s), fa (1,10 s) e il si bemolle lungo a **1,48 s**; poi il pubblico che esulta e gli applausi fino alla fine; riverbero 1,3 s. |
