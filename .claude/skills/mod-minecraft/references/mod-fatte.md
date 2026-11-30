# Le mod fatte finora

In ordine di tempo. Per ognuna: cosa ha chiesto l'utente, cosa c'è, cosa è emerso parlando con lui, stato delle prove. I dettagli tecnici (classi, file, numeri) sono nella sezione della mod nel `CLAUDE.md`; le istruzioni per chi gioca (ricette, tasti, comandi) nel `README.md`.

| Mod | Cartella | `mod_id` | Toolchain | Versione |
|---|---|---|---|---|
| Würstel Gigante | radice | `wurstel` | Forge 1.20.1 | 1.1.0 (la prima Release ha il tag `v1.0.0`) |
| Yo-Yo Arcobaleno | `mods/rainbow-yoyo/` | `rainbowyoyo` | Forge 1.20.1 | 1.0.0 |
| Sotto la Bedrock | `mods/below-bedrock/` | `belowbedrock` | Fabric 1.21.1 | 1.1.0 |
| Jumpscare! | `mods/jumpscares/` | `jumpscares` | Fabric 1.21.1 | 1.0.0 |
| Disabilità | `mods/disabilities/` | `disabilities` | Fabric 26.3 | 1.0.1 |
| Filo Rosso | `mods/filo-rosso/` | `filorosso` | Fabric 26.3 | 1.1.0 |
| Chiappe Colossali | `mods/chiappe-colossali/` | `chiappe` | Fabric 26.3 | 1.0.0 |
| Frusta Imperiale | `mods/frusta-imperiale/` | `frusta` | Forge 1.20.1 | 1.0.1 |
| Infezione Zombie | `mods/infezione-zombie/` | `infezione` | Forge 1.20.1 | 1.0.1 |
| Punizioni Medievali | `mods/punizioni-medievali/` | `punizioni` | Fabric 26.3 | 1.5.0 |
| Naufraghi | `mods/naufraghi/` | `naufraghi` | Fabric 26.3 | 1.0.0 |

C'è anche la skill `monster` (`.claude/skills/monster/`), fatta per l'utente: modelli horror low-poly in Blockbench con tre bozze, texture, glow, animazioni e anteprime.

## Würstel Gigante (Forge 1.20.1)

- **Richiesta**: una cintura che porta un würstel 3D gigante (4 blocchi, spesso ¼) attaccato alla fibbia e puntato dove guardi; a mano vuota i pugni diventano schiaffi di würstel morbidi, da angolazioni sempre diverse.
- **1.1.0**: cinture di diamante e netherite (danno ×4/×8, scavo e drop come gli attrezzi) e l'incantesimo **Turgido** I-V (×2 a livello). Requisito: **netherite + Turgido V uccide l'Ender Dragon con uno schiaffo** (8 × 32 = 256 > 200).
- **Ricette** (le ha chieste tutte una volta): würstel = bistecca di maiale cotta + filo (senza forma, 2 würstel); cintura = cuoio, lingotto d'oro, cuoio sopra tre würstel; diamante = 4 diamanti a croce intorno alla cintura (gli incantesimi restano); netherite = tavolo da forgia con modello di potenziamento + cintura di diamante + lingotto di netherite.
- **Stato**: la 1.0.0 l'ha provata in gioco e "funziona benissimo". La 1.1.0 è stata verificata solo compilando. Una volta ha chiesto "ripassami l'ultima versione, quella col würstel di netherite": gli ho rimandato `wurstel-1.1.0.jar` dopo aver controllato che fosse davvero l'ultima.

## Yo-Yo Arcobaleno (Forge 1.20.1)

- **Richiesta**: yo-yo arcobaleno gigante (1,25 blocchi), animazione di lancio ricca, trick, arma da **40 cuori** (80 di danno), suoni, modello 3D integrato col personaggio, multiplayer.
- Tasto destro tenuto = lancio e sleeper; sinistro = colpo o trick (Loop the Loop, Shoot the Moon, Walk the Dog, Around the World), i quattro in combo caricano la Supernova.
- **Stato**: verificata compilando e con un'anteprima offline delle traiettorie; non provata in gioco.

## Sotto la Bedrock (Fabric 1.21.1)

