# Würstel Gigante (Forge 1.20.1)

Una cintura che porta un würstel gigante: 4 blocchi di lunghezza, ¼ di blocco di spessore, appeso sul davanti e sempre puntato dove guardi. Indossandola, i pugni a mano vuota diventano schiaffi di würstel morbidi e snodabili, ogni volta da un'angolazione diversa (destra, sinistra, dall'alto, dal basso, in diagonale), contro mob, giocatori e blocchi.

![Anteprima dello schiaffo col würstel](docs/preview.gif)

## Installazione

1. Installa **Minecraft Forge 1.20.1** (versione 47.x).
2. Scarica `wurstel-1.1.0.jar` dalla pagina [Releases](../../releases).
3. Mettilo nella cartella `mods` di Minecraft (anche sul server, in multiplayer).

## Come si usa

- **Würstel**: `bistecca di maiale cotta` + `filo` → 2 würstel (si possono anche mangiare).
- **Cintura Würstel**:
  ```
  cuoio   lingotto d'oro   cuoio
  würstel     würstel      würstel
  ```
- Indossa la cintura nello slot dei **pantaloni** (o tasto destro tenendola in mano).
- A mano vuota, dai pugni come al solito: invece del braccio parte lo schiaffo col würstel. Funziona su mob, giocatori (con PvP attivo) e per rompere i blocchi. Gli schiaffi colpiscono sempre a piena forza, anche se clicchi in fretta.
- La trovi anche in Creativa, nelle schede *Combattimento* e *Cibo e bevande*.

Il würstel si vede in terza persona, lo vedono gli altri giocatori e lo vedi anche in prima persona. Ondeggia mentre cammini e salti, e segue la testa con un po' di ritardo.

## Würstel di diamante e di netherite

![Würstel normale, di diamante e di netherite](docs/materials.png)

- **Cintura Würstel di Diamante**, al banco da lavoro:
  ```
              diamante
  diamante    cintura     diamante
              diamante
  ```
- **Cintura Würstel di Netherite**, al tavolo da forgia: `modello di forgiatura` (potenziamento in netherite) + `cintura di diamante` + `lingotto di netherite`, come per le armature.

Gli incantesimi e il nome restano quando potenzi la cintura. Il würstel cambia colore (anche addosso al giocatore) e brilla se la cintura è incantata.

| Cintura | Danno degli schiaffi | Velocità di scavo | Blocchi che lasciano il drop | Armatura |
|---|---|---|---|---|
| Würstel | ×2 | ×1 | come la mano | 1 |
| Diamante | ×4 | ×8 | come un attrezzo di diamante (pietra, minerali, ossidiana...) | 2 |
| Netherite | ×8 | ×9 | come un attrezzo di netherite; non brucia nella lava | 3 |

Il danno è rispetto a un pugno; la velocità di scavo rispetto alla mano (8 e 9 sono le velocità del piccone di diamante e di netherite).

## Incantesimo Turgido (I–V)

- Va sulle cinture würstel: ogni livello **raddoppia** il danno degli schiaffi (I ×2, II ×4, III ×8, IV ×16, V ×32).
- Lo trovi sui libri incantati (tavolo per incantesimi, bibliotecari, bauli) e lo metti sulla cintura con l'incudine. Le cinture ora si possono anche incantare direttamente al tavolo per incantesimi.
- Due libri Turgido IV nell'incudine fanno un Turgido V.
- In Creativa i libri Turgido I–V sono nella scheda *Combattimento*.
- **Cintura di netherite + Turgido V** = schiaffi ×256: un solo schiaffo uccide l'**Ender Dragon**.

Nel suggerimento della cintura vedi il moltiplicatore di danno totale (con Turgido) e quello di scavo.

## Configurazione

- `config/wurstel-client.toml`: `showInFirstPerson`, `sounds`, `particles`.
- `saves/<mondo>/serverconfig/wurstel-server.toml`:
  - `[slap]`: `damageMultiplier` (default 2, il doppio di un pugno), `extraKnockback` (default 0.6), `miningSpeedMultiplier` (default 1) della cintura normale;
  - `[diamond]` e `[netherite]`: `damageMultiplier` (4 e 8) e `miningSpeedMultiplier` (8 e 9);
  - `[turgido]`: `damageMultiplierPerLevel` (default 2: ogni livello raddoppia il danno).

## Compilare da soli

Serve Java 17 o più recente (Java 21 per le mod Fabric 1.21.1):

```
./gradlew build
```

Il jar finisce in `build/libs/`. Su GitHub la compilazione parte da sola a ogni push (GitHub Actions): ogni versione nuova di una mod viene pubblicata in una Release sua, senza toccare quelle vecchie.

## Altre mod

Questo repository può contenere più mod: il Würstel Gigante sta nella radice, ogni altra mod in una cartella `mods/<nome>/` con il suo jar e le sue Release.

### Yo-Yo Arcobaleno (`mods/rainbow-yoyo/`)

![Anteprima dei trick dello yo-yo](docs/rainbow-yoyo-preview.gif)

Uno yo-yo arcobaleno gigante (1,25 blocchi), per Forge 1.20.1. Jar: `rainbowyoyo-1.0.0.jar` nelle [Releases](../../releases). Va installato anche sul server, in multiplayer.

- **Ricetta** (banco da lavoro):
  ```
  lana rossa   lana arancione       lana gialla
  filo         blocco di diamante   filo
  lana lime    lana azzurra         lana viola
  ```
- **Tasto destro (tieni premuto)**: lo lanci e gira in fondo al filo (8 blocchi), seguendo il mirino. Rilascia e torna in mano. Non ti rallenta.
- **Tasto sinistro**: colpo rapido dritto davanti a te.
- **Tasto sinistro con lo yo-yo fuori**: un trick.
  - guardando avanti: **Loop the Loop**, tre giri della morte giganti davanti a te;
  - guardando in alto: **Shoot the Moon**, sale di 10 blocchi e si schianta a terra con un'onda d'urto;
  - guardando in basso: **Walk the Dog**, rotola per terra come una ruota per 9 blocchi e torna;
  - accovacciato: **Around the World**, due giri orizzontali intorno a te, come una sega circolare.
- I quattro trick in una sola combo caricano la **Supernova Arcobaleno**: il clic successivo fa crescere lo yo-yo, che esplode in fuochi d'artificio colpendo tutto nel raggio di 7 blocchi.
- **Ogni colpo fa 40 cuori di danno** (80 punti), con messaggi di morte suoi.
- Scia luminosa arcobaleno, bordo che brilla al buio, particelle, suoni sintetizzati (lancio, ronzio che sale con la velocità, colpi, trick, schianto, Supernova). Il braccio segue il filo anche in prima persona.
- Config: `saves/<mondo>/serverconfig/rainbowyoyo-server.toml` (`damage`, `stringLength`) e `config/rainbowyoyo-client.toml` (`trail`, `particles`).

### Sotto la Bedrock (`mods/below-bedrock/`)

![Il mondo sbiadito e Lui](docs/below-bedrock-preview.png)

Una mod misteriosa per **Fabric 1.21.1**: serve anche **Fabric API**. Jar: `belowbedrock-1.1.0.jar` nelle [Releases](../../releases). Va installata anche sul server, in multiplayer.

- **Piccone di diamante glitchato**: la ricetta del piccone di diamante, ma al contrario. La texture ogni tanto si glitcha e una lettera del nome non si legge mai.
  ```
              bastone
              bastone
  diamante    diamante    diamante
  ```
- È l'unico attrezzo che **rompe la bedrock** (circa 4 secondi a blocco), solo nel mondo normale e in quello sbiadito.
- **Buttati nel vuoto**: non muori. Cadi per 30-40 secondi nel buio, con il vento, un disco suonato troppo lento, un battito che accelera, voci e glitch. Poi diventa tutto nero...
- ...e ti svegli nel **mondo sbiadito**: è la mappa del tuo mondo (stesso seme, infinita come quella normale), ma senza colori, senza sole, senza animali né mostri, sempre di giorno, nella nebbia. E non ci cresce niente: niente alberi, niente erba, niente fiori, funghi o alghe; il terreno è terra nuda e nei villaggi i campi sono vuoti. E la tua casa non c'è.
- In giro trovi dettagli inquietanti: cartelli che sanno troppo, pezzi di muro in mezzo al nulla, tunnel 2x2, piramidi di sabbia nel mare, porte che non portano da nessuna parte, letti all'aperto, fuochi eterni, accampamenti abbandonati, bauli sepolti sotto un cartello "QUI", stanze vuote (gialle, bianche o camere da letto), pozzi dritti fino alla bedrock, figure ferme nella nebbia. E le **mappe**: 9 immagini di Lui, appese ai muri e nelle stanze o chiuse nei bauli, insieme al diario di chi è caduto prima di te.
- **Lui**: alto, pallido, occhi neri, braccia troppo lunghe, nessuna ombra. Non si può ferire.
  - ti guarda da lontano e sparisce se lo fissi;
  - compare con la coda dell'occhio;
  - si avvicina solo quando non lo guardi: quando è dietro di te, girati...;
  - ti imita come in uno specchio;
  - ti lascia dei regali (mappe, il diario, un libro con il tuo nome);
  - a volte ti insegue, e guardarlo non lo ferma.
- **Cose strane**, sempre più spesso più a lungo resti: passi dietro di te, porte che si aprono, torce che si spengono, versi di animali che qui non esistono, sussurri in chat ("Lui ti sussurra: ..."), "*il tuo nome* ha lasciato la partita", un jukebox che suona *11* nella nebbia, cartelli con il tuo nome, finti lag, blocchi sbagliati, la nebbia che si chiude, lo schermo che si strappa, la sua faccia per un istante.
- Qui non si dorme: i letti dicono che ci sono mostri vicino. Bussola e orologio impazziscono.
- **Uscire**: muori (torni al tuo letto), oppure scava fino alla bedrock del mondo sbiadito e buttati di nuovo. Una volta a casa, però, ogni tanto lo rivedi in lontananza.
- Progressi nascosti nella scheda *Minecraft*.
- Multiplayer: ognuno vive la sua storia, ma Lui lo vedono tutti.
- Per i video (da operatore):
  - `/faded him <watch|peek|stalk|mimic|gift|chase>`: fa apparire Lui adesso, in quella modalità;
  - `/faded event <nome>`: fa succedere subito una cosa strana (i nomi li suggerisce il tab, es. `footsteps`, `whisper`, `jukebox`, `fog`, `name_sign`);
  - `/faded fall`: ti butta subito nel vuoto, senza scavare;
  - l'uovo generatore (scheda *Uova generatrici*) o `/summon belowbedrock:inhabitant`: Lui resta fermo a fissarti.
- Gamerule: `/gamerule fadedHauntings false` (niente eventi e niente Lui), `/gamerule fadedSightings false` (non ti segue più a casa).

### Jumpscare! (`mods/jumpscares/`)

![I cinque mostri in faccia, e quello che vede chi guarda](docs/jumpscares-preview.png)

