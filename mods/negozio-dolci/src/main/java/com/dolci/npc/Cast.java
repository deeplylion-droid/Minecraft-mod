package com.dolci.npc;

import com.dolci.DolciMod;
import com.dolci.sweet.Sweet;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.util.RandomSource;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Who the customers are: read from {@code config/dolci-clienti.json}, which is written with the defaults the
 * first time and read again by itself whenever the players save it (no restart, no command). Prices, the
 * customers with their name, character, look and requests, the characters of the plot twists, and the
 * lines everybody says.
 */
public final class Cast {
    public static final String FILE = "dolci-clienti.json";
    private static final String DEFAULTS = "/dolci/clienti_default.json";

    /** A request: what the customer says and which sweet would make them happy (null: any). */
    public record Request(String phrase, @Nullable Sweet sweet) {
    }

    /** A customer (or a special character) of the file. */
    public static final class Profile {
        public final String name;
        public final String character;
        public final String biome;
        public final String job;
        public final List<String> accessories;
        public final List<Request> requests;
        public final Map<String, List<String>> lines;
        @Nullable
        public final String shop;

        Profile(String name, String character, String biome, String job, List<String> accessories, List<Request> requests,
                Map<String, List<String>> lines, @Nullable String shop) {
            this.name = name;
            this.character = character;
            this.biome = biome;
            this.job = job;
            this.accessories = accessories;
            this.requests = requests;
            this.lines = lines;
            this.shop = shop;
        }
    }

    public final Map<Sweet, Integer> prices = new EnumMap<>(Sweet.class);
    public final List<Profile> customers = new ArrayList<>();
    public final Map<String, Profile> specials = new HashMap<>();
    public final Map<Sweet, List<String>> requests = new EnumMap<>(Sweet.class);
    public final Map<Sweet, List<String>> effectLines = new EnumMap<>(Sweet.class);
    public final Map<String, Map<String, List<String>>> characters = new HashMap<>();

    private static Cast current;
    private static long loadedStamp = Long.MIN_VALUE;
    private static long lastCheck;

