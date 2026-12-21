package com.claudetto.brain;

import com.anthropic.core.JsonValue;
import com.anthropic.models.beta.messages.BetaTool;
import com.claudetto.body.Actions;
import com.claudetto.body.Body;
import com.claudetto.bot.Bots;
import com.claudetto.config.Config;
import com.claudetto.sense.Look;
import com.claudetto.sense.Places;
import com.claudetto.sense.Senses;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The tools Claude can call to act in the game, and what each does (run on the server thread). */
final class Tools {
    private Tools() {}

    /** A tool's answer: the text for Claude and whether it is an error. */
    record Answer(String text, boolean error) {
        static Answer ok(String t) {
            return new Answer(t, false);
        }

        static Answer no(String t) {
            return new Answer(t, true);
        }
    }

    private static final List<BetaTool> ALL = build();

    static List<BetaTool> all() {
        return ALL;
    }

    private static List<BetaTool> build() {
        List<BetaTool> t = new ArrayList<>();
        t.add(tool("parla", "Dici qualcosa agli altri, in chat e a voce (se c'è la chat vocale). Frasi corte, come in chiamata tra amici. "
                        + "È l'unico modo per farti sentire.",
                props("testo", str("Quello che dici (una o due frasi corte)."),
                        "solo_chat", bool("true per scrivere in chat senza parlare a voce.")), "testo"));
        t.add(tool("segui", "Stai vicino a un giocatore e lo segui finché non fai altro.",
                props("giocatore", str("Il nome del giocatore (basta una parte del nome)."),
                        "distanza", num("A quanti blocchi da lui (da 2 a 8, di solito 3).")), "giocatore"));
        t.add(tool("vai", "Cammini fino a un giocatore o a delle coordinate.",
                props("giocatore", str("Il nome del giocatore da raggiungere (oppure usa x, y, z)."),
                        "x", num("Coordinata x."), "y", num("Coordinata y."), "z", num("Coordinata z."))));
        t.add(tool("raccogli", "Tagli alberi o scavi blocchi di un tipo, come un giocatore (con l'attrezzo migliore che hai), e raccogli quello che cade.",
                props("cosa", str("Un id di Minecraft (oak_log, stone, iron_ore...) o una parola: legno, pietra, carbone, ferro, rame, oro, diamanti, terra, sabbia, ghiaia..."),
                        "quanti", num("Quanti blocchi (da 1 a 64).")), "cosa"));
        t.add(tool("combatti", "Combatti: contro i mostri vicini, contro un tipo di creatura (cow, pig, zombie...) o, per scherzo, contro un giocatore (pochi colpi).",
                props("chi", str("mostri, una creatura (id come zombie, cow, o il nome italiano: maiale, scheletro...) o il nome di un giocatore."),
                        "quanti", num("Quanti ucciderne (o, contro un giocatore, quanti colpi: al massimo 5).")), "chi"));
        t.add(tool("costruisci", "Costruisci una forma semplice con i blocchi che hai: pilastro (sotto di te, per salire), muro (davanti), ponte (davanti, sul vuoto o sull'acqua), scala (davanti, in salita), casetta (5x5 con la porta e il tetto, davanti a te).",
                props("forma", str("pilastro, muro, ponte, scala o casetta."),
                        "misura", num("Altezza del pilastro, lunghezza del muro, del ponte o della scala."),
                        "blocco", str("Il blocco da usare (id, es. cobblestone, oak_planks) o vuoto per quelli che hai.")), "forma"));
        t.add(tool("crafta", "Crafti un oggetto con quello che hai nell'inventario (le ricette che non stanno in 2x2 vogliono un banco da lavoro vicino: se ne hai uno lo metti giù da solo).",
                props("oggetto", str("L'id dell'oggetto (oak_planks, stick, crafting_table, wooden_pickaxe, stone_sword, torch, furnace...)."),
                        "quanti", num("Quanti ne vuoi.")), "oggetto"));
        t.add(tool("mangia", "Mangi il cibo migliore che hai (o quello che dici).",
                props("cibo", str("L'id del cibo, o vuoto."))));
        t.add(tool("dai", "Vai da un giocatore e gli lanci degli oggetti del tuo inventario.",
                props("giocatore", str("Il nome del giocatore."), "oggetto", str("L'id dell'oggetto (vedi l'inventario)."),
                        "quanti", num("Quanti.")), "giocatore", "oggetto"));
        t.add(tool("gesto", "Fai un gesto col corpo: salta, accovacciati (su e giù, il saluto di Minecraft), gira, saluta (agiti il braccio), si (annuisci), no (scuoti la testa), balla, guarda_su, inchino.",
                props("tipo", str("salta, accovacciati, gira, saluta, si, no, balla, guarda_su, inchino."),
                        "verso", str("Il giocatore a cui lo fai (facoltativo).")), "tipo"));
        t.add(tool("raccatta", "Raccogli gli oggetti per terra intorno a te.", props()));
        t.add(tool("tieni", "Prendi in mano un oggetto del tuo inventario (per mostrarlo o usarlo).",
                props("oggetto", str("L'id dell'oggetto.")), "oggetto"));
        t.add(tool("fermati", "Smetti di fare quello che stai facendo e resta lì.", props()));
        t.add(tool("guarda_intorno", "Guardi meglio intorno a te: blocchi notevoli fino a 24 blocchi e tutto l'inventario.", props()));
        t.add(tool("ricorda", "Scrivi una cosa da ricordare anche nelle prossime partite (una battuta, una promessa, una cosa su un amico).",
                props("nota", str("La cosa da ricordare, in una riga.")), "nota"));
        t.add(tool("mostri", "Senti i mostri fino a 48 blocchi da te e dagli altri, anche dietro i muri e sotto terra: quanti, quali, dove "
                + "(rispetto a chi), chi stanno puntando, i creeper vicini a qualcuno.", props()));
        t.add(tool("tempo", "Che ora è nel gioco, quanti minuti veri mancano alla notte o al giorno, se si può dormire, la luna, "
                + "il meteo che arriva (pioggia, temporale) e chi non dorme da troppo (i fantasmi).", props()));
        t.add(tool("cerca", "Trovi un posto vicino: villaggio, portale in rovina, tempio, avamposto, relitto, iglù, capanna della strega, "
                        + "miniera, dungeon (i generatori di mostri sotto terra, con il mostro che fanno), camere della prova, rovine, città antica, "
                        + "fortezza o bastione (nel Nether), città dell'End, un bioma (deserto, giungla, funghi, neve, ciliegi...), la casa (il "
                        + "letto) di qualcuno, dove qualcuno è morto, il punto di partenza, i chunk degli slime. Ti dice distanza, direzione e "
                        + "coordinate; poi con \"portaci\" li porti lì. La roccaforte e i tesori sepolti no: quelli si trovano giocando.",
                props("cosa", str("Cosa cercare, in parole (es. villaggio, dungeon, miniera, deserto, casa, dove sono morto, slime)."),
                        "giocatore", str("Per casa e morte: di chi (facoltativo; vuoto = tutti).")), "cosa"));
        t.add(tool("portaci", "Porti gli altri in un posto (l'ultimo trovato con \"cerca\", un'altra cosa da cercare, o delle coordinate): "
                        + "cammini davanti e li aspetti se restano indietro; se il posto è sotto terra (un dungeon, una miniera) scavi una scala "
                        + "sicura fino lì (ti serve un piccone) e metti le torce se ne hai.",
                props("cosa", str("Cosa (es. dungeon, villaggio): vuoto = l'ultimo posto trovato con cerca."),
                        "x", num("Coordinata x (se non usi cosa)."), "y", num("Coordinata y."), "z", num("Coordinata z."),
                        "scava", bool("false per non scavare (solo camminare). Di solito true."),
                        "aspetta", bool("false per non aspettare chi resta indietro. Di solito true."))));
        // The general tools (1.0.4): to understand the game and do what nobody wrote a task for
        t.add(tool("osserva", "Guardi una zona da vicino, strato per strato: una mappa dei blocchi con le coordinate vere (righe = z da nord a sud, "
                        + "colonne = x da ovest a est), con la legenda, le cose particolari (bauli, porte, raccolti, letti, cartelli) e chi c'è. "
                        + "Usala prima di costruire, scavare o fare qualcosa di preciso.",
                props("x", num("Centro della zona (vuoto = dove sei tu)."), "y", num("Centro: y."), "z", num("Centro: z."),
                        "raggio", num("Quanti blocchi intorno al centro, da 1 a 8 (di solito 5)."),
                        "sotto", num("Quanti strati sotto il centro (0-8, di solito 1)."), "sopra", num("Quanti strati sopra il centro (0-8, di solito 3)."))));
        t.add(tool("blocco", "Guardi un blocco preciso: cos'è, il suo stato (aperto, acceso, maturo, verso...), cosa c'è dentro (bauli, barili, fornaci), "
                        + "cosa c'è scritto (cartelli), con che attrezzo si rompe, se lo raggiungi e lo vedi.",
                props("x", num("x"), "y", num("y"), "z", num("z")), "x", "y", "z"));
        t.add(tool("trova", "Cerchi i blocchi di un tipo intorno a te (fino a 48 blocchi) e ti dico i più vicini con le coordinate: un id (chest, "
                        + "crafting_table, iron_ore, oak_log, wheat...), un #tag (#minecraft:beds) o una parola (legno, pietra, ferro, baule, letto, fornace, "
                        + "acqua, lava, porta, generatore...). I minerali preziosi (diamanti, smeraldi, detriti antichi) solo se si vedono: niente raggi X.",
                props("cosa", str("Cosa cercare."), "raggio", num("Fino a quanti blocchi (4-48, di solito 32)."), "quanti", num("Quanti risultati (1-12).")), "cosa"));
        t.add(tool("creature", "Guardi le creature, i giocatori e gli oggetti per terra intorno (fino a 32 blocchi): tipo, nome, vita, coordinate, cosa "
                        + "tengono in mano, se sono cuccioli, addomesticati e di chi, chi puntano; dei villager il mestiere e le offerte numerate (per \"commercia\").",
                props("raggio", num("Fino a quanti blocchi (2-32, di solito 16)."), "tipo", str("Solo un tipo o un nome (cow, villager, Mario...), facoltativo."))));
        t.add(tool("oggetto", "Cosa sai di un oggetto (anche delle mod del server): a cosa serve (cibo, danno, armatura, durata, descrizione), come si fa con le "
                        + "ricette vere di questo mondo (banco da lavoro, fornace, tagliapietre, forgia) e per cosa serve come ingrediente. Vuoto = quello che hai in mano.",
                props("oggetto", str("L'id dell'oggetto (iron_pickaxe, bread, naufraghi:coconut...) o il suo nome."))));
        t.add(tool("rompi", "Rompi un blocco preciso (x y z) con l'attrezzo migliore che hai, come un giocatore, e raccogli quello che cade. Ti avvicini da solo; "
                        + "se c'è qualcosa in mezzo te lo dico (rompi prima quello).",
                props("x", num("x"), "y", num("y"), "z", num("z"), "raccogli", bool("false per non raccogliere quello che cade. Di solito true.")), "x", "y", "z"));
        t.add(tool("piazza", "Metti un blocco (o una torcia, un letto, un baule, un secchio d'acqua...) del tuo inventario in un punto preciso (x y z), "
                        + "appoggiato a un blocco vicino, come un giocatore.",
                props("x", num("x"), "y", num("y"), "z", num("z"), "oggetto", str("L'id di quello che metti (cobblestone, oak_planks, torch, white_bed...)."),
                        "appoggio", str("A quale blocco vicino appoggiarlo: sotto, sopra, nord, sud, est, ovest (vuoto = lo scelgo io; per una torcia sul muro, il muro)."),
                        "verso", str("Da che parte guardi mentre lo metti, per scale, porte, letti, bauli: nord, sud, est, ovest (facoltativo).")), "x", "y", "z", "oggetto"));
        t.add(tool("usa", "Usi un blocco (x y z) come il tasto destro, a mano vuota o con un oggetto: apri e chiudi porte e botole, premi pulsanti, giri le leve, "
                        + "dormi nel letto, accendi con l'acciarino (anche il portale del Nether), zappi la terra, semini, metti la farina d'ossa, riempi o svuoti "
                        + "un secchio, metti un disco... Per bauli e fornaci usa \"contenitore\".",
                props("x", num("x"), "y", num("y"), "z", num("z"), "oggetto", str("Cosa tieni in mano per usarlo (vuoto = mano vuota)."),
                        "faccia", str("Quale faccia del blocco: sopra, sotto, nord, sud, est, ovest (vuoto = quella verso di te)."),
                        "accovacciato", bool("true per farlo da accovacciato (Maiusc + tasto destro), se serve.")), "x", "y", "z"));
        t.add(tool("contenitore", "Apri un baule, barile, cassa, fornace, affumicatore, altoforno, tramoggia... (x y z) e guardi, prendi o metti. Nella fornace "
                        + "quello da cuocere va sopra e il combustibile sotto da solo; quando prendi, prima esce quello già pronto.",
                props("x", num("x"), "y", num("y"), "z", num("z"), "azione", str("guarda, prendi o metti."),
                        "oggetto", str("Cosa prendere o mettere (id), o tutto (vuoto = tutto; mettendo tutto tieni attrezzi, armi, armatura e cibo)."),
                        "quanti", num("Quanti (vuoto = tutti)."), "combustibile", bool("Nella fornace: true per metterlo come combustibile.")), "x", "y", "z"));
        t.add(tool("interagisci", "Usi la mano (vuota o con un oggetto) su una creatura vicina, come il tasto destro: dai da mangiare agli animali (due "
                        + "innamorati fanno un cucciolo), tosi le pecore, mungi le mucche (con il secchio), leghi col guinzaglio, metti la sella, dai un nome "
                        + "(cartellino), addomestichi (lupi con le ossa, gatti col pesce)...",
                props("chi", str("La creatura: tipo (cow, sheep, wolf...), nome, o un giocatore."), "oggetto", str("Cosa tieni in mano (facoltativo)."),
                        "accovacciato", bool("true per farlo da accovacciato (Maiusc + tasto destro), se serve.")), "chi"));
        t.add(tool("colpisci", "Colpisci una creatura o una cosa (anche le cose delle mod che si smontano o si usano colpendole) qualche volta, come il "
                        + "tasto sinistro: non è un combattimento fino alla fine (per quello c'è \"combatti\"). Ti avvicini da solo; tra un colpo e l'altro "
                        + "il braccio si ricarica (un supporto per armature si rompe con 2 colpi: quelli li do di fila, veloci).",
                props("chi", str("Chi o cosa: tipo (pig, armor_stand...), nome, o un giocatore."), "volte", num("Quanti colpi (1-10, di solito 1)."),
                        "oggetto", str("Con cosa in mano (facoltativo: vuoto = quello che hai)."),
                        "accovacciato", bool("true per colpire da accovacciato, se serve.")), "chi"));
        t.add(tool("usa_oggetto", "Usi l'oggetto in aria, come il tasto destro senza mirare un blocco: lanci (perle di ender, palle di neve, uova, "
                        + "pozioni da lancio), tiri con l'arco o il tridente (lo tieni premuto e lo lasci), bevi una pozione, mangi un cibo preciso, suoni un "
                        + "corno, guardi col cannocchiale, usi gli oggetti delle mod (telefoni, fischietti...). Puoi girarti prima verso una creatura o un punto.",
                props("oggetto", str("Cosa usare (id); vuoto = quello che hai in mano."),
                        "verso", str("Verso chi girarti prima: tipo di creatura, nome o giocatore (facoltativo)."),
                        "x", num("Oppure verso un punto: x."), "y", num("y"), "z", num("z"),
                        "secondi", num("Quanto tenerlo premuto (0-20; vuoto = quanto serve: l'arco carico, il cibo finito)."),
                        "accovacciato", bool("true per usarlo da accovacciato, se serve."))));
        t.add(tool("commercia", "Compri da un villager (o dal mercante) una delle sue offerte: paghi con quello che hai (di solito smeraldi). Le offerte "
                        + "numerate le vedi con \"creature\" vicino a lui.",
                props("chi", str("Chi: villager, wandering_trader o il suo nome (vuoto = il villager più vicino)."), "offerta", num("Il numero dell'offerta."),
                        "volte", num("Quante volte (1-12).")), "offerta"));
        t.add(tool("getta", "Butti per terra degli oggetti del tuo inventario, davanti a te o su un punto preciso (x y z): per lasciarli a qualcuno, per "
                        + "liberare l'inventario o per i crafting delle mod che si fanno buttando le cose in un mucchio.",
                props("oggetto", str("Cosa buttare (id)."), "quanti", num("Quanti."), "x", num("Dove (facoltativo)."), "y", num("y"), "z", num("z")), "oggetto"));
        t.add(tool("aspetta", "Aspetti qualche secondo senza fare niente: la fornace che cuoce, la notte che passa, gli altri che arrivano.",
                props("secondi", num("Quanti secondi (1-120).")), "secondi"));
        t.add(tool("progetto", "Costruisci quello che disegni tu, con i blocchi che hai: dai l'angolo in basso a nord-ovest (x y z) e gli strati dal basso in "
                        + "alto. Ogni strato è una lista di righe da nord a sud; ogni carattere di una riga è un blocco da ovest a est. La legenda dice che "
                        + "blocco è ogni carattere; '.' o lo spazio = lascia com'è, '_' = svuota (scava). Guarda prima la zona con \"osserva\": il terreno "
                        + "non è sempre piatto. Al massimo 1024 blocchi, 32x32, 24 strati; se mancano blocchi te lo dico prima di cominciare.",
                props("nome", str("Come si chiama (la torre, il recinto, la casa di Mario...)."),
                        "x", num("Angolo nord-ovest in basso: x (la x più piccola)."), "y", num("y dello strato più basso."), "z", num("z più piccola (il lato nord)."),
                        "strati", Map.of("type", "array", "description", "Gli strati dal basso in alto: ogni strato è una lista di righe (stringhe) da nord a sud.",
                                "items", Map.of("type", "array", "items", Map.of("type", "string"))),
                        "legenda", Map.of("type", "object", "description", "Carattere -> id del blocco, es. {\"#\": \"cobblestone\", \"W\": \"oak_planks\", \"G\": \"glass\"}.",
                                "additionalProperties", Map.of("type", "string"))),
                "x", "y", "z", "strati", "legenda"));
        return t;
    }