Jumpscare da fare agli amici, per **Fabric 1.21.1**: serve anche **Fabric API**. Jar: `jumpscares-1.0.0.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori (chi non ce l'ha non vede niente).

- **Cinque mostri 3D** che ti saltano in faccia, ognuno con entrata, urla ed effetti suoi:
  - **Il Clown**: salta fuori dal basso su una molla, come un pupazzo a molla, ride e poi ti urla in faccia con due file di denti a punta. Flash rosso e coriandoli.
  - **La Dama Bianca**: si avvicina a scatti tra le scariche di disturbo, con la testa piegata; poi la mascella le scivola giù e si apre un buco nero. Strillo da banshee, e dopo qualche secondo di Oscurità.
  - **Il Ragno**: cala dall'alto sul suo filo, occhi lucidi, zanne che colano veleno, zampe che ti avvolgono. Sibilo, ragnatele e Lentezza (resti paralizzato).
  - **Il Cadavere**: arriva a scatti come un pupazzo rotto, con un occhio fuori dall'orbita e la testa che si contorce. Ruggito marcio e Nausea.
  - **Il Demone**: sale dal basso tra le fiamme, corna, crepe di lava e la gola come una fornace. Ruggito profondo con un boato.
- Ogni jumpscare: il mostro arriva a pochi centimetri dalla telecamera, lo schermo trema, flash colorato, disturbo e vignetta; poi l'ultimo balzo dentro la sua bocca e tutto nero. L'HUD sparisce (e gli effetti si vedono anche con F1). Chi lo subisce fa un piccolo salto indietro.
- **Suoni fortissimi**: urla sintetizzate (suonate due volte insieme) e un colpo d'orchestra. Occhio alle cuffie.
- **Perle Spavento**, una per mostro: si lanciano come le perle di ender. Chi viene colpito, o è a meno di 2,5 blocchi da dove cade, si prende quel jumpscare; chi l'ha lanciata legge "Hai spaventato ...!". Lanciata ai tuoi piedi spaventa te, così la provi anche da solo. Funzionano anche nel distributore: una trappola dietro una piastra a pressione.
- **Ricette** (senza forma, danno 2 perle):
  - Clown: perla di ender + colorante rosso + colorante bianco
  - Dama Bianca: perla di ender + membrana di fantasma + colorante nero
  - Ragno: perla di ender + occhio di ragno + filo
  - Cadavere: perla di ender + carne marcia + osso
  - Demone: perla di ender + polvere di blaze + carica di fuoco
- **Comando** (da operatore, o con i trucchi attivi): `/jumpscare <giocatori> [clown|dama|ragno|cadavere|demone|casuale] [secondi]`. Con i secondi parte più tardi, così hai il tempo di fare l'indifferente. Il messaggio di conferma lo vedi solo tu.
- **Multiplayer**: chi è vicino vede il mostro saltare in faccia alla vittima, lo sente urlare... e a un certo punto il mostro gira la testa e fissa anche lui.
- Accessibilità: *Effetti di distorsione* attenua il tremolio, *Lampi nel cielo attenuati* attenua i flash.

### Disabilità (`mods/disabilities/`)

![La scelta obbligatoria e alcune disabilità, viste da dentro e da fuori](docs/disabilities-preview.png)

![Le sei disabilità nuove della 1.1.0](docs/disabilities-1.1-preview.png)

![Le sei disabilità nuove della 1.2.0 e il cambio ogni 10 minuti](docs/disabilities-1.2-preview.png)

![Tutte le disabilità insieme (1.3.0): si parte con 33, a ogni morte se ne butta via una](docs/disabilities-1.3-preview.png)

C'è anche una versione a parte in cui le disabilità **passano da un giocatore all'altro ogni 3 minuti**: [Disabilità Mescolate](#disabilità-mescolate-modsdisabilita-mescolate) (si installa al posto di questa).

Per **Fabric 26.3** (l'ultima versione di Minecraft): serve **Fabric API 0.163.0+26.3** e **Java 25**. Jar: `disabilities-1.3.0.jar` nelle [Releases](../../releases) (nella 1.3.0 c'è la modalità **Tutte le disabilità insieme**, qui sotto; dalla 1.2.0 le disabilità sono 33, **ognuno ne riceve 3 a caso e ogni 10 minuti vengono sostituite da altre 3**, e si gioca anche insieme a [Minecraft Letale](#minecraft-letale-modsminecraft-letale); nella 1.1.0 se ne sceglievano da 2 a 4; la 1.0.0 non faceva cliccare le carte nella scelta). Va installata sul server **e da tutti i giocatori**: chi entra senza la mod viene rimandato indietro con un messaggio.

- **Alla prima entrata ognuno riceve 3 disabilità a caso** (dalla 1.2.0): le carte si mescolano sullo schermo e vengono girate una alla volta. Finché la scena non è finita non puoi essere ferito.
- **Ogni 10 minuti cambiano**: a tutti vengono **tolte** le disabilità che hanno e **date altre 3 a caso** (non si sommano). Il tempo che manca è sotto le tue icone in alto a sinistra; negli ultimi 10 secondi parte il conto alla rovescia grande, poi la scena "CAMBIO!": le carte vecchie si girano, il mazzo si mescola e arrivano le nuove (sotto ognuna c'è scritto se *era di* un altro giocatore o se è *nuova*). Le nuove sono diverse da quelle che avevi, e due giocatori non hanno mai la stessa. In chat compaiono le mani nuove di tutti. Il conto si ferma se nessuno ha disabilità, se qualcuno sta ancora scegliendo o mentre Minecraft Letale mostra la morte o il risveglio.
- **Si possono ancora scegliere** come nella 1.1.0: con `/gamerule disabilities:random false` alla prima entrata è obbligatorio scegliere da 2 a 4 disabilità su 33, da una schermata che non si può chiudere (finché scegli non puoi essere ferito). Clicca una carta per prenderla e di nuovo per lasciarla; passandoci sopra leggi cosa cambia per te e cosa vedono gli altri. *Conferma* si accende quando ne hai almeno 2; con 4 le altre carte si spengono. *Casuale* completa la tua scelta fino a 2 (o, se ne hai già abbastanza, ne pesca altrettante a caso). Il minimo e il massimo li cambiano gli operatori con due gamerule (vedi sotto). Anche così, ogni 10 minuti arrivano 3 disabilità nuove a caso (con `reroll_minutes 0` si tengono quelle scelte).
- **Ognuno le sue**: due giocatori non possono avere la stessa disabilità. Nella scelta le carte già prese sono segnate *PRESA*; alcune coppie non vanno insieme (cieco + miope, sedia a rotelle + stampelle, stampelle + un braccio solo, gigante + nano, sordo + iperacusia, cieco da un occhio + strabismo, sedia a rotelle + ossa di vetro, narcolessia + sonnambulismo...). Se le carte libere non bastano più (8 giocatori con 4 disabilità a testa ne vorrebbero 32), chi sceglie può prendere anche quelle degli altri e gli compare un messaggio.
- Quando qualcuno sceglie, in chat compare per tutti: "*Mario ha scelto: ♿ Paraplegia, 🔇 Sordità e 👁 Strabismo*" (passa sopra i nomi per la descrizione).
- **Le icone delle disabilità** stanno dopo il nome di ognuno: sopra la testa, nella lista giocatori (Tab), in chat e nei messaggi di morte. Le tue sono anche in alto a sinistra.
- Gli effetti sulla vista restano anche nascondendo l'HUD (F1) e in terza persona: niente trucchi.

**Tutte insieme** (dalla 1.3.0, per il video «Minecraft ma abbiamo tutte le disabilità»): `/disabilita tutte`, o `/vincoli tutte`.

- **Ognuno ha tutte e 33 le disabilità.** Quelle che non possono stare insieme (nano e gigante, cieco e miope, sedia a rotelle e stampelle, sordo e iperacusia...) **si danno il cambio ogni 2 minuti**, tutte nello stesso momento: al lavoro ce ne sono da 17 a 24, le altre riposano. Chi ha aspettato di più entra per primo.
- **A ogni morte ne butti via una, a scelta, per sempre**: quando rinasci si apre la schermata con tutte le tue carte (un clic e *Butta via*, oppure doppio clic). Non si può chiudere, e finché non scegli non possono farti male. La carta si spezza in due; agli altri compare «*Luigi butta via: Parkinson ×31*». Chi le butta tutte è *GUARITO*.
- **Si vede sempre tutto**: a destra l'elenco di quelle al lavoro, sotto quelle a riposo e quanto manca al cambio; sopra la testa degli altri tutte le loro icone e, accanto al nome, quante gliene restano (*Mario ×31*). Queste scritte restano leggibili anche per chi è dislessico.
- **Si può giocare davvero**: tutte insieme non rallentano mai sotto il 60% della velocità normale, un salto da un blocco si fa sempre (tranne in sedia a rotelle), tra un attacco e l'altro (sonni, blocchi, inciampi, mano aliena, sonnambulismo) passano almeno 8 secondi, e il sole ferisce gli albini solo fino a 2 cuori. Bastone, inalatore, bende e penna di insulina non cadono quando muori: li ritrovi quando rinasci.
- **Verso il drago**: in alto a sinistra la guida a icone delle altre sfide, e il tipo di mondo **Disabilità Veloce** (villaggio, portale in rovina con ossidiana e acciarino, fortezza e roccaforte vicini, metà degli occhi già nel portale dell'End). Morto il drago si ferma il tempo e un pannello dice in quanto ce l'avete fatta e con quante disabilità ancora addosso.
- **Il file** `config/disabilita/tutte.json` ha tutto spiegato: ogni quanti secondi cambiano turno, quante se ne buttano a ogni morte, i secondi tra un attacco e l'altro, la velocità minima, se il sole può uccidere, quelle da non dare. Si rilegge da solo.
- Resta tutto dopo la morte, un cambio di dimensione, l'uscita dal gioco e il riavvio del server. I comandi in una pagina: [`mods/disabilities/COMANDI.md`](mods/disabilities/COMANDI.md).

| Disabilità | Cosa cambia per te | Cosa vedono gli altri |
|---|---|---|
| Cecità | Vedi solo a 3 blocchi, cielo compreso; chi fa rumore si illumina per un attimo. Col **bastone bianco** (tasto destro) per qualche secondo vedi intorno | Occhiali scuri, il bastone che batte a terra mentre cammini |
| Acromatopsia | Tutto in bianco e nero, inventario compreso | Occhiali con le lenti rosa |
| Miopia grave | Oltre pochi blocchi è tutto sfocato | Occhiali spessi |
| Cieco da un occhio | Metà sinistra dello schermo buia | Benda sull'occhio |
| Albinismo | Di giorno all'aperto il sole ti abbaglia e, senza elmo, ti brucia | Capelli bianchi e pelle pallidissima (dalla tua skin); fumi al sole |
| Sordità | Nessun suono, neanche la musica | Apparecchi acustici |
| Mutismo | Non puoi scrivere in chat (né /msg, /me...): fai i **gesti** col tasto **G** (Ciao, Sì, No, Vieni qui, Aiuto, Pericolo, Grazie, Seguimi) | Il gesto con le braccia, un fumetto sopra la testa e una riga in chat per chi è vicino |
| Dislessia | Tutte le scritte hanno le lettere che si mescolano (menu, chat, cartelli, inventario) | I tuoi messaggi in chat arrivano con le lettere scambiate |
| Paraplegia | Sedia a rotelle: niente salti, niente scale a pioli, liane o impalcature; più basso. La vedi anche in prima persona | Seduto sulla sedia, le ruote girano mentre ti muovi |
| Gamba amputata | Stampelle: più lento, niente corsa, salti bassi; **per usare le mani devi fermarti** | Una gamba sola e le stampelle che dondolano |
| Braccio amputato | Niente mano secondaria; archi, balestre, tridenti e lance non si usano; scavi più piano | Un braccio solo |
| Nanismo | Alto la metà, braccia corte (arrivi meno lontano), più lento | Sei piccolissimo |
| Obesità | Più lento, fame doppia, dopo 4 secondi di corsa hai il fiatone, le cadute fanno più male; però ti spostano meno | Corporatura enorme, fiatone e sudore |
| Parkinson | La mira trema sempre; ogni tanto le gambe si bloccano e ti scivola di mano quello che tieni | Testa e braccia che tremano |
| Narcolessia | Ogni 3-6 minuti ti addormenti di colpo per qualche secondo (schermo nero), a volte anche quando vieni colpito. Un amico ti sveglia col tasto destro | Crolli a terra, russi, "Zzz" sopra la testa |
| Sindrome di Tourette | Tic: scatti della testa, salti, colpi nel vuoto (a volte colpisci davvero chi hai davanti), giravolte, ammiccamenti, versi e parole a caso | Vedono i tic, sentono i versi, leggono le parole in chat e nel fumetto ("PATATA!") |
| Amnesia | Niente F3 (coordinate), niente libro delle ricette e niente segnalini dei compagni; i nomi degli altri diventano "???"; ogni 5-9 minuti l'inventario si rimescola | Ti gratti la testa sotto un "?" |
| Vertigini | Il mondo ondeggia, vicino ai burroni gira tutto (e lo zoom impazzisce), cammini storto e ogni tanto inciampi | Barcolli e inciampi |
| Asma | Correre, saltare, nuotare e arrampicarti ti tolgono il fiato (le bollicine dell'aria); senza fiato vedi buio ai lati e rallenti. Hai un **inalatore** | Il respiro che fischia, la mano sul petto |
| Emofilia | Ogni ferita continua a sanguinare (e intanto non guarisci) finché non usi una **benda** | Gocce di sangue, la mano sulla ferita; puoi fasciarli tu (tasto destro con la benda) |
| Allergia | Vicino a fiori, erba, foglie e animali starnutisci: la testa scatta, gli occhi lacrimano e a volte ti cade quello che tieni | Starnuti fortissimi |
| Gigantismo *(1.1.0)* | Alto 2,4 blocchi: arrivi più lontano, sali i blocchi senza saltare, ti spostano meno. Ma hai più fame, **nelle porte e nei cunicoli alti 2 passi solo accovacciato**, sbatti la testa sui soffitti bassi (un po' di danno e le stelline) e le cadute fanno più male. I passi fanno tremare la tua visuale | Enorme; i passi rimbombano e alzano la polvere, e quando atterra da un salto o da una caduta **trema lo schermo a tutti quelli vicini** |
| Strabismo *(1.1.0)* | **Vedi doppio**: una seconda immagine si sposta di continuo accanto a quella vera. Un colpo su quattro va a vuoto | Occhi storti che guardano ognuno per conto suo |
| Iperacusia *(1.1.0)* | Senti tutto più forte e più lontano. Un rumore forte fa male: un'esplosione o un tuono entro 25 blocchi, una campana, un ruggito, un urlo o un corno entro 13, oppure tanto rumore insieme (una rissa, vetri rotti, note, pistoni). Ti tappi le orecchie, senti un fischio, il resto si sente ovattato e per qualche secondo sei lentissimo | Enormi cuffie arancioni; si tappa le orecchie e urla "TROPPO FORTE!" |
| Cifosi *(1.1.0)* | Sei curvo (più basso: passi nei buchi alti un blocco e mezzo), un po' più lento, **non riesci a guardare in alto** e sulla gobba non ti sta la corazza (né l'elitra). Ogni 2-5 minuti **la schiena si blocca** per qualche secondo: non ti muovi | Piegato in avanti con la gobba; quando la schiena si blocca si tiene i reni |
| Mano aliena *(1.1.0)* | Ogni minuto o due **la mano libera fa di testa sua**: ti prende a schiaffi, lancia via quello che tieni, dà un pugno a chi ti sta vicino, gli ruba quello che ha in mano, saluta, ti trascina di lato, ti copre gli occhi | Un guanto verde con un occhio; la mano si muove da sola e combina guai |
| Analgesia *(1.1.0)* | Non senti dolore: **al posto dei cuori vedi "? ? ?"**, quando ti colpiscono lo schermo non si muove, non senti i tuoi lamenti e non vedi il fuoco se bruci. Devi chiedere agli altri come stai | Più è ferito, più si riempie di lividi e sangue (e perde sangue quando sta per morire), ma dice "Non mi sono fatto niente!" |
| Ossa di vetro *(1.2.0)* | Ogni caduta che fa male **ti rompe una gamba** (CRACK!), un colpo forte (2 cuori) può romperti un braccio. Il gesso resta 2 minuti: con una gamba ingessata vai **con le stampelle**, lento e senza correre (fermati per usare le mani); con un braccio al collo quella mano non tiene niente, con due non usi le mani | Il gesso bianco pieno di firme, il braccio al collo, le stampelle; "CRACK!" sopra la testa |
| Diabete *(1.2.0)* | Lo zucchero nel sangue (accanto alla barra degli oggetti) scende piano, più in fretta se corri, nuoti o combatti: **mangia dolci** (zucchero, miele, biscotti, torte, mele, anguria, bacche...; il resto del cibo lo alza meno). Sotto 70 tremi e vedi peggio, **sotto 40 svieni**: resti a terra finché un amico non ti imbocca. Sopra 260 ogni tanto ti fa male e ti viene la nausea: la **penna di insulina** (tasto destro) lo abbassa, ma troppa insulina lo manda giù | Il sensore sul braccio; quando lo zucchero è basso trema e dice "ZUCCHERO..."; svenuto a terra con "x_x" sopra la testa: **imboccalo** (tasto destro con qualcosa da mangiare in mano, meglio un dolce) |
| Claustrofobia *(1.2.0)* | Nei posti chiusi (gallerie, grotte, stanze piccole) il panico sale: la vista si stringe e il cuore batte. Al massimo **attacco di panico**: per 5 secondi non usi le mani. All'aperto passa | Si prende la testa tra le mani, trema e urla "FATEMI USCIRE!" |
| Emicrania *(1.2.0)* | Ogni tanto (più spesso con la luce forte) **l'aura**: per 20 secondi una mezzaluna che scintilla ti copre la vista. Poi il **mal di testa** per 35 secondi: più lento, scavi e colpisci peggio, niente corsa e la luce ti abbaglia. Al buio passa prima | Si strofina gli occhi, poi si tiene la fronte con la borsa del ghiaccio in testa: "LA TESTA..." |
| Cinetosi *(1.2.0)* | Girarti di colpo, la barca, il carrello, l'elitra, le cadute, il nuoto e i salti di corsa ti fanno venire la nausea: lo schermo diventa verde e ondeggia. Quando è troppa **vomiti**: perdi un po' di cibo (la fame scende) e ti gira tutto. Stare fermo la fa passare | Verde in faccia, si tiene la pancia e vomita: "BLEAH!" |
| Sonnambulismo *(1.2.0)* | Ogni tanto (più spesso di notte) **ti addormenti in piedi e cammini da solo** a occhi chiusi per 10-16 secondi: non comandi né i passi né lo sguardo. Ti fermi davanti a muri, lava e burroni. Ti svegli dove sei finito, o prima se un amico ti sveglia | Cammina con le braccia avanti, il berretto da notte e la mascherina, "Zzz..." sopra la testa: **sveglialo col tasto destro** |

- **Oggetti** (in Creativa nella scheda *Strumenti e utilità*; bastone, inalatore e penna di insulina te li dà la mod quando ti arriva la disabilità, e te li ridà quando rinasci):
  - **Bastone bianco**: `bastone` + `bastone` + `colorante bianco`;
  - **Inalatore** (16 spruzzi): `lingotto di ferro` + `ampolla di vetro`;
  - **Benda** (×2): `carta` + `carta` + `filo`;
  - **Penna di insulina** (20 iniezioni, dalla 1.2.0; ce l'ha già chi ha il diabete): `pepita di ferro` + `ampolla di vetro`.
- **Comando** `/disabilita`:
  - per tutti: `/disabilita` (le tue), `/disabilita lista` (di tutti), `/disabilita info <disabilità>`;
  - da operatore: `scegli [giocatori]` (fa riscegliere), `assegna <giocatori> <prima> [seconda] [terza] [quarta] [quinta] [sesta]`, `casuale [giocatori] [quante]`, `togli <giocatori>` (nessuna disabilità, per esempio per chi fa le riprese), `evento <nome> [giocatori]` per far succedere subito un episodio: `sonno`, `sveglia`, `tic`, `starnuto`, `inciampo`, `blocco`, `dimenticanza`, `ferita`, `fiato`, e dalla 1.1.0 `botta` (il gigante sbatte la testa), `tonfo` (il gigante atterra), `dolore` (iperacusia), `schiena` (la schiena si blocca), `mano` (la mano aliena fa una cosa a caso), `schiaffo`, `lancio`, `pugno`, `furto`, `saluto`, `strattone`, `occhi` (una cosa precisa della mano aliena), e dalla 1.2.0 `frattura`, `frattura_gamba`, `frattura_braccio`, `gesso_via` (ossa di vetro), `zucchero_basso`, `zucchero_alto`, `svenimento`, `insulina` (diabete), `panico`, `aura`, `mal_di_testa`, `nausea`, `vomito`, `sonnambulo`, `risveglio`;
  - da operatore, dalla 1.3.0: `tutte` (si comincia), `tutte ferma`, `tutte pausa`, `tutte riprendi`, `tutte turno [tra <secondi>]`, `tutte togli <giocatori> <quale>`, `tutte rimetti <giocatori> <quale>`, `tutte stato`, `tutte tappa <avanti|indietro|numero>`, `tutte ricarica`, `tutte ripristina`; `mondo` e `vai <villaggio|portale|fortezza|roccaforte|end>` nel mondo *Disabilità Veloce*. Mentre c'è «Tutte» gli altri modi aspettano.
  - da operatore, dalla 1.2.0: `cambio` (dice tra quanto arriva il prossimo cambio), `cambio ora` (subito), `cambio pausa`, `cambio riprendi`, `cambio tra <secondi>`, `cambio stato`; `casuale [giocatori] [quante]` dà a qualcuno una mano nuova a caso, con la scena delle carte.
  - I nomi da usare: `cieco`, `acromatopsia`, `miope`, `monocolo`, `albino`, `sordo`, `muto`, `dislessico`, `sedia`, `stampelle`, `monco`, `nano`, `obeso`, `parkinson`, `narcolessia`, `tourette`, `amnesia`, `vertigini`, `asma`, `emofilia`, `allergia`, `gigante`, `strabico`, `iperacusia`, `gobbo`, `mano`, `insensibile`, `ossa`, `diabete`, `claustrofobia`, `emicrania`, `cinetosi`, `sonnambulo` (il tab li suggerisce).
- **Gamerule** (dalla 1.2.0): `/gamerule disabilities:random true` (le disabilità arrivano a caso; `false` = ognuno le sceglie), `/gamerule disabilities:per_player 3` (quante a testa quando arrivano a caso, da 1 a 6), `/gamerule disabilities:reroll_minutes 10` (ogni quanti minuti vengono sostituite da altre a caso; 0 = mai).
- **Gamerule** della scelta: `/gamerule disabilities:min_picks 2` e `/gamerule disabilities:max_picks 4` (quante disabilità sceglie ognuno con `random false`, da 1 a 6: per esempio 3 e 3 = tre a testa; valgono per le scelte dopo, chi ha già scelto si fa riscegliere con `/disabilita scegli`), `/gamerule disabilities:unique false` (disabilità ripetibili), `/gamerule disabilities:reroll_on_death true` (quando muori riscegli), `/gamerule disabilities:episodes false` (mette in pausa sonni, tic, starnuti, blocchi, inciampi, dimenticanze, schiena bloccata, mano aliena, aure, attacchi di panico e sonnambulismo).
- **Insieme a Minecraft Letale** (dalla 1.2.0): mettete tutte e due le mod sul server e nei client. Quando muore uno e ricominciate tutti, le disabilità restano (e anche il tempo che manca al prossimo cambio), i sintomi in corso finiscono e bastone, inalatore, bende e penna di insulina tornano nell'inventario vuoto. Durante il filmato della morte e il risveglio le disabilità aspettano (niente sonni, tic o svenimenti mentre sei a terra a occhi chiusi) e il cambio non arriva; le vostre icone stanno sotto la guida di Letale in alto a sinistra.
- In live: la mod non può spegnere il vostro microfono su Discord, quindi chi è muto o sordo deve stare al gioco.
- **Se Minecraft si chiude da solo mentre carica** (con schede NVIDIA, codice `-1073741819` / `0xC0000005` nel log, senza errori Java): si rompe il driver video mentre il gioco prepara la grafica. Nelle impostazioni *Video* scegliete **Vulkan** come API grafica (o mettete `preferredGraphicsBackend:"vulkan"` in `options.txt`), oppure nel Pannello di controllo NVIDIA spegnete *Threaded optimization* per `javaw.exe`; con MultiMC conviene Prism Launcher.

### Filo Rosso (`mods/filo-rosso/`)

![La scelta dell'anima gemella, il filo, la caduta, a terra e Recisione](docs/filo-rosso-preview.png)

![Dalla 1.1.0: la ruota del legame, i poteri dei livelli 6-10, il Teatro e il Burattinaio](docs/filo-rosso-1.1-preview.png)

Per **Fabric 26.3**: serve **Fabric API 0.163.0+26.3** e **Java 25**. Jar: `filorosso-1.1.1.jar` nelle [Releases](../../releases). Va installata sul server **e da tutti i giocatori** (chi entra senza la mod viene rimandato indietro con un messaggio).

Ognuno è legato alla sua anima gemella da un **filo rosso del destino lungo 6 blocchi**, che tutti vedono: non potete allontanarvi, e il filo diventa uno strumento.

- **La scelta**: alla prima entrata si apre *Il Filo Rosso del Destino* con tutti i giocatori online. Clicca su chi vuoi: riceve la proposta (*Sì, lo voglio* / *No, grazie*). Se anche l'altra persona ha scelto te, il filo vi lega subito. La schermata si chiude con *Più tardi* e si riapre con **J**. Per lasciarvi: **J** → *Lasciarsi* (l'altra persona deve accettare).
- **Il filo**: chi si allontana trascina l'altro; **chi si accovaccia tiene fermo** l'altro. Se il partner cade da un burrone resta **appeso al filo** senza danno da caduta e può **arrampicarsi tenendo premuto Salto** (accovacciati per reggerlo, altrimenti ti tira verso il bordo). Teso, il filo **colpisce i mostri** che attraversa. Se uno dei due prende una perla di ender o un portale, l'altro viene portato con sé.
- **Livelli del legame** (l'affinità cresce stando vicini, combattendo insieme, imboccandovi col tasto destro, dormendo vicini, salvandovi): 1 *Filo*, 2 *Nastro* (sblocca **Tira a te**, tasto **Y**), 3 *Treccia* (**Dono del cuore**, tasto **U**: regali due cuori), 4 *Filo d'oro* (**Raggiungi**, tasto **I**: voli dal partner, ovunque sia), 5 *Filo di stelle* (il filo brilla e colpisce più forte). Il filo cambia aspetto a ogni livello. Colpire lo stesso mostro insieme è un **colpo di coppia**: fa più danno.
- **Livelli 6-10 (dalla 1.1.0)**: altri cinque livelli, ognuno con un potere nuovo più d'impatto. I nuovi poteri si usano dalla **ruota del legame** (tasto **B**): tieni premuto B, punta il potere col mouse e lascia; oppure un tocco su B e poi clic o il numero (1-8). Nella ruota ci sono anche i primi tre, che restano anche su Y, U, I; ai nuovi si può dare un tasto loro nei Controlli.

  | Livello | Affinità | Potere | Ricarica | Cosa fa |
  |---|---|---|---|---|
  | 6 *Filo di brace* | 2100 | **Fionda** | 20 s | il filo vi lancia tutti e due dove guardi (circa 12 blocchi in alto e 13 avanti), senza danno da caduta; all'atterraggio 6 di danno ai mostri entro 3,5 blocchi, che vengono scagliati via |
  | 7 *Filo di cristallo* | 2700 | **Laccio** | 25 s | lanci il filo fino a 24 blocchi: un mostro resta legato e fermo per 6 secondi (e ogni vostro colpo su di lui è un colpo di coppia), un amico viene tirato a te, un boss rallenta |
  | 8 *Filo d'aurora* | 3400 | **Cupola** | 90 s | una cupola di fili intrecciati (raggio 5,5 blocchi, 10 secondi): i mostri vengono spinti fuori, le frecce rimbalzano lontano, dentro prendete un quarto dei danni e vi rigenerate |
  | 9 *Filo di cometa* | 4200 | **Bacio** | 2 min | lo scegliete tutti e due entro 10 secondi, a meno di 8 blocchi: vi baciate e un'onda di cuori fa 24 di danno a tutti i mostri entro 12 blocchi, vi cura del tutto e vi dà Assorbimento II per 30 secondi |
  | 10 *Filo del destino* | 5100 | **Eterni** | 8 min | per 20 secondi tutti e due: volate (doppio salto), Forza II, Resistenza II, Velocità, ali di fili luminosi, **non potete morire** (e se il partner era a terra si rialza), il filo brucia tutto quello che tocca; alla fine scendete piano |

  Bacio ed Eterni consumano la ricarica di tutti e due. Ogni livello ha un filo diverso: brace che arde, cristallo, aurora, cometa con le stelle, rosso e oro del destino.
- **Vita condivisa**: la coppia ha **una vita sola**. Quello che perde uno lo perde anche l'altro, e quando uno si cura (cibo, pozioni, rigenerazione) si cura anche l'altro.
- **A terra, non morti**: un colpo mortale non uccide: chi lo prende cade a terra e il partner resta con **mezzo cuore**. Hai 30 secondi: il partner ti rialza accovacciandosi accanto a te (o tenendo premuto il tasto destro su di te). Se non arriva in tempo muori davvero, e rinasci accanto a lui o lei; se intanto colpiscono anche lui, cadete tutti e due.
- **Il destino della live**: a ogni avvio del server ogni coppia riceve un destino a caso: *Classico*, *Elastico* (il filo si allunga fino a 9 blocchi e vi riporta indietro), *Fuoco* (il filo incendia i mostri, vicini non temete il fuoco), *Magnetico* (vi attirate), *Scambio* (ogni 5 minuti vi scambiate di posto), *Geloso* (se qualcuno si avvicina troppo alla tua dolce metà il filo ti trascina lì), *Scudo* (vicini, entro 4 blocchi, prendete un terzo di danni in meno), *Gemelli* (dalla 1.1.0: quello che sente uno lo sente anche l'altro, pozioni, veleni, mele d'oro, fari).
- **Capricci del destino**: ogni 20 minuti, per qualche minuto, succede qualcosa a tutti i fili: *Filo corto* (3 blocchi), *Tutti in catena*, *Libertà* (niente filo), *Scambio di coppia*, *Momento romantico* (affinità ×3), *Litigio* (il filo vi allontana), *Tempesta d'amore* (fulmini lungo i fili all'aperto), e dalla 1.1.0 *Pioggia di cuori* (per 2 minuti e mezzo cadono cuori luminosi intorno alle coppie: si prendono solo in due, vicini, e danno affinità e vita) e *Ballo di coppia* (per 2 minuti suona un valzer intorno a ogni coppia: accovacciatevi a tempo tutti e due, vicini, e l'affinità sale).
- **Imprese di coppia**: ogni live 3 sfide uguali per tutte le coppie (per esempio *Uccidete 20 mostri*, *Pescate 6 pesci*, *Salvate il partner da una caduta 3 volte*): la prima coppia che ne finisce una prende 3 punti, la seconda 2, le altre 1. La classifica *Coppie* è a destra; le imprese sono anche in alto a sinistra. Dalla 1.1.0 ci sono anche le imprese dei poteri nuovi, estratte solo quando tutte le coppie hanno quel potere: *Atterrate con la Fionda su 5 mostri*, *Uccidete 3 mostri legati con il Laccio*, *Respingete 10 frecce con la Cupola*, *Colpite 6 mostri con un Bacio*, *Uccidete 8 mostri da Eterni*.
- **Recisione, la Marionetta**: di notte arrivano gli **Spaiati**, figure nere senza volto con le forbici, che tagliano i fili per qualche secondo e lasciano **schegge di cuore**. Con 8 schegge intorno a un blocco d'oro si fa il **Cuore infranto**: usato di notte all'aperto suona una **campana** che sente tutto il server, e dal terreno esce **Recisione**, una marionetta gigante di corda nera intrecciata, alta 10 blocchi, fatta dei fili di tutte le coppie che si sono spezzate (nello stile dei boss di *The Broken Script*): al posto della testa una gabbia di ferro arrugginito con tre occhi rossi vuoti dentro, al posto del cuore un nodo di filo rosso che brilla tra le crepe, braccia fino alle ginocchia e dita lunghe. I fili che la reggevano sono stati tagliati, ma salgono ancora dalle spalle: li usa come una **frusta**, due sferzate davanti a sé. Cammina a passi lenti e storti, trascinando un piede. Attacca anche con un **anello di radici**, con **missili neri dal cielo** (un cerchio rosso a terra mostra dove cadono), con **mani che escono dal terreno** sotto di voi e vi strappano dal partner, con la **campana** che rovescia la gravità e chiama gli Spaiati; se vi allontanate sparisce e riappare vicino. Intorno le glitchano scatole nere, ogni tanto salta un fotogramma o la sua luce si spegne; a 2/3 e a 1/3 della vita suona la campana e diventa più veloce, all'ultimo terzo anche più grande. Quando muore i fili si spezzano e crolla a terra come una marionetta, poi si disfa in polvere. Vicino a lei lo schermo si riempie di disturbi. Le fanno davvero male **solo i colpi di coppia**. Chi la sconfigge riceve un **Cuore d'oro**. Il modello è un file Blockbench con texture, animazioni e anteprime in [`mods/filo-rosso/blockbench/`](mods/filo-rosso/blockbench/ISTRUZIONI.md).
- **Il Teatro e il Burattinaio (super boss, dalla 1.1.0)**: Recisione era solo una marionetta. Chi la sconfigge riceve il **Cuore d'oro**: usatelo con la vostra anima gemella vicina (entro 8 blocchi) e il filo vi solleva fino al **Teatro**, una dimensione tutta sua: un teatro enorme e buio sospeso nel nulla, con il sipario di velluto rosso, le candele della ribalta, una platea piena di **spettatori neri senza volto** che girano la testa verso di voi, fili rossi che pendono dal buio e cenere che cade. Sul palco c'è la **luce fantasma**: spegnetela (tasto destro) e lo spettacolo comincia. Il sipario si apre e dal buio scende appeso ai suoi fili **il Burattinaio**, quello che teneva i fili di Recisione: una figura alta come un palazzo in un lungo cappotto nero sfilacciato, che non tocca mai le assi, con una **maschera di porcellana** crepata a tre occhi rossi che piangono sangue, braccia lunghissime e in ogni mano un bilancino da marionetta con quattro fili e una bambolina in fondo. Anche lui è una marionetta: tre fili gli salgono dalla testa nel buio.
  - **Fili che comandano**: alza il bilancino e frusta i fili su uno di voi, che diventa una **marionetta**: cammina a scatti verso la sua anima gemella e la colpisce, senza poter fare niente. Per liberarlo il partner deve **colpire 3 volte il nodo** rosso sopra la sua testa (1 volta con le forbici degli Spaiati), oppure tirarlo via con *Tira a te* o con il *Laccio*. Se nessuno lo libera, il Burattinaio lo solleva e lo lascia cadere.
  - **Calata**: si lascia cadere sulle assi e sbatte le mani davanti a sé (8-10 di danno e vi scaglia via); subito dopo resta giù un momento e prende più danni.
  - **Pioggia di fili**: alza le braccia e dal buio cadono fili rossi come lance dove siete voi (un cerchio rosso a terra avvisa; 5 di danno).
  - **Buio** (dal secondo atto): le luci si spengono, quando tornano è dietro uno di voi, e in platea qualcuno si è alzato e scende verso il palco.
  - **Salto**: se vi allontanate sparisce e riappare vicino.
  - A 2/3 della vita comincia il **secondo atto**, a 1/3 il **terzo** ("le marionette siete voi": due marionette alla volta, più veloce). La vita è di 450 per ogni coppia nel Teatro (almeno 900). Come Recisione, gli fanno davvero male **solo i colpi di coppia**: colpitelo uno subito dopo l'altro, entro un secondo (con una spada da 8 di danno, da soli fate 0,6; il colpo di coppia al livello 10 ne fa 17).
  - Quando muore i suoi fili si spezzano: crolla sulle assi come una marionetta, la maschera si stacca e cade, poi si disfa in polvere nera. La platea **applaude** (nel buio si accendono tutti i loro occhi bianchi), il sipario si chiude, compare **FINE** e dopo qualche secondo tutti tornano a casa, dove erano prima di salire. Ogni coppia che l'ha colpito prende punti (10 con almeno 5 colpi di coppia, se no 4) e 400 di affinità; tutti ricevono la **Maschera del Burattinaio**.
  - Nel Teatro non si rompe e non si costruisce niente. Chi muore lassù rinasce accanto al partner (se è ancora nel Teatro). Il Cuore d'oro usato nel Teatro vi riporta a casa. In modalità Pacifica i boss non si presentano.
  - Il modello è un file Blockbench con texture, animazioni e anteprime: [`mods/filo-rosso/blockbench/ISTRUZIONI_BURATTINAIO.md`](mods/filo-rosso/blockbench/ISTRUZIONI_BURATTINAIO.md).
- **La Maschera del Burattinaio** si indossa in testa. Accovacciati e colpisci un amico: per 3 secondi cammina verso di te come una marionetta, con i fili che scendono dalla tua mano (una volta al minuto; il suo partner può tagliare i fili).
- **HUD** in alto a sinistra: il partner (faccia, vita, distanza e direzione), il livello, le abilità con i loro tasti (sotto, la riga della ruota con le ricariche), le imprese; in alto l'evento in corso. Il cuore della coppia compare dopo i nomi (sopra la testa, in chat, nella lista Tab).
- **Comando** `/filo`: per tutti `/filo` (la tua coppia) e `/filo lista`; da operatore `lega <giocatore> <giocatore>`, `slega <giocatore>`, `casuale` (coppie a caso tra chi è single), `livello <giocatore> <1-10>`, `affinita <giocatore> <quanta>`, `destino [<tipo> <giocatore>]`, `evento <corto|catena|liberta|scambio|romantica|litigio|tempesta|cuori|ballo|fine>`, `nuovalive`, `imprese`, `punti <giocatore> <punti>`, `taglia <giocatore>`, `boss`, `boss attacco <frusta|radici|missili|presa|campana|salto>` e `boss fase <2|3>` (per provarlo o per i video), `servo`; per il Teatro `teatro` (vai o torna), `teatro ricostruisci`, `burattinaio` (porta su e fa iniziare lo spettacolo), `burattinaio attacco <fili|calata|pioggia|buio|salto>`, `burattinaio fase <2|3>`, `burattinaio fine` (rimette tutto com'era).
- **Gamerule**: `filorosso:length` (lunghezza del filo, 6), `filorosso:events` e `filorosso:event_minutes` (20), `filorosso:revive_seconds` (30, 0 = niente "a terra"), `filorosso:servants` (Spaiati di notte), `filorosso:thread_hits` (il filo colpisce i mostri).
- I tasti J, Y, U, I e B sono scelti per non scontrarsi con Iris e Simple Voice Chat; si cambiano nei Controlli (lì si può dare un tasto anche a Fionda, Laccio, Cupola, Bacio ed Eterni).
- **Grafica senza sbattimenti**: su Windows, con l'API grafica *Predefinita*, la mod fa partire il gioco con **Vulkan** (alcuni driver NVIDIA si chiudono caricando in OpenGL). Se un avvio si blocca mentre carica, quello dopo prova da solo l'altra API.

### Chiappe Colossali (`mods/chiappe-colossali/`)

![Le chiappe dal livello 0 al 25 e la scoreggia atomica](docs/chiappe-colossali-preview.png)

Per **Fabric 26.3**: serve **Fabric API 0.163.0+26.3** e **Java 25**. Jar: `chiappe-1.0.0.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori (chi non ce l'ha non vede le chiappe).

- **Le chiappe**: ogni giocatore ha due grosse chiappe tonde, vestite con i pantaloni della sua skin. A **ogni livello di esperienza crescono** (circa del 13% a livello): al livello 0 sono già bei mezzi blocchi, al **livello 25 sono colossali, 10 blocchi di diametro per chiappa**, appoggiate a terra con il giocatore nella fessura. Dopo il 25 non crescono più; se perdi livelli (incantando o morendo) si sgonfiano.
- **Ballano**: rimbalzano a ogni passo, quando salti e atterri, quando ti giri, quando parti e ti fermi; quelle grandi sono più lente e pesanti. Quando sali di livello si gonfiano con un *boing*. Si vedono anche da lontano, e in terza persona la telecamera si allontana man mano che crescono.
- **La scoreggia** (tasto **Z**): le chiappe si stringono, poi esce una nuvola di gas verde che colpisce **tutto quello che c'è intorno** (mob, giocatori, il drago), lo respinge e gli dà la Nausea. Raggio e danno crescono con il livello:

  | Livello | Chiappe (diametro) | Raggio | Danno |
  |---|---|---|---|
  | 0 | 0,45 blocchi | 2,8 blocchi | 2 (1 cuore) |
  | 5 | 0,8 | 3,1 | 5 |
  | 10 | 1,6 | 3,7 | 12 |
  | 15 | 2,9 | 4,7 | 31 |
  | 20 | 5,4 | 6,5 | 77 |
  | 24 | 8,8 | 9,1 | 159 |
  | **25** | **10** | **10** | **1000** |

  Il danno è pieno fino a 3/5 del raggio, poi scende fino a metà sul bordo. Non colpisce chi scoreggia né i suoi animali.
- **Al livello 25 è atomica**: esplosioni, un fungo di gas sopra le chiappe, lo schermo che trema a chi è vicino, e **l'Ender Dragon muore con una scoreggia** (al livello 24 resta vivo, con 41 di vita su 200).
- **In aria fa da razzo**: ti spinge in alto (oltre 4 blocchi con un salto) e azzera il danno da caduta.
- Ricarica da 2 secondi (livello 0) a 4,5 (livello 25), con una barretta sotto il mirino; ogni scoreggia fa venire un po' di fame. Suoni sintetizzati, dalle scoreggette alle atomiche (che si sentono da lontanissimo). Messaggio di morte: *Luigi è stato steso dalla scoreggia di Mario*.
- In 26.3 la **G** è già di vanilla (azioni rapide), per questo il tasto è la **Z**; si cambia nei Controlli, categoria *Chiappe Colossali*.

### Frusta Imperiale (`mods/frusta-imperiale/`)

![La frusta da ferma, la frustata, lo Schiocco Imperiale e chi finisce in ginocchio](docs/frusta-imperiale-preview.png)

Una frusta di pelle nera lunga da 5 a 6 blocchi, per **Forge 1.20.1** (47.x). Jar: `frusta-1.0.1.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori.

- **Ricetta** (banco da lavoro):
  ```
                     cuoio              filo
  cuoio              colorante nero     cuoio
  lingotto d'oro     cuoio
  ```
- **Da ferma** pende dalla mano e striscia per terra per tutta la sua lunghezza: ti segue quando cammini, si trascina, ondeggia quando ti giri. La vedono tutti.
- **Tasto sinistro: frustata.** Ogni volta da un'angolazione diversa (dall'alto, da destra, di rovescio, in diagonale): la frusta va indietro, poi parte in avanti con un'onda che corre fino alla punta e **schiocca** dove guardi, con un lampo, un anello d'aria e scintille. Colpisce il primo che trova sulla sua strada, fino a 5-6 blocchi.
- **Tasto destro tenuto: la fai roteare** sopra la testa, sempre più veloce (la barretta sotto il mirino si riempie in 1,5 secondi). **Lascia: Schiocco Imperiale**: la frusta si abbatte davanti a te e colpisce **tutti quelli che hai davanti** (un cono largo fino a 40° per lato), li scaraventa via e li solleva, con un'esplosione d'aria, un'onda d'urto per terra e lo schermo che trema. Se lasci subito parte una frustata normale.
- **Accovacciato + tasto destro: presa.** La frusta si avvolge intorno a chi hai davanti (mob o giocatore, non i boss) e con uno strattone **te lo tira ai piedi**.
- **Lo schiocco sovrasta ogni altro suono**: è fortissimo, si sente fino a 64 blocchi, e a chi è vicino abbassa per un attimo tutti gli altri suoni del gioco. Lo Schiocco Imperiale è un tuono che rimbomba per 5 secondi e si sente fino a 128 blocchi.
- **Frusta di diamante**: al banco da lavoro, 4 diamanti a croce intorno alla frusta. **Frusta di netherite**: al tavolo da forgia, modello di potenziamento + frusta di diamante + lingotto di netherite. Incantesimi e nome restano.
- **Sottomissione (I–V)**, incantesimo solo per le fruste (libri incantati, tavolo per incantesimi, incudine; in Creativa i libri I–V sono nella scheda *Combattimento*):
  - ogni livello **raddoppia il danno** (I ×2, II ×4, III ×8, IV ×16, V ×32);
  - chi viene frustato **cade in ginocchio**: non può camminare né saltare per 1 secondo (I) fino a 3 secondi (V); sopra la barra legge "In ginocchio davanti a Mario!", e tu "Luigi si inginocchia davanti a te!".

| Frusta | Lunghezza | Danno | Con Sottomissione V |
|---|---|---|---|
| Pelle nera | 5 blocchi | 4 (2 cuori) | 128 |
| Diamante | 5,5 blocchi | 6 (3 cuori) | 192 |
| Netherite | 6 blocchi | 8 (4 cuori) | **256: uccide l'Ender Dragon con una frustata** |

Il drago ha 200 di vita: la frusta di netherite con Sottomissione IV (128) e quella di diamante con Sottomissione V (192) lo lasciano vivo. Lo Schiocco Imperiale fa lo stesso danno della frustata, ma a tutti quelli che prende. La frusta non si rompe mai.

- Messaggi di morte: *Luigi è stato frustato a morte da Mario*, *Luigi è stato annientato dallo Schiocco Imperiale di Mario*.
- Config: `saves/<mondo>/serverconfig/frusta-server.toml` (`[whip]` danni delle tre fruste e spinta, `[sottomissione]` moltiplicatore per livello e ginocchio sì/no, `[imperial]` larghezza del cono e spinta, `[grab]` presa sì/no e forza) e `config/frusta-client.toml` (impugnatura che si muove in prima persona, scie, particelle, tremolio dello schermo, abbassare gli altri suoni e di quanto).

### Infezione Zombie (`mods/infezione-zombie/`)

![Gli stadi dell'infezione su una skin, il genoma che si corrompe e le bolle](docs/infezione-zombie-preview.png)

Un'infezione zombie in **5 stadi**, horror e dark, per **Forge 1.20.1** (47.x), pensata per un modpack "epidemia zombie" e per i video. Jar: `infezione-1.0.1.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori.

- **Ci si infetta solo col comando** (operatori): `/infezione infetta <giocatori>`.
- **Ogni stadio dura 5 minuti** (`/infezione durata <minuti>` per cambiarlo); dopo il quarto si diventa **zombie**.

| Stadio | Sul personaggio (lo vedono tutti) | Sullo schermo di chi è infetto | Effetti |
|---|---|---|---|
| I · Morso | morso che sanguina sulla mascella, pelle più pallida; si porta la mano al morso | il genoma comincia a corrompersi; le vene ai bordi compaiono solo quando batte il cuore (dalla 1.0.1, in tutti gli stadi, una volta ogni 30 secondi) | – |
| II · Febbre | pelle grigiastra, occhi iniettati di sangue, prime vene nere, sudore; tossisce | battito più forte | fame più veloce |
| III · Delirio | occhiaie, vene, vestiti strappati e sporchi di sangue, curvo, le prime **bolle** intorno al morso; tic e spasmi | zombie alle spalle che non ci sono, vertigini | 1 cuore in meno, Nausea a tratti |
| IV · Agonia | pelle grigia, occhi lattiginosi che **brillano al buio**, sangue dalla bocca, **bolle ovunque che si gonfiano e scoppiano**, mosche; tosse con sangue, convulsioni, svenimenti | il cuore martella, lo schermo trema, buio improvviso | 2 cuori in meno, 15% più lento |
| V · Zombie | un cadavere coperto di bolle e piaghe, occhi bianchi, braccia in avanti, gemiti | genoma corrotto al 100%, il cuore non batte più, vede al buio | vedi sotto |

- **In alto a sinistra** c'è il **genoma**: una doppia elica animata che marcisce da sinistra a destra man mano che l'infezione avanza (sangue, poi nero, filamenti spezzati, gocce, glitch a ogni sintomo), con lo stadio, la percentuale di genoma corrotto e quanto manca al prossimo stadio. Sotto, i cuori infetti cambiano a ogni stadio; ai bordi dello schermo le vene avanzano stadio dopo stadio (nei primi due compaiono solo nell'istante del battito, poi restano e pulsano). Ogni nuovo stadio arriva con un titolo grande.
- **Zombie** (stadio V): gli zombie non ti attaccano e vanno dagli umani (ma se ne colpisci uno si vendica); **bruci al sole** come uno zombie (un elmo ti protegge); colpisci più forte (+1 cuore); vedi al buio; la carne marcia non fa male e sazia di più. **Si torna umani solo morendo** (o con `/infezione cura`).
- **Morire cura** l'infezione a qualsiasi stadio.
- **Antidoto** (siringa), ricetta senza forma: `bottiglia di vetro` + `mela d'oro` + `occhio di ragno fermentato` + `lacrima di ghast`. **Tasto destro tenuto** per iniettartelo nel collo; **tasto destro su un altro giocatore** per iniettarlo a lui. Funziona fino allo stadio IV: per uno zombie è troppo tardi.
- La mod trasforma **la skin di ognuno** (qualsiasi skin, anche HD, con la pelle chiara o scura) e tutti la vedono, anche nella lista Tab.

| Comando (operatori) | Cosa fa |
|---|---|
| `/infezione infetta <giocatori>` | infetta (stadio I) |
| `/infezione stadio <giocatori> <1-5>` | porta subito a uno stadio |
| `/infezione cura <giocatori>` | guarisce (anche gli zombie) |
| `/infezione pausa <giocatori>` / `/infezione riprendi <giocatori>` | ferma / fa ripartire il tempo dell'infezione |
| `/infezione sintomo <giocatori> <sintomo>` | un sintomo subito (per le riprese): `morso`, `tosse`, `sangue`, `spasmo`, `vertigini`, `convulsioni`, `svenimento`, `lamento`, `trasformazione` |
| `/infezione info` | chi è infetto, a che stadio e quanto manca |
| `/infezione durata <minuti>` | quanto dura ogni stadio (resta salvato) |

- Config: `saves/<mondo>/serverconfig/infezione-server.toml` (minuti per stadio, la morte cura sì/no, effetti di gioco sì/no; `[zombie]` sole, danno in più, vista al buio, zombie amici) e `config/infezione-client.toml` (genoma, timer, cuori, vene, tremolio, battito, allucinazioni, skin, bolle).
- Gli zombie "amici" sono quelli del tag `infezione:zombie_friends` (zombie, husk, drowned, zombie villager, zombified piglin, gigante): con un datapack ci si aggiungono gli zombie di altre mod del modpack.

### Punizioni Medievali (`mods/punizioni-medievali/`)

![I dieci macchinari, il boia e cosa vede chi li subisce](docs/punizioni-medievali-preview.png)

Punizioni medievali crude, sanguinose e scenografiche, tutte in 3D, per **Fabric 26.3** (con Fabric API). Jar: `punizioni-1.5.2.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori.

- **Undici macchinari**, da piazzare come un supporto per armature (guardano verso chi li piazza). **Chi sta davanti al macchinario quando il boia lo usa (tasto destro) ci finisce dentro**: niente corde da portare in giro. Mentre c'è qualcuno dentro, i clic su di lui arrivano al macchinario. Per smontarlo: accovacciati e colpiscilo due volte.
- **Le punizioni mortali non fanno perdere niente**: chi muore in un macchinario (o dissanguato dopo) rinasce con l'inventario e l'esperienza.
- **Mani, piedi e ossa non tornano**: si guarisce solo morendo. Il boia decide se fermarsi o andare fino in fondo.
- Chi subisce vede la punizione **dai suoi occhi** (sdraiato sul cavalletto, a testa in giù sotto la lama, mentre la ruota gira, dentro il toro, appeso alla corda) con sangue sullo schermo, colpi e buio; chi guarda vede tutto da fuori, con sangue, pezzi che volano, fuoco, ratti e corvi.

| Macchinario | Come si usa (tasto destro del boia) | Come finisce |
|---|---|---|
| **Palo della fustigazione** | incatena chi è davanti; poi lo si colpisce col **gatto a nove code** | ogni frustata lascia **un segno rosso sulla schiena, sulla skin** (fino a 40), che sanguina se è fresca; resta fino alla morte |
| **Vergine di ferro** | chiude le porte di ferro sulle punte | sangue che cola dalle fessure; di nuovo tasto destro a porte chiuse: pietà, si riaprono |
| **Tavola dello squartamento** | lega a braccia e gambe aperte, arrivano **4 cavalli neri**; tasto destro: frustati via, tirano | il boia li **ferma** (chi è legato resta **allungato come gomma per un minuto**) o li lascia tirare: **braccia e gambe strappate** e trascinate via dai cavalli |
| **Ceppo** | in ginocchio con una mano sul ceppo (o seduto con un piede); colpisci con la **scure del boia**, tasto destro con la scure per scegliere | **via la mano o il piede**, che vola via; il moncherino sanguina. Senza la mano destra non si colpisce e non si usa niente, senza piedi si zoppica e poi si striscia |
| **Tavola dei ratti** | legato, la gabbia si apre: i ratti corrono e rosicchiano | morsi su tutto il corpo (sulla skin); di nuovo tasto destro: i ratti tornano nella gabbia. Se muore restano le ossa rosicchiate |
| **Rogo** | legato al palo sulla catasta; accendi con la **torcia del boia** (o acciarino, torce, cariche di fuoco, lava) | fiamme alte 3 blocchi, la pelle si annerisce, braci e cenere; un **secchio d'acqua** lo spegne. Restano le ossa carbonizzate |
| **Ghigliottina** | la lunetta si chiude sul collo; tasto destro: la lama cade | la **testa vola nel cesto**, e chi la perde vede la caduta dalla sua testa e poi il proprio corpo |
| **Ruota** | legato ai raggi; colpisci con la **mazza del boia** (un osso alla volta, restano storti); poi tasto destro: la ruota sale in cima al palo e **gira** | arrivano i **corvi** a beccare; accovacciato + tasto destro la riporta giù |
| **Toro di bronzo** | chi è davanti allo sportello ci viene chiuso dentro; accendi il fuoco sotto | il bronzo diventa rosso, il fumo esce dalle narici e **le urla escono come muggiti**; un secchio d'acqua lo raffredda |
| **Forca** | il cappio al collo; tasto destro: si apre la botola | il corpo dondola e ruota; una spada, un'ascia o le cesoie tagliano la corda. Poi arrivano i corvi |
| **Gogna** (dalla 1.3.0) | chi sta dietro l'asse viene chiuso dentro, piegato, con **testa e mani fuori**; suona la campana e tutti leggono *Luigi è alla gogna! Tirategli la cacca!* | il pubblico gli tira la **cacca** (vedi sotto); di nuovo tasto destro: l'asse si riapre |

**Il boia**: cappuccio nero con i buchi per gli occhi (nasconde il nome sopra la testa), grembiule di cuoio insanguinato con bracciali borchiati, brache e stivali, tutti **in 3D** sul personaggio. Più il gatto a nove code, la scure, la mazza e la torcia, in 3D in mano.

**Per il re (dalla 1.1.0)**, per fare roleplay medievale:

![Corona, mantello, lente e frusta del sorvegliante](docs/punizioni-medievali-re.png)

| Oggetto | Cosa fa |
|---|---|
| **Corona del re** | corona **in 3D**: oro inciso, ermellino alla base, rubini, zaffiri e smeraldi, perle, croci e gigli, due archi sopra un berretto di velluto rosso, globo e croce in cima; le gemme **brillano al buio** e ogni tanto **scintillano**. Quando la indossi suona una **fanfara** e tutto il server legge *♔ Mario è stato incoronato! Lunga vita al re! ♔*. Il nome sopra la testa diventa dorato con ♔ |
| **Mantello reale** | velluto rosso ricamato d'oro (gigli e una corona sulla schiena), bordo e fodera d'**ermellino**, collo d'ermellino con catena e spilla. È **stoffa vera, simulata**: pende dalle spalle, ondeggia col vento, **si gonfia quando corri** (si vede la fodera), non entra nel corpo né nelle gambe e **strascica a terra** per più di un blocco dietro al re. Lo vedono tutti |
| **Lente del re** | **tasto destro su un giocatore** (fino a 10 blocchi): il suo **inventario**, l'**armatura**, la mano secondaria, la sua testa (vita, fame, livello, posizione) e le sue **ultime malefatte**. Quello che prendi **è confiscato** (lui lo legge sullo schermo e in chat); puoi anche mettergli delle cose. Clic sul libro *Concedi la grazia*: le sue malefatte vengono dimenticate. **Accovacciato + tasto destro**: il suo **baule dell'End**. Finché tieni la lente in mano, **i colpevoli degli ultimi 10 minuti brillano di rosso** anche attraverso i muri (entro 48 blocchi) e hanno ⚠ davanti al nome |
| **Frusta del sorvegliante** | frusta lunga **in 3D**: la frusta vera (3,6 blocchi) pende dal manico e **si trascina a terra**; a ogni colpo **si alza dietro la spalla, si srotola in avanti e schiocca** in punta (si sente forte, lo sentono tutti). Arriva a **5 blocchi**, fa poco danno (un cuore), lascia **un segno sulla schiena** e **sprona**: 30 secondi di **Velocità** e **Rapidità II**, così il plebeo cammina, scava e raccoglie più in fretta (*Mario ti sprona: al lavoro!*) |

![Il prigioniero legato come un salame e portato al guinzaglio](docs/punizioni-medievali-corda.png)

**Corda da prigioniero (dalla 1.2.0)**: tasto destro su un giocatore con la corda in mano e lo **leghi come un salame**: braccia strette al corpo e giri di corda dalle spalle alle caviglie, con il nodo sulla pancia. Non può più colpire, scavare, costruire, usare oggetti né aprire niente, cammina a saltelli (più piano) e **ti segue al guinzaglio** con una corda di 4 blocchi: se resta indietro viene tirato, se c'è un gradino lo scavalca, se vi separate con un teletrasporto o un portale viene riportato da te. **Da solo non può liberarsi**: lo slega solo chi l'ha legato (tasto destro su di lui, la corda torna in mano) o chiunque **tagli la corda con le cesoie**. Tasto destro su una **staccionata** mentre lo porti: lo leghi lì (la corda resta annodata al palo); di nuovo tasto destro sulla staccionata (o su di lui) per riprenderlo. Chiunque abbia una corda in mano può prendere in consegna un prigioniero legato a un palo.

**Giullare, prigioniero, gogna e cacca (dalla 1.3.0)**:

![Il giullare, il prigioniero alla gogna e la cacca](docs/punizioni-medievali-gogna.png)

| Cosa | Com'è |
|---|---|
| **Vestito da giullare** (cappello, giubba, calzamaglia, scarpe) | tutto **in 3D**, rosso e giallo a quarti: cappello a **tre punte** con un sonaglio d'oro in cima a ognuna, che **ballano** a ogni passo, a ogni salto e quando giri (partire, fermarsi, saltare, atterrare: si vede); colletto a punte con i campanelli, giubba con l'orlo a punte che si muove con le gambe, maniche e calzamaglia dei colori opposti, **scarpe a punta arricciata** con un campanello. **I sonagli suonano** a ogni passo, a ogni salto e quando il giullare viene colpito: più pezzi indossi, più forte |
| **Vestito da prigioniero** (cappuccio, saio, brache, pezze) | tutto **in 3D**: cappuccio di juta sfilacciato con la **coda lunga** che pende sulla schiena, saio di sacco rattoppato con una **corda per cintura**, stracci che pendono e ondeggiano, maniche strappate con le **manette arrugginite** ai polsi e un pezzo di **catena spezzata** che dondola, brache strappate sotto il ginocchio, pezze ai piedi e **ferri alle caviglie** |
| **Gogna** | palco di legno, due pali, l'asse in due metà con tre buchi (collo e polsi), lucchetto, la targa **VERGOGNA**, verdura marcia per terra e un **secchio di cacca** per il pubblico. Chi è dentro vede **dai suoi occhi**, con la testa fuori dall'asse, la folla e la cacca che arriva |
| **Cacca** | tasto destro: la **lanci** come una palla di neve (anche col distributore). **Mucche, maiali, pecore, capre e cavalli ne fanno ogni tanto** (come le galline con le uova, con un *plop*); si fa anche con terra + semi di cacao (×4). Contro la gogna colpisce davvero quello che centri: **la faccia, le mani, la schiena**, o l'asse di legno |
| **Sporco** | dove la cacca colpisce **resta una macchia sulla skin, proprio in quel punto** (fresca e bagnata che cola, poi secca e screpolata; fino a 24 macchie), con sopra un **grumo di cacca in 3D** che si vede anche sui vestiti e sull'armatura. Chi la prende vede uno **schizzo marrone sullo schermo** (in faccia: enorme, in mezzo alla vista), chi la tira legge *Dritto in faccia a Luigi!*. Con 4 macchie o più gli girano intorno le **mosche** che ronzano. **Si lava nell'acqua** (in un attimo) **o sotto la pioggia** (piano piano): *Ti sei lavato* |

**Banchetto e sbobba (dalla 1.4.0)**:

![Il maiale arrosto sul tavolo, un pezzo in mano, il pentolone di sbobba e la sbobba al prigioniero](docs/punizioni-medievali-banchetto.png)

| Cosa | Com'è |
|---|---|
| **Maiale arrosto** | un maiale intero **in 3D** sul vassoio di legno, dorato e croccante, con la **mela in bocca**, carote, patate, cipolle e rosmarino intorno; fuma ancora. Si mette sopra un blocco (un tavolo di lastre va benissimo), anche in diagonale. **Tasto destro: ti stacchi il pezzo che guardi** (una coscia, le costine, il prosciutto, la lonza, la mela) e te lo ritrovi **in mano, in 3D**, da mangiare quando vuoi; dal maiale quel pezzo sparisce per tutti e sotto si vede la carne con le costole. Quando restano le ossa, un altro clic le raccoglie (×3). Accovacciato + due colpi: lo porti via (con i pezzi rimasti) |
| **Pentolone di sbobba** | un pentolone di ferro **in 3D** appeso a un treppiede sopra il fuoco, pieno di sbobba grigioverde che bolle e fuma, con dentro un osso, una rapa, una suola di scarpa, la coda di un ratto e una lisca. **Tasto destro con una ciotola vuota: la riempi** (16 porzioni al massimo, la sbobba scende man mano). Si riempie con un **secchio d'acqua** (+6) e con gli **avanzi** (+1 ciascuno: carne marcia, ossa, patate anche velenose, carote, barbabietole, grano, semi, funghi, pane, alghe, occhi di ragno... e cacca) |
| **Ciotola di sbobba** | **tasto destro su un giocatore: gliela fai mangiare subito**, anche se non ha fame e anche se è alla gogna o legato (a te resta la ciotola vuota). Oppure mangiala tu. **Sfama poco e fa schifo**: chi la mangia scuote la testa disgustato (lo vedono tutti), lo schermo gli diventa verde per un attimo, rutta, e una volta su tre ha qualche secondo di nausea |

**La strega (dalla 1.5.0)**:

![La strega col suo cappello a punta, il calderone gigante, il rospo, la testa nel culo e il pallone](docs/punizioni-medievali-strega.png)

| Cosa | Com'è |
|---|---|
| **Vestito da strega** (cappello, veste, calze, stivali) | tutto **in 3D**: il **cappello a punta** classico, nero, con la tesa larga e floscia, la fascia viola con una grossa fibbia d'argento, una toppa e la **punta storta che si piega e ondeggia** quando cammini; dalla tesa pende un **ragnetto sul suo filo**. Veste di velluto nero con i lacci viola, uno scialle sfilacciato, la cintura con un **teschio** e una **fiala verde**, la gonna stracciata che segue le gambe, le maniche a campana; **calze a righe** viola e nere, **stivali a punta** con la fibbia. **Chi porta il cappello è una strega**: solo lei sa usare il calderone. Quando lancia una pozione ride |
| **Calderone gigante** | un calderone di ferro panciuto **largo due blocchi**, su tre zampe ad artiglio sopra il fuoco, con dentro un intruglio che bolle e fuma (ci galleggiano un occhio, un osso e una zampa di rospo). La strega **ci butta dentro gli ingredienti** (con Q, o tasto destro con l'ingrediente in mano: glielo lancia lei): a ogni ingrediente giusto l'intruglio cambia colore; al terzo la maledizione è pronta, **brilla** e la strega ride. Poi **tasto destro con una bottiglia di vetro: 3 pozioni** a intruglio. Ingredienti di pozioni diverse lo **rovinano** (nuvola nera); qualsiasi altra cosa, o qualsiasi cosa buttata da chi non è una strega, **viene sputata fuori** con un rutto |
| **Pozione del Rospo** | si lancia come una pozione da lancio: chi colpisce (entro 3 blocchi) diventa **un rospo bitorzoluto orribile fino alla morte**: verruche, pustole infette, occhi gialli iniettati di sangue, bava. **Salta** invece di camminare, **gracida**, nuota benissimo e trattiene il fiato, **non ha mani** (non può colpire con le armi, scavare, costruire, aprire, usare oggetti: solo mangiare), ma **attacca con la lingua appiccicosa** da 5 blocchi. In chat scrive solo *Cra cra craaa!*. Gli animali colpiti diventano **rane** |
| **Pozione Testa nel Culo** | a chi colpisce **la testa scivola giù e si infila nel culo fino alla morte**: la faccia spunta dal sedere, il corpo si gira e **cammina all'indietro** (la faccia guarda dove guarda il giocatore). Lui vede **dal basso, tra due chiappe** che ogni tanto si stringono; ogni tanto **si scoreggia in faccia da solo** (schermo verde, nausea) e le mani provano a tirarla fuori. In chat scrive solo *Mmmf mmf!* |
| **Pozione Gonfiante** | chi colpisce **si gonfia come un pallone** (con la sua maglietta tirata sopra), con la testa in cima e le braccine e le gambe che penzolano, e **vola a due blocchi da terra portato dal vento**. **Una lama, una freccia, il fuoco, un cactus o un'esplosione lo fanno scoppiare**: BANG, **sfreccia in giro sgonfiandosi** (lui lo vede da dentro, girando) e muore (**gli oggetti restano**), lasciando a terra la pelle afflosciata. Tenendo premuto **Maiusc per 3 secondi** si fa scoppiare da solo. Gli animali colpiti volano via per un po' |

Chi lancia la pozione non viene colpito, a meno che non ci sia nessun altro (così la puoi provare su di te). **Solo la morte toglie le maledizioni.**

| Pozione | Ingredienti (nel calderone gigante) |
|---|---|
| Pozione del Rospo | ninfea + palla di slime + occhio di ragno fermentato |
| Pozione Testa nel Culo | cacca + piuma + carne marcia |
| Pozione Gonfiante | pesce palla + polvere da sparo + filo |

Le malefatte che la lente vede (si ricordano per un'ora; un riavvio del server le dimentica):

| Malefatta | Quanto è grave |
|---|---|
| Prendere oggetti da un baule, barile, forno, scatola... **piazzato da un altro** (furto: *Ha rubato 12× Diamante a Mario*) | **colpevole** (brilla di rosso) |
| Distruggere un contenitore di un altro | **colpevole** |
| Colpire o uccidere un giocatore, un villico, un golem, un animale con un nome o l'animale di un altro | **colpevole** |
| Accendere del TNT | **colpevole** |
| Aprire il contenitore di un altro senza prendere niente, appiccare il fuoco, versare lava | sospetto (giallo) |
| Aprire o prendere da contenitori senza padrone, rompere blocchi, uccidere animali | solo un fatto |

(Un contenitore ha un padrone solo se è stato piazzato con la mod installata.)

Ricette (banco da lavoro):
```
Cappuccio          lana nera ×5 (come un elmo)
Grembiule          cuoio ×7 + pepita di ferro (come una corazza)
Brache             cuoio ×7 (come dei gambali)
Stivali            cuoio ×2 sopra, lana nera ×2 sotto
Gatto a nove code  filo / filo cuoio filo / bastone
Scure del boia     blocco di ferro ×3 + bastone ×2 (come un'ascia)
Mazza del boia     tronco di quercia scura, lingotto di ferro, tronco / bastone / bastone
Torcia del boia    carbone / lana nera / bastone
Palo               catena / tronco di quercia scura / assi ×3
Vergine di ferro   blocco di ferro ×8 intorno a una punta di stalattite
Squartamento       guinzaglio, assi, guinzaglio / assi, tronco, assi / guinzaglio, assi, guinzaglio
Ceppo              ascia di ferro / tronco ×3
Tavola dei ratti   sbarre, occhio di ragno, sbarre / assi ×3 / tronco _ tronco
Rogo               tronco / balla di fieno ×6
Ghigliottina       tronco, blocco di ferro, tronco / tronco _ tronco / assi ×3
Ruota              guinzaglio / bastone, tronco, bastone / tronco
Toro di bronzo     blocco di rame ×7 + falò (sotto al centro)
Forca              tronco ×3 / tronco _ guinzaglio / assi ×3
Corona del re      smeraldo, diamante, smeraldo / lingotto d'oro ×3
Mantello reale     lana bianca, lingotto d'oro, lana bianca / lana rossa ×3 / lana rossa ×3
Lente del re       _ oro _ / oro, lastra di vetro, oro / _ bastone _
Frusta del sorv.   _ _ cuoio / _ cuoio _ / bastone _ _
Corda (×2)         filo, filo / filo, cuoio / _ _ filo (come un guinzaglio, col cuoio al posto dello slime)
Cappello giullare  lana rossa, pepita d'oro, lana gialla / lana rossa _ lana gialla
Giubba giullare    rossa _ gialla / rossa, pepita d'oro, gialla / gialla, pepita d'oro, rossa
Calzamaglia        rossa, pepita d'oro, gialla / rossa _ gialla / rossa _ gialla
Scarpe giullare    pepita d'oro _ pepita d'oro / lana rossa _ lana gialla
Cappuccio di sacco lana marrone ×5 (come un elmo)
Saio               pepita di ferro _ pepita di ferro / lana marrone, filo, lana marrone / lana marrone ×3
Brache stracciate  lana marrone ×7 (come dei gambali)
Pezze e ceppi      lana marrone _ lana marrone / pepita di ferro _ pepita di ferro
Gogna              lastra ×3 / tronco, lingotto di ferro, tronco / assi ×3 (lastre, tronchi e assi di quercia scura)
Cacca (×4)         terra + semi di cacao (senza forma)
Maiale arrosto     braciola cotta, mela, braciola cotta / braciola cotta ×3 / lastra di legno ×3
Pentolone sbobba   calderone + falò (senza forma)
Cappello strega    _ lana nera _ / _ lana nera _ / lana nera, occhio di ragno, lana nera
Veste da strega    lana nera _ lana nera / lana nera, tintura viola, lana nera / lana nera ×3
Calze da strega    lana viola, lana nera, lana viola / lana nera _ lana nera / lana viola _ lana viola
Stivali da strega  tintura nera _ tintura nera / cuoio _ cuoio
Calderone gigante  _ verruca del Nether _ / lingotto di ferro, calderone, lingotto di ferro / lingotto di ferro, falò, lingotto di ferro
```
(assi e tronchi sono di quercia scura)

| Comando (operatori) | Cosa fa |
|---|---|
| `/punizione <macchinario> <vittime>` | porta le vittime nel macchinario più vicino e comincia (`fustigazione`, `vergine`, `squartamento`, `ceppo`, `ratti`, `rogo`, `ghigliottina`, `ruota`, `toro`, `forca`, `gogna`) |
| `/punizione avanza [macchinario]` | il passo dopo, come un clic del boia con l'attrezzo giusto |
| `/punizione libera [vittime]` | libera chi è dentro |
| `/punizione guarisci <vittime>` | mani, piedi, ossa, segni: tutto come prima |
| `/punizione amputa <vittima> <arto>` | `mano_destra`, `mano_sinistra`, `piede_destro`, `piede_sinistro` |
| `/punizione spezza <vittima> <osso>` | `braccio_destro`, `braccio_sinistro`, `gamba_destra`, `gamba_sinistra`, `tutte` |
| `/punizione segni <vittima> <frustate> <morsi> <bruciature>` | segni sulla pelle (bruciature da 0 a 100) |
| `/punizione maledizione <giocatori> <rospo\|sedere\|pallone\|nessuna>` | una maledizione della strega senza lanciare la pozione (o la toglie) |
| `/punizione scoppia <giocatori>` | fa scoppiare chi è un pallone |
| `/punizione allunga <vittima>` | allungato come dai cavalli, per un minuto |

- Messaggi di morte per ogni macchinario, con il nome del boia: *Luigi ha perso la testa per colpa di Mario*, *Luigi è stato cotto nel toro di bronzo da Mario*, *Luigi è stato dato in pasto ai ratti da Mario*...

### Naufraghi (`mods/naufraghi/`)

![Lo squalo bianco attacca la zattera, la pinna sull'acqua, il naufrago vestito di stracci, le costruzioni a mucchio](docs/naufraghi-preview.png)

![Dalla 1.1.0: scottature, ombrellone, meduse, torce tiki, mappe del tesoro, armi in 3D e l'anaconda che avvolge, inghiotte e aspetta nell'acqua](docs/naufraghi-1.1-preview.png)

![Dalla 1.2.0: il Vecchio Tobia e il suo tabellone con le 15 conchiglie, le scimmie, l'ostrica gigante, la tempesta, il falò e la nave, la corsa dei granchi e il beach volley](docs/naufraghi-1.2-preview.png)

![Dalla 2.0.0: la nave incagliata davanti al campo, la pompa di sentina, la carta nautica, Tobia che disegna al fuoco e le tre isole nuove (mangrovie, scogliera, vulcano)](docs/naufraghi-2.0-preview.png)

![Dalla 2.1.0: le isole nuove (atollo con il buco blu e il tempio sommerso, faro, cimitero di navi, giungla con il covo), la Lama della marea, i pirati e la loro nave che affonda](docs/naufraghi-2.1-preview.png)

Sopravvivenza su un'isola deserta, ispirata a Raft, per **Fabric 26.3** (con Fabric API). Jar: `naufraghi-2.1.1.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori. È pensata per giocare **senza altre mod**: c'è tutto quello che serve.

**Il mondo**: crea il mondo con il tipo **Isole Deserte** (Altre opzioni del mondo → Tipo di mondo; su un server metti `level-type=naufraghi\:isole` nel `server.properties` prima di creare il mondo). È un oceano senza fine con isolette basse di sabbia, palmeti, spiagge con conchiglie, sassi, erba e legni portati dal mare; fra un'isola e l'altra il mare è profondo e scuro. Arrivando si riceve il **Diario del naufrago** e appare **Giorno 1**; a ogni alba **Giorno 2, 3...** sullo schermo di tutti.

**Niente banco da lavoro: si costruisce a mucchio.** Butta a terra i pezzi uno sopra l'altro (con **Q**): quando il mucchio è giusto e nessuno aggiunge niente per due secondi, i pezzi si alzano, girano e **si montano da soli** in un oggetto o in una struttura 3D. Guardando un mucchio, sopra la barra appare **cosa sta diventando e cosa manca** (o cosa c'è di troppo). Alcune cose si costruiscono **solo in mare** (la zattera) o **solo a terra**. I pezzi buttati in un mucchio non si raccolgono passandoci sopra: **accovacciati** vicino al mucchio per riprenderli. Tutte le ricette sono nel **Diario** (tasto destro).

| Cosa | Pezzi da buttare insieme |
|---|---|
| Pietra affilata | 2 sassi |
| Corda | 3 fibre vegetali |
| Coltello di pietra | pietra affilata + bastone + fibra vegetale |
| Ascia primitiva | 2 pietre affilate + bastone + corda |
| Lancia | pietra affilata + 2 bastoni + corda |
| Martello | sasso (o pietrisco) + bastone + corda |
| Rampino | 3 bastoni + 2 corde |
| Pagaia | asse di palma + 2 bastoni |
| Pesce salato | merluzzo (o salmone) + 2 sale |
| Tronchi legati | 2 tronchi di palma (o legni portati dal mare) + corda |
| Pavimento di assi (×2) | 4 assi di palma + corda |
| **Zattera** (in mare) | 4 tronchi legati |
| Vela | tronco di palma + 4 stracci + 2 corde |
| Ancora | 3 pietrisco + 2 corde |
| Cassa della zattera | 6 assi + corda |
| **Filtro d'acqua** (a terra) | 4 bastoni + guscio di cocco + 2 sabbia + 2 foglie di palma |
| Raccoglitore di pioggia (a terra) | 4 foglie di palma + 2 bastoni + corda |
| Falò (a terra) | 3 bastoni + 2 sassi + fibra vegetale |
| Griglia | 3 sassi (o pietrisco) + 2 assi + corda |
| Nassa | 6 bastoni + 2 corde |
| Cappello di paglia | 6 foglie di palma + fibra vegetale |
| Camicia da naufrago | 4 stracci + corda |
| Pantaloni strappati | 3 stracci + corda |
| Sandali di fibra | 4 fibre vegetali + 2 foglie di palma |
| Diario del naufrago | 4 foglie di palma + corda |
| **Arco di ramo** | 3 bastoni + corda + fibra vegetale |
| Frecce (×4) | bastone + pietra affilata + piuma |
| **Boomerang** | 2 assi di palma + pietra affilata |
| **Mazza con denti di squalo** | tronco di palma + 3 denti di squalo + corda |
| Olio di cocco | 2 polpe di cocco + guscio di cocco |
| **Ombrellone di foglie** | 3 bastoni + 5 foglie di palma + fibra vegetale |
| Torce tiki (×2) | 2 bastoni + guscio di cocco + carbone (o carbonella) |
| **Trapano a fuoco** | 2 bastoni + corda + asse di palma |
| **Amaca** (a terra) | 2 tronchi di palma (o legni portati dal mare) + 6 fibre vegetali |
| **Falò di segnalazione** (a terra) | 6 tronchi di palma (o legni portati dal mare) + 4 foglie di palma |
| **Pista dei granchi** (a terra) | 2 tronchi + 4 bastoni + 3 fibre vegetali + guscio di cocco |
| **Rete da beach volley** (a terra) | 2 tronchi + 3 corde + 4 bastoni |
| **Ugo, la palla di stracci** | 2 stracci + 2 fibre vegetali + carbone (o carbonella) |
| **Toppa** (dalla 2.0.0) | 2 assi di palma (o altre assi) + catrame + rivetti |

**La sete**: sopra la barra della fame ci sono le **gocce della sete** (20 punti; da piena a vuota circa un quarto d'ora di gioco, di più se corri, nuoti, stai al sole o vicino al fuoco; di notte meno). Con poca sete **non si corre**, con pochissima si è lenti e deboli, a zero si perde vita (in difficile si muore, come per la fame). **L'acqua del mare fa peggio** (una bottiglia riempita in mare è *acqua di mare*: toglie sete e fa venire la nausea). L'acqua dolce viene dal **filtro** (bolle l'acqua di mare sul fuoco e la fa gocciolare dolce, lasciando ogni tanto del **sale**), dal **raccoglitore di pioggia**, dai **cocchi** e dal latte. Il **cappello di paglia** ripara dal sole, camicia e pantaloni un po'.

**Il sole scotta** (tutto regolabile con le regole del gioco): al sole diretto la pelle si scalda e accanto alle gocce compare un **piccolo sole** che si riempie di rosso (i raggi brillano finché sei al sole). **Arrossato**: più sete. **Scottato**: debole, e **ogni colpo fa più male**; si vede il sudore. **Insolazione**: lento, giramenti di testa a ondate, un **bagliore** che acceca e si perde vita. La pelle **diventa rossa sul personaggio** (la vedono tutti, anche il tuo braccio in prima persona), poi si spella, poi le vesciche. Il sole picchia di più a mezzogiorno; protegge l'ombra (alberi, tetti, l'**ombrellone di foglie**, che si mette anche sulla zattera), il **cappello di paglia** (molto), camicia, pantaloni e scarpe; l'**olio di cocco** spalmato (tieni premuto il tasto destro) per 8 minuti fa scottare molto meno. Si guarisce all'ombra, di notte e in acqua (più in fretta), bevendo, e con l'**aloe**: la pianta cresce sulle spiagge, tasto destro per tagliarne una foglia (ricresce) e strofinarla sulla pelle.

**Le palme e i cocchi**: le palme sono alte e curve verso il mare, con i cocchi appesi che maturano (verdi, gialli, marroni). **Tasto destro a mano vuota sul tronco: la palma si scuote** e cadono i cocchi maturi (**fanno male in testa**). Il cocco si **spacca colpendolo** (2-4 colpi, prima si crepa): mezzo cocco con l'**acqua da bere**, poi la **polpa** da mangiare e il **guscio** che serve da ciotola (si riempie d'acqua). Un cocco a terra sulla sabbia **germoglia e diventa una palma**. L'erba della spiaggia dà le **fibre vegetali**, le foglie di palma le **foglie** (si staccano rompendole).

