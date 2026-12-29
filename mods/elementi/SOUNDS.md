# Suoni di Elementi

Tutti i file di `src/main/resources/assets/elementi/sounds/` partono da **registrazioni vere** prese da librerie gratuite: OpenGameArt (licenza **CC0**, **CC-BY 3.0** o **CC-BY 4.0**) e, per gli strumenti musicali, i campioni gratuiti di Versilian Studios (**CC0**). Sono stati tagliati, cambiati di tono e di velocità, filtrati, mescolati: nessun suono è sintetizzato. Nessun evento usa i suoni di Minecraft.

Da dove viene la voce di ogni elemento:

- **Fuoco**: i giri di un bastone infuocato ("Fire Staff"), una torcia, un caminetto, fuochi d'artificio; la bistecca è una padella vera.
- **Acqua**: onde su una spiaggia, un torrente e una cascata, bolle, un gran tonfo in mare.
- **Terra**: sassi che si rompono e rotolano, una porta di pietra, un masso spinto; sotto c'è un tuono lontano, solo i bassi.
- **Aria**: la registrazione di un temporale di vento letta attraverso una banda che si sposta (sale quando il vento ti porta su), il fischio di uno spiffero, aria compressa.
- **Fulmine**: due temporali veri, uno storditore elettrico, una bobina che fa scintille, petardi.
- **Puzza**: sempre la stessa registrazione di "Gastric Distress", venti secondi fatti con la bocca e con le mani dal suo autore.

Fanfare, campanelle e "no" sono fatti con **note singole di strumenti veri** messe una per una, con ritmi e successioni inventati per questa mod: nessuna melodia conosciuta.

Preparazione comune: mono, 44,1 kHz, OGG Vorbis q5. Ogni file ha il silenzio tolto all'inizio e alla fine e il picco a -1 dB; le varianti più deboli di un evento sono state alzate con un limitatore, così hanno quasi lo stesso volume. I suoni più pieni (vento, vapore, campanelle) e quelli che devono restare piccoli hanno un `volume` più basso in `sounds.json`.

L'audio non è stato ascoltato (nel sandbox non si sente): le scelte vengono da spettrogrammi e misure (durata, livello, inviluppo, frequenze, note). Di qualche fonte la pagina non dice come è stata registrata (il bastone infuocato, i due venti, il vapore, il tonfo in mare, i sassi): lo spettro è quello di un suono vero, ma la conferma dell'autore non c'è.

## Crediti obbligatori (CC-BY)