    static Answer run(MinecraftServer server, ServerPlayer bot, String name, Map<?, ?> in) {
        Body body = Bots.body();
        if (body == null) return Answer.no("Non sei in gioco.");
        try {
            return switch (name) {
                case "parla" -> {
                    String text = s(in, "testo");
                    if (text.isBlank()) yield Answer.no("Il testo è vuoto.");
                    Brain.speak(server, bot, text, !b(in, "solo_chat"));
                    yield Answer.ok("Detto.");
                }
                case "segui" -> start(body, Actions.follow(bot, s(in, "giocatore"), clamp(n(in, "distanza", 3), 2, 8)));
                case "vai" -> {
                    if (!s(in, "giocatore").isBlank()) yield start(body, Actions.goToPlayer(bot, s(in, "giocatore")));
                    if (!in.containsKey("x") || !in.containsKey("z")) yield Answer.no("Dammi un giocatore oppure x, y e z.");
                    int y = in.containsKey("y") ? (int) n(in, "y", bot.getY()) : bot.blockPosition().getY();
                    yield start(body, Actions.goTo(bot, (int) Math.floor(n(in, "x", 0)), y, (int) Math.floor(n(in, "z", 0))));
                }
                case "raccogli" -> start(body, Actions.gather(bot, s(in, "cosa"), (int) clamp(n(in, "quanti", 8), 1, 64)));
                case "combatti" -> start(body, Actions.fight(bot, s(in, "chi"), (int) clamp(n(in, "quanti", 0), 0, 20)));
                case "costruisci" -> start(body, Actions.build(bot, s(in, "forma"), (int) clamp(n(in, "misura", 0), 0, 24), s(in, "blocco")));
                case "crafta" -> start(body, Actions.craft(bot, s(in, "oggetto"), (int) clamp(n(in, "quanti", 1), 1, 64)));
                case "mangia" -> start(body, Actions.eat(bot, s(in, "cibo")));
                case "dai" -> start(body, Actions.give(bot, s(in, "giocatore"), s(in, "oggetto"), (int) clamp(n(in, "quanti", 1), 1, 64), startedInThisAnswer));
                case "gesto" -> start(body, Actions.emote(bot, s(in, "tipo"), s(in, "verso")));
                case "raccatta" -> start(body, Actions.collect(bot));
                case "tieni" -> Answer.ok(Actions.hold(bot, s(in, "oggetto")));
                case "fermati" -> {
                    body.stop();
                    if (bot.isPassenger()) bot.stopRiding();
                    yield Answer.ok("Ti sei fermato.");
                }
                case "guarda_intorno" -> Answer.ok("Inventario completo: " + GameState.inventory(bot, 60) + "\nBlocchi fino a 24 blocchi: "
                        + GameState.notableBlocks((ServerLevel) bot.level(), bot, 24));
                case "mostri" -> Answer.ok(Senses.monsters(bot));
                case "tempo" -> Answer.ok(Senses.time(bot));
                case "cerca" -> {
                    if (s(in, "cosa").isBlank()) yield Answer.no("Dimmi cosa cercare.");
                    ServerPlayer of = s(in, "giocatore").isBlank() ? null : Actions.player(bot, s(in, "giocatore"));
                    Places.Found f = Places.find(bot, s(in, "cosa"), of);
                    yield Answer.ok(f.text());
                }
                case "portaci" -> {
                    boolean dig = !in.containsKey("scava") || b(in, "scava");
                    boolean wait = !in.containsKey("aspetta") || b(in, "aspetta");
                    if (in.containsKey("x") && in.containsKey("z")) {
                        int y = in.containsKey("y") ? (int) Math.floor(n(in, "y", bot.getY())) : bot.blockPosition().getY();
                        BlockPos at = new BlockPos((int) Math.floor(n(in, "x", 0)), y, (int) Math.floor(n(in, "z", 0)));
                        String what = s(in, "cosa").isBlank() ? at.getX() + " " + at.getY() + " " + at.getZ() : s(in, "cosa");
                        yield start(body, Actions.lead(bot, at, what, dig, wait));
                    }
                    Places.Found f = null;
                    if (!s(in, "cosa").isBlank()) {
                        Places.Found last = Places.last((ServerLevel) bot.level());
                        // The same thing as the last search: no need to look again
                        f = last != null && last.label().toLowerCase(java.util.Locale.ROOT).contains(s(in, "cosa").toLowerCase(java.util.Locale.ROOT))
                                ? last : Places.find(bot, s(in, "cosa"), null);
                        if (f.pos() == null) yield Answer.no(f.text());
                    } else {
                        f = Places.last((ServerLevel) bot.level());
                        if (f == null) yield Answer.no("Non ho ancora trovato niente: prima usa \"cerca\" (o dammi cosa o x, y, z).");
                    }
                    yield start(body, Actions.lead(bot, f.pos(), f.label(), dig, wait));
                }
                case "osserva" -> {
                    BlockPos at = in.containsKey("x") && in.containsKey("z") ? pos(in, bot) : null;
                    yield Answer.ok(Look.area(bot, at, (int) clamp(n(in, "raggio", 5), 1, 8), (int) clamp(n(in, "sotto", 1), 0, 8),
                            (int) clamp(n(in, "sopra", 3), 0, 8)));
                }
                case "blocco" -> {
                    if (!in.containsKey("x") || !in.containsKey("y") || !in.containsKey("z")) yield Answer.no("Dammi x, y e z.");
                    yield Answer.ok(Look.block(bot, pos(in, bot)));
                }
                case "trova" -> {
                    if (s(in, "cosa").isBlank()) yield Answer.no("Dimmi cosa cercare.");
                    yield Answer.ok(Look.find(bot, s(in, "cosa"), (int) clamp(n(in, "raggio", 32), 4, 48), (int) clamp(n(in, "quanti", 5), 1, 12)));
                }
                case "creature" -> Answer.ok(Look.creatures(bot, (int) clamp(n(in, "raggio", 16), 2, 32), s(in, "tipo")));
                case "oggetto" -> Answer.ok(Look.item(bot, s(in, "oggetto")));
                case "rompi" -> {
                    if (!in.containsKey("x") || !in.containsKey("y") || !in.containsKey("z")) yield Answer.no("Dammi x, y e z.");
                    yield start(body, Actions.breakAt(bot, pos(in, bot), !in.containsKey("raccogli") || b(in, "raccogli")));
                }
                case "piazza" -> {
                    if (!in.containsKey("x") || !in.containsKey("y") || !in.containsKey("z")) yield Answer.no("Dammi x, y e z.");
                    yield start(body, Actions.placeAt(bot, pos(in, bot), s(in, "oggetto"), s(in, "appoggio"), s(in, "verso")));
                }
                case "usa" -> {
                    if (!in.containsKey("x") || !in.containsKey("y") || !in.containsKey("z")) yield Answer.no("Dammi x, y e z.");
                    yield start(body, Actions.useAt(bot, pos(in, bot), s(in, "oggetto"), s(in, "faccia"), b(in, "accovacciato")));
                }
                case "contenitore" -> {
                    if (!in.containsKey("x") || !in.containsKey("y") || !in.containsKey("z")) yield Answer.no("Dammi x, y e z.");
                    yield start(body, Actions.containerAt(bot, pos(in, bot), s(in, "azione"), s(in, "oggetto"), (int) clamp(n(in, "quanti", 0), 0, 64 * 36),
                            b(in, "combustibile")));
                }
                case "interagisci" -> start(body, Actions.interactWith(bot, s(in, "chi"), s(in, "oggetto"), b(in, "accovacciato")));
                case "colpisci" -> start(body, Actions.hitEntity(bot, s(in, "chi"), s(in, "oggetto"), (int) clamp(n(in, "volte", 1), 1, 10), b(in, "accovacciato")));
                case "usa_oggetto" -> {
                    net.minecraft.world.phys.Vec3 point = in.containsKey("x") && in.containsKey("z")
                            ? new net.minecraft.world.phys.Vec3(n(in, "x", bot.getX()) + 0.5, in.containsKey("y") ? n(in, "y", 0) + 0.5 : bot.getEyeY(),
                                    n(in, "z", bot.getZ()) + 0.5) : null;
                    yield start(body, Actions.useItem(bot, s(in, "oggetto"), s(in, "verso"), point, clamp(n(in, "secondi", 0), 0, 20), b(in, "accovacciato")));
                }
                case "commercia" -> start(body, Actions.tradeWith(bot, s(in, "chi"), (int) n(in, "offerta", 0), (int) clamp(n(in, "volte", 1), 1, 12)));
                case "getta" -> start(body, Actions.throwItems(bot, s(in, "oggetto"), (int) clamp(n(in, "quanti", 1), 1, 64 * 36),
                        in.containsKey("x") && in.containsKey("z") ? pos(in, bot) : null));
                case "aspetta" -> start(body, Actions.waitFor((int) clamp(n(in, "secondi", 5), 1, 120)));
                case "progetto" -> {
                    if (!in.containsKey("x") || !in.containsKey("y") || !in.containsKey("z")) yield Answer.no("Dammi x, y e z dell'angolo nord-ovest in basso.");
                    List<List<String>> layers = layers(in.get("strati"));
                    Map<String, String> legend = new LinkedHashMap<>();
                    if (in.get("legenda") instanceof Map<?, ?> m) m.forEach((k, v) -> legend.put(String.valueOf(k), String.valueOf(v)));
                    yield start(body, Actions.blueprint(bot, pos(in, bot), layers, legend, s(in, "nome")));
                }
                case "ricorda" -> {
                    String note = s(in, "nota").replace('\n', ' ').trim();
                    if (note.isEmpty()) yield Answer.no("La nota è vuota.");
                    Memory.note(note);
                    yield Answer.ok("Me lo ricorderò.");
                }
                default -> Answer.no("Non esiste lo strumento " + name + ".");
            };
        } catch (RuntimeException | LinkageError e) {
            // LinkageError too: a class that fails to load must not take the whole server down
            com.claudetto.Claudetto.LOG.warn("Tool {} failed", name, e);
            return Answer.no("Non ci sono riuscito (errore: " + e.getClass().getSimpleName() + ").");
        }
    }

