# I due mostri della Fossa (Ondate 1.1.0)

Modelli originali fatti da script, da aprire in Blockbench con *File → Open Model* (la texture è già dentro). La mod legge le copie senza texture in `src/main/resources/assets/ondate/geometry/` e le texture in `textures/entity/` (`<nome>.png` e `<nome>_glow.png`, le parti che brillano). Unità in pixel (16 = 1 blocco), il muso verso -Z, +X a destra.

Le animazioni partono sul server e il colpo arriva a un tick preciso: se si cambia la durata o il momento del colpo, va cambiato anche `DeepCreature.blowTick`. **Nessuna animazione deve passare il piano del vetro** scritto qui sotto (è `reach()` nel codice): se una posa si allunga di più, il muso o un tentacolo entra nella casa.

## Rana pescatrice (`rana_pescatrice.bbmodel`)

101 elementi, 18 ossa, texture 256. Piano del vetro a **z = -38**. L'esca (l'alone di luce è disegnato dal codice) ha il centro a (0, -3,4, -0,3) dal perno dell'osso `esca`.

Ossa: `corpo` → `testa` → (`mascella` → `mascella_storta`), `occhio_dx`, `occhio_sx`, `lenza1` → `lenza2` → `lenza3` → `esca` → `filamenti`; `corpo` → `coda1` → `coda2` → `pinna_coda`, `pinna_dx`, `pinna_sx`, `pinna_dorsale`, `pinna_ventrale`.

| Animazione | Secondi | Momenti |
|---|---|---|
| `nuota`, `fermo` | 1,40 e 3,20, in ciclo | |
| `morso` | 0,80 | i denti sul vetro a 0,50 s (tick 10) |
| `spinta` | 1,00 | la testata a 0,45 s (tick 9) |
| `esca` | 2,00 | la luce scende davanti al muso e trema |
| `morte` | 2,00, resta | pancia in su |

## Calamaro colossale (`calamaro_colossale.bbmodel`)

253 elementi, 79 ossa, texture 512. Piano del vetro a **z = -23,6** nell'abbraccio e a **z = -92** nel colpo coi tentacoli (le mazze a ±18,3 di lato e 12,9 più in alto del centro).

Ossa: `corpo` → `testa` → `occhio_dx`, `occhio_sx`, `becco_su`, `becco_giu`, `sifone`, `braccio1_1` … `braccio8_6` (otto braccia di sei ossa), `tentacolo_dx_1` … `_8` → `mazza_dx` (e `_sx`); `corpo` → `mantello` → `mantello2` → `pinna_dx` → `pinna_dx_2` (e `_sx`).

| Animazione | Secondi | Momenti |
|---|---|---|
| `nuota`, `fermo` | 2,20 e 4,00, in ciclo | |
| `colpo` | 1,50 | i tentacoli sul vetro a 0,60 s (tick 12), fino a 0,85 s |
| `abbraccio` | 3,00, in ciclo | il becco si chiude sul vetro a 1,26 e 2,76 s |
| `inchiostro` | 1,20 | la nuvola esce dal sifone da 0,24 a 0,45 s (tick 5-9) |
| `morte` | 3,50, resta | le braccia mollano la presa una alla volta, poi si rovescia |

Quanto le braccia possono stare aperte dipende da quanto il corpo è lontano dal vetro: la tabella è `OPEN` in `entity/ColossalSquid.java`, calcolata su queste animazioni.
