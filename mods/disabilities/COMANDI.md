# Disabilità 1.3.0 — comandi in una pagina

Minecraft **26.3**, Fabric (Fabric Loader e Fabric API, Java 25). La mod va nella cartella `mods` del **server e di tutti i giocatori**.

## «Tutte le disabilità» (nuova): prima di registrare

1. Crea il mondo con il tipo **Disabilità Veloce** (villaggio, portale, fortezza e roccaforte vicini). Va bene anche un mondo normale.
2. `/disabilita tutte` (o `/vincoli tutte`) → tutti i presenti hanno **33 disabilità insieme**. Chi entra dopo le riceve appena entra.

Da qui in poi non serve più scrivere niente. Alla fine: `/disabilita tutte ferma` (o `/vincoli ferma`).

### Come funziona

- Quelle che non possono stare insieme (nano e gigante, cieco e miope, sedia a rotelle e stampelle...) **si danno il cambio ogni 2 minuti**. Al lavoro ce ne sono da 17 a 24, le altre riposano.
- **A ogni morte ne butti via una, a scelta**, per sempre: rinasci e si apre la schermata con tutte le carte (clic e poi *Butta via*, oppure doppio clic). Finché non scegli non possono farti male.
- A destra c'è sempre l'elenco di quelle al lavoro; sotto, quelle a riposo e quanto manca al cambio. Sopra la testa degli altri si vedono tutte le icone, e accanto al nome quante gliene restano (*Mario ×31*).
- In alto a sinistra la guida a icone verso il drago. Morto il drago: il tempo, quante disabilità aveva ancora addosso ognuno e quante volte è morto.

### Comandi (da operatore)

| Comando | Cosa fa |
|---|---|
| `/disabilita tutte` | Si comincia (o si ricomincia da capo) |
| `/disabilita tutte ferma` | Fine: nessuno ha più niente |
| `/disabilita tutte pausa`, `riprendi` | Ferma e fa ripartire tempo e turni |
| `/disabilita tutte turno` | Cambio turno subito (`turno tra <secondi>`: tra quanto) |
| `/disabilita tutte togli <giocatori> <quale>` | Ne toglie una senza che muoia |
| `/disabilita tutte rimetti <giocatori> <quale>` | La rimette |
| `/disabilita tutte stato` | Chi ha cosa, quanti morti, il tempo |
| `/disabilita tutte tappa <avanti\|indietro\|numero>` | Sposta la guida a icone |
| `/disabilita tutte ricarica`, `ripristina` | Rilegge il file (lo fa anche da sola) / rimette quello di partenza |
| `/disabilita mondo`, `/disabilita vai <posto>` | Dove sono i posti del mondo *Disabilità Veloce* / ti ci porta |

`/vincoli tutte ...` è la stessa cosa. `/gamerule disabilities:guide false` spegne la guida.

### Il file

`config/disabilita/tutte.json` nella cartella del server: ogni quanto cambiano turno, quante se ne buttano a ogni morte, quanta distanza tra un attacco e l'altro, la velocità minima, se il sole può uccidere un albino, quelle da non dare proprio. Ogni riga ha la spiegazione. Si salva e la mod lo rilegge da sola, anche a partita iniziata.

## Le altre due modalità

| Comando | Cosa fa |
|---|---|
| *(niente)* | Alla prima entrata ognuno riceve 3 disabilità a caso; ogni 10 minuti vengono sostituite da altre 3 |
| `/gamerule disabilities:random false` | Ognuno sceglie le sue (da 2 a 4) da una schermata |
| `/gamerule disabilities:reroll_minutes 0` | Non cambiano più |
| `/disabilita` | Le tue (per tutti); `lista` = di tutti; `info <quale>` = cosa fa |
| `/disabilita scegli [giocatori]` | Fa riscegliere |
| `/disabilita assegna <giocatori> <una> [altre...]` | Le dai tu |
| `/disabilita casuale [giocatori] [quante]` | A caso |
| `/disabilita togli <giocatori>` | Nessuna |
| `/disabilita cambio [ora\|pausa\|riprendi\|tra <secondi>\|stato]` | Il cambio ogni 10 minuti |
| `/disabilita evento <quale> [giocatori]` | Fa succedere subito un episodio (sonno, tic, starnuto...) |

Mentre c'è «Tutte» queste aspettano: prima si ferma.

Nomi: `cieco`, `acromatopsia`, `miope`, `monocolo`, `albino`, `sordo`, `muto`, `dislessico`, `sedia`, `stampelle`, `monco`, `nano`, `obeso`, `parkinson`, `narcolessia`, `tourette`, `amnesia`, `vertigini`, `asma`, `emofilia`, `allergia`, `gigante`, `strabico`, `iperacusia`, `gobbo`, `mano`, `insensibile`, `ossa`, `diabete`, `claustrofobia`, `emicrania`, `cinetosi`, `sonnambulo`.