    /** Tools whose answer Claude has to read before saying anything: the next thought comes at once. */
    static final java.util.Set<String> LOOK = java.util.Set.of("guarda_intorno", "mostri", "tempo", "cerca", "osserva", "blocco", "trova", "creature", "oggetto");

    /** x, y, z of the input as a block (y defaults to where he stands). */
    private static BlockPos pos(Map<?, ?> in, ServerPlayer bot) {
        int y = in.containsKey("y") ? (int) Math.floor(n(in, "y", bot.getY())) : bot.blockPosition().getY();
        return new BlockPos((int) Math.floor(n(in, "x", bot.getX())), y, (int) Math.floor(n(in, "z", bot.getZ())));
    }

    /** The layers of a drawing: a list of lists of rows, or a list of strings with the rows on separate lines. */
    private static List<List<String>> layers(Object v) {
        List<List<String>> out = new ArrayList<>();
        if (v instanceof String str) {
            for (String block : str.split("\\n\\s*\\n")) out.add(List.of(block.split("\\n")));
            return out;
        }
        if (!(v instanceof List<?> list)) return out;
        for (Object layer : list) {
            if (layer instanceof List<?> rows) {
                List<String> r = new ArrayList<>();
                for (Object row : rows) r.add(String.valueOf(row));
                out.add(r);
            } else if (layer != null) {
                out.add(List.of(String.valueOf(layer).split("\\n")));
            }
        }
        return out;
    }