    /** The cast, read again if the file changed (checked at most once a second). */
    public static synchronized Cast get() {
        long now = System.currentTimeMillis();
        if (current != null && now - lastCheck < 1000) {
            return current;
        }
        lastCheck = now;
        Path path = FMLPaths.CONFIGDIR.get().resolve(FILE);
        try {
            if (!Files.exists(path)) {
                try (InputStream in = Cast.class.getResourceAsStream(DEFAULTS)) {
                    if (in != null) {
                        Files.createDirectories(path.getParent());
                        Files.copy(in, path);
                    }
                }
            }
            long stamp = Files.exists(path) ? Files.getLastModifiedTime(path).toMillis() : 0;
            if (current == null || stamp != loadedStamp) {
                Cast cast = new Cast();
                cast.readDefaults();
                if (Files.exists(path)) {
                    try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                        cast.read(JsonParser.parseReader(reader).getAsJsonObject(), true);
                    }
                }
                current = cast;
                loadedStamp = stamp;
                DolciMod.LOGGER.info("Negozio di Dolci: {} customers read from {}", cast.customers.size(), path);
            }
        } catch (Exception e) {
            DolciMod.LOGGER.error("Negozio di Dolci: cannot read {} ({}); keeping the previous customers", path, e.toString());
            if (current == null) {
                current = new Cast();
                current.readDefaults();
            }
            loadedStamp = Long.MIN_VALUE + 1;
        }
        return current;
    }

    private void readDefaults() {
        try (InputStream in = Cast.class.getResourceAsStream(DEFAULTS)) {
            if (in != null) {
                read(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject(), false);
            }
        } catch (Exception e) {
            DolciMod.LOGGER.error("Negozio di Dolci: broken default customers", e);
        }
    }

    /** Reads a file over what is there: the players' file replaces the defaults it mentions. */
    private void read(JsonObject root, boolean replace) {
        JsonObject prezzi = obj(root, "prezzi");
        for (Sweet s : Sweet.values()) {
            if (prezzi != null && prezzi.has(s.fileKey)) {
                prices.put(s, Math.max(0, prezzi.get(s.fileKey).getAsInt()));
            } else {
                prices.putIfAbsent(s, s.defaultPrice);
            }
        }
        JsonArray clienti = root.has("clienti") && root.get("clienti").isJsonArray() ? root.getAsJsonArray("clienti") : null;
        if (clienti != null) {
            if (replace) {
                customers.clear();
            }
            for (JsonElement e : clienti) {
                if (e.isJsonObject()) {
                    customers.add(profile(e.getAsJsonObject(), "Cliente"));
                }
            }
        }
        JsonObject speciali = obj(root, "speciali");
        if (speciali != null) {
            for (Map.Entry<String, JsonElement> e : speciali.entrySet()) {
                if (e.getValue().isJsonObject()) {
                    specials.put(e.getKey().toLowerCase(Locale.ROOT), profile(e.getValue().getAsJsonObject(), e.getKey()));
                }
            }
        }
        readSweetLines(obj(root, "richieste"), requests);
        readSweetLines(obj(root, "frasi_effetto"), effectLines);
        JsonObject caratteri = obj(root, "caratteri");
        if (caratteri != null) {
            for (Map.Entry<String, JsonElement> e : caratteri.entrySet()) {
                if (e.getValue().isJsonObject()) {
                    characters.put(e.getKey().toLowerCase(Locale.ROOT), lines(e.getValue().getAsJsonObject()));
                }
            }
        }
    }

    private static void readSweetLines(@Nullable JsonObject o, Map<Sweet, List<String>> into) {
        if (o == null) {
            return;
        }
        for (Sweet s : Sweet.values()) {
            List<String> l = strings(o.get(s.fileKey));
            if (!l.isEmpty()) {
                into.put(s, l);
            }
        }
    }

    private static Profile profile(JsonObject o, String fallbackName) {
        String name = str(o, "nome", fallbackName);
        String character = str(o, "carattere", "allegro").toLowerCase(Locale.ROOT);
        String biome = str(o, "bioma", "plains").toLowerCase(Locale.ROOT);
        String job = str(o, "lavoro", "none").toLowerCase(Locale.ROOT);
        List<String> accessories = new ArrayList<>();
        for (String a : strings(o.get("accessori"))) {
            accessories.add(a.toLowerCase(Locale.ROOT));
        }
        List<Request> requests = new ArrayList<>();
        if (o.has("richieste") && o.get("richieste").isJsonArray()) {
            for (JsonElement e : o.getAsJsonArray("richieste")) {
                if (e.isJsonObject()) {
                    JsonObject r = e.getAsJsonObject();
                    String phrase = str(r, "frase", "");
                    if (!phrase.isBlank()) {
                        requests.add(new Request(phrase, Sweet.byKey(str(r, "dolce", "qualsiasi"))));
                    }
                } else if (e.isJsonPrimitive()) {
                    requests.add(new Request(e.getAsString(), null));
                }
            }
        }
        Map<String, List<String>> lines = o.has("frasi") && o.get("frasi").isJsonObject() ? lines(o.getAsJsonObject("frasi")) : new HashMap<>();
        String shop = o.has("negozio") ? str(o, "negozio", null) : null;
        return new Profile(name, character, biome, job, accessories, requests, lines, shop);
    }

    private static Map<String, List<String>> lines(JsonObject o) {
        Map<String, List<String>> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            List<String> l = strings(e.getValue());
            if (!l.isEmpty()) {
                out.put(e.getKey().toLowerCase(Locale.ROOT), l);
            }
        }
        return out;
    }

    private static List<String> strings(@Nullable JsonElement e) {
        List<String> out = new ArrayList<>();
        if (e == null || e.isJsonNull()) {
            return out;
        }
        if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) {
                if (x.isJsonPrimitive() && !x.getAsString().isBlank()) {
                    out.add(x.getAsString());
                }
            }
        } else if (e.isJsonPrimitive() && !e.getAsString().isBlank()) {
            out.add(e.getAsString());
        }
        return out;
    }

    private static @Nullable JsonObject obj(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : null;
    }

    private static String str(JsonObject o, String key, String fallback) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : fallback;
    }

    // ---------------------------------------------------------------------------------------------- use

    public int price(Sweet sweet) {
        return prices.getOrDefault(sweet, sweet.defaultPrice);
    }

    public @Nullable Profile special(String key) {
        return specials.get(key);
    }

    public @Nullable Profile byName(String name) {
        for (Profile p : customers) {
            if (p.name.equals(name)) {
                return p;
            }
        }
        for (Profile p : specials.values()) {
            if (p.name.equals(name)) {
                return p;
            }
        }
        return null;
    }

    /** Up to {@code count} different customers, in random order. */
    public List<Profile> pick(int count, RandomSource random, List<String> avoid) {
        List<Profile> pool = new ArrayList<>();
        for (Profile p : customers) {
            if (!avoid.contains(p.name)) {
                pool.add(p);
            }
        }
        if (pool.size() < count) {
            pool = new ArrayList<>(customers);
        }
        Collections.shuffle(pool, new java.util.Random(random.nextLong()));
        return pool.subList(0, Math.min(count, pool.size()));
    }

    /** What a customer asks for. */
    public Request request(@Nullable Profile profile, RandomSource random) {
        if (profile != null && !profile.requests.isEmpty()) {
            return profile.requests.get(random.nextInt(profile.requests.size()));
        }
        Sweet sweet = Sweet.values()[random.nextInt(Sweet.values().length)];
        List<String> phrases = requests.get(sweet);
        String phrase = phrases == null || phrases.isEmpty() ? "Vorrei " + sweet.nameIt.toLowerCase(Locale.ROOT) + ", per favore." : any(phrases, random);
        return new Request(phrase, sweet);
    }

    /** A line of a customer: their own, or their character's, or a cheerful one. */
    public String line(@Nullable Profile profile, String key, RandomSource random) {
        List<String> pool = profile != null ? profile.lines.get(key) : null;
        if ((pool == null || pool.isEmpty()) && profile != null) {
            pool = characters.getOrDefault(profile.character, Map.of()).get(key);
        }
        if (pool == null || pool.isEmpty()) {
            pool = characters.getOrDefault("allegro", Map.of()).get(key);
        }
        return pool == null || pool.isEmpty() ? "" : any(pool, random);
    }

    /** A line of a character (by character name). */
    public String characterLine(String character, String key, RandomSource random) {
        List<String> pool = characters.getOrDefault(character, Map.of()).get(key);
        if (pool == null || pool.isEmpty()) {
            pool = characters.getOrDefault("allegro", Map.of()).get(key);
        }
        return pool == null || pool.isEmpty() ? "" : any(pool, random);
    }

    public String effectLine(Sweet sweet, RandomSource random) {
        List<String> pool = effectLines.get(sweet);
        return pool == null || pool.isEmpty() ? "" : any(pool, random);
    }

    public static String any(List<String> list, RandomSource random) {
        return list.get(random.nextInt(list.size()));
    }

    /** Puts the names in a line: {nome}, {dolce}, {prezzo}, {venditore}, {negozio}. */
    public static String fill(String line, String name, @Nullable Sweet sweet, long price, String seller, String shop) {
        return line.replace("{nome}", name)
                .replace("{dolce}", sweet == null ? "dolce" : sweet.nameIt)
                .replace("{prezzo}", price + " €")
                .replace("{venditore}", seller)
                .replace("{negozio}", shop);
    }
}