- **Richiesta**: mod "misteriosa" per video YouTube, tutta in stile vanilla: piccone di diamante glitchato (ricetta capovolta) che rompe la bedrock; nel vuoto non si muore ma si cade 30-40 secondi; poi una dimensione segreta che è l'overworld sbiadito, infinito, con dettagli liminali e inquietanti, mappe con immagini di un umanoide che ci vive, l'entità stessa con comportamenti, eventi glitch, multiplayer.
- **1.1.0**, richiesta dopo: nel mondo sbiadito **non cresce niente** (niente alberi, erba, fiori, funghi, alghe; campi dei villaggi vuoti).
- Comando `/faded` per i video (`him <modalità>`, `event <nome>`, `fall`).
- **Stato**: provata con server dedicato e client headless guidato da una mod di test; non ancora in gioco dall'utente.

## Jumpscare! (Fabric 1.21.1)

- **Richiesta**: jumpscare super spaventosi e rumorosi per spaventare gli amici in multiplayer, tremolio dello schermo, urla, facce orribili; un comando e delle "perle" (una per mostro) che spaventano chi colpiscono; il mostro deve essere un'**entità 3D che ti salta in faccia, non un'immagine 2D**; **cinque** diversi.
- Clown, Dama Bianca, Ragno, Cadavere, Demone; `/jumpscare <giocatori> [mostro] [secondi]`; chi non ha la mod non vede niente.
- **Stato**: provata con client headless e in multiplayer vero (6 spaventi su 6); audio non verificato.

## Disabilità (Fabric 26.3)

- **Richiesta**: per una live in vanilla con 8 amici, sull'ultima versione: alla prima entrata si devono **scegliere obbligatoriamente due disabilità** tra una ventina, il più possibile **impattanti e visibili** per chi le ha e per chi guarda.
- 21 disabilità (cieco col bastone, sedia a rotelle, Parkinson, narcolessia, Tourette, muto con gesti, dislessia, albino...), accessori 3D visti dagli altri, effetti sullo schermo, `/disabilita`.
- **1.0.1**: nella 1.0.0 le carte della scelta non si cliccavano (solo *Casuale*): in 26.3 il tasto sinistro del mouse vale 1, non 0. Da allora le schermate si provano con clic veri.
- Crash dell'utente all'avvio (driver NVIDIA in OpenGL): risolto con Vulkan. **Usata in live** con gli amici.

## Filo Rosso (Fabric 26.3)

