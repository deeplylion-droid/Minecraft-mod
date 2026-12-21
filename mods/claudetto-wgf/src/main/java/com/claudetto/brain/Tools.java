package com.claudetto.brain;

import com.anthropic.core.JsonValue;
import com.anthropic.models.beta.messages.BetaTool;
import com.claudetto.body.Actions;
import com.claudetto.body.Body;
import com.claudetto.bot.Bots;
import com.claudetto.config.Config;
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
                    yield Answer.ok("Ti sei fermato.");
                }
                case "guarda_intorno" -> Answer.ok("Inventario completo: " + GameState.inventory(bot, 60) + "\nBlocchi fino a 24 blocchi: "
                        + GameState.notableBlocks((ServerLevel) bot.level(), bot, 24));
                case "ricorda" -> {
                    String note = s(in, "nota").replace('\n', ' ').trim();
                    if (note.isEmpty()) yield Answer.no("La nota è vuota.");
                    Memory.note(note);
                    yield Answer.ok("Me lo ricorderò.");
                }
                default -> Answer.no("Non esiste lo strumento " + name + ".");
            };
        } catch (RuntimeException e) {
            com.claudetto.Claudetto.LOG.warn("Tool {} failed", name, e);
            return Answer.no("Non ci sono riuscito (errore: " + e.getClass().getSimpleName() + ").");
        }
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
