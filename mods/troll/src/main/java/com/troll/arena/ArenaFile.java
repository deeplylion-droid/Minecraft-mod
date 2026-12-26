package com.troll.arena;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

/** The one-chunk arena's file, {@code config/troll/arena.json}. Written from the jar the first time, read again when it changes. */
public final class ArenaFile {
    private static final String RESOURCE = "/troll/arena.json";
    private static ArenaFile current = parse(HandJson.read(fromJar()), false);
    private static long lastModified = -1;
    private static int checkIn;

    public int colour = 0x36D6FF;
    public boolean arrowsOut = true;
    public int waterHeight = 18;
    public double layersPerSecond = 5.0;
    public int mostFish = 14;
    public int fishEvery = 120;
    public final Map<EntityType<?>, Integer> fish = new LinkedHashMap<>();
    public int sharksAtStart = 1;
    public int mostSharks = 4;
    public int sharkEvery = 1500;
    public final List<Integer> sharkSizes = new ArrayList<>();
    public boolean hostile = true;
    public boolean huntCreature = false;
    public int mostMonsters = 5;
    public int monsterEvery = 500;
    public double monsterDistance = 6.0;
    public final Map<EntityType<?>, Integer> monsters = new LinkedHashMap<>();
    public int mostAnimals = 4;
    public int animalEvery = 2400;
    public final Map<EntityType<?>, Integer> animals = new LinkedHashMap<>();
    /** "auto" (only without creature and water), "true" or "false". */
    public String guide = "auto";
    public boolean endPortal = true;
    public boolean blazeSpawner = true;
    public boolean sureDrops = true;
    public boolean openCages = true;
    public boolean chest = true;
    public final List<String> problems = new ArrayList<>();

    private ArenaFile() {
    }

