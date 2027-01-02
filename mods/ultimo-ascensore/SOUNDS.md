# Suoni di Ultimo Ascensore

Tutti i 152 file dei suoni (55 eventi) partono da **registrazioni vere** di librerie gratuite: OpenGameArt e Freesound (le copie dei suoni di Freesound raccolte nel dataset FSD50K). Ogni fonte usata ha licenza **CC0 1.0**. Le registrazioni sono state tagliate, cambiate di tono e di velocità, filtrate e sovrapposte: nessun suono è sintetizzato. Le tre musiche (`musichetta` e `musichetta_rotta`, `carillon`, `vittoria`) sono brani pubblicati CC0 dai loro autori (carillon e vittoria nascono da un MIDI, con strumenti virtuali scelti da loro). Nessun evento usa i suoni di Minecraft. Qualche fonte era già lavorata dal suo autore (riverbero, rallentamento, più strati: per esempio «Big impact.wav», «Metal Boom», «monster-laugh», «Dino Hiss Dragon Roar»); noi siamo partiti da lì.

Preparazione comune: mono, 44,1 kHz, OGG Vorbis q5. Ogni file che non è un giro ha un passa-alto a 36 Hz, parte subito, finisce con una dissolvenza breve e ha il picco a circa -1 dB; le varianti di un evento hanno lo stesso volume percepito (le più deboli sono alzate con un limitatore), quindi qualche variante più densa ha il picco un po' più basso. Gli otto **giri** (`motore`, `musichetta`, `battito`, `aria_albergo`, `aria_ospedale`, `aria_pietra`, `aria_carne`, `aria_hall`) si ripetono senza stacco: la fine è sfumata dentro l'inizio e le giunture sono state misurate (la musica si ripete com'è, dal suo autore). Anche i giri hanno il picco a -1 dB: nel `sounds.json` vanno tenuti bassi (circa 0,2-0,4).

L'audio non è stato ascoltato (nel sandbox non si sente): è stato controllato con gli spettrogrammi di tutti i file, le misure di durata, picco, volume e giunture, e un riconoscitore automatico (YAMNet e CLAP).

## Crediti obbligatori

Nessuno: la licenza CC0 non chiede crediti. Li scriviamo lo stesso, per intero, qui sotto. I suoni di Freesound sono stati presi dal dataset **FSD50K** (Eduardo Fonseca, Xavier Favory, Jordi Pons, Frederic Font, Xavier Serra, «FSD50K: an Open Dataset of Human-Labeled Sound Events», https://zenodo.org/record/4060432; la raccolta è CC-BY 4.0, ogni suono ha la licenza di chi l'ha caricato: qui solo CC0).

Licenze controllate: per OpenGameArt sulla pagina di ogni contenuto; per Freesound nei metadati del dataset (tutti i 160 suoni) e, per 58, anche sulla pagina del suono (tutte CC0). Per le altre 102 vale il dataset: a un certo punto il sito ha cominciato a rifiutare la lettura automatica, e non l'abbiamo aggirato. I due campioni d'orchestra di Versilian Studios sono CC0 anche sul sito di chi li fa (https://versilian-studios.com/vsco-community/).

## Fonti: OpenGameArt

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| RDW | 100 CC0 metal and wood SFX | rubberduck | CC0 1.0 | https://opengameart.org/content/100-cc0-metal-and-wood-sfx |
| RDM | 25 CC0 mud sfx | rubberduck | CC0 1.0 | https://opengameart.org/content/25-cc0-mud-sfx |
| AUR | 4 Music Box Tracks | Aureolus_Omicron | CC0 1.0 | https://opengameart.org/content/4-music-box-tracks |
| RDS | 40 CC0 water / splash / slime SFX (in parte melma vera) | rubberduck | CC0 1.0 | https://opengameart.org/content/40-cc0-water-splash-slime-sfx |
| QTW | 40 wet towel club/pound/hit/attack sounds (asciugamano bagnato sulla schiena; la pagina dice CC0 e di ignorare il testo dentro l'archivio) | qubodup | CC0 1.0 | https://opengameart.org/content/40-wet-towel-clubpoundhitattack-sounds |
| LON | Airvent Loop | Longor | CC0 1.0 | https://opengameart.org/content/airvent-loop |
| KRE | AMB Morning Sounds (Perfect Loop) | Kresiek The Furry | CC0 1.0 | https://opengameart.org/content/amb-morning-sounds-perfect-loop |
| ISA | Ambient Bird Sounds | isaiah658 | CC0 1.0 | https://opengameart.org/content/ambient-bird-sounds |
| EXP | Applause in a large hall or church | eXpl0it3r | CC0 1.0 | https://opengameart.org/content/applause-in-a-large-hall-or-church |
| BAT | Bat Screeches (da «fruit_bats3.wav» di polymorpheva, CC0 (https://freesound.org/s/104205/), senza il rumore di fondo) | AntumDeluge | CC0 1.0 | https://opengameart.org/content/bat-screeches |
| BEA | Bear Growls (orsi registrati dall'U.S. Fish & Wildlife Service (pubblico dominio)) | AntumDeluge | CC0 1.0 | https://opengameart.org/content/bear-growls |
| DTR | Big scary troll sounds | Darsycho | CC0 1.0 | https://opengameart.org/content/big-scary-troll-sounds |
| MIK | Breathing Tired | mikeask | CC0 1.0 | https://opengameart.org/content/breathing-tired |
| TRZ | CC0 Deep Monster Roar | trazzz123 | CC0 1.0 | https://opengameart.org/content/cc0-deep-monster-roar |
| COU | Door Lock Sounds | Cough-E | CC0 1.0 | https://opengameart.org/content/door-lock-sounds |
| NVL | Evil Cackle Laugh 1 (attrice vocale AuraVoice) | Nocturnal_Vanguard | CC0 1.0 | https://opengameart.org/content/evil-cackle-laugh-1 |
| NVS | Evil Screech 1 (attrice vocale AuraVoice) | Nocturnal_Vanguard | CC0 1.0 | https://opengameart.org/content/evil-screech-1 |
| WUX | Female high-pitched scream SFX | WuxiaScrub | CC0 1.0 | https://opengameart.org/content/female-high-pitched-scream-sfx |
| NVF | Female Scream 1 (attrice vocale AuraVoice) | Nocturnal_Vanguard | CC0 1.0 | https://opengameart.org/content/female-scream-1 |
| ZAN | Fleshy Bone Break/Snap SFX | Zane Little Music | CC0 1.0 | https://opengameart.org/content/fleshy-bone-breaksnap-sfx |
| QGB | Ghost breath (il suo respiro, rallentato da lui) | qubodup | CC0 1.0 | https://opengameart.org/content/ghost-breath |
| NVH | Ghostly Humming (attrice vocale AuraVoice) | Nocturnal_Vanguard | CC0 1.0 | https://opengameart.org/content/ghostly-humming |
| SIN | growl | Sindwiller | CC0 1.0 | https://opengameart.org/content/growl |
| VIN | Horror scream1 | Vinrax | CC0 1.0 | https://opengameart.org/content/horror-scream1 |
| ELD | Monster Ripping Into Fish | Eldritch Grim | CC0 1.0 | https://opengameart.org/content/monster-ripping-into-fish |
| SNY | old elevator door | sinny | CC0 1.0 | https://opengameart.org/content/old-elevator-door |
| ADS | Scrapes | AntumDeluge | CC0 1.0 | https://opengameart.org/content/scrapes |
| CKB | SFX - Circuit breaker (interruttore generale, acceso e spento) | CleytonKauffman | CC0 1.0 | https://opengameart.org/content/sfx-circuit-breaker |
| CKM | Shop Theme (bossa nova, «elevator music» per il suo autore) | CleytonKauffman | CC0 1.0 | https://opengameart.org/content/shop-theme |
| FUP | Win Jingle (motivo di vittoria con 17 strumenti) | Fupi | CC0 1.0 | https://opengameart.org/content/win-jingle |
| DZM | Zombie moans | Darsycho | CC0 1.0 | https://opengameart.org/content/zombie-moans |
| EMO | Zombie Moans 01 - By EmoPreben | EmoPreben | CC0 1.0 | https://opengameart.org/content/zombie-moans-01-by-emopreben |

## Fonti: Freesound (dal dataset FSD50K)

La sigla è il numero del suono su Freesound.

| Sigla | Titolo originale | Autore | Licenza | Link |
|---|---|---|---|---|
| FS 10347 | 4th dimension banshee death.aif | batchku | CC0 1.0 | https://freesound.org/s/10347/ |
| FS 42978 | 3 waterdrops.wav | jaava73 | CC0 1.0 | https://freesound.org/s/42978/ |
| FS 53759 | rujido 3.wav | pepingrillin | CC0 1.0 | https://freesound.org/s/53759/ |
| FS 55246 | c02 bubbles edit.wav | jasonmchl | CC0 1.0 | https://freesound.org/s/55246/ |
| FS 73257 | Ship groans in harbour.wav | jakobhandersen | CC0 1.0 | https://freesound.org/s/73257/ |
| FS 81193 | metallicscratching.wav | payattention | CC0 1.0 | https://freesound.org/s/81193/ |
| FS 96521 | reception bell1.mp3 | kleinhirn2000 | CC0 1.0 | https://freesound.org/s/96521/ |
| FS 104003 | Wood_Metal_Chain_Smash_Hall.aif | RutgerMuller | CC0 1.0 | https://freesound.org/s/104003/ |
| FS 104008 | Wood_Scraping_Close_1.aif | RutgerMuller | CC0 1.0 | https://freesound.org/s/104008/ |
| FS 104094 | Wooden Door Squeaking Short 4.aif | RutgerMuller | CC0 1.0 | https://freesound.org/s/104094/ |
| FS 104096 | Wooden Door Squeaking Opened Slowly 3.aif | RutgerMuller | CC0 1.0 | https://freesound.org/s/104096/ |
| FS 104367 | Squeaking Metal Closet Door in Basement 1.aif | RutgerMuller | CC0 1.0 | https://freesound.org/s/104367/ |
| FS 112557 | Frightened Breathing.aiff | nickrave | CC0 1.0 | https://freesound.org/s/112557/ |
| FS 113173 | wind_howling_01.wav | Fasolt | CC0 1.0 | https://freesound.org/s/113173/ |
| FS 113175 | wind_howling_03.wav | Fasolt | CC0 1.0 | https://freesound.org/s/113175/ |
| FS 113176 | wind_howling_04.wav | Fasolt | CC0 1.0 | https://freesound.org/s/113176/ |
| FS 117620 | Lift running - doors close and open.wav | soundmary | CC0 1.0 | https://freesound.org/s/117620/ |
| FS 118795 | 4_Knife_Slash_D.wav | lmbubec | CC0 1.0 | https://freesound.org/s/118795/ |
| FS 119506 | Nasty Violin 5.wav | ingudios | CC0 1.0 | https://freesound.org/s/119506/ |
| FS 119507 | Nasty Violin 6.wav | ingudios | CC0 1.0 | https://freesound.org/s/119507/ |
| FS 127555 | Leather.wav | romulofs | CC0 1.0 | https://freesound.org/s/127555/ |
| FS 128316 | Yogamat.10.wav | Plexant | CC0 1.0 | https://freesound.org/s/128316/ |
| FS 128331 | Yogamat.7.wav | Plexant | CC0 1.0 | https://freesound.org/s/128331/ |
| FS 148763 | piano_string_hit_short 1 | Daphne_in_Wonderland | CC0 1.0 | https://freesound.org/s/148763/ |
| FS 148972 | Squelch_4.wav | Adam_N (oggi «deleted_user_2104797») | CC0 1.0 | https://freesound.org/s/148972/ |
| FS 149966 | Muffled Distant Explosion | NenadSimic | CC0 1.0 | https://freesound.org/s/149966/ |
| FS 155896 | ElevatorDoor.wav | tiptoe84 | CC0 1.0 | https://freesound.org/s/155896/ |
| FS 159645 | CHAIR,_WOODEN_SQUEAKS2.wav | rightpurdy | CC0 1.0 | https://freesound.org/s/159645/ |
| FS 160828 | Bone slowly being broken.wav | animationIsaac | CC0 1.0 | https://freesound.org/s/160828/ |
| FS 163383 | Heavy Breathing | Under7dude | CC0 1.0 | https://freesound.org/s/163383/ |
| FS 180005 | Shocked gasp.wav | GentlemanWalrus | CC0 1.0 | https://freesound.org/s/180005/ |
| FS 182328 | gen_off.wav | simplen00b | CC0 1.0 | https://freesound.org/s/182328/ |
| FS 185830 | Squeaky squeeze | LloydEvans09 | CC0 1.0 | https://freesound.org/s/185830/ |
| FS 187313 | NYC_Subway train, screeching to a halt.aif | carroll27 | CC0 1.0 | https://freesound.org/s/187313/ |
| FS 188204 | Wooden chair, slide scrape on wood floor.wav | SpliceSound | CC0 1.0 | https://freesound.org/s/188204/ |
| FS 193816 | Four_Voices_Whispering_3_wEcho.wav | geoneo0 | CC0 1.0 | https://freesound.org/s/193816/ |
| FS 193817 | Four_Voices_Whispering_2_wEcho.wav | geoneo0 | CC0 1.0 | https://freesound.org/s/193817/ |
| FS 194365 | Door knocking (Angry).wav | Macif | CC0 1.0 | https://freesound.org/s/194365/ |
| FS 196718 | SZ_Zombies_04.wav | PaulMorek | CC0 1.0 | https://freesound.org/s/196718/ |
| FS 198776 | WTFSOUND.wav | Edyl | CC0 1.0 | https://freesound.org/s/198776/ |
| FS 202072 | härg9.0.wav | harleto | CC0 1.0 | https://freesound.org/s/202072/ |
| FS 203230 | child giggle | RaspberryTickle | CC0 1.0 | https://freesound.org/s/203230/ |
| FS 208032 | Chihuahuas Fight/Growl | Mewsel | CC0 1.0 | https://freesound.org/s/208032/ |
| FS 209772 | Metal Boom | Johnnyfarmer | CC0 1.0 | https://freesound.org/s/209772/ |
| FS 214232 | Cell door 4.aiff | kd_jack | CC0 1.0 | https://freesound.org/s/214232/ |
| FS 216010 | Waiting for the Elevator.wav | brainwaves8 | CC0 1.0 | https://freesound.org/s/216010/ |
| FS 219303 | running on metal.wav | laurenmartin236 | CC0 1.0 | https://freesound.org/s/219303/ |
| FS 219488 | Extractor Fan 02.wav | JarredGibb | CC0 1.0 | https://freesound.org/s/219488/ |
| FS 220646 | grito_mujer4.wav | ritola27 | CC0 1.0 | https://freesound.org/s/220646/ |
| FS 222589 | MAN SCREAM | queen_westeros | CC0 1.0 | https://freesound.org/s/222589/ |
| FS 233501 | Tanger_elevator_opendoor.wav | ggc9 | CC0 1.0 | https://freesound.org/s/233501/ |
| FS 234235 | Small Bones Breaking.wav | ProductionNow | CC0 1.0 | https://freesound.org/s/234235/ |
| FS 234237 | Eating Juicy Meat.wav | ProductionNow | CC0 1.0 | https://freesound.org/s/234237/ |
| FS 235459 | Gong_Hits_slow.wav | jcdecha | CC0 1.0 | https://freesound.org/s/235459/ |
| FS 235595 | Girl_Two_Screams.wav | tcrocker68 | CC0 1.0 | https://freesound.org/s/235595/ |
| FS 242909 | relieved sigh.wav | Reitanna | CC0 1.0 | https://freesound.org/s/242909/ |
| FS 249322 | biting an apple.wav | blukotek | CC0 1.0 | https://freesound.org/s/249322/ |
| FS 249791 | Scream.wav | FngerSounds | CC0 1.0 | https://freesound.org/s/249791/ |
| FS 249811 | Crunching Bones.wav | spookymodem | CC0 1.0 | https://freesound.org/s/249811/ |
| FS 249931 | pressing a light toggle switch | hintringer (oggi launemax) | CC0 1.0 | https://freesound.org/s/249931/ |
| FS 250539 | Door pounding - increasing intensity | jhumbucker | CC0 1.0 | https://freesound.org/s/250539/ |
| FS 251424 | pukanie3.wav | colo777 | CC0 1.0 | https://freesound.org/s/251424/ |
| FS 257691 | SCREAM.wav | vmgraw | CC0 1.0 | https://freesound.org/s/257691/ |
| FS 257898 | elevator door close 2 | Yoyodaman234 | CC0 1.0 | https://freesound.org/s/257898/ |
| FS 257899 | elevator door close 1a | Yoyodaman234 | CC0 1.0 | https://freesound.org/s/257899/ |
| FS 257904 | elevator door close 2b | Yoyodaman234 | CC0 1.0 | https://freesound.org/s/257904/ |
| FS 259499 | TWO_tones_Water_Drops_clean.wav | Spring_Tide | CC0 1.0 | https://freesound.org/s/259499/ |
| FS 262510 | Gym Lights Powering Up | OBXJohn | CC0 1.0 | https://freesound.org/s/262510/ |
| FS 263619 | metal on concrete | zaneclampett | CC0 1.0 | https://freesound.org/s/263619/ |
| FS 263708 | clown laugh | scotcampbell | CC0 1.0 | https://freesound.org/s/263708/ |
| FS 264377 | small crowd cheering | HowardV | CC0 1.0 | https://freesound.org/s/264377/ |
| FS 266190 | ripping cloth.wav | cognito perceptu | CC0 1.0 | https://freesound.org/s/266190/ |
| FS 268126 | hard door banging | vate | CC0 1.0 | https://freesound.org/s/268126/ |
| FS 268869 | Male breathing | Iwiploppenisse | CC0 1.0 | https://freesound.org/s/268869/ |
| FS 271375 | Rummaging Through Wooden Toys v2 - tight micing.wav | rodincoil | CC0 1.0 | https://freesound.org/s/271375/ |
| FS 278985 | trapped fly.wav | cognito perceptu | CC0 1.0 | https://freesound.org/s/278985/ |
| FS 316797 | Ghostly Whispers | dimbark1 | CC0 1.0 | https://freesound.org/s/316797/ |
| FS 319705 | escalator door opening | voho | CC0 1.0 | https://freesound.org/s/319705/ |
| FS 320345 | Dino Hiss Dragon Roar | syrvive | CC0 1.0 | https://freesound.org/s/320345/ |
| FS 320474 | cleaning ends | voho | CC0 1.0 | https://freesound.org/s/320474/ |
| FS 326743 | Beast Roar from raw to finish.wav | cylon8472 | CC0 1.0 | https://freesound.org/s/326743/ |
| FS 326986 | heating system | Bastard Fish | CC0 1.0 | https://freesound.org/s/326986/ |
| FS 330247 | Rubber squeeze 8.wav | Adam_N (oggi «deleted_user_2104797») | CC0 1.0 | https://freesound.org/s/330247/ |
| FS 332661 | big thud.wav | Reitanna | CC0 1.0 | https://freesound.org/s/332661/ |
| FS 332667 | big thud3.wav | Reitanna | CC0 1.0 | https://freesound.org/s/332667/ |
| FS 332668 | big thud2.wav | Reitanna | CC0 1.0 | https://freesound.org/s/332668/ |
| FS 332724 | Howler Monkeys - short clip.wav | sethlind | CC0 1.0 | https://freesound.org/s/332724/ |
| FS 332726 | screaming monkey or bird.wav | sethlind | CC0 1.0 | https://freesound.org/s/332726/ |
| FS 334061 | satisfiedSigh.wav | garynoden | CC0 1.0 | https://freesound.org/s/334061/ |
| FS 336402 | Girl insane laugh (Yandere).mp3 | mitsumangas | CC0 1.0 | https://freesound.org/s/336402/ |
| FS 336608 | music box - wind up 01.wav | Anthousai | CC0 1.0 | https://freesound.org/s/336608/ |
| FS 337164 | monster-laugh | newagesoup | CC0 1.0 | https://freesound.org/s/337164/ |
| FS 340494 | Steel_Sheet_Hitting.wav | mickyman5000 | CC0 1.0 | https://freesound.org/s/340494/ |
| FS 340496 | Metallic_Barrel_Hits_Various.wav | mickyman5000 | CC0 1.0 | https://freesound.org/s/340496/ |
| FS 340504 | Light_Metal_Rattle_Long.wav | mickyman5000 | CC0 1.0 | https://freesound.org/s/340504/ |
| FS 340534 | Metallic_Chain_Dropping_Onto_Wood.wav | mickyman5000 | CC0 1.0 | https://freesound.org/s/340534/ |
| FS 340608 | Steel_Disk_Scraping_Concrete_2.wav | mickyman5000 | CC0 1.0 | https://freesound.org/s/340608/ |
| FS 340940 | screech.wav | Chesshunter | CC0 1.0 | https://freesound.org/s/340940/ |
| FS 341178 | Growling Beast | pnthr | CC0 1.0 | https://freesound.org/s/341178/ |
| FS 341609 | Electricity 1 | PureAudioNinja | CC0 1.0 | https://freesound.org/s/341609/ |
| FS 341612 | Electricity 4 | PureAudioNinja | CC0 1.0 | https://freesound.org/s/341612/ |
| FS 343878 | big gasp.wav | Reitanna | CC0 1.0 | https://freesound.org/s/343878/ |
| FS 343879 | big scream, big gasp.wav | Reitanna | CC0 1.0 | https://freesound.org/s/343879/ |
| FS 343920 | running pant.wav | Reitanna | CC0 1.0 | https://freesound.org/s/343920/ |
| FS 344028 | cracky ah.wav | Reitanna | CC0 1.0 | https://freesound.org/s/344028/ |
| FS 347912 | scary laughing sound effect 2 Rea.wav | reasanka | CC0 1.0 | https://freesound.org/s/347912/ |
| FS 348084 | Slice09.wav | kingsrow | CC0 1.0 | https://freesound.org/s/348084/ |
| FS 348142 | Witch's Laugh.wav | NikoMyth | CC0 1.0 | https://freesound.org/s/348142/ |
| FS 361414 | 160928_0049 wind.wav | toiletrolltube | CC0 1.0 | https://freesound.org/s/361414/ |
| FS 362330 | Evil Laugh | balloonhead | CC0 1.0 | https://freesound.org/s/362330/ |
| FS 362431 | basement Pravdi st. 24 160928_0260.wav | AlexanderChe | CC0 1.0 | https://freesound.org/s/362431/ |
| FS 362443 | electrified crickets | aerror | CC0 1.0 | https://freesound.org/s/362443/ |
| FS 364682 | Rattling door | alegemaate | CC0 1.0 | https://freesound.org/s/364682/ |
| FS 367438 | freno tren.wav | lluiset7 | CC0 1.0 | https://freesound.org/s/367438/ |
| FS 372537 | Dog Shih Tzu Growling 03.wav | Glitchedtones | CC0 1.0 | https://freesound.org/s/372537/ |
| FS 372595 | More Buzzing.aiff | simongray | CC0 1.0 | https://freesound.org/s/372595/ |
| FS 373919 | Timpani - A#2 (Timpani2_Hit_v4_rr1_Sum.wav) | Samulis (Versilian Studios, VSCO 2 Community Edition) | CC0 1.0 | https://freesound.org/s/373919/ |
| FS 375497 | Cymbals (crash_hit_fff_loose_2.wav) | Samulis (Versilian Studios, VSCO 2 Community Edition) | CC0 1.0 | https://freesound.org/s/375497/ |
| FS 377337 | Zombie Breathing Groan | xSylviaMoonx | CC0 1.0 | https://freesound.org/s/377337/ |
| FS 377737 | Female groaning creepy | BlueSiren | CC0 1.0 | https://freesound.org/s/377737/ |
| FS 378558 | Asoada impact low tube.wav | CawawaC | CC0 1.0 | https://freesound.org/s/378558/ |
| FS 382258 | Cracks & Crunches -of Celery.wav | GJOS | CC0 1.0 | https://freesound.org/s/382258/ |
| FS 386172 | Chain pulley 750kg - Pulled up 1 short | ldezem | CC0 1.0 | https://freesound.org/s/386172/ |
| FS 386213 | Steel - Chain drop | ldezem | CC0 1.0 | https://freesound.org/s/386213/ |
| FS 386404 | Tool-case - Big Tool-case close | ldezem | CC0 1.0 | https://freesound.org/s/386404/ |
| FS 387904 | sfx_water_drops.wav | bajko | CC0 1.0 | https://freesound.org/s/387904/ |
| FS 390858 | RockScrape03.wav | nickyg11p | CC0 1.0 | https://freesound.org/s/390858/ |
| FS 394673 | Scary old rusty gate squeaking | ihitokage | CC0 1.0 | https://freesound.org/s/394673/ |
| FS 395736 | Terror scream: grito de terror caro 2.wav | Splushionsindasky | CC0 1.0 | https://freesound.org/s/395736/ |
| FS 396240 | Welding_Electric Sparks.wav | weaveofkev | CC0 1.0 | https://freesound.org/s/396240/ |
| FS 398490 | writing - chalk - left to right 01.wav | Anthousai | CC0 1.0 | https://freesound.org/s/398490/ |
| FS 398491 | writing - chalk - center 01.wav | Anthousai | CC0 1.0 | https://freesound.org/s/398491/ |
| FS 398820 | fan 01.wav | Anthousai | CC0 1.0 | https://freesound.org/s/398820/ |
| FS 399449 | cemeterygate16.aif | celadon_noise | CC0 1.0 | https://freesound.org/s/399449/ |
| FS 399453 | cemeterygate3.aif | celadon_noise | CC0 1.0 | https://freesound.org/s/399453/ |
| FS 400182 | Girl Screaming_04.wav | tomattka | CC0 1.0 | https://freesound.org/s/400182/ |
| FS 400575 | MèoQuạu.wav | SieuAmThanh | CC0 1.0 | https://freesound.org/s/400575/ |
| FS 400997 | Deep Thumps.wav | eardeer | CC0 1.0 | https://freesound.org/s/400997/ |
| FS 401041 | GateShutThumps.wav | eardeer | CC0 1.0 | https://freesound.org/s/401041/ |
| FS 401198 | GettingCloserThumps.wav | eardeer | CC0 1.0 | https://freesound.org/s/401198/ |
| FS 401333 | Man gasp of breath | ckvoiceover | CC0 1.0 | https://freesound.org/s/401333/ |
| FS 403057 | hooray.wav | Vesperia94 | CC0 1.0 | https://freesound.org/s/403057/ |
| FS 403642 | Wood_Bones_Break_Quick_Dry - 04.wav | LamaMakesMusic | CC0 1.0 | https://freesound.org/s/403642/ |
| FS 405112 | WoodType_1_Footstep_LeatherBoot.wav | monte32 | CC0 1.0 | https://freesound.org/s/405112/ |
| FS 406197 | door metal big heavy close kinda slam thud echo offmic.wav | kyles | CC0 1.0 | https://freesound.org/s/406197/ |
| FS 406270 | hit - wooden 04.wav | Anthousai | CC0 1.0 | https://freesound.org/s/406270/ |
| FS 406271 | hit - wooden 03.wav | Anthousai | CC0 1.0 | https://freesound.org/s/406271/ |
| FS 406274 | hit - wooden 08.wav | Anthousai | CC0 1.0 | https://freesound.org/s/406274/ |
| FS 406275 | hit - wooden 07.wav | Anthousai | CC0 1.0 | https://freesound.org/s/406275/ |
| FS 406276 | hit - wooden 06.wav | Anthousai | CC0 1.0 | https://freesound.org/s/406276/ |
| FS 406278 | hit - wooden 09.wav | Anthousai | CC0 1.0 | https://freesound.org/s/406278/ |
| FS 410369 | Eerie Wind | BenjaminNelan | CC0 1.0 | https://freesound.org/s/410369/ |
| FS 413826 | Chicken Scream - Roar | Henlord | CC0 1.0 | https://freesound.org/s/413826/ |
| FS 414693 | Evil Exhale | Mafon2 | CC0 1.0 | https://freesound.org/s/414693/ |
| FS 422639 | SFX Event: Door Bang Two | trullilulli | CC0 1.0 | https://freesound.org/s/422639/ |
| FS 426267 | nails tapping of hard surface.m4a | Clurky | CC0 1.0 | https://freesound.org/s/426267/ |
| FS 430977 | Big impact.wav | AudioPapkin | CC0 1.0 | https://freesound.org/s/430977/ |
| FS 431535 | ACRYLIC NAILS TAPPING-St.R.wav | AnnaFalzzzz | CC0 1.0 | https://freesound.org/s/431535/ |
| FS 433735 | TiffanyMarzVO_Shrieker_Screeching_Screaming_Nazgul_Demon_Voice.wav | Voices_Of_Marz | CC0 1.0 | https://freesound.org/s/433735/ |
| FS 434344 | Buzzing old fridge | draftcraft | CC0 1.0 | https://freesound.org/s/434344/ |

## File per file

### Ascensore

| File | Da (titolo o file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `ding` (1,24 s) | «reception bell1.mp3» (FS 96521), «Waiting for the Elevator.wav» (FS 216010) | Campanello vero di un ascensore con sopra il colpo di un campanello da reception, abbassato di 2,5 semitoni per avere la stessa nota. |
| `porte_apri` (1,78 s) | «Tanger_elevator_opendoor.wav» (FS 233501), `old_elevator_door.mp3` (SNY), «escalator door opening» (FS 319705), «elevator door close 2» (FS 257898), «elevator door close 2b» (FS 257904) | Due porte d'ascensore che si aprono, con sotto la vecchia porta di un altro ascensore che scorre, uno scatto all'inizio e il colpo d'arrivo alla fine; livello reso costante, bassi alzati. |
| `porte_chiudi` (1,72 s) | «ElevatorDoor.wav» (FS 155896), `old_elevator_door.mp3` (SNY) | Vecchia porta di un ascensore che scorre, con sopra quella di un altro ascensore che si chiude; livello reso costante, bassi alzati. |
| `porte_tonfo1` (0,89 s) | `old_elevator_door.mp3` (SNY), «ElevatorDoor.wav» (FS 155896) | Colpo finale della vecchia porta di un ascensore, con sopra quello di un ascensore moderno; coda accorciata. |
| `porte_tonfo2` (0,77 s) | «elevator door close 1a» (FS 257899), «Cell door 4.aiff» (FS 214232), «GateShutThumps.wav» (FS 401041) | Colpo delle porte di un ascensore, con sotto la porta di una cella abbassata di 3 semitoni e un tonfo grave; coda accorciata. |
| `leva1` (0,79 s) | «Chain pulley 750kg - Pulled up 1 short» (FS 386172), «Tool-case - Big Tool-case close» (FS 386404), «Steel_Sheet_Hitting.wav» (FS 340494) | Scatti della catena di un paranco, poi il colpo di una grossa cassetta di metallo che si chiude e di una lamiera, abbassati di 2-3 semitoni. |
| `leva2` (0,76 s) | «Cell door 4.aiff» (FS 214232), `switch on.wav` (CKB) | Chiavistello della porta di una cella e leva di un interruttore generale, un po' più gravi. |
| `motore` (giro, 7,50 s) | «Lift running - doors close and open.wav» (FS 117620), «Light_Metal_Rattle_Long.wav» (FS 340504) | Ascensore vero in movimento (tratto regolare), con sotto il tremolio leggero di una lamiera; cucito in un giro continuo. |
| `partenza` (1,20 s) | «cemeterygate16.aif» (FS 399449), «Extractor Fan 02.wav» (FS 219488), «Lift running - doors close and open.wav» (FS 117620) | Colpo di un cancello di ferro e avvio di una ventola che prende giri, su un ascensore vero che parte. |
| `frenata` (1,50 s) | «freno tren.wav» (FS 367438), «NYC_Subway train, screeching to a halt.aif» (FS 187313), «elevator door close 2» (FS 257898) | Freni di un treno e di una metropolitana, abbassati, e il colpo finale della cabina che si ferma. |
| `cigolio1` (2,67 s) | «cemeterygate3.aif» (FS 399453) | Cancello di ferro di un cimitero, rallentato e abbassato di 5 semitoni. |
| `cigolio2` (2,40 s) | «Ship groans in harbour.wav» (FS 73257) | Nave che geme in un porto, abbassata di 3 semitoni, rumore di fondo tolto. |
| `cigolio3` (2,31 s) | «Scary old rusty gate squeaking» (FS 394673) | Cancello arrugginito, abbassato di 3 semitoni. |
| `cigolio4` (2,58 s) | «Squeaking Metal Closet Door in Basement 1.aif» (FS 104367) | Porta di un armadio di ferro in cantina, abbassata di 8 semitoni. |
| `sfarfallio1` (0,40 s) | «Welding_Electric Sparks.wav» (FS 396240), «Electricity 1» (FS 341609) | Scintille di una saldatrice ad arco e ronzio elettrico che si accende e si spegne con loro. |
| `sfarfallio2` (0,72 s) | «Welding_Electric Sparks.wav» (FS 396240), «Electricity 4» (FS 341612) | Scintille di una saldatrice ad arco (altro tratto), abbassate di 2 semitoni, e ronzio elettrico che le segue. |
| `sfarfallio3` (0,90 s) | «Welding_Electric Sparks.wav» (FS 396240), «Electricity 1» (FS 341609) | Scintille di una saldatrice ad arco (altro tratto), alzate di 1 semitono, e ronzio elettrico che le segue. |
| `luce_spenta1` (0,34 s) | `switch off.wav` (CKB), «GettingCloserThumps.wav» (FS 401198) | Interruttore generale che scatta su «spento», abbassato di 2 semitoni, con sotto un tonfo. |
| `luce_spenta2` (0,44 s) | «pressing a light toggle switch» (FS 249931), «Tool-case - Big Tool-case close» (FS 386404) | Scatto di un interruttore con sotto il colpo sordo di una cassetta di metallo. |
| `corrente_giu` (2,86 s) | «gen_off.wav» (FS 182328), «cleaning ends» (FS 320474), «Gym Lights Powering Up» (FS 262510) | Generatore e aspirapolvere che si spengono, rallentati sempre di più, con il colpo di un grande interruttore all'inizio. |
| `musichetta` (giro, 88,00 s) | `Buy Something!.ogg` (CKM) | Versione normale dell'autore, mono, con bassi e acuti tolti come da un altoparlante d'ascensore e un filo di cabina; il giro comincia dalla prima nota dell'ottavo secondo. |
| `musichetta_rotta` (21,22 s) | `Buy Something!.ogg` (CKM) | La stessa musichetta con la velocità che cala e ondeggia come un nastro rovinato, più bassa di 4-9 semitoni; alla fine si ferma. |
| `tetto1` (1,39 s) | «running on metal.wav» (FS 219303), «Steel_Sheet_Hitting.wav» (FS 340494) | Salto pesante su una pedana di metallo, abbassato di 4 semitoni, con il colpo di una lamiera. |
| `tetto2` (1,23 s) | «running on metal.wav» (FS 219303), «Steel_Sheet_Hitting.wav» (FS 340494) | Due passi pesanti su una pedana di metallo, rallentati e abbassati di 5 semitoni, con sotto il colpo di una lamiera. |
| `tetto3` (1,70 s) | «Steel_Disk_Scraping_Concrete_2.wav» (FS 340608), «Metallic_Barrel_Hits_Various.wav» (FS 340496), «running on metal.wav» (FS 219303) | Qualcosa di pesante che si trascina su una lamiera e batte: disco di ferro sul cemento, colpi su un barile di metallo e passi su una pedana di metallo, abbassati di 5-7 semitoni. |

### Ambienti

| File | Da (titolo o file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `aria_albergo` (giro, 40,00 s) | «fan 01.wav» (FS 398820), `airvent-large-loop.wav` (LON), «Eerie Wind» (FS 410369), «wind_howling_01.wav» (FS 113173), «Wooden Door Squeaking Opened Slowly 3.aif» (FS 104096), «Wooden Door Squeaking Short 4.aif» (FS 104094) | Ventilazione bassa e aria di un condotto rallentate molto, vento lontano in una stanza, due scricchiolii di porta lontani; cucito in un giro continuo. |
| `aria_ospedale` (giro, 30,00 s) | «heating system» (FS 326986), «basement Pravdi st. 24 160928_0260.wav» (FS 362431), «Electricity 1» (FS 341609), «Buzzing old fridge» (FS 434344) | Impianto di riscaldamento di una casa e aria della ventilazione di uno scantinato, con un filo di ronzio elettrico e di frigorifero; cucito in un giro continuo. |
| `aria_pietra` (giro, 45,00 s) | «wind_howling_01.wav» (FS 113173), «wind_howling_03.wav» (FS 113175), «wind_howling_04.wav» (FS 113176), «160928_0049 wind.wav» (FS 361414), «TWO_tones_Water_Drops_clean.wav» (FS 259499), «sfx_water_drops.wav» (FS 387904), «3 waterdrops.wav» (FS 42978) | Vento che ulula in un palazzo abbandonato, abbassato di 3 semitoni, e gocce d'acqua vere con il riverbero di una grotta; cucito in un giro continuo. |
| `aria_carne` (giro, 30,00 s) | «c02 bubbles edit.wav» (FS 55246), «Male breathing» (FS 268869), «wind_howling_03.wav» (FS 113175), «big thud3.wav» (FS 332667), «big thud.wav» (FS 332661), `slime_03.ogg` (RDS), `slime_09.ogg` (RDS), `slime_05.ogg` (RDS), `slime_08.ogg` (RDS) | Bolle dense (ghiaccio secco in una fontanella) rallentate di oltre un'ottava, vento rallentato, respiro di un uomo abbassato, melma e un cuore fatto con tonfi veri; cucito in un giro continuo. |
| `aria_hall` (giro, 44,00 s) | `amb_morning.wav` (KRE), `birds-isaiah658_0.ogg` (ISA) | Uccellini all'aperto e, molto piano, un mattino tranquillo registrato in un altro posto; cucito in un giro continuo. |
| `battito` (giro, 6,86 s) | «big thud3.wav» (FS 332667), «big thud.wav» (FS 332661) | Cuore fatto con due tonfi veri («bum-bum») a 70 battiti al minuto, con piccole differenze fra un battito e l'altro; cucito in un giro continuo. |
| `sussurri1` (3,24 s) | «Four_Voices_Whispering_3_wEcho.wav» (FS 193816) | Bisbigli di una persona sovrapposti quattro volte dal loro autore, girati al contrario perché non si capisca nessuna parola. |
| `sussurri2` (3,36 s) | «Ghostly Whispers» (FS 316797) | Bisbigli da fantasma girati al contrario, abbassati di 2 semitoni. |
| `sussurri3` (3,46 s) | «Four_Voices_Whispering_2_wEcho.wav» (FS 193817) | Altri bisbigli sovrapposti quattro volte dal loro autore, al contrario e abbassati di 4 semitoni. |

### Persone

| File | Da (titolo o file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `affanno1` (1,57 s) | «running pant.wav» (FS 343920) | Ansimare di una ragazza, come se scappasse; due giri di fila, il secondo un filo più lento. |
| `affanno2` (1,84 s) | «Heavy Breathing» (FS 163383) | Respiro pesante di un uomo, soffi del microfono tolti, un po' più veloce. |
| `affanno3` (1,85 s) | «Frightened Breathing.aiff» (FS 112557) | Respiro affannoso di una donna spaventata, livello reso costante, un filo più veloce. |
| `paura1` (0,55 s) | «big gasp.wav» (FS 343878) | Sussulto vero di una ragazza spaventata da un videogioco. |
| `paura2` (0,90 s) | «Girl_Two_Screams.wav» (FS 235595) | Gridolino di spavento di una ragazza, abbassato di 2 semitoni. |
| `paura3` (0,56 s) | «Man gasp of breath» (FS 401333) | Sussulto di un uomo. |
| `paura4` (0,50 s) | «Shocked gasp.wav» (FS 180005) | Sussulto di sorpresa di una persona, con un filo di corridoio. |
| `urlo_vittima1` (2,16 s) | «Terror scream: grito de terror caro 2.wav» (FS 395736) | Urlo di terrore di una donna, con un filo di corridoio. |
| `urlo_vittima2` (1,97 s) | «SCREAM.wav» (FS 257691) | Urlo di un uomo, con un filo di corridoio. |
| `urlo_vittima3` (2,04 s) | «Girl Screaming_04.wav» (FS 400182) | Urlo di una ragazza, con un filo di corridoio. |
| `urlo_vittima4` (1,47 s) | «Scream.wav» (FS 249791) | Urlo di un uomo, abbassato di un semitono, con un filo di corridoio. |
| `urlo_vittima5` (1,46 s) | «grito_mujer4.wav» (FS 220646) | Urlo di terrore di una donna, abbassato di 1,5 semitoni, con un filo di corridoio. |
| `sollievo1` (0,55 s) | «relieved sigh.wav» (FS 242909) | Sospiro di sollievo di una ragazza. |
| `sollievo2` (1,54 s) | «satisfiedSigh.wav» (FS 334061) | Lungo sospiro contento di un uomo, accorciato. |
| `esultanza1` (4,33 s) | «small crowd cheering» (FS 264377) | Una ventina di persone che esultano, primi secondi. |
| `esultanza2` (4,25 s) | «hooray.wav» (FS 403057), `applause-clapping-church-crowd-immersive.wav` (EXP) | Grido di «urrà» di un gruppo di persone, con sotto un applauso. |

### Mostri: si trasformano

| File | Da (titolo o file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `ossa1` (0,65 s) | `Wet Break 2.wav` (ZAN) | Ossa che si spezzano. |
| `ossa2` (0,81 s) | `Wet Break 7.wav` (ZAN) | Ossa che si spezzano (altra registrazione), abbassate di 2 semitoni. |
| `ossa3` (0,85 s) | «Crunching Bones.wav» (FS 249811), `Wet Break 4.wav` (ZAN) | Scricchiolio d'ossa e, sotto, una rottura umida. |
| `ossa4` (0,91 s) | «Bone slowly being broken.wav» (FS 160828), «Small Bones Breaking.wav» (FS 234235) | Cialda di riso spezzata pian piano (suona come ossa), rumore di fondo tolto, con un osso di pollo spezzato all'inizio e uno alla fine. |
| `ossa5` (0,60 s) | «Wood_Bones_Break_Quick_Dry - 04.wav» (FS 403642), «Cracks & Crunches -of Celery.wav» (FS 382258) | Pezzo di legno secco spezzato (suona come un osso), con uno scricchiolio di sedano, abbassati di 3 semitoni. |
| `carne1` (0,81 s) | «ripping cloth.wav» (FS 266190), «Squelch_4.wav» (FS 148972) | Stoffa strappata, abbassata, con sopra un risucchio viscido. |
| `carne2` (1,13 s) | «Eating Juicy Meat.wav» (FS 234237), «ripping cloth.wav» (FS 266190) | Morsi in una carne succosa, rallentati, con uno strappo di stoffa sotto. |
| `carne3` (0,91 s) | `monstereatingfish_0.mp3` (ELD), `slime_03.ogg` (RDS) | Mostro che sbrana un pesce, tratto breve, con sopra un risucchio. |
| `carne4` (1,03 s) | «Eating Juicy Meat.wav» (FS 234237), `slime_09.ogg` (RDS), `mud_07.ogg` (RDM) | Carne strappata (altro tratto), melma e fango, abbassati di 3 semitoni. |
| `stiramento1` (1,25 s) | «Rubber squeeze 8.wav» (FS 330247) | Cavo di gomma attorcigliato, abbassato di 5 semitoni. |
| `stiramento2` (1,38 s) | «Yogamat.10.wav» (FS 128316), «Yogamat.7.wav» (FS 128331) | Tappetino da yoga tirato con la mano (due registrazioni sovrapposte), abbassato di 6 semitoni. |
| `stiramento3` (1,40 s) | «Leather.wav» (FS 127555), «Yogamat.7.wav» (FS 128331) | Scarpa di cuoio strofinata, abbassata di 4 semitoni, con sotto un tappetino da yoga tirato. |
| `risata1` (2,84 s) | «Evil Laugh» (FS 362330) | Risata malvagia di un uomo, abbassata di 2,5 semitoni, con un filo di corridoio. |
| `risata2` (2,77 s) | «Witch's Laugh.wav» (FS 348142) | Risata da strega, abbassata di 1 semitono, con un filo di corridoio. |
| `risata3` (2,86 s) | «clown laugh» (FS 263708) | Risata di un vero clown, primi secondi, un po' più veloce. |
| `risata4` (2,71 s) | «monster-laugh» (FS 337164) | Risata gracchiante già rallentata dal suo autore, prima parte. |
| `risata5` (2,51 s) | `evil_cackle_laugh_1.ogg` (NVL) | Risata acuta e cattiva di un'attrice di doppiaggio, finale, con un filo di corridoio. |
| `risatina1` (1,89 s) | «scary laughing sound effect 2 Rea.wav» (FS 347912) | Risatina inquietante da bambina. |
| `risatina2` (1,41 s) | «Girl insane laugh (Yandere).mp3» (FS 336402) | Risata isterica di una ragazza, alzata di 3 semitoni, con un filo di corridoio. |
| `risatina3` (1,22 s) | «child giggle» (FS 203230) | Risatina da bambina con l'eco del suo autore. |
| `botto1` (2,64 s) | «Big impact.wav» (FS 430977), «Nasty Violin 5.wav» (FS 119506) | Grande impatto, coda accorciata, con sopra un violino strofinato male. |
| `botto2` (2,43 s) | «Timpani - A#2 (Timpani2_Hit_v4_rr1_Sum.wav)» (FS 373919), «Cymbals (crash_hit_fff_loose_2.wav)» (FS 375497), «Muffled Distant Explosion» (FS 149966), «piano_string_hit_short 1» (FS 148763) | Timpano d'orchestra abbassato di 6 semitoni e piatto d'orchestra colpiti insieme, con sotto un tamburo di legno grave e le corde di un pianoforte battute. |
| `botto3` (2,52 s) | «door metal big heavy close kinda slam thud echo offmic.wav» (FS 406197), «Muffled Distant Explosion» (FS 149966), «Gong_Hits_slow.wav» (FS 235459), «Nasty Violin 6.wav» (FS 119507) | Porta di metallo sbattuta e tamburo di legno grave, con sotto un gong, tutti abbassati, e un violino strofinato verso l'alto. |
| `botto4` (2,61 s) | «Asoada impact low tube.wav» (FS 378558), «GateShutThumps.wav» (FS 401041), «Muffled Distant Explosion» (FS 149966), «piano_string_hit_short 1» (FS 148763) | Colpo grave su una grossa latta di metallo (lavorato dal suo autore), tonfo pesante abbassato di 3 semitoni e tamburo di legno grave, con sotto le corde di un pianoforte battute. |

### Mostri: arrivano

| File | Da (titolo o file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `ringhio1` (1,65 s) | «Dog Shih Tzu Growling 03.wav» (FS 372537) | Ringhio di un cagnolino (Shih Tzu), abbassato di 7 semitoni, con un'ottava sotto. |
| `ringhio2` (2,10 s) | «Chihuahuas Fight/Growl» (FS 208032) | Due chihuahua che ringhiano, abbassati di 9 semitoni, con un'ottava sotto. |
| `ringhio3` (1,63 s) | `growl_0.flac` (SIN) | Ringhio (forse fatto con la voce: l'autore non ne è sicuro), abbassato di 3 semitoni, con un'ottava sotto. |
| `ringhio4` (1,53 s) | `bear_02.flac` (BEA) | Orso, abbassato di 6 semitoni, con un'ottava sotto. |
| `ringhio5` (2,49 s) | `troll-idle-noises_0.ogg` (DTR) | Voce da troll (brontolio), abbassata di 2 semitoni. |
| `ringhio6` (1,92 s) | «Growling Beast» (FS 341178) | Cane da montagna che gioca al tiro alla fune, abbassato di 5 semitoni, con un'ottava sotto. |
| `strillo1` (1,95 s) | «Chicken Scream - Roar» (FS 413826) | Gallina che urla. |
| `strillo2` (1,30 s) | «MèoQuạu.wav» (FS 400575) | Gatti che litigano di notte, rumore di fondo tolto. |
| `strillo3` (1,95 s) | `bat_02.flac` (BAT) | Pipistrelli che stridono (pulito dal rumore di fondo dal suo autore), abbassati di 5 semitoni. |
| `strillo4` (1,64 s) | «screech.wav» (FS 340940) | Stridio fatto con la gola, alzato di 3 semitoni. |
| `strillo5` (1,40 s) | «WTFSOUND.wav» (FS 198776), «4th dimension banshee death.aif» (FS 10347) | Tre strilli acutissimi, abbassati di 2-4 semitoni, con sotto le corde di un pianoforte strofinate con il ghiaccio secco. |
| `strillo6` (1,57 s) | «screaming monkey or bird.wav» (FS 332726) | Verso di una scimmia o di un uccello della foresta, tratto breve. |
| `urlo_mostro1` (2,46 s) | «Dino Hiss Dragon Roar» (FS 320345) | Ruggito di drago, tratto principale. |
| `urlo_mostro2` (1,37 s) | «Beast Roar from raw to finish.wav» (FS 326743) | Ruggito di una bestia, abbassato di 2 semitoni, con un'ottava sotto, un po' saturato, con un filo di corridoio. |
| `urlo_mostro3` (2,40 s) | «Howler Monkeys - short clip.wav» (FS 332724) | Scimmie urlatrici, abbassate di 4 semitoni, rumore di fondo tolto. |
| `urlo_mostro4` (1,89 s) | `troll-roars_0.ogg` (DTR) | Urlo di troll fatto con la voce, con un'ottava sotto e un filo di corridoio. |
| `urlo_mostro5` (2,22 s) | `scream_horror1_0.mp3` (VIN) | Urlo da film dell'orrore, attacco e parte centrale, un po' più veloce. |
| `urlo_mostro6` (2,43 s) | `monster_roar.wav` (TRZ) | Verso di un mostro enorme, prima parte. |
| `urlo_mostro7` (2,50 s) | «rujido 3.wav» (FS 53759) | Ruggito di un animale, abbassato di 3 semitoni, rumore di fondo tolto. |
| `respiro1` (2,75 s) | «Zombie Breathing Groan» (FS 377337) | Respiro con rantolo da zombie, abbassato di 2 semitoni. |
| `respiro2` (1,58 s) | «Evil Exhale» (FS 414693) | Espirazione roca, abbassata di 7 semitoni. |
| `respiro3` (2,86 s) | `ghostbreath.flac` (QGB) | Respiro già rallentato dal suo autore. |
| `respiro4` (2,72 s) | `breathing tired.wav` (MIK) | Persona che riprende fiato dopo una corsa, ronzio di fondo tolto, abbassata di 6 semitoni. |
| `gemito1` (2,44 s) | `darsycho__zombie-moans_0.ogg` (DZM) | Lamento da zombie. |
| `gemito2` (1,81 s) | `ZombieMoans - Track 6 - ZombieMoan2.wav` (EMO) | Lamento da zombie (altra voce). |
| `gemito3` (2,23 s) | «SZ_Zombies_04.wav» (FS 196718) | Lamento da zombie (altra voce), abbassato di 2 semitoni. |
| `gemito4` (2,40 s) | «Female groaning creepy» (FS 377737) | Lamento inquietante di una donna, abbassato di 1 semitono. |
| `trascina1` (1,93 s) | «Wooden chair, slide scrape on wood floor.wav» (FS 188204) | Sedia di legno trascinata sul pavimento, abbassata di 5 semitoni. |
| `trascina2` (1,79 s) | `scrape-5.wav` (ADS) | Oggetto strascicato su un blocco di cemento, abbassato di 5 semitoni. |
| `trascina3` (1,80 s) | «RockScrape03.wav» (FS 390858), «Wooden chair, slide scrape on wood floor.wav» (FS 188204) | Pietra che raschia il marmo e sedia trascinata, abbassate di 4 e 7 semitoni. |
| `passo_pesante1` (0,29 s) | «big thud2.wav» (FS 332668), «WoodType_1_Footstep_LeatherBoot.wav» (FS 405112) | Tonfo grave (solo il primo colpo) e passo di uno stivale sul legno, abbassati. |
| `passo_pesante2` (0,62 s) | «Deep Thumps.wav» (FS 400997), «WoodType_1_Footstep_LeatherBoot.wav» (FS 405112) | Tonfo grave (altra registrazione) e passo di uno stivale sul legno, abbassato di 5 semitoni. |
| `passo_pesante3` (0,37 s) | «GettingCloserThumps.wav» (FS 401198), «WoodType_1_Footstep_LeatherBoot.wav» (FS 405112) | Sportello di una lavatrice sbattuto (microfono a contatto) e passo di uno stivale sul legno, abbassati. |
| `passo_pesante4` (0,54 s) | «GateShutThumps.wav» (FS 401041), «WoodType_1_Footstep_LeatherBoot.wav» (FS 405112) | Tonfo pesante (altra registrazione) e passo di uno stivale sul legno, abbassati. |
| `zampe1` (1,28 s) | «ACRYLIC NAILS TAPPING-St.R.wav» (FS 431535) | Unghie finte che picchiettano sul legno vuoto, velocizzate (5 semitoni più acute) e raddoppiate. |
| `zampe2` (1,22 s) | «ACRYLIC NAILS TAPPING-St.R.wav» (FS 431535), «nails tapping of hard surface.m4a» (FS 426267) | Ticchettio di unghie finte sul legno e di unghie su un tavolo, tagliato colpo per colpo e rimesso in fila fittissimo, come tante zampe. |
| `zampe3` (1,10 s) | «ACRYLIC NAILS TAPPING-St.R.wav» (FS 431535) | Ticchettio di unghie finte sul legno, tagliato colpo per colpo, alzato di 3-7 semitoni e rimesso in fila fittissimo: zampette piccole. |
| `legno1` (0,29 s) | «hit - wooden 04.wav» (FS 406270), «hit - wooden 06.wav» (FS 406276) | Due pezzi di legno battuti, il secondo abbassato di 3 semitoni. |
| `legno2` (0,21 s) | «hit - wooden 08.wav» (FS 406274) | Pezzo di legno battuto, abbassato di 4 semitoni. |
| `legno3` (0,34 s) | «hit - wooden 03.wav» (FS 406271), «hit - wooden 07.wav» (FS 406275), «hit - wooden 09.wav» (FS 406278) | Tre colpi di legno ravvicinati. |
| `legno4` (0,48 s) | «Rummaging Through Wooden Toys v2 - tight micing.wav» (FS 271375) | Giocattoli di legno che sbattono fra loro, abbassati di 2 semitoni. |
| `corda1` (1,89 s) | «CHAIR,_WOODEN_SQUEAKS2.wav» (FS 159645) | Sedia di legno che scricchiola come una fune tesa, abbassata di 6 semitoni. |
| `corda2` (1,40 s) | «Squeaky squeeze» (FS 185830), «CHAIR,_WOODEN_SQUEAKS2.wav» (FS 159645) | Molla da palestra che cigola, abbassata di 12 semitoni, con una sedia di legno sotto. |
| `carillon` (17,02 s) | «music box - wind up 01.wav» (FS 336608), `musicbox1_spooky_waltz.ogg` (AUR) | Scatti della carica di un vero carillon, poi l'inizio del valzer, che rallenta alla fine come una molla scarica. |
| `viscido1` (0,52 s) | `slime_03.ogg` (RDS), `mud_09.ogg` (RDM) | Melma e fango, abbassati di 2 semitoni. |
| `viscido2` (0,79 s) | `slime_05.ogg` (RDS), `mud_19.ogg` (RDM) | Melma e fango, abbassati di 3 semitoni. |
| `viscido3` (0,62 s) | `slime_09.ogg` (RDS), `mud_13.ogg` (RDM) | Melma e fango, abbassati di 4 semitoni. |
| `viscido4` (0,43 s) | `slime_15.ogg` (RDS), `mud_21.ogg` (RDM) | Melma e fango, abbassati di 1 semitono. |
| `viscido5` (0,66 s) | `slime_08.ogg` (RDS), `mud_07.ogg` (RDM) | Melma e fango, abbassati di 5 semitoni. |
| `gocce1` (2,33 s) | «TWO_tones_Water_Drops_clean.wav» (FS 259499) | Gocce d'acqua in un secchio, con il riverbero di una stanza. |
| `gocce2` (1,85 s) | «3 waterdrops.wav» (FS 42978), «sfx_water_drops.wav» (FS 387904) | Gocce d'acqua, con il riverbero di una stanza. |
| `ronzio1` (2,30 s) | «trapped fly.wav» (FS 278985), «More Buzzing.aiff» (FS 372595) | Mosca intrappolata in uno spazio stretto, abbassata di 5 semitoni, con sotto uno sciame d'api abbassato di 9. |
| `ronzio2` (2,00 s) | «Electricity 1» (FS 341609), «electrified crickets» (FS 362443) | Ronzio elettrico, con sopra lo sfrigolio di un trasformatore. |
| `ninna` (10,25 s) | `ghostly_humming.ogg` (NVH) | Donna che canticchia a bocca chiusa, prime due frasi, abbassata di 1 semitono, con il riverbero di un corridoio. |
| `metallo1` (0,99 s) | «4_Knife_Slash_D.wav» (FS 118795) | Due coltelli che strisciano uno sull'altro. |
| `metallo2` (1,62 s) | «Slice09.wav» (FS 348084) | Coltello che striscia lentamente su un altro, abbassato di 5 semitoni. |
| `metallo3` (1,42 s) | «metal on concrete» (FS 263619), «Steel - Chain drop» (FS 386213), «Metallic_Chain_Dropping_Onto_Wood.wav» (FS 340534) | Catene che sbattono e strisciano sul cemento, abbassate di 3 semitoni, con altre catene gettate in un angolo. |

### Porte

| File | Da (titolo o file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `colpo_porta1` (0,62 s) | «hard door banging» (FS 268126), `wood_slam_02.ogg` (RDW), `wood_slam_01.ogg` (RDW) | Colpo forte su una porta di legno, abbassato di 2 semitoni, con il rumore secco di un'anta sbattuta sopra. |
| `colpo_porta2` (0,63 s) | «Door pounding - increasing intensity» (FS 250539), `wood_hit_08.ogg` (RDW) | Pugno su una porta di legno, abbassato di 3 semitoni, con un colpo di legno secco sopra. |
| `colpo_porta3` (0,43 s) | «pukanie3.wav» (FS 251424), `wood_slam_03.ogg` (RDW), «Rattling door» (FS 364682) | Pugno su una porta, abbassato di 3 semitoni, con un colpo di legno sopra e il tintinnio della maniglia. |
| `colpo_porta4` (0,65 s) | «hard door banging» (FS 268126), `wood_slam_04.ogg` (RDW), «big thud.wav» (FS 332661) | Colpo forte su una porta (altra registrazione), con sopra un'anta sbattuta e sotto un tonfo. |
| `colpo_porta5` (1,41 s) | «SFX Event: Door Bang Two» (FS 422639) | Cinque pugni veloci su una porta, abbassati di 2 semitoni. |
| `colpo_porta6` (1,34 s) | «Door knocking (Angry).wav» (FS 194365) | Quattro colpi veloci su una porta, abbassati di 3 semitoni, bassi alzati. |
| `graffi1` (1,15 s) | «Wood_Scraping_Close_1.aif» (FS 104008), «writing - chalk - left to right 01.wav» (FS 398490) | Asse di legno raschiata, con il tratto di un gesso sulla lavagna. |
| `graffi2` (1,25 s) | «metallicscratching.wav» (FS 81193) | Moneta strisciata su un bordo ruvido, abbassata di 4 semitoni: graffi ritmici. |
| `graffi3` (1,33 s) | «Wood_Scraping_Close_1.aif» (FS 104008), «writing - chalk - center 01.wav» (FS 398491) | Asse di legno raschiata: tre tratti corti in fila, abbassati, ognuno con il tratto di un gesso sopra. |
| `maniglia1` (1,65 s) | «Rattling door» (FS 364682) | Maniglia di una porta scossa. |
| `maniglia2` (1,67 s) | `LockedDoorHandleJiggle.wav` (COU) | Maniglia di una porta chiusa a chiave, mossa a scatti. |

### Sconfitta e vittoria

| File | Da (titolo o file originale, sigla) | Cosa è cambiato |
|---|---|---|
| `morso1` (0,66 s) | «biting an apple.wav» (FS 249322), `wet_towel_on_body-17.flac` (QTW), `Wet Break 5.wav` (ZAN) | Morso a una mela, abbassato di 2 semitoni, e, sotto, un asciugamano bagnato sbattuto e una rottura d'ossa. |
| `morso2` (0,65 s) | «biting an apple.wav» (FS 249322), `wet_towel_on_body-09.flac` (QTW), `mud_03.ogg` (RDM) | Altro morso alla mela, abbassato di 3 semitoni, con fango e asciugamano bagnato. |
| `morso3` (0,70 s) | `monstereatingfish_0.mp3` (ELD), `Wet Break 10.wav` (ZAN), `slime_04.ogg` (RDS) | Mostro che addenta un pesce, con melma e ossa spezzate. |
| `morso4` (0,70 s) | «Eating Juicy Meat.wav» (FS 234237), `wet_towel_on_body-01.flac` (QTW), `slime_02.ogg` (RDS) | Morso in una carne succosa, rallentato, con un asciugamano bagnato sbattuto e melma. |
| `spavento1` (1,88 s) | «door metal big heavy close kinda slam thud echo offmic.wav» (FS 406197), `female_scream_1.ogg` (NVF), `screams_0.ogg` (WUX), «Dino Hiss Dragon Roar» (FS 320345) | Porta di metallo sbattuta + due urla acute di donna una dopo l'altra + ruggito di drago; compressi, saturati e limitati. |
| `spavento2` (1,70 s) | «Big impact.wav» (FS 430977), `evil_screech_1.ogg` (NVS), «rujido 3.wav» (FS 53759) | Grande impatto + grido rauco di un'attrice di doppiaggio (anche un'ottava sotto) + ruggito di un animale; compressi, saturati e limitati. |
| `spavento3` (1,82 s) | «Wood_Metal_Chain_Smash_Hall.aif» (FS 104003), «Muffled Distant Explosion» (FS 149966), «MAN SCREAM» (FS 222589), «Beast Roar from raw to finish.wav» (FS 326743) | Asse e catena che cadono, abbassate di 3 semitoni, con un tamburo di legno grave + urlo di un uomo + ruggito di una bestia, abbassato di 5 semitoni; compressi, saturati e limitati. |
| `spavento4` (1,80 s) | «Timpani - A#2 (Timpani2_Hit_v4_rr1_Sum.wav)» (FS 373919), «Cymbals (crash_hit_fff_loose_2.wav)» (FS 375497), «big scream, big gasp.wav» (FS 343879), «cracky ah.wav» (FS 344028), «Howler Monkeys - short clip.wav» (FS 332724) | Timpano e piatto d'orchestra + due urla vere di una ragazza una dopo l'altra (la prima spaventata da un videogioco) + scimmie urlatrici abbassate di 6 semitoni; compressi, saturati e limitati. |
| `spavento5` (1,90 s) | «Metal Boom» (FS 209772), «TiffanyMarzVO_Shrieker_Screeching_Screaming_Nazgul_Demon_Voice.wav» (FS 433735), «härg9.0.wav» (FS 202072), «GateShutThumps.wav» (FS 401041), «Steel_Sheet_Hitting.wav» (FS 340494) | Colpo di metallo, tonfo pesante e lamiera + urlo stridulo di un'attrice di doppiaggio + toro imitato con la voce; compressi, saturati e limitati. |
| `vittoria` (3,43 s) | `WinGrandPiano.wav` (FUP), `WinStrings.wav` (FUP), `WinVibraphone.wav` (FUP), `WinFantasia.wav` (FUP) | Lo stesso motivo pubblicato dall'autore in più versioni: pianoforte, archi, vibrafono e «fantasia» messi insieme, con un filo di sala. |

## Sostituti onesti

Dove la registrazione esatta non si trovava con una licenza libera, il suono è fatto con la cosa vera più vicina:

- `battito`: due tonfi veri («bum-bum»), non un cuore registrato. In alternativa ci sono quelli di Minecraft: `minecraft:mob/warden/heartbeat_1`-`_4`.
- `graffi1-3`: un'asse raschiata, un gesso sulla lavagna e una moneta su un bordo ruvido, non unghie sul legno.
- `zampe1-3`: unghie finte che picchiettano, rimesse in fila fittissima (in alternativa `minecraft:mob/spider/step1`-`4`).
- `corda1-2`: una sedia di legno e una molla da palestra che scricchiolano.
- `ossa4`: una cialda di riso spezzata, con un osso di pollo; `ossa5`: legno secco e sedano. `ossa1-3` sono rotture d'ossa pubblicate come tali.
- `carne1-4`: stoffa strappata, morsi in una coscia di pollo, melma e fango (rubberduck scrive che la sua melma è registrata in parte da melma vera).
- `morso1-2`: morsi a una mela, resi più grossi con un asciugamano bagnato, fango e ossa; `morso3-4`: una voce da mostro e una coscia di pollo.
- `aria_carne`: bolle di ghiaccio secco, un respiro e il vento rallentati, melma e il cuore fatto di tonfi.
- `tetto1-3`: salti e passi su una pedana di metallo, lamiere e barili.
- `strillo1`, `strillo2`, `strillo3`, `strillo6`, `urlo_mostro3`: animali veri (gallina, gatti, pipistrelli, scimmia o uccello della foresta, scimmie urlatrici); gli altri sono voci umane o versi di scena.
- `musichetta`: un brano CC0 che il suo autore chiama «bossa nova, elevator music»: nessuna registrazione di un ascensore vero.
