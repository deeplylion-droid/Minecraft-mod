package com.troll.creature;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.troll.Troll;
import com.troll.config.HandJson;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The creature's file, {@code config/troll/creatura.json}: name, look, stages, food and powers, so the role
 * can be any animal. Written from the jar the first time, read again when it changes. The server sends it to
 * every client as it is (without the notes), and both sides read it with this class.
 */
public final class CreatureFile {
    /** One stage of its life. {@code dry} = ticks it lasts out of the water (0 = no limit), {@code grow} = food for the next one (0 = the last). */
    public record Stage(String name, float length, double health, double damage, double speed, int dry, float grow, @Nullable CreaturePower power) {
    }

    /** One power. {@code radius} has a value per stage (the last one is used for the stages after it). */
    public record PowerCfg(String name, int cooldown, double strength, List<Double> radius, double hardness, boolean drops, int count, int ticks) {
        public double radius(int stage) {
            return this.radius.isEmpty() ? 2.0 : this.radius.get(Mth.clamp(stage, 0, this.radius.size() - 1));
        }
    }

    /** What is lost when the creature dies. */
    public enum Death {
        NOTHING("niente"), GROWTH("crescita"), STAGE("stadio"), ALL("tutto"), ROLE("ruolo");

        final String id;

        Death(String id) {
            this.id = id;
        }
    }

    /** The look that is the mod's own shark. */
    public static final String SHARK = "squalo";
    public static final int MOST_STAGES = 8;
    private static final String RESOURCE = "/troll/creatura.json";

    private static CreatureFile server = builtIn();
    private static CreatureFile client = server;
    private static long lastModified = -1;
    private static int checkIn;

    public String name = "Squalo";
    public String look = SHARK;
    public boolean water = true;
    public Death death = Death.GROWTH;
    public final List<Stage> stages = new ArrayList<>();
    public final Map<CreaturePower, PowerCfg> powers = new LinkedHashMap<>();
    private final Map<String, Double> prey = new LinkedHashMap<>();
    private final Map<String, Double> items = new LinkedHashMap<>();
    public double mouthful = 60.0;
    public double healPerPoint = 0.5;
    /** What does not work, in Italian. */
    public final List<String> problems = new ArrayList<>();
    private String text = "{}";

    private CreatureFile() {
    }

    /** The file as this side knows it. */
    public static CreatureFile of(Level level) {
        return level.isClientSide() ? client : server;
    }

    public static CreatureFile server() {
        return server;
    }

