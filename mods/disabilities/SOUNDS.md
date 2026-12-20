# Suoni di Disabilità

## Le carte (dalla 1.2.0)

Le carte che si girano quando arrivano le disabilità a caso e quando si cambiano ogni 10 minuti. Registrazioni vere di carte da gioco, scaricate da OpenGameArt, le stesse di Disabilità Mescolate. Tutte **CC0** (pubblico dominio): nessun obbligo, il credito è per cortesia.

| File | Originale | Autore | Licenza | Cosa è cambiato |
|---|---|---|---|---|
| `assets/disabilities/sounds/shuffle1.ogg` | `shuffleandbridge.wav` da [Playing Card Sounds](https://opengameart.org/content/playing-card-sounds) | BMacZero | CC0 | Mono 44,1 kHz, silenzio tolto all'inizio e alla fine, OGG Vorbis |
| `assets/disabilities/sounds/shuffle2.ogg` | `shuffle.wav` da [Playing Card Sounds](https://opengameart.org/content/playing-card-sounds) | BMacZero | CC0 | Come sopra |
| `assets/disabilities/sounds/card1.ogg` | `cockatrice/draw.wav` da [Card Game sounds](https://opengameart.org/content/card-game-sounds) | HaelDB | CC0 | Come sopra, +4 dB |
| `assets/disabilities/sounds/card2.ogg` | `contact2.wav` da [Playing Card Sounds](https://opengameart.org/content/playing-card-sounds) | BMacZero | CC0 | Come sopra, +12 dB |

## Le sei disabilità della 1.2.0

Usano i suoni di Minecraft, con un'altra intonazione o un altro volume (in `sounds.json`; i file non sono nel jar):

| Evento | Suoni di Minecraft |
|---|---|
| `bone_crack` (osso che si rompe) | `item/armor/crack_wolf1-4`, `block/bone_block/break1-5` |
| `bone_glass` (scricchiolio delle ossa fragili) | `random/glass1-3` |
| `cast_off` (gesso tolto) | `dig/cloth1-4` |
| `aura` (aura dell'emicrania) | `block/amethyst/resonate1-4`, `note/icechime` |
| `heartbeat` (attacco di panico) | `mob/warden/heartbeat_1-4` |
| `vomit_retch`, `vomit_splash` (cinetosi) | `random/burp`, `block/mud/break1-3`, `mob/slime/big1-4` |
| `mumble` (sonnambulo che parla nel sonno) | `mob/villager/haggle1-3`, `mob/villager/idle1-3` |
| `insulin` (penna d'insulina) | `random/click` |

## Gli altri suoni

Tutti gli altri file di `assets/disabilities/sounds/` sono della 1.0 e della 1.1: sono sintetizzati con script Python, perché quelle versioni sono state fatte prima della regola dei suoni presi da librerie gratuite.
