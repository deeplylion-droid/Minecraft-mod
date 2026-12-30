package com.canta.config;

import com.canta.Canta;
import com.canta.game.Show;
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
 * The rules, {@code config/canta/canta.json}: written the first time from the jar (with its notes), read again by
 * itself when it changes. A mistake never stops the game: the value of the jar's file is used and whoever started the
 * show is told in chat.
 */
public final class Settings {
    /** Who moves in the red cannot move at all, instead of losing a heart. */
    public boolean block;
    /** The singer can always move. */
    public boolean singerFree = true;
    /** What the bar calls her ("" = the name she has in Minecraft). */
    public String name = "";
    public boolean guide = true;

    /** Only singing counts (true), or any voice (false). */
    public boolean onlySinging = true;
    /** How loud she must be, from 0 to 100. */
    public double threshold;
    /** Seconds of song before the green, seconds of silence before the red. */
    public double greenAfter;
    public double redAfter;

    /** Hearts for each time, seconds before it counts, seconds between one and the next for who goes on walking. */
    public double hearts;
    public double grace;
    public double every;
    public boolean bolt = true;

    /** Seconds of silence before the audience boos, seconds of song that deserve a round of applause (0 = never). */
    public double booAfter;
    public double clapAfter;

    /** What was wrong in the file, in Italian. */
    public final List<String> problems = new ArrayList<>();

    private static final String JAR_FILE = "/canta/canta.json";
    private static final Set<String> PARTS = Set.of("partita", "voce", "multa", "pubblico");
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
                    Show.settingsChanged(server);
                }
            }
        });
    }

    // ------------------------------------------------------------------ the file

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("canta").resolve("canta.json");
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
                Canta.LOG.info("Wrote the default settings {}", path);
            }
            stamp = Files.getLastModifiedTime(path).toMillis();
            out.read(HandJson.read(text(path)), base);
        } catch (IOException | RuntimeException e) {
            Canta.LOG.error("Could not read the settings {}", path, e);
            out = base;
            out.problems.add("il file non si legge (" + reason(e) + "): uso le regole di partenza finché non lo correggi");
        }
        current = out;
        Canta.LOG.info("Settings read: {}, {} from level {}, {} problems", out.block ? "block" : "punish", out.onlySinging ? "only singing" : "any voice", out.threshold, out.problems.size());
        for (String p : out.problems) {
            Canta.LOG.warn("canta.json: {}", p);
        }
    }

    /** Puts the jar's file back (the old one is kept as {@code canta.json.vecchio}). */
    public static void restore() throws IOException {
        Path path = file();
        Files.createDirectories(path.getParent());
        if (Files.exists(path)) {
            Files.copy(path, path.resolveSibling("canta.json.vecchio"), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(path, jarText(), StandardCharsets.UTF_8);
        load();
    }

    /** Writes the new threshold into the file (only that number: notes and the rest stay as they are). False = it is not there. */
    public static boolean saveThreshold(double value) throws IOException {
        Path path = file();
        String text = text(path);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\"soglia\"\\s*:\\s*)[-0-9.]+").matcher(text);
        if (!m.find()) {
            return false;
        }
        Files.writeString(path, text.substring(0, m.end(1)) + shown(value) + text.substring(m.end()), StandardCharsets.UTF_8);
        load();
        return true;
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
        Reader show = new Reader(root, "partita");
        this.block = show.choice("modalita", from.block, "blocca", "punisci");
        this.singerFree = show.flag("cantante_esente", from.singerFree);
        this.name = show.words("nome", from.name);
        this.guide = show.flag("guida", from.guide);
        show.done();
        Reader voice = new Reader(root, "voce");
        this.onlySinging = voice.choice("riconosci", from.onlySinging, "canto", "voce");
        this.threshold = voice.number("soglia", from.threshold, 0.0, 100.0);
        this.greenAfter = voice.number("verde_dopo", from.greenAfter, 0.1, 5.0);
        this.redAfter = voice.number("rosso_dopo", from.redAfter, 0.1, 10.0);
        voice.done();
        Reader fine = new Reader(root, "multa");
        this.hearts = fine.number("cuori", from.hearts, 0.0, 20.0);
        this.grace = fine.number("tolleranza", from.grace, 0.0, 10.0);
        this.every = fine.number("ogni_secondi", from.every, 0.25, 60.0);
        this.bolt = fine.flag("fulmine", from.bolt);
        fine.done();
        Reader audience = new Reader(root, "pubblico");
        this.booAfter = audience.number("fischi_dopo", from.booAfter, 0.0, 3600.0);
        this.clapAfter = audience.number("applausi_dopo", from.clapAfter, 0.0, 3600.0);
        audience.done();
        for (String key : root.keySet()) {
            if (!PARTS.contains(key) && !note(key)) {
                this.problems.add("«" + key + "» non è una parte del file (ci sono: partita, voce, multa, pubblico)");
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

        String words(String key, String other) {
            this.known.add(key);
            JsonElement e = this.o.get(key);
            if (e == null) {
                return other;
            }
            if (!e.isJsonPrimitive()) {
                this.wrong(key, "deve essere un testo tra virgolette");
                return other;
            }
            String s = e.getAsString().trim();
            if (s.length() > 24) {
                this.wrong(key, "al massimo 24 lettere, taglio il resto");
                s = s.substring(0, 24);
            }
            return s;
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