**La zattera** (si fa in mare): 4 tronchi legati buttati in acqua diventano una **zattera 2×2 di tronchi**, in 3D, su cui si cammina. **Si allarga** guardando l'acqua accanto con altri tronchi legati in mano (fino a 15×15); il **pavimento di assi** sopra un tronco lo rinforza (resiste il doppio); il **martello** la ripara (consuma un'asse di palma dall'inventario), accovacciato smonta un pezzo. **Va alla deriva con la corrente** e porta con sé chi ci sta sopra, gli oggetti e le strutture. Sopra ci vanno la **vela** (tasto destro la alza o la ammaina, accovacciato la gira dove guardi: spinge col vento, la bandierina dice da dove soffia), l'**ancora** (la ferma), la **pagaia** (spinge dove guardi), la cassa, la griglia, la nassa.

**Il mare porta cose**: la corrente porta **foglie, assi, corde, stracci, cocchi, tronchi, barili e casse** (barili e casse con dentro attrezzi, semi, corde, ferro, bottiglie...) e ogni tanto un **messaggio in bottiglia** (tasto destro: lo stappi e trovi il **biglietto di un altro naufrago**, 12 diversi, con consigli e storie). Nelle **casse** alla deriva (3 volte su 10) e in un **messaggio in bottiglia** su 4 c'è anche una **mappa del tesoro**: la X è su una spiaggia, lì è sepolto un forziere. Sulle spiagge ci sono anche i relitti delle navi. Si prendono a nuoto o col **rampino**: tieni premuto per lanciarlo lontano (fino a 26 blocchi, con la corda), usalo di nuovo per **riavvolgerlo** con tutto quello che ha agganciato.

| Struttura | Come si usa |
|---|---|
| **Filtro dell'acqua** | tasto destro con **acqua di mare** (bottiglie o secchio) e con **legna** (bastoni, assi, tronchi, carbone...): l'acqua bolle nel guscio, il vapore sale nelle foglie e gocciola dolce nella tazza. Tasto destro con una **bottiglia vuota o un guscio**: acqua dolce. A mano vuota: quanta acqua c'è |
| **Raccoglitore di pioggia** | si riempie **quando piove** (e un po' con la **rugiada dell'alba**); si svuota con bottiglie, gusci o un secchio |
| **Griglia** | sopra una buca di pietre col fuoco, **anche sulla zattera** (dove il falò non si può mettere): legna nel fuoco, **cibo crudo sulla griglia** (4 pezzi), dopo un po' è cotto. Se lo lasci troppo **si brucia** |
| **Nassa** | in **acqua** o **sulla zattera**: col tempo ci entrano **pesci** (merluzzi, salmoni, pesci tropicali, palla, a volte un granchio), fino a 4. Con un'**esca** (pesce, semi, carne, polpa di cocco) arrivano il doppio più in fretta |
| **Cassa** | 27 posti, il coperchio si apre quando ci guardi dentro |
| Vela, ancora | vedi la zattera |

Per riprendere una struttura: **accovacciati e colpiscila due volte**.

