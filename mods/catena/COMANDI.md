# Catena 1.0.0 — comandi in una pagina

Minecraft **26.3**, Fabric (Fabric Loader e Fabric API, Java 25). La mod va nella cartella `mods` del **server e di tutti i giocatori**.

## Prima di registrare

1. Crea il mondo con il tipo **Catena Veloce** (villaggio, portale, fortezza e roccaforte vicini). Va bene anche un mondo normale.
2. `/catena avvia` → l'estrazione fa le coppie a caso e la gara parte. In quattro: due coppie; in sei: tre; se siete dispari, una catena è da tre.
3. Coppie scelte da voi (prima di avviare): `/catena coppia Mario Luigi`, poi `/catena coppia Anna Red`. Chi resta fuori lo sorteggia la mod.

Da qui in poi non serve più scrivere niente. Alla fine: `/catena ferma`.

## Come si gioca

- **Vince la coppia che ammazza il drago per prima.** In alto a destra c'è la gara, in basso a destra il compagno con la distanza.
- **6 blocchi di catena.** Oltre non si va: chi cammina trascina l'altro (che, se non si muove, finisce per terra come un sacco di patate), chi cade resta appeso.
- **Accovacciarsi** = tenersi forte: da lì non ti sposta nessuno.
- **Appeso?** Tieni premuto *salta*: ti arrampichi sulla catena.
- **Z = strattone**: tiri a te il compagno (anche fuori da un buco). Ricarica 6 secondi.
- **Muore uno, muoiono tutti e due** e rinascono insieme dopo 4 secondi. Sullo schermo c'è scritto di chi è la colpa.
- **Portali**: ne passa uno, passa anche l'altro. **Letti**: ne basta uno per tutti e due.
- **Catena tesa** tra voi due: mostri e avversari che ci passano in mezzo finiscono a gambe all'aria.
- **Ogni 6 minuti un imprevisto** per tutti (sotto).

## Gli imprevisti

| Nome per il comando | Cosa succede | Dura |
|---|---|---|
| `corta` | Due blocchi di catena soltanto | 60 s |
| `scambio` | Ti ritrovi incatenato al compagno di un altro | 120 s |
| `ammucchiata` | Tutti in una catena sola: se muore uno, morite tutti | 90 s |
| `divorzio` | Un minuto senza catena, poi si torna insieme | 60 s |
| `palla` | Uno dei due ha una palla da una tonnellata alla caviglia | 75 s |
| `bisogno` | A uno dei due scappa: si accovaccia, ma solo se nessuno lo guarda. Se no se la fa addosso | 40 s |
| `scossa` | Se la catena si tende, scossa a tutti e due | 45 s |
| `elastico` | La catena è di gomma | 60 s |

## Comandi `/catena`

| Comando | Cosa fa |
|---|---|
| `/catena`, `/catena stato` | Come va la gara (per tutti) |
| `/catena coppia <A> <B> [C]` | Lega due giocatori (o tre). Più coppie: un comando a coppia |
| `/catena sciogli <giocatore>` | Scioglie la sua coppia |
| `/catena avvia` | Parte la gara |
| `/catena ferma` | Chiude la gara e scioglie tutti |
| `/catena lunghezza <n>` | Lunghezza della catena, da 2 a 32 blocchi (anche a gara iniziata) |
| `/catena pausa`, `/catena riprendi` | Ferma e fa ripartire tempo, catene e imprevisti |
| `/catena imprevisto [quale]` | Ne fa partire uno subito; `basta` lo ferma |
| `/catena tappa <avanti\|indietro\|numero> [giocatore]` | Sposta la guida a icone di una coppia |
| `/catena ricarica` | Rilegge il file (lo fa anche da sola quando lo salvi) |
| `/catena ripristina` | Rimette il file di partenza (il tuo diventa `.vecchio`) |
| `/catena mondo` | Dove sono i posti del mondo *Catena Veloce* |
| `/catena vai <villaggio\|portale\|fortezza\|roccaforte\|end>` | Ti ci porta (per le riprese) |

Tranne i primi servono i permessi da operatore.

## Il file

`config/catena/catena.json` nella cartella del server (o del gioco, in giocatore singolo): lunghezza, strattone, morte e frasi, gara, imprevisti con le durate (0 = non capita mai), tutto con le spiegazioni dentro. Si salva e la mod lo rilegge da sola, anche a gara iniziata.
