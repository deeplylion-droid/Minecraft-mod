package com.ascensore.config;

import com.ascensore.Ascensore;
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
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/**
 * The rules, {@code config/ascensore/ascensore.json}: written the first time from the jar (with its notes), read again by itself when it changes. A
 * mistake never stops the game: the value of the jar's file is used and whoever started the run is told in chat.
 */
public final class Settings {
    /** Floors to go down and minutes it should take, when nobody makes mistakes. */
    public int floors = 50;
    public double minutes = 20.0;
    /** facile, normale, difficile. */
    public String difficulty = "normale";
    /** What happens when a person is left outside: niente, risali, perdi. */
    public String abandoned = "risali";
    /** And how many floors the lift goes up (0 = by how many they are). */
    public int floorsUp = 0;
    /** The ready skins of the jar, and how often the friends' ones come (0 = never, 1 = as the others, 3 = three times as much). */
    public boolean jarSkins = true;
    public double ownWeight = 2.0;
    /** Copies of the players themselves among who comes. */
    public boolean doubles = true;
    /** The special floors. */
    public boolean specials = true;
    /** The jump-scare when something gets in. */
    public boolean scare = true;
    public double scareVolume = 1.0;
    /** Ticks the doors take to shut. */
    public double doorSeconds = 1.7;

    /** What was wrong in the file, in Italian. */
    public final List<String> problems = new ArrayList<>();

    private static final String JAR_FILE = "/ascensore/ascensore.json";
    private static final Set<String> PARTS = Set.of("partita", "persone", "paura");
    private static Settings current = new Settings();
    private static long stamp = -1;
    private static int checkTimer;

    private Settings() {
    }

    public static Settings get() {
        return current;
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> load());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++checkTimer >= 60) {
                checkTimer = 0;
                if (changed()) {
                    load();
                }
            }
        });
    }

    // ------------------------------------------------------------------ the file

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("ascensore");
    }

    public static Path file() {
        return folder().resolve("ascensore.json");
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
                Ascensore.LOG.info("Wrote the default settings {}", path);
            }
            stamp = Files.getLastModifiedTime(path).toMillis();
            out.read(HandJson.read(text(path)), base);
        } catch (IOException | RuntimeException e) {
            Ascensore.LOG.error("Could not read the settings {}", path, e);
            out = base;
            out.problems.add("il file non si legge (" + reason(e) + "): uso le regole di partenza finché non lo correggi");
        }
        current = out;
        Ascensore.LOG.info("Settings read: {} floors in {} minutes, {}, {} problems", out.floors, out.minutes, out.difficulty, out.problems.size());
        for (String p : out.problems) {
            Ascensore.LOG.warn("ascensore.json: {}", p);
        }
    }

    /** Puts the jar's file back (the old one is kept as {@code ascensore.json.vecchio}). */
    public static void restore() throws IOException {
        Path path = file();
        Files.createDirectories(path.getParent());
        if (Files.exists(path)) {
            Files.copy(path, path.resolveSibling("ascensore.json.vecchio"), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(path, jarText(), StandardCharsets.UTF_8);
        load();
    }

    /** "at line 12 column 5 path $.numeri" in words. */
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
    private void read(JsonObject root, @Nullable Settings base) {
        Settings from = base == null ? this : base;
        Reader match = new Reader(root, "partita");
        this.floors = (int) match.number("piani", from.floors, 3.0, 99.0);
        this.minutes = match.number("minuti", from.minutes, 1.0, 240.0);
        this.difficulty = match.word("difficolta", from.difficulty, "facile", "normale", "difficile");
        this.abandoned = match.word("se_lasci_fuori_una_persona", from.abandoned, "niente", "risali", "perdi");
        this.floorsUp = (int) match.number("piani_da_risalire", from.floorsUp, 0.0, 20.0);
        this.specials = match.flag("piani_speciali", from.specials);
        this.doorSeconds = match.number("secondi_per_chiudere_le_porte", from.doorSeconds, 0.5, 6.0);
        match.done();
        Reader people = new Reader(root, "persone");
        this.jarSkins = people.flag("skin_della_mod", from.jarSkins);
        this.ownWeight = people.number("quanto_spesso_le_vostre", from.ownWeight, 0.0, 20.0);
        this.doubles = people.flag("copie_dei_giocatori", from.doubles);
        people.done();
        Reader fear = new Reader(root, "paura");
        this.scare = fear.flag("mostro_in_faccia", from.scare);
        this.scareVolume = fear.number("volume_urlo", from.scareVolume, 0.0, 1.0);
        fear.done();
        for (String key : root.keySet()) {
            if (!PARTS.contains(key) && !note(key)) {
                this.problems.add("«" + key + "» non è una parte del file (ci sono: partita, persone, paura)");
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
            return this.choice(key, other, "true", "false");
        }

        String word(String key, String other, String... words) {
            this.known.add(key);
            JsonElement e = this.o.get(key);
            if (e == null) {
                return other;
            }
            String s = e.isJsonPrimitive() ? e.getAsString().trim().toLowerCase(Locale.ROOT) : "";
            for (String w : words) {
                if (w.equals(s)) {
                    return w;
                }
            }
            this.wrong(key, "deve essere una di queste parole: " + String.join(", ", words) + "; uso " + other);
            return other;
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
