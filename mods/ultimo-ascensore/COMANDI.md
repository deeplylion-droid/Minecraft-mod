# Ultimo Ascensore 1.0.0 — comandi in una pagina

Minecraft **26.3**, Fabric (Fabric Loader e Fabric API, Java 25). La mod va nella cartella `mods` del **server e di tutti i giocatori**.

## Prima di registrare

1. Va bene **qualunque mondo**: l'ascensore sta in una dimensione sua. Le vostre cose vengono messe da parte e tornano alla fine, nel punto dove eravate.
2. `/ascensore avvia` → schermo nero, poi siete **tutti nello stesso ascensore al piano 50**. Sono 50 piani e circa **20 minuti** se non sbagliate mai.
   - Più corto o più lungo: `/ascensore avvia 30` (30 piani, 12 minuti), `/ascensore avvia 50 25` (50 piani in 25 minuti).
3. **Shader spenti** (Iris e Sodium installati vanno bene): il buio dei corridoi lo decide la mod, e con gli shader accesi non è stata provata.

Da qui in poi non serve più scrivere niente.

## Come si gioca

- A ogni piano **le porte si aprono da sole** su un corridoio buio, e arriva qualcuno.
- **Se è una persona, fatela entrare. Se non lo è, tirate la leva** (tasto destro sulla leva, o sul muro lì intorno: nella fretta non serve mirare bene).
- Le porte ci mettono quasi **due secondi** a chiudersi: chi aspetta troppo perde.
- **Se ne entra anche solo uno, si ricomincia da capo**, dal piano 50, con altre persone e con i mostri che non avete ancora visto; i viaggi tra un piano e l'altro diventano un po' più corti.
- Se chiudete fuori una persona vera, l'ascensore **risale** (di un piano; di **due** se siete in quattro o più), e quella persona può tornare... diversa. Chiudere a caso non conviene.
- Se lasciate le porte aperte perché «tanto non arriva nessuno», le luci si spengono una alla volta. Poi arriva qualcuno.
- Chi esce nel corridoio e resta chiuso fuori non è eliminato: al piano dopo si ritrova in fondo al corridoio e deve correre. Non da solo.
- Tasto **C** tenuto: guardare lontano (si cambia nelle opzioni dei comandi).
- Un pugno a un amico lo sposta. Nell'ascensore nessuno si fa male.

## Quanto è difficile

Si regola da sola, così resta tesa anche se siete in tanti con la mano già sulla leva:

- **Più siete, meno tempo avete** tra quando il mostro si rivela e quando è troppo tardi: in quattro si parte da 3 secondi e si finisce a uno e mezzo.
- **Impara da voi**: conta quanto ci mettete a tirare la leva e poi vi lascia poco di più (se siete fulminei anche meno di un secondo). Più scende, più si stringe.
- In tanti arrivano più spesso i tranelli: il mostro **dietro** a una persona o in mezzo a un gruppo, e persone vere che sembrano strane.
- **Ogni volta che perdete diventa un po' più facile**, così prima o poi si arriva in fondo.

Con la difficoltà `normale`, in migliaia di discese simulate un gruppo attento arriva in fondo al primo colpo circa due volte su tre, uno normale poco più di una volta su due, uno che chiacchiera e non guarda una su otto. `facile` e `difficile` si scelgono nel file.

## Comandi `/ascensore`

| Comando | Cosa fa |
|---|---|
| `/ascensore avvia [piani] [minuti]` | Si parte, con tutti quelli che ci sono (gli spettatori restano fuori) |
| `/ascensore ferma` | Basta: ognuno torna dov'era con le sue cose |
| `/ascensore pausa`, `/ascensore riprendi` | L'ascensore scende all'infinito finché non riprendete |
| `/ascensore`, `/ascensore stato` | A che piano siete, tentativo, tempo, salvati (per tutti) |
| `/ascensore piano <numero>` | Ci va subito (per le riprese) |
| `/ascensore mostro <nome> [scena]` | Al prossimo piano c'è quel mostro |
| `/ascensore scena <nome>` | Al prossimo piano succede quello |
| `/ascensore corridoio <nome>` | Il prossimo corridoio è quello |
| `/ascensore skin` | Rilegge le vostre skin |
| `/ascensore ricarica` | Rilegge il file delle regole (lo fa anche da sola quando lo salvi) |
| `/ascensore ripristina` | Rimette le regole di partenza (le tue diventano `.vecchio`) |
| `/ascensore prova mostra <nome>` | Mette quel mostro nella hall, con la luce accesa, per guardarlo o per la copertina del video |
| `/ascensore prova auto`, `/ascensore prova mano` | La leva si tira da sola / è di nuovo vostra |