- **InspectorJ** (www.jshaw.co.uk), "Thunder, Very Close, Rain, 01" (CC-BY 3.0): https://opengameart.org/content/thunder-very-close-rain-01. Credito chiesto dall'autore: "Thunder, Very Close, Rain, 01.wav" by InspectorJ (www.jshaw.co.uk). Lo schianto di `fulmine_colpo` e `scelto_fulmine`.
- **Gregor Quendel** (www.gregorquendel.com), "Thunder / Lightning Ambience - Field Recording" (CC-BY 4.0): https://opengameart.org/content/thunder-lightning-ambience-field-recording. I tuoni che rotolano (`fulmine_colpo`, `scelto_fulmine`) e, solo i bassi, la terra che trema (`terra_*`, `scelto_terra`, `puzza_razzo`).
- **Gregor Quendel**, "Free Crowd Cheering Sounds" (CC-BY 4.0): https://opengameart.org/content/free-crowd-cheering-sounds. Un pezzo di "03 - Strong cheering - I", tagliato e mescolato, per il pubblico di `vittoria`.
- **LeeZH**, "Applause" (CC-BY 3.0): https://opengameart.org/content/applause. Tagliato dal suono finale del gioco *Yo Frankie!* della Blender Foundation (https://opengameart.org/content/endgame). Gli applausi di `vittoria`.
- **Lamoot**, "rock_breaking" e "Push Stone Boulder (Yo Frankie!)" (CC-BY 3.0), dal gioco *Yo Frankie!* della Blender Foundation: https://opengameart.org/content/rockbreaking e https://opengameart.org/content/push-stone-boulder-yo-frankie. La frana e il masso di `terra_muro`, `terra_pilastro`, `terra_crolla`, `scelto_terra`.
- **spookymodem**, "Torch Fire Spell" e "Mining Pick" (CC-BY 3.0): https://opengameart.org/content/torch-fire-spell e https://opengameart.org/content/mining-pick. La torcia di `fuoco_palla`, `fuoco_scoppio`, `scelto_fuoco` e il piccone di `scelto_terra`.
- **Flixberry Entertainment**, "Strong Wind Blowing" (CC-BY 4.0): https://opengameart.org/content/strong-wind-blowing. Il vento di `aria_*`, `scelto_aria`, `puzza_razzo`, `scambio`.
- **kurt**, "Stream Sounds" (CC-BY 3.0): https://opengameart.org/content/stream-sounds. Il torrente e la cascata di `acqua_onda`, `acqua_sorgente`, `scelto_acqua`.
- **Hansjörg Malthaner** (http://opengameart.org/users/varkalandar), "Cracking Sounds" (CC-BY 4.0): https://opengameart.org/content/cracking-sounds. La pelle che si spacca in `asciutto`.
- **DailySounds**, "Real Foley SFX: 20 recorded sounds" (CC-BY 4.0): https://opengameart.org/content/real-foley-sfx-20-recorded-sounds. "Sound effects by DailySounds (dailysounds.org)". La scarica di `fulmine_scatto`.
- **dklon**, "EM Fields Pack 1" (CC-BY 3.0): https://opengameart.org/content/em-fields-pack-1. Il ronzio della corrente in `fulmine_scatto`.
- **Alba MacKenna** (Alba_Mac), "Voice Pack│Universal Spurts" (CC-BY 4.0): https://opengameart.org/content/voice-pack%E2%94%82universal-spurts. La voce di `puzza_conati2`.
- **IMadeIt**, "Single Bee sound" (CC-BY 3.0): https://opengameart.org/content/single-bee-sound. Un'ape rallentata: la mosca di `scelto_puzza`.
- **Tera Mangala** (Didier Poglio), "8 Sacred Tibetan Singing Bowl Chimes & Alerts (100% Acoustic WAV)" (CC-BY 4.0): https://opengameart.org/content/8-sacred-tibetan-singing-bowl-chimes-alerts-100-acoustic-wav. Credito richiesto dall'autore: "Audio by Tera Mangala (Didier Poglio) — https://store.teramangala.com". La campana grave di `reliquia`.

## Fonti

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| VS2 | 256-Sample Pack of Orchestral Sounds (dalla VSCO 2 Community Edition) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://versilian-studios.com/vsco-community/ |
| VS1 | 50 Orchestral Samples (dalla VSCO 2 Community Edition) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://versilian-studios.com/vsco-community/ |
| VCS | Versilian Community Sample Library (VCSL) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://github.com/sgossner/VCSL |
| LEG | Fire Staff Sound Effects | LEGIT Audio | CC0 | https://opengameart.org/content/fire-staff-sound-effects |
| SMT | Torch Fire Spell | spookymodem | CC-BY 3.0 | https://opengameart.org/content/torch-fire-spell |
| CFI | Catching fire | themightyglider (da registrazioni CC0 di Freesound) | CC0 | https://opengameart.org/content/catching-fire |
| QFL | Flare ignition (un fiammifero accelerato) | qubodup | CC0 | https://opengameart.org/content/flare-ignition |
| ADF | Fire Crackling (un caminetto) | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/fire-crackling |
| HOU | General Household Sound Effects | bretbernhoft | CC0 | https://opengameart.org/content/general-household-sound-effects |
| STM | Steam release sounds | bart | CC0 (credito gradito) | https://opengameart.org/content/steam-release-sounds |
| RDB | 25 CC0 bang / firework SFX | rubberduck | CC0 | https://opengameart.org/content/25-cc0-bang-firework-sfx |
| NEN | Muffled Distant Explosion (un tamburo a fessura) | NenadSimic | CC0 | https://opengameart.org/content/muffled-distant-explosion |
| JAS | Beach Ocean Waves | jasinski (Freesound 18363), caricato da qubodup | CC0 | https://opengameart.org/content/beach-ocean-waves |
| TRK | Water Waves | transitking (Freesound 11505), caricato da qubodup | CC0 | https://opengameart.org/content/water-waves |
| KUR | Stream Sounds | kurt | CC-BY 3.0 | https://opengameart.org/content/stream-sounds |
| SPL | Ocean splash | Thimras | CC0 | https://opengameart.org/content/ocean-splash |
| RWS | 40 CC0 water / splash / slime SFX | rubberduck | CC0 | https://opengameart.org/content/40-cc0-water-splash-slime-sfx |
| RD1 | 100 CC0 SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-sfx |
| BUB | Bubble Sound Effects | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/bubble-sound-effects |
| OM1 | Sound Effects Pack | OwlishMedia (su Freesound: owlstorm) | CC0 | https://opengameart.org/content/sound-effects-pack |
| DRK | Liquid Bottle Drink Set | qubodup | CC0 | https://opengameart.org/content/liquid-bottle-drink-set |
| TST | Crunch sounds (burnt toast) | cogitollc | CC0 | https://opengameart.org/content/crunch-sounds-burnt-toast |
| VKC | Cracking Sounds | Hansjörg Malthaner (Varkalandar) | CC-BY 4.0 | https://opengameart.org/content/cracking-sounds |
| SNC | 7 Eating Crunches | StarNinjas | CC0 | https://opengameart.org/content/7-eating-crunches |
| RDF | 75 CC0 breaking / falling / hit sfx | rubberduck | CC0 | https://opengameart.org/content/75-cc0-breaking-falling-hit-sfx |
| YFR | rock_breaking (dal gioco *Yo Frankie!*) | Lamoot | CC-BY 3.0 | https://opengameart.org/content/rockbreaking |
| YFP | Push Stone Boulder (dal gioco *Yo Frankie!*) | Lamoot | CC-BY 3.0 | https://opengameart.org/content/push-stone-boulder-yo-frankie |
| TGR | Breaking Rock | themightyglider (da una registrazione CC0 di Freesound) | CC0 | https://opengameart.org/content/breaking-rock |
| TGB | Moving Boulder | themightyglider (da registrazioni CC0 di Freesound) | CC0 | https://opengameart.org/content/moving-boulder |
| SMP | Mining Pick | spookymodem | CC-BY 3.0 | https://opengameart.org/content/mining-pick |
| BON | Stone Door | bonebrah | CC0 | https://opengameart.org/content/stone-door |
| QEA | Earth Element Magic Spell (acqua che bolle, al contrario e velocissima) | qubodup | CC0 | https://opengameart.org/content/earth-element-magic-spell |
| GQT | Thunder / Lightning Ambience - Field Recording | Gregor Quendel | CC-BY 4.0 | https://opengameart.org/content/thunder-lightning-ambience-field-recording |
| IJT | Thunder, Very Close, Rain, 01 | InspectorJ | CC-BY 3.0 | https://opengameart.org/content/thunder-very-close-rain-01 |
| FLX | Strong Wind Blowing | Flixberry Entertainment | CC-BY 4.0 (o 3.0) | https://opengameart.org/content/strong-wind-blowing |
| REM | Short wind sound | remaxim | CC0 | https://opengameart.org/content/short-wind-sound |
| TGS | Storm Arwen 2022 | Tsorthan Grove | CC0 | https://opengameart.org/content/storm-arwen-2022 |
| QTM | Wind, hit, time morph | qubodup | CC0 | https://opengameart.org/content/wind-hit-time-morph |
| QSW | Swish - bamboo stick weapon swhoshes | qubodup (Iwan Gabovitch) | CC0 | https://opengameart.org/content/swish-bamboo-stick-weapon-swhoshes |
| QDU | Dull explosion (un pacco di impasto per panini che si apre) | qubodup | CC0 | https://opengameart.org/content/dull-explosion |
| VHT | Fantasy Sound Effects (Tinysized SFX) | Vehicle | CC0 | https://opengameart.org/content/fantasy-sound-effects-tinysized-sfx |
| BME | Electricity Sound Effects (un piccolo generatore Tesla) | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/electricity-sound-effects-0 |
| DSF | Real Foley SFX: 20 recorded sounds | DailySounds (dailysounds.org) | CC-BY 4.0 | https://opengameart.org/content/real-foley-sfx-20-recorded-sounds |
| EMF | EM Fields Pack 1 | dklon | CC-BY 3.0 | https://opengameart.org/content/em-fields-pack-1 |
| LFA | Gastric Distress | LFA, fatti con la bocca e con le mani | CC0 | https://opengameart.org/content/gastric-distress |
| BAL | Balloon Sounds | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/balloon-sounds |
| IMB | Single Bee sound | IMadeIt | CC-BY 3.0 | https://opengameart.org/content/single-bee-sound |
| FHS | Sick Noises | frosty ham | CC0 | https://opengameart.org/content/sick-noises |
| ALB | Voice Pack│Universal Spurts | Alba MacKenna (Alba_Mac) | CC-BY 4.0 | https://opengameart.org/content/voice-pack%E2%94%82universal-spurts |
| RDC | 80 CC0 creature SFX | rubberduck | CC0 | https://opengameart.org/content/80-cc0-creature-sfx |
| PCS | Playing Card Sounds | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/playing-card-sounds |
| CAS | 54 Casino sound effects (cards, dice, chips) | Kenney (www.kenney.nl) | CC0 | https://opengameart.org/content/54-casino-sound-effects-cards-dice-chips |
| KEN | 50 RPG sound effects | Kenney (www.kenney.nl) | CC0 | https://opengameart.org/content/50-rpg-sound-effects |
| RDW | 100 CC0 metal and wood SFX | rubberduck | CC0 | https://opengameart.org/content/100-cc0-metal-and-wood-sfx |
| LUC | Various Paper Sound Effects | Luckius | CC0 | https://opengameart.org/content/various-paper-sound-effects |
| BMI | Metal Impact Sounds | BMacZero (Brian MacIntosh) | CC0 | https://opengameart.org/content/metal-impact-sounds |
| WRK | 68 Workshop Sounds | bart | CC0 | https://opengameart.org/content/68-workshop-sounds |
| MCB | 7 mechanical clicks and buzzes | qubodup | CC0 | https://opengameart.org/content/7-mechanical-clicks-and-buzzes |
| CEM | Tick and Tock | cemkalyoncu | CC0 | https://opengameart.org/content/tick-and-tock |
| HIN | Creaky Door Hinge Spooky | w.forster.1 | CC0 | https://opengameart.org/content/creaky-door-hinge-spooky |
| RPG | 80 CC0 RPG SFX | rubberduck | CC0 | https://opengameart.org/content/80-cc0-rpg-sfx |
| TMB | 8 Sacred Tibetan Singing Bowl Chimes & Alerts (100% Acoustic WAV) | Tera Mangala (Didier Poglio) | CC-BY 4.0 | https://opengameart.org/content/8-sacred-tibetan-singing-bowl-chimes-alerts-100-acoustic-wav |
| GQC | Free Crowd Cheering Sounds | Gregor Quendel | CC-BY 4.0 | https://opengameart.org/content/free-crowd-cheering-sounds |
| LZA | Applause (dal gioco *Yo Frankie!*) | LeeZH | CC-BY 3.0 | https://opengameart.org/content/applause |

## File per file

"A 0,74" vuol dire letto a 0,74 volte la velocità: più lento e più grave. I secondi accanto a un nome sono il punto della registrazione originale. Due miscugli tornano spesso:

- **il colpo sordo** = `Muffled Distant Explosion` (NEN), un tamburo a fessura che sembra un'esplosione lontana, a 1,3 volte la velocità del momento, e `cannon_01` (RDB), un mortaio dei fuochi d'artificio, a 0,72, tutti e due solo sotto i 180-420 Hz;
- **il tuono in lontananza** = pezzi di `free_thunder_ambience` (GQT) da 15,2, 297,5, 538,6, 612,2 e 643,3 s, solo sotto i 160-220 Hz.

| File | Da (file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `carte` (2,06 s) | `shuffleandbridge` (PCS), `card-fan-2`, `card-slide-1`, `-3`, `-5`, `-6`, `card-place-1`, `-3` (CAS), `bookPlace1-3` (KEN), `wood_hit_01-03` (RDW) | Il mazzo vero mescolato (0,95) e un ventaglio che si chiude; poi sei carte grandi posate una ogni 0,15 s a partire da **1,10 s** (l'ultima, un po' più forte, a 1,85 s): la carta che scivola e batte a 0,77-0,88, con sotto un libro posato a 0,70 e un colpetto di legno. |
| `carta_gira1-2` (1,19 / 1,27 s) | `book-page-02` (VHT), `card-place-3` (CAS), `windchimes_fastAsc1`, `_asc1` (VCS), `glock_medium_C6_01` (VS1), `Vibes_soft_*` (VS2) | La pagina di un grosso libro che si volta (1,35 e 1,15), lo schiocco della carta a **0,14 s**, poi l'immagine che si accende: campanelle a vento vere che salgono e quattro note di glockenspiel (re, la, fa diesis, re; la, mi, do diesis, la) con il vibrafono sotto. |
| `scelto_fuoco` (1,80 s) | `match-light-01` (VHT), `ignition` (QFL), `Fire Staff 17`, `2`, `6`, `12` (LEG), `Waving Torch` (SMT), `fire-1` (ADF), il colpo sordo (NEN, RDB) | Un fiammifero e il gas che soffia; a **0,25 s** il "vuump" e un muro di fiamme fatto con quattro giri del bastone infuocato e una torcia a 0,85, con meno bassi e più crepitio; le braci di un caminetto alla fine. |
| `scelto_acqua` (1,95 s) | `wave_03`, `wave_04` (JAS), `cannon_miss` (SPL), `splash_01` (RD1), `splash_01`, `splash_08`, `loop_bubbles_02` (RWS), `stream3` (KUR) | L'onda che arriva (0,8 → 1,5), si rompe addosso a **0,30 s** (quattro tonfi insieme a 0,62-1,00) e scappa tra i sassi; l'ultima acqua gorgoglia nello scarico. |
| `scelto_terra` (2,10 s) | `rock_breaking` (YFR), `bfh1_breaking_01`, `bfh1_rock_breaking_01`, `_03`, `bfh1_rock_falling_01`, `_03`, `_04`, `_05`, `_07`, `_09` (RDF), `rock_break` (TGR), `boulder_drop` (TGB), `Pick Hitting Rock` (SMP), il tuono in lontananza (GQT) | Il masso si spacca subito, a **0,00 s** (sassi, un piccone e una frana insieme a 0,60-0,95); la terra trema e sei sassi rotolano e si fermano uno per uno, l'ultimo a **1,86 s**. |
| `scelto_aria` (1,86 s) | `strong wind blowing` 9,0 e 14,0 s (FLX), `short wind sound` (REM), `Paper Sound - 4` (LUC) | La raffica arriva da lontano: il vento passa in una banda che sale da 300 a 2400 Hz e torna giù, con lo spiffero che fischia insieme (0,72 → 1,50 → 0,66); ti è addosso a **0,75 s**; dietro, un foglio stropicciato a 1,25 fa le foglie secche. |
| `scelto_fulmine` (1,97 s) | `paralyzer-discharge-01`, `-02` (VHT), `Thunder, Very Close, Rain, 01` 1,1 e 1,5 s (IJT), `free_thunder_ambience` 643,0 s (GQT), `spark`, `continuousspark` (BME), `fw_01`, `bang_03` (RDB), `steam hisses - Marker #3` (STM) | L'aria che frigge per un decimo di secondo, lo schianto a **0,10 s** (due colpi di tuono da vicino, scintille, un petardo), il tuono che se ne va, la terra che sfrigola ancora. |
| `scelto_puzza` (2,82 s) | `gastricdistress` 0,02-1,14, 13,55-14,36 e 9,76-9,95 s (LFA), `bee` (IMB) | Una lunga, solenne, che alla fine sale come una domanda (fino a 8 semitoni, fino a **1,50 s**); a 1,66 s una piccola che scappa; a 1,96 s la prima mosca (un'ape vera a 0,67-0,84, circa 195 battiti d'ala al secondo) che passa sotto il naso a **2,38 s**. |
| `fuoco_palla1-3` (0,76 / 0,87 / 0,73 s) | `Fire Staff 6`, `8`, `9`, `1`, `16`, `20` (LEG), `Waving Torch` (SMT), `flame` (CFI), il colpo sordo (NEN, RDB) | La fiamma salta fuori dalla mano a 0,00 s, poi la palla si allontana: un giro del bastone infuocato letto sempre più lento (per esempio 1,60 → 0,72) e sempre più scuro. |
| `fuoco_scoppio1-2` (1,09 / 1,08 s) | `bang_06`, `shot_01`, `fw_03` (1), `bang_09`, `bang_05`, `fw_02` (2) (RDB), `Fire Staff 6`, `3` (1), `9`, `1` (2) (LEG), `Waving Torch` (SMT), `fire-1` (ADF), il colpo sordo (NEN, RDB) | Lo scoppio a 0,00 s, una vampata a 0,85, i crepitii di un fuoco d'artificio vero e le scintille di un caminetto che ricadono. |
| `fuoco_cuoce1-2` (1,41 / 1,47 s) | `fryingpan01` 54,4 e 58,2 s (1), 55,8 e 47,4 s (2) (HOU), `steam hisses - Marker #1`, `#4` (STM), `Fire Staff 7`, `9` (LEG) | Uno sbuffo di fiamma e il grasso che urla in una padella vera, registrata da vicinissimo; gli schizzi sono stati fatti risaltare; poi si calma. La 2 è a 0,84, più grassa. |
| `vapore1-3` (1,09 / 1,25 / 0,86 s) | `steam hisses - Marker #1-5` (STM), `fryingpan01` (HOU), `splash_12`, `_14`, `_15`, `loop_bubbles_02` (RWS), `Fire Staff 3` (LEG) | Uno schizzo d'acqua e due sbuffi di vapore insieme a 0,60-0,95, che diventano scuri mentre la nuvola sale; gocce che ballano sulla padella. |
| `acqua_onda1-2` (1,42 / 1,43 s) | `wave_02`, `_03`, `_04` (JAS), `wave_02`, `_04` (TRK), `waterfall2`, `waterfall3` (KUR), `splash_01`, `_07`, `_08`, `_11` (RWS), `cannon_miss` (SPL) | L'acqua salta fuori dalle mani a 0,00 s e diventa un muro che corre via, al massimo a **0,28 s**: onde e cascata lette sempre più lente (1,45 → 0,80), che alla fine sono solo peso. |
| `acqua_sorgente1-2` (1,40 / 1,54 s) | `water-pour-01`, `water-vial-fill-01` (VHT), `stream6`, `stream5` (KUR), `loop_bubbles_1`, `_02`, `splash_12`, `_03`, `bubble_01` (RWS) | Acqua versata (una brocca a 0,80 e una fiala a 0,66, così sembrano un secchio) e la terra che risponde gorgogliando. |
| `acqua_cura` (1,58 s) | `splash_02`, `_13`, `bubble_02` (RWS), `KSHarp_*`, `Vibes_soft_*` (VS2), `glock_medium_C6_01` (VS1), `water-drop-01-03` (VHT) | Una manciata d'acqua, cinque note d'arpa e glockenspiel che salgono (mi, la, si, do diesis, fa diesis, l'ultima a **0,55 s**) sopra il vibrafono, tre gocce; riverbero 1,2 s. |
| `asciutto1-2` (1,03 / 1,13 s) | `crunch_9`, `_7` (TST), `multiple_cracks_1`, `_2` (VKC), `crunch.4`, `.6` (SNC), `gulp1`, `gulp2` (OM1), `swallow-04`, `-01` (DRK) | La pelle che si secca e si spacca (pane bruciato, un morso croccante, a 1,05-1,30), poi una gola vuota che inghiotte niente a **0,80 s** (1) e **0,92 s** (2). |
| `terra_muro1-2` (1,22 / 1,24 s) | `rock_breaking` (YFR), `stone_door` (BON), `move_boulder`, `boulder_drop` (TGB), `rock_break` (TGR), `thud3` (BMI), `bfh1_rock_hit_01`, `bfh1_rock_breaking_03`, `bfh1_rock_falling_03`, `_05`, `_06`, `_07`, `_08`, `_09` (RDF), `Earth Element Magic Spell` (QEA), il colpo sordo (NEN, RDB), il tuono in lontananza (GQT) | La terra brontola e una lastra sale raschiando sempre più in fretta (0,60 → 1,05); si ferma con un colpo a **0,50 s**; tre sassi e la terra che cadono dalla cima. |
| `terra_pilastro1-2` (0,80 / 0,81 s) | `stone_door` (BON), `move_boulder` (TGB), `sfx_push_boulder` (YFP), `rock_breaking` (YFR), `rock_break` (TGR), `bfh1_rock_falling_02`, `_04`, `_07`, `_08` (RDF), il colpo di `terra_muro`, il tuono in lontananza (GQT) | Una pietra sola che schizza su: la raschiata sale di più di un'ottava in tre decimi di secondo, il colpo a **0,30 s**. |
| `terra_crolla1-2` (1,18 / 1,29 s) | `bfh1_breaking_01-03`, `bfh1_rock_breaking_02`, `bfh1_rock_hit_01`, `bfh1_falling_01`, `_02`, `bfh1_rock_falling_01`, `_03`, `_05-09` (RDF), `boulder_drop` (TGB), `rock_breaking` (YFR), `Earth Element Magic Spell` (QEA), il tuono in lontananza (GQT) | La crepa a 0,00 s, poi quattro pezzi grossi uno dopo l'altro e la terra che scivola via. |
| `terra_affonda1-2` (1,50 / 1,63 s) | `splash_08`, `_13`, `bubble_01`, `_03`, `loop_bubbles_02` (RWS), `plop_01`, `_02` (RD1), `bubbles-single2`, `1` (BUB), `gulp1`, `gulp2` (OM1) | Un uomo di pietra che va giù: tonfo e bolle a mezza velocità, tutto sotto i 1800 Hz, e un "glug" dal fondo (una deglutizione a 0,52 e 0,42) a **0,98 s** (1) e **1,08 s** (2). |
| `aria_raffica1-3` (0,89 / 1,02 / 0,83 s) | `strong wind blowing` (FLX), `short wind sound` (REM), `megaswosh1`, `megaswosh2` (QTM), `swosh-15`, `-16`, `-17` (QSW), `storm_arwen_2022` (TGS) | Il soffio sotto i piedi a **0,08 s**, poi il vento e lo spiffero che salgono insieme a te (fino a 4000-5000 Hz), con i vestiti che sbattono. |
| `aria_scoppio1-2` (0,77 / 0,86 s) | `explosion_dull` (QDU), `bang_09` (RDB), `strong wind blowing` (FLX), `compressed-air-spray-01` (VHT), `swosh-20`, `-16` (QSW) | Il tappo d'aria che salta a 0,00 s (un pacco di impasto per panini che si apre, a 0,62 e 0,53) e un respiro largo che scende da 3800 a 350 Hz. |
| `aria_salto1-3` (0,31 / 0,28 / 0,36 s) | `compressed-air-spray-01` (VHT), `strong wind blowing` (FLX), `swosh-05`, `-08`, `-17` (QSW), `explosion_dull` (QDU) | Un cuscinetto d'aria sotto le scarpe: uno spruzzo di aria compressa a 0,54-0,72 e un fruscio cortissimo. |
| `fulmine_colpo1-3` (1,25 / 1,18 / 1,07 s) | `Thunder, Very Close, Rain, 01` 1,55, 1,12 e 1,66 s (IJT), `free_thunder_ambience` 643,1, 135,1 e 173,5 s (GQT), `shot_02`, `bang_05`, `shot_01`, `fw_01`, `fw_05` (RDB), `paralyzer-discharge-01`, `-02` (VHT), `spark`, `continuousspark` (BME), il colpo sordo (NEN, RDB) | Lo schianto a 0,00 s (il pezzo più secco di un tuono da vicino, a 1,00-1,28, con un petardo e una scintilla), la scarica che gli corre dietro, il tuono che rotola via. |
| `fulmine_scatto1-2` (0,38 / 0,43 s) | `spark` (BME), `paralyzer-discharge-02`, `-01` (VHT), `DailySounds_Taser_Zap` (DSF), `EM Fields 04` (EMF), `swosh-22`, `-16` (QSW) | Una scintilla dove eri, la scarica che sale (0,85 → 2,60) con l'aria tagliata, un'altra scintilla dove arrivi: a **0,25 s** (1) e **0,29 s** (2). |
| `fulmine_scossa1-3` (0,17 / 0,24 / 0,17 s) | `spark`, `continuousspark` (BME), `fw_05`, `fw_01` (RDB), `paralyzer-discharge-01`, `-02` (VHT), `switch_01`, `_02` (RD1) | "Tac!": la scossa del dito su un amico. La 2 ne dà due, a 0,00 e 0,085 s. |
| `puzza_razzo1-3` (1,62 / 1,68 / 1,58 s) | `gastricdistress` 12,47-14,34 (1), 5,78-6,54 (2), 6,72-8,06 s (3) (LFA), `strong wind blowing` (FLX), `megaswosh1` (QTM), il tuono in lontananza (GQT) | Parte bassa e larga e sale con te (0,70 → 2,05, 0,66 → 2,70, 0,75 → 3,30: da circa 40 a più di 140 battiti al secondo) con l'aria che esce come da un razzo; in cima, a **1,40 / 1,45 / 1,35 s**, l'ultimo "pop". |
| `puzza_loffa1-2` (0,93 / 1,07 s) | `balloon_inflate` (BAL), `steam hisses - Marker #2`, `#3` (STM), `gastricdistress` 3,80-4,02 e 2,08-2,26 s (LFA) | Un filo d'aria che scivola fuori piano (un palloncino a 0,72 e 0,58 che trema, vapore a metà velocità) e si tradisce con uno squittio a **0,80 s** (1) e **0,94 s** (2). |
| `puzza_scappa1-5` (0,20 / 0,43 / 0,40 / 0,17 / 0,32 s) | `gastricdistress` 9,74, 11,42, 16,10, 18,14 e 19,43 s (LFA) | Cinque che scappano da sole, ognuna con la sua vergogna: da una cortissima, più alta di 7-10 semitoni (4), a una che borbotta (3); la 2 ha una piccola coda. |
| `puzza_boom` (1,97 s) | `gastricdistress` 5,78-6,28 e 0,10-0,75 s (LFA), `lighter-light-01` (VHT), `bang_06`, `cannon_04`, `fw_02`, `fw_03` (RDB), `Fire Staff 12`, `6` (LEG), `fire-1` (ADF), il colpo sordo (NEN, RDB) | Una sotto i pantaloni, l'accendino a **0,51 s**, e a **0,60 s** la nuvola che prende fuoco: fuochi d'artificio, due vampate, crepitii; dentro lo scoppio la scoreggia c'è ancora, a 0,62. |
| `puzza_conati1-2` (1,64 / 1,89 s) | 1: `sickness` 4,2, 4,5 e 5,9 s (FHS), `splash_03` (RWS). 2: `(cough)_01`, `Uwah_04`, `Ugh_01` (ALB), `burble_02`, `spit_01` (RDC) | 1: due conati e quello buono a **0,65 s**. 2: tosse, "uuah", "ugh" e uno sputo a **1,56 s**. |
| `non_puoi1-2` (0,42 / 0,33 s) | 1: `buzzerr-01` (MCB), `PSBassoon_A#0` (VS1). 2: `wood_click_f_rr1`, `_rr2`, `Cowbell2_Muted` (VCS), `workshop - wood on wood thuds` (WRK) | 1: un ronzio meccanico e un fagotto che dicono "no, no", il secondo un semitono sotto a 0,145 s. 2: due nocche su una testa vuota, la seconda a **0,15 s** (legni e un campanaccio soffocato a 0,38-0,62). |
| `esclusiva` (1,45 s) | `7TbnEns_stac_*`, `7TbnEns_sus_*`, `SGHorn_sus_*`, `SHTrumpet_sus_*`, `Tuba3_sfz_A#0`, `TomL_HitS_v4`, `cymbal_crash2_f2`, `Snare3M_flamSN_v5` (VS2), `timpani_2_hit_ff2`, `snareNew_hit_fff1` (VS1), il colpo sordo (NEN, RDB) | Un respiro corto di ottoni e a **0,20 s** un accordo largo di si bemolle maggiore con timpano e piatto; riverbero 1 s. |
| `reliquia` (2,60 s) | `creaky_door_hinge` (HIN), `lock_01` (RPG), `windchimes_slowAsc1`, `handchimes sus_*` (VCS), `05_253Hz_Buddha_Cup_Hit` (TMB), `glock_medium_C6_01` (VS1) | Il coperchio di un vecchio baule che scricchiola; a **0,56 s** esce la luce: campanelle a vento che salgono, cinque campane a mano (la, mi, si, do diesis, sol diesis, l'ultima a 1,28 s) e una ciotola tibetana grave; riverbero 1,8 s. |
| `ricarica` (0,49 s) | `Vibes_soft_*` (VS2), `glock_medium_C6_01` (VS1) | "Tin": un mi di vibrafono e glockenspiel e un si appena dopo. |
| `scambio` (2,02 s) | `cymbal_crash1_ff3`, `timpani_3_hit_fff4`, `glock_medium_C6_01` (VS1), `slomo1` (QTM), `strong wind blowing` 11,0 s (FLX), `shuffleandbridge` (PCS), `card-fan-2`, `card-place-3` (CAS), `TomL_HitS_v4`, `gong_f`, `cymbal_crash2_f2` (VS2), il colpo sordo (NEN, RDB) | Tutto viene risucchiato (un piatto al contrario, il vento), il mazzo corre tra le dita, un attimo di niente e a **1,26 s** il colpo; sei campanelle fanno il giro del cerchio (la, do, mi, sol, si, re). |
| `conto1-2` (0,29 / 0,32 s) | `wood_click_f_rr1`, `_rr2` (VCS), `tick2`, `tick` (CEM), `mechanical_clicks-04` (MCB), `TomL_HitS_v3` (VS2) | Il tic (1) e il tac (2) di un orologio grande come una porta: un orologio vero a 0,62 e 0,50, un legnetto, uno scatto meccanico e un tamburo piano sotto. |
| `tappa` (1,28 s) | `7TbnEns_stac_*`, `7TbnEns_sus_*`, `SHTrumpet_sus_*` (VS2), `snareNew_hit_fff1`, `cymbal_crash1_ff3`, `timpani_3_hit_fff4`, `glock_medium_C6_01` (VS1) | È `tappa` di Catena: "taa, ta-ta, TAAA" in re maggiore, l'accordo lungo a **0,43 s**. |
| `vittoria` (5,99 s) | `7TbnEns_*`, `SHTrumpet_sus_*`, `Tuba3_sfz_A#0`, `cymbal_crash2_f2` (VS2), `timpani_*`, `snareNew_*`, `cymbal_crash1_ff3` (VS1), `03 - Strong cheering - I` (GQC), `applause` (LZA) | È `vittoria` di Catena: la fanfara in si bemolle (l'accordo in cima a **1,48 s**), poi il pubblico e gli applausi. |
