# Vincoli 1.0.1 — comandi in una pagina

Minecraft **26.3**, Fabric (Fabric Loader e Fabric API, Java 25). La mod va nella cartella `mods` del **server e di tutti i giocatori**.

## Prima di registrare

1. Crea il mondo con il tipo **Vincoli Veloce** (villaggio, portale, fortezza e roccaforte vicini). Va bene anche un mondo normale.
2. `/vincoli avvia ruoli` → si girano i manifesti «CERCASI PERSONALE» e da lì ognuno sa fare **una cosa sola**.
   - Con lo scambio automatico: `/vincoli avvia ruoli 5` (ogni 5 minuti i mestieri passano a un altro, con dieci secondi di conto alla rovescia).
3. Per le live, al posto dei mestieri: `/vincoli avvia caso 5` → ogni 5 minuti ognuno pesca un vincolo a caso.

Da qui in poi non serve più scrivere niente. Alla fine: `/vincoli ferma`.

## I mestieri (`avvia ruoli`)

| Mestiere | Nome per i comandi | Può solo |
|---|---|---|
| **Spaccatutto** | `solo_rompere` | Rompere blocchi (e barche, cornici, supporti) |
| **Muratore** | `solo_piazzare` | Piazzare blocchi (e barche, quadri, cornici) |
| **Picchiatore** | `solo_combattere` | Menare e tirare con arco, balestra e tridente |
| **Artigiano** | `solo_fabbricare` | Banco, fornace, incudine, alambicco... e la griglia dell'inventario |
| **Smanettone** *(dal 5° giocatore)* | `solo_usare` | Secchi, acciarini, perle, occhi, cesoie, canne da pesca, zappe |
| **Portinaio** *(dal 6° giocatore)* | `solo_aprire` | Porte, bauli, leve, pulsanti, botteghe dei villager |

- Mangiare, dormire, raccogliere da terra e passarsi le cose lo possono fare **tutti**.
- Finché lo Smanettone e il Portinaio non ci sono, usare gli oggetti e aprire lo possono fare tutti.
- In due o in tre qualcuno ha **due mestieri** (e due cappelli, uno sopra l'altro).
- Chi prova una cosa non sua vede **NON PUOI!** e il nome di chi deve chiamare.
- Se uno esce dal server, dopo un minuto il suo mestiere lo fa un altro finché non torna. Chi arriva tardi prende quello che manca.
- In alto a sinistra la strada verso il drago: sotto ogni tappa c'è **chi serve**. In alto a destra chi fa cosa.

## Gli altri vincoli (`avvia caso`, o dati a mano)

| Vincolo | Nome per i comandi | Cosa succede |
|---|---|---|
| Mani legate | `mani_legate` | Non rompe, non piazza, non mena, non usa, non apre bauli. Per mangiare lo devono imboccare (tasto destro col cibo). Porte e pulsanti con la spalla |
| Scarpe di cemento | `niente_salto` | Non salta |
| Lumaca | `lumaca` | Va a mezza velocità e non corre, lascia la bava |
| In mutande | `in_mutande` | Niente armatura |
| Alla rovescia | `controlli_invertiti` | Avanti è indietro, destra è sinistra |
| Gigante | `gigante` | Alto quattro blocchi: non passa dalle porte |
| Minuscolo | `minuscolo` | Alto mezzo blocco abbondante, picchia la metà |
| Cieco | `cieco` | Schermo nero, restano barra e chat: lo guidano gli altri |
| Vita condivisa | `vita_condivisa` | Il danno di uno lo prendono tutti quelli che ce l'hanno |
| Legati | `legati` | A coppie su una corda di 8 blocchi (in tre, in fila) |

Con `avvia caso`, un cambio su tre ne esce uno **di gruppo** (vita condivisa o legati), uguale per tutti.

## Comandi `/vincoli`

| Comando | Cosa fa |
|---|---|
| `/vincoli`, `/vincoli stato` | Chi ha cosa e quanto manca al cambio (per tutti) |
| `/vincoli avvia ruoli [minuti]` | Un mestiere a testa; con i minuti si scambiano da soli |
| `/vincoli avvia caso [minuti]` | Un vincolo a caso a testa; con i minuti si ripesca |
| `/vincoli ferma` | Toglie tutto a tutti, subito |
| `/vincoli dai <giocatori> <vincolo>` | Ne dà uno a mano, anche senza partita (per le prove) |
| `/vincoli togli <giocatori> <vincolo\|tutti>` | Lo toglie |
| `/vincoli cambio` | Cambia adesso |
| `/vincoli pausa`, `/vincoli riprendi` | Tutti liberi finché non riprendi; il tempo si ferma |
| `/vincoli tappa <avanti\|indietro\|numero>` | Sposta la guida a icone |
| `/vincoli ricarica` | Rilegge il file (lo fa anche da sola quando lo salvi) |
| `/vincoli ripristina` | Rimette il file di partenza (il tuo diventa `.vecchio`) |
| `/vincoli mondo` | Dove sono i posti del mondo *Vincoli Veloce* |
| `/vincoli vai <villaggio\|portale\|fortezza\|roccaforte\|end>` | Ti ci porta (per le riprese) |

Tranne i primi servono i permessi da operatore. Chi è in creativa o spettatore non ha vincoli.

## Il file

`config/vincoli/vincoli.json` nella cartella del server (o del gioco, in giocatore singolo): ogni quanti minuti si cambia, da quanti giocatori ci sono Smanettone e Portinaio, quali vincoli possono uscire a caso e quanti a testa, quanto è grande il gigante, quanto è lunga la corda. Le spiegazioni sono dentro. Si salva e la mod lo rilegge da sola, anche a partita iniziata; se c'è un errore lo dice in chat e usa il valore di partenza.
