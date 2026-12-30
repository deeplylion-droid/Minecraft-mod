# Canta e Cammina 1.0.0 — comandi in una pagina

Minecraft **26.3**, Fabric (Fabric Loader e Fabric API, Java 25). La mod va nella cartella `mods` del **server e di tutti i giocatori**, insieme a **Simple Voice Chat** (quella che usate già: la voce passa da lì).

## Prima di registrare

1. Crea il mondo con il tipo **Canta Veloce** (villaggio, portale, fortezza e roccaforte vicini). Va bene anche un mondo normale.
2. La cantante entra in vocale e scrivi `/canta soglia <cantante>`: tre secondi di silenzio, poi canta per otto. La mod trova da sola quanto forte deve cantare e lo salva nel file. **Si fa una volta sola**, e di nuovo se cambia microfono.
3. `/canta avvia <cantante>` → si alza il sipario e si parte. Da qui in poi non serve più scrivere niente.

Alla fine: `/canta ferma` (esce il pannello con i premi).

**Cuffie per tutti**, soprattutto per lei: se il gioco esce dalle casse, il suo microfono sente anche quello.

## Come funziona

- **Lei canta → verde**: «ANNA CANTA: MUOVETEVI!». **Lei tace → rosso**: «FERMI!».
- Il verde arriva dopo circa mezzo secondo di canto, il rosso dopo 0,7 secondi di silenzio (il tempo di un respiro non basta a farlo diventare rosso).
- **Vale solo se canta davvero.** Se parla, ride o urla resta rosso, e sotto la barra le esce «Così non vale: devi CANTARE!».
- Col rosso, chi tocca **avanti, indietro, destra, sinistra o salto** perde **un cuore**, con il fulmine. C'è mezzo secondo di tolleranza. Chi insiste ne perde un altro ogni secondo.
- **Non contano**: girare la testa, picchiare, scavare, essere spinti da un mostro, cadere, la corrente. Contano invece barca, cavallo e nuoto.
- La cantante può muoversi sempre (si cambia nel file) e ha in mano il microfono: non si perde e non cade quando muore.
- Se lei esce dal gioco, tutti liberi finché non torna: «ASPETTIAMO ANNA».
- Se sta zitta per 25 secondi il pubblico la fischia e **le tira i pomodori**; se canta 20 secondi di fila, applausi.
- **Senza microfono**: la cantante può tenere premuto **Z**, vale come cantare (comodo per le prove).

## Comandi `/canta`

| Comando | Cosa fa |
|---|---|
| `/canta`, `/canta stato` | Quanto ha cantato e quanti cuori ha perso ognuno (per tutti) |
| `/canta avvia <cantante>` | Comincia lo spettacolo |
| `/canta ferma` | Lo chiude e mostra i premi |
| `/canta soglia [cantante]` | Trova da sola la soglia del microfono (prima di cominciare, o in pausa) |
| `/canta soglia <0-100>` | La mette a mano: più alta = deve cantare più forte |
| `/canta cantante <giocatore>` | Cambia cantante a spettacolo iniziato |
| `/canta pausa`, `/canta riprendi` | Tutti liberi finché non riprendi |
| `/canta luce <verde\|rosso\|voce>` | Luce a mano, per le prove e le foto; `voce` torna normale |
| `/canta tappa <avanti\|indietro\|numero>` | Sposta la guida a icone |
| `/canta ricarica` | Rilegge il file (lo fa anche da sola quando lo salvi) |
| `/canta ripristina` | Rimette il file di partenza (il tuo diventa `.vecchio`) |
| `/canta mondo` | Dove sono i posti del mondo *Canta Veloce* |
| `/canta vai <villaggio\|portale\|fortezza\|roccaforte\|end>` | Ti ci porta (per le riprese) |

Tranne i primi servono i permessi da operatore. Chi è in creativa o spettatore non perde cuori.

## Il file

`config/canta/canta.json` nella cartella del server (o del gioco, in giocatore singolo). Dentro è spiegato riga per riga:

- `modalita`: `punisci` (perdi un cuore) oppure `blocca` (col rosso le gambe non rispondono e basta);
- `nome`: come si chiama sulla barra (`"Anna"` invece del nome di Minecraft);
- `riconosci`: `canto` (deve cantare davvero) oppure `voce` (basta che faccia rumore, anche parlando);
- soglia, tempi del verde e del rosso, cuori per volta, fulmine sì o no, fischi e applausi.

Si salva e la mod lo rilegge da sola, anche a spettacolo iniziato; se c'è un errore lo dice in chat e usa il valore di partenza.

## Se la barra non diventa verde

1. Sotto la barra della cantante c'è il volume: se resta a zero, in Simple Voice Chat è in muto (tasto **M**) o deve tenere premuto il tasto per parlare.
2. Se il volume si muove ma non arriva alla freccia: `/canta soglia`.
3. Se arriva alla freccia ma è **giallo**: la mod la sente parlare, non cantare. Le note tenute e la melodia aiutano; il rap e il parlato no. Se proprio non va, nel file metti `"riconosci": "voce"`.
