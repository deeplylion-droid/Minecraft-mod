# Chi Ride Perde 1.0.0 — comandi in una pagina

Minecraft **26.3**, Fabric (Fabric Loader e Fabric API, Java 25). La mod va nella cartella `mods` del **server e di tutti i giocatori**, insieme a **Simple Voice Chat** (quella che usate già: le risate passano da lì).

## Prima di registrare

1. **Attivazione a voce per tutti**: in Simple Voice Chat tasto **V**, impostazioni, *Attivazione a voce* (Voice Activation). Con «premi per parlare» le risate non si sentono: se qualcuno ce l'ha, glielo scrive in rosso sullo schermo.
2. **Cuffie per tutti.** Con le casse il microfono sente anche le risate degli altri, e la risata finta del pubblico.
3. Crea il mondo con il tipo **Risate Veloce** (villaggio, portale, fortezza e roccaforte vicini). Va bene anche un mondo normale.
4. `/risate prova`: per un minuto parlate normalmente, poi ognuno si fa una bella risata. Non costa niente. Alla fine in chat c'è scritto chi è stato sentito e chi no. Se con qualcuno sbaglia: `/risate severita facile <giocatore>` (o `severo`).
5. `/risate avvia` → «SILENZIO IN SALA». Da qui in poi non serve più scrivere niente.

Alla fine: `/risate ferma`. Se vince qualcuno, o muore il drago, si chiude da sola con il pannello dei premi.

## Come funziona

- **Chi ride perde un cuore** (sono 10 a testa, e sono anche la sua vita). La mod ascolta la chat vocale e riconosce la risata: **parlare forte, urlare o cantare non conta**.
- **Ogni cuore perso è un pezzo di costume da pagliaccio addosso**, che vedono tutti: naso, papillon, scarpone, trucco, guantoni, parrucca, pantaloni, gorgiera, giacca, cappellino.
- **Il risometro** sopra i cuori sale quando la voce comincia a tremare: «TRATTIENI!». In alto a destra c'è quello di tutti.
- **Il VAR**: dopo ogni risata tutti la risentono. Se non era una risata, gli altri premono **Z**: se la maggioranza è d'accordo il cuore torna indietro (e la mod impara com'è fatta la sua voce).
- **L'accusa**: se qualcuno ha riso e la mod non se n'è accorta, **Z** e scegli chi. Il VAR fa risentire i suoi ultimi secondi e si vota. Se avevi torto prendi un **cartellino giallo**; al secondo è rosso e il cuore lo perdi tu.
- **Le tentazioni**: ogni tre minuti succede qualcosa che fa ridere, per 40 secondi: **elio** (avete tutti la vocina), **orchi** (vocione), **pappagallo** (ripete quello che dite), **testoni**, **scoregge** (a ogni salto), **capovolti**, **pubblico in sala** (le risate finte dopo ogni frase), **si balla**.
- **Chi finisce i cuori** diventa un **pagliaccio fantasma**: vola, non tocca niente, col clic suona il naso e con **Z** sceglie lui la prossima tentazione. Quello che aveva cade per terra.
- **Vince l'ultima persona seria**, oppure chi ha più cuori quando muore il drago. Nel pannello finale c'è anche *la risata del giorno*, che si risente.
- Morire, cambiare mondo, uscire e rientrare, riavviare il server: cuori e costume restano. Chi arriva a partita iniziata gioca; chi se ne va e non torna per dieci minuti non blocca la vittoria.

## Comandi `/risate`

| Comando | Cosa fa |
|---|---|
| `/risate`, `/risate stato` | Cuori e risate di ognuno (per tutti) |
| `/risate prova` | Un minuto di prova dei microfoni: non costa niente |
| `/risate avvia`, `/risate ferma` | Comincia e finisce |
| `/risate pausa`, `/risate riprendi` | Si può ridere finché non riprendi |
| `/risate severita <facile\|normale\|severo> [giocatore]` | Quanto è severo l'orecchio, per tutti o con uno solo (con uno solo resta così anche nelle partite dopo) |
| `/risate perdona <giocatore>` | Non aveva riso: gli ridà il cuore |
| `/risate condanna <giocatore>` | Ha riso e la mod non se n'è accorta |
| `/risate cuori <giocatori> <0-20>` | Mette i cuori a mano (0 = fuori; più di 0 fa rientrare chi era fuori) |
| `/risate tentazione [nome\|basta]` | Ne fa partire una: `elio`, `orco`, `pappagallo`, `testoni`, `scoregge`, `capovolti`, `risate`, `ballo` |
| `/risate tappa <avanti\|indietro\|numero>` | Sposta la guida a icone |
| `/risate ricarica` | Rilegge il file (lo fa anche da sola quando lo salvi) |
| `/risate ripristina` | Rimette il file di partenza (il tuo diventa `.vecchio`) |
| `/risate mondo` | Dove sono i posti del mondo *Risate Veloce* |
| `/risate vai <villaggio\|portale\|fortezza\|roccaforte\|end>` | Ti ci porta (per le riprese) |

Tranne i primi servono i permessi da operatore. Chi è in creativa o spettatore non gioca e non viene ascoltato.

## Il file

`config/chiride/chiride.json` nella cartella del server (o del gioco, in giocatore singolo). Dentro è spiegato riga per riga: quanti cuori, costume sì o no, severità, secondi tra una risata e l'altra, VAR, accuse e cartellini, quali tentazioni e ogni quanto, i fantasmi. Si salva e la mod lo rilegge da sola, anche a partita iniziata; se c'è un errore lo dice in chat e usa il valore di partenza.

## Quanto ci prende

Provata su registrazioni di persone che la mod non aveva mai sentito, passate dentro i filtri della chat vocale: riconosce circa **85 risate su 100**, in mezzo secondo. Mentre si parla normalmente sbaglia in media **una volta ogni quarto d'ora di voce**, quasi sempre con le stesse poche persone (voci che «ridacchiano» parlando). Un colpo di tosse la inganna una volta su sette. Con `facile` sbaglia la metà ma le scappa una risata su quattro; con `severo` ne sente 91 su 100 e sbaglia quasi il doppio. Per questo ci sono il VAR e l'accusa: **decidete voi**.

L'orecchio lavora da solo sul vostro server: niente Internet, niente chiavi, niente viene registrato su disco.