    public static CreatureFile client() {
        return client;
    }

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("troll").resolve("creatura.json");
    }

    // ------------------------------------------------------------------ reading

    private static String fromJar() {
        try (InputStream in = CreatureFile.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IOException("missing " + RESOURCE);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static CreatureFile builtIn() {
        return parse(HandJson.read(fromJar()), false);
    }

    /** Reads the file again (writing it first if it is not there). Returns what is wrong with the whole file, or null. */
    public static @Nullable String load() {
        Path path = file();
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, fromJar(), StandardCharsets.UTF_8);
                Troll.LOGGER.info("Wrote the default creature file {}", path);
            }
            lastModified = Files.getLastModifiedTime(path).toMillis();
            server = parse(HandJson.read(Files.readString(path, StandardCharsets.UTF_8)), true);
            Troll.LOGGER.info("Creature file read: {} ({}), {} stages, {} problems", server.name, server.look, server.stages.size(), server.problems.size());
            for (String p : server.problems) {
                Troll.LOGGER.warn("creatura.json: {}", p);
            }
            return null;
        } catch (IOException | RuntimeException e) {
            Troll.LOGGER.error("Could not read the creature file {}", path, e);
            String why = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return "creatura.json: " + why + " (resta il file di prima)";
        }
    }

    /** Called every tick on the server: true when the file changed and was read again (or tried to). */
    public static boolean changed() {
        if (--checkIn > 0) {
            return false;
        }
        checkIn = 60;
        try {
            Path path = file();
            return Files.exists(path) && Files.getLastModifiedTime(path).toMillis() != lastModified;
        } catch (IOException e) {
            return false;
        }
    }

    /** What the server sends. */
    public String text() {
        return this.text;
    }

    /** On the client: what the server sent. */
    public static void receive(String text) {
        try {
            client = parse(JsonParser.parseString(text).getAsJsonObject(), false);
        } catch (RuntimeException e) {
            Troll.LOGGER.error("Bad creature file from the server", e);
        }
    }

    public static void resetClient() {
        client = builtIn();
    }

    // ------------------------------------------------------------------ parsing

    private static CreatureFile parse(JsonObject root, boolean check) {
        CreatureFile f = new CreatureFile();
        f.text = root.toString();
        f.known(root, "creatura.json", Set.of("nome", "aspetto", "vive_in_acqua", "alla_morte", "stadi", "cibo", "poteri"));
        f.name = str(root, "nome", f.name);
        f.look = str(root, "aspetto", f.look).trim();
        f.water = bool(root, "vive_in_acqua", f.water);
        String death = str(root, "alla_morte", f.death.id);
        Death found = null;
        for (Death d : Death.values()) {
            if (d.id.equals(death)) {
                found = d;
            }
        }
        if (found == null) {
            f.problems.add("\"alla_morte\": \"" + death + "\" non esiste. Si può scrivere niente, crescita, stadio, tutto o ruolo.");
        } else {
            f.death = found;
        }
        if (check && !f.look.equals(SHARK) && f.lookType() == null) {
            f.problems.add("\"aspetto\": non conosco la creatura \"" + f.look + "\" (manca una mod?): uso lo squalo.");
            f.look = SHARK;
        }
        JsonElement stages = root.get("stadi");
        if (stages instanceof JsonArray a) {
            for (JsonElement e : a) {
                if (e instanceof JsonObject o && f.stages.size() < MOST_STAGES) {
                    f.stage(o, f.stages.size());
                }
            }
        }
        if (f.stages.isEmpty()) {
            if (check) {
                f.problems.add("Non c'è nessuno stadio: uso quelli di partenza.");
                f.stages.addAll(builtIn().stages);
            } else {
                f.stages.add(new Stage(f.name, 1.0F, 20.0, 3.0, 1.0, 0, 0.0F, CreaturePower.DASH));
            }
        }
        // the last one does not grow, the others must
        for (int i = 0; i < f.stages.size(); i++) {
            Stage s = f.stages.get(i);
            boolean last = i == f.stages.size() - 1;
            if (last && s.grow != 0.0F || !last && s.grow <= 0.0F) {
                f.stages.set(i, new Stage(s.name, s.length, s.health, s.damage, s.speed, s.dry, last ? 0.0F : 50.0F, s.power));
            }
        }
        JsonObject food = obj(root, "cibo");
        f.known(food, "cibo", Set.of("prede", "oggetti", "punti_massimi_per_boccone", "vita_per_punto"));
        f.mouthful = Math.max(1.0, num(food, "punti_massimi_per_boccone", f.mouthful));
        f.healPerPoint = Math.max(0.0, num(food, "vita_per_punto", f.healPerPoint));
        f.table(obj(food, "prede"), f.prey, check, true);
        f.table(obj(food, "oggetti"), f.items, check, false);
        JsonObject powers = obj(root, "poteri");
        f.known(powers, "poteri", Set.of("scatto", "morso", "onda", "richiamo"));
        for (CreaturePower p : CreaturePower.ALL) {
            JsonObject o = obj(powers, p.id);
            List<Double> radius = new ArrayList<>();
            if (o.get("raggio") instanceof JsonArray a) {
                for (JsonElement e : a) {
                    radius.add(Mth.clamp(e.getAsDouble(), 0.5, 6.0));
                }
            } else {
                radius.add(Mth.clamp(num(o, "raggio", p == CreaturePower.WAVE ? 14.0 : 2.0), 0.5, p == CreaturePower.WAVE ? 40.0 : 6.0));
            }
            f.powers.put(p, new PowerCfg(str(o, "nome", p.id), (int) Math.round(Math.max(0.0, num(o, "ricarica", 8.0)) * 20.0),
                    Mth.clamp(num(o, "forza", 1.0), 0.0, 5.0), List.copyOf(radius), num(o, "durezza_massima", 50.0), bool(o, "lascia_oggetti", true),
                    (int) Mth.clamp(num(o, "quanti", 3), 1, 12), (int) Math.round(Mth.clamp(num(o, "secondi", 40.0), 1.0, 600.0) * 20.0)));
        }
        return f;
    }

    private void stage(JsonObject o, int i) {
        this.known(o, "stadio " + (i + 1), Set.of("nome", "lunghezza", "vita", "danno", "velocita", "secondi_fuori_acqua", "per_crescere", "potere"));
        String power = str(o, "potere", "");
        CreaturePower p = CreaturePower.byId(power);
        if (p == null && !power.isEmpty()) {
            this.problems.add("Stadio " + (i + 1) + ": il potere \"" + power + "\" non esiste (scatto, morso, onda, richiamo).");
        }
        this.stages.add(new Stage(str(o, "nome", "{nome}").replace("{nome}", this.name), (float) Mth.clamp(num(o, "lunghezza", 1.0), 0.3, 24.0),
                Mth.clamp(num(o, "vita", 20.0), 1.0, 1024.0), Mth.clamp(num(o, "danno", 3.0), 0.0, 1000.0), Mth.clamp(num(o, "velocita", 1.0), 0.1, 4.0),
                (int) Math.round(Math.max(0.0, num(o, "secondi_fuori_acqua", 0.0)) * 20.0), (float) Math.max(0.0, num(o, "per_crescere", 0.0)), p));
    }

    /** Points per id, tag ("#...") or group word. */
    private void table(JsonObject o, Map<String, Double> into, boolean check, boolean creatures) {
        Set<String> words = creatures ? Set.of("mostri", "animali", "altri") : Set.of("cibo", "altro");
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            String k = e.getKey().trim();
            double points;
            try {
                points = Math.max(0.0, e.getValue().getAsDouble());
            } catch (RuntimeException ex) {
                this.problems.add("\"" + k + "\": ci vuole un numero.");
                continue;
            }
            if (!words.contains(k)) {
                Identifier id = Identifier.tryParse(k.startsWith("#") ? k.substring(1) : k);
                if (id == null) {
                    this.problems.add("\"" + k + "\" non è un id giusto (per esempio minecraft:cod).");
                    continue;
                }
                k = (k.startsWith("#") ? "#" : "") + id;
                if (check && !k.startsWith("#") && !(creatures ? BuiltInRegistries.ENTITY_TYPE.containsKey(id) : BuiltInRegistries.ITEM.containsKey(id))) {
                    this.problems.add((creatures ? "Non conosco la creatura \"" : "Non conosco l'oggetto \"") + k + "\": la salto.");
                    continue;
                }
            }
            into.put(k, points);
        }
    }

    /** A word written wrong would be ignored in silence. */
    private void known(JsonObject o, String where, Set<String> keys) {
        for (String k : o.keySet()) {
            if (!keys.contains(k) && !k.startsWith("_") && !k.equals("nota") && !k.equals("commento")) {
                this.problems.add("In " + where + " non conosco \"" + k + "\".");
            }
        }
    }

    private static JsonObject obj(JsonObject o, String key) {
        return o.get(key) instanceof JsonObject x ? x : new JsonObject();
    }

    private static String str(JsonObject o, String key, String def) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : def;
    }

    private static boolean bool(JsonObject o, String key, boolean def) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsBoolean() : def;
    }

    private static double num(JsonObject o, String key, double def) {
        JsonElement e = o.get(key);
        try {
            return e != null && e.isJsonPrimitive() ? e.getAsDouble() : def;
        } catch (NumberFormatException ex) {
            throw new JsonParseException("\"" + key + "\": ci vuole un numero, non \"" + e.getAsString() + "\"");
        }
    }

    // ------------------------------------------------------------------ asking

    public int last() {
        return this.stages.size() - 1;
    }

    public Stage stage(int i) {
        return this.stages.get(Mth.clamp(i, 0, this.last()));
    }

    public PowerCfg power(CreaturePower p) {
        return this.powers.get(p);
    }

    /** Is the power there from this stage on? */
    public boolean unlocked(CreaturePower p, int stage) {
        int at = this.unlockedAt(p);
        return at >= 0 && at <= stage;
    }

    /** The stage that unlocks it (-1 = no stage does). */
    public int unlockedAt(CreaturePower p) {
        for (int i = 0; i < this.stages.size(); i++) {
            if (this.stages.get(i).power == p) {
                return i;
            }
        }
        return -1;
    }

    /** "minecraft:wolf{...}" -> its type; null for the shark or something that is not there. */
    public @Nullable EntityType<?> lookType() {
        if (this.look.equals(SHARK)) {
            return null;
        }
        int brace = this.look.indexOf('{');
        Identifier id = Identifier.tryParse(brace < 0 ? this.look : this.look.substring(0, brace));
        return id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id) ? null : BuiltInRegistries.ENTITY_TYPE.getValue(id);
    }

    /** The {...} after the id, or "". */
    public String lookNbt() {
        int brace = this.look.indexOf('{');
        return brace < 0 ? "" : this.look.substring(brace);
    }

    /** What eating this creature is worth. */
    public double preyPoints(Entity e) {
        EntityType<?> type = e.getType();
        Double exact = this.prey.get(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        if (exact != null) {
            return exact;
        }
        for (Map.Entry<String, Double> x : this.prey.entrySet()) {
            if (x.getKey().startsWith("#") && e.is(TagKey.create(Registries.ENTITY_TYPE, Identifier.parse(x.getKey().substring(1))))) {
                return x.getValue();
            }
        }
        MobCategory c = type.getCategory();
        String word = e instanceof Enemy || c == MobCategory.MONSTER ? "mostri" : c == MobCategory.MISC ? "altri" : "animali";
        return this.prey.getOrDefault(word, 5.0);
    }

    /** What one piece of this is worth. */
    public double itemPoints(ItemStack stack) {
        Double exact = this.items.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        if (exact != null) {
            return exact;
        }
        for (Map.Entry<String, Double> x : this.items.entrySet()) {
            if (x.getKey().startsWith("#")) {
                TagKey<Item> tag = TagKey.create(Registries.ITEM, Identifier.parse(x.getKey().substring(1)));
                if (stack.is(tag)) {
                    return x.getValue();
                }
            }
        }
        return stack.has(DataComponents.FOOD) ? this.items.getOrDefault("cibo", 1.0) : this.items.getOrDefault("altro", 0.1);
    }
}
