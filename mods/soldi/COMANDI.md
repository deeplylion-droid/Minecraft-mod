# Soldi 1.0.1 — comandi in una pagina

Minecraft **26.3**, Fabric (Fabric Loader e Fabric API, Java 25). La mod va nella cartella `mods` del **server e di tutti i giocatori**.

## Prima di registrare

1. Crea il mondo con il tipo **Soldi Veloce** (villaggio, portale, fortezza e roccaforte vicini; il gioco si finisce in fretta). Va bene anche un mondo normale.
2. `/soldi avvia` → tutti partono con 100 €. Con una cifra: `/soldi avvia 50`.
3. Povero contro ricco (anche prima di avviare): `/soldi dai Mario 400`, `/soldi dai Luigi -50`.
4. `/soldi telecomando` se vuoi il telecomando del regista (chi scrive `avvia` ce l'ha già).

Da qui in poi non serve più scrivere niente. Alla fine: `/soldi ferma`.

## Tasti

| Tasto | Cosa fa |
|---|---|
| **Z** (tenuto) | Classifica di tutti e listino |
| **B** | Il tuo portafoglio: prendi banconote (tasti 1-7, con Maiusc dieci alla volta) |
| **J** | Telecomando, solo per il regista (anche tasto destro con l'oggetto in mano) |

Si cambiano in *Opzioni → Comandi → Assegnazione dei tasti*, sezione *Soldi*.

## Banconote e banco

- **Tasto destro con una banconota**: torna nel portafoglio (accovacciato: tutte quelle che hai in mano).
- **Tasto destro su un giocatore**: gliela dai (accovacciato: tutte).
- Si possono anche buttare, nascondere in un baule e perdere morendo.
- **Banco**: tasto destro per vendere (clic = tutto, tasto destro = quanto basta per 1 €). Si fabbrica con 3 lastre di legno, 2 assi e un baule in mezzo alle assi.

## Comandi `/soldi`

| Comando | Cosa fa |
|---|---|
| `/soldi`, `/soldi stato` | Come va la partita (per tutti) |
| `/soldi classifica` | La classifica in chat (per tutti) |
| `/soldi avvia [importo]` | Parte la partita: stesso importo a tutti (senza cifra: quello del file, 100) |
| `/soldi ferma` | Chiude la partita: niente costa più niente, chi era fuori torna a giocare |
| `/soldi dai <giocatori> <importo>` | Dà soldi (o li toglie, con il meno). Prima di `avvia`: partenze diverse |
| `/soldi pausa`, `/soldi riprendi` | Ferma e fa ripartire spese, tassa e guadagni |
| `/soldi evento <quale>` | Un evento del telecomando: `tassa_improvvisa`, `crollo_dei_prezzi`, `lotteria`, `giorno_di_paga`, `rincari`, `saldi`, `piovono_soldi`, `robin_hood` |
| `/soldi elimina <giocatore>` | Lo mette fuori |
| `/soldi riammetti <giocatori> [importo]` | Lo rimette dentro |
| `/soldi telecomando [giocatori]` | Dà il telecomando |
| `/soldi regista <giocatore>` | Cambia il regista |
| `/soldi banco` | Mette un banco davanti a te |
| `/soldi ricarica` | Rilegge il listino (lo fa anche da sola quando salvi il file) |
| `/soldi ripristina` | Rimette il listino di partenza (il tuo diventa `.vecchio`) |
| `/soldi tappa <avanti\|indietro\|numero>` | Sposta la guida a icone verso il drago |
| `/soldi mondo` | Dove sono i posti del mondo *Soldi Veloce* |
| `/soldi vai <villaggio\|portale\|fortezza\|roccaforte\|end>` | Ti ci porta (per le riprese) |

Tranne i primi due servono i permessi da operatore. `/gamerule soldi:guide false` spegne la guida a icone.

## Il telecomando

Nove tasti grandi con gli eventi del file (anche i numeri 1-9), sotto: *Avvia* / *Ferma* (due volte), *Pausa*, la cifra della prossima partita, *Rileggi il file*. È del primo che lo usa; un operatore può usarlo sempre.

## Il file

`config/soldi/listino.json` nella cartella del server (o del gioco, in giocatore singolo): prezzi, tassa, guadagni, banco ed eventi, con le spiegazioni dentro. Si salva e la mod lo rilegge da sola, anche a partita iniziata.
