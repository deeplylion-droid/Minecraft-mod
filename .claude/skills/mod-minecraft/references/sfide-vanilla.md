# Sfide stile vanilla: guida a icone e mondo veloce

L'utente ha registrato un video con Quattro Limiti (la sfida del drago) e poi ha scritto: "molto bella, bella anche l'HUD, con tutto quanto, la riutilizzerai come anche il mondo, un po' per tutte le sfide che facciamo stile vanilla. Se hai il dubbio chiedi."

La regola è questa. Ogni mod nuova che è una **sfida stile vanilla** ha **la guida a icone** e **il mondo veloce**, senza che l'utente lo chieda. Una sfida stile vanilla è "finire il gioco" o "battere il drago" con qualcosa in più: limiti, ruoli, handicap, squadre.

Se non è chiaro che la mod sia una sfida di questo tipo, chiedi con una domanda a opzioni (consigliata: "Sì, guida e mondo"). Chiedi anche se la fine non è il drago o se il percorso cambia molto.

## Cosa sono

- **Guida** (in Quattro Limiti): non ha scritte, è fatta di 11 tappe, una icona di oggetto vanilla ciascuna. Le tappe sono: tronco, piccone di pietra, ferro, ossidiana, mattoni del Nether, bacchetta di Blaze, perla, occhio, cornice del portale, pietra dell'End, testa di drago. Sullo schermo mostra:
  - in alto a sinistra, la strada;
  - l'icona grande della tappa con la barra;
  - in alto al centro, una bussola con la distanza (scende sotto le barre dei boss);
  - nel mondo, colonne di luce sopra i posti giusti.

  A ogni tappa compaiono l'icona grande, il suono del progresso e i coriandoli. Alla morte del drago partono i fuochi d'artificio e il suono `victory`. La guida è uguale per tutta la squadra ed è salvata sull'overworld. Si spegne con la regola `<mod_id>:guide`.
- **Mondo** ("Fino al Drago" in Quattro Limiti, "Natale Veloce" in Babbo Natale): ha lo stesso terreno del mondo normale con lo stesso seme. In più:
  - si nasce in un villaggio, girati verso un portale in rovina fatto di ossidiana vera;
  - il baule del portale ha 10-12 ossidiane e un acciarino;
  - nel Nether, a 24-80 blocchi da dove porta il portale, c'è una fortezza col generatore di Blaze;
  - i Blaze lasciano sempre la bacchetta e gli Enderman sempre la perla;
  - la roccaforte è a 150-260 blocchi dal villaggio, con 6 occhi su 12 già nel portale, e gli occhi lanciati volano lì.

  Il comando ha `mondo` (dove sta ogni cosa) e `vai <villaggio|portale|fortezza|roccaforte|end>`, che serve per le riprese e le prove.

## Quali file copiare

**La via veloce** (mod 26.3): lo script `scripts/porta_guida_e_mondo.py` copia guida e mondo da `mods/soldi` in un'altra mod, con pacchetto, id, testi e tipo di mondo già cambiati, e scrive cosa resta da collegare a mano:
`python3 .claude/skills/mod-minecraft/scripts/porta_guida_e_mondo.py mods/<mod> <pacchetto> <mod_id> <ClassePrincipale> <LOGGER> <id_mondo> "<Nome Mondo>"`. Usato per Disabilità 1.3.0, Elementi e Vincoli (attenzione: lascia in `EnderDragonFightMixin` una chiamata a `economy.Earnings` di Soldi da sostituire con quella della mod). Non tocca i file che ci sono già. Quello che segue serve per capire cosa sono i pezzi, o per una mod diversa.

**Guida**: da `mods/quattro-limiti/`, pacchetto `com.limiti`. È l'unica copia.
- Server:
  - `guide/Step.java`: le tappe, con l'icona e il colore.
  - `guide/Journey.java`: l'attachment sull'overworld, con le tappe fatte e i portali usati.
  - `guide/Guide.java`: ogni secondo conta cosa portano i giocatori e dove sono. Usa `max`, `progress` e `reached` per ogni tappa. `locate` cerca fortezza e roccaforte nei mondi normali. `targets` dà le colonne di luce. `setCurrent` serve al comando `tappa`.
- Rete: i pacchetti `Target`, `GuideState` e `Celebrate` di `net/Net.java`, con la loro registrazione.
- Mixin: `mixin/ServerPlayerAccessor` (`enteredNetherPosition`, cioè dove si entra nel portale).
- Regole e comando:
  - la regola `GUIDE` di `server/ModRules`;
  - il sottocomando `tappa` di `server/LimitiCommand` (con il suo metodo `step`).
- Entrata: chiama `Guide.sendTo(player)` quando un giocatore entra e il suo client ha la mod (in Quattro Limiti lo fa `Chooser`).
- Client:
  - `client/guide/GuideClient.java`;
  - `client/mixin/BossHealthOverlayAccessor`;
  - le righe di `LimitiClient` che registrano i due ricevitori, chiamano `GuideClient.reset()` all'uscita e `GuideClient.tick(mc)` a ogni tick. Agganciano anche l'HUD (`attachElementAfter(VanillaHudElements.BOSS_BAR, id("guide"), GuideClient::hud)` e `attachElementBefore(VanillaHudElements.TITLE_AND_SUBTITLE, id("celebration"), GuideClient::celebration)`) e le colonne (`LevelRenderEvents.COLLECT_SUBMITS.register(GuideClient::submit)`).
