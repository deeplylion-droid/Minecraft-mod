# La Renna Gigante (il boss) e le palline di Natale

Apri i file in Blockbench (File > Open Model). Le anteprime che ti ho mandato sono render di uno script, non di Blockbench: piccole differenze di ombre sono normali.

## File

| file | cosa è |
|---|---|
| `giant_reindeer.bbmodel` | la renna gigante, formato bedrock, 110 cubi, texture 512×512 incorporata |
| `giant_reindeer.png` | la texture (pelo, finimenti rossi e oro, campanelle, coperta, sacco) |
| `giant_reindeer_glow.png` | le parti che brillano al buio: lucine delle corna, naso, occhi, campanelle |
| `bauble.bbmodel` + `bauble.png` | la pallina di Natale che prende il posto dei cristalli dell'End |

Nel gioco la mod legge le copie senza texture in `src/main/resources/assets/natale/geometry/` e le texture in `textures/entity/` (`giant_reindeer*.png`, `bauble_0.png` ... `bauble_5.png`, un colore per pilastro, e `bauble_glow.png`). Se cambi il modello in Blockbench, ricopia il file anche lì (senza la texture dentro va bene lo stesso).

La renna in gioco è grande 2,5 volte il modello (`ReindeerShape.SCALE`): circa 9 blocchi dal muso alla coda e 11 fino alla punta delle corna.

## Ossa

```
all
  body                      busto (perno a metà, y 14)
    chest                   petto
      bells                 collare con le campanelle
      neck                  collo (a riposo -38°)
        head                testa (a riposo +18°)
          nose              naso rosso
          jaw               mascella (si apre nel soffio di gelo)
          ear_r, ear_l      orecchie
          antler_r, antler_l            corna
            antler_*_tip                punte delle corna
              antler_*_tip_lights       lucine delle punte
            antler_*_lights0, 1, 2      tre gruppi di lucine che si accendono a turno
    tail                    coda
    blanket                 coperta rossa e oro sulla schiena
    sack                    sacco dei regali (da qui partono i regali bomba)
    leg_fr, leg_fl          zampe anteriori (destra, sinistra) -> leg_*_lo parte bassa
    leg_hr, leg_hl          zampe posteriori -> leg_*_lo
hitbox                      solo per Blockbench: in gioco non viene disegnato
```

Il davanti guarda verso -Z. I perni sono sulle giunture (spalle, ginocchia, base del collo, nuca).

## Animazioni

| nome | durata | quando |
|---|---|---|
| `idle` | 4 s, loop | posata sul portale: respira, gira la testa, scuote le orecchie |
| `walk` | 1 s, loop | in volo: un giro di galoppo nell'aria = un battito (il suono degli zoccoli parte a ogni giro) |
| `attack1` | 1,6 s | la cacca: si accuccia e spara dal sedere. In gioco parte da 0,70 s, quando la cacca esce |
| `death` | 10 s | muore: si contorce, cade su un fianco, le zampe si irrigidiscono (200 tick, come il drago vanilla) |

Il resto lo fa il codice (`GiantReindeerModel` e `GiantReindeerRenderer`), sopra le animazioni:

- **posata**: collo giù di 52°, testa -12°, zampe anteriori piegate (40° e -90°) e tutto il corpo inchinato di 12° davanti, così la testa si può colpire da terra (`ReindeerShape`: `NECK`, `HEAD`, `FRONT_LEG`, `FRONT_LOWER`, `BOW`);
- **soffio di gelo**: testa su di 14°, mascella aperta di 32°;
- **lucine**: i gruppi `antler_*_lights*` si accendono e spengono a turno (solo nella passata del bagliore);
- **in volo**: il muso si alza o si abbassa seguendo la salita (fino a 40°);
- **morte**: gira su sé stessa sempre più veloce e si rovescia, con raggi colorati e coriandoli.

Le parti colpibili (testa, collo, corpo, coda, ali del drago vanilla) sono spostate sul modello: testa e collo sulla testa e sul collo della renna, il corpo sul busto, le "ali" sulle zampe.

## Pallina di Natale

`bauble.bbmodel`: 15 cubi. Osso `ball` = la sfera (13 scatole incrociate, nessuna faccia sullo stesso piano di un'altra), osso `cap` = tappo dorato e gancio. Gira e dondola sopra la base di bedrock del cristallo vanilla, a 2,3 blocchi di larghezza; i raggi che curano la renna sono bastoncini di zucchero (`textures/entity/candy_beam.png`).
