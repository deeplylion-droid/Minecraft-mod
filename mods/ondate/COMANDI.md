# Ondate 1.1.1 — comandi in una pagina

Minecraft **26.3**, Fabric (Fabric Loader e Fabric API, Java 25). La mod va nella cartella `mods` del **server e di tutti i giocatori**. I comandi sono da operatore e si scrivono **prima** di registrare: poi si guida tutto dal telecomando.

## «Casa di vetro contro la Fossa delle Marianne» (scenario Abisso)

1. Vai dove costruirete (meglio in mare o in riva al mare) e scrivi `/ondate abisso prepara 10` (minuti per costruire).
2. Compare la **piattaforma** con i bordi di luce: tutto quello che costruite lì dentro (15 × 15, alto 9) scende. A ognuno arrivano vetri, una porta, luci e cibo.
3. Allo scadere del tempo la sirena, poi la casa scende da sola, una tappa dopo l'altra: 60 m, 900, 2.500, 4.800, 7.200, 9.300, il boss a 10.400 e il fondo a **10.935 m**. In alto a destra il profondimetro.
4. **Vince** chi arriva vivo sul fondo. Alla fine tornate in superficie con quello che resta della casa.

| Cosa succede | Cosa fare |
|---|---|
| **Crepe** sui vetri (icona azzurra) | Tasto destro tenuto puntando il segno, anche a mani nude; con la **pistola sigillante** in un attimo e fino a 9 blocchi (anche il tetto) |
| Un vetro **cede**: entra l'acqua e parte il conto dell'**aria** (90 secondi) | Mettete un blocco nel buco, o sparateci la schiuma con la sigillante |
| **Mostri** contro i vetri | Il **cannone sonar** (tieni premuto il destro e lascia) colpisce attraverso il vetro; fuori c'è il tridente |
| Sotto i 1.000 m è **buio** | Restano solo le luci messe da voi |

Chi muore guarda da spettatore fino alla fine.

## Il telecomando (tasto **B**, o l'oggetto in mano)

È di chi avvia la partita; un operatore può usarlo sempre. Tasti 1-9 o clic.

| Tasto | Ondate | Abisso |
|---|---|---|
| 1 | Prepara | Prepara |
| 2 | Ondata successiva | **Tappa successiva** |
| 3 | Pausa / Riprendi | Pausa / Riprendi |
| 4 | Salta al boss | Salta al boss |
| 5, 6 | −30 / +30 secondi | −30 / +30 secondi |
| 7 | Centro qui | — |
| 8 | Rileggi i file | Rileggi i file |
| 9 | Ferma tutto (due volte) | Ferma tutto (due volte) |

## Comandi dell'abisso

| Comando | Cosa fa |
|---|---|
| `/ondate abisso prepara [minuti]` | Piattaforma e conto alla rovescia (senza minuti: quelli del file) |
| `/ondate abisso tappa` | Avanti: fine della costruzione, discesa, tappa dopo |
| `/ondate abisso vai <numero>` | A una tappa precisa (dopo le tappe il boss, poi il fondo) |
| `/ondate abisso boss` | Dritti dal boss |
| `/ondate abisso pausa`, `riprendi` | Ferma e fa ripartire tutto |
| `/ondate abisso tempo <secondi>` | Allunga o (con il meno) accorcia il tempo che manca |
| `/ondate abisso ferma` | Fine: tutti in superficie |
| `/ondate abisso smonta` | Toglie la piattaforma più vicina e rimette il terreno di prima |
| `/ondate abisso stato` | Come va |
| `/ondate abisso incrina [quanti]`, `rompi [quanti]`, `aria <secondi>` | Per le prove o per una scena: crepe, un vetro che cede, l'aria che resta |

## Comandi delle ondate intorno al bunker

| Comando | Cosa fa |
|---|---|
| `/ondate prepara <minuti> [scenario]` | Conto alla rovescia per costruire il bunker |
| `/ondate prossima` | Avanti: via alle ondate, ondata dopo |
| `/ondate boss`, `pausa`, `riprendi`, `ferma` | Come i tasti del telecomando |
| `/ondate ondata <numero>`, `/ondate tempo <secondi>` | Un'ondata precisa; allunga o accorcia il tempo |
| `/ondate centro [x y z]` | Il centro del bunker è dove sei (o lì) |
| `/ondate telecomando [giocatori]`, `/ondate regista <giocatore>` | Dà il telecomando, cambia il regista |
| `/ondate scenari`, `/ondate scenario <nome>` | Quali scenari ci sono, quale usare |
| `/ondate ricarica`, `/ondate ripristina <nome>` | Rilegge i file; rimette quello di partenza (il tuo diventa `.vecchio`) |
| `/ondate fuori <giocatore>`, `/ondate mob`, `/ondate stato` | Un giocatore fuori dalla partita, i mostri in campo, come va |

## Il file

`config/ondate/abisso.json` nella cartella del server (o del gioco, in giocatore singolo): area, materiali, tappe (profondità, durata, crepe, mostri con id anche di altre mod, quanti e da che lato), blocchi fragili e resistenti, aria, buio, boss, fondo. È pieno di spiegazioni e si rilegge da solo tra una partita e l'altra. Se ne possono fare altri: basta un altro file con `"tipo": "abisso"`.

Un mostro di un'altra mod infila il muso nel vetro o si ferma troppo lontano? In `"musi"` si scrive quanti blocchi ci sono dal centro del corpo alla punta del muso, per esempio `"musi": { "altramod:orca": 2.5 }`.

Con la mod **Ancient Creature** arrivano anche megalodonte, mosasauro, plesiosauro e dunkleosteo; senza, al loro posto ci sono i mostri della mod e di Minecraft.
