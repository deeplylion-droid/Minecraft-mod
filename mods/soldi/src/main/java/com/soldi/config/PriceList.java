package com.soldi.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.soldi.Soldi;
import com.soldi.game.Match;
import com.soldi.net.Net;
import com.soldi.server.Remote;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The price list, {@code config/soldi/listino.json}: what everything costs, what is earned, what the counter
 * pays and the events of the remote. Written the first time from the jar (with its notes), read again by itself
 * when it changes. A mistake never stops the game: the value of the jar's file is used and the director is told.
 */
public final class PriceList {
    // the match
    public int startAmount = 100;
    public boolean latePlay = true;
    public int offlineMinutes = 10;
    public boolean freshAdvancements = true;
    public boolean counterAtStart = true;
    public boolean dropItems = true;
    public int nearlyBroke = 10;
    // expenses
    public int eat = 2;
    public int sleep = 5;
    public int craft = 1;
    public boolean craftEach;
    public int netherPortal = 10;
    public int endPortal = 20;
    public int respawn = 15;
    private Prices foods = Prices.EMPTY;
    private Prices crafts = Prices.EMPTY;
    // the tax
    public double taxMinutes = 5;
    public int taxAmount = 5;
    public int taxGrowth = 1;
    public double taxPercent;
    // earnings
    public int advTask = 5;
    public int advGoal = 15;
    public int advChallenge = 30;
    public int otherMonsters = 2;
    public int animals;
    private Map<EntityType<?>, Integer> mobs = Map.of();
    private Prices sale = Prices.EMPTY;
    // events
    public List<EventSpec> events = List.of();
    public double autoMinutes;

    /** What was wrong in the file, in Italian. */
    public final List<String> problems = new ArrayList<>();

    private static final String JAR_FILE = "/soldi/listino.json";
    private static PriceList current = new PriceList();
    private static long stamp = -1;
    private static int checkTimer;

    private PriceList() {
    }