    /** Whether a task was already started in this answer: the next ones wait for it (craft, then give). */
    private static boolean startedInThisAnswer;

    /** Called before the tools of one answer of the brain are run (on the server thread). */
    static void beginAnswer() {
        startedInThisAnswer = false;
    }

    private static Answer start(Body body, Actions.Result r) {
        if (r.task() == null) return Answer.no(r.message());
        if (startedInThisAnswer) {
            body.then(r.task());
            return Answer.ok("Ok: " + r.message() + ", dopo il compito di prima. Quando finisci te lo dico negli eventi.");
        }
        startedInThisAnswer = true;
        body.start(r.task());
        return Answer.ok("Ok: " + r.message() + ". Quando finisci te lo dico negli eventi.");
    }

    // ---- reading the input

    static String s(Map<?, ?> in, String key) {
        Object v = in.get(key);
        return v == null ? "" : String.valueOf(v).trim();
    }

    static double n(Map<?, ?> in, String key, double fallback) {
        Object v = in.get(key);
        if (v instanceof Number num) return num.doubleValue();
        if (v instanceof String str) {
            try {
                return Double.parseDouble(str.trim().replace(',', '.'));
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    static boolean b(Map<?, ?> in, String key) {
        Object v = in.get(key);
        return v instanceof Boolean bool ? bool : v != null && "true".equalsIgnoreCase(String.valueOf(v));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ---- building the schemas

    private static BetaTool tool(String name, String description, Map<String, Object> properties, String... required) {
        BetaTool.InputSchema.Properties.Builder p = BetaTool.InputSchema.Properties.builder();
        for (Map.Entry<String, Object> e : properties.entrySet()) p.putAdditionalProperty(e.getKey(), JsonValue.from(e.getValue()));
        BetaTool.InputSchema.Builder schema = BetaTool.InputSchema.builder().properties(p.build());
        for (String r : required) schema.addRequired(r);
        return BetaTool.builder().name(name).description(description).inputSchema(schema.build()).build();
    }

    private static Map<String, Object> props(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    private static Map<String, Object> str(String description) {
        return Map.of("type", "string", "description", description);
    }

    private static Map<String, Object> num(String description) {
        return Map.of("type", "number", "description", description);
    }

    private static Map<String, Object> bool(String description) {
        return Map.of("type", "boolean", "description", description);
    }

    /** Today's date for the memory notes. */
    static String today() {
        return LocalDate.now().toString();
    }

    @SuppressWarnings("unused")
    private static Config config() {
        return Config.get();
    }
}