    public static ArenaFile get() {
        return current;
    }

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("troll").resolve("arena.json");
    }

    private static String fromJar() {
        try (InputStream in = ArenaFile.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IOException("missing " + RESOURCE);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Reads the file again. Returns what is wrong with the whole file, or null. */
    public static @Nullable String load() {
        Path path = file();
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, fromJar(), StandardCharsets.UTF_8);
                Troll.LOGGER.info("Wrote the default arena file {}", path);
            }
            lastModified = Files.getLastModifiedTime(path).toMillis();
            current = parse(HandJson.read(Files.readString(path, StandardCharsets.UTF_8)), true);
            Troll.LOGGER.info("Arena file read: {} kinds of fish, at most {} sharks, {} problems", current.fish.size(), current.mostSharks, current.problems.size());
            for (String p : current.problems) {
                Troll.LOGGER.warn("arena.json: {}", p);
            }
            return null;
        } catch (IOException | RuntimeException e) {
            Troll.LOGGER.error("Could not read the arena file {}", path, e);
            return "arena.json: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()) + " (resta il file di prima)";
        }
    }

    /** Called every tick on the server: true when the file changed. */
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

    // ------------------------------------------------------------------ parsing

    private static ArenaFile parse(JsonObject root, boolean check) {
        ArenaFile f = new ArenaFile();
        f.known(root, "arena.json", Set.of("colore", "frecce_oltre_il_bordo", "acqua", "pesci", "squali", "mostri", "animali", "aiuti"));
        try {
            String c = root.has("colore") ? root.get("colore").getAsString().trim() : "";
            if (!c.isEmpty()) {
                f.colour = Integer.parseInt(c.startsWith("#") ? c.substring(1) : c, 16) & 0xFFFFFF;
            }
        } catch (RuntimeException e) {
            f.problems.add("\"colore\" va scritto come \"#36D6FF\".");
        }
        f.arrowsOut = f.bool(root, "frecce_oltre_il_bordo", f.arrowsOut);
        JsonObject water = obj(root, "acqua");
        f.known(water, "acqua", Set.of("altezza", "strati_al_secondo"));
        f.waterHeight = (int) Mth.clamp(f.num(water, "altezza", f.waterHeight), 2, 120);
        f.layersPerSecond = Mth.clamp(f.num(water, "strati_al_secondo", f.layersPerSecond), 0.5, 20.0);
        JsonObject fish = obj(root, "pesci");
        f.known(fish, "pesci", Set.of("al_massimo", "ogni_secondi", "quali"));
        f.mostFish = (int) Mth.clamp(f.num(fish, "al_massimo", f.mostFish), 0, 60);
        f.fishEvery = (int) Math.max(5, Math.round(f.num(fish, "ogni_secondi", f.fishEvery / 20.0) * 20.0));
        f.weights(obj(fish, "quali"), f.fish, check);
        JsonObject sharks = obj(root, "squali");
        f.known(sharks, "squali", Set.of("all_inizio", "al_massimo", "ogni_secondi", "grandezza", "ostili", "attaccano_la_creatura"));
        f.mostSharks = (int) Mth.clamp(f.num(sharks, "al_massimo", f.mostSharks), 0, 20);
        f.sharksAtStart = (int) Mth.clamp(f.num(sharks, "all_inizio", f.sharksAtStart), 0, f.mostSharks);
        f.sharkEvery = (int) Math.max(20, Math.round(f.num(sharks, "ogni_secondi", f.sharkEvery / 20.0) * 20.0));
        if (sharks.get("grandezza") instanceof JsonArray a) {
            for (JsonElement e : a) {
                f.sharkSizes.add(Mth.clamp(e.getAsInt(), 1, 4) - 1);
            }
        }
        if (f.sharkSizes.isEmpty()) {
            f.sharkSizes.add(1);
        }
        f.hostile = f.bool(sharks, "ostili", f.hostile);
        f.huntCreature = f.bool(sharks, "attaccano_la_creatura", f.huntCreature);
        JsonObject monsters = obj(root, "mostri");
        f.known(monsters, "mostri", Set.of("al_massimo", "ogni_secondi", "distanza", "quali"));
        f.mostMonsters = (int) Mth.clamp(f.num(monsters, "al_massimo", f.mostMonsters), 0, 60);
        f.monsterEvery = (int) Math.max(5, Math.round(f.num(monsters, "ogni_secondi", f.monsterEvery / 20.0) * 20.0));
        f.monsterDistance = Mth.clamp(f.num(monsters, "distanza", f.monsterDistance), 1.0, 14.0);
        f.weights(obj(monsters, "quali"), f.monsters, check);
        JsonObject animals = obj(root, "animali");
        f.known(animals, "animali", Set.of("al_massimo", "ogni_secondi", "quali"));
        f.mostAnimals = (int) Mth.clamp(f.num(animals, "al_massimo", f.mostAnimals), 0, 60);
        f.animalEvery = (int) Math.max(5, Math.round(f.num(animals, "ogni_secondi", f.animalEvery / 20.0) * 20.0));
        f.weights(obj(animals, "quali"), f.animals, check);
        JsonObject helps = obj(root, "aiuti");
        f.known(helps, "aiuti", Set.of("guida", "baule", "portale_dell_end", "generatore_di_blaze", "blaze_ed_enderman_lasciano_sempre", "cristalli_senza_gabbia"));
        f.guide = helps.has("guida") && helps.get("guida").isJsonPrimitive() ? helps.get("guida").getAsString().trim() : f.guide;
        if (!Set.of("auto", "true", "false").contains(f.guide)) {
            f.problems.add("\"guida\" può essere \"auto\", true o false.");
            f.guide = "auto";
        }
        f.endPortal = f.bool(helps, "portale_dell_end", f.endPortal);
        f.blazeSpawner = f.bool(helps, "generatore_di_blaze", f.blazeSpawner);
        f.sureDrops = f.bool(helps, "blaze_ed_enderman_lasciano_sempre", f.sureDrops);
        f.openCages = f.bool(helps, "cristalli_senza_gabbia", f.openCages);
        f.chest = f.bool(helps, "baule", f.chest);
        return f;
    }

    /** "id": how common it is. */
    private void weights(JsonObject o, Map<EntityType<?>, Integer> into, boolean check) {
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            Identifier id = Identifier.tryParse(e.getKey().trim());
            if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                if (check) {
                    this.problems.add("Non conosco la creatura \"" + e.getKey() + "\": la salto.");
                }
                continue;
            }
            int w;
            try {
                w = (int) Math.max(0, e.getValue().getAsDouble());
            } catch (RuntimeException ex) {
                this.problems.add("\"" + e.getKey() + "\": ci vuole un numero.");
                continue;
            }
            if (w > 0) {
                into.put(BuiltInRegistries.ENTITY_TYPE.getValue(id), w);
            }
        }
    }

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

    private boolean bool(JsonObject o, String key, boolean def) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsBoolean() : def;
    }

    private double num(JsonObject o, String key, double def) {
        JsonElement e = o.get(key);
        if (e == null) {
            return def;
        }
        try {
            return e.getAsDouble();
        } catch (RuntimeException ex) {
            this.problems.add("\"" + key + "\": ci vuole un numero.");
            return def;
        }
    }
}
