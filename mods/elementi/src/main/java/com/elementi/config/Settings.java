package com.elementi.config;

import com.elementi.Elementi;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.element.Power;
import com.elementi.game.Match;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The rules, {@code config/elementi/elementi.json}: written the first time from the jar (with its notes), read again by
 * itself when it changes. A mistake never stops the game: the value of the jar's file is used and whoever started the
 * match is told in chat.
 */
public final class Settings {
    public double swapMinutes;
    public boolean latePlay = true;
    public boolean onlyPowers;
    public boolean guide = true;
    private final Map<Power, Double> cooldowns = new EnumMap<>(Power.class);
    private final Set<Element> gifts = EnumSet.noneOf(Element.class);
    private final Set<Element> prices = EnumSet.noneOf(Element.class);
    private final Set<Exclusive> exclusives = EnumSet.noneOf(Exclusive.class);
    private final Map<String, Double> numbers = new HashMap<>();

    /** What was wrong in the file, in Italian. */
    public final List<String> problems = new ArrayList<>();

    private static final String JAR_FILE = "/elementi/elementi.json";
    private static final Set<String> PARTS = Set.of("partita", "ricariche", "vantaggi", "prezzi", "azioni_esclusive", "numeri");
    private static Settings current = new Settings();
    private static long stamp = -1;
    private static int checkTimer;

    private Settings() {
    }

    public static Settings get() {
        return current;
    }

    /** Ticks of recharge; less than zero = the power is off. */
    public int cooldown(Power p) {
        double s = this.cooldowns.getOrDefault(p, p.cooldown);
        return s < 0 ? -1 : (int) Math.round(s * 20.0);
    }

    public boolean gift(Element e) {
        return this.gifts.contains(e);
    }

    public boolean price(Element e) {
        return !this.onlyPowers && this.prices.contains(e);
    }

    public boolean exclusive(Exclusive e) {
        return this.exclusives.contains(e);
    }

    /** One of the numbers of the last part of the file. */
    public double n(String key) {
        Double v = this.numbers.get(key);
        if (v == null) {
            throw new IllegalArgumentException("elementi.json has no number called " + key);
        }
        return v;
    }

    public float f(String key) {
        return (float) this.n(key);
    }