    public static PriceList get() {
        return current;
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> load(server));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++checkTimer >= 60) {
                checkTimer = 0;
                if (changed()) {
                    load(server);
                    Net.sendAll(server, Net.Prices.of(current));
                    Match.syncSoon();
                    Remote.tell(server, current.problems, true);
                }
            }
        });
    }

    // ------------------------------------------------------------------ the prices

    /** An ordered list of prices by item or by tag: the item's own price wins over its groups'. */
    private record Prices(Map<Item, Double> items, Map<TagKey<Item>, Double> tags) {
        static final Prices EMPTY = new Prices(Map.of(), Map.of());

        double of(ItemStack stack, double other) {
            Double own = this.items.get(stack.getItem());
            if (own != null) {
                return own;
            }
            for (Map.Entry<TagKey<Item>, Double> e : this.tags.entrySet()) {
                if (stack.is(e.getKey())) {
                    return e.getValue();
                }
            }
            return other;
        }

        /** Every item that has a price of its own or through a group. */
        Map<Item, Double> flat() {
            Map<Item, Double> out = new LinkedHashMap<>();
            for (Item item : BuiltInRegistries.ITEM) {
                double p = this.of(new ItemStack(item), -1.0);
                if (p >= 0.0) {
                    out.put(item, p);
                }
            }
            return out;
        }
    }

    /** What the counter pays for one piece, without the running event (0 = it does not buy it). */
    public double salePrice(ItemStack stack) {
        return stack.isEmpty() ? 0.0 : this.sale.of(stack, 0.0);
    }

    public int foodPrice(ItemStack stack) {
        return (int) this.foods.of(stack, this.eat);
    }

    public int craftPrice(ItemStack stack) {
        return (int) this.crafts.of(stack, this.craft);
    }

    /** What killing {@code victim} pays. */
    public int bounty(LivingEntity victim) {
        Integer own = this.mobs.get(victim.getType());
        if (own != null) {
            return own;
        }
        if (victim instanceof Enemy || victim.getType().getCategory() == MobCategory.MONSTER) {
            return this.otherMonsters;
        }
        return victim.getType().getCategory() == MobCategory.MISC ? 0 : this.animals;
    }

    public Map<Item, Double> allSales() {
        return this.sale.flat();
    }

    public Map<Item, Double> allFoods() {
        return this.foods.flat();
    }

    public Map<Item, Double> allCrafts() {
        return this.crafts.flat();
    }

    public @Nullable EventSpec event(String id) {
        for (EventSpec e : this.events) {
            if (e.id().equalsIgnoreCase(id)) {
                return e;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ the file

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("soldi").resolve("listino.json");
    }

    private static boolean changed() {
        Path path = file();
        try {
            return Files.exists(path) && Files.getLastModifiedTime(path).toMillis() != stamp;
        } catch (IOException e) {
            return false;
        }
    }

    private static String jarText() {
        try (InputStream in = PriceList.class.getResourceAsStream(JAR_FILE)) {
            return in == null ? "{}" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "{}";
        }
    }

    /** Reads the file (writing it first if it is not there). */
    public static void load(MinecraftServer server) {
        PriceList base = new PriceList();
        base.read(HandJson.read(jarText()), null);
        base.problems.clear();
        Path path = file();
        PriceList out = new PriceList();
        out.read(HandJson.read(jarText()), null);
        out.problems.clear();
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, jarText(), StandardCharsets.UTF_8);
                Soldi.LOG.info("Wrote the default price list {}", path);
            }
            stamp = Files.getLastModifiedTime(path).toMillis();
            out.read(HandJson.read(text(path)), base);
        } catch (IOException | RuntimeException e) {
            Soldi.LOG.error("Could not read the price list {}", path, e);
            out = base;
            out.problems.add("listino.json non si legge (" + reason(e) + "): uso i prezzi di partenza finché non lo correggi");
        }
        current = out;
        Soldi.LOG.info("Price list read: {} sale prices, {} events, tax {} every {} minutes, {} problems", out.sale.items.size() + out.sale.tags.size(),
                out.events.size(), out.taxAmount, out.taxMinutes, out.problems.size());
        for (String p : out.problems) {
            Soldi.LOG.warn("listino.json: {}", p);
        }
    }

    /** Puts the jar's file back (the old one is kept as {@code listino.json.vecchio}). */
    public static void restore(MinecraftServer server) throws IOException {
        Path path = file();
        Files.createDirectories(path.getParent());
        if (Files.exists(path)) {
            Files.copy(path, path.resolveSibling("listino.json.vecchio"), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(path, jarText(), StandardCharsets.UTF_8);
        load(server);
    }

    /** "at line 12 column 5 path $.spese" in words. */
    private static String reason(Exception e) {
        String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        java.util.regex.Matcher line = java.util.regex.Pattern.compile("line (\\d+)").matcher(m);
        if (line.find()) {
            return "errore vicino alla riga " + line.group(1) + ": manca una virgola, una virgoletta o una parentesi";
        }
        return m;
    }

    /** UTF-8, or the old Windows encoding if the editor saved it that way. */
    private static String text(Path p) throws IOException {
        byte[] bytes = Files.readAllBytes(p);
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1252"));
        }
    }

    // ------------------------------------------------------------------ reading

    private void read(JsonObject root, @Nullable PriceList base) {
        known(root, "il file", Set.of("partita", "spese", "tassa", "guadagni", "vendita", "eventi", "eventi_da_soli_ogni_minuti"));
        JsonObject m = section(root, "partita");
        known(m, "partita", Set.of("importo_iniziale", "chi_entra_dopo", "minuti_fuori_dal_server", "obiettivi_da_capo", "banco_alla_partenza",
                "lascia_gli_oggetti", "quasi_al_verde"));
        this.startAmount = whole(m, "partita", "importo_iniziale", this.startAmount, 1, 1_000_000);
        String late = string(m, "chi_entra_dopo", this.latePlay ? "gioca" : "guarda");
        if (!late.equalsIgnoreCase("gioca") && !late.equalsIgnoreCase("guarda")) {
            this.problems.add("partita: \"chi_entra_dopo\" può essere \"gioca\" o \"guarda\"");
        } else {
            this.latePlay = late.equalsIgnoreCase("gioca");
        }
        this.offlineMinutes = whole(m, "partita", "minuti_fuori_dal_server", this.offlineMinutes, 0, 10_000);
        this.freshAdvancements = bool(m, "partita", "obiettivi_da_capo", this.freshAdvancements);
        this.counterAtStart = bool(m, "partita", "banco_alla_partenza", this.counterAtStart);
        this.dropItems = bool(m, "partita", "lascia_gli_oggetti", this.dropItems);
        this.nearlyBroke = whole(m, "partita", "quasi_al_verde", this.nearlyBroke, 0, 1_000_000);

        JsonObject s = section(root, "spese");
        known(s, "spese", Set.of("mangiare", "dormire", "fabbricare", "fabbricare_ogni_pezzo", "portale_nether", "portale_end", "rinascere", "cibi",
                "oggetti_fabbricati"));
        this.eat = whole(s, "spese", "mangiare", this.eat, 0, 1_000_000);
        this.sleep = whole(s, "spese", "dormire", this.sleep, 0, 1_000_000);
        this.craft = whole(s, "spese", "fabbricare", this.craft, 0, 1_000_000);
        this.craftEach = bool(s, "spese", "fabbricare_ogni_pezzo", this.craftEach);
        this.netherPortal = whole(s, "spese", "portale_nether", this.netherPortal, 0, 1_000_000);
        this.endPortal = whole(s, "spese", "portale_end", this.endPortal, 0, 1_000_000);
        this.respawn = whole(s, "spese", "rinascere", this.respawn, 0, 1_000_000);
        this.foods = prices(s, "cibi", true, this.foods);
        this.crafts = prices(s, "oggetti_fabbricati", true, this.crafts);

        JsonObject t = section(root, "tassa");
        known(t, "tassa", Set.of("ogni_minuti", "importo", "aumento", "percento"));
        this.taxMinutes = number(t, "tassa", "ogni_minuti", this.taxMinutes, 0.0, 10_000.0);
        this.taxAmount = whole(t, "tassa", "importo", this.taxAmount, 0, 1_000_000);
        this.taxGrowth = whole(t, "tassa", "aumento", this.taxGrowth, -1_000_000, 1_000_000);
        this.taxPercent = number(t, "tassa", "percento", this.taxPercent, 0.0, 100.0);

        JsonObject g = section(root, "guadagni");
        known(g, "guadagni", Set.of("obiettivo", "obiettivo_importante", "obiettivo_sfida", "mostri"));
        this.advTask = whole(g, "guadagni", "obiettivo", this.advTask, 0, 1_000_000);
        this.advGoal = whole(g, "guadagni", "obiettivo_importante", this.advGoal, 0, 1_000_000);
        this.advChallenge = whole(g, "guadagni", "obiettivo_sfida", this.advChallenge, 0, 1_000_000);
        if (g.has("mostri") && g.get("mostri").isJsonObject()) {
            this.mobs = bounties(g.getAsJsonObject("mostri"));
        }

        this.sale = prices(root, "vendita", false, this.sale);

        if (root.has("eventi")) {
            if (root.get("eventi").isJsonArray()) {
                this.events = events(root.getAsJsonArray("eventi"));
            } else {
                this.problems.add("\"eventi\" deve essere un elenco tra parentesi quadre [ ]");
            }
        }
        this.autoMinutes = number(root, "il file", "eventi_da_soli_ogni_minuti", this.autoMinutes, 0.0, 10_000.0);
    }

    private Map<EntityType<?>, Integer> bounties(JsonObject o) {
        Map<EntityType<?>, Integer> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            String key = e.getKey();
            if (note(key)) {
                continue;
            }
            Integer value = whole(e.getValue(), "guadagni/mostri: " + key);
            if (value == null) {
                continue;
            }
            if (key.equals("altri_mostri")) {
                this.otherMonsters = value;
                continue;
            }
            if (key.equals("animali")) {
                this.animals = value;
                continue;
            }
            Identifier id = Identifier.tryParse(key.toLowerCase(Locale.ROOT));
            if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                this.problems.add("guadagni/mostri: non esiste nessun mostro \"" + key + "\" (salto la riga)");
                continue;
            }
            out.put(BuiltInRegistries.ENTITY_TYPE.getValue(id), value);
        }
        return out;
    }

    private Prices prices(JsonObject parent, String name, boolean whole, Prices old) {
        if (!parent.has(name)) {
            return old;
        }
        if (!parent.get(name).isJsonObject()) {
            this.problems.add("\"" + name + "\" deve essere un elenco tra parentesi graffe { }");
            return old;
        }
        Map<Item, Double> items = new LinkedHashMap<>();
        Map<TagKey<Item>, Double> tags = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : parent.getAsJsonObject(name).entrySet()) {
            String key = e.getKey().trim();
            if (note(key)) {
                continue;
            }
            Double value = decimal(e.getValue(), name + ": " + key);
            if (value == null) {
                continue;
            }
            if (value < 0.0) {
                this.problems.add(name + ": " + key + " non può essere sotto zero (salto la riga)");
                continue;
            }
            if (whole && value != Math.rint(value)) {
                this.problems.add(name + ": " + key + " deve essere un numero intero (uso " + Math.round(value) + ")");
                value = (double) Math.round(value);
            }
            boolean tag = key.startsWith("#");
            Identifier id = Identifier.tryParse((tag ? key.substring(1) : key).toLowerCase(Locale.ROOT));
            if (id == null) {
                this.problems.add(name + ": \"" + key + "\" non è un nome valido (salto la riga)");
            } else if (tag) {
                tags.put(TagKey.create(Registries.ITEM, id), value);
            } else if (!BuiltInRegistries.ITEM.containsKey(id)) {
                this.problems.add(name + ": non esiste nessun oggetto \"" + key + "\" (salto la riga)");
            } else {
                items.put(BuiltInRegistries.ITEM.getValue(id), value);
            }
        }
        return new Prices(items, tags);
    }

    private List<EventSpec> events(JsonArray list) {
        List<EventSpec> out = new ArrayList<>();
        Set<String> used = new java.util.HashSet<>();
        int i = 0;
        for (JsonElement e : list) {
            i++;
            String where = "eventi, numero " + i;
            if (!e.isJsonObject()) {
                this.problems.add(where + ": deve stare tra parentesi graffe { } (lo salto)");
                continue;
            }
            JsonObject o = e.getAsJsonObject();
            known(o, where, Set.of("id", "tipo", "nome", "importo", "percento", "biglietto", "premio", "vendita", "spese", "minuti", "totale", "secondi"));
            String type = string(o, "tipo", "");
            EventSpec.Kind kind = EventSpec.Kind.byId(type);
            if (kind == null) {
                this.problems.add(where + ": il \"tipo\" può essere tassa, prezzi, lotteria, paga, pioggia o robin, non \"" + type + "\" (lo salto)");
                continue;
            }
            String name = string(o, "nome", type);
            int amount = switch (kind) {
                case LOTTERIA -> whole(o, where, "biglietto", 0, 0, 1_000_000);
                case PIOGGIA -> whole(o, where, "totale", 40, 1, 100_000);
                default -> whole(o, where, "importo", 0, 0, 1_000_000);
            };
            double percent = number(o, where, "percento", 0.0, 0.0, 100.0);
            int prize = whole(o, where, "premio", 0, 0, 1_000_000);
            double sale = number(o, where, "vendita", 1.0, 0.0, 1000.0);
            double cost = number(o, where, "spese", 1.0, 0.0, 1000.0);
            int ticks = kind == EventSpec.Kind.PIOGGIA ? (int) (number(o, where, "secondi", 15.0, 1.0, 600.0) * 20.0)
                    : (int) (number(o, where, "minuti", 3.0, 0.05, 1000.0) * 1200.0);
            String id = string(o, "id", slug(name));
            String unique = id;
            for (int k = 2; !used.add(unique); k++) {
                unique = id + k;
            }
            out.add(new EventSpec(unique, kind, name, amount, percent, prize, sale, cost, ticks));
        }
        return List.copyOf(out);
    }

    /** "Crollo dei prezzi" → crollo_dei_prezzi. */
    private static String slug(String name) {
        String s = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        s = s.replaceAll("^_+|_+$", "");
        return s.isEmpty() ? "evento" : s;
    }

    private static boolean note(String key) {
        return key.startsWith("_") || key.equals("nota") || key.equals("commento");
    }

    private void known(JsonObject o, String where, Set<String> keys) {
        for (String k : o.keySet()) {
            if (!keys.contains(k) && !note(k)) {
                this.problems.add(where + ": non conosco \"" + k + "\" (controlla come è scritto)");
            }
        }
    }

    private JsonObject section(JsonObject root, String key) {
        JsonElement e = root.get(key);
        if (e != null && !e.isJsonObject()) {
            this.problems.add("\"" + key + "\" deve stare tra parentesi graffe { }");
        }
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
    }

    private static String string(JsonObject o, String key, String def) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString().trim() : def;
    }

    private boolean bool(JsonObject o, String where, String key, boolean def) {
        JsonElement e = o.get(key);
        if (e == null) {
            return def;
        }
        String s = e.isJsonPrimitive() ? e.getAsString().trim().toLowerCase(Locale.ROOT) : "";
        return switch (s) {
            case "true", "si", "sì", "1" -> true;
            case "false", "no", "0" -> false;
            default -> {
                this.problems.add(where + ": \"" + key + "\" può essere true o false");
                yield def;
            }
        };
    }

    private double number(JsonObject o, String where, String key, double def, double lo, double hi) {
        if (!o.has(key)) {
            return def;
        }
        Double v = decimal(o.get(key), where + ": " + key);
        if (v == null) {
            return def;
        }
        if (v < lo || v > hi) {
            this.problems.add(where + ": \"" + key + "\" deve stare tra " + tidy(lo) + " e " + tidy(hi));
        }
        return Math.max(lo, Math.min(hi, v));
    }

    private int whole(JsonObject o, String where, String key, int def, int lo, int hi) {
        double v = number(o, where, key, def, lo, hi);
        if (v != Math.rint(v)) {
            this.problems.add(where + ": \"" + key + "\" deve essere un numero intero (uso " + Math.round(v) + ")");
        }
        return (int) Math.round(v);
    }

    private @Nullable Integer whole(JsonElement e, String where) {
        Double v = decimal(e, where);
        return v == null ? null : (int) Math.round(Math.max(0.0, v));
    }

    /** A number, also written "2,5" or "5 €". */
    private @Nullable Double decimal(JsonElement e, String where) {
        try {
            String s = e.getAsString().replace("€", "").replace(',', '.').trim();
            double v = Double.parseDouble(s);
            if (Double.isFinite(v)) {
                return v;
            }
        } catch (RuntimeException ignored) {
        }
        this.problems.add(where + " deve essere un numero");
        return null;
    }

    private static String tidy(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
