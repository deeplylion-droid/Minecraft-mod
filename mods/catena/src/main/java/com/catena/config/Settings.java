package com.catena.config;

import com.catena.Catena;
import com.catena.game.Match;
import com.catena.mishap.Mishap;
import com.google.gson.JsonArray;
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
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The rules, {@code config/catena/catena.json}: written the first time from the jar (with its notes), read again by
 * itself when it changes. A mistake never stops the game: the value of the jar's file is used and whoever started the
 * race is told in chat.
 */
public final class Settings {
    // the chain
    public double length = 6.0;
    public boolean yank = true;
    public double yankCooldown = 6.0;
    public double yankForce = 1.0;
    public boolean trip = true;
    public double tripDamage = 3.0;
    // death
    public boolean sharedDeath = true;
    public double respawnSeconds = 4.0;
    public List<String> blame = List.of("Tutta colpa di %s.");
    public List<String> murder = List.of("%s ha ammazzato il suo compagno.");
    // the race
    public boolean guide = true;
    public boolean shipNames = true;
    public boolean latePlay;
    // mishaps
    public boolean mishaps = true;
    public double everyMinutes = 6.0;
    private final Map<Mishap, Double> seconds = new EnumMap<>(Mishap.class);

    /** What was wrong in the file, in Italian. */
    public final List<String> problems = new ArrayList<>();

    private static final String JAR_FILE = "/catena/catena.json";
    private static Settings current = new Settings();
    private static long stamp = -1;
    private static int checkTimer;

    private Settings() {
    }

    public static Settings get() {
        return current;
    }

    /** How long a mishap lasts, in ticks (0 = it never happens). */
    public int ticks(Mishap m) {
        return (int) Math.round(this.seconds.getOrDefault(m, 0.0) * 20.0);
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> load());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++checkTimer >= 60) {
                checkTimer = 0;
                if (changed()) {
                    double before = current.length;
                    load();
                    Match.settingsChanged(server, before);
                }
            }
        });
    }

    // ------------------------------------------------------------------ the file

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("catena").resolve("catena.json");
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
        base.read(HandJson.read(jarText()), new Settings());
        base.problems.clear();
        Settings out = new Settings();
        Path path = file();
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, jarText(), StandardCharsets.UTF_8);
                Catena.LOG.info("Wrote the default settings {}", path);
            }
            stamp = Files.getLastModifiedTime(path).toMillis();
            out.read(HandJson.read(text(path)), base);
        } catch (IOException | RuntimeException e) {
            Catena.LOG.error("Could not read the settings {}", path, e);
            out = base;
            out.problems.add("catena.json non si legge (" + reason(e) + "): uso le regole di partenza finché non lo correggi");
        }
        current = out;
        Catena.LOG.info("Settings read: chain {}, mishaps {} every {} minutes, {} problems", out.length, out.mishaps ? "on" : "off", out.everyMinutes,
                out.problems.size());
        for (String p : out.problems) {
            Catena.LOG.warn("catena.json: {}", p);
        }
    }

    /** Puts the jar's file back (the old one is kept as {@code catena.json.vecchio}). */
    public static void restore() throws IOException {
        Path path = file();
        Files.createDirectories(path.getParent());
        if (Files.exists(path)) {
            Files.copy(path, path.resolveSibling("catena.json.vecchio"), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(path, jarText(), StandardCharsets.UTF_8);
        load();
    }

    /** "at line 12 column 5 path $.morte" in words. */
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

    private void read(JsonObject root, Settings base) {
        Reader chain = new Reader(root, "catena");
        this.length = chain.number("lunghezza", base.length, 2.0, 32.0);
        this.yank = chain.flag("strattone", base.yank);
        this.yankCooldown = chain.number("strattone_ricarica", base.yankCooldown, 0.0, 600.0);
        this.yankForce = chain.number("strattone_forza", base.yankForce, 0.1, 5.0);
        this.trip = chain.flag("sgambetto", base.trip);
        this.tripDamage = chain.number("sgambetto_danno", base.tripDamage, 0.0, 100.0);
        chain.done();
        Reader death = new Reader(root, "morte");
        this.sharedDeath = death.flag("condivisa", base.sharedDeath);
        this.respawnSeconds = death.number("secondi", base.respawnSeconds, 1.0, 60.0);
        this.blame = death.lines("frasi", base.blame);
        this.murder = death.lines("frasi_assassino", base.murder);
        death.done();
        Reader race = new Reader(root, "gara");
        this.guide = race.flag("guida", base.guide);
        this.shipNames = race.flag("nomi_fusi", base.shipNames);
        this.latePlay = race.choice("chi_entra_dopo", base.latePlay, "gioca", "guarda");
        race.done();
        Reader mis = new Reader(root, "imprevisti");
        this.mishaps = mis.flag("attivi", base.mishaps);
        this.everyMinutes = mis.number("ogni_minuti", base.everyMinutes, 0.5, 600.0);
        for (Mishap m : Mishap.values()) {
            this.seconds.put(m, mis.number(m.id, base.seconds.getOrDefault(m, 60.0), 0.0, 3600.0));
        }
        mis.done();
        for (String key : root.keySet()) {
            if (!Set.of("catena", "morte", "gara", "imprevisti").contains(key) && !note(key)) {
                this.problems.add("«" + key + "» non è una parte del file (ci sono: catena, morte, gara, imprevisti)");
            }
        }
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
            this.known.add(key);
            JsonElement e = this.o.get(key);
            if (e == null) {
                return other;
            }
            String s = e.isJsonPrimitive() ? e.getAsString().toLowerCase(java.util.Locale.ROOT) : "";
            if (s.equals("true") || s.equals("si") || s.equals("sì")) {
                return true;
            }
            if (s.equals("false") || s.equals("no")) {
                return false;
            }
            this.wrong(key, "deve essere true o false, uso " + other);
            return other;
        }

        boolean choice(String key, boolean other, String yes, String no) {
            this.known.add(key);
            JsonElement e = this.o.get(key);
            if (e == null) {
                return other;
            }
            String s = e.isJsonPrimitive() ? e.getAsString().toLowerCase(java.util.Locale.ROOT) : "";
            if (s.equals(yes)) {
                return true;
            }
            if (s.equals(no)) {
                return false;
            }
            this.wrong(key, "deve essere \"" + yes + "\" o \"" + no + "\"");
            return other;
        }

        List<String> lines(String key, List<String> other) {
            this.known.add(key);
            JsonElement e = this.o.get(key);
            if (e == null) {
                return other;
            }
            if (!e.isJsonArray()) {
                this.wrong(key, "deve essere un elenco tra parentesi quadre [ ]");
                return other;
            }
            JsonArray a = e.getAsJsonArray();
            List<String> out = new ArrayList<>();
            for (JsonElement x : a) {
                if (x.isJsonPrimitive() && !x.getAsString().isBlank()) {
                    out.add(x.getAsString());
                }
            }
            return out.isEmpty() ? List.of("") : out;
        }

        void done() {
            for (String key : this.o.keySet()) {
                if (!this.known.contains(key) && !note(key)) {
                    this.wrong(key, "questa voce non esiste (ci sono: " + String.join(", ", this.known) + ")");
                }
            }
        }
    }

    private static String shown(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