- Asset:
  - le texture `textures/gui/compass_arrow.png` e `textures/gui/check.png`;
  - il suono `victory`: il file `sounds/victory.ogg`, la voce in `sounds.json`, `ModSounds.VICTORY` e il sottotitolo nei file lang;
  - il nome della regola nei file lang.

**Mondo**: copialo da `mods/babbo-natale/`, pacchetto `com.natale`. È la copia più recente e ha il comando già separato.
- Codice:
  - `world/FastWorld.java`: fa il piano alla prima partenza, forza le strutture e cambia i drop di Blaze ed Enderman.
  - `world/Plan.java`.
  - `world/WorldCommand.java`: si registra da solo con `init()`.
  - I mixin `ChunkGeneratorMixin`, `PortalRoomMixin` ed `EnderEyeItemMixin`.
- File JSON:
  - `worldgen/world_preset/<nome>.json` e `worldgen/noise_settings/<nome>.json` (le noise settings sono una copia di quelle dell'overworld);
  - `worldgen/structure/ruined_portal.json` e `loot_table/chests/ruined_portal.json`;
  - `data/minecraft/tags/worldgen/world_preset/normal.json`, che fa comparire il mondo tra i tipi di mondo;
  - il nome `generator.<mod_id>.<nome>` nei file lang.
- Da togliere se la sfida non è natalizia:
  - l'albero di Natale con regali e renne (`placeTree`, `buildTree`, `dressTree`, `GIFTS`, `HERD` e il campo `tree` del `Plan`);
  - le caramelle nel baule;
  - il villaggio innevato (tag `natale:snowy_village`).

**Per metterli insieme**: in `Guide`, sostituisci `Challenge.isChallenge(server)` e `Challenge.plan(server)` con quelli del mondo copiato. Le posizioni da usare sono `portal`, `throne` e `portalRoom` del `Plan`.

Nel mondo veloce restano 6 occhi (12 negli altri) e 1 ossidiana per la tappa del Nether (10 negli altri).

In `GuideClient.shown()` e `celebration` togli i controlli di Quattro Limiti (`Me.has(Limit.BLIND)`, `Me.choice().settled()`) e metti quelli della mod nuova.

Se la sfida finisce con un altro boss, cambia la tappa `DRAGON`: icona, `reached` e la colonna sopra il boss. Un drago rivestito, come la Renna Gigante di Babbo Natale, resta il drago vanilla, e la tappa va bene così.

**Un percorso diverso** (dalla 1.1.0 di Quattro Limiti): la guida conosce più percorsi (`guide/Route`: `DRAGON` con le 11 tappe, `WARDEN` con 9). `Guide.route(server)` sceglie il percorso dal tipo di mondo; `Journey` tiene un bit per posizione nel percorso; `GuideState` e `Celebrate` portano il numero del percorso e il client disegna le sue icone (`GuideClient.route()`). Per una sfida con un altro finale (il Warden, il Wither, un raid...) aggiungi le tappe in `Step` (icona, colore, `max`, `progress`, `reached`), un `Route` con il loro ordine e le colonne in `targets`; per il mondo, `world/WardenWorld` mostra come costruire un percorso da codice (scala, campo, breccia) e come scegliere e forzare una struttura vicina.

## Attenzione

- Ogni mod ha il **suo** tipo di mondo, con noise settings che hanno il suo `mod_id`. Il mondo si riconosce dall'id delle noise settings (`isFastGenerator`), così due mod con il mondo veloce nella stessa istanza non si pestano i piedi.
- Il piano si fa una volta sola, alla prima partenza del server in un mondo di quel tipo, e resta salvato sull'overworld (`Plan.ready`).
- In Minecraft Letale (dove a ogni morte si ricomincia in una zona nuova a 6000 blocchi) il piano si rifà **per ogni zona**: `FastWorld.prepare(server, centro, zona, prima)` cerca il villaggio più vicino al centro della zona e mette lì roccaforte, portale e fortezza; il `Plan` ha anche il numero della zona. Ci vogliono un paio di secondi (le strutture vanno in chunk non ancora generati).
- `vai roccaforte` (`standNear`): nelle mod fatte prima di Elementi può mettere il giocatore sul bordo del portale dell'End, a un passo dalla lava. Lo script copia la versione corretta (pavimento pieno, niente lava accanto); se riprendi in mano una di quelle mod, correggila anche lì.
- Per una sfida a ruoli la guida può dire **chi serve** a ogni tappa: guarda `client/guide/GuideClient` di Elementi (simboli e nomi sotto la barra della tappa).
- `getHeight` su un chunk non generato dà il fondo del mondo (y -64): genera il chunk prima.
- `/locate` non trova le strutture forzate; la guida e gli occhi di ender sì.
- Nei mondi normali la guida funziona lo stesso: cerca da sola fortezza e roccaforte quando servono e ricorda i portali usati.
- Prove:
  - `vai <posto>` porta nei posti del piano. Fortezza e roccaforte mettono il giocatore nel posto libero più vicino al generatore di Blaze o al portale; `end` lo mette sulla piattaforma di ossidiana.
  - `tappa <numero|avanti|indietro>` sposta la guida.
