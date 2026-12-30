package com.vincoli.config;

import com.vincoli.Vincoli;
import com.vincoli.game.Match;
import com.vincoli.vincolo.Vincolo;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/**
 * The rules, {@code config/vincoli/vincoli.json}: written the first time from the jar (with its notes), read again by
 * itself when it changes. A mistake never stops the game: the value of the jar's file is used and whoever started the
 * match is told in chat.
 */
public final class Settings {
    /** Minutes between one change and the next (0 = never), when the command does not say it. */
    public double changeMinutes;
    public boolean latePlay = true;
    /** Seconds away from the server before somebody else does his job (0 = never). */
    public int coverSeconds = 60;
    public boolean guide = true;
    /** From how many players the fifth and the sixth job are dealt (0 = never). */
    public int useFrom = 5;
    public int openFrom = 6;
    /** Constraints for each player in the random game, and every how many changes there is one for all. */
    public int howMany = 1;
    public int groupEvery = 3;
    /** Those that may come out in the random game (bits). */
    public int drawn;
    private final Map<String, Double> numbers = new HashMap<>();

    /** What was wrong in the file, in Italian. */
    public final List<String> problems = new ArrayList<>();

    private static final String JAR_FILE = "/vincoli/vincoli.json";
    private static final Set<String> PARTS = Set.of("partita", "lavori", "caso", "numeri");
    private static final Map<String, double[]> RANGES = Map.of("lumaca_velocita", new double[]{0.1, 1.0}, "gigante_misura", new double[]{1.0, 6.0},
            "minuscolo_misura", new double[]{0.1, 1.0}, "minuscolo_danno", new double[]{0.0, 1.0}, "corda_blocchi", new double[]{2.0, 32.0},
            "mouse_alla_rovescia", new double[]{0.0, 1.0}, "danno_condiviso", new double[]{0.0, 1.0});
    private static Settings current = new Settings();
    private static long stamp = -1;
    private static int checkTimer;

    private Settings() {
    }

    public static Settings get() {
        return current;
    }

    /** One of the numbers of the last part of the file. */
    public double n(String key) {
        Double v = this.numbers.get(key);
        if (v == null) {
            throw new IllegalArgumentException("vincoli.json has no number called " + key);
        }
        return v;
    }

    public float f(String key) {
        return (float) this.n(key);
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
        return FabricLoader.getInstance().getConfigDir().resolve("vincoli").resolve("vincoli.json");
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
                Vincoli.LOG.info("Wrote the default settings {}", path);
            }
            stamp = Files.getLastModifiedTime(path).toMillis();
            out.read(HandJson.read(text(path)), base);
        } catch (IOException | RuntimeException e) {
            Vincoli.LOG.error("Could not read the settings {}", path, e);
            out = base;
            out.problems.add("il file non si legge (" + reason(e) + "): uso le regole di partenza finché non lo correggi");
        }
        current = out;
        Vincoli.LOG.info("Settings read: change every {} minutes, drawn at random: {}, {} problems", out.changeMinutes, Vincolo.ids(out.drawn), out.problems.size());
        for (String p : out.problems) {
            Vincoli.LOG.warn("vincoli.json: {}", p);
        }
    }

    /** Puts the jar's file back (the old one is kept as {@code vincoli.json.vecchio}). */
    public static void restore() throws IOException {
        Path path = file();
        Files.createDirectories(path.getParent());
        if (Files.exists(path)) {
            Files.copy(path, path.resolveSibling("vincoli.json.vecchio"), StandardCopyOption.REPLACE_EXISTING);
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
        this.changeMinutes = match.number("cambio_minuti", from.changeMinutes, 0.0, 1440.0);
        this.latePlay = match.choice("chi_entra_dopo", from.latePlay, "gioca", "guarda");
        this.coverSeconds = (int) match.number("supplente_secondi", from.coverSeconds, 0.0, 86400.0);
        this.guide = match.flag("guida", from.guide);
        match.done();
        Reader jobs = new Reader(root, "lavori");
        this.useFrom = (int) jobs.number("solo_usare_da", from.useFrom, 0.0, 100.0);
        this.openFrom = (int) jobs.number("solo_aprire_da", from.openFrom, 0.0, 100.0);
        jobs.done();
        Reader random = new Reader(root, "caso");
        this.howMany = (int) random.number("quanti", from.howMany, 1.0, 3.0);
        this.groupEvery = (int) random.number("di_gruppo_ogni", from.groupEvery, 0.0, 1000.0);
        int out = 0;
        for (Vincolo v : Vincolo.values()) {
            if (!v.isJob() && random.flag(v.id, base == null || v.in(base.drawn))) {
                out |= v.bit();
            }
        }
        this.drawn = out;
        random.done();
        Reader num = new Reader(root, "numeri");
        if (base == null) {
            for (String key : num.o.keySet()) {
                this.numbers.put(key, num.number(key, 0.0, 0.0, 10000.0));
            }
        } else {
            for (Map.Entry<String, Double> e : new java.util.TreeMap<>(base.numbers).entrySet()) {
                double[] range = RANGES.getOrDefault(e.getKey(), new double[]{0.0, 10000.0});
                this.numbers.put(e.getKey(), num.number(e.getKey(), e.getValue(), range[0], range[1]));
            }
        }
        num.done();
        for (String key : root.keySet()) {
            if (!PARTS.contains(key) && !note(key)) {
                this.problems.add("«" + key + "» non è una parte del file (ci sono: partita, lavori, caso, numeri)");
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