- **Richiesta**: dopo Disabilità (una ragazza del gruppo non voleva giocarla in live), una mod per una vanilla da più live, "legati a coppie" espansa e romantica: filo di **6 blocchi**, all'inizio **ognuno sceglie a chi legarsi**, **vita condivisa**, boss finale **gigante mostruoso umanoide** (non un ragno), **enigmatico, non bambinesco, alla The Broken Script**.
- Filo con fisica sul client, livelli del legame e abilità (Y, U, I), destini per live, eventi ogni 20 minuti, imprese con classifica, a terra e rianimazione, Spaiati e schegge di cuore.
- Il primo boss ("Lo Spezzacuori", rosa con cuore e forbici) all'utente faceva schifo. Rifatto con la skill `monster`: ha scelto la bozza **"B - La Marionetta"**, movimento "passi lenti e storti", attacco "frusta di tentacoli". Ora è **Recisione**, marionetta di corda nera alta 10 blocchi (modello `.bbmodel` in `mods/filo-rosso/blockbench/`).
- **Stato**: provata con server e due client veri (anche Vulkan e un client di produzione); non ancora in gioco dall'utente. Una volta ha chiesto una spiegazione breve "per spiegarla agli altri": gli ho dato un elenco di 9 punti.
- **1.1.0**: l'ha giocata in live e "abbiamo esaurito i contenuti, ci manca da affrontare il boss": ha chiesto altri livelli di coppia con skill più d'impatto, un **super boss** superiore a Recisione **con una sua dimensione**, e altre funzioni a piacere. Fatti: livelli 6-10 con Fionda, Laccio, Cupola, Bacio ed Eterni su una ruota (tasto **B**); il **Teatro** (dimensione sospesa nel vuoto, si sale con il Cuore d'oro di Recisione) e il **Burattinaio** (skill `monster`: ha scelto la bozza "A - Il Burattinaio", movimento "Sospeso", attacco "Fili che comandano": rende marionetta uno dei due, che attacca il partner finché non gli taglia il nodo); destino *Gemelli*, eventi *Pioggia di cuori* e *Ballo di coppia*, imprese dei poteri, Maschera del Burattinaio da indossare (scherzo: fa camminare un amico verso di te). Le prove hanno trovato molti bug veri (ruota che si apriva e chiudeva tenendo B, Fionda frenata dalla fisica del filo, bagliori neri di giorno, colonna centrale del sipario sempre chiusa, boss nero perché la luce si legge agli occhi, Bacio con soli 4 secondi per rispondere): vedi CLAUDE.md. Non ancora in gioco dall'utente.

## Chiappe Colossali (Fabric 26.3)

- **Richiesta**: "aggiungi le chiappe ai modelli di Minecraft, delle grosse chiappone che ad ogni livello di XP diventano più grandi. A livello 25 [...] davvero colossali: qualcosa come **10 blocchi di diametro per chiappa**. [...] un **attacco scoreggia** che colpisce ad area intorno al player e fa più danno con i livelli di XP. A livello 25 **one shotta Ender Dragon**." Poi ha corretto: "Fermo non 1.20, 26.3".
- Chiappe con la texture dei pantaloni della skin, molle che le fanno ballare, al 25 appoggiate a terra col giocatore nella fessura; scoreggia col tasto **Z** (la G in 26.3 è di vanilla), raggio 2,8-10 blocchi, danno 2-159 fino al 24 e 1000 al 25; il drago al 24 resta a 41/200, al 25 muore; scoreggia atomica con fungo e schermo che trema.
- Prima versione: le chiappe sembravano due palle attaccate alla schiena; le ho rifatte come ellissoidi sovrapposti con ombra nella fessura, e quelle grandi appoggiate a terra.
- **Stato**: provata con server e due client veri (danni misurati, drago, razzo in aria, messaggi di morte); non ancora in gioco dall'utente, audio non verificato.

## Frusta Imperiale (Forge 1.20.1)

- **Richiesta** (la prima con il nuovo collaboratore): "una frusta che io possa usare per frustare i miei amici [...] imperiosa sia nell'aspetto da ferma, che nell'animazione e nel suono di schiocco, che deve **troneggiare potente su ogni altro suono** di minecraft [...] **pelle nera**, che si possa anche upgradare in **diamante e netherite**, con anche un libro di enchant personalizzato di **Sottomissione (I-V)**. La frusta in **netherite con Sottomissione V deve oneshottare l'enderdragon**. [...] Memorabile. Come dimensione deve estendersi almeno **4-6 blocchi**." Questa volta la versione l'ha detta lui: Forge 1.20.1.
- Scelte (domande a opzioni, ha preso sempre la consigliata): tutti e tre i comandi (sinistro frustata, destro tenuto rotazione + Schiocco Imperiale, accovacciato + destro presa che tira a sé), da ferma "strascico a terra", Sottomissione = danno ×2 a livello + in ginocchio.
- Lunga 5 / 5,5 / 6 blocchi; danno 4 / 6 / 8, con Sottomissione V 128 / 192 / 256: solo la netherite V uccide il drago. Lo schiocco abbassa per un attimo tutti gli altri suoni (`SoundDucker`).
- **Stato**: prima mod Forge provata con server e due client veri (nato per lei il banco di prova `harness/forge/`): numeri, drago, presa, ginocchio, PvP verificati. L'utente l'ha provata: "tutto bellissimo", tranne la frusta che durante la rotazione si staccava dal manico (corretto nella **1.0.1**: guarda sempre da vicino dove la frusta esce dall'impugnatura, anche nei primi tick delle mosse e in prima persona). Audio non verificato.

## Infezione Zombie (Forge 1.20.1)

- **Richiesta**: "Nuova mod Minecraft forge 1.20.1. La userei in un modpack epidemia zombie a fini di video su YouTube. Mi serve che io possa contrarre infezione zombie, che abbia **5 stadi di infezione, ben visibili nella GUI**. Anche sul **personaggio** si deve vedere bene che sta succedendo qualcosa. La skin su cui verrà applicata è **lyonWGF**." Poi: "Sappi che la serie è **horror, dark e matura**", "**bolle 3D** sopra la skin negli stadi più avanzati", "una bella **barra in alto a sinistra** con il progresso dell'infezione, animata, **stile genoma che si corrompe**".
- Scelte (domande a opzioni, sempre la consigliata): stile "Cadavere" (tre bozze disegnate sulla sua skin vera, scaricata e trasformata in Python), contagio solo col comando, stadio 5 = zombie giocabile (si torna umani morendo), antidoto fino allo stadio 4.
- Cosa c'è: skin trasformata per stadio sul client (pelle grigia, vene dal morso, occhi, sangue, vestiti strappati; funziona con qualsiasi skin), bolle 3D che pulsano e scoppiano, occhi che brillano al buio, pose e sintomi visti da tutti (tosse, spasmi, convulsioni, svenimenti), genoma animato, cuori infetti, vene ai bordi, titoli; zombie amici degli zombie che brucia al sole; `/infezione` con `sintomo` per far partire un sintomo durante le riprese.
- Mi ha chiesto "tra quanto mi mandi il jar?" mentre rifinivo: gli ho mandato subito il jar che funzionava, poi ho continuato con i ritocchi. Quando chiede il jar e la mod è già provata, mandalo e di' cosa manca.
- **Stato**: provata con server e due client veri (cinque giri di prova); non ancora provata in gioco dall'utente, audio non verificato.

## Punizioni Medievali (Fabric 26.3)

- **Richiesta**: "Mi serve una nuova mod di minecraft fabric 26.3. Si tratta di ottime punizioni medievali. Saranno cruente e bellissime da vedere, da fare e molto sceniche. Sferzate con gatto a 9 code che lasciano segni sulla schiena nella skin. Vergine di ferro. Cavalli che stretchano il player allungandolo. Possibilità di amputare mani e piedi. Quella che vieni mangiato dai ratti pure. Il rogo anche. Tutto fighissimo, grosso, epico, pieno di effetti e scenografico. Metti anche l'equipaggiamento e il cappuccio da boia. Tutto in 3D. Fammi proposte e domande e poi inizia." Poi: "aggiungi anche altre torture/punizioni medievali. Sempre crude e violente, sanguinose anche! [...] effetti ben visibili sia per chi subisce che per chi osserva."
- Scelte (domande a opzioni, sempre la consigliata): macchinari liberi (chi è davanti quando il boia lo usa ci finisce dentro), finali mortali ma si tengono gli oggetti, amputazioni fino alla morte, allo squartamento decide il boia (fermare = allungato per un minuto). Aggiunte da me: ghigliottina, ruota, toro di bronzo, forca (10 macchinari).
- Cosa c'è: 10 macchinari 3D (entità con modelli Blockbench generati), la vittima li "cavalca"; telecamera della vittima dai suoi occhi (sdraiata, a testa in giù, sulla ruota, appesa, dentro la testa che cade nel cesto); segni sulla skin a 4× risoluzione; moncherini e ossa rotte sul modello del giocatore; pezzi che volano; sangue sullo schermo; equipaggiamento del boia 3D; attrezzi 3D in mano; suoni sintetizzati.
- **1.1.0** (poi, sempre per il roleplay): "una fighissima corona 3D per il re, un mantello bellissimo regale animato in 3D sempre, poter sgamare i plebei [...] una lente per vedergli dentro l'inventario, ma servirà anche una frusta per farli lavorare nei campi, sempre in 3D e animata". Scelte: lente "Tutto + malefatte" (inventario, armatura, baule dell'End, confisca, malefatte, i colpevoli brillano di rosso), frusta "Lo sprona" (Velocità e Rapidità per 30 s). Fatte: corona 3D con gemme che brillano e fanfara all'incoronazione; mantello di stoffa simulata con strascico; lente con menu d'ispezione e registro delle malefatte (furti dai bauli altrui, colpi, uccisioni, fuoco, lava, TNT); frusta lunga con schiocco disegnato (si alza dietro la spalla, l'anello rotola fino alla punta).
- **1.2.0**: "un oggetto per legare le persone e poterle portare in giro". Scelte: al guinzaglio, e da soli non ci si libera (solo chi ha legato, o le cesoie). Poi: "fallo legato tipo salame". Fatta: corda da prigioniero (legato come un salame dalle spalle alle caviglie, saltella; guinzaglio di 4 blocchi tirato dal client del prigioniero, nodo sulle staccionate).
- **1.3.0**: "vestito da giullare, sempre 3D tipo quello del re. Vestito da poveraccio plebeo prigioniero e la gogna, dove rimani bloccato e ti possono tirare la cacca". Scelte: giullare rosso e giallo, cacca dagli animali + ricetta, sporco sulla skin finché non ci si lava. Fatti: vestiti 3D con pezzi che ondeggiano (punte del cappello, stracci, catene) e sonagli che suonano camminando; gogna (11° macchinario) con testa e mani fuori dall'asse; cacca da lanciare che macchia la skin **proprio dove colpisce** (raggio contro le scatole del modello nella posa vera), schizzo sullo schermo, mosche, si lava in acqua o sotto la pioggia. Trappola: con il disegno differito di 26.3 le ossa animate per giocatore non vanno ruotate prima di `submitModelPart` (vince l'ultimo giocatore disegnato): servono un `Model<Stato>` e `submitModel` con lo stato.
- **1.4.0**: "un maiale al forno in 3D da cui si può prendere un pezzo e mangiare (tipo da mettere sul tavolo e banchettare) e della sbobba sbobbata da dare da mangiare ai poveri". Scelte: pezzo in mano, pentolone + ciotole, sfama poco e fa schifo. Fatti: maiale arrosto da tavola con 10 pezzi da staccare (quello che guardi), pentolone di sbobba che bolle e si svuota, ciotola da far mangiare a un altro giocatore (smorfia visibile, schermo verde, rutto, a volte nausea). Prima volta che servono "oggetti di scena" (`entity/Prop`): entità piazzate su un blocco come mobili.
- **1.5.0**: "Mi serve un nuovo ruolo: la strega. Fai il vestito con il classico cappello a punta 3D. Fai che la strega possa creare 3 pozioni da lanciare addosso tirando oggetti dentro uno speciale calderone gigante. Una fa diventare il player un rospo bitorzoluto orribile fino alla morte. Una gli mette la testa nel culo fino alla morte e l'altra la lascio a te". Fatti: vestito 3D con il cappello a punta storta e il ragnetto, calderone gigante (solo chi porta il cappello ci butta gli ingredienti, 3 bottiglie per intruglio), pozione del rospo (rospo 3D, salti, lingua, gracidi), testa nel culo (la testa vera spostata nel sedere, il corpo cammina all'indietro, vista tra le chiappe), e la terza scelta da me: Pozione Gonfiante (pallone che vola col vento, scoppia con le lame). La terza scelta da me è un'idea "che si vede da lontano e fa ridere", come piace all'utente.
- **Stato**: provata con server e due client veri (1.0.0, 1.1.0, 1.2.0, 1.3.0, 1.4.0 e 1.5.0); non ancora provata in gioco dall'utente, audio non verificato. Quando la prova dice "non mangia": in pacifico la fame non scende (serve `difficulty easy` per far mangiare il cibo normale).

## Naufraghi (Fabric 26.3)

- **Richiesta**: "Mod Minecraft versione Forge o Fabric a tua scelta [...] per fare una serie di video di sopravvivenza su isola deserta. Non avremo altre mod, quindi devi pensare a tutto tu. [...] deve essere proprio abbondante, una cosa piena di feature. Ispirati un po' a Raft [...] la zattera che ce la dobbiamo fare coi tronchi, tutto molto 3D, tutto molto bello, graficoso [...] in stile Minecraft, attento, **non ci devono essere quelle texture compenetrate che sei solito tu concederti**. [...] filtrare l'acqua, quindi craftarti il macchinario. Con i crafting [...] interattivi carini, non nella crafting table [...] tu lanci gli oggetti uno sopra l'altro, li butti a terra e viene fuori la struttura. [...] alberi di cocco con i cocchi sopra [...] uno squalo almeno [...] bello 3D, un bello squalone, grande, interessante, che vedi la pinna all'orizzonte. [...] qualche animaletto sulla spiaggia, ma soprattutto concentrati sui dettagli survival [...] vestiti da naufrago."
- Nessuna domanda: versione 26.3 scelta da me (l'aveva lasciata a me), squalo senza bozze (era tutto chiaro); ho mandato a metà lavoro uno screenshot dello squalo che morde la zattera, per farlo correggere presto se non gli piaceva.
- Contro le "texture compenetrate": tutti i modelli passano da un controllo automatico delle facce complanari sovrapposte (`bb.py` nella scratchpad); vedi la sezione nel `CLAUDE.md` per le regole.
- Cosa c'è: mondo a isole (tipo di mondo suo), palme con i cocchi da scuotere e spaccare, sete con l'acqua di mare che fa male, costruzione a mucchio (27 ricette, il mucchio dice cosa manca), zattera di tronchi che va alla deriva e trascina chi c'è sopra, vela/ancora/pagaia, filtro, raccoglitore di pioggia, griglia, nassa, cassa, relitti e rampino, messaggi in bottiglia, squalo bianco di 6,5 blocchi con IA (pinna fuori dall'acqua, caccia ai nuotatori, morsi alla zattera, fuga), granchi e gabbiani, vestiti da naufrago 3D, diario con le ricette, "Giorno N" a ogni alba, 60 suoni sintetizzati.
- **Stato**: provata con server e due client veri (sette giri); non ancora provata in gioco dall'utente, audio non verificato.