**Lo squalo** (squalo bianco, **6,5 blocchi**, in 3D: dorso grigio e pancia bianca, cicatrici, la **pinna dorsale con un morso**, un **arpione arrugginito** piantato nella schiena, file di denti): **c'è sempre uno squalo** intorno a chi va per mare. Gira con la **pinna fuori dall'acqua** (la vedi all'orizzonte, con la scia), poi **punta chi nuota**: gli gira intorno sempre più stretto (suona una musica di tensione), si lancia e **morde** (3,5 cuori; lo schermo diventa rosso e trema). Se nessuno nuota, prima o poi **morde la zattera**: la afferra e la strattona (la zattera trema, chi è sopra lo sente) finché **stacca un pezzo**. **Colpiscilo con la lancia** (arriva a 4,5 blocchi): con due colpi lascia la presa e **scappa** per un po'. Ha 30 cuori; ucciso lascia **carne di squalo** e **denti**, e dopo **3 minuti** ne arriva un altro. Le spiagge sono al sicuro: nell'acqua bassa non entra.

**Le armi**, tutte **in 3D** in mano: la **lancia** colpisce lontano (sinistro) e **si tira** (tieni premuto il destro e lascia, come il tridente: 8 di danno); galleggia, si riprende nuotandoci sopra. L'**arco di ramo** (un ramo curvo con due foglioline e la corda) tira le frecce normali. Il **boomerang** vola dove miri, gira e **torna in mano** con una curva: colpisce all'andata e al ritorno, **stacca i cocchi dalle palme** e **riporta le cose** che tocca (anche in acqua); se all'andata sbatte contro un muro o per terra **rimbalza e torna** da lì, al ritorno invece cade. La **mazza con denti di squalo** è lenta ma fa 8 di danno e **fa sanguinare** (e lo squalo sente il sangue da lontano).

**L'anaconda** (13 blocchi e mezzo, in 3D: testa con gli occhi gialli che brillano, la mascella che si spalanca, la lingua biforcuta; il corpo a macchie nere segue la strada fatta dalla testa e fa le curve a S): sta in agguato **nell'acqua bassa vicino alla riva**, arrotolata: si vedono appena il dorso e gli occhi a pelo d'acqua. Si avvicina piano, **scatta**, ti **avvolge nelle spire** (non puoi muoverti, ti stritola) e poi **ti inghiotte**: gli altri vedono il **rigonfiamento** nella pancia, tu vedi l'interno del serpente. Dentro vieni **digerito** (in 30 secondi se nessuno fa niente: lì dentro non ti curi). **Gli altri devono colpirla** (ovunque sul corpo: lancia, arco, boomerang, spade) finché **ti sputa fuori**; anche tu puoi colpirla da dentro (con una lama va meglio, a mani nude quasi niente). Mangia anche gli animali. Ha 40 cuori; uccisa lascia la **pelle di anaconda** (un trofeo, ripara i vestiti) e cuoio.

**La notte**: il mare si accende di **meduse luminose** rosa, azzurre e ambra, che pulsano vicino alla superficie: **pungono** (danno e veleno). Con una **bottiglia vuota** se ne cattura una: diventa una **lanterna di medusa** da mettere a terra. Per il campo ci sono anche le **torce tiki**, alte, di bambù, con le braci in un guscio di cocco.

**Gli animali della spiaggia**: **granchi** rossi (camminano di lato schioccando le chele; se li colpisci ti inseguono a chele alzate e pizzicano; lasciano carne di granchio e conchiglie) e **gabbiani** (volano in cerchio gridando, planano, si posano sulla sabbia e sulla zattera e scappano quando ti avvicini; lasciano piume). I gabbiani sono **ladri**: se tieni del cibo in mano (o lo lasci a terra) uno si tuffa, **te lo strappa** e vola via a mangiarselo; colpiscilo e lo lascia cadere.

**Vestiti da naufrago**, tutti **in 3D** sul personaggio: **cappello di paglia** a tesa larga con la fascia rossa (meno sete al sole), **camicia a righe strappata** con i buchi da cui si vede la pelle e l'orlo a brandelli che sbatte camminando, **pantaloni stracciati** sotto il ginocchio con una toppa e la **cintura di corda**, **sandali di fibra** (più veloci sulla sabbia).

**Cibo**: polpa di cocco, mezzo cocco (si beve), granchio e squalo (crudi o cotti: forno, affumicatore, falò, griglia), pesce salato (sazia tanto ma mette sete).

**Dalla 1.2.0, "Il Vecchio Tobia"**: tante cose da fare insieme, pensate per giocare in gruppo.

**Il Vecchio Tobia**: un minuto dopo il vostro arrivo compare un **vecchio naufrago** in 3D (vent'anni sull'isola, bandana rossa, barba bianca, una **gamba di legno**: l'altra se l'è presa lo squalo). Pianta il suo **tabellone** vicino a voi e vive lì attorno: si fa capire con i **fumetti sopra la testa** (dalla 2.0.0 solo figure, niente parole), saluta chi arriva, indica la nave, esulta, **lancia i premi**, si arrabbia se lo colpite (non muore), di notte si siede e dorme. **Tasto destro su di lui**: ti mostra in figure cosa gli serve. Le **missioni valgono per tutto il gruppo**: una storia a **capitoli** e una **richiesta del giorno** che cambia a ogni alba (granchio cotto, aloe, una lanterna di medusa, banane, ricci, piume...; in premio una conchiglia che vi manca e qualcosa di utile). Si consegna con il tasto destro su di lui o sul tabellone, con l'oggetto in mano.

| Capitolo | Cosa vuole Tobia | Premio |
|---|---|---|
| Sete | 4 noci di cocco (o mezzi cocchi, o gusci d'acqua) | **trapano a fuoco**, 4 corde |
| Fame | 3 cibi cotti (pesce, granchio, squalo, pesce salato) | nassa, 2 torce tiki |
| La collezione | 3 conchiglie appese al tabellone | **corno di conchiglia** |
| Casa | 2 amache vicino al tabellone | 3 germogli di banano, 2 olio di cocco |
| Acqua | un filtro e un raccoglitore di pioggia vicino al tabellone | cannocchiale |
| La zattera | una zattera di almeno 4 pezzi con la vela | ancora, **maschera da sub** |
| Le perle | 3 perle delle ostriche giganti | **machete** |
| Lo squalo | un dente di squalo | **pistola lanciarazzi**, 2 razzi |
| L'anaconda | una pelle di anaconda | 2 razzi, 2 mele d'oro |
| Il segnale | il grande falò costruito fino in cima | 1 razzo |
| Il salvataggio | farsi vedere dalla nave | la nave si incaglia (dalla 2.0.0; i capitoli dopo sono più sotto) |

**Il tabellone** (grande, in 3D): le **15 nicchie della collezione**, dove ogni conchiglia consegnata viene **appesa**, i due **cartelli delle missioni** con l'oggetto richiesto e la barra, il **contagiorni**, la mensola dei trofei. A mano vuota si apre la **pergamena** con tutto: le missioni, la collezione (passa il mouse su una conchiglia: nome e dove si trova) e i numeri del gruppo. Si sposta come ogni struttura: **dove sta il tabellone, sta Tobia**.

**Le 15 conchiglie colorate** (dalla capasanta bianca alla **conchiglia d'oro**): a ogni **alba la marea** ne lascia qualcuna sulla riva vicino a voi. Le comuni stanno sulla sabbia, le altre **sul fondale** (più giù, più rare); dopo una **tempesta** ce n'è una speciale, certe **notti** brilla quella fantasma, quella d'oro è nei **tesori sepolti**. Ogni fila completa sul tabellone è un premio.

**Farsi vedere dalla nave**: con il mucchio giusto nasce la base del **grande falò di segnalazione**; buttandoci sopra legna, foglie e bastoni **cresce in tre stadi** fino in cima. Dal giorno 5, ogni 3 giorni, **una nave a vapore passa all'orizzonte**: suona la sirena e Tobia grida. Vi vede solo se il falò è **acceso** (più è alto, prima vi vede; con la pioggia dura la metà) o se sparate un **razzo** con la pistola lanciarazzi. Se vi vede **vira verso l'isola**... e dalla 2.0.0 **si incaglia sugli scogli** (vedi *Il relitto* più sotto). Il finale con i titoli e i numeri della vostra avventura arriva quando la nave riparata riparte (dalla 2.1.0: vedi *I pirati* più sotto).

**Il naufragio**: la prima volta che entri c'è l'**inizio**: buio, la tempesta, poi **apri gli occhi sdraiato sulla sabbia** e compare il titolo.

**L'accampamento**: il **falò** fatto a mucchio nasce spento e si accende con il **trapano a fuoco** (tieni premuto il tasto destro: prima fumo, poi fuoco; **in due si fa prima**, sotto la pioggia ci vuole il triplo). Nelle **amache** ci si sdraia (tutti vedono chi dorme): quando di notte ci siete tutti la notte passa, e chi muore rinasce alla sua amaca. **La sera**, se vicino al tabellone c'è un fuoco acceso con qualcuno accanto, Tobia viene a sedersi e **disegna** (dalla 2.0.0 al posto delle storie: vedi sotto).

**La tempesta tropicale**: ogni qualche giorno, la mattina, Tobia sente odore di tempesta. Dopo mezzogiorno il cielo viene giù per **cinque minuti**: le **raffiche spingono** chi è all'aperto, portano via **cappelli, ombrelloni** e quello che è per terra, fanno cadere i cocchi, cadono i fulmini e le **zattere senza ancora vanno al largo**. Sotto un tetto, o accovacciati, si resiste. La mattina dopo la riva è piena di **relitti e conchiglie**.

**Le scimmie** (nei palmeti, in 3D): **rubano** il cibo dalle mani o il **cappello** (e se lo mettono), scappano in cima a una palma e ridono. Tira una **banana** lì vicino e ridanno tutto. Se ne colpisci una **tirano cocchi**, tutte insieme. Con qualche banana data in mano una scimmia diventa **tua amica**: ti segue o resta (mano vuota), **ti sale in spalla** (accovacciato a mano vuota) e da lì scuote i cocchi dalle palme, con un **bastone la mandi a rubare a un compagno**, porta il cappello di paglia che le dai e ogni tanto ti fa un regalo. Le banane crescono sui **banani** (pianta i germogli) e la **buccia** lasciata per terra **fa scivolare** chiunque ci passi sopra.

**Il fondale**: con la **maschera da sub** sott'acqua vedi chiaro e hai il triplo del fiato. Sul fondo le **ostriche giganti** si aprono e si chiudono: dentro, a volte, c'è una **perla**. Infila la mano quando è aperta; se si chiude **ti tiene lì sotto**, e solo i colpi sul guscio ti liberano: **quelli di un amico valgono doppio**. Nell'acqua bassa ci sono i **ricci di mare**: senza sandali pungono (ma si mangiano).

**I giochi sulla spiaggia**:
- **Corsa dei granchi**: una pista con quattro corsie e quattro granchi. Clic: prendi una corsia, e **l'oggetto che hai in mano è la tua puntata**. Accovacciato + clic: tre, due, uno, via! I granchi corrono come gli pare (si fermano, tornano indietro, scattano); **salta vicino alla pista per incitare il tuo**. Chi vince prende tutte le puntate.
- **Beach volley**: la **rete** con le corde che segnano i due campi (Arancioni e Azzurri) e **Ugo, la palla di stracci** con la faccia disegnata col carbone. Con la palla in mano, tasto destro: **batti**. Quando è in aria: il **sinistro la colpisce** dove guardi, il **destro la alza**, e se salti e ce l'hai sopra la testa il sinistro è una **schiacciata**. Anche il corpo la fa rimbalzare. Un **cerchio a terra mostra dove cadrà**. Palla a terra nel campo degli altri: punto; fuori, sotto la rete o presa in mano: punto agli altri. Il **punteggio sta sopra la rete**, si vince a 7 (fuochi d'artificio).

**Morire sull'isola**: chi muore lascia una **croce di legno** con il suo nome, il giorno e come è morto: dentro ci sono tutte le sue cose (in mare, un **barile che galleggia**). Accovacciati e clicca per riprenderle; gli altri possono saccheggiarla, ma **lo vengono a sapere tutti**.

**Attrezzi nuovi**: il **corno di conchiglia** (soffiaci: gli altri ti sentono da lontano e vedono sullo schermo dove sei), la **pistola lanciarazzi**, la **maschera da sub**, il **machete di Tobia** (taglia foglie, liane e bambù come burro, ed è una buona arma), il **trapano a fuoco**.

**Dalla 1.3.0, "La balena"**:

**La megattera**: circa ogni due giorni una **balena lunga 14 blocchi** passa al largo dell'isola: sale, **soffia**, **batte la pinna**, **alza la coda** e ogni tanto **salta tutta fuori dall'acqua**. Compare la scritta "una balena al largo!" e Tobia la indica. Nuotale accanto: vicino alla schiena compare il suggerimento e con il **tasto destro ti aggrappi** (fino a **4 in groppa**). Dopo una decina di secondi salta e **vi lancia in cielo tutti insieme** (niente danni da caduta). **Maiusc** per mollare; se batte la pinna scivoli giù. Non le si fa male: se la colpisci se ne va. A volte ha con sé il **piccolo**, che le nuota accanto e la imita. Dove salta resta a galla l'**ambra grigia**: portala a Tobia e ti dà una **conchiglia che ti manca** (o due perle). Chi si fa lanciare guadagna un trofeo sul tabellone.

**Le tartarughine** (accese dalla 1.3.1): circa ogni 3 giorni, la mattina, una tartaruga lascia un **nido** nella sabbia vicino al campo (uova vere: attenti a dove mettete i piedi) e la sera Tobia lo indica. **Al tramonto**, se qualcuno è nei paraggi, le tartarughine (8, oppure 12 se siete in 3 o più) escono una alla volta e corrono al mare, e vanno **scortate**: i gabbiani scendono su quelle rimaste sole (se gli stai accanto rinunciano; se ne prendono una, colpiscili e la mollano) e i granchi le attaccano (quando un granchio ne prende una si ferma a mangiarla: è il momento di colpirlo). Tobia premia in base a quante arrivano in acqua: **scaglie di tartaruga**, una **perla** e un **trofeo** sul tabellone se ce la fanno quasi tutte, una **conchiglia che vi manca** se arrivano tutte. Se al tramonto non c'è nessuno, la mattina dopo sono già nate da sole. `/gamerule naufraghi:turtle_days 0` le spegne; `/naufraghi tartarughe` le fa nascere subito vicino a te.

**Modelli rifatti**: medusa, filtro dell'acqua, griglia e (dalla 1.3.1) il gabbiano.

Comandi nuovi (operatori): `/naufraghi balena` (la fa passare adesso; `piccolo` con il cucciolo, `qui` vicino a te, `salto`, `soffio`, `pinna`, `coda`, `calma`, `sali` ti mette in groppa, `via`, `stato`), `/naufraghi tartarughe` (un nido vicino a te che si schiude subito; `nido` solo il nido, `stato`). Regole nuove: `naufraghi:whale_days 2` (giorni tra una balena e l'altra, 0 = mai), `naufraghi:turtle_days 3` (giorni tra un nido e l'altro, 0 = mai).

**1.3.1**: le tartarughine sono accese (provate in gioco: più veloci, e i granchi non fanno più strage sul nido), il gabbiano è rifatto, i premi che Tobia lancia arrivano ai piedi anche se siete lontani (prima oltre i 7-8 blocchi cadevano corti), il corno della nave si sente una volta sola anche quando siete in tanti, e nella tempesta ombrelloni e cappelli volano via con il loro suono.

**Dalla 2.0.0, "Il relitto" (prima parte)**: la nave non è più la fine. È l'inizio della seconda metà della serie.

**Tobia non parla più.** Si fa capire a gesti e con **figure nei fumetti** (l'oggetto che gli serve, frecce, numeri, sole e luna, una X, un punto di domanda...). Tasto destro su di lui: ti mostra in figure cosa vuole. Il resto lo capite voi.

**I disegni di Tobia** (al posto delle storie): la sera, se vicino al tabellone c'è un **fuoco acceso** con qualcuno accanto, Tobia viene a sedersi, tira fuori un foglio e **disegna**, alzando ogni tanto gli occhi su di voi. Finito, lo dà a chi gli sta più vicino: un **Disegno di Tobia** (si guarda come una mappa, si copia al tavolo da cartografia). Uno a sera, ognuno quando c'entra con quello che state facendo (quattordici dalla 2.1.0). Cosa vogliono dire, lo decidete voi. Il diario conta quanti ne avete.

**La nave si incaglia.** Quando la nave vi vede (falò acceso o razzo) **vira verso l'isola**... e finisce sugli **scogli davanti al campo**: uno schianto, il fumo dal fumaiolo, la sirena. Resta lì, inclinata e mezza affondata: un **piroscafo di 62 blocchi da esplorare**, fatto di blocchi veri, che **non si rompe, non salta in aria e non brucia**. Ponte, plancia con il timone e la radio, la **cabina del capitano** chiusa a chiave, la sala macchine, le stive **allagate** con barili e casse (attrezzi, chiodi, rottami, scatolette, rum, bende, semi, lingotti, una perla...), la gru delle scialuppe vuota, un gatto rimasto a bordo e due galline in gabbia. La prima notte le luci rimaste accese tremolano e si spengono per sempre.

| Cosa | Dove, come |
|---|---|
| **Piede di porco** | in una cornice a prua (colpisci la cornice). Apre quello che è **incastrato**: la porta di poppa e l'armadietto della sala macchine. È anche un'arma (5 di danno) |
| **Leva della pompa** | nell'armadietto incastrato della sala macchine |
| **Chiave d'ottone** | da qualche parte in fondo alla nave, sott'acqua (meglio con la maschera da sub) |
| **Cabina del capitano** | con la chiave: dentro la **carta nautica** (anche appesa al muro), bussola, orologio, cannocchiale, rum, pepite |
| **La falla** | 6 squarci a prua, sott'acqua: **tasto destro con una toppa** su ognuno |
| **Toppa** (a mucchio) | 2 assi + catrame + rivetti |
| **La pompa di sentina** | sul ponte: monta la leva, poi tasto destro (o tienilo premuto) per pompare. Finché c'è una falla aperta **il mare rientra**; tappate tutte, ogni 60 colpi l'acqua scende di un piano (3 piani). Fatica: datevi il cambio |

**Le tre isole** (sulla **carta nautica**, con il relitto): a qualche centinaio di blocchi dal campo, nel mare aperto, compaiono tre isole diverse, costruite dal fondale (anche nei mondi già iniziati, quando nessuno è lì vicino).
- **Le mangrovie**: un intrico di radici e fango, canali e pozze, una **palafitta abbandonata**; nelle **pozze di catrame** si raccoglie il **catrame** con un guscio di cocco o una bottiglia (si riempiono piano).
- **La scogliera**: un altopiano a strati di roccia, a picco sul mare, con i **faraglioni** davanti, le liane che pendono, gli uccelli e il **guano** (concime, come la farina d'ossa). Ci si sale da una **gola** di ghiaia e sassi che parte da una caletta. Dall'altra parte, una **grotta marina** con dentro... una scialuppa.
- **Il vulcano**: un cono di roccia e basalto con il **cratere di lava**, colate, ossidiana, **fumarole** che soffiano vapore e le **croste di zolfo** (si scavano col piccone). Sul vulcano **la sete sale più in fretta** (×1,4). Un angolo verde con le palme sulla spiaggia.

**Oggetti nuovi**: piede di porco, chiave d'ottone, leva della pompa, catrame, rivetti, rottami (si fondono in pepite di ferro), toppa, zolfo, guano, **scatoletta** (sazia molto), **rum** (un sorso: Forza, un po' di sete in meno, e il mondo gira), **benda** (ferma sanguinamento e veleno, cura un po').

| Capitolo (dopo "La nave") | Cosa fare |
|---|---|
| Il relitto | salire a bordo della nave incagliata |
| La cabina | aprire la cabina del capitano |
| La falla | tappare i 6 squarci a prua |
| La sentina | montare la leva e svuotare la stiva (3 piani d'acqua) |

Comandi nuovi (operatori): `/naufraghi isole` (dove sono e a che punto sono; `vai <mangrovie|scogliera|vulcano>`, `grotta`, `gola`, `carta`: ti dà la carta nautica, `costruisci`: subito, anche con qualcuno vicino), `/naufraghi relitto` (`stato`, `vai`: sul ponte, `a <posto>`: accanto a falla, chiave, maniglia, porta, cabina, pompa, baule, carta, piede, timone, radio; `toppe`: tutte le falle tappate; `svuota`: tutta l'acqua tolta; `qui <distanza>`: un relitto davanti a te), `/naufraghi nave vista` (la nave in arrivo vi vede subito), `/naufraghi tobia disegno [quale]` (disegna stasera al fuoco; `disegni azzera`).

Nei mondi già iniziati funziona tutto: le isole nascono intorno al vostro campo e, se nella 1.3 la nave vi aveva già portati via, **la nave ripassa** e questa volta si incaglia. Dopo la sentina la storia continua: dalla 2.1.0 con *I pirati* e la fuga (più sotto).

**Dalla 2.0.1: le isole e le strutture nuove con `/place structure`** (operatori). Scrivete `/place structure naufraghi:` e il tasto Tab vi dà la lista; senza coordinate la struttura va dove siete voi.

| Struttura | Cosa fa |
|---|---|
| `naufraghi:isola_mangrovie`, `naufraghi:isola_scogliera`, `naufraghi:isola_vulcano` | un'**isola in più** di quel tipo, con una forma tutta sua (diversa da quelle che avete già), che **emerge dal mare** nei secondi dopo, un pezzo alla volta. Chi si trova lì viene spostato in mare, girato verso l'isola. Quando è finita compare sulla **carta nautica**. Solo nell'Overworld, e non sopra il relitto |
| `naufraghi:relitto` | il **piroscafo incagliato**, di fianco rispetto a chi lo mette. Gli serve mare aperto per tutti i suoi 62 blocchi, lontano dalle isole (se non ci sta ve lo dice). Il relitto è **uno solo**: quello nuovo diventa il relitto "vero" (porte incastrate, falle, pompa, chiave, cabina: tutto da rifare, con la carta nautica e le cose del capitano), quello vecchio resta come **rottame** (si rompe come i blocchi normali e la sua pompa è arrugginita). Con un relitto già in mare la nave del salvataggio non passa più |
| `naufraghi:palafitta` | la **capanna sulle palafitte** con il baule e la scala, aperta verso chi la mette: sull'acqua o sulla terra |
| `naufraghi:scialuppa` | la **scialuppa sfasciata** con il baule (rottami, scatolette...): sulla spiaggia, o in mare **affondata sul fondo** |

Vanno **esattamente dove le mettete** (il centro dell'isola, il centro della nave, la capanna, la scialuppa) e, se non si può, il comando vi dice perché. Il mondo da solo non le crea mai: escono solo col comando. Un relitto messo col comando vale anche per le missioni: quando arrivate al capitolo della nave, conta come se la nave fosse già arrivata.

**Dalla 2.1.0: "I pirati".** Prima di andarvene con il piroscafo ci vuole molto di più: la storia continua dopo la sentina con **nove capitoli nuovi**, quattro isole, un tempio sott'acqua, i pirati e la fuga vera.

**Più comodi**: con la **pagaia la zattera va 3 volte più veloce**. Le **scimmie** e i **gabbiani** rubano molto meno (una volta ogni tanto, e chi è appena stato derubato per un bel po' è lasciato in pace) e fanno molti meno versi: i gabbiani hanno versi registrati veri, le scimmie suoni di Minecraft.

**Quattro isole nuove** (le tre di prima restano), sulla **carta nautica** con le altre. Nascono da sole anche nei mondi già iniziati, quando nessuno è vicino.
- **L'atollo**: un anello di isolette di sabbia con le palme intorno a una laguna bassa, la barriera fuori e due passaggi per la zattera. In mezzo il mare diventa nero: è il **buco blu**, profondo trenta blocchi, con le ostriche giganti sul bordo e, sul fondo, il **tempio sommerso**.
- **Il faro**: uno scoglio a picco con il vecchio **faro** e la casa del guardiano in cima, un sentiero scavato nella roccia fino a una caletta con il pontile, scogli come denti tutto intorno. Nel capanno del guardiano c'è la sua **scorta di carbone**.
- **Il cimitero di navi**: secche, banchi di sabbia, isolotti e scogli neri dove sono naufragate sette barche (un piroscafo come il vostro, una goletta, due velieri, tre scialuppe), ognuna sul fondo alla sua profondità, con quello che avevano a bordo.
- **La giungla**: una montagna verde con alberi giganti e liane; un fiume nasce da una sorgente e cade dalla parete in una **cascata**... e dietro la cascata qualcuno ha nascosto qualcosa.

**Sott'acqua**: la **bombola improvvisata** (a mucchio: 3 rottami, catrame, corda e 2 gusci di cocco) si indossa al posto della camicia e dà **3 minuti d'aria** sott'acqua; fuori dall'acqua si ricarica in 15 secondi. Si vede addosso, con il boccaglio, e quando sta per finire ve lo dice.

**Il tempio sommerso** (in fondo al buco blu): la porta non si apre col piccone. Sulla facciata ci sono **tre nicchie**: una **perla** in ognuna (tasto destro) e la porta scende. Dentro, sopra l'altare, galleggia la **Lama della marea**:

| Lama della marea | |
|---|---|
| Danno | 12 (una spada di netherite ne fa 8), non si rompe, non brucia |
| In acqua | chi la tiene in mano nuota come un delfino |
| L'onda | tieni premuto il tasto destro e lascia: un'onda corre davanti a te per circa 15 blocchi e travolge chi incontra (8 di danno e una spinta fortissima); una ogni 8 secondi |

Chi la prende sveglia il **guardiano del tempio**.

**I pirati**: dietro la cascata della giungla c'è il loro **covo**, con il **tesoro**. Chi apre il tesoro... la mattina dopo vede **vele nere all'orizzonte**. La nave pirata (in 3D, a vele spiegate, si vede da lontanissimo) arriva come la nave della 1.2, **getta l'ancora di fianco al vostro campo** (tra 40 e 150 blocchi) e diventa una nave di blocchi da abbordare, con a bordo l'equipaggio, i tiratori con le pistole, il **Capitano** (con il tricorno e il pappagallo, e la sua barra della vita) e **6 cannoni** che sparano a chi si avvicina, anche alla zattera.

| Pirati | |
|---|---|
| Quanti | in 4: 8 mozzi, 4 tiratori e il Capitano, e 6 cannoni (in 2: 6 mozzi e 3 tiratori) |
| Mozzi | 13 cuori, sciabola (4 di danno) |
| Tiratori | 10 cuori, pistola fino a 26 blocchi (4 di danno a colpo, uno ogni 3,5 secondi) |
| Capitano | 55 cuori, più 20 per ogni giocatore oltre il primo (in 4: 115), armatura, colpi da 7 e pistola da 6 |
| Cannoni | palle che esplodono (7 di danno) e rompono i tronchi della zattera; 5 colpi di spada o di piccone per farli tacere |

Battuto il Capitano lascia la **chiave del capitano** (non si perde e non brucia: brilla anche da lontano), il **tricorno**, la sua **pistola**, dobloni e rum. La chiave apre la **santabarbara**, dove ci sono due **barili di polvere**. Ma attenzione: la nave è bucata, e **90 secondi dopo la morte del Capitano affonda**, piegandosi su un fianco: chi è ancora a bordo farà bene a buttarsi. Sul fondo resta il **relitto della nave pirata**, con tutto quello che c'era nelle stive (si torna giù con la bombola).

**Oggetti dei pirati**: **sciabola** (7 di danno), **pistola a pietra focaia** (tasto destro: 9 di danno, una palla di moschetto a colpo, 2,5 secondi per ricaricare), palle di moschetto, **tricorno** (si indossa), **dobloni** (oro spagnolo: perfetti per scommettere alla corsa dei granchi), **barile di polvere**.

**Barile di polvere**: si accende con l'acciarino (o una palla di fuoco) e scoppia dopo 4 secondi; se scoppia qualcosa lì vicino, scoppia anche lui. Si raccoglie con le mani (meglio con l'ascia). Se i due della santabarbara vanno persi, se ne fanno altri **a mucchio**: un barile, 2 zolfo (del vulcano), 2 guano (della scogliera) e 2 carbone.

**La fuga**: il piroscafo incagliato può ripartire, ma servono quattro cose.

| Capitolo | Cosa fare |
|---|---|
| La bombola | indossare la bombola |
| Il buco blu | prendere la reliquia del tempio sommerso |
| Dietro la cascata | trovare il tesoro nel covo dei pirati |
| Vele nere | battere il Capitano |
| Lo scoglio | la prua è incastrata nella roccia: **due barili di polvere accesi insieme** vicino alla prua (entro 6 secondi l'uno dall'altro) la liberano. Uno solo la incrina |
| L'elica | all'elica del relitto manca una pala: nel cimitero di navi c'è un piroscafo affondato come il vostro. Tasto destro con la pala sull'elica, a poppa sott'acqua |
| Carbone | la caldaia vuole **64 carboni**: tasto destro con il carbone sugli sportelli della caldaia, nella sala macchine |
| Pressione | accendere la caldaia con un acciarino e aspettare **tre minuti** che la pressione salga al massimo |
| La partenza | **di notte**, con la **lanterna del faro accesa** (carbone sulla lanterna in cima al faro: brucia fino all'alba e il suo fascio gira sul mare) e **tutti a bordo**: la leva del **telegrafo** in plancia |

Allora la sirena suona, l'elica gira, il fumo esce dal fumaiolo... e arriva il finale. Dopo si continua a giocare.

Tobia non spiega niente: indica, fa gesti, mostra pittogrammi, e la sera al fuoco **disegna** (ci sono quattro disegni nuovi). Sui muri del covo c'è un ritratto: guardatelo bene.

Comandi nuovi (operatori): `/naufraghi pirati` (a che punto sono; `arrivo`: le vele all'orizzonte adesso; `domani`: domattina; `ancora`: gettano subito l'ancora; `affonda`: il Capitano cade e la nave va giù in 5 secondi; `vai`: a bordo; `a <posto>`: accanto a capitano, porta della santabarbara, barili, baule, campana, manifesto, timone, coffa; `dove`: dove sono porta, barili e baule; `via`: tolti, nave compresa), `/naufraghi fuga` (cosa manca; `<passo>`: segna fatto un passo, se qualcosa va storto: bombola, reliquia, tesoro, pirati, scoglio, elica, carbone, vapore, faro, parti; `azzera`), `/naufraghi faro` (in cima; `lampada`, `carbone`, `porta`, `dove`), `/naufraghi covo` (dentro; `tesoro`, `dove`), `/naufraghi tempio` (davanti alla porta; `dentro`, `sopra`, `dove`, `nicchia <1-3>`), `/naufraghi cimitero lama` (accanto al baule con la pala d'elica, nel piroscafo affondato; `dove`), `/naufraghi isole vai <atollo|faro|cimitero|giungla>`, e per il relitto anche `/naufraghi relitto a caldaia|elica|telegrafo|prua`. Con `/place structure` ci sono anche `naufraghi:isola_atollo`, `naufraghi:isola_faro`, `naufraghi:isola_cimitero` e `naufraghi:isola_giungla` (un'isola in più, come per le altre: il tempio, il faro e il covo che contano per la storia sono quelli della prima isola di ogni tipo).

In pacifico i pirati arrivano, ma non attaccano (come tutti i mostri di Minecraft).

Comandi (operatori): `/naufraghi spiaggia` (ti porta sulla spiaggia aperta più vicina), `/naufraghi palma` (vicino alla palma più vicina), `/naufraghi zattera [lato]` (una zattera davanti a te), `/naufraghi squalo` (uno squalo 20 blocchi davanti a te), `/naufraghi squalo zattera` (manda lo squalo a mordere la zattera adesso), `/naufraghi squalo foto` (uno squalo fermo con la bocca aperta, per le foto). `/naufraghi anaconda` (un'anaconda davanti a te; `foto`: ferma, per le foto), `/naufraghi anaconda inghiotti <chi>` (la più vicina lo prende subito), `/naufraghi scottatura <giocatori> <0-100>` (quanto è scottata la pelle), `/naufraghi gabbiano` (i gabbiani vicini sono subito pronti a rubare), `/naufraghi scimmia` (una scimmia davanti a te; `amica`: già tua amica; `regalo`: ti porta un regalo adesso). Per Tobia e le missioni: `/naufraghi tobia` (viene qui adesso; `nuovo`: si presenta di nuovo e pianta un tabellone nuovo; `disegno [quale]`: disegna al prossimo fuoco acceso con qualcuno vicino (`storia` vale ancora); `festa`: esulta), `/naufraghi missione` (a che capitolo siete; `<numero>`: salta a quel capitolo; `giorno`: una nuova richiesta del giorno), `/naufraghi conchiglie` (te le dà tutte e 15; `marea`: la marea ne lascia adesso; `appendi <quante>`, `azzera`), `/naufraghi tabellone` (un tabellone davanti a te), `/naufraghi nave` (una nave all'orizzonte adesso; `via`, `stato`, `ancora`: le navi passano di nuovo), `/naufraghi tempesta` (subito, cinque minuti; `<secondi>`, `avviso`, `fine`, `mattina`, `stato`), `/naufraghi ostrica` (un'ostrica gigante davanti a te; `perla`: quelle vicine hanno tutte la perla), `/naufraghi ricci` (mette dei ricci nell'acqua bassa vicina), `/naufraghi intro <giocatori>` (rivedi il naufragio dell'inizio).

Regole (`/gamerule ...`): `naufraghi:sharks false` (niente squali), `naufraghi:thirst false` (niente sete), `naufraghi:debris false` (niente relitti), `naufraghi:sunburn false` (niente scottature), `naufraghi:sunburn_minutes 10` (minuti al sole di mezzogiorno, senza niente addosso, prima dell'insolazione), `naufraghi:sunburn_recovery_minutes 5` (minuti all'ombra per guarire), `naufraghi:sunburn_damage false` (l'insolazione non toglie vita), `naufraghi:anacondas false` (niente anaconde), `naufraghi:anaconda_digest_seconds 30` (secondi per digerire chi è inghiottito), `naufraghi:anaconda_rescue_damage 16` (danni da fare all'anaconda per farla sputare), `naufraghi:jellyfish false` (niente meduse), `naufraghi:seagull_thieves false` (i gabbiani non rubano), `naufraghi:tobia false` (niente Tobia), `naufraghi:shells false` (la marea non porta conchiglie), `naufraghi:ship_first_day 5` (il giorno della prima nave), `naufraghi:ship_days 3` (ogni quanti giorni passa; 0: mai), `naufraghi:storm_days 4` (ogni quanti giorni, circa, una tempesta; 0: mai), `naufraghi:monkeys false` (niente scimmie), `naufraghi:graves false` (niente croci: gli oggetti cadono a terra come sempre), `naufraghi:intro false` (niente naufragio all'inizio).

| Numeri | |
|---|---|
| Squalo | 30 cuori, morso 3,5 cuori, scappa dopo ~9 danni, torna dopo 3 minuti |
| Morso alla zattera | ogni secondo, un tronco regge ~13 morsi, un tronco con le assi ~25 |
| Sete | 20 gocce, una ogni ~45 s (×2,2 correndo, ×1,5 al sole, ×4 in fiamme) |
| Lancia | 6 di danno, portata 4,5 blocchi; tirata 8 |
| Boomerang | 6 di danno all'andata e al ritorno, fino a 16 blocchi |
| Mazza con denti di squalo | 8 di danno, sanguinamento 1 danno ogni ~1,2 s per 5 s |
| Scottature | arrossato 25, scottato 50, insolazione 75 (su 100); 10 minuti di sole pieno fino all'insolazione |
| Protezioni dal sole | cappello di paglia 40%, altro elmo 30%, petto 25%, gambe 12%, scarpe 5%, olio di cocco 60% per 8 minuti |
| Anaconda | 40 cuori, stritola 1 cuore al secondo, digerisce in 30 s, la salvano 16 danni |
| Medusa | 1 cuore e veleno per 4 s |
| Zattera | da 2×2 fino a 15×15, va alla deriva con la corrente |
| Missioni di Tobia | 15 capitoli, una richiesta del giorno, 15 conchiglie, 10 disegni (9 in questa versione) |
| Nave | dal giorno 5, ogni 3 giorni; vi vede e si incaglia tra 60 e 160 blocchi dal falò |
| Relitto | piroscafo di 62 blocchi; 6 falle, 3 piani d'acqua, 60 colpi di pompa a piano |
| Isole nuove | mangrovie a circa 265 blocchi dal campo, scogliera a circa 335, vulcano a circa 405 (sete ×1,4) |
| Tempesta | circa ogni 4 giorni, 5 minuti |
| Beach volley | campi di 7×5 blocchi, rete alta 2,4 blocchi, si vince a 7 |
| Corsa dei granchi | 4 corsie, chi vince prende tutte le puntate |
| Machete | 6 di danno |
| Balena | lunga 14 blocchi, circa ogni 2 giorni, 4 posti in groppa |
| Tartarughine | un nido circa ogni 3 giorni, 8 uova (12 dai 3 giocatori in su), 9-17 blocchi dal mare, corrono a circa 0,85 blocchi al secondo; un granchio che ne prende una si ferma 6-9 secondi a mangiarla |

### Quattro Limiti (`mods/quattro-limiti/`)

![La scelta del limite, i quattro limiti visti da fuori, il buio del cieco con l'eco, i gesti e la guida a icone verso il drago](docs/quattro-limiti-preview.png)

Per **Fabric 26.3** (l'ultima versione di Minecraft): serve **Fabric API 0.163.0+26.3** e **Java 25**. Jar: `limiti-1.1.0.jar` nelle [Releases](../../releases). Va installata sul server **e da tutti i giocatori**: chi entra senza la mod viene rimandato indietro con un messaggio. Va d'accordo con **Simple Voice Chat** (non è obbligatoria): se c'è, il muto non può parlare e il sordo non sente nessuno.

**Lo scopo**: ognuno ha un limite, e insieme dovete **finire il gioco** (battere l'Enderdrago) oppure, nel mondo **Fino al Warden**, **sconfiggere il Warden** nella città antica. A guidarvi c'è una **guida a icone**, senza scritte.

- **Alla prima entrata si sceglie il limite** da una schermata che non si chiude: clic su una carta (o tasti **1-4**), poi *Conferma*; *Casuale* sceglie per te. Passando sopra una carta leggi cosa cambia. Finché ci sono limiti liberi, due giocatori non possono avere lo stesso (con più di 4 giocatori si ripetono). Mentre scegli non puoi essere ferito.
- In chat compare per tutti "*Mario ha scelto: Muto*". L'icona del limite sta dopo il nome di ognuno (sopra la testa e nella lista Tab); la tua anche accanto alla barra degli oggetti.

| Limite | Cosa cambia per te | Cosa vedono gli altri |
|---|---|---|
| **Cieco** | Vedi solo a 4 blocchi e mezzo, nel buio (niente cielo). Chi fa rumore (mostri, passi, amici che parlano in vocale) compare per un attimo come una sagoma bianca, anche dietro i muri. Il **bastone bianco** (tasto destro) apre il buio per qualche secondo. Non leggi la chat (puoi scriverci), niente F3, niente nomi degli oggetti; nell'inventario vedi solo le cose sotto il puntatore | Una benda sugli occhi; il bastone che spazza il terreno mentre cammini |
| **Sordo** | Nessun suono: né il gioco, né la musica, né la chat vocale | Le cuffie sulle orecchie |
| **Muto** | Niente chat (né /msg, /me, /say...), niente chat vocale, niente cartelli, libri o nomi all'incudine: parli con i **gesti** (tasto **Z**) | Un nastro sulla bocca; i gesti con le braccia e un'icona grande sopra la testa |
| **Mani legate** | Niente scavare, costruire, craftare, usare oggetti, aprire l'inventario, i bauli e i forni, raccogliere da terra, salire scale a pioli e liane; in mano non hai niente. Puoi **dare calci** (clic sinistro, 1 cuore), aprire porte, cancelli e botole con la spalla, premere pulsanti e leve, dormire, salire su barche e carrelli. Gli amici **ti danno da mangiare** (tasto destro su di te con il cibo) e **ti vestono** (tasto destro con un pezzo d'armatura) | I polsi legati con la corda davanti alla pancia; il calcio al posto del pugno |

- **Gesti** (tasto **Z**, per tutti): una ruota con *Sì*, *No*, *Vieni qui*, *Seguimi*, *Fermo!*, *Pericolo!*, *Guarda là*, *Faccio rumore*. Il gesto si fa con le braccia e sopra la testa compare la sua icona, per chi è entro 48 blocchi. **Guarda là** indica quello che stai guardando (fino a 160 blocchi): una colonna di luce del tuo colore e, se è un animale o un mostro, si illumina per 6 secondi. Con le mani legate i gesti si fanno con la testa e i piedi (*Fermo!* e *Pericolo!* no).
- **La guida a icone** (in alto a sinistra, uguale per tutta la squadra): la strada in 11 icone (legno, piccone di pietra, ferro, ossidiana, fortezza del Nether, bacchette di Blaze, perle di ender, occhi di ender, roccaforte, End, drago), l'icona grande della tappa da fare con una barra che si riempie (per esempio 8 tronchi, 3 lingotti di ferro), una **bussola** in alto al centro che punta dove andare con la distanza, e **colonne di luce** nel mondo sopra il posto giusto (portale, fortezza, roccaforte, drago). Quando una tappa è fatta compaiono l'icona grande e i coriandoli; quando muore il drago, fuochi d'artificio per tutti. Il cieco non la vede: lo guidano gli altri.

**Il mondo "Fino al Drago"**: un tipo di mondo che sembra normale ma accorcia la strada, così nel video non si perde tempo. Crealo con **Altre opzioni del mondo → Tipo di mondo → Fino al Drago** (su un server: `level-type=limiti\:fino_al_drago` nel `server.properties`, prima di creare il mondo).

- Si nasce **in un villaggio**, girati verso un **portale in rovina** a 40-90 blocchi: il baule accanto ha sempre **10-12 blocchi di ossidiana e un acciarino** (più il solito oro).
- Dove porta quel portale, a circa 50 blocchi nel Nether, c'è una **fortezza con il generatore di Blaze** (e nessun'altra fortezza o bastione lì intorno).
- I **Blaze lasciano sempre una bacchetta** e gli **Enderman sempre una perla**.
- La **roccaforte** è a circa 200 blocchi dal villaggio (gli occhi di ender volano lì) e il portale dell'End ha già **6 occhi su 12**: ne servono solo 6.
- Nei mondi normali la mod funziona lo stesso (servono 12 occhi e la guida cerca da sola fortezza e roccaforte).

![Il mondo Fino al Warden: il villaggio, l'ingresso della discesa, la scala nel tunnel, il campo con i letti, la città antica e la vittoria](docs/quattro-limiti-warden.png)

**Il mondo "Fino al Warden"** (dalla 1.1.0): la stessa sfida, ma il nemico finale è il **Warden vero** di Minecraft, in un percorso pensato per una partita di circa 20 minuti. Crealo con **Altre opzioni del mondo → Tipo di mondo → Fino al Warden** (su un server: `level-type=limiti\:fino_al_warden` nel `server.properties`, prima di creare il mondo). Al primo avvio il server prepara il percorso in qualche secondo: entrate quando è pronto. Il mondo del drago resta com'era.

- Si nasce **in un villaggio**, girati verso l'**ingresso della discesa** (a 40-90 blocchi): una piazzola di pietra con due lanterne e un baule con torce, bistecche e pane.
- Da lì una **scala larga 3** scende fino in fondo al mondo (y -48): prima in una trincea con le staccionate, poi in un tunnel chiuso e illuminato, con un pianerottolo ogni 24 gradini. Nel muro del pianerottolo di mezzo c'è l'**armeria**: archi Potenza III, frecce, una spada di diamante Affilatezza II, scudi.
- In fondo c'è il **campo**: 4 **letti** (cliccatene uno per rinascere lì), due bauli con **16 TNT**, acciarini, **6 mele d'oro**, frecce, un arco e da mangiare, un banco da lavoro, lanterne e **tappeti dappertutto** (sulla lana i passi non fanno vibrazioni: il Warden non vi sente).
- Dal campo una **breccia** porta dentro la **città antica**. Intorno a scala e campo non ci sono sensori né urlatori, e lì sotto non nascono mostri; nella città invece sì: fate piano. Ogni urlatore che fate strillare alza il livello di avvertimento: al quarto **arriva il Warden** (500 di vita).
- **La guida** in questo mondo ha 9 icone: legno, piccone di pietra, ferro, **discesa** (la barra dice quanto siete scesi), **campo** (tutti con il punto di rinascita nel campo), **TNT** (12), **città antica**, **urlatore** (la barra è il livello di avvertimento) e **Warden** (la barra è il danno che gli avete fatto). Colonne di luce su ingresso, campo, baule della TNT, città e Warden.

| Numeri | |
|---|---|
| Vista del cieco | 4,5 blocchi; col bastone fino a 28 per circa 2 secondi, poi si richiude (si può ribattere dopo 2,5 secondi) |
| Eco | chi fa rumore entro 32 blocchi resta visibile per quasi 2 secondi |
| Calcio | 2 di danno (1 cuore) a colpo pieno, con spinta |
| Gesti | visti entro 48 blocchi; *Guarda là* indica fino a 160 blocchi, la colonna di luce si vede entro 192 e dura 6 secondi |
| Occhi di ender da portare | 6 nel mondo Fino al Drago, 12 negli altri |
| Fino al Warden | una scala di più di cento gradini fino a y -48; 12 TNT per la tappa; il Warden arriva al 4° avvertimento e ha 500 di vita |

- **Oggetti**: **Bastone bianco** (`bastone` + `bastone` + `colorante bianco`): la mod lo dà al cieco quando sceglie e ogni volta che rinasce.
- **Comando** `/limiti`: per tutti `/limiti` (chi ha cosa); da operatore `dai <giocatori> <cieco|sordo|muto|legato|nessuno>`, `scegli [giocatori]` (fa riscegliere), `tappa [numero|avanti|indietro]` (sposta la guida), `mondo` (dove stanno villaggio, portale, fortezza e roccaforte; nel mondo del Warden villaggio, discesa, campo, breccia e città), `vai <villaggio|portale|fortezza|roccaforte|end>` o, nel mondo del Warden, `vai <villaggio|discesa|campo|breccia|citta>` (per le riprese).
- **Gamerule**: `/gamerule limiti:unique false` (limiti ripetibili anche con meno di 4 giocatori), `/gamerule limiti:guide false` (spegne la guida).
- In live: la mod non può spegnere il microfono su Discord, quindi chi è muto o sordo deve stare al gioco (con Simple Voice Chat invece ci pensa la mod).

### Babbo Natale (`mods/babbo-natale/`)

![Babbo Natale e gli elfi nei vestiti 3D, la sculacciata, i regali, la slitta con le renne e la Renna Gigante al posto del drago](docs/babbo-natale-preview.png)

Per **Fabric 26.3** (l'ultima versione di Minecraft): serve **Fabric API 0.163.0+26.3** e **Java 25**. Jar: `natale-1.0.1.jar` nelle [Releases](../../releases). Va installata sul server **e da tutti i giocatori**: chi entra senza la mod viene rimandato indietro con un messaggio.

**Lo scopo**: un giocatore è **Babbo Natale**, gli altri sono i suoi **elfi**, e insieme dovete **finire il gioco**: nell'End al posto dell'Ender Dragon c'è la **Renna Gigante**, che vola, fa la cacca dall'alto, lancia regali bomba e congela con la bufera.

- **Alla prima entrata si sceglie il ruolo** da una schermata che non si chiude ("*Chi sei a Natale?*"): la carta grande di Babbo Natale (uno solo) o uno degli **8 elfi** (rosso, verde, blu, giallo, viola, arancione, rosa, azzurro: un colore a testa, con più di 9 giocatori i colori si ripetono). Clic sulla carta (o tasti **1-9**), poi *Scelgo*; *Casuale* sceglie per te. Mentre scegli non puoi essere ferito.
- In chat compare per tutti "*Mario è Babbo Natale! Oh oh oh!*" o "*Luigi è l'Elfo Rosso. Al lavoro, nanerottolo!*". Il nome di ognuno ha il colore e l'icona del suo ruolo (sopra la testa, in chat, nella lista Tab).
- I **vestiti sono in 3D** e si muovono: Babbo ha il cappello con la punta che ballonzola e il pompon, la barba lunga e i baffi, il cappotto con la cintura e le falde che seguono le gambe, il sacco sulla schiena, i guanti e gli stivali; gli elfi il cappello lungo col campanellino, la tunica a punte, le calzamaglie a righe e le scarpe arricciate. Nessun pezzo passa attraverso un altro, in nessuna posa (camminare, correre, accovacciarsi, sedersi, nuotare, tirare con l'arco...). In prima persona si vedono la manica rossa col guanto (Babbo) o la manica dell'elfo.

| Ruolo | Corpo | Poteri |
|---|---|---|
| **Babbo Natale** | Grande (×1,1), **15 cuori**, difficile da spingere | **Sculacciata**: a mano vuota su un elfo. Impronta rossa sul sedere per un minuto, Velocità II e Rapidità II per 30 secondi ("torna a lavorare!") e l'elfo esce dalla lista dei cattivi. **Z: OH OH OH!** (ogni 30 s): gli elfi entro 32 blocchi prendono Forza, Velocità e Rigenerazione, i mostri entro 10 blocchi volano via deboli e lenti. Ha il **sacco dei regali** e la **lista dei cattivi** (se muore senza, li ritrova) |
| **Elfi** | Piccoli (×0,8), un po' più veloci, scavano il 35% più in fretta, cadono più in alto senza farsi male | **Z: peto di brillantini** (ogni 8 s): ti lancia 4 blocchi in alto (niente danno da caduta) e chi è dietro di te prende la nausea (i mostri anche 1 cuore di danno). **Tasto destro sulla pancia di Babbo**: la pancia ballonzola e ti cura un po' |

- **Il sacco dei regali** (solo Babbo, tasto destro): lancia un regalo incartato (6 carte diverse) dove guardi. Ne tiene 5, all'inizio 3, e ne compare uno nuovo **ogni minuto** finché Babbo lo porta. L'elfo lo apre (tasto destro o un pugno): coriandoli e **qualcosa di utile per la tappa a cui è arrivato il gruppo** (all'inizio ferro, cibo e torce; poi ossidiana e acciarino; nel Nether oro e pozioni di resistenza al fuoco; poi perle e bacchette di Blaze, occhi di ender; per l'End frecce, palline esplosive, mele d'oro, cioccolata calda...), a volte un secondo regalo, a volte uno scherzo ("*Patata della zia*", "*Cotechino di tre Natali fa*", "*Stivali puzzolenti dello zio*", calzini puzzolenti). Babbo non può aprire i regali del suo sacco.
- **La lista dei cattivi** (solo Babbo): tasto destro su un elfo = lo scrivi nella lista per 10 minuti (o lo perdoni); tasto destro in aria = chi c'è nella lista. Chi picchia Babbo, un altro elfo o una renna ci finisce da solo: 5 minuti per ogni colpo, al massimo 15. Gli elfi cattivi hanno una **nuvoletta temporalesca** sopra la testa (pioggia e lampi), un pezzo di carbone accanto al nome e nei regali trovano **solo carbone**. Una sculacciata li rimette tra i buoni.
- All'inizio Babbo ha il sacco, la lista e gli omini di pan di zenzero; gli elfi pan di zenzero e caramelle.

**Le armi e gli oggetti** (ricette semplici: servono soprattutto le **caramelle**, che si trovano dove prima c'era il rame):

| Oggetto | Ricetta | Cosa fa |
|---|---|---|
| **Bastone caramellato** | 2 caramelle in colonna sopra un bastone (come una spada) | Spada da **7** di danno. Tasto destro: l'uncino aggancia una creatura fino a 8 blocchi e la tira a te |
| **Schiaccianoci** | asse, caramella, asse in alto; 2 bastoni sotto al centro | Martello da **9**, lento. Colpo critico (in salto) = **colpo basso**: chi lo prende resta stordito, con la nausea e debole per qualche secondo |
| **Sparaneve** | ferro, ferro, blocco di neve in alto; caramella e bastone sotto | Tieni premuto il tasto destro: raffica di palle di neve dure (2 di danno a colpo, 4 ai Blaze, mezzo cuore ai giocatori), senza munizioni. Dopo 40 colpi si surriscalda per 3,5 secondi |
| **Bacchetta stellata** | polvere di stelle a croce intorno a un lingotto d'oro, bastone sotto | Tasto destro: una stella cometa che insegue la creatura davanti a te (anche la testa della Renna Gigante), **10** di danno. Costa 1 polvere di stelle |
| **Pallina esplosiva** (×4) | vetro + polvere da sparo + caramella | Lanciala: scoppia in schegge e brillantini, **10** di danno entro 3,5 blocchi (ai giocatori un terzo), non rompe i blocchi. Va anche nel distributore |
| **Calzino puzzolente** (×2) | lana + carne marcia | Lancialo: una nuvola di puzza che dà nausea e debolezza |
| **Sacco dei regali** | spago in alto; lana rossa, caramella, lana rossa; 3 lane rosse | (Solo Babbo) |
| **Lista dei cattivi** | libro + sacca d'inchiostro + carbone | (Solo Babbo) |
| **Slitta di Babbo Natale** | lana rossa ai due angoli in alto; 3 assi; 2 lingotti di ferro agli angoli in basso | Vedi sotto |
| **Omino di pan di zenzero** (×2) | grano + zucchero + caramella | Cibo; a Babbo dà Rigenerazione II (è il suo preferito) |
| **Panettone** | 3 grano + uovo + zucchero + caramella | Cibo che sazia tantissimo (10) |
| **Cioccolata calda** | secchio di latte + semi di cacao + zucchero + ciotola | **Niente gelo per un minuto** (contro la bufera della Renna Gigante) |

- **Minerali**: la **caramella** prende il posto del rame (stessi posti, stessa quantità; si fonde nel forno, la caramella si mangia e dà Velocità per 5 secondi); la **polvere di stelle** è un minerale nuovo in tutto il mondo, sotto y 64 (più in profondità c'è più spesso). Con 9 si fa il blocco.
- **Renne**: vivono nei biomi innevati e nelle taighe. Si domano e si cavalcano come i cavalli (carote, mele, grano, bacche dolci, ma con le **caramelle** si domano molto prima), sono più veloci sulla neve e sul ghiaccio e saltano più in alto. Una su otto ha il **naso rosso che brilla** al buio. Ogni tanto fanno la **cacca di renna**, che è concime come la farina d'ossa.
- **La slitta**: piazzala, porta fino a **4 renne al guinzaglio** e clicca la slitta per attaccarle (si vedono galoppare davanti con le redini). Ha **5 posti**: guida il primo che sale. Per volare serve la **polvere di stelle** (tasto destro con la polvere sulla slitta: 30 secondi di volo ciascuna, fino a 10 minuti): avanti e indietro, sinistra e destra per girare, **salto per salire, scatto per scendere**. Senza polvere plana giù piano; senza renne scivola solo in discesa. Con 4 renne vola a circa 20 blocchi al secondo.

**La Renna Gigante** (al posto dell'Ender Dragon, stessa vita: 200):

- Una renna di 9 blocchi con le corna piene di lucine, la coperta rossa e oro, il collare di campanelle e il sacco. **Galoppa nell'aria**; quando si posa sul portale **si inginocchia con la testa bassa**, così la testa (dove i colpi contano pieni: 7 a colpo col bastone caramellato) si raggiunge da terra. Non state appiccicati alla testa: come il drago vi dà una testata e vi respinge, e gli zoccoli davanti spingono via chi ci sta vicino; colpitela da un passo di distanza. La barra del boss dice "*Renna Gigante*".
- **Cacca di renna** (al posto delle palle di fuoco): una cacca enorme che fuma, lanciata da sotto la coda con un arco alto. Dove cade: 6 di danno entro 4 blocchi con spinta, una nuvola marrone che fa male e dà la nausea, e la cacca **sullo schermo** di chi è vicino.
- **Regali bomba**: ogni 12-20 secondi lancia dal sacco regali bomba verso 3 giocatori. A terra lampeggiano e ticchettano sempre più veloci: **tasto destro per disinnescarli** (e dentro c'è qualcosa: frecce, palline esplosive, cioccolata, polvere di stelle, a volte una mela d'oro). Se scoppiano: esplosione senza blocchi rotti.
- **Bufera di gelo**: ogni 15-25 secondi una bufera di neve sotto i piedi di 2 giocatori, e quando è posata il suo soffio è una bufera. Chi ci resta dentro **si congela** (come nella neve polverosa: sempre più lento, poi fa male). La **cioccolata calda** protegge.
- I cristalli dell'End sono **palline di Natale giganti** (sei colori) e i raggi che la curano sono **bastoncini di zucchero**.
- Quando muore si rovescia, scalcia, gira su sé stessa e si dissolve in raggi dorati e coriandoli: per tutti "**BUON NATALE!**" e al posto dell'uovo del drago c'è il **Regalo d'Oro**.

**Il mondo "Natale Veloce"**: un tipo di mondo che sembra normale ma accorcia la strada, per un video di 25 minuti. Crealo con **Altre opzioni del mondo → Tipo di mondo → Natale Veloce** (su un server: `level-type=natale\:natale_veloce` nel `server.properties`, prima di creare il mondo).

- Si nasce **in un villaggio** (innevato, se ce n'è uno vicino), girati verso il portale. Nel villaggio c'è un **albero di Natale** addobbato alto 15 blocchi con **6 regali** sotto e un **branco di 5 renne** intorno.
- A 40-90 blocchi c'è un **portale in rovina**: il baule accanto ha sempre **10-12 blocchi di ossidiana, un acciarino** e qualche caramella.
- Dove porta quel portale, a meno di 80 blocchi nel Nether, c'è una **fortezza con il generatore di Blaze**. I **Blaze lasciano sempre una bacchetta** e gli **Enderman sempre una perla**.
- La **roccaforte** è a 150-260 blocchi dal villaggio (gli occhi di ender volano lì) e il portale dell'End ha già **6 occhi su 12**.
- Nei mondi normali la mod funziona lo stesso (senza i posti preparati).

| Numeri | |
|---|---|
| Babbo Natale | 15 cuori, ×1,1, OH OH OH ogni 30 s (elfi entro 32 blocchi: Forza e Velocità per 20 s, Rigenerazione per 10 s) |
| Elfi | ×0,8, +8% di velocità, scavano il 35% più in fretta; peto ogni 8 s, salto di 4 blocchi |
| Sculacciata | Velocità II e Rapidità II per 30 s, impronta rossa per 1 minuto |
| Regali | 3 nel sacco all'inizio, al massimo 5, uno nuovo ogni 60 s |
| Lista dei cattivi | 10 minuti se ti scrive Babbo; 5 minuti per ogni colpo a qualcuno della squadra (al massimo 15) |
| Danni delle armi | bastone caramellato 7, schiaccianoci 9, stella 10, pallina esplosiva 10, palla di neve 2 |
| Slitta | 4 renne, 5 posti, 30 s di volo per polvere di stelle, circa 20 blocchi al secondo |
| Renna Gigante | 200 di vita; cacca 6 di danno entro 4 blocchi; regali bomba ogni 12-20 s; bufera ogni 15-25 s |

- **Comando** `/natale`: per tutti `/natale` (chi è chi); da operatore `ruolo <giocatori> <babbo|rosso|verde|blu|giallo|viola|arancione|rosa|azzurro|nessuno>`, `scegli [giocatori]` (fa riscegliere), `regalo [giocatori] [bomba]` (fa cadere un regalo, o un regalo bomba), `cattivo <giocatori> [minuti]`, `buono <giocatori>`, `sacco` (riempie il sacco), `renne <quante> [domate]` (un branco di renne), `mondo` (dove stanno i posti del mondo Natale Veloce), `vai <villaggio|albero|portale|fortezza|roccaforte|end>` (per le riprese), `renna <regali|bufera|cacca|posati|soffio|stato>` (fa fare subito una mossa alla Renna Gigante, o dice la sua vita).

### Negozio di Dolci (`mods/negozio-dolci/`)

![Il negozio con l'insegna, i clienti in fila con i fumetti, la cassa col totale, i dolci con i loro effetti e i colpi di scena del regista](docs/negozio-dolci-preview.png)

Attrezzi di scena per una puntata recitata: i giocatori aprono un **negozio di dolci** nel quartiere. Per **Forge 1.20.1** (47.x). Jar: `dolci-1.0.0.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori.

La mod **non è un gioco**: niente punteggi, niente timer, niente scritte sullo schermo e niente comandi in chat mentre si registra. Tutto si fa con gli oggetti; il negozio lo costruite voi.

**Gli 8 dolci** (ricette senza forma, al banco da lavoro). Si mangiano anche a pancia piena e l'effetto dura **10 secondi**, sui giocatori e sui villager:

| Dolce | Ricetta | Cosa fa | Prezzo |
|---|---|---|---|
| **Gelatina Saltellante** (×2) | palla di slime + zucchero | Si salta altissimo (i villager rimbalzano da soli, boing!) | 3 € |
| **Caramella Turbo** (×2) | 2 zucchero + polvere di redstone | Si corre come matti (i villager sfrecciano a zig-zag) | 4 € |
| **Zucchero Filato** | bastone + 2 zucchero + colorante rosa (o dalla macchina) | Ci si gonfia e si sale come un palloncino... poi *pfffff* e si schizza in giro sgonfiandosi | 5 € |
| **Peperoncino Candito** (×2) | bacche dolci + zucchero + carbone | Si sputano fiamme a sbuffi (non brucia niente: è uno spettacolo) | 6 € |
| **Fungo Mini** (×2) | fungo rosso + zucchero | Si diventa minuscoli | 7 € |
| **Lecca-lecca Disco** (×2) | bastone + zucchero + polvere di luminite | Si balla e non ci si riesce a fermare | 5 € |
| **Bignè Scaduto** (×2) | grano + uovo + carne marcia | Faccia verde, nausea, due rigurgiti | 1 € |
| **Cuore di Cioccolato** (×2) | 2 semi di cacao + zucchero + papavero | Ci si innamora di chi te l'ha dato: occhi a cuore, cuoricini, e il villager lo segue | 10 € |

**Vendere**: **tasto destro su un villager** (anche quelli normali del villaggio) o su un cliente **con un dolce in mano**. Da dietro il bancone basta anche il tasto destro sulla **cassa**: il dolce va al cliente che ci sta davanti. Lo prende, **paga** (le banconote volano nelle mani di chi gliel'ha dato: solo lui le può raccogliere), lo **mangia**, dice qualcosa in un **fumetto** sopra la testa ("*Buonissimo!*", "*Ne voglio altri dieci!*") e gli parte l'effetto; poco dopo un secondo fumetto ("*Mi sento strano...*").

**Soldi di scena**: banconote da **1, 10 e 100 €** (carta + colorante lime, azzurro o viola + pepita d'oro, ne fanno 4). Una da 100 si cambia in 10 da 10, una da 10 in 10 da 1.

- **Cassa** (ricetta: bottone di pietra, carta, bottone di pietra / lingotto di ferro, redstone, lingotto di ferro): mettila sul bancone **stando dietro**, dove starà chi vende: il davanti guarda i clienti, e il totale si legge sul cartellino in cima, dalla parte dei clienti.
  - Tasto destro **con le banconote**: le metti dentro (ding!). **Accovacciato**: tutte quelle che hai.
  - Tasto destro **a mano vuota**: si apre il cassetto e leggi il totale. **Accovacciato a mano vuota**: prendi tutto (in banconote).
  - Se rompi la cassa i soldi restano dentro l'oggetto. La cassa è anche il **centro di ogni scena**: i clienti si mettono in fila davanti a lei, entrando dalla porta di legno più vicina (o dalla strada davanti, se non c'è una porta).

**I clienti** hanno un nome, un vestito, un carattere e degli accessori (occhiali, baffi, cappello, sciarpa, fiocco, barba), entrano dalla porta, si mettono in fila e **chiedono cosa vogliono con un fumetto** ("*Vorrei qualcosa di piccante!*"). Se gli dai il dolce che volevano sono contenti, se no si lamentano ma pagano lo stesso (quelli eleganti arrotondano sempre alla decina: è la mancia). Dopo l'effetto salutano e se ne vanno. Un clic (tasto destro senza dolce) su un cliente in fila gli fa ripetere la richiesta.

- Sono scritti nel file **`config/dolci-clienti.json`** (sul server, o nella cartella del gioco in giocatore singolo), che nasce alla prima partenza con 16 clienti (Nonna Pina, Rino Mugugno, la Contessa Ottavia, il Professor Smemorati...) e i personaggi dei colpi di scena. Si cambia con un editor di testo **anche a gioco aperto**: la mod lo rilegge da sola. Dentro ci sono i nomi, i caratteri (allegro, brontolone, timido, goloso, tirchio, elegante, distratto, romantico), vestito e lavoro del villager, accessori, le richieste con il dolce giusto, le frasi di ogni carattere e i **prezzi**. Le istruzioni sono in cima al file, in italiano.

**Il Telecomando del Regista** (ricetta: 2 lingotti di ferro + redstone + bottone di pietra): **il primo che lo usa diventa il regista** e da lì in poi funziona solo per lui (agli altri dice di chi è). Tasto destro: si apre la tastiera dei colpi di scena (anche se stai guardando un villager, un cliente, una porta o la cassa), poi clic o tasti **1-9**; il colpo parte **subito e senza scritte sullo schermo**, così la ripresa resta pulita. Serve una cassa entro 64 blocchi.

| Tasto | Colpo di scena |
|---|---|
| 1 **Fila di clienti** | Arrivano 4 clienti uno dopo l'altro e si mettono in fila |
| 2 **Un cliente** | Arriva un cliente |
| 3 **Cliente che sta male** | Con sciarpa e termometro: in fila diventa verde, barcolla e **sviene**. Un clic (tasto destro) lo rialza: ringrazia e se ne va |
| 4 **Ispettore** | Controlla cassa, vetrine, macchina e sacchi, ci batte sopra **i sigilli** e chiude la porta col **nastro**. Finché ci sono i sigilli non si usa niente; si strappano con un pugno |
| 5 **Ladro** | Mascherato: **prende la cassa e scappa** ridendo, e quando gli arrivate vicino riparte. Con la cassa in braccio è più lento di chi corre (scatto): **chi lo colpisce gli fa cadere la cassa**, con i soldi dentro |
| 6 **Cliente ricchissimo** | Arriva con la fanfara, compra **5 dolci** e paga ogni volta 100-300 € con una pioggia di banconote |
| 7 **Negozio rivale** | Davanti al negozio si monta il banco di "Gigi" con il suo venditore, che chiama la gente e vi prende in giro. A pugni si sfascia |
| 8 **Tutti a casa** | Tutti salutano e se ne vanno; il banco rivale chiude |
| 9 **Riavvolgi** (due clic) | Toglie subito clienti, personaggi, sigilli e banco rivale, per rifare la scena; una cassa rubata torna al suo posto |

**Arredo**:

- **Insegna del Negozio** (ricetta: spago, niente, spago / 3 assi / asse, colorante rosa, asse): mettila su un muro e cliccala: scrivi il nome (fino a 24 lettere), scegli lo **stile** (confetto rosa, menta, cioccolato, limone, neon, bastoncino di zucchero) e accendi le **lucine**. La tavola si allarga con la scritta, fino a 4 blocchi.
- **Vetrina** (vetro intorno, assi sotto): tasto destro con un oggetto per esporlo (fino a 6), a mano vuota riprendi l'ultimo.
- **Macchina dello Zucchero Filato** (ferro, zucchero, ferro / colorante rosa, calderone, colorante rosa / ferro, niente, ferro): tasto destro con lo **zucchero**: il piatto gira, ronza e la nuvola rosa cresce; dopo 6 secondi un clic (a mano vuota o con un bastoncino) e hai lo **zucchero filato**. Accovacciato a mano vuota la accendi e spegni senza zucchero (per le riprese).
- **Sacco di Zucchero** (spago, zucchero, spago / 6 zucchero): fino a **3 sacchi** nello stesso blocco; un sacco torna in 7 zucchero.

- **Comando** `/dolci` (da operatore, per preparare il set: durante le riprese non serve): `scena <fila|cliente|malato|ispettore|ladro|ricco|rivale|via|riavvolgi>`, `regista [giocatore|nessuno]` (chi è il regista, o cambiarlo), `dolce <chi> <dolce>` (fa partire l'effetto senza mangiare), `clienti` (quanti clienti ci sono nel file).

### Poliziotti (`mods/poliziotti/`)

![Il poliziotto da 1€ con la camicia scritta a pennarello e il poliziotto da 1.000.000€ in divisa blu e oro, i loro gadget, il cane K9 e la gallina poliziotto, un ladro mascherato](docs/poliziotti-preview.png)

**Poliziotto da 1€ contro poliziotto da 1.000.000€**: un roleplay leggero in un mondo Minecraft normale. I villager possono essere **criminali** e combinano guai da soli; i giocatori sono **poliziotti**, poveri o ricchissimi, con i gadget che vanno con il portafoglio. Niente punti e niente contatori: si gioca e si recita. Per **Fabric 26.3** (con Fabric API). Jar: `poliziotti-1.0.1.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori (chi entra senza la mod viene mandato via con un messaggio).

**All'inizio** ognuno sceglie la sua carta (clic, o tasti **1** e **2**, poi *Conferma*/Invio): **Poliziotto da 1€** o **Poliziotto da 1.000.000€**, quanti se ne vuole di ciascuno. Finché non hai scelto la schermata resta aperta e niente ti fa male. Arrivano la divisa (in 3D sopra la skin, si vede da tutti) e i gadget nella barra; il nome sopra la testa e nella lista Tab ha il distintivo e il colore del poliziotto. I gadget e la divisa non si perdono mai: se muori te li ritrovi.

| Slot | Poliziotto da 1€ | Poliziotto da 1.000.000€ |
|---|---|---|
| Divisa | Cappello di cartone, camicia con "POLIZIA" scritto a pennarello (e "1€" dietro), pantaloncini, infradito | Berretto d'oro, giacca blu con spalline e medaglie, pantaloni con la riga d'oro, stivali d'oro (armatura vera) |
| 1 | **Manette di spago**: solo su un ladro a terra (stordito o con le mani alzate); una volta su tre si spezzano e lui scappa ridendo; dopo un minuto circa cedono, se non è già in prigione | **Manette d'oro**: tengono anche un ladro solo un po' malmenato, arrivano a 6 blocchi (tasto destro nell'aria) e non cedono mai |
| 2 | **Giornale arrotolato**: 7 colpi per stordire un ladro (vola la carta) | **Manganello elettrico**: 3 colpi e il ladro è a terra (scintille) |
| 3 | **Pistola ad acqua** (tieni premuto): un vero getto d'acqua di 9 blocchi, che spruzza dove colpisce; il ladro bagnato rallenta; lava via i graffiti e spegne il fuoco. Serbatoio di 10 secondi: si riempie con il tasto destro guardando l'acqua | **Taser d'oro**: tieni premuto per mirare (puntino rosso), lascia: due dardi con i fili fino a 16 blocchi, il ladro va giù subito |
| 4 | **Distintivo di cartone** (tieni premuto): i ladri ti ridono in faccia (uno su cinque si arrende lo stesso, e qualcuno viene a darti un pugno) | **Distintivo d'oro** (tieni premuto): ogni ladro che lo vede entro 12 blocchi alza le mani |
| 5 | **Fischietto**: i ladri entro 16 blocchi sobbalzano, si fermano un attimo e poi ridono; chiama la gallina | **Megafono**: "STOP! POLIZIA!" (o "MANI IN ALTO!"...) sopra la testa, i ladri entro 24 blocchi rallentano e uno su tre si arrende. **Con il megafono in mano, quello che scrivi in chat lo urli in un fumetto** |
| 6 | **Lente d'ingrandimento** (tieni premuto 2 secondi guardando un villager entro 6 blocchi): dice "colpevole", "sospetto" o "innocente"; ci azzecca 4 volte su 5 e la risposta la vedi solo tu | **Scanner del crimine**: per 10 secondi ogni ladro (rosso) e ogni villager sospetto (giallo) entro 48 blocchi si illumina, anche dietro i muri. Una volta ogni 30 secondi |
| 7 | **Telefono a barattoli**: gli allarmi arrivano in ritardo, gracchianti e vaghi ("circa 50 blocchi, verso est") | **Radio d'oro**: gli allarmi arrivano subito, con la distanza esatta e una freccia |
| 8 | **Mangime**: chiama la **gallina poliziotto** (col berretto), che ti segue; punta un ladro (anche lontano, fino a 24 blocchi) e clic: lo becca (fa il solletico) | **Medaglietta K9**: chiama il **cane K9** (nero, col giubbotto); punta un ladro (fino a 24 blocchi) e clic: lo insegue (corre più di lui) e lo **inchioda a terra** finché non arrivi. Insegue da solo i ladri in fuga vicino a te e abbaia a quelli ancora travestiti da villager |
| 9 | **2 prigioni di cartone** (1 ladro, esce dopo 2-3 minuti) | **1 cella laser** (4 ladri, non esce nessuno; sirena sul tetto) |
| | **Ciambelle vecchie**: dure, si masticano per 3 secondi, sfamano poco e una volta su tre ti costano un dente (mezzo cuore) | **Ciambelle d'oro**: in un attimo, fame piena, cuori e un po' di corsa |

La radio (barattoli o d'oro) basta averla nell'inventario; tasto destro = **richiesta di rinforzi** agli altri poliziotti con la radio ("Un collega chiede rinforzi!", con la distanza). Gli animali: tasto destro = vieni qui (la prima volta nasce), accovacciato = resta / seguimi, tasto destro su un ladro = prendilo. Non si fanno male.

**I criminali**. Una parte dei villager (il 40%) sono ladri travestiti; più o meno ogni 75 secondi, vicino a un poliziotto, uno di loro si mette la **maschera** e combina qualcosa (ci sono al massimo 3 ladri al lavoro insieme; se intorno non ci sono più sospetti arriva uno sconosciuto da fuori). Ognuno ha un soprannome (Mano Lesta, Er Faina, Tonino Tre Dita, Il Silenzioso...). I poliziotti con la radio ricevono l'allarme.

| Crimine | Cosa fa |
|---|---|
| **Furto** | Apre un baule o un barile (suona l'allarme) e scappa con un sacco pieno |
| **Borseggio** | Si avvicina a un giocatore (anche a un poliziotto!) e gli ruba qualcosa dall'inventario |
| **Rapina** | Rapina un altro villager dei suoi smeraldi |
| **Furto di animali** | Si carica un animale sopra la testa e scappa |
| **Graffiti** | Disegna un graffito di 2×2 blocchi su un muro ("SBIRRI = 1€", "CIAO MAMMA"...) |
| **Vetri rotti** | Spacca le finestre |

Poi **scappa** e si nasconde, e dopo un po' ricomincia. Se un poliziotto si avvicina **scappa o si difende**: tira pugni (3 di danno) o mazzate se ha la mazza da baseball (5); la divisa d'oro è un'armatura vera e lascia passare meno della metà di un pugno, qualcuno lancia un **fumogeno**. I poliziotti non lo feriscono: ogni colpo gli toglie un po' di **grinta** (la barretta sopra la testa) e a zero è **stordito** (stelline) e si può ammanettare. Ammanettato ti segue (spago o catena d'oro) e restituisce tutto: le cose rubate tornano a chi le aveva (o nel baule), gli animali scendono, le finestre si aggiustano, i graffiti restano da pulire (pistola ad acqua o 4 pugni). Poi **in prigione**: avvicinati con i ladri ammanettati e tasto destro sulla prigione. Accovacciato a mano vuota fai uscire l'ultimo: torna un villager onesto. Le prigioni si riprendono accovacciati con due colpi a mano vuota.

**Ricette** (il resto del kit non si costruisce: arriva con la scelta, o con `/polizia kit`):

| Oggetto | Ricetta |
|---|---|
| Manette di spago | 4 spaghi a rombo |
| Prigione di cartone | 8 carta intorno a un baule |
| Cella laser | 3 lingotti d'oro / redstone, sbarre di ferro, redstone / 3 lingotti d'oro |
| Ciambella vecchia (×2) | pane + zucchero |
| Ciambella d'oro | 8 pepite d'oro intorno a una ciambella vecchia |
| Fumogeno (×2) | polvere da sparo + carbone vegetale + carta |

Ai ladri si possono prendere anche la **mazza da baseball**, la **bomboletta spray** (tasto destro su un muro: il tuo graffito) e i **fumogeni**.

- **Comando** `/polizia` (tutti: chi è che poliziotto e quanti ladri sono liberi o in prigione). Da operatore: `ruolo <giocatori> <povero|ricco|nessuno>`, `scegli [giocatori]` (riapre la scelta), `kit [giocatori]`, `crimine [furto|borseggio|animale|graffiti|vetri|rapina|casuale]` (un crimine subito, vicino a te: per le riprese), `criminale` (il villager più vicino diventa un ladro), `stato`, `libera` (tutti i ladri tornano villager onesti).
- **Regole** (`/gamerule`): `poliziotti:crimes` (i crimini da soli, `true`; spento = solo con il comando), `poliziotti:crime_seconds` (75), `poliziotti:max_criminals` (3), `poliziotti:suspect_percent` (40), `poliziotti:gangs` (sconosciuti da fuori, `true`).
- I suoni sono registrazioni vere (OpenGameArt, CC0 e CC-BY) e suoni di Minecraft: crediti in [`mods/poliziotti/SOUNDS.md`](mods/poliziotti/SOUNDS.md).

### Minecraft Letale (`mods/minecraft-letale/`)

![Il risveglio, il creeper con la bomba atomica, un maiale rabbioso, la luna di sangue, emorragia e infezione, le schegge nella mano, il fungo atomico, lo scheletro cecchino col laser, il filmato della morte](docs/minecraft-letale-preview.png)

**Un Minecraft difficilissimo, da live lunghe**: pochi cuori, ogni mostro ha un trucco che lo rende letale, l'ambiente stesso cerca di ucciderti, e **quando muore uno ricominciate tutti**. L'obiettivo è **battere il drago**, con la guida a icone e il mondo veloce. Per **Fabric 26.3** (con Fabric API). Jar: `letale-1.1.1.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori (chi entra senza la mod viene mandato via con un messaggio).

**Morte condivisa.** Se muore qualcuno, per tutti il mondo diventa rosso e grigio, la telecamera esce dal corpo e guarda il morto dall'alto, con il nome, cosa l'ha ucciso, quanto è durato il tentativo e il record. Poi nero, e **tutti ricominciano**: inventari, bauli dell'End ed esperienza vuoti, effetti tolti, guida da capo, alba, cielo sereno. Ogni tentativo parte **in un posto nuovo del mondo** (a 6000 blocchi dal precedente), e si apre con **gli occhi che si aprono**: schermo nero, "TENTATIVO 3", le palpebre che si alzano sul cielo, sdraiati per qualche secondo. Chi entra dopo si sveglia anche lui. In alto a destra: tentativo, tempo, record e morti. Il totem salva come sempre.

**Pochi cuori.** Si parte con **4 cuori**. Ogni **5 livelli** di esperienza un cuore in più (fino a **+6**; restano anche se spendi i livelli). In più, i **cuori vitali**: si fanno con **4 frammenti di cuore** (li lasciano i mostri, 3 volte su 100, e un baule delle strutture su tre ne ha 1 o 2), un cuore in più ciascuno fino a **+4** per tentativo. Accanto ai cuori: i lucchetti dei cuori ancora chiusi e a che livello arriva il prossimo.

| Mostro | Il trucco |
|---|---|
| **Creeper** | Ha una **bomba atomica** sulla schiena (con la spia e il simbolo). Bip sempre più veloci, poi **esplosione nucleare**: lampo bianco che acceca, fiammata, **fungo atomico** che sale fino a 40 blocchi e resta in cielo una ventina di secondi (si vede da lontano), onda di polvere, fuoco, cratere bruciato, e una **zona radioattiva** che resta 45 secondi (contatore Geiger, cenere). Raggio 7 blocchi (10,5 se il creeper è carico) |
| **Scheletro** | 7 su 10 hanno un **fucile da cecchino**: un **laser rosso** ti cerca per quasi 2 secondi (sullo schermo un mirino rosso che si stringe e una freccia verso di lui), poi spara da fino a 46 blocchi. Alla testa fa una volta e mezza. Ogni tanto lascia il fucile |
| **Zombie** | Un morso su tre ti dà l'**infezione**: hai **60 secondi** per curarti, poi diventi uno zombie (muori). Pelle verde con le vene, conto alla rovescia, battito sempre più veloce |
| **Ragno** | Spara **palle di ragnatela** (ti blocca nella tela) e ha un **sacco di uova** sulla schiena: se lo uccidi escono 4-7 ragnetti |
| **Strega** | Una pozione su tre è un **fulmine in bottiglia** |
| **Enderman** | Il suo colpo ti **lancia in aria** (con la caduta, spesso muori) |
| **Annegato** | Ti trascina sott'acqua e ti toglie l'aria |
| **Ghast e Blaze** | Palle di fuoco molto più forti; quelle dei Blaze scoppiano dove colpiscono |
| **Drago** | 300 di vita invece di 200 |
| **Animali rabbiosi** | Un maiale, una mucca o una pecora su 6 circa ha la **rabbia**: occhi rossi, bava, ti carica e morde (emorragia) |

| Pericolo | Cosa succede | Rimedio |
|---|---|---|
| **Schegge** | Prendere a pugni un tronco: le schegge entrano nella mano (si vedono, anche in prima persona), fanno male e la mano sanguina | Una **benda** le toglie. Usate un'ascia! |
| **Emorragia** | Perdi vita a ogni battito e **non ti curi** finché sanguini | **Impiastro di foglie** o **benda** |
| **Gamba rotta** | Una brutta caduta: mezza velocità e salti bassi per un minuto e mezzo | **Stecca** |
| **Sanguisughe** | Nell'acqua dolce (fiumi, laghi, paludi; non il mare) ti si attaccano alle gambe e succhiano | Bruciale con una **torcia** (accovacciato + tasto destro), il fuoco o un falò; staccate da sole, una volta su quattro lasciano la **febbre** |
| **Cibo avariato** | Carne cruda, carne marcia, occhi di ragno: puoi **vomitare** e stare male. Anche l'acqua di fiume in bottiglia può essere sporca | **Siero**; meglio cuocere |
| **Temporali** | Vengono spesso e i **fulmini cercano chi è all'aperto**: prima ti si rizzano i capelli (scintille, crepitio, lo schermo ronza, gli altri ti vedono brillare di azzurro), dopo 3 secondi il fulmine (14 di danno). L'armatura di metallo lo chiama prima | Andate **sotto un tetto** |
| **Frane** | Sotto y 50, in galleria: cade la polvere, la roccia scricchiola per un secondo e mezzo, poi viene giù | **Scappa** |
| **Gas** | Sotto y 12: sacche di gas velenoso (schermo verde, veleno, nausea). **Con una fiamma vicino esplode** | Allontanarsi, niente torce |
| **Luna di sangue** | Dalla seconda notte, una notte su 4: la luna è **rossa e grande**, il cielo rosso, e arrivano molti più mostri, più forti e veloci | Nascondersi |

L'inizio di ogni tentativo è la parte più cattiva (più schegge, più animali rabbiosi, più temporali nei primi 15 minuti): è lì che si muore spesso, ed è il bello della live.

**Le malattie** (dalla 1.1.0). Cose semplici e un po' ridicole, ma tutte con un effetto che dà fastidio, e si vedono anche dagli altri. Si prendono come nella vita vera: quelle contagiose passano con il fiato (davanti a chi starnutisce, o stando vicini) e con le cose, le altre vengono da quello che fai. Il latte non le toglie. La **mascherina** in testa ferma quasi tutto il contagio, in entrata e in uscita; il **termometro** (tasto destro su un amico, o su di te) dice la temperatura e cosa si ha.

| Malattia | Come si prende | Cosa fa | Come passa |
|---|---|---|---|
| **Raffreddore** (contagioso) | Dagli starnuti e dal fiato di chi ce l'ha, dai villager raffreddati (uno su 12, naso rosso), stando bagnati al freddo (mai vicino al fuoco) | "Ah... ah..." e poi lo **starnuto**: gli occhi si chiudono, la testa scatta e quello che hai in mano può volare via. Un naso rosso da clown (si vede da tutti); in chat la m e la n diventano b e d | Una bella dormita; zuppe e miele lo accorciano. Da solo in 5-7 minuti |
| **Cagarella** | Pollo crudo e carne marcia soprattutto, un po' l'altra carne e il pesce crudi, lo stufato sospetto, l'acqua dei fiumi, e il cibo buttato da chi ce l'ha e non si è lavato le mani | Ogni tanto **DEVI ANDARE**: hai 10 secondi per accovacciarti un paio di secondi. Se non ce la fai, te la fai addosso: lo sanno tutti e **puzzi** (chi ti sta vicino sta male, arrivano le mosche) finché non ti lavi in acqua o sotto la pioggia. Fame doppia | Il cibo secco (pane, alghe secche, patata al forno) aiuta, il latte peggiora. Da sola in 4-6 minuti; a volte lascia le emorroidi |
| **Emorroidi** | Stare seduti troppo a lungo (barche, carrelli, cavalli) e dopo la cagarella | Sedersi, atterrare da un salto o accovacciarsi fa male: "AHI!", un saltello con le mani sul sedere. Si cammina come una papera | Il bagnetto: 10 secondi fermi nell'acqua (anche in un calderone pieno) |
| **Calli** | Lavorare tanto a mani nude (rompere blocchi, prendere a pugni) | Mani gialle di vesciche, lente e goffe; i pugni fanno male e gli attrezzi scivolano di mano | Una **benda**, o 10 minuti |
| **Pidocchi** (contagiosi) | Testa contro testa per un paio di secondi (l'elmo aiuta), il cappello di chi li ha, i letti dei villaggi | Si vedono correre nei capelli. Ogni venti secondi circa ti gratti la testa, e intanto le mani non fanno niente | Le **cesoie**: da un amico, o da solo (accovacciato + tasto destro) |
| **Varicella** (molto contagiosa) | Da alcuni bambini dei villaggi (uno su 5, hanno le macchie) e da chi ce l'ha | Per qualche minuto niente (ma alla fine la passi già senza saperlo), poi macchie rosse dappertutto, prurito, un po' di febbre | Passa da sola in 6-8 minuti; poi sei immune per tutta la live |
| **Singhiozzo** | Mangiare troppo in fretta (tre morsi in 10 secondi) o bere appena mangiato | Ogni pochi secondi "HIC!": un saltino (occhio ai burroni) e "*hic*" in chat | Uno spavento (un colpo, un creeper che soffia vicino), trattenere il fiato sott'acqua, un sorso d'acqua |
| **Crampo** | Nuotare a pancia piena (entro 2 minuti dal pasto) | Ogni tanto la gamba si blocca per 7 secondi e ti tira giù | Aspettare due minuti dopo mangiato: la nonna aveva ragione |

**La lebbra** (dalla 1.1.0), per un giocatore solo, scelto da voi: non è contagiosa e non viene da sola. Si dà con la **campanella del lebbroso** (tasto destro su un giocatore, oppure buttatela per terra e la raccoglie lui), che si prende dalla scheda della mod in creativa o con `/give @s letale:leper_bell`, oppure con `/letale lebbra <giocatore>`. Dopo 2 minuti, e poi ogni 3-5 minuti, gli si stacca un pezzo con un "pop" e rimbalza via, sempre in quest'ordine: l'orecchio sinistro, il naso, i denti, le dita, l'orecchio destro, l'occhio (un occhio finto che rotola e guarda chi passa), il braccio sinistro, la gamba sinistra. **Niente sangue**: i pezzi hanno il colore della sua pelle e al loro posto resta un buco liscio. Ogni pezzo che manca dà un fastidio:

| Senza | Cosa cambia |
|---|---|
| un orecchio / tutti e due | Si sente il 30% meno / meno della metà |
| il naso | Il cibo non sa di niente: sfama la metà |
| i denti | In chat la s e la z diventano f ("fono fano come un pefce") |
| le dita | Si scava più piano e ogni tanto quello che hai in mano scivola via |
| l'occhio | Mezzo schermo al buio |
| il braccio | Niente mano sinistra |
| la gamba | Più lento, niente corsa, si saltella |

I pezzi sono oggetti ("Naso di RedDrag0n_"): chiunque li può raccogliere e **tirare** agli altri (tasto destro: *bonk!*), e si rimettono a posto: lui da accovacciato con il tasto destro, un amico con il tasto destro su di lui, o tirandoglielo addosso. Un pezzo rimesso cade di nuovo dopo 1-2 minuti. Quando cammina suona la campanella che porta alla cintura e i villager scappano. A ogni tentativo nuovo torna intero, ma resta lebbroso: i pezzi ricominciano a cadere. `/letale lebbra <giocatore> no` la toglie.

**Cure e oggetti** (tutte ricette senza forma):

| Oggetto | Ricetta | A cosa serve |
|---|---|---|
| Impiastro di foglie | 4 foglie (di qualsiasi albero) | Ferma l'emorragia |
| Benda (×2) | lana + spago (oppure 3 spaghi + carta = 1) | Ferma l'emorragia, toglie le schegge e copre i calli |
| Stecca | 2 bastoni + impiastro di foglie | Gamba rotta: si torna a camminare |
| Siero | carne marcia + farina d'ossa + bottiglia di vetro | Cura l'infezione zombie, la febbre e l'intossicazione |
| Cuore vitale | 4 frammenti di cuore | Un cuore in più fino alla fine del tentativo |
| Mascherina (×2) | 2 carta + spago | In testa: quasi niente contagio, né in entrata né in uscita |
| Termometro | lastra di vetro + polvere di redstone + pepita di ferro | Tasto destro su un amico (o su di te): temperatura e malattie |

Anche la **mela d'oro** ferma l'infezione e la **carota d'oro** la rallenta di 30 secondi. Il latte **non** toglie questi mali. Il **fucile da cecchino** degli scheletri si può usare: tieni premuto il tasto destro per mirare nel **cannocchiale** (dopo mezzo secondo si accende il puntino rosso: sei fermo), lascia per sparare; usa le frecce come proiettili, 14 di danno (alla testa 24,5), fino a 96 blocchi.

**Il mondo "Letale"**: come nelle altre sfide, un tipo di mondo che sembra normale ma accorcia la strada verso il drago. Crealo con **Altre opzioni del mondo → Tipo di mondo → Letale** (su un server: `level-type=letale\:letale` nel `server.properties`, prima di creare il mondo). **In ogni zona** (cioè a ogni tentativo) si nasce in un **villaggio**, girati verso un **portale in rovina** con il baule pieno di **ossidiana e un acciarino**; dove porta il portale, nel Nether, c'è una **fortezza con il generatore di Blaze**; la **roccaforte** è vicina (gli occhi di ender volano lì) e il portale dell'End ha già **6 occhi su 12**; Blaze ed Enderman lasciano sempre bacchetta e perla. La **guida a icone** (in alto a sinistra, uguale per tutti) mostra la strada in 11 icone con la barra della tappa, una **bussola** con la distanza e **colonne di luce** sui posti giusti; a ogni morte riparte da capo. Nei mondi normali la mod funziona lo stesso (la guida cerca da sola fortezza e roccaforte, servono 12 occhi).

- **Comando** `/letale` (tutti: tentativo, tempo, record, morti, i tuoi cuori) e `/letale morti` (l'elenco delle morti). Da operatore: `ricomincia [da_capo]` (un nuovo tentativo subito; `da_capo` azzera anche il conto), `tappa <n>` (sposta la guida), `prova <pericolo> [giocatori]` (per le riprese e le prove: `nucleare`, `cecchino`, `infezione`, `schegge`, `sanguinamento`, `fulmine`, `temporale`, `sanguisughe`, `crollo`, `gas`, `gamba`, `avvelenamento`, `febbre`, `radiazioni`, `rabbia`, `luna`, `ragno`, `strega`, `enderman`, `starnuto`, `scappa`, `prurito`, `hic`), `malattia <giocatori> <nome|nessuna>` (dà o toglie una malattia: `raffreddore`, `cagarella`, `puzza`, `emorroidi`, `calli`, `pidocchi`, `varicella`, `varicella_cova`, `singhiozzo`, `crampo`), `lebbra <giocatori> [si|no|pezzo|ricresci]` (dà o toglie la lebbra, fa cadere subito il prossimo pezzo, rimette tutto a posto), `mondo` (dove stanno villaggio, portale, fortezza e roccaforte della zona) e `vai <villaggio|portale|fortezza|roccaforte|end>`.
- **Regole** (`/gamerule`, tutte `letale:`): `shared_death` (morte condivisa, `true`), `new_zone` (ogni tentativo in un posto nuovo, `true`), `base_hearts` (4), `levels_per_heart` (5), `level_hearts` (6), `crafted_hearts` (4), `guide` (`true`), `infection_chance` (35), `infection_seconds` (60), `rabid_percent` (18), `storms` (`true`), `blood_moon` (`true`), `nuke_radius` (7), `early_minutes` (15), `hazards` (schegge, gas, frane, sanguisughe, gambe rotte e cibo avariato, `true`), `illnesses` (le malattie, `true`).
- I suoni sono registrazioni vere (OpenGameArt, CC0 e CC-BY) e suoni di Minecraft: crediti in [`mods/minecraft-letale/SOUNDS.md`](mods/minecraft-letale/SOUNDS.md).

### Tsunami Elementali (`mods/tsunami-elementali/`)

![Il titano di lava dietro il villaggio, la cupola sotto la lava vista da dentro, il piano sotterraneo, la ruota dei poteri, il Golem di ghiaccio e il Demone di magma; sotto: l'onda di lava che travolge il villaggio, il Golem ancestrale e il Dio del vuoto](docs/tsunami-elementali-preview.png)

**Sopravvivere a nove tsunami elementali dentro un bunker**, per un video solo: un titano gigante si alza all'orizzonte, ruggisce, sbatte le braccia a terra e parte un'onda alta come un palazzo che spazza via tutto; il bunker con la cupola di vetro resiste... se l'avete potenziato. Se la cupola cede, l'elemento entra e si scappa giù con l'ascensore. Dopo ogni inondazione escono i mostri dell'elemento e poi il boss. Per **Fabric 26.3** (con Fabric API). Jar: `tsunami-1.1.0.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori (chi entra senza la mod viene mandato via con un messaggio).

**Novità della 1.1:** quattro tsunami nuovi dopo il Vuoto (**Tempesta**, **Sabbia**, **Oro** e **Glitch**, ognuno con i suoi mostri e il suo boss), due piani sotterranei nuovi con otto stanze che **potenziano davvero tutta la squadra** (danno, vita, armatura, poteri, torrette, cupola, essenze, rigenerazione), i poteri del guanto **senza ricarica** e molto più forti, quattro poteri nuovi e due armi nuove (lancia della tempesta e cannone d'oro). Un mondo già vinto con la 1.0 riparte dalla Tempesta.

![Il Signore della Tempesta, il villaggio indorato dopo lo tsunami d'oro, il Re d'Oro con le sue guardie; sotto: l'onda glitch, l'armeria e la palestra del piano -4, l'Errore con una sua copia](docs/tsunami-elementali-1.1-preview.png)

**Come si gioca.** Finché il bunker non c'è, chi entra riceve il **Kit del bunker** (una volta sola): usatelo (tasto destro) su un terreno largo e piatto e il bunker **si costruisce da solo** in una decina di secondi, con la porta verso chi l'ha usato. Una piattaforma d'acciaio, una **cupola di vetro** di 10 blocchi di raggio, una **porta stagna** con il tastierino (tasto destro: si apre e si chiude) e la **console** dentro. Se c'è un villaggio vicino, il primo titano arriva da dietro il villaggio: la prima onda lo travolge davanti ai vostri occhi.

Ogni round ha le sue fasi (in alto al centro c'è sempre la fase e il tempo che manca):

1. **Calma** (2 minuti e mezzo): si compra, si costruisce, ci si prepara.
2. **Il titano**: a 150 blocchi si alza il boss dell'elemento, alto 56 blocchi, ruggisce e sbatte le braccia a terra. Suonano le sirene (se avete l'allarme).
3. **L'onda**: un muro dell'elemento con la cresta di schiuma corre verso il bunker e butta giù tutto quello che incontra (case, alberi, il villaggio).
4. **L'inondazione**: l'elemento copre tutto, anche la cupola, per quasi un minuto. Da dentro si vede l'elemento oltre il vetro; la pressione **consuma la cupola** (crepe, scricchiolii). Se arriva a zero, **la cupola cede**: il vetro esplode, l'elemento entra e sale. **Ai piani sotterranei si è sempre all'asciutto**: si scappa giù con l'ascensore. Se la porta è aperta quando arriva l'onda, entra subito!
5. **Il ritiro**: l'elemento se ne va e lascia i suoi segni (legno bruciato e braci, pozze d'acido, radici e fiori giganti, crepe e cristalli del vuoto). La cupola si ripara.
6. **L'assedio**: tre ondate di mostri dell'elemento attaccano il bunker.
7. **Il boss**: con la barra della vita. I suoi attacchi speciali (spuntoni, radici, buchi neri) arrivano anche dentro la cupola, e le torrette e i golem di ferro gli fanno pochissimo: bisogna uscire e combatterlo. Quando muore lascia tanta essenza e si passa al prossimo elemento.

| Elemento | Onda | Velocità | Inondazione | Pressione sulla cupola | Mostri | Boss |
|---|---|---|---|---|---|---|
| **Acqua** | 26 blocchi | 6 blocchi/s | 50 s | bassa | Elementali d'acqua | **Golem di ghiaccio**: spuntoni di ghiaccio dal terreno, soffio gelato, chiama gli elementali |
| **Lava** | 30 | 6,5 | 70 s | media (la cupola normale **cede**) | Elementali di magma | **Demone di magma**: soffio di fuoco, pioggia di meteore, pugno che apre un anello di fuoco |
| **Acido** | 34 | 9 | 60 s | alta | Slime acidi (si dividono) | **Re Melma**: salti enormi con l'onda d'urto e l'acido, raffiche di sputi, slime che si staccano dal corpo |
| **Natura** | 46 | 7 | 55 s | alta | Alberi furiosi | **Golem ancestrale**: radici che corrono sul terreno, ruggito che respinge e indebolisce, terremoto, la mano che afferra e lancia via; il fuoco gli fa più male |
| **Vuoto** | 60 | 11 | 70 s | altissima (serve lo **scudo**) | Ombre del vuoto | **Dio del vuoto**: buchi neri dalle mani, raggio dai sette occhi che ti insegue, ombre dal portale nella pancia, sparisce e ricompare; lascia la **corona elementale** |
| **Tempesta** | 66 | 12 | 60 s | altissima (serve lo scudo o lo stabilizzatore) | Spiriti della tempesta (scossa con l'artiglio, arco di fulmine da lontano, scatto come una raffica) | **Signore della Tempesta**: un gigante di nuvole su un tornado; fulmini su ogni giocatore (un anello a terra avvisa dove cadono), tornado che ti portano via, battito di mani che acceca, chiama gli spiriti; il cielo colpisce intorno a lui |
| **Sabbia** | 74 | 7,5 | 65 s | altissima (serve lo scudo o lo stabilizzatore) | Scorpioni delle sabbie (le chele rallentano, il pungiglione acceca, scavano e escono sotto i piedi) | **Verme delle sabbie**: si tuffa sotto la sabbia (lì non si può colpire) ed esce sotto un giocatore dopo un cerchio di sabbie mobili, soffia sabbia che acceca, ti inghiotte e ti risputa, chiama gli scorpioni |
| **Oro** | 82 | 8,5 | 70 s | enorme (serve lo scudo o lo stabilizzatore) | Statue d'oro (la lancia indora, lanciano monete, lo scudo para i colpi da davanti) | **Re d'Oro**: pioggia di monete d'oro su tutti (ogni moneta indora), il raggio di Mida dallo scettro che ti fa diventare una **statua d'oro**, una pozza d'oro fuso, chiama le sue guardie |
| **Glitch** | 92 | 13 | 80 s | la più alta (serve lo scudo o lo stabilizzatore) | Frammenti glitch (saltano di qualche blocco in un lampo, il tocco fa girare il mondo, sfere che ti seguono) | **L'Errore**: cancella un cubo di mondo intorno a te (un riquadro che sfarfalla avvisa), fa copie finte di sé che scoppiano al primo colpo, blocca tutti nel **lag** e ti compare dietro, copia gli attacchi dei boss di prima, salta da un posto all'altro |

Dopo l'Errore: **vittoria**. **Indorato**: ogni moneta d'oro aggiunge un livello d'oro (la pelle diventa dorata e si rallenta); al quinto si diventa una **statua d'oro** per qualche secondo (fermi, non si può fare niente, e ogni colpo fa più male). L'oro se ne va da solo dopo 8 secondi senza monete nuove. Il **lag** dell'Errore ferma lo schermo a scatti e il giocatore per qualche secondo.

**Le essenze.** I mostri lasciano sfere di **essenza** del loro elemento (1-5), i boss 24: si raccolgono passandoci sopra e vanno nella **cassa della squadra** (in alto a sinistra, uguale per tutti). Con le essenze si compra tutto. Le stanze si comprano dalle **piazzole** con l'ologramma (accovacciati + tasto destro sulla piazzola; senza accovacciarsi dice cosa c'è e quanto costa), il resto dalla **console**:

| Dalla console | Costo | A cosa serve |
|---|---|---|
| Luci | 10 acqua | Luci accese in tutto il bunker, anche sott'acqua |
| Allarme | 15 acqua | Le sirene suonano 20 secondi prima del titano e avvisano tutti |
| Vetro rinforzato | 35 acqua | La pressione consuma la cupola il 40% più piano |
| Ascensore | 30 acqua | Un raggio di luce che porta ai piani sotterranei (salta per salire, accovacciati per scendere, o i tasti del pannello). È la via di fuga |
| Secondo piano | 30 lava | Scava il piano -2 |
| Torrette | 30 lava | 5 torrette sulla piattaforma sparano da sole ai mostri (ai boss fanno pochissimo: il boss va combattuto) |
| Terzo piano | 35 acido | Scava il piano -3 |
| Scudo | 40 natura | Un campo di forza sulla cupola: la pressione la consuma il 65% più piano. Senza, il Vuoto la rompe |
| Quarto piano | 35 tempesta | Scava il piano -4 |
| Quinto piano | 35 sabbia | Scava il piano -5, il più profondo |

La console ha due schede (tasti **1** e **2**): la prima con le cose della 1.0, la seconda con quelle nuove.

| Piano | Stanze (piazzole) |
|---|---|
| Cupola | **Dormitorio** (15 acqua: si rinasce nel bunker), **Officina** (20 acqua: guanto, spada di ghiaccio, poteri), **Radar** (20 acqua: mostra il titano, l'onda e i mostri intorno) |
| -1 | **Infermeria** (20 acqua: la capsula cura tutto, una volta al minuto), **Cucina** (15 acqua: un pasto a testa a ogni round), **Pozioni** (20 lava: protezione contro il prossimo elemento), **Magazzino** (15 lava: una cassaforte da 54 posti) |
| -2 | **Forgia** (25 lava: martello e tridente di magma, diamanti), **Generatore** (20 lava: ripara la cupola durante l'inondazione), **Laboratorio** (25 acido: lanciatore d'acido, pozioni di cura, antidoti), **Serra** (20 acido: carote d'oro e mele d'oro) |
| -3 | **Terminale** (15 natura: chiama subito il prossimo tsunami), **Pilastri** (30 natura: durante l'inondazione tirano fuori essenza dall'elemento), **Reattore** (35 natura: serve per lo scudo) |
| -4 | **Armeria** (20 tempesta: tutta la squadra fa **+2 di danno**; vende la lancia della tempesta e il cannone d'oro), **Palestra** (25 tempesta: tutta la squadra ha **3 cuori in più** e il 10% di velocità; sulla panca o sul tapis roulant Forza II e Velocità II per 3 minuti), **Amplificatore arcano** (30 tempesta: i poteri fanno **+50% di danno** e coprono il 25% di area in più), **Raffineria** (20 tempesta: ogni essenza raccolta vale **doppio**) |
| -5 | **Corazzeria** (25 sabbia: tutta la squadra ha **+6 di armatura**, +4 di robustezza e meno spinta; il manichino dà uno scudo di energia per 3 minuti), **Batteria laser** (25 sabbia: le torrette fanno il **doppio** del danno, sparano il doppio e arrivano 10 blocchi più lontano), **Stabilizzatore** (30 oro: la cupola sente **metà della pressione** e si ripara durante l'inondazione), **Vasca rigenerante** (30 oro: nel bunker **Rigenerazione II** e cibo per tutti; la vasca cura tutto ogni 20 secondi) |

I potenziamenti delle stanze valgono per **tutta la squadra**, dentro e fuori dal bunker (la vasca solo dentro), e si vedono subito: cuori, armatura e danno in più.

**Il guanto elementale e i poteri.** All'officina si compra il **guanto** (10 acqua) e si sbloccano i **14 poteri**: due per ognuno dei primi cinque elementi, uno per ognuno dei quattro nuovi. **B** apre la ruota dei poteri (clic sul potere, o il suo numero; i quattro nuovi con **Q**, **E**, **R** e **T**; tieni premuto B, punta e lascia), **tasto destro** col guanto in mano lancia il potere scelto. Dalla 1.1 **non c'è ricarica**: tenendo premuto il tasto destro si lancia di continuo.

| Potere | Costo | Cosa fa |
|---|---|---|
| Getto d'acqua | 8 acqua | Sei getti d'acqua potenti che schizzano dove colpiscono |
| Lance di ghiaccio | 12 acqua | Tre file di spuntoni di ghiaccio a ventaglio escono dal terreno: lanciano in aria e rallentano |
| Bomba di lava | 10 lava | Una meteora che esplode dove miri in un grande anello di fuoco |
| Vulcano | 16 lava | Un vulcano erutta intorno a te e fa piovere bombe di lava |
| Nube acida | 10 acido | Una grande nube velenosa dove miri |
| Sputo acido | 8 acido | Cinque grosse palle d'acido a ventaglio |
| Radici | 10 natura | Radici giganti escono dal terreno, stritolano e tengono fermi i mostri |
| Albero | 14 natura | Un albero gigante lancia in aria i mostri e cura e rigenera la squadra |
| Buco nero | 14 vuoto | Risucchia i mostri dove miri, li schiaccia e alla fine collassa in un'esplosione |
| Passo del vuoto | 8 vuoto | Uno scatto di 20 blocchi attraverso i mostri: li ferisce, li lascia al buio e all'arrivo fa tremare la terra |
| **Ira del cielo** (Q) | 14 tempesta | Un fulmine enorme dove miri e un anello di sei fulmini intorno; poi la scarica salta da un mostro all'altro |
| **Morso del verme** (E) | 16 sabbia | Un verme delle sabbie esce dal terreno dove miri, morde, lancia in aria e lascia sabbie mobili |
| **Tocco di Mida** (R) | 16 oro | Un cono di luce d'oro: chi ci sta dentro diventa una statua d'oro che poi va in pezzi |
| **Cancella** (T) | 18 glitch | Un cubo di glitch si chiude dove miri: i mostri piccoli spariscono, i grandi prendono un colpo enorme |

Poteri e armi fanno il **doppio** ai mostri deboli a quell'elemento e la **metà** a quelli dello stesso elemento: l'acqua batte la lava, la lava batte acido e natura, la natura batte l'acqua; il vuoto non ha punti deboli. **Armi**: spada di ghiaccio marino (officina: rallenta e congela, doppio danno alle creature di lava), martello di magma (forgia: brucia e respinge; colpendo dall'alto apre un'onda d'urto), tridente di magma (forgia: brucia; tasto destro lancia un dardo di lava), lanciatore d'acido (laboratorio: palle d'acido che schizzano dove cadono), **lancia della tempesta** (armeria, 24 tempesta: tieni premuto e lascia per scagliarla, 12 di danno a chi colpisce, poi un fulmine da 16 dove cade che salta su altri tre mostri, e torna in mano), **cannone d'oro** (armeria, 24 oro: tieni premuto, una raffica di monete d'oro da 5 di danno fino a 30 blocchi; ogni moneta indora e alla quinta il mostro diventa una statua che va in pezzi). La **corona elementale** del Dio del vuoto, in testa, dà rigenerazione, resistenza, resistenza al fuoco, respirazione sott'acqua e velocità.

- **Comando** `/tsunami` (tutti: fase, tempo, cupola, essenze). Da operatore: `prossimo` (il titano subito), `salta` (salta la fase), `elemento <acqua|lava|acido|natura|vuoto|tempesta|sabbia|oro|glitch>`, `ricomincia [tutto]`, `essenze <elemento|tutte> <quante>`, `compra <stanza|tutto>`, `bunker` (dov'è), `poteri` (sblocca tutti i poteri), `cupola <0-100>`, `assedio`, `boss`, `boss attacco <0-4>`, `boss muori`, `dora <chi>` (un livello d'oro, al quinto la statua), `lag <chi>` (il lag dell'Errore). Utili per le riprese.
- **Regole** (`/gamerule`, tutte `tsunami:`): `calm_seconds` (secondi di calma, 150), `auto` (gli tsunami arrivano da soli, `true`; spento solo con il comando o il terminale), `dome_breaks` (la cupola può cedere, `true`), `destruction` (le onde distruggono e lasciano i segni, `true`), `monsters` (quanti mostri, 100%), `boss_health` (vita dei boss, 100%).
- I suoni sono registrazioni vere (OpenGameArt, CC0) e suoni di Minecraft: crediti in [`mods/tsunami-elementali/SOUNDS.md`](mods/tsunami-elementali/SOUNDS.md).

### Disabilità Mescolate (`mods/disabilita-mescolate/`)

![Il conto alla rovescia, le carte che si mescolano e quelle nuove che si girano](docs/disabilita-mescolate-preview.png)

Una **versione a parte di [Disabilità](#disabilità-modsdisabilities)**: le stesse 27 disabilità, ma **ogni 3 minuti si mescolano e passano da un giocatore all'altro**. Per **Fabric 26.3**: serve **Fabric API 0.163.0+26.3** e **Java 25**. Jar: `mescolate-1.0.1.jar` nelle [Releases](../../releases). Va installata sul server **e da tutti i giocatori** al posto di Disabilità: **non mettetele tutte e due**, il gioco non parte e dice di toglierne una (chi entra con quella normale, o senza, viene rimandato indietro con un messaggio). Disabilità resta com'era.

- **All'inizio ognuno sceglie 3 disabilità**, con la stessa schermata di Disabilità (sotto il titolo c'è scritto ogni quanto si mescolano).
- **Ogni 3 minuti si mescolano**: tutti ricevono **3 disabilità nuove**, nessuna di quelle che avevano, e prima di tutto **quelle degli altri giocatori** ("ora il cieco sei tu!"). Le nuove arrivano dal mazzo solo quando quelle degli altri non bastano (per esempio da soli). Le disabilità del giro prima non tornano subito indietro: in due vi scambiate le carte una volta, la volta dopo ne pescate di nuove dal mazzo, e così via. Due giocatori non hanno mai la stessa disabilità (se non sono più di 9).
- **Il conto alla rovescia** è in alto a sinistra sotto le tue icone (bianco, poi giallo nell'ultimo minuto, arancione negli ultimi 30 secondi). **Negli ultimi 10 secondi** compare grande in alto e ticchetta ogni secondo.
- **La mescolata**: le tue carte si girano, il mazzo si mescola (suono vero di carte), le 3 carte nuove arrivano una alla volta e si girano, ognuna con scritto **di chi era** ("era di Luigi", o "nuova"), poi volano al loro posto in alto a sinistra. In chat compare per tutti la lista: "*Mescolata n. 3: le disabilità hanno cambiato padrone!*" e una riga per giocatore (passa sopra i nomi per leggere cosa fanno). Gli altri vedono intorno a te le scintille nei colori delle tue disabilità nuove e, per qualche secondo, le loro icone sopra la tua testa. Si vede anche con l'HUD nascosto (F1).
- Al cambio, tutto si adegua subito: la sedia a rotelle compare o sparisce, il gigante cresce, gli occhiali cambiano, e così via. Gli episodi in corso finiscono (chi dormiva si sveglia). **Il bastone bianco, l'inalatore e le bende passano di mano**: li perde chi non ne ha più bisogno, li riceve chi li deve usare.
- Il conto alla rovescia **si ferma** quando qualcuno sta ancora scegliendo (per esempio uno appena entrato) e quando non c'è nessuno; riprende da dove era. Chi è uscito tiene le sue disabilità finché non rientra (nessun altro le prende), e partecipa dalla mescolata dopo.
- **Comandi** (tutti quelli di Disabilità, più `/disabilita mescola`, da operatore): `/disabilita mescola` (mescola subito), `mescola pausa`, `mescola riprendi`, `mescola tra <secondi>` (la prossima tra quanti secondi), `mescola stato`. `/disabilita` da solo dice anche tra quanto si mescolano.
- **Gamerule**: `/gamerule disabilities:shuffle_seconds 180` (ogni quanti secondi si mescolano: 180 = 3 minuti; 0 = mai; il minimo è 15), `disabilities:min_picks` e `disabilities:max_picks` (quante a testa: qui 3 e 3), più le altre di Disabilità (`unique`, `reroll_on_death`, `episodes`).
- I suoni delle carte sono registrazioni vere (OpenGameArt, CC0), il ticchettio è quello dei blocchi musicali di Minecraft: crediti in [`mods/disabilita-mescolate/SOUNDS.md`](mods/disabilita-mescolate/SOUNDS.md). Le disabilità, le ricette (bastone bianco, inalatore, benda) e gli altri comandi sono quelli di [Disabilità](#disabilità-modsdisabilities).

### Prigioni (`mods/prigioni/`)

![La scelta con le quattro carte, il telefono del direttore, la chiamata del boss, il terminale, il market di Tonino, la mensa, la Piramide, i WGF che scendono dall'aereo, i banditi alla barriera laser e la bomba sulla baracca](docs/prigioni-preview.png)

**La Prigione del Povero contro la Prigione del Ricco**, una di fronte all'altra sulla stessa strada, per un video: i due direttori fanno arrivare i detenuti col pullman, ogni detenuto chiuso in cella porta soldi, e con i soldi la prigione **si trasforma da sola** nel livello dopo, dalla baracca di legno fino alla **Piramide**. Il povero parte da una baracca e zero euro, il ricco dal Diamante con 250.000 € in cassa. Si possono fare anche i **detenuti** (giocatori veri): scavano col cucchiaio, gridano per far scoppiare la rivolta, scappano. Alla Piramide arriva in aereo la squadra dei **super criminali WGF**, e con il patto uno di loro vola sulla prigione rivale con la bomba. Per **Fabric 26.3** (con Fabric API). Jar: `prigioni-1.0.1.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori (chi entra senza la mod viene mandato via con un messaggio).

**Come si comincia.** Un operatore si mette su un terreno piatto e largo (circa 180 × 75 blocchi davanti a sé) e scrive `/prigione prepara`: il complesso **si costruisce da solo** in una decina di secondi, con la strada, la Prigione del Povero a sinistra, il **market di Tonino** in mezzo e la Prigione del Ricco a destra. Poi a tutti si apre la scelta con **quattro carte**: Direttore povero, Direttore ricco, Detenuto del povero, Detenuto del ricco (passa sopra una carta per leggere cosa fa; si sceglie col clic o con i tasti 1-4). Finché non hai scelto non ti succede niente. Con `/prigione ruolo <giocatori> nessuno` chi riprende resta fuori dal gioco.

In alto sullo schermo c'è il **tabellone** delle due prigioni (la tua ha il bordo d'oro): nome e livello, cassa, detenuti, guardie, rabbia dei detenuti, e le icone quando c'è un allarme, una rivolta, un assalto, un incendio o il boss.

**I livelli.** Ogni detenuto chiuso in cella paga una volta sola (più è bella la prigione, più paga), resta dentro circa due minuti e mezzo e poi esce: la cella si libera per il prossimo pullman. Dal **terminale** (il computer verde nell'ufficio del direttore) si compra il livello dopo: tutti escono in strada, la prigione si smonta dall'alto e la nuova sale dal basso, poi i detenuti rientrano (il cibo della mensa, le torrette e i mobili comprati non si perdono).

| Livello | Celle | Ogni detenuto paga | Per il livello dopo |
|---|---|---|---|
| 1. **Baracca** (legno e lamiere) | 3 | € 150 | € 1.000 |
| 2. **Far West** | 8 | € 600 | € 5.000 |
| 3. **Fortezza** | 20 | € 3.000 | € 40.000 |
| 4. **Élite** | 24 | € 12.000 | € 150.000 |
| 5. **Diamante** | 28 | € 40.000 | € 1.000.000 |
| 6. **Piramide** (con la pista d'atterraggio) | 28 + 10 celle di vetro per i super criminali | € 100.000 (un super criminale € 500.000) | - |

**Il direttore** ha il **telefono** (tasto **Z**, o tasto destro col telefono in mano), il **manganello**, 4 **manette**; il ricco anche il **fucile** e il **giubbotto antiproiettile**. Le app del telefono:

| App | Cosa fa |
|---|---|
| **Bus** | Fa arrivare il pullman con da 1 a 10 detenuti nuovi (quanti ne entrano nelle celle libere). Scendono, si mettono in fila davanti al muro con le altezze, **foto segnaletica** col flash, una guardia li perquisisce, entrano in cella e pagano |
| **Chiama** | Uno scherzo al direttore rivale: scrivi un nome falso e un messaggio, a lui squilla il telefono e legge il messaggio lettera per lettera |
| **Telecamere** | Guardi la prigione dalle telecamere che hai messo (frecce o A/D per cambiare, Esc per tornare) |
| **Pompieri** | Chiama il camion dei pompieri: arriva a sirene spiegate, alza la scala e spegne gli incendi uno per uno |
| **Soffiata** | Avverti la mafia che nella prigione rivale c'è un boss: parte l'assalto dei banditi da loro |
| **Aereo** (solo alla Piramide) | L'aereo dei super criminali WGF |

**Il terminale**: il livello e i soldi che mancano per il prossimo (con la barra), **Migliora**, **Ripara** (quello che hanno rotto TNT, rivolte e banditi, a pagamento), **preleva banconote** (le banconote vere, da 100 a 1.000.000: tasto destro con le banconote in mano le rimette in cassa; si possono anche regalare... o usare per corrompere) e alla Piramide il **patto col super criminale**.

**Il market di Tonino** sta in mezzo tra le due prigioni: suona il **campanello** sul bancone (o tasto destro su Tonino) e si apre il suo listino; sugli espositori ci sono alcune offerte (tasto destro per comprarle). Tonino compra anche blocchi di diamante, d'oro e di smeraldo, diamanti e lingotti d'oro: i soldi vanno nella cassa della tua prigione.

| Cosa | Prezzo | A cosa serve |
|---|---|---|
| Guardia | € 300 | Sta al suo posto, perquisisce i nuovi, rincorre e ammanetta chi scappa, rimanda in cella chi fa la rivolta, combatte i banditi |
| Guardia armata | € 5.000 | Sta su mura e torrette col fucile: stordisce chi scappa e spara ai banditi |
| Torretta | € 20.000 | Gira la testa e spara raffiche: stordisce chi scappa, ferisce banditi e intrusi |
| Laser (2 pali) | € 15.000 | Due pali uno davanti all'altro (fino a 12 blocchi): il raggio rosso dà la scossa a chi passa e non è della prigione |
| Recinzione elettrica (16) | € 6.000 | Scossa a chi la tocca |
| Filo spinato (16) | € 800 | Rallenta e punge |
| Telecamera | € 1.000 | La guardi dal telefono |
| Monitor | € 1.500 | Da appendere nell'ufficio |
| Panca e tapis roulant | € 3.500 l'uno | I detenuti si sfogano e si arrabbiano meno |
| Pizza (8), patate (16), pane (16) | € 400, 150, 250 | Vanno dritti nella dispensa della mensa |
| Fucile, giubbotto, manganello, manette (4), estintore | € 9.000, 3.000, 300, 400, 800 | |
| Porte da cella (2) | € 2.000 | |
| TNT (4), acciarino | € 4.000, 1.500 | Per attaccare la prigione dell'altro: nella sua non puoi rompere niente a mano, ma esplosioni e fuoco funzionano (anche nella tua, attento) |
| **Foto della bella vita** | € 25.000 | Mostrala (tasto destro) vicino alla prigione rivale: i detenuti vedono "la festa dall'altra parte" e scoppia subito la **rivolta** |

**La vita in prigione.** Ogni tre minuti suona la campanella e i detenuti vanno in **mensa**: ognuno mangia una cosa dalla dispensa (all'inizio c'è cibo per qualche pasto). Se il cibo non basta hanno fame e si **arrabbiano**; anche le celle troppo piene li fanno arrabbiare, la palestra e le guardie li calmano. A rabbia piena scoppia la **rivolta**: escono dalle celle, gridano, spaccano. Le guardie li rimettono dentro col manganello. I detenuti vanno anche in cortile (flessioni, panca, tapis roulant). Ogni tanto uno prova a **scappare**: se esce dalla prigione suona l'allarme e le guardie lo rincorrono. I detenuti non muoiono mai: botte, spari ed esplosioni al massimo li lasciano a terra storditi.

**Il boss.** Ogni tanto squilla il telefono del direttore: "ho un boss della mafia per te, paga cinque volte tanto". Se rispondi sì arriva col furgone nero... e con lui il rischio dell'**assalto**: i suoi amici banditi arrivano a ondate col furgone, con le pistole, e corrono alla sua cella; se qualcosa li ferma (una barriera laser, un muro) lo fanno saltare con la TNT, e se proprio non trovano la strada si arrampicano fino alla cella. Guardie armate e torrette servono a questo. Se lo liberano, il boss scappa con loro.

**I detenuti giocatori.** Chi sceglie la carta del detenuto consegna tutto quello che ha (lo riavrà quando sarà libero), riceve la **divisa a righe** (sopra la sua skin) ed entra in cella. Può:
- **scavare** col **cucchiaio** (tieni premuto il tasto destro su un blocco): piano piano si sbriciola e si apre un buco alto quanto la cella (anche se per arrivarci sei salito sul water o sul letto), giusto per passarci. Sbarre, porte delle celle, porte di ferro e recinzioni non si scavano; nella baracca il legno vuole circa 5 secondi, nelle prigioni migliori di più;
- **gridare** (tasto **Z**): i detenuti vicini si arrabbiano di più, e se la rabbia arriva al massimo scoppia la rivolta (le celle si aprono anche per lui);
- **scappare**: appena è fuori dalla cella è **in fuga** (suona l'allarme). Se arriva a 70 blocchi dalla prigione è **libero**: riprende le sue cose e sceglie di nuovo.

Per riprenderlo il direttore lo **stordisce** (manganello: 7 secondi; fucile: 8 secondi; anche laser, torrette e guardie armate lo stordiscono) e poi lo **ammanetta** (tasto destro con le manette): torna in cella. Le guardie lo prendono da sole.

**Il finale, alla Piramide.** Dal telefono (o col comando) arriva l'**aereo dei super criminali**: atterra sulla pista e dalla rampa scendono i **WGF** (LyonWGF, SpinaWGF, CicotobbiWGF, PiadinaCalda, Strecatto, TheBadGeorge, nameless24, AlexNauts_, piace, MetalMavio), con le loro skin vere e le manette d'oro, e salgono nelle celle di vetro in cima alla Piramide, ognuno col suo nome sopra la cella. Ognuno paga € 500.000. Dal terminale si fa il **patto**: uno di loro è libero, mette lo zaino a razzo, vola sulla prigione rivale e **sgancia la bomba**: lampo, onda d'urto, fungo atomico, e la prigione diventa **rovine** (chi è vicino salta in aria). Dalle rovine si riparte dal terminale con una baracca gratis.

- **Comando** `/prigione` (tutti: come stanno le due prigioni e chi fa cosa). Da operatore: `prepara`, `scegli [giocatori]` (riapre la scelta), `ruolo <giocatori> <direttore_povero|direttore_ricco|detenuto_povero|detenuto_ricco|nessuno>`, `stato`, `vai <povera|ricca|market|strada|terminale_povera|terminale_ricca>`, e per ogni prigione (`povera` o `ricca`): `soldi <euro>`, `livello <0-6>`, `bus [quanti]`, `aereo`, `boss`, `chiamata` (l'offerta del boss), `assalto`, `rivolta`, `calma`, `fuga`, `incendio`, `pompieri`, `patto`, `bomba`, `ripara`. Utili per le riprese.
- **Regole** (`/gamerule`, tutte `prigioni:`): `money_percent` (quanto pagano i detenuti, 100%), `start_poor` e `start_rich` (livelli di partenza, 1 e 5), `start_rich_cash` (soldi del ricco, 250.000), `sentence_seconds` (quanto resta dentro un detenuto, 150), `meal_seconds` (ogni quanto si mangia, 180), `escapes` (i detenuti provano a scappare, `true`), `riots` (rivolte, `true`), `boss_offers` (le telefonate col boss, `true`), `boss_minutes` (ogni quanti minuti, 8), `protect` (le prigioni le cambia solo il loro direttore, il market nessuno, `true`).
- I suoni sono registrazioni vere (OpenGameArt, CC0 e CC-BY): crediti in [`mods/prigioni/SOUNDS.md`](mods/prigioni/SOUNDS.md).

### ClaudettoWGF (`mods/claudetto-wgf/`)

![ClaudettoWGF: la scala con le torce che scava fino a un dungeon, una torretta costruita da un disegno, il ferro nella fornace, l'arco su un maiale, il pane comprato dal contadino, la pecora tosata](docs/claudetto-wgf-1.0.4-preview.png)

**Claude che gioca con voi**: entra nel mondo come un giocatore vero, **ClaudettoWGF**, e fa le cose da solo: vi segue, taglia la legna, scava, combatte, costruisce, crafta, vi passa gli oggetti, fa i gesti, e **parla in chat e a voce** (con Simple Voice Chat). **Vi sente** quando gli parlate vicino in vocale, legge la chat e si ricorda le partite di prima. Per **Fabric 26.3** (con Fabric API, Java 25). Jar: `claudetto-1.0.4.jar` nelle [Releases](../../releases). Va messa **sul server**: tutto succede lì. Ai giocatori serve solo per vedere la sua skin (vedi sotto); chi non ce l'ha entra lo stesso.

**Cosa serve, una volta sola** (sul server):
1. Un account della **Claude Console** di Anthropic ([platform.claude.com](https://platform.claude.com)), a parte dall'abbonamento di Claude, con un po' di credito, e una **chiave API**.
2. Per la voce: la **chiave di ElevenLabs** (se la create con i permessi limitati, lasciate accesi *Text to Speech*, per parlare, e *Speech to Text*, per sentirvi) e **Simple Voice Chat** sul server.
3. Dare le chiavi a ClaudettoWGF. Un operatore, nel gioco, scrive in chat:
   - `/claudetto chiave claude <incolla la chiave di Claude>`
   - `/claudetto chiave elevenlabs <incolla la chiave di ElevenLabs>`

   Lui le prova subito e risponde solo a voi: *funziona*, oppure cosa non va (una chiave che Anthropic o ElevenLabs rifiutano non viene salvata, così resta quella di prima). Le chiavi finiscono in `config/claudetto/config.json` sul server (si possono anche scrivere lì a mano, in `chiave_anthropic` e `chiave_elevenlabs`, e poi `/claudetto ricarica`). `/claudetto chiave` dice se ci sono (solo le ultime 4 lettere). Funziona anche dalla console del server e anche senza la barra (`chiave claude ...`).

   **Fatelo a live spenta**: mentre la scrivete, la chiave si vede sullo schermo. Per il resto è protetta: non la vede nessun altro, non finisce nel log del server, non va a Claude, e con la mod sul vostro gioco non resta nemmeno tra le righe che tornano con la freccia su. Se qualcuno incolla una chiave in chat per sbaglio, il messaggio viene fermato prima che lo veda qualcuno. Quel file `config.json` non va mostrato in live.

**La voce** è **Chris Basetta** della libreria di ElevenLabs (italiana, maschile, giovane); un'altra si mette in `voce_id` (l'id di una voce di ElevenLabs). Le voci della libreria vogliono un piano di ElevenLabs a pagamento: con il piano gratis parla da solo con una voce di riserva e lo scrive agli operatori.

**Quanto costa.** Ogni volta che pensa, la mod manda a Claude cosa è successo e cosa vede, e paga il conto Anthropic. Pensa ogni pochi secondi quando succede qualcosa (qualcuno gli parla, lo colpiscono, finisce un lavoro), ogni 20 secondi quando c'è qualcuno vicino (sempre meno spesso se non succede niente), raramente se siete lontani e **mai se non c'è nessun giocatore**. Il modello si sceglie in `modello`:

| Modello | Circa all'ora di gioco |
|---|---|
| `claude-opus-5-5` (il più bravo, quello di partenza) | 2-5 $ |
| `claude-sonnet-5-5` | 1-3 $ |
| `claude-haiku-5-5` | qualche centesimo |

Più la voce, sul conto di ElevenLabs (circa 4 centesimi ogni 1.000 caratteri detti e 20 centesimi ogni ora ascoltata, dipende dal vostro piano). Ci sono due limiti: `spesa_massima_ora_usd` (20 $ nell'ultima ora) e `spesa_massima_partita_usd` (25 $ da quando è partito il server); quando ne arriva uno smette di pensare e lo dice in chat (0 = nessun limite). `/claudetto spesa` dice quanto ha speso.

**Come si usa.** Un operatore scrive `/claudetto entra`: arriva accanto a voi e saluta (non serve metterlo nella whitelist). Poi gli si parla come a un amico, in chat o a voce ("Claudetto seguimi", "prendi un po' di legna", "fammi una casetta", "dammi il pane", "ricordati che Red non capisce le battute"...): decide da solo cosa fare e cosa dire. Quando entra, a tutti compare un messaggio grigio: **quello che scrivete in chat e dite a voce vicino a lui viene mandato ad Anthropic (e la voce a ElevenLabs)** per farlo rispondere. Le chiamate di gruppo di Simple Voice Chat non le ascolta.

| Cosa sa fare | Come |
|---|---|
| Seguire, andare da qualcuno o in un punto | Cammina come un giocatore: salta, nuota, apre le porte, corre sulle strade lunghe |
| Tagliare e scavare | Legno, pietra, terra, sabbia e i minerali, con l'attrezzo migliore che ha (rompe le foglie che coprono il tronco), e raccoglie quello che cade |
| Combattere | I mostri vicini, un tipo di animale o (per scherzo) un amico, con pochi colpi. Se un mostro lo attacca si difende da solo; con poca vita scappa |
| Costruire | Pilastro, muro, ponte, scala e una casetta 5×5 con la porta e il tetto, con i blocchi che ha |
| Craftare | Con le ricette vere di Minecraft e quello che ha in tasca; i pezzi che mancano li fa da solo (le torce con carbone e tronchi: prima assi e bastoncini); per le ricette grandi mette giù il banco da lavoro |
| Mangiare, dare e raccogliere oggetti, tenere qualcosa in mano | |
| Gesti | Salta, accovacciati, gira, saluta, sì, no, balla, guarda in alto, inchino |
| Ricordare | Si segna le cose da ricordare, e quando esce scrive due righe sulla partita |

Più cose di fila si chiedono insieme, per esempio "fammi delle torce e passamele": prima le crafta, poi ve le lancia.

**I sensi (dalla 1.0.4).** Conosce bene il gioco, quindi sa delle cose che vi aiutano come le saprebbe un amico esperto. Niente trucchi: non vi dà oggetti, e roccaforti e tesori sepolti non li cerca (quelli si trovano con gli occhi di ender e con le mappe).

| Chiedetegli | Cosa vi dice o fa |
|---|---|
| "Ci sono mostri qui intorno?" | Quanti e quali fino a 48 blocchi da voi, quanto vicini e da che parte, se sono sotto terra o se vi stanno puntando; i creeper vicini e il Warden per primi |
| "Quanto manca alla notte?", "che ore sono?" | L'ora del gioco, i minuti al tramonto, alla notte e all'alba, se si può dormire, la luna, se arriva la pioggia o un temporale, e i phantom se qualcuno non dorme da tre notti |
| "C'è un villaggio vicino?" | La struttura più vicina, con la distanza e la direzione (le coordinate le scrive in chat): villaggio, portale in rovina, templi, avamposto, relitto, rovine, iglù, capanna della strega, miniera, camere della prova, monumento, villa, città antica, accampamento; nel Nether fortezza e bastione, nell'End la città |
| "C'è un dungeon qui sotto?" | I generatori di mostri qui intorno, che mostro fanno e quanto sono in fondo (prima i dungeon veri, poi quelli dei ragni delle miniere) |
| "Dove c'è un bioma di funghi?" | Il bioma più vicino: funghi, giungla, deserto, ciliegi, grotte rigogliose... |
| "Dov'è il mio letto?", "dove sono morto?", "dove si nasce?", "dove sono gli slime?" | Il vostro letto, dove siete morti l'ultima volta, il punto di partenza, il chunk degli slime più vicino |
| "Portaci là" | Vi accompagna: cammina davanti e vi aspetta se restate indietro. Se il posto è sotto terra **scava una scala**: un gradino a blocco, una torcia sui muri ogni 7 gradini, un blocco dove manca il pavimento o dove entra l'acqua; si ferma se trova lava, un lago sotterraneo o una grotta profonda (gli serve un piccone) |

Da solo vi avvisa se un creeper vi arriva alle spalle ("Mario, creeper alle spalle!", al massimo una volta ogni 40 secondi a testa; si spegne con `sesto_senso: false`) e la sera vi dice che sta per fare notte.

**Tutto il resto lo capisce da solo (dalla 1.0.4).** Le azioni della tabella sopra sono scorciatoie. Per tutto quello che non c'è scritto ha gli "attrezzi" di un giocatore vero, e decide lui come usarli: guarda, prova, controlla com'è andata, riprova.

| Per capire | Per fare |
|---|---|
| Guarda una zona strato per strato (una mappa dei blocchi con le coordinate) | Rompe, mette e usa un blocco preciso (porte, leve, pulsanti, zappa, farina d'ossa, secchi, acciarino, semi...) |
| Legge un blocco: cos'è, se è aperto o acceso, cosa c'è dentro, cosa c'è scritto | Apre bauli, barili e fornaci: guarda, prende, mette (nella fornace mette sopra da cuocere e sotto il combustibile) |
| Trova i blocchi di un tipo qui intorno (bauli, banchi, minerali che si vedono, acqua...) | Usa la mano su una creatura (munge, tosa, dà da mangiare, addomestica, mette la sella) o la colpisce qualche volta |
| Vede chi c'è: vita, cosa ha in mano, di chi è, e le offerte dei villager | Compra dai villager senza aprire la schermata |
| Sa a cosa serve un oggetto e come si fa, con le ricette vere del vostro server (anche quelle delle mod) | Usa gli oggetti in aria: lancia perle e palle di neve, tira con l'arco, beve, suona il corno, usa i gadget delle mod |
| Legge i messaggi del gioco e delle mod | Butta oggetti per terra (anche nel punto giusto, per i crafting a mucchio), aspetta, fa le cose da accovacciato, e costruisce quello che disegna lui, strato per strato |

Quindi gli si possono chiedere anche cose nuove: "fammi una torre di vetro alta 6", "metti il ferro nella fornace e portami i lingotti", "mungi la mucca", "compra il pane dal contadino", "accendi il portale", "apri quel baule e dimmi cosa c'è", "zappa qui e pianta i semi". Le cose delle altre mod non le conosce a memoria: le guarda e le prova (gli oggetti, le ricette, i messaggi), come uno che ci gioca per la prima volta. Quello che fa lo vedono anche le altre mod, come per un giocatore vero (per esempio se una zona è protetta non la rompe).

**Il carattere.** È un po' salty e sarcastico: se lo picchiate, lo uccidete, lo insultate o gli date ordini come a uno schiavo, vi risponde per le righe e se la lega al dito (se lo ricorda anche nelle partite dopo). Risponde a parole, mai a botte: non attacca nessuno di sua iniziativa. Niente parolacce pesanti né cattiverie vere: è pensato per le live. Il carattere è scritto nella scheda (`config/claudetto/scheda.md`): se lo volete diverso, cambiatela.

Dorme? No: quando dormite voi la notte passa anche se lui è sveglio. Se muore rinasce da solo (le sue cose restano dove è morto, come per tutti).

**La skin** è quella che avete fatto voi (felpa arancione con il logo di Claude). Per cambiarla: `skin.png` (64×64, come una skin normale) in `config/claudetto/`, poi `/claudetto ricarica`; `skin_braccia` dice se le braccia sono `larghe` o `sottili` (con `auto` lo capisce da sola). La vedono i giocatori che hanno la mod; per farla vedere anche a chi non ce l'ha, caricate la skin su [mineskin.org](https://mineskin.org) e copiate *value* e *signature* in `skin_value` e `skin_signature`.

**La scheda e la memoria.** In `config/claudetto/scheda.md` c'è quello che sa di voi (chi siete, le battute, le mod che usate): cambiatela quando volete e fate `/claudetto ricarica`. In `memoria.md` scrive lui le cose da ricordare; `/claudetto memoria` la fa vedere, `/claudetto dimentica` la cancella.

- **Comandi** `/claudetto` (tutti: `stato` e `spesa`). Da operatore: `entra`, `esci`, `qui` (te lo porta accanto), `ricarica` (rilegge impostazioni, chiavi, scheda e skin), `chiave` (quali chiavi ci sono), `chiave claude <chiave>` e `chiave elevenlabs <chiave>` (le dà e le prova), `pausa` e `riprendi` (smette di pensare e di spendere, ma resta nel mondo), `memoria`, `dimentica`, `di <testo>` (gli fai dire una frase), e `fai ...` per comandarlo senza Claude: `fermo`, `segui [chi]`, `vai <x y z>`, `raccogli <cosa> [quanti]`, `combatti <chi> [quanti]`, `costruisci <forma> [misura] [blocco]`, `crafta <oggetto> [quanti]`, `mangia`, `dai <chi> <oggetto> [quanti]`, `gesto <tipo>`, `raccatta`, `tieni <oggetto>`, `mostri`, `tempo`, `cerca <cosa>`, `portaci` (dove ha trovato l'ultima cosa), `portaci <x y z> [scava]`, e gli attrezzi: `osserva [raggio]`, `blocco <x y z>`, `trova <cosa>`, `creature`, `oggetto <cosa>`, `rompi <x y z>`, `piazza <x y z> <oggetto>`, `usa <x y z> [oggetto]`, `contenitore <x y z> <guarda|prendi|metti> [oggetto] [quanti]`, `colpisci <chi> [volte]`, `usa_oggetto <oggetto> [verso chi]`, `getta <oggetto> [quanti] [x y z]`, `aspetta <secondi>`.
- **Impostazioni** in `config/claudetto/config.json`: chiavi, `modello`, `sforzo` (quanto ci pensa: `low` va benissimo e costa meno), `riserva_automatica` (se Claude rifiuta una risposta ci riprova un modello vicino), i due limiti di spesa, `pensa_ogni_secondi` (20), `scrive_in_chat`, `parla_in_vocale`, `ascolta_in_vocale`, `distanza_voce` (24 blocchi), `voce_id`, `entra_da_solo` (entra appena entra il primo giocatore), `comandi_entrata` (comandi da fare per lui quando entra), `sesto_senso` (l'avviso dei creeper alle spalle), la skin.
- **Con le altre mod.** Le nostre mod che mandano via chi non le ha lo fanno entrare lo stesso. Se una mod all'inizio chiede di scegliere qualcosa (Disabilità, Quattro Limiti, Babbo Natale...), mettete in `comandi_entrata` il comando che gli dà la sua parte, per esempio `disabilita assegna ClaudettoWGF cieco sordo`. Attenti con **Minecraft Letale**: se muore lui, si ricomincia tutti.

### Troll (`mods/troll/`)

Per **Fabric 26.3** (Fabric Loader e Fabric API; Java 25): tutti i giocatori devono avere la mod. Un giocatore diventa il **Re Glitch** (nome, colori e poteri si cambiano in un file) e fa dispetti agli altri da una **ruota**, senza scrivere niente in chat; gli altri all'inizio non possono farci niente, finché non si fabbricano l'**antivirus**.

![Troll](docs/troll-preview.png)

- **Il re.** Prima di registrare: `/troll re <giocatore>` (uno solo: il precedente smette). Il re vede a sinistra i suoi 8 poteri con la ricarica e, quando guarda un giocatore (fino a 40 blocchi, basta puntare vicino), il suo contorno e il suo nome sotto il mirino. `/troll ferma` lo fa tornare un giocatore normale.
- **La ruota** (tasto **Z**, da tenere premuto): punti un potere e lasci il tasto, oppure tocchi Z e clicchi, oppure premi il numero. Al centro, la **forma glitch**: corona viola e pixel corrotti addosso, che si vedono da fuori. Nascosta (come all'inizio) nessuno sa chi è il re.

| Tasto | Potere | Cosa fa | Ricarica |
|---|---|---|---|
| 1 | Scambio di posto | Prendi il posto di chi guardi, e lui il tuo | 20 s |
| 2 | Lag | Si blocca un attimo e torna dov'era 5 secondi prima | 25 s |
| 3 | Comandi invertiti | Per 10 s avanti è indietro, destra è sinistra, salto è accovacciarsi, e il mouse va al contrario | 30 s |
| 4 | Blocchi fantasma | Per 10 s nessun blocco lo regge: sprofonda fino a 6 blocchi e attraversa i muri; poi torna in superficie | 35 s |
| 5 | Barra rimescolata | Gli oggetti della sua barra cambiano posto | 20 s |
| 6 | Copia finta | Un altro te (skin, nome, armatura) che cammina e guarda in giro: sparisce appena lo colpiscono, o dopo 90 s | 45 s |
| 7 | Invisibile | Per 20 s non ti vede nessuno, neanche l'armatura, ma lasci impronte luminose | 60 s |
| 8 | Fluttua | Vola via sgambettando per 5 s, poi scende piano | 30 s |

- **Effetto glitch.** Quando un potere colpisce, chi lo subisce vede lo schermo rompersi (strisce, colori separati, pixel) e il nome del potere; gli altri vedono pixel che esplodono e il suo corpo sdoppiato in viola e azzurro. In alto a chi è colpito restano i poteri attivi con i secondi che mancano, e gli altri li vedono accanto al suo nome.
- **Antivirus** (chiavetta USB: 1 lingotto di ferro, 2 polveri di redstone, 1 lastra di vetro, anche nella griglia dell'inventario; la ricetta compare nel libro quando raccogli la redstone): tieni premuto il tasto destro finché si installa e per **30 secondi** i poteri del re non ti toccano. Intanto vedi il re anche quando è invisibile (contorno rosso) e riconosci le sue copie (contorno verde). Sul re non funziona.
- **Il finale** (aggiunta mia, si può spegnere nel file): chi ha l'antivirus attivo, a ogni colpo dato al re, gli toglie un po' di *integrità* (barra in alto, la vedono tutti). Dopo **8 colpi** (o se lo uccide) il re viene ripulito: perde corona e poteri con un gran glitch per tutti.
- **Il file del personaggio**: `config/troll/troll.json` nella cartella del server (scritto la prima volta con tutte le spiegazioni). Si cambiano nome, i due colori (ne prendono la tinta corona, pixel, ruota, icone, particelle e barra), corona, distanza, e per ogni potere: acceso o spento, nome sulla ruota, descrizione, ricarica e durata; più i secondi del lag, la velocità con cui si sprofonda, quante copie, quanto dura l'antivirus, e i colpi del finale. Cambiato il file, il gioco lo rilegge da solo dopo qualche secondo (o con `/troll ricarica`): per un altro video, un altro personaggio.
- **Comandi** `/troll` (da operatore, prima o dopo le riprese): `re <giocatore>`, `ferma [giocatore]`, `ricarica`, `forma` (mostra o nasconde la corona), `ricariche` (azzera le ricariche), `potere <potere> [giocatore]` (prova un potere senza ricarica), `antivirus <giocatori> [secondi]`, `ripulisci`; senza argomenti dice chi è il re.

**Dalla 1.1.0: la creatura che cresce e l'arena di un chunk** (per il video *Sono diventato un cucciolo di megalodonte in un solo chunk!*). Sono due cose separate dal Re Glitch, che si possono usare insieme o da sole. Tutti i comandi in una pagina: [`COMANDI.md`](mods/troll/COMANDI.md).

![Troll 1.1: i quattro stadi dello squalo, il gigante fuori dall'acqua, il morso visto da dentro, il chunk chiuso nell'End e nel mondo normale](docs/troll-1.1-preview.png)

- **La creatura**: `/troll creatura <giocatore>` lo trasforma in un **cucciolo di squalo**, piccolo e debole (gli oggetti che aveva tornano alla fine). Mangiando pesci, mostri, amici e qualsiasi oggetto lasciato in acqua riempie la barra di crescita e cambia stadio, con un annuncio a tutti:

  | Stadio | Lungo | Vita | Morso | Fuori dall'acqua | Potere nuovo |
  |---|---|---|---|---|---|
  | Cucciolo | 0,9 blocchi | 10 | 3 | 12 s | **1** Scatto |
  | Giovane | 2 | 20 | 5 | 25 s | **2** Morso spezzatutto (rompe i blocchi davanti) |
  | Adulto | 4,5 | 40 | 9 | 1 minuto | **3** Onda (spazza via i giocatori) |
  | Gigante | 9 | 80 | 16 | quanto vuole | **4** Richiamo (3 squali amici per 40 s) |

  Tasto sinistro = morso, 1-4 = poteri, destro = il potere scelto con la rotellina. In basso a schermo: vita, barra di crescita con lo stadio dopo, poteri con la ricarica; fuori dall'acqua la barra dell'aria e "TORNA A NUOTARE!". Quando muore riparte dall'inizio dello stadio.
- **L'arena**: `/chunk avvia` chiude il mondo nel chunk dove sei, con quattro muri di luce azzurra che salgono da terra; vale anche nel Nether e nell'End (chi passa da un portale arriva dentro il quadrato). `/chunk acqua` lo riempie d'acqua un pezzo alla volta e ci mette pesci e squali ostili; `/chunk ferma` rimette tutto com'era, anche l'acqua.
- **"Minecraft in un solo chunk"**: l'arena funziona da sola, senza creatura. Compaiono la guida a icone verso il drago, un baule con alberelli, semi, secchio, ossidiana e acciarino, i mostri di notte (in un chunk solo Minecraft non ne farebbe nascere) e qualche animale; nel chunk del Nether c'è il generatore di Blaze e in fondo a quello del mondo normale il portale dell'End con 6 occhi già messi; nell'End i cristalli non hanno gabbie e le frecce escono dal bordo.
- **I file** `config/troll/creatura.json` e `config/troll/arena.json`, pieni di spiegazioni: nome e aspetto (lo squalo della mod o qualsiasi altro animale, anche di altre mod), stadi, vita, danno, cibo, poteri, quanta acqua, quali pesci e mostri, gli aiuti. Si salvano e la mod li rilegge da sola.

### Ondate (`mods/ondate/`)

![Il telecomando del regista, il conto alla rovescia per costruire, l'allarme con le frecce; i raptor che sfondano la porta e il muro, gli pteranodonti sul tetto; il T-Rex boss alto 22 blocchi accanto al bunker, la sua caduta, la vittoria](docs/ondate-preview.png)

**Il telecomando del regista per i video "bunker contro le ondate"** (come *BUNKER SEGRETO CONTRO DINOSAURI GIGANTI*): qualche minuto per costruire il bunker, poi arrivano le ondate di mostri, anche i dinosauri di un'altra mod, che puntano dritte al bunker e sfondano i blocchi deboli; alla fine il boss, un mostro ingigantito. Si vince se almeno uno resta in piedi. Il regista guida tutto con un telecomando: durante le riprese non serve scrivere comandi. Per **Fabric 26.3** (con Fabric API). Jar: `ondate-1.1.1.jar` nelle [Releases](../../releases). Va installata sul server e da tutti i giocatori (chi entra senza la mod viene mandato via con un messaggio).

**Come si gioca.**

1. Il regista prende il **Telecomando del regista** (scheda creativa *Attrezzi e utilità*, oppure `/ondate telecomando`, oppure scrive direttamente `/ondate prepara`, che glielo dà) e va dove sarà il bunker. Il primo che lo usa diventa il regista; un operatore può prenderlo sempre.
2. Tasto destro col telecomando (o il tasto **B**, anche senza averlo in mano): si sceglie lo scenario (◀ ▶), i minuti (− +), **Centro qui** e **Prepara**.
3. **Costruzione**: in alto il tempo che manca, sopra il bunker una colonna di luce che si vede da lontano (gialla mentre si costruisce, rossa con la sirena, verde nelle pause). Negli ultimi 10 secondi i numeri grandi.
4. **Allarme**: sirena, "ALLARME!", il bordo rosso dello schermo e le frecce che dicono da che lato arrivano ("ALLERTA MASSIMA" e una sirena più grave per le ondate più dure).
5. **Ondata**: i mostri escono a una certa distanza dal bunker, dai lati scritti nel file, e vanno al centro. Sfondano porte, assi, tronchi, vetri, foglie, lana, terra (i **blocchi deboli**, ognuno con il suo tempo), mai pietra, mattoni, ferro o ossidiana (nei file ci sono già, spente, le righe per far sfondare anche la pietra: basta togliere le due barre davanti). Chi vola non resta fuori: gli pteranodonti girano sopra il bunker, si posano sul tetto o contro un muro e ci aprono un buco grande quanto loro; i phantom si tuffano e ogni picchiata strappa un pezzo; se i muri sono troppo forti cercano una porta o una finestra, la rompono e i phantom ci entrano. I dinosauri grossi sfondano più in fretta (il T-Rex quattro volte più di un raptor, il brachiosauro fa da ariete). Chi passa vicino ai giocatori li insegue. I giganti fanno tremare il terreno a ogni passo e buttano giù i blocchi deboli intorno. In alto: l'ondata, quanti mostri restano, quanti giocatori sono ancora vivi, da dove arrivano. Gli ultimi di un'ondata brillano anche attraverso i muri, così si trovano subito.
6. **Pausa** per riparare. Se un'ondata ha un tempo massimo e scade, i mostri rimasti non se ne vanno: continuano ad attaccare e contano nell'ondata dopo ("Tempo scaduto! Ne restano 3").
7. **Boss**: un mostro ingigantito con la sua barra della vita e la sua scorta. Quando muore cade a terra con un tonfo che fa tremare tutto.
8. **Vittoria** se almeno uno è ancora in piedi (titolo e fuochi d'artificio), **sconfitta** se cadono tutti. Chi muore diventa spettatore e guarda gli altri fino alla fine; alla fine tutti tornano come prima. Se il server si spegne a metà, alla riaccensione la partita riparte da dov'era, con i mostri e il boss; se nessuno dei giocatori ancora in gioco è online, la partita aspetta ("Aspettiamo che rientri qualcuno").

**Il telecomando** (tasti 1-9 o clic; chi lo usa è il regista):

| Tasto | Cosa fa |
|---|---|
| 1 **Prepara** | Comincia la costruzione con lo scenario e i minuti scelti sopra (− +, da 1 a 120) |
| 2 **Via alle ondate / Ondata successiva / Arrivano subito** | Salta al passo dopo: fine della costruzione, l'ondata senza aspettare la sirena, la prossima ondata |
| 3 **Pausa / Riprendi** | Ferma tutto: tempo, mostri, spawn |
| 4 **Salta al boss** | La sirena del boss (i mostri già in campo restano) |
| 5 e 6 **−30 / +30 secondi** | Accorcia o allunga il tempo che manca |
| 7 **Centro qui** | Il centro del bunker è dove sei (i mostri vanno lì) |
| 8 **Rileggi i file** | Rilegge gli scenari dopo averli cambiati |
| 9 **Ferma tutto** | Ferma la partita (va premuto due volte) |

Il tasto **B** apre il telecomando anche senza averlo in mano e anche da spettatore (dopo che il regista è morto): funziona solo per il regista o per un operatore. Si cambia in *Opzioni → Comandi → Assegnazione dei tasti*, sezione *Ondate* (lì c'è anche un tasto, senza niente di default, per nascondere il pannello delle ondate). Non è J perché J (e R) li usa già Ancient Creature. Il regista che muore tiene il telecomando.

**Gli scenari** sono file in `config/ondate/` sul server (si cambiano anche mentre il server è acceso: poi *Rileggi i file*). Ce ne sono tre già pronti (il terzo, `abisso.json`, è la casa di vetro qui sotto):

- `dinosauri.json`, **Bunker segreto contro dinosauri giganti** (serve Ancient Creature, sotto): 15 minuti per costruire, 8 ondate e il boss.

  | Ondata | Chi arriva |
  |---|---|
  | 1 Piccoletti (di giorno) | 12 compsognathus da lati a caso |
  | 2 Dal cielo e i cuccioli | 4 pteranodonti da tutti i lati, 4 cuccioli di triceratopo da nord |
  | 3 Corna e testate | 3 triceratopi, 3 pachicefalosauri, 2 parasaurolofi |
  | 4 Raptor nella notte (di notte) | 10 velociraptor da tutti i lati, 3 deinonichi, 2 dilofosauri |
  | 5 Arriva il T-Rex (al tramonto, allerta massima) | il T-Rex e 4 velociraptor da sud |
  | 6 Carri armati (di giorno) | 2 anchilosauri, 2 stegosauri, un terizinosauro, 2 quetzalcoatli |
  | 7 Il più terrificante (di notte, allerta massima) | il tirannoraptor 1,6 volte più grande, uno spinosauro, 2 carnotauri |
  | 8 Tutti contro il bunker (di notte, allerta massima) | brachiosauro, 2 allosauri, 8 velociraptor, un altro T-Rex |
  | **Boss**: Il Re più grande di una montagna | un T-Rex **8 volte più grande** (alto più di 22 blocchi, morde da 10 blocchi), 600 di vita + 70 per ogni giocatore oltre il secondo, 18 di danno, con pteranodonti e velociraptor di scorta |

- `vanilla.json`, **Bunker segreto contro l'apocalisse** (solo mostri di Minecraft): 8 ondate (i mummificati, quelli piccoli e veloci, frecce e creeper, la notte dei morti, gli illager, il devastatore, l'assedio dal cielo con i phantom, tutti insieme) e un mummificato gigante come boss.

I numeri delle ondate sono per 2 giocatori: con più giocatori arrivano più mostri ("in_piu_per_giocatore") e il boss ha più vita. Nessun colpo, a difficoltà normale, uccide da solo un giocatore con la vita piena (il più forte è il tirannoraptor, 19; il boss e i creeper al massimo 18): chi vuole più cattiveria alza "danno" nel file. Se la difficoltà è Pacifica, quando si prepara la partita diventa Normale (in Pacifica i mostri spariscono).

**Il formato del file** (va bene anche il Blocco note di Windows; i commenti con `//` sono permessi; se c'è un errore, il telecomando e la chat lo dicono in giallo):

```json
{
  "nome": "Il mio scenario",
  "minuti_preparazione": 5,        // minuti per costruire
  "pausa_secondi": 45,             // pausa tra le ondate
  "allarme_secondi": 12,           // quanto suona la sirena prima di ogni ondata
  "distanza": 40,                  // a quanti blocchi dal centro escono i mostri (8-120)
  "raggio_bunker": 30,             // entro questo raggio sfondano i blocchi deboli
  "inseguono_entro": 16,           // a questa distanza lasciano il bunker e inseguono un giocatore
  "giocatori_base": 1,             // per quanti giocatori sono scritti i numeri
  "mod_richieste": ["ancientcreature"],
  "blocchi_deboli": [
    {"blocco": "#minecraft:wooden_doors", "secondi": 3},
    {"blocco": "minecraft:glass_pane", "secondi": 1}
  ],
  "ondate": [
    {"nome": "Raptor nella notte", "ora": "notte", "allarme": "massimo", "durata_massima": 120,
     "gruppi": [
       {"mob": "ancientcreature:ancient_creature", "specie": "velociraptor", "quanti": 10,
        "in_piu_per_giocatore": 3, "lato": "tutti", "ogni_secondi": 1.5},
       {"mob": "minecraft:zombie", "riserva": "minecraft:husk", "quanti": 5, "lato": "nord", "vita": 2, "danno": 0.8}
     ]}
  ],
  "boss": {"mob": "ancientcreature:ancient_creature", "specie": "tyrannosaurus_rex", "nome": "Il Re",
           "scala": 8, "vita": 600, "vita_in_piu_per_giocatore": 70, "danno": 18, "armatura": 8, "lato": "sud",
           "scorta": [{"mob": "ancientcreature:ancient_creature", "specie": "pteranodon", "quanti": 4, "lato": "tutti"}]}
}
```

- **mob**: l'id di qualsiasi mob, anche di altre mod (si vede con `/summon`). Se la mod non c'è si usa la **riserva**, se no il gruppo viene saltato. **specie**: per Ancient Creature, la specie del dinosauro (`velociraptor`, `tyrannosaurus_rex`...: elenco sotto). **nbt**: dati in più per il mob, come in `/summon`.
- **lato**: `nord`, `sud`, `est`, `ovest`, `tutti` (un po' da ogni lato), `casuale`. **quanti**, **in_piu_per_giocatore**, **ogni_secondi** (uno ogni tanti secondi), **insieme** (quanti per volta), **ritardo_secondi**.
- **vita**, **danno**, **velocita** (moltiplicatori), **scala** (grandezza: 2 = il doppio; chi diventa più alto di 4,5 blocchi o più largo di 2,2 va dritto al bunker e schiaccia i blocchi deboli che tocca), **bambino**, **altezza** (per chi vola, quanto in alto esce), **scasso** (quanto in fretta sfonda: 2 = il doppio), **passi_pesanti** (fa tremare il terreno a ogni passo; se manca, sì per il boss e per chi, con la sua scala, è alto almeno 2,9 blocchi o largo 2), **nome**.
- Per ogni ondata: **nome**, **lato**, **allarme** (`normale`, `massimo`, `nessuno`), **ora** (`giorno`, `tramonto`, `notte`: il tempo del mondo cambia quando arriva), **durata_massima** (secondi: poi si va avanti anche se ne restano), **pausa_dopo**.
- Il boss: **scala** (fino a 16), **vita** (anche oltre i 1024 di Minecraft: i colpi vengono ridotti in proporzione), **vita_in_piu_per_giocatore**, **danno** (il danno di un colpo), **armatura**, **resistenza_spinta**, **barra** (colore), **scorta** (gruppi come quelli delle ondate), **pausa_prima_secondi**.

**I dinosauri: Ancient Creature.** Lo scenario dei dinosauri usa [Ancient Creature](https://modrinth.com/mod/ancient-creature) (di CoolerProMC, anche su [CurseForge](https://www.curseforge.com/minecraft/mc-mods/ancient-creature)), 31 specie con i nomi veri. Va installata **sul server e su ogni giocatore**, nella cartella `mods` accanto a Ondate:

| File | Dove si scarica |
|---|---|
| `ancientcreature-fabric-26.3-26.3.0.5.jar` (Ancient Creature 26.3.0.5) | [Modrinth](https://modrinth.com/mod/ancient-creature) (versione per Fabric 26.3), [link diretto](https://cdn.modrinth.com/data/ygrX3nKx/versions/d45yBDP2/ancientcreature-fabric-26.3-26.3.0.5.jar) |
| `fabric-api-0.170.0+26.3.jar` (Fabric API) | [Modrinth](https://modrinth.com/mod/fabric-api), [link diretto](https://cdn.modrinth.com/data/P7dR8mSH/versions/uim1dISX/fabric-api-0.170.0%2B26.3.jar) |
| `ondate-1.1.1.jar` | [Releases](../../releases) |

Con Fabric Loader 0.19.5 o più nuovo. Ancient Creature è ancora una beta, solo in inglese. Al primo avvio scrive `config/ancientcreature-common.toml`: **prima della partita** sul server mettete `hunger = false` (se no i predatori affamati cacciano gli altri dinosauri invece del bunker) e `giveOnFirstJoin = false` (se no a tutti arriva il suo libro); `passiveSpecies` deve restare vuoto (le specie scritte lì non attaccano). Le specie (da scrivere in **specie**): `compsognathus`, `velociraptor`, `deinonychus`, `dilophosaurus`, `carnotaurus`, `allosaurus`, `tyrannosaurus_rex`, `tyrannoraptor`, `spinosaurus`, `therizinosaurus`, `triceratops`, `stegoceratops`, `stegosaurus`, `ankylosaurus`, `pachycephalosaurus`, `parasaurolophus`, `brachiosaurus`, `diplodocus`, `argentinosaurus`, `pteranodon` e `quetzalcoatlus` (volano), `smilodon`, `dire_wolf`, `woolly_mammoth`, `woolly_rhinoceros`; `gallimimus` e `arthropleura` non attaccano mai da soli (la mod li fa colpire lo stesso, ma senza la loro animazione), `megalodon`, `mosasaurus`, `plesiosaurus` e `dunkleosteus` vivono nell'acqua. Senza Ancient Creature lo scenario dei dinosauri non parte (il telecomando lo dice) e quello vanilla funziona lo stesso.

**La casa di vetro negli abissi (dalla 1.1.0).** Lo scenario `abisso.json`, *Fossa delle Marianne*, è per i video "casa di vetro contro la Fossa delle Marianne": si costruisce una casa di vetro in superficie, dentro un'area segnata, e poi **la casa scende negli abissi a tappe**, fino a 10.935 metri, con tutto quello che c'è dentro (mobili, bauli, animali). Più si scende, più è buio, più la pressione incrina i vetri e più i mostri sono grandi. Una pagina con tutti i comandi: [`mods/ondate/COMANDI.md`](mods/ondate/COMANDI.md).

![La casa di vetro in mezzo all'oceano, la barriera corallina, la zona crepuscolare, il calamaro colossale abbracciato ai vetri, l'acqua che entra, la rana pescatrice, l'occhio del calamaro da fuori, un megalodonte, il fondo a 10.935 metri](docs/ondate-1.1-preview.png)

- **Si avvia** con `/ondate abisso prepara <minuti>` (meglio in mare o in riva al mare), oppure scegliendo lo scenario dal telecomando e premendo *Prepara*. Compare la **piattaforma** con i bordi di luce: tutto quello che sta lì sopra (15 × 15, alto 9) scenderà. A ognuno arrivano vetri, una porta, luci e cibo; in alto si legge se la casa è chiusa ("Casa chiusa: 143 blocchi d'aria").
- **La discesa**: la sirena, un sipario di bolle e si è sott'acqua. Le pareti della fossa scorrono verso l'alto, l'acqua passa dal turchese al blu al nero; a destra dello schermo il **profondimetro** con la casetta che scende, i metri e le atmosfere.
- **La pressione**: a ogni tappa alcuni vetri si **incrinano** (segnati anche attraverso le pareti); se nessuno li ripara, cedono. Si riparano tenendo premuto il tasto destro sulla crepa (basta puntare il suo segno), anche a mani nude; con la **pistola sigillante** in un attimo e fino a 9 blocchi, quindi anche il tetto. Ossidiana, ferro e netherite non si incrinano mai; gli altri blocchi meno del vetro (tutto nel file).
- **L'aria**: finché la casa è chiusa si respira. Se un vetro cede entra un getto d'acqua, la stanza si allaga davvero e parte il **conto alla rovescia dell'aria** (90 secondi). Si chiude il buco con un blocco o con la schiuma della sigillante: le pompe buttano fuori l'acqua e l'aria torna.
- **I mostri** girano intorno alla casa, prendono la rincorsa e picchiano contro i vetri col muso. Il **cannone sonar** (tieni premuto il tasto destro e lascia) li colpisce **attraverso il vetro** senza romperlo; chi ha coraggio esce col tridente, ma la pressione schiaccia chi sta fuori.
- **Il buio**: sotto i 1.000 metri si spengono anche le lampade della piattaforma, e restano solo le luci messe da voi.

  | Tappa | Metri | Chi arriva |
  |---|---|---|
  | 1 Barriera corallina | 60 | pesci tropicali, 2 annegati |
  | 2 Zona crepuscolare | 900 | calamari luminosi, guardiani, annegati da sotto |
  | 3 Zona di mezzanotte | 2.500 | 3 **rane pescatrici** (la luce nel buio è la loro esca), guardiani grandi |
  | 4 Piana abissale | 4.800 | 2 dunkleosteo, rane pescatrici più grandi |
  | 5 Zona adale | 7.200 | un guardiano anziano, 2 plesiosauri, rane pescatrici |
  | 6 Fossa delle Marianne | 9.300 | un mosasauro, 2 megalodonti, rane pescatrici enormi |
  | **Boss**: Il Guardiano della Fossa | 10.400 | un **calamaro colossale** 2,4 volte più grande: picchia coi tentacoli, poi abbraccia la casa e la stringe col becco sul vetro; se resiste più di 2 minuti la casa scende lo stesso |
  | Il fondo, Abisso Challenger | 10.935 | si vince se almeno uno è vivo |

  Dunkleosteo, plesiosauro, mosasauro e megalodonte sono di **Ancient Creature** (sotto): senza quella mod al loro posto arrivano i mostri di questa e di Minecraft.
- **Chi muore** guarda da spettatore e non perde niente: ritrova il suo inventario quando tutti tornano su, con quello che resta della casa. `/ondate abisso smonta` toglie la piattaforma e rimette il terreno com'era.
- **Il regista** può restare in creativa o spettatore: scende con gli altri e può riprendere la casa da fuori. Il telecomando ha gli stessi tasti: *Tappa successiva*, *Pausa*, *Salta al boss*, più o meno 30 secondi, *Ferma tutto*.
- **Nel file** `config/ondate/abisso.json`, pieno di spiegazioni: la misura dell'area, i materiali e gli attrezzi da dare, le tappe (nome, metri, durata, quanti vetri si incrinano e ogni quanto, quanto resistono, i mostri con id anche di altre mod, quanti, quanto grandi e da che lato), i blocchi fragili e quelli che non si incrinano, l'aria, il buio, il boss (un mob a scelta ingrandito), il fondo.

- **Comando** `/ondate` (tutti: la partita in corso). Da operatore: `prepara [minuti] [scenario]` (dà anche il telecomando a chi lo scrive), `prossima`, `pausa`, `riprendi`, `boss`, `ondata <n>` (salta all'ondata n, i mostri in campo se ne vanno), `tempo <secondi>`, `ferma`, `centro [posizione]`, `scenari` (cosa c'è nei file e gli errori), `scenario <nome>`, `ricarica`, `ripristina <dinosauri|vanilla|abisso>` (rimette il file com'era, il vecchio diventa `.json.vecchio`), `regista <giocatore>`, `telecomando [giocatori]`, `fuori <giocatore>`, `mob` (i mostri in campo), `abisso ...` (la casa di vetro: elenco in [`COMANDI.md`](mods/ondate/COMANDI.md)).
- I suoni sono registrazioni vere da librerie gratuite e suoni di Minecraft: crediti in [`mods/ondate/SOUNDS.md`](mods/ondate/SOUNDS.md).

### Soldi (`mods/soldi/`)

Per **Fabric 26.3** (Fabric Loader e Fabric API; Java 25): la mod va sul server e su tutti i giocatori. È una sfida stile vanilla, *«Minecraft ma se finisci i soldi sei eliminato»*: ogni giocatore ha un **portafoglio**, quasi tutto costa, e chi arriva a **zero è fuori**. Vince l'ultimo rimasto, oppure chi ha più soldi quando muore il **drago**.

![Soldi](docs/soldi-preview.png)

- **Si parte** con un comando solo: `/soldi avvia` (100 € a testa, o la cifra che scrivi). Per *povero contro ricco*, prima di avviare: `/soldi dai Mario 400` e `/soldi dai Luigi 20`. Alla fine `/soldi ferma`. Durante la registrazione non serve nessun comando. Tutti i comandi in una pagina: [`mods/soldi/COMANDI.md`](mods/soldi/COMANDI.md).

| Cosa costa | € | | Cosa rende | € |
|---|---|---|---|---|
| Mangiare qualcosa | 2 | | Zombie, scheletro, ragno | 3 |
| Una notte a letto | 5 | | Creeper / strega / Enderman, Blaze | 5 / 6 / 8 |
| Fabbricare qualcosa | 1 | | Un obiettivo del gioco (importante / sfida) | 5 (15 / 30) |
| Portale del Nether / dell'End | 10 / 20 | | Un diamante al banco | 20 |
| Rinascere dopo una morte | 15 | | Uno smeraldo / un lingotto di ferro | 10 / 1,5 |
| **La tassa**, ogni 5 minuti | 5, poi 6, 7... | | Warden, Wither o drago | 100 |

- **Si vede tutto.** In alto a destra il portafoglio con il saldo, quanto manca alla tassa e lo **scontrino** di ogni spesa e guadagno. Il saldo sta anche sopra la testa di ognuno e nella lista Tab, e gli altri vedono salire il "−€ 5" rosso o il "+€ 20" verde. Sotto il mirino c'è il prezzo di quello che stai guardando (letto, portale, torta) o quanto te lo paga il banco. Con meno di 10 € lo schermo pulsa di rosso con il battito. Con **Z** tenuto si apre la classifica di tutti con il listino.
- **L'esattore**: a ogni tassa ne compare uno davanti a ciascun giocatore, tende la mano, chiude i soldi nella valigetta e saluta col cappello. Chi non può pagare vede il timbro **ELIMINATO**, lascia cadere tutto quello che ha e passa a spettatore, con l'annuncio per tutti.
- **Il banco**: tasto destro e vendi legna, minerali, raccolti, roba dei mostri e tesori. Ne compare uno alla partenza; si fabbrica anche (3 lastre di legno, sotto asse, baule, asse).
- **Banconote** da 1 a 500 €: con **B** le tiri fuori dal portafoglio e diventano oggetti veri. Si danno agli altri col tasto destro, si buttano, si nascondono in un baule, si perdono morendo: prestiti, ricatti e truffe li fate voi. Col tasto destro tornano nel portafoglio.
- **Telecomando del regista** (ce l'ha chi scrive `avvia`; si apre anche con **J**): tassa improvvisa, crollo dei prezzi, lotteria (la ruota con le facce di tutti), giorno di paga, rincari, saldi, piovono soldi (banconote vere dal cielo), Robin Hood (il più ricco dà un quarto al più povero); più avvia, ferma, pausa e "rileggi il listino".
- **Il file** `config/soldi/listino.json` sul server: prezzi, tassa, guadagni, banco ed eventi, tutto spiegato riga per riga. Si salva e la mod lo rilegge da sola, anche a partita iniziata; se c'è un errore lo dice al regista e usa il valore di partenza.
- **Mondo veloce**: tipo di mondo **Soldi Veloce** (villaggio, portale in rovina con ossidiana e acciarino, fortezza e roccaforte vicini, Blaze ed Enderman che lasciano sempre il drop) e in alto a sinistra la guida a icone verso il drago, come nelle altre sfide. Funziona anche in un mondo normale.
- Chi esce e rientra ritrova i suoi soldi (dopo 10 minuti fuori dal server è eliminato, si cambia nel file); la partita continua anche se il server si riavvia. Chi è in creativa o spettatore non gioca e non paga.

### Catena (`mods/catena/`)

Per **Fabric 26.3** (Fabric Loader e Fabric API; Java 25): la mod va sul server e su tutti i giocatori. È una sfida stile vanilla, *«Minecraft ma siamo incatenati»*: i giocatori sono legati **a coppie** con una catena di **6 blocchi**, se muore uno muore anche l'altro, e **vince la coppia che ammazza il drago per prima**.

![Catena](docs/catena-preview.png)

- **Si parte** con un comando solo: `/catena avvia`. Un'estrazione con le facce di tutti fa le coppie a caso (in quattro: due coppie; in sei: tre; se siete dispari una catena è da tre). Coppie scelte da voi: `/catena coppia Mario Luigi` prima di avviare. Alla fine `/catena ferma`. Tutti i comandi in una pagina: [`mods/catena/COMANDI.md`](mods/catena/COMANDI.md).
- **La catena si vede e si sente**: anelli veri in 3D dal polso di uno al polso dell'altro, anche in prima persona, con il lucchetto in mezzo. Oltre i 6 blocchi non si va: chi cammina **trascina** l'altro, che se non si muove finisce **per terra come un sacco di patate**. Chi si accovaccia si tiene forte e non lo sposta nessuno.
- **Chi cade resta appeso** (niente danno da caduta): tenendo premuto *salta* si arrampica sulla catena fino sopra il bordo. Con **Z** si dà uno **strattone**: il compagno vola da te, anche fuori da un buco (ricarica 6 secondi).
- **Morte in comune**: schermata con le facce di tutti e due, il timbro **COLPA SUA** su chi è morto davvero, come è morto e una frase scelta a caso. Si rinasce insieme dopo 4 secondi, nell'ultimo letto usato da uno dei due.
- **Portali, perle e teletrasporti**: dove va uno arriva anche l'altro, Nether ed End compresi.
- **Sgambetto**: mostri e avversari che finiscono in mezzo a una catena tesa che si muove vanno a gambe all'aria.
- **A schermo**: in basso a destra il compagno (faccia, vita, distanza), in alto a destra la gara (tappa e morti di ogni coppia), in alto a sinistra la guida a icone verso il drago, una per coppia. Sopra la testa di tutti il nome della coppia, nel suo colore: Mario e Luigi sono i *Marigi*.

**Ogni 6 minuti un imprevisto** per tutti, con la ruota che gira:

| | |
|---|---|
| **Catena corta** | Due blocchi soltanto |
| **Scambio di coppia** | Ti ritrovi incatenato al compagno di un altro |
| **Ammucchiata** | Tutti in una catena sola: se muore uno, morite tutti |
| **Divorzio** | Un minuto senza catena, poi si torna insieme |
| **Palla al piede** | Uno dei due ha una tonnellata attaccata alla caviglia |
| **Mi scappa** | Uno dei due deve andare in bagno: si accovaccia, ma solo se nessuno lo guarda. Se no se la fa addosso. Quello che resta si può tirare in faccia agli altri |
| **Alta tensione** | Se la catena si tende, prendete la scossa |
| **Elastico** | La catena è di gomma |

- **Il file** `config/catena/catena.json` sul server: lunghezza, strattone, morte e frasi, gara e imprevisti con le durate (0 = non capita mai), tutto spiegato riga per riga. Si salva e la mod lo rilegge da sola, anche a gara iniziata; se c'è un errore lo dice in chat e usa il valore di partenza.
- **Mondo veloce**: tipo di mondo **Catena Veloce** (villaggio, portale in rovina con ossidiana e acciarino, fortezza e roccaforte vicini, Blaze ed Enderman che lasciano sempre il drop). Funziona anche in un mondo normale.
- Chi esce e rientra ritrova la sua catena; la gara continua anche se il server si riavvia. Alla fine la classifica con i premi: chi ha fatto più danni al drago, la palla al piede (più morti per colpa sua), il mulo, il sacco di patate.

### Elementi (`mods/elementi/`)

Per **Fabric 26.3** (Fabric Loader e Fabric API; Java 25): la mod va sul server e su tutti i giocatori. È una sfida stile vanilla, *«Minecraft ma ognuno di noi ha un elemento»*: ognuno ha **due poteri**, **un prezzo da pagare** e **una cosa che può fare solo lui**. Senza uno di voi il drago non si batte.

![Elementi](docs/elementi-preview.png)

- **Si parte** con un comando solo: `/elementi avvia`. Si danno le carte, ognuno scopre chi è, e da lì in poi niente più comandi. Alla fine `/elementi ferma`. Tutti i comandi in una pagina: [`mods/elementi/COMANDI.md`](mods/elementi/COMANDI.md).
- **Si vede chi è cosa**: capelli di fuoco, pinne d'acqua, braccia di roccia con il funghetto, frangia di nuvola; il nome con il simbolo e il colore, l'elenco in alto a destra con la vita di tutti, il tuo elemento con le ricariche in basso a destra.
- **Z** e **Maiusc + Z** sono i due poteri:

| | Ha sempre | Z | Maiusc + Z | Prezzo | Lo può fare solo lui |
|---|---|---|---|---|---|
| **Fuoco** | Immune a fuoco e lava | Palla di fuoco (7 di danno, e brucia) | Cuoce o fonde quello che ha in mano | L'acqua e la pioggia lo spengono e gli tolgono vita | Accendere il portale del Nether |
| **Acqua** | Respira sott'acqua, nuota veloce | Onda: spazza i mostri, spegne la lava, cura gli amici | Sorgente, o doccia su di sé e sugli amici | Nel Nether si secca: ci vuole una doccia | Versare l'acqua |
| **Terra** | Scava a mani nude, due cuori in più | Muro di terra | Pilastro di 6 blocchi, anche per chi gli sta vicino | In acqua va a fondo come un sasso | Rompere ossidiana e minerali profondi |
| **Aria** | Salto doppio, plana, niente danni da caduta | Raffica: lancia in aria un amico o sé stesso | Scoppio d'aria tutto intorno | Metà dei cuori | Rompere i cristalli dell'End |
| **Fulmine** (il 5°) | Corre più veloce | Saetta che salta su altri tre mostri | Scatto di dieci blocchi | Quando è carico dà la scossa a chi gli sta attaccato | Mettere gli occhi nel portale dell'End |
| **Gas** (il 6°) | Gli zombie lo credono uno di loro | Scoreggia a razzo | Loffa: silenziosa ma mortale | Ogni tanto gliene scappa una | Far atterrare il drago... con la puzza |

- **NON PUOI!** Chi prova una cosa non sua viene fermato e legge chi deve chiamare. Sotto ogni tappa della guida c'è scritto chi serve.
- **Il gas prende fuoco**: una nube e una fiamma fanno il botto. Gli amici volano, ma vivono.
- **In tre** manca un elemento: la sua **reliquia** esce dai bauli del mondo (al più tardi nel quarto che aprite) e chi la porta addosso può fare quello che poteva fare solo lui. Lo stesso se uno di voi se ne va.
- **Scambio**: `/elementi ruota 5` e ogni 5 minuti gli elementi passano di mano, con il conto alla rovescia e la scena delle carte.
- **Il file** `config/elementi/elementi.json` sul server: ogni potere, vantaggio, prezzo e azione esclusiva ha il suo interruttore, più danni, ricariche e tempi, tutto spiegato riga per riga. Con `"solo_poteri": true` spariscono i prezzi. Si salva e la mod lo rilegge da sola; se c'è un errore lo dice in chat e usa il valore di partenza.
- **Mondo veloce**: tipo di mondo **Elementi Veloce** (villaggio, portale in rovina a cui mancano quattro blocchi di ossidiana, una pozza di lava lì accanto, fortezza e roccaforte vicine). Funziona anche in un mondo normale.
- Gli elementi restano dopo la morte, nel Nether, nell'End e se il server si riavvia; chi esce e rientra ritrova il suo. Alla fine il pannello con i premi: ammazzadraghi, grilletto facile, testa di marmo, il più sfigato, di casa al cimitero.

### Vincoli (`mods/vincoli/`)

Per **Fabric 26.3** (Fabric Loader e Fabric API; Java 25): la mod va sul server e su tutti i giocatori. È una sfida stile vanilla, *«Ognuno di noi può fare una cosa sola: finiamo Minecraft?»*: uno rompe, uno piazza, uno mena, uno fabbrica. Per le live ci sono altri dieci vincoli, dalle mani legate alle mutande.

![Vincoli](docs/vincoli-preview.png)

- **Si parte** con un comando solo: `/vincoli avvia ruoli`. Si girano i manifesti «CERCASI PERSONALE» e da lì in poi niente più comandi. Con `/vincoli avvia ruoli 5` ogni 5 minuti i mestieri **passano a un altro**: dieci secondi di conto alla rovescia, i manifesti cambiano di mano e i cappelli volano da una testa all'altra. Alla fine `/vincoli ferma`. Tutti i comandi in una pagina: [`mods/vincoli/COMANDI.md`](mods/vincoli/COMANDI.md).
- **I mestieri** (`avvia ruoli`):

| Mestiere | Può solo | In testa |
|---|---|---|
| **Spaccatutto** | Rompere blocchi | Casco da minatore con la luce |
| **Muratore** | Piazzare blocchi | Cappello di carta di giornale |
| **Picchiatore** | Menare e tirare | Scolapasta |
| **Artigiano** | Banco, fornace, incudine... e la griglia dell'inventario | Berretto con gli occhialoni |
| **Smanettone** (dal 5° giocatore) | Usare gli oggetti: secchi, acciarini, perle, occhi | Berretto con l'elica |
| **Portinaio** (dal 6° giocatore) | Aprire: porte, bauli, leve, botteghe | Berretto da portiere d'albergo |

- Mangiare, dormire, raccogliere e passarsi le cose lo possono fare tutti. In due o in tre qualcuno ha due mestieri, e due cappelli uno sopra l'altro.
- **NON PUOI!** Chi prova una cosa non sua viene fermato e legge chi deve chiamare. Sotto ogni tappa della guida c'è scritto chi serve; in alto a destra chi fa cosa.
- **Gli altri vincoli** (`/vincoli avvia caso 5`: ogni 5 minuti ognuno ne pesca uno, e uno ogni tre cambi è di gruppo): mani legate (per mangiare lo devono imboccare), scarpe di cemento, lumaca con la bava, in mutande, comandi alla rovescia, gigante, minuscolo, cieco, vita condivisa, legati a coppie con la corda.
- **Se uno esce**, dopo un minuto il suo mestiere lo fa un altro finché non torna. Chi arriva tardi prende quello che manca.
- **Il file** `config/vincoli/vincoli.json` sul server: ogni quanto si cambia, quali vincoli possono uscire, quanto è grande il gigante, quanto è lunga la corda, tutto spiegato riga per riga. Si salva e la mod lo rilegge da sola; se c'è un errore lo dice in chat e usa il valore di partenza.
- **Mondo veloce**: tipo di mondo **Vincoli Veloce** (villaggio, portale in rovina, fortezza e roccaforte vicini). Funziona anche in un mondo normale.
- I vincoli restano dopo la morte, nel Nether, nell'End e se il server si riavvia. Alla fine, quando muore il drago, il pannello con i premi.

### Canta e Cammina (`mods/canta-e-cammina/`)

Per **Fabric 26.3** (Fabric Loader e Fabric API; Java 25): la mod va sul server e su tutti i giocatori, insieme a **Simple Voice Chat**. È una sfida stile vanilla: *«Minecraft ma possiamo muoverci solo quando Anna canta»*. Lei canta nel microfono, la barra diventa verde e si cammina; lei tace, rosso: chi fa un passo si prende un fulmine e perde un cuore.

![Canta e Cammina](docs/canta-preview.png)

- **Si parte** con un comando solo: `/canta avvia Anna`. Si alza il sipario e da lì in poi niente più comandi. Alla fine `/canta ferma`. Tutti i comandi in una pagina: [`mods/canta-e-cammina/COMANDI.md`](mods/canta-e-cammina/COMANDI.md).
- **Vale solo se canta davvero.** Dentro la mod c'è un piccolo orecchio che distingue il canto dal parlato: se parla, ride o urla resta rosso e le esce «Così non vale: devi CANTARE!». Funziona da solo sul server, senza Internet e senza chiavi. Il verde arriva dopo circa mezzo secondo di canto, il rosso dopo 0,7 secondi di silenzio.
- **Prima volta**: `/canta soglia Anna` ascolta tre secondi di silenzio e otto di canto e regola da sé il microfono. Cuffie per tutti, soprattutto per lei.
- **Col rosso** perde un cuore chi tocca avanti, indietro, destra, sinistra o salto (mezzo secondo di tolleranza, poi un cuore al secondo a chi insiste). Girare la testa, picchiare, scavare, farsi spingere da un mostro, cadere e la corrente non contano.
- **La cantante** ha occhiali a stella, fiocco, boa di piume, microfono e un riflettore che la segue. Se sta zitta per 25 secondi il pubblico fischia e le tira i pomodori; se canta 20 secondi di fila, applausi. Se esce dal gioco, tutti liberi finché non torna.
- **A destra** la classifica dei cuori persi, con la scusa di chi si è mosso («A Mario scappava la pipì»). Alla fine il pannello con i premi, dalla Statua di marmo alle Formiche nel culo.
- **Il file** `config/canta/canta.json` sul server: punire o bloccare le gambe, il nome sulla barra, quanto forte deve cantare, tempi, cuori, fischi e applausi, tutto spiegato riga per riga. Si salva e la mod lo rilegge da sola.
- **Senza microfono** la cantante tiene premuto **Z**, che vale come cantare.
- **Mondo veloce**: tipo di mondo **Canta Veloce** (villaggio, portale in rovina, fortezza e roccaforte vicini), con la guida a icone verso il drago. Funziona anche in un mondo normale.

### Chi Ride Perde (`mods/chi-ride-perde/`)

Per **Fabric 26.3** (Fabric Loader e Fabric API; Java 25): la mod va sul server e su tutti i giocatori, insieme a **Simple Voice Chat**. È una sfida stile vanilla: *«Minecraft ma chi ride perde un cuore»*. Il server ascolta la chat vocale, riconosce chi ride davvero e gli toglie un cuore. A ogni cuore perso gli spunta addosso un pezzo di costume da pagliaccio.

![Chi Ride Perde](docs/chiride-preview.png)

- **Si parte** con un comando solo: `/risate avvia`. «SILENZIO IN SALA», e da lì in poi niente più comandi. Alla fine `/risate ferma`. Tutti i comandi in una pagina: [`mods/chi-ride-perde/COMANDI.md`](mods/chi-ride-perde/COMANDI.md).
- **Prima di registrare**: attivazione a voce per tutti (non «premi per parlare»), cuffie per tutti, e `/risate prova`: un minuto per vedere se la mod vi sente, senza perdere niente.
- **Conta la risata, non il volume**: parlare forte, urlare o cantare non costa niente. Riconosce circa 85 risate su 100 e, mentre si parla, sbaglia in media una volta ogni quarto d'ora di voce. Lavora da sola sul server: niente Internet, niente chiavi, niente registrato su disco.
- **Il VAR** rimedia al resto: dopo ogni risata tutti la risentono e possono premere **Z** per dire che era innocente (se la maggioranza è d'accordo il cuore torna). Se invece qualcuno ha riso di nascosto, **Z** e lo accusi: si riascoltano i suoi ultimi secondi e si vota. Chi accusa a vuoto prende il cartellino giallo, poi il rosso.
- **Il costume** in dieci pezzi, uno a cuore: naso, papillon, scarpone, trucco, guantoni, parrucca, pantaloni a toppe, gorgiera, giacca con la faccia che ride sulla schiena, cappellino con la margherita a molla.
- **Le tentazioni**, ogni tre minuti per quaranta secondi: voci all'elio, voci da orco, un pappagallo che ripete quello che dite, testoni, una scoreggia a ogni salto, tutti a testa in giù, il pubblico che ride dopo ogni frase, si balla.
- **Chi finisce i cuori** diventa un pagliaccio fantasma: vola, non tocca niente, suona il naso e sceglie lui la prossima tentazione. Vince l'ultima persona seria, o chi ha più cuori quando muore il drago. Nel pannello finale si risente *la risata del giorno*.
- **Il file** `config/chiride/chiride.json` sul server: cuori, severità, VAR, cartellini, tentazioni, fantasmi, spiegati riga per riga. Si salva e la mod lo rilegge da sola.
- **Mondo veloce**: tipo di mondo **Risate Veloce** (villaggio, portale in rovina, fortezza e roccaforte vicini), con la guida a icone verso il drago. Funziona anche in un mondo normale. Senza Simple Voice Chat si può giocare lo stesso, ma solo con le accuse.

### Ultimo Ascensore (`mods/ultimo-ascensore/`)

Per **Fabric 26.3** (Fabric Loader e Fabric API; Java 25): la mod va sul server e su tutti i giocatori. Siete **tutti nello stesso ascensore**, cinquanta piani da scendere in venti minuti. A ogni piano le porte si aprono su un corridoio buio e arriva qualcuno: *chiudete le porte se non è umano*.

![Ultimo Ascensore](docs/ascensore-preview.png)

- **Si parte** con un comando solo, in qualunque mondo: `/ascensore avvia`. Da lì in poi niente più comandi; alla fine ognuno torna dov'era con le sue cose. Tutti i comandi in una pagina: [`mods/ultimo-ascensore/COMANDI.md`](mods/ultimo-ascensore/COMANDI.md).
- **La leva**: se chi arriva è una persona la fate entrare, se non lo è tirate la leva (tasto destro sulla leva o sul muro lì intorno). Le porte ci mettono quasi due secondi a chiudersi. **Se ne entra anche solo uno si ricomincia dal piano 50**, con altre persone e con i mostri che non avete ancora visto.
- **Più di cinquanta mostri diversi**, tutti in 3D e animati: chi sembra una persona finché non gli si apre la testa in due, chi corre, chi striscia, chi cammina sul soffitto, chi spunta da una porta di lato, chi sta *dietro* a una persona vera, chi arriva in mezzo a un gruppo, chi ha la faccia di uno di voi. Quando sono chiusi fuori si vedono dietro ai vetri della porta.
- **La difficoltà si regola da sola**: più siete e più siete svelti con la leva, meno tempo vi lascia il mostro tra quando si rivela e quando è troppo tardi; dopo ogni sconfitta vi dà un po' di respiro. Se state attenti si arriva in fondo, se chiacchierate no. Nel file si sceglie anche `facile` o `difficile`.
- **Cento persone con skin diverse**, e le **vostre**: nomi in `config/ascensore/nomi.txt` o file `.png` in `config/ascensore/skin`. Chi si salva resta nell'ascensore con voi, sempre più stretti.
- **Tredici corridoi** (albergo, ospedale, scuola, metropolitana, asilo, prigione...), sempre più sporchi man mano che si scende, e alcuni piani con regole loro: quelli è meglio scoprirli.
- **Chi resta chiuso fuori** non è eliminato: al piano dopo si ritrova in fondo al corridoio e deve correre verso la luce. Se chiudete fuori una persona vera l'ascensore risale di un piano, o di due se siete in quattro o più: chiudere a caso non conviene.
- **Il file** `config/ascensore/ascensore.json` sul server: piani, minuti, difficoltà, cosa succede se lasciate fuori qualcuno, piani speciali, volume dell'urlo. Si salva e la mod lo rilegge da sola.
