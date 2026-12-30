# Suoni di Chi ride perde

Tutti i file di `src/main/resources/assets/chiride/sounds/` partono da **registrazioni vere** prese da librerie gratuite: Freesound (attraverso la raccolta **FSD50K**, che dà la licenza di ogni registrazione), OpenGameArt e i campioni di strumenti di Versilian Studios. Le licenze sono solo **CC0**, **CC-BY 3.0** e **CC-BY 4.0**. Sono state tagliate, cambiate di tono e di velocità, filtrate, mescolate: nessun suono è sintetizzato. Nessun evento usa i suoni di Minecraft.

Le musiche (il siglino del VAR, il trombone triste, il ta-daa, la polka, il finale) sono fatte con **note singole di strumenti veri** messe una per una, con successioni inventate: nessuna melodia conosciuta. Le scoregge e il rutto sono veri: li hanno registrati, con un certo orgoglio, i loro autori.

Preparazione comune: mono, 44,1 kHz, OGG Vorbis q5, silenzio tolto all'inizio e alla fine. Il livello giusto è **dentro i file** (il picco sta a -1 dB o più in basso, le varianti di un evento suonano ugualmente forti): in `sounds.json` non c'è quasi nessun `volume`, perché per i suoni mandati lontano, con un volume maggiore di 1, Minecraft non ne terrebbe conto.

L'audio non è stato ascoltato (nel sandbox non si sente): le scelte vengono da spettrogrammi e misure (durata, livello, inviluppo, frequenze, note) e dalle descrizioni degli autori.

## Crediti obbligatori (CC-BY)

Da Freesound (tutte tagliate, filtrate e mescolate come scritto in "File per file"; sulle pagine di oggi la licenza è quella indicata, in FSD50K risultano CC-BY 3.0):

