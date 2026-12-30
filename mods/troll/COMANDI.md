# Troll 1.1.1 — comandi in una pagina

Minecraft **26.3**, Fabric (Fabric Loader e Fabric API, Java 25). La mod va nella cartella `mods` del **server e di tutti i giocatori**. I comandi sono da operatore e si scrivono **prima** di registrare: poi va avanti tutto da solo.

## La creatura che cresce («Sono diventato un cucciolo di megalodonte in un solo chunk!»)

1. Vai dove vuoi giocare e scrivi `/chunk avvia` (il mondo finisce ai bordi di quel chunk).
2. `/chunk acqua` → l'acqua sale, arrivano pesci e squali ostili.
3. `/troll creatura <giocatore>` → quel giocatore diventa il **Cucciolo di Squalo**.
4. Alla fine: `/troll ferma` e `/chunk ferma`.

L'ordine non conta, e la creatura funziona anche senza arena (in mare).

| Tasto della creatura | Cosa fa |
|---|---|
| **Sinistro** | Morde: chi è piccolo sparisce in un boccone |
| **1** | Scatto (dal cucciolo) |
| **2** | Morso spezzatutto: apre un buco nei blocchi (dal giovane) |
| **3** | Onda: spazza via i giocatori intorno (dall'adulto) |
| **4** | Richiamo: arrivano 3 squali amici (dal gigante) |
| **Destro** | Il potere scelto (la rotellina lo cambia) |

Mangia pesci, mostri, amici e gli oggetti lasciati in acqua (li prende toccandoli). Nei primi stadi fuori dall'acqua resiste poco: cucciolo 12 secondi, giovane 25, adulto un minuto; il gigante può uscire.

## «Minecraft in un solo chunk» (senza creatura)

`/chunk avvia` e basta: compaiono la guida a icone verso il drago, un baule per cominciare, i mostri di notte e qualche animale; nel chunk del Nether c'è una stanzetta col generatore di Blaze e in fondo a quello del mondo normale il portale dell'End. Alla fine `/chunk ferma`.

## Comandi `/chunk`

| Comando | Cosa fa |
|---|---|
| `/chunk avvia` | Chiude il mondo nel chunk dove sei, anche nel Nether e nell'End |
| `/chunk acqua` | Lo riempie d'acqua con pesci e squali ostili (se l'arena non c'è, la crea) |
| `/chunk asciuga` | Toglie solo l'acqua |
| `/chunk ferma` | Toglie il limite e l'acqua: il mondo torna com'era |
| `/chunk`, `/chunk dove` | Se l'arena c'è, e dove sono i quadrati, le stanze e il baule |
| `/chunk tappa <numero>` | Sposta la guida a icone (se una tappa non scatta) |
| `/chunk ricarica` | Rilegge `arena.json` (lo fa anche da sola quando salvi il file) |

## Comandi `/troll`

| Comando | Cosa fa |
|---|---|
| `/troll creatura <giocatore>` | Quel giocatore diventa la creatura, dal primo stadio (se ne possono fare anche due) |
| `/troll stadio <numero>` | La porta a uno stadio (1 cucciolo … 4 gigante), per le prove |
| `/troll cresci <punti>` | Le dà punti di crescita |
| `/troll re <giocatore>` | Il **Re Glitch** della versione 1.0 (ruota dei poteri sul tasto **Z**) |
| `/troll ferma [giocatore]` | Re e creatura tornano giocatori normali |
| `/troll ricariche` | Azzera le ricariche dei poteri (re e creatura) |
| `/troll ricarica` | Rilegge i file |
| `/troll forma`, `/troll potere <potere> [giocatore]`, `/troll antivirus <giocatori> [secondi]`, `/troll ripulisci` | Come nella 1.0, per il Re Glitch |
| `/troll` | Chi è la creatura (e a che stadio) e chi è il re |

## I file

In `config/troll/` nella cartella del server (o del gioco, in giocatore singolo); si scrivono da soli la prima volta, con le spiegazioni dentro, e la mod li rilegge da sola quando li salvi.

- `creatura.json` — nome, aspetto (lo squalo della mod o qualsiasi altro animale, anche di altre mod), stadi (lunghezza, vita, danno, velocità, secondi fuori dall'acqua, punti per crescere, potere), che cosa mangia, i poteri, che cosa perde quando muore.
- `arena.json` — colore del bordo, quanta acqua, pesci, squali ostili, mostri, animali, gli aiuti per arrivare al drago.
- `troll.json` — il personaggio del Re Glitch (come nella 1.0).
