# Elementi 1.0.1 — comandi in una pagina

Minecraft **26.3**, Fabric (Fabric Loader e Fabric API, Java 25). La mod va nella cartella `mods` del **server e di tutti i giocatori**.

## Prima di registrare

1. Crea il mondo con il tipo **Elementi Veloce** (villaggio, portale, fortezza e roccaforte vicini). Va bene anche un mondo normale.
2. `/elementi avvia` → si danno le carte, ognuno scopre che elemento è e la partita parte.
3. Se gli elementi li volete scegliere voi: `/elementi dai Mario fuoco` (un comando a testa) prima di `avvia`; gli altri li sorteggia la mod.

Da qui in poi non serve più scrivere niente. Alla fine: `/elementi ferma`.

Per la puntata con gli scambi: `/elementi ruota 5` (ogni 5 minuti ognuno prende l'elemento di un altro; `0` = basta).

## Gli elementi

**Z** = primo potere, **Maiusc + Z** = secondo potere.

| | Ha sempre | Z | Maiusc + Z | Prezzo | Lo può fare solo lui |
|---|---|---|---|---|---|
| **Fuoco** | Immune a fuoco e lava | Palla di fuoco | Cuoce o fonde quello che ha in mano (16 alla volta) | Nell'acqua e sotto la pioggia si spegne e perde vita | Accendere il **portale del Nether** |
| **Acqua** | Respira sott'acqua, nuota veloce | Onda: spazza i mostri, spegne la lava, cura gli amici | Sorgente d'acqua (o doccia, su di sé o su un amico) | Nel Nether si secca: ogni minuto e mezzo ci vuole una doccia | Versare l'**acqua**, spegnere la lava |
| **Terra** | Scava a mani nude, due cuori in più | Muro di terra | Pilastro sotto i piedi, per lui e per chi gli sta vicino | In acqua va a fondo come un sasso | Rompere **ossidiana** e **minerali profondi** |
| **Aria** | Salto doppio, plana, niente danni da caduta | Raffica: lancia in aria chi guarda, o sé stesso | Scoppio d'aria: respinge mostri, frecce e puzze | Metà dei cuori | Rompere i **cristalli dell'End** |
| **Fulmine** *(il 5° giocatore)* | Corre più veloce | Saetta che salta da un mostro all'altro | Scatto di dieci blocchi | Quando è carico, chi gli sta attaccato prende la scossa | Mettere gli **occhi** nel portale dell'End |
| **Gas** *(il 6° giocatore)* | Gli zombie lo credono uno di loro | Scoreggia a razzo | Loffa: silenziosa ma mortale | Ogni tanto gliene scappa una | Far **atterrare il drago** (indovina come) |

- Chi prova una cosa non sua vede **NON PUOI!** e il nome di chi deve chiamare.
- **Il gas prende fuoco**: una puzza e una fiamma fanno il botto (gli amici volano, ma vivono).
- **In tre** (o se uno se ne va) manca un elemento: la sua **reliquia** esce dai bauli del mondo, al più tardi nel quarto che aprite. Chi la porta addosso può fare quello che poteva fare solo lui.
- In alto a sinistra la strada verso il drago: sotto ogni tappa c'è **chi serve**. In alto a destra chi è cosa e quanta vita ha.

## Comandi `/elementi`

| Comando | Cosa fa |
|---|---|
| `/elementi`, `/elementi stato` | Come va la partita (per tutti) |
| `/elementi avvia` | Dà le carte e parte |
| `/elementi ferma` | Chiude tutto: niente più elementi |
| `/elementi dai <giocatore> <elemento>` | `fuoco`, `acqua`, `terra`, `aria`, `fulmine`, `gas`. Prima di partire o durante |
| `/elementi ruota [minuti]` | Con i minuti: scambio automatico (0 = mai). Senza: si scambiano adesso |
| `/elementi pausa`, `/elementi riprendi` | Ferma e fa ripartire poteri, prezzi e tempo |
| `/elementi reliquia <elemento> [giocatore]` | Dà la reliquia di un elemento |
| `/elementi ricariche` | Tutti i poteri subito pronti |
| `/elementi tappa <avanti\|indietro\|numero>` | Sposta la guida a icone |
| `/elementi ricarica` | Rilegge il file (lo fa anche da sola quando lo salvi) |
| `/elementi ripristina` | Rimette il file di partenza (il tuo diventa `.vecchio`) |
| `/elementi mondo` | Dove sono i posti del mondo *Elementi Veloce* |
| `/elementi vai <villaggio\|portale\|fortezza\|roccaforte\|end>` | Ti ci porta (per le riprese) |

Tranne i primi servono i permessi da operatore.

## Il file

`config/elementi/elementi.json` nella cartella del server (o del gioco, in giocatore singolo). Ogni potere, vantaggio, prezzo e azione esclusiva ha il suo interruttore; con `"solo_poteri": true` spariscono tutti i prezzi. Ci sono anche ricariche, danni, altezze e tempi, con le spiegazioni dentro. Si salva e la mod lo rilegge da sola, anche a partita iniziata.