- **YleArkisto**, "Jääkiekko, summeri / Ice hockey, buzzer at the end of the period, audience shouting (WC-tournament 1997, Helsinki)" (CC-BY 4.0): https://freesound.org/s/361537/. La sirena di `riso3`. E "Summeri, pärinä / Buzzer in a boxing training hall" (CC-BY 4.0): https://freesound.org/s/367839/. Il cicalino di `riso2`.
- **discokingmusic**, "Operation Buzzer" (CC-BY 4.0): https://freesound.org/s/271389/. Il cicalino di `riso1`.
- **odilonmarcenaro**, "rubber bulb bicycle horn" (CC-BY 4.0): https://freesound.org/s/276965/. La trombetta di `riso1` e `trombetta1`.
- **Stickinthemud**, "Bike Horn 2.wav" (CC-BY 4.0): https://freesound.org/s/27881/, in `riso2`. E "Bike Horn double toot.wav" (CC-BY 4.0): https://freesound.org/s/27882/, in `trombetta2` e `ballo`.
- **odditonic**, "Gavel - 3 Strikes with room reverb" (CC-BY 4.0): https://freesound.org/s/187705/. Il martelletto di `colpevole`.
- **unchaz**, "Disappointed_Crowd" (CC-BY 4.0): https://freesound.org/s/150956/, in `eliminato`. E "Laughing_Audience" (CC-BY 4.0): https://freesound.org/s/150968/, in `risate5`.
- **Benboncan**, "Mildly Amusing.wav" (CC-BY 4.0): https://freesound.org/s/82361/. Le risate di `risate2`.
- **J.Zazvurek**, "Laugh 15.mp3" (CC-BY 4.0): https://freesound.org/s/60799/, in `risate3`. E "Laugh 16.mp3" (CC-BY 4.0): https://freesound.org/s/60800/, in `risate4`.
- **lonemonk**, "Approx 800 Laughter and Clapter 1.wav" (CC-BY 4.0): https://freesound.org/s/72844/. Ottocento persone che ridono: `risate5`.
- **IFartInUrGeneralDirection**, "segmented toilet fart.mp3" (CC-BY 4.0): https://freesound.org/s/74667/, in `scoreggia1`. E "deflating baloon fart.mp3" (CC-BY 4.0): https://freesound.org/s/72159/, in `tentazione_fine`.
- **sandyrb**, "FART 009.wav" (CC-BY 4.0): https://freesound.org/s/110047/, in `scoreggia4`. E "FART 007.wav" (CC-BY 4.0): https://freesound.org/s/110045/, in `scoreggia6`.
- **NoiseCollector**, "fart3.wav" (CC-BY 3.0): https://freesound.org/s/63485/, in `scoreggia5`. E "balloon1.wav" (CC-BY 3.0): https://freesound.org/s/7723/, il palloncino che fischia in `testone`, `elio` e `tentazione_fine`.
- **Fartmaster666**, "wet fart.mp3" (CC-BY 3.0): https://freesound.org/s/338898/. E "loud fart.mp3" (CC-BY 3.0): https://freesound.org/s/338891/. Il tuono di `scoreggia8`.
- **Terhen**, "Balloon_Creak_Long_Twist_7.wav" (https://freesound.org/s/234202/), "Balloon_Creak_Long_Rub_3.wav" (https://freesound.org/s/234175/) e "Balloon_Creak_Short_Twist_Multiple_4.wav" (https://freesound.org/s/234195/), in `testone`; "Balloon_Deflate_Quick_Multiple.wav" (https://freesound.org/s/234197/), in `tentazione_fine` (CC-BY 4.0).
- **ERH**, "fr0608bg Hyacinth Macaw 2.wav" (CC-BY 4.0): https://freesound.org/s/56513/, un'ara giacinto, `pappagallo1`. E "fr0608bg Grey Parrot 2.wav" (CC-BY 4.0): https://freesound.org/s/56552/, un pappagallo cenerino, `pappagallo2`.
- **dobroide**, "20090215.so.cold.here.wav" (CC-BY 4.0): https://freesound.org/s/68034/. La tosse in fondo alla sala di `partenza`.

La raccolta: **FSD50K: an Open Dataset of Human-Labeled Sound Events** di Eduardo Fonseca, Xavier Favory, Jordi Pons, Frederic Font e Xavier Serra (CC-BY 4.0), https://zenodo.org/records/4060432.

Da OpenGameArt:

- **joedeshon**, "Slide whistle down": https://freesound.org/people/joedeshon/sounds/79671/. Pubblicato su OpenGameArt da diligentcircle (CC-BY 3.0): https://opengameart.org/content/slide-whistle-down. Il fischietto a coulisse di `capovolto`.
- **dklon**, "Body Hitting Ground" (CC-BY 3.0): https://opengameart.org/content/body-hitting-ground. Un libro grosso avvolto in un asciugamano: i tonfi di `colpevole`, `partenza`, `capovolto`.
- **Alba MacKenna** (Alba_Mac), "Voice Pack│Universal Spurts" (CC-BY 4.0): https://opengameart.org/content/voice-pack%E2%94%82universal-spurts. Il respiro e la vocina di `elio` (accelerati), il sospiro di `innocente` (rallentato).
- **Gregor Quendel** (www.gregorquendel.com), "Thunder / Lightning Ambience - Field Recording" (CC-BY 4.0): https://opengameart.org/content/thunder-lightning-ambience-field-recording. Il tuono lontano sotto `scoreggia8`. E "Free Crowd Cheering Sounds" (CC-BY 4.0): https://opengameart.org/content/free-crowd-cheering-sounds. Il pubblico di `vittoria`.
- **LeeZH**, "Applause" (CC-BY 3.0): https://opengameart.org/content/applause. Tagliato dal suono finale del gioco *Yo Frankie!* della Blender Foundation (https://opengameart.org/content/endgame). Gli applausi di `vittoria`.

## Fonti

Le librerie, con la sigla usata sotto:

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| VS2 | 256-Sample Pack of Orchestral Sounds (dalla VSCO 2 Community Edition) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://versilian-studios.com/vsco-community/ |
| VS1 | 50 Orchestral Samples (dalla VSCO 2 Community Edition) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://versilian-studios.com/vsco-community/ |
| VCS | Versilian Community Sample Library (VCSL) | Versilian Studios (Sam Gossner e altri) | CC0 (credito gradito, non obbligatorio) | https://github.com/sgossner/VCSL |
| BHN | Bicycle Horn | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/bicycle-horn |
| NEN | Muffled Distant Explosion (un tamburo a fessura) | NenadSimic | CC0 | https://opengameart.org/content/muffled-distant-explosion |
| RDB | 25 CC0 bang / firework SFX | rubberduck | CC0 | https://opengameart.org/content/25-cc0-bang-firework-sfx |
| DKB | Body Hitting Ground (un libro grosso avvolto in un asciugamano) | dklon | CC-BY 3.0 | https://opengameart.org/content/body-hitting-ground |
| BAL | Balloon Sounds | AntumDeluge (Jordan Irwin) | CC0 | https://opengameart.org/content/balloon-sounds |
| SPR | Spring sounds (la molla di una porta) | bart | CC0 (credito gradito) | https://opengameart.org/content/spring-sounds |
| QSW | Swish - bamboo stick weapon swhoshes | qubodup (Iwan Gabovitch) | CC0 | https://opengameart.org/content/swish-bamboo-stick-weapon-swhoshes |
| SLW | Slide whistle down | joedeshon (su OpenGameArt: diligentcircle) | CC-BY 3.0 | https://opengameart.org/content/slide-whistle-down |
| OM1 | Sound Effects Pack | OwlishMedia (su Freesound: owlstorm) | CC0 | https://opengameart.org/content/sound-effects-pack |
| ALB | Voice Pack│Universal Spurts | Alba MacKenna (Alba_Mac) | CC-BY 4.0 | https://opengameart.org/content/voice-pack%E2%94%82universal-spurts |
| GQT | Thunder / Lightning Ambience - Field Recording | Gregor Quendel | CC-BY 4.0 | https://opengameart.org/content/thunder-lightning-ambience-field-recording |
| GQC | Free Crowd Cheering Sounds | Gregor Quendel | CC-BY 4.0 | https://opengameart.org/content/free-crowd-cheering-sounds |
| LZA | Applause (dal gioco *Yo Frankie!*) | LeeZH | CC-BY 3.0 | https://opengameart.org/content/applause |

Le registrazioni di Freesound, con il numero usato sotto:

| Numero | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| `7723` | balloon1.wav | NoiseCollector | CC-BY 3.0 | https://freesound.org/s/7723/ |
| `13203` | Snaresd, Snares, Mix (12).wav | annannienann | CC0 | https://freesound.org/s/13203/ |
| `27881` | Bike Horn 2.wav | Stickinthemud | CC-BY 4.0 | https://freesound.org/s/27881/ |
| `27882` | Bike Horn double toot.wav | Stickinthemud | CC-BY 4.0 | https://freesound.org/s/27882/ |
| `56513` | fr0608bg Hyacinth Macaw 2.wav | ERH | CC-BY 4.0 | https://freesound.org/s/56513/ |
| `56552` | fr0608bg Grey Parrot 2.wav | ERH | CC-BY 4.0 | https://freesound.org/s/56552/ |
| `60799` | Laugh 15.mp3 | J.Zazvurek | CC-BY 4.0 | https://freesound.org/s/60799/ |
| `60800` | Laugh 16.mp3 | J.Zazvurek | CC-BY 4.0 | https://freesound.org/s/60800/ |
| `63485` | fart3.wav | NoiseCollector | CC-BY 3.0 | https://freesound.org/s/63485/ |
| `68034` | 20090215.so.cold.here.wav | dobroide | CC-BY 4.0 | https://freesound.org/s/68034/ |
| `72159` | deflating baloon fart.mp3 | IFartInUrGeneralDirection | CC-BY 4.0 | https://freesound.org/s/72159/ |
| `72844` | Approx 800 Laughter and Clapter 1.wav | lonemonk | CC-BY 4.0 | https://freesound.org/s/72844/ |
| `74667` | segmented toilet fart.mp3 | IFartInUrGeneralDirection | CC-BY 4.0 | https://freesound.org/s/74667/ |
| `82361` | Mildly Amusing.wav | Benboncan | CC-BY 4.0 | https://freesound.org/s/82361/ |
| `103998` | Wood_Knocks.aif | RutgerMuller | CC0 | https://freesound.org/s/103998/ |
| `110045` | FART 007.wav | sandyrb | CC-BY 4.0 | https://freesound.org/s/110045/ |
| `110047` | FART 009.wav | sandyrb | CC-BY 4.0 | https://freesound.org/s/110047/ |
| `124996` | aww.wav | phmiller42 | CC0 | https://freesound.org/s/124996/ |
| `150956` | Disappointed_Crowd | unchaz | CC-BY 4.0 | https://freesound.org/s/150956/ |
| `150968` | Laughing_Audience | unchaz | CC-BY 4.0 | https://freesound.org/s/150968/ |
| `151212` | Cough (2) | OwlStorm | CC0 | https://freesound.org/s/151212/ |
| `187705` | Gavel - 3 Strikes with room reverb | odditonic | CC-BY 4.0 | https://freesound.org/s/187705/ |
| `221516` | belch | AlaskaRobotics | CC0 | https://freesound.org/s/221516/ |
| `234175` | Balloon_Creak_Long_Rub_3.wav | Terhen | CC-BY 4.0 | https://freesound.org/s/234175/ |
| `234195` | Balloon_Creak_Short_Twist_Multiple_4.wav | Terhen | CC-BY 4.0 | https://freesound.org/s/234195/ |
| `234197` | Balloon_Deflate_Quick_Multiple.wav | Terhen | CC-BY 4.0 | https://freesound.org/s/234197/ |
| `234202` | Balloon_Creak_Long_Twist_7.wav | Terhen | CC-BY 4.0 | https://freesound.org/s/234202/ |
| `234284` | FART.wav | leosalom | CC0 | https://freesound.org/s/234284/ |
| `242003` | Fart 02 | Ezcah (in FSD50K: junkfood2121) | CC0 | https://freesound.org/s/242003/ |
| `242239` | ShortStockLaughter1.wav | ehohnke | CC0 | https://freesound.org/s/242239/ |
| `262974` | Audience_Laughing_Applause07.wav | Alcappuccino | CC0 | https://freesound.org/s/262974/ |
| `262978` | Audience_Laughing48.wav | Alcappuccino | CC0 | https://freesound.org/s/262978/ |
| `271389` | Operation Buzzer | discokingmusic | CC-BY 4.0 | https://freesound.org/s/271389/ |
| `276965` | rubber bulb bicycle horn | odilonmarcenaro | CC-BY 4.0 | https://freesound.org/s/276965/ |
| `324890` | Crowd Oooh.wav | utente cancellato (in FSD50K: Adam_N) | CC0 | https://freesound.org/s/324890/ |
| `324895` | Crowd gasp.wav | utente cancellato (in FSD50K: Adam_N) | CC0 | https://freesound.org/s/324895/ |
| `333404` | Cheer 2.wav | jayfrosting | CC0 | https://freesound.org/s/333404/ |
| `333405` | Cheer 1 short.wav | jayfrosting | CC0 | https://freesound.org/s/333405/ |
| `333412` | Gasp 1 with surprise.wav | jayfrosting | CC0 | https://freesound.org/s/333412/ |
| `333711` | c3.wav | hammondman | CC0 | https://freesound.org/s/333711/ |
| `333712` | adz3.wav | hammondman | CC0 | https://freesound.org/s/333712/ |
| `333713` | a4.wav | hammondman | CC0 | https://freesound.org/s/333713/ |
| `333715` | d4.wav | hammondman | CC0 | https://freesound.org/s/333715/ |
| `333716` | cdz3.wav | hammondman | CC0 | https://freesound.org/s/333716/ |
| `333718` | c4.wav | hammondman | CC0 | https://freesound.org/s/333718/ |
| `333719` | e4.wav | hammondman | CC0 | https://freesound.org/s/333719/ |
| `333720` | e3.wav | hammondman | CC0 | https://freesound.org/s/333720/ |
| `333721` | f4.wav | hammondman | CC0 | https://freesound.org/s/333721/ |
| `333723` | fdz3.wav | hammondman | CC0 | https://freesound.org/s/333723/ |
| `333724` | gdz3.wav | hammondman | CC0 | https://freesound.org/s/333724/ |
| `333725` | g4.wav | hammondman | CC0 | https://freesound.org/s/333725/ |
| `338891` | loud fart.mp3 | Fartmaster666 | CC-BY 3.0 | https://freesound.org/s/338891/ |
| `338898` | wet fart.mp3 | Fartmaster666 | CC-BY 3.0 | https://freesound.org/s/338898/ |
| `347387` | balloon_blow_pop_ST.wav | wilhelmsqueek | CC0 | https://freesound.org/s/347387/ |
| `361537` | Jääkiekko, summeri / Ice hockey, buzzer at the end of the period, audience shouting (WC-tournament 1997, Helsinki) | YleArkisto (l'archivio della radio finlandese) | CC-BY 4.0 | https://freesound.org/s/361537/ |
| `367839` | Summeri, pärinä / Buzzer in a boxing training hall | YleArkisto (l'archivio della radio finlandese) | CC-BY 4.0 | https://freesound.org/s/367839/ |
| `371562` | Sitcom Laughter with Applause, Small Audience | Kinoton | CC0 | https://freesound.org/s/371562/ |
| `372966` | Clarinet - staccato - A#5 (DCClar_stac_A#4_v2_rr1_sum.wav) | sgossner / Samulis (Sam Gossner, Versilian Studios) | CC0 | https://freesound.org/s/372966/ |
| `372976` | Clarinet - staccato - A#4 (DCClar_stac_A#3_v3_rr1_sum.wav) | sgossner / Samulis (Sam Gossner, Versilian Studios) | CC0 | https://freesound.org/s/372976/ |
| `372980` | Clarinet - staccato - D5 (DCClar_stac_D4_v3_rr1_sum.wav) | sgossner / Samulis (Sam Gossner, Versilian Studios) | CC0 | https://freesound.org/s/372980/ |
| `373005` | Clarinet - staccato - E#5 (DCClar_stac_F4_v2_rr2_sum.wav) | sgossner / Samulis (Sam Gossner, Versilian Studios) | CC0 | https://freesound.org/s/373005/ |
| `373017` | Clarinet - staccato - E#6 (DCClar_stac_F5_v3_rr2_sum.wav) | sgossner / Samulis (Sam Gossner, Versilian Studios) | CC0 | https://freesound.org/s/373017/ |
| `374054` | Trumpet - harmon mute sustain - A#4 (Sum_SHTrumpet_harmonM-sus_A#3_v3_rr1.wav) | sgossner / Samulis (Sam Gossner, Versilian Studios) | CC0 | https://freesound.org/s/374054/ |
| `374058` | Trumpet - harmon mute sustain - D5 (Sum_SHTrumpet_harmonM-sus_D4_v3_rr1.wav) | sgossner / Samulis (Sam Gossner, Versilian Studios) | CC0 | https://freesound.org/s/374058/ |
| `374963` | OldTrombone - A#2 (Trombone_Sustain_A#2_v5_2.wav) | sgossner / Samulis (Sam Gossner, Versilian Studios) | CC0 | https://freesound.org/s/374963/ |
| `375027` | OldTrombone - D3 (Trombone_Sustain_D3_v5_2.wav) | sgossner / Samulis (Sam Gossner, Versilian Studios) | CC0 | https://freesound.org/s/375027/ |
| `375042` | OldTrombone - F2 (Trombone_Sustain_F2_v5_1.wav) | sgossner / Samulis (Sam Gossner, Versilian Studios) | CC0 | https://freesound.org/s/375042/ |
| `376006` | Audience Short Applause 3x | Kinoton | CC0 | https://freesound.org/s/376006/ |
| `381948` | WetBeerFart.wav | maker666 | CC0 | https://freesound.org/s/381948/ |

## File per file

"A 0,74" vuol dire letto a 0,74 volte la velocità: più lento e più grave. I secondi accanto a un nome sono il punto della registrazione originale; quelli in **grassetto** sono i momenti importanti del file finito.

| File | Da (file originale o numero di Freesound) | Cosa è cambiato |
|---|---|---|
| `riso1` (1,16 s) | `271389` 19,6 s, `276965` 3,35 s, un colpo sordo (NEN) | BZZZT, honk-honk: il cicalino di un gioco da tavolo a **0,00 s** con un colpo sotto, poi a **0,42 s** la trombetta di gomma da circo a 0,74; una sala grande. |
| `riso2` (1,16 s) | `367839` 2,0 s, `27881`, un colpo sordo (NEN) | BZ-BZZT, HOOONK: il cicalino di una palestra di pugilato due volte (**0,00** e 0,18 s), poi a **0,47 s** la trombetta da bicicletta a 0,60. |
| `riso3` (1,16 s) | `361537` 1,62 e 4,86 s, `bicycle-horn-1` (BHN), un colpo sordo (NEN) | La sirena di fine partita di un palazzo del ghiaccio con la sua eco vera, poi a **0,41 s** la trombetta a 0,86. |
| `trombetta1` (0,58 s) | `276965` 1,10 s | "Ho-HONK": a 0,92, colpo a **0,27 s**. |
| `trombetta2` (1,09 s) | `27882` | "Honk, honk" a **0,00** e **0,46 s**, a 0,80. |
| `trombetta3` (0,72 s) | `bicycle-horn-1` (BHN) | "Honk-honk" svelto a **0,13** e **0,41 s**, a 1,12. |
| `var` (1,27 s) | `Main_BallWhistle_Long-001` (VCS), `7TbnEns_stac_*`, `7TbnEns_sus_*`, `SHTrumpet_sus_*`, `Tuba3_sfz_D#1`, `cymbal_crash2_f2` (VS2), `snareNew_hit_fff1`, `timpani_2_hit_ff2`, `glock_medium_C6_01` (VS1) | Il fischietto dell'arbitro ("pi-piiip", **0,00 s**) e un siglino da televisione: due accordi corti a **0,45** e 0,60 s e quello finale a **0,75 s**. |
| `accusa` (1,47 s) | `7TbnEns_stac_*`, `7TbnEns_sus_*`, `SGHorn_sus_*`, `Tuba3_sfz_A#0` (VS2), `timpani_2_hit_ff2`, `snareNew_hit_fff1` (VS1), un colpo sordo (NEN), `cannon_01` (RDB), `324895` | DUN! Un accordo basso di do minore di tromboni, tuba, corni e timpano a **0,00 s**, e il pubblico che trattiene il fiato da 0,40 s. |
| `colpevole` (1,86 s) | `187705`, `103998`, `body_hits` (DKB), `324890` 0,86 s, `333412` | Il martelletto del giudice, con le nocche su un tavolo e un tonfo sotto: "toc-toc, TOC!" a **0,00**, 0,19 e **0,45 s**; la folla dietro fa "oooh" da 0,6 s, un po' più acuta dell'originale all'inizio e poi in discesa. |
| `innocente` (1,96 s) | `HB_2` (VCS), `glock_medium_C6_01` (VS1), `(yawn)_02` (ALB), `333404`, `376006` 10,6 s | DING! Una campanella a mano a **0,00 s** con due note di glockenspiel; poi un sospiro (uno sbadiglio a 0,80), un pubblico contento e qualche applauso da 0,4 s. |
| `eliminato` (2,87 s) | `375027`, `374963`, `375042`, `Tuba3_sfz_D#1` (VS2), `124996`, `150956` | Un trombone vecchio con lo sturalavandini davanti: quattro note che scendono, re, si, si bemolle (**0,00**, 0,30, 0,62 s) e un fa diesis che trema e casca, a **1,00 s**; il pubblico fa "awww" da 1,1 s. |
| `risate1` (1,33 s) | `242239` | Quindici persone che ridono per educazione. Tutte le `risate` sono passate dentro un "televisore vecchio" (banda stretta, un po' di saturazione). |
| `risate2` (2,27 s) | `82361` | Un piccolo locale: una risata tranquilla. |
| `risate3` (2,78 s) | `60799` | Un teatro medio: la risata cresce fino a 0,9 s. |
| `risate4` (3,16 s) | `262978`, `60800` | Due pubblici insieme, con qualcuno che ride più degli altri. |
| `risate5` (3,45 s) | `72844`, `150968`, `371562` | Tre pubblici insieme (uno di ottocento persone): il boato. |
| `scoreggia1` (0,79 s) | `74667` 0,38 s | Quattro squittii, a 1,18. |
| `scoreggia2` (0,78 s) | `234284` 0,12 s | Una trombetta, a 1,05. |
| `scoreggia3` (0,69 s) | `242003` | "Pu-pu", a 0,92. |
| `scoreggia4` (0,75 s) | `110047` 0,03 s | Secca, tutta d'un fiato. |
| `scoreggia5` (1,29 s) | `63485` | Un motorino che si spegne, a 0,95. |
| `scoreggia6` (1,68 s) | `110045` 0,17 s | Sale, sale e poi rinuncia, a 1,08. |
| `scoreggia7` (1,74 s) | `381948` | Quella dopo la birra. |
| `scoreggia8` (2,46 s) | `338898` 0,88 s, `338891` 0,56 s, `free_thunder_ambience` 643,3 s (GQT) | Il tuono: due insieme a 0,70 e 0,60 in una sala enorme, con un tuono vero lontano sotto. |
| `testone` (1,75 s) | `347387`, `balloon_inflate`, `balloon_pop` (BAL), `234202`, `234175`, `234195`, `7723` 1,28 s, `JBCtbss_pizz_E1` (VS2), `door spring - Region #6` (SPR) | Qualcuno gonfia un palloncino: il soffio vero, la gomma che scricchiola sempre più in alto, il collo del palloncino che fischia salendo di due ottave e mezza; a **1,20 s** "bwoing": una corda di contrabbasso piegata come un elastico e la molla di una porta. |
| `capovolto` (1,36 s) | `79671__joedeshon__slide-whistle-down-01` (SLW), `swosh-13` (QSW), `JBCtbss_pizz_C2` (VS2), `door spring - Region #1` (SPR), `body_hits` (DKB) | Il fischietto a coulisse letto al contrario e poi dritto (solo il canale destro, il sinistro è saturato): su e giù; a **0,65 s** un tonfo e "boing". |
| `ballo` (8,00 s, in loop) | clarinetto `372966`, `372976`, `372980`, `373005`, `373017`; fisarmonica `333711`-`333725` (dodici note); tromba con la sordina `374054`, `374058`; `27882`; `Tuba3_stac_*`, `Snare3M_HitSN_v3`, `Snare4_taps_v4` (VS2), `piccolo_C5_sustain1`, `_C6_` (VS1), `Cajon_hit1_f_rr1`, `cymbal_crash1_short1` (VCS) | Una polka scema di otto battute in si bemolle, una melodia nostra: la tuba sui tempi, la fisarmonica in levare, clarinetto e fisarmonica insieme, dalla quinta battuta un ottavino; una tromba che si lamenta alla fine di due frasi, due trombettate e un'oca di clarinetto. 120 battiti al minuto (**uno ogni 10 tick**), 160 tick esatti: ricomincia senza stacco. |
| `elio` (1,19 s) | `balloon_inflate` (BAL), `7723`, `(breath in)_03`, `Ehem_02` (ALB) | Il palloncino alla bocca che soffia e fischia, un respiro, e a **0,72 s** una vocina che si schiarisce la gola: "ehem!", a 1,95. |
| `orco` (1,84 s) | `221516` 0,18 s | Un rutto vero a 0,66, con una copia un'ottava sotto. |
| `pappagallo1` (1,09 s) | `56513` 23,96 s | Un'ara giacinto: due versi (0,03 e **0,53 s**) con il silenzio in mezzo accorciato e il fruscio tolto. |
| `pappagallo2` (0,77 s) | `56552` 10,74 s | Un cenerino: fischio, verso (**0,17 s**) e cinguettio. |
| `tentazione` (1,91 s) | `13203`, `snareNew_roll_fff1`, `snareNew_hit_fff1`, `cymbal_crash1_ff3`, `timpani_2_hit_ff2` (VS1), `7TbnEns_*`, `SHTrumpet_sus_*`, `Tuba3_sfz_A#0` (VS2), un colpo sordo (NEN), `cannon_01` (RDB) | "Signore e signori...": un rullo di tamburo che cresce, "ta-" a **0,85 s** e "DAAA!" a **1,00 s**, in si bemolle. |
| `tentazione_fine` (1,01 s) | `72159` 0,23 s, `7723` 0,32 s, `234197` 6,90 s | Un palloncino scappa di mano: la pernacchia del collo, poi il fischio che sale e scende tre volte come se girasse per la stanza, sempre più lontano. |
| `partenza` (2,37 s) | `103998`, `Cajon_hit1_f_rr1` (VCS), `body_hits` (DKB), `68034` 3,96 s, `151212` | I tre colpi del teatro sulle assi del palco, a **0,00**, **0,45** e **0,90 s** (nocche su un tavolo a 0,66 con un cajón sotto); nel silenzio qualcuno tossisce in fondo alla sala a 1,42 s. |
| `fine` (4,43 s) | `7TbnEns_*`, `SHTrumpet_sus_*`, `Tuba3_sfz_A#0` (VS2), `snareNew_hit_fff1`, `cymbal_crash1_ff3`, `timpani_2_hit_ff2`, `glock_medium_C6_01` (VS1), un colpo sordo (NEN), `cannon_01` (RDB), `376006` 12,9 s, `262974` 2,9 s, `333405`, `attention-whistle` (OM1) | La banda sale (0,00-0,45 s), l'accordo finale a **0,60 s** in si bemolle, e il teatro che ride e applaude da 1 s. |
| `conto_tic` (0,33 s), `conto_toc` (0,34 s) | `Claves1_Hit_v3_rr1`, `Claves2_Hit_v3_rr1`, `wood_click_f_rr1`, `_rr2` (VCS) | Le bacchette del batterista che dà il tempo: gli stessi file di *Canta e cammina*. |
| `tappa` (1,28 s) | `7TbnEns_stac_*`, `7TbnEns_sus_*`, `SHTrumpet_sus_*` (VS2), `snareNew_hit_fff1`, `cymbal_crash1_ff3`, `timpani_3_hit_fff4`, `glock_medium_C6_01` (VS1) | "Taa, ta-ta, TAAA" in re maggiore, l'accordo lungo a **0,43 s**: lo stesso file di *Catena*. |
| `vittoria` (5,99 s) | `7TbnEns_*`, `SHTrumpet_sus_*`, `Tuba3_sfz_A#0`, `cymbal_crash2_f2` (VS2), `timpani_*`, `snareNew_*`, `cymbal_crash1_ff3` (VS1), `03 - Strong cheering - I` (GQC), `applause` (LZA) | La fanfara: si bemolle, mi bemolle, fa e il si bemolle lungo a **1,48 s**, poi il pubblico: lo stesso file di *Catena*. |

## L'orecchio che riconosce le risate

Non è un suono, ma viene da registrazioni di altri: i crediti completi stanno in `src/main/resources/chiride/CREDITI.txt` (anche dentro il jar).

- **La rete grande** (`src/main/resources/chiride/orecchio.bin`) è **YAMNet** di Google, addestrata su AudioSet: https://github.com/tensorflow/models/tree/master/research/audioset/yamnet, licenza **Apache 2.0** (testo in `src/main/resources/META-INF/LICENSE-YAMNet.txt`). Modificata: pesi arrotondati a un byte l'uno, codice riscritto in Java.
- **Le cinque reti piccole** (`src/main/resources/chiride/riso.bin`), che guardano un secondo e mezzo di voce e dicono «sta ridendo», sono state calcolate per questa mod su circa 9.000 registrazioni libere, che **non** sono nella mod: VocalSound (CC BY-SA 4.0), YODAS (video di YouTube con licenza CC BY 3.0, 239 video in italiano), FSD50K/Freesound (CC BY 4.0, CC BY 3.0 e CC0), LibriSpeech, Multilingual LibriSpeech e VocalSet (CC BY 4.0). Per via di VocalSound anche `riso.bin` ha la licenza **CC BY-SA 4.0**.