    public int ticks(String key) {
        return (int) Math.round(this.n(key) * 20.0);
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> load());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++checkTimer >= 60) {
                checkTimer = 0;
                if (changed()) {
                    load();
                    Match.settingsChanged(server);
                }
            }
        });
    }

    // ------------------------------------------------------------------ the file

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("elementi").resolve("elementi.json");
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
        try (InputStream in = Settings.class.getResourceAsStream(JAR_FILE)) {
            return in == null ? "{}" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "{}";
        }
    }

    /** Reads the file (writing it first if it is not there). */
    public static void load() {
        Settings base = new Settings();
        base.read(HandJson.read(jarText()), null);
        base.problems.clear();
        Settings out = new Settings();
        Path path = file();
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, jarText(), StandardCharsets.UTF_8);
                Elementi.LOG.info("Wrote the default settings {}", path);
            }
            stamp = Files.getLastModifiedTime(path).toMillis();
            out.read(HandJson.read(text(path)), base);
        } catch (IOException | RuntimeException e) {
            Elementi.LOG.error("Could not read the settings {}", path, e);
            out = base;
            out.problems.add("elementi.json non si legge (" + reason(e) + "): uso le regole di partenza finché non lo correggi");
        }
        current = out;
        Elementi.LOG.info("Settings read: prices {}, exclusive actions {}, {} problems", out.onlyPowers ? "off" : out.prices, out.exclusives, out.problems.size());
        for (String p : out.problems) {
            Elementi.LOG.warn("elementi.json: {}", p);
        }
    }

    /** Puts the jar's file back (the old one is kept as {@code elementi.json.vecchio}). */
    public static void restore() throws IOException {
        Path path = file();
        Files.createDirectories(path.getParent());
        if (Files.exists(path)) {
            Files.copy(path, path.resolveSibling("elementi.json.vecchio"), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(path, jarText(), StandardCharsets.UTF_8);
        load();
    }

    /** "at line 12 column 5 path $.prezzi" in words. */
    private static String reason(Exception e) {
        String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        java.util.regex.Matcher line = java.util.regex.Pattern.compile("line (\\d+)").matcher(m);
        if (line.find()) {
            return "errore verso la riga " + line.group(1) + ": forse manca una virgola, una parentesi o una virgoletta";
        }
        return m;
    }

    /** UTF-8 with or without the mark, or the old "ANSI" of the Notepad. */
    private static String text(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1252"));
        }
    }

    // ------------------------------------------------------------------ the values

    /** {@code base} = where the values of what is missing or wrong come from (null = this is the jar's own file). */
    private void read(JsonObject root, Settings base) {
        Reader match = new Reader(root, "partita");
        this.swapMinutes = match.number("scambio_minuti", base == null ? 0.0 : base.swapMinutes, 0.0, 1440.0);
        this.latePlay = match.choice("chi_entra_dopo", base == null || base.latePlay, "gioca", "guarda");
        this.onlyPowers = match.flag("solo_poteri", base != null && base.onlyPowers);
        this.guide = match.flag("guida", base == null || base.guide);
        match.done();
        Reader cool = new Reader(root, "ricariche");
        for (Power p : Power.values()) {
            this.cooldowns.put(p, cool.number(p.id, base == null ? p.cooldown : base.cooldowns.get(p), -1.0, 3600.0));
        }
        cool.done();
        this.elements(new Reader(root, "vantaggi"), this.gifts, base == null ? null : base.gifts);
        this.elements(new Reader(root, "prezzi"), this.prices, base == null ? null : base.prices);
        Reader only = new Reader(root, "azioni_esclusive");
        for (Exclusive x : Exclusive.values()) {
            if (only.flag(x.id, base == null || base.exclusives.contains(x))) {
                this.exclusives.add(x);
            }
        }
        only.done();
        Reader num = new Reader(root, "numeri");
        if (base == null) {
            for (String key : num.o.keySet()) {
                this.numbers.put(key, num.number(key, 0.0, 0.0, 10000.0));
            }
        } else {
            for (Map.Entry<String, Double> e : new java.util.TreeMap<>(base.numbers).entrySet()) {
                this.numbers.put(e.getKey(), num.number(e.getKey(), e.getValue(), 0.0, 10000.0));
            }
        }
        num.done();
        for (String key : root.keySet()) {
            if (!PARTS.contains(key) && !note(key)) {
                this.problems.add("«" + key + "» non è una parte del file (ci sono: partita, ricariche, vantaggi, prezzi, azioni_esclusive, numeri)");
            }
        }
    }

    private void elements(Reader r, Set<Element> into, Set<Element> base) {
        for (Element e : Element.values()) {
            if (r.flag(e.id, base == null || base.contains(e))) {
                into.add(e);
            }
        }
        r.done();
    }

    private static boolean note(String key) {
        return key.startsWith("_") || key.equals("nota") || key.equals("commento");
    }

    /** One part of the file; every wrong value becomes a line in {@link #problems} and the starting value. */
    private final class Reader {
        private final String part;
        private final JsonObject o;
        private final List<String> known = new ArrayList<>();

        Reader(JsonObject root, String part) {
            this.part = part;
            JsonElement e = root.get(part);
            if (e != null && !e.isJsonObject()) {
                Settings.this.problems.add("«" + part + "» deve essere un blocco tra parentesi graffe { }");
                e = null;
            }
            this.o = e == null ? new JsonObject() : e.getAsJsonObject();
        }

        private void wrong(String key, String what) {
            Settings.this.problems.add(this.part + ", «" + key + "»: " + what);
        }

        double number(String key, double other, double min, double max) {
            this.known.add(key);
            JsonElement e = this.o.get(key);
            if (e == null) {
                return other;
            }
            try {
                double v = e.getAsDouble();
                if (Double.isNaN(v) || v < min || v > max) {
                    this.wrong(key, "deve essere tra " + shown(min) + " e " + shown(max) + ", uso " + shown(other));
                    return other;
                }
                return v;
            } catch (RuntimeException x) {
                this.wrong(key, "deve essere un numero, uso " + shown(other));
                return other;
            }
        }

        boolean flag(String key, boolean other) {
            return this.choice(key, other, "true", "false");
        }

        boolean choice(String key, boolean other, String yes, String no) {
            this.known.add(key);
            JsonElement e = this.o.get(key);
            if (e == null) {
                return other;
            }
            String s = e.isJsonPrimitive() ? e.getAsString().trim().toLowerCase(Locale.ROOT) : "";
            if (s.equals(yes) || yes.equals("true") && (s.equals("si") || s.equals("sì"))) {
                return true;
            }
            if (s.equals(no) || no.equals("false") && s.equals("no")) {
                return false;
            }
            this.wrong(key, "deve essere " + yes + " o " + no + ", uso " + (other ? yes : no));
            return other;
        }

        void done() {
            for (String key : this.o.keySet()) {
                if (!this.known.contains(key) && !note(key)) {
                    this.wrong(key, "questa voce non esiste");
                }
            }
        }
    }

    private static String shown(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