Tranne `/ascensore stato` servono i permessi da operatore. I nomi si completano con TAB.

## Le VOSTRE skin tra chi arriva

- Scrivete i nomi dei giocatori in `config/ascensore/nomi.txt`, uno per riga, oppure mettete i file `.png` in `config/ascensore/skin`. Poi `/ascensore skin`.
- Nella mod ce ne sono già circa 100, e ogni tanto arriva una copia di uno di voi.

## Il file delle regole

`config/ascensore/ascensore.json` si apre con il Blocco note ed è spiegato riga per riga. Le cose che si cambiano più spesso:

| Voce | Valori |
|---|---|
| `difficolta` | `facile`, `normale`, `difficile`: quanto tempo avete per tirare la leva da quando il mostro si rivela |
| `se_lasci_fuori_una_persona` | `risali`, `niente`, `perdi` (si ricomincia da capo) |
| `piani_da_risalire` | `0` = decide la mod (1, o 2 da quattro giocatori in su), oppure quanti ne volete |
| `piani_speciali` | `false` toglie i piani con le sorprese |
| `secondi_per_chiudere_le_porte` | 1.7 |
| `mostro_in_faccia`, `volume_urlo` | Lo spavento quando perdete |

## Spoiler (per chi prepara il video)

- **Scene**: `solo`, `gruppo`, `ferito`, `tardi`, `esitante`, `spia`, `folla` sono tutte persone. `trasformato`, `lontano`, `viene`, `dietro` (il mostro dietro a una persona), `inseguito`, `infiltrato` (in mezzo a un gruppo), `copia` (di uno di voi), `gemelli`, `spia_mostro`, `porta_accanto`, `folla_mostro` hanno un mostro.
- **Piani speciali**: `buio` (una lampada sola), `statua` (si muove solo quando si spegne la luce), `tredici`, `finta_hall`, `mani` (tiene aperte le porte: tutti sulla leva!), `braccio` (dal soffitto: va preso a pugni), `fermo` (l'ascensore si blocca tra due piani).
- **Come si riconoscono prima**: occhi tutti neri o tutti bianchi, testa storta o girata, sorriso troppo largo, passo rigido o a scatti, piedi che non toccano terra. Una persona vera può zoppicare, tremare, essere sporca di sangue, fermarsi e guardarsi indietro: non vuol dire niente.
- **Corridoi**: `albergo`, `ospedale`, `uffici`, `condominio`, `scuola`, `metro`, `parcheggio`, `cantine`, `prigione`, `biblioteca`, `asilo`, `pietra`, `carne`.
- **Mostri** (54): `alto`, `ammasso`, `ascensorista`, `bambino`, `bambola`, `barella`, `bocca_testa`, `braccialunghe`, `braccio`, `cane_umano`, `cavaliere`, `centopiedi`, `clown`, `collo_lungo`, `corridore`, `degente`, `faccione`, `fette`, `fila`, `gambe`, `gemelli`, `gonfio`, `lampada`, `macellaio`, `mani`, `manichino`, `marionetta`, `mascella`, `occhi`, `ombra`, `palombaro`, `pelle_vuota`, `petto_aperto`, `polipo`, `ponte`, `porta_viva`, `pozza`, `radici`, `ruota`, `sacco`, `scorticato`, `senza_volto`, `soffitto`, `sorriso`, `sosia`, `sposa`, `strisciante`, `tagliato`, `tappeto`, `testa_gigante`, `testa_girata`, `testaragno`, `trottola`, `vermi`.
