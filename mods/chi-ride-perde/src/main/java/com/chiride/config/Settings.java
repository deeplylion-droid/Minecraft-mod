package com.chiride.config;

import com.chiride.game.Temptation;
import com.chiride.voice.Severity;
import java.util.EnumSet;
import com.chiride.ChiRide;
import com.chiride.game.Match;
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
 * The rules, {@code config/chiride/chiride.json}: written the first time from the jar (with its notes), read again by
 * itself when it changes. A mistake never stops the game: the value of the jar's file is used and whoever started the
 * match is told in chat.
 */
public final class Settings {
    /** Hearts of everybody at the beginning. */
    public int hearts = 10;
    /** Who comes when the match is on plays (true) or watches. */
    public boolean latePlays = true;
    public boolean costume = true;
    public boolean guide = true;

    public Severity severity = Severity.NORMAL;
    /** How loud a voice must be to be listened to, from 0 to 100. */
    public double loud;
    /** Seconds after a laugh in which the same laugh goes on. */
    public double pause;

    public boolean replay = true;
    /** Seconds to vote (0 = nobody votes). */
    public double voteSeconds;
    public boolean accuse = true;
    /** Wrong accusations that cost a heart (0 = accusing is free). */
    public int cards;

    /** Seconds between one temptation and the next (0 = never), and how long each goes on. */
    public double temptEvery;
    public double temptFor;
    public final Set<Temptation> tempts = EnumSet.allOf(Temptation.class);
    /** Seconds between two temptations of the same ghost (0 = he cannot). */
    public double ghostEvery;

    /** What was wrong in the file, in Italian. */
    public final List<String> problems = new ArrayList<>();

    private static final String JAR_FILE = "/chiride/chiride.json";
    private static final Set<String> PARTS = Set.of("partita", "ascolto", "var", "tentazioni", "fantasmi");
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
                    Match.settingsChanged(server);
                }
            }
        });
    }

    // ------------------------------------------------------------------ the file

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("chiride").resolve("chiride.json");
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
                ChiRide.LOG.info("Wrote the default settings {}", path);
            }
            stamp = Files.getLastModifiedTime(path).toMillis();
            out.read(HandJson.read(text(path)), base);
        } catch (IOException | RuntimeException e) {
            ChiRide.LOG.error("Could not read the settings {}", path, e);
            out = base;
            out.problems.add("il file non si legge (" + reason(e) + "): uso le regole di partenza finché non lo correggi");
        }
        current = out;
        ChiRide.LOG.info("Settings read: {} hearts, severity {}, a temptation every {} s, {} problems", out.hearts, out.severity.id, shown(out.temptEvery), out.problems.size());
        for (String p : out.problems) {
            ChiRide.LOG.warn("chiride.json: {}", p);
        }
    }

    /** Puts the jar's file back (the old one is kept as {@code chiride.json.vecchio}). */
    public static void restore() throws IOException {
        Path path = file();
        Files.createDirectories(path.getParent());
        if (Files.exists(path)) {
            Files.copy(path, path.resolveSibling("chiride.json.vecchio"), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(path, jarText(), StandardCharsets.UTF_8);
        load();
    }

    /** Writes another severity into the file (only that word: notes and the rest stay as they are). False = it is not there. */
    public static boolean saveSeverity(Severity value) throws IOException {
        Path path = file();
        String text = text(path);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\"severita\"\\s*:\\s*)\"[^\"]*\"").matcher(text);
        if (!m.find()) {
            return false;
        }
        Files.writeString(path, text.substring(0, m.end(1)) + "\"" + value.id + "\"" + text.substring(m.end()), StandardCharsets.UTF_8);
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
        Reader match = new Reader(root, "partita");
        this.hearts = (int) match.number("cuori", from.hearts, 1.0, 20.0);
        this.latePlays = match.choice("chi_entra_dopo", from.latePlays, "gioca", "guarda");
        this.costume = match.flag("costume", from.costume);
        this.guide = match.flag("guida", from.guide);
        match.done();
        Reader ears = new Reader(root, "ascolto");
        this.severity = ears.severity("severita", from.severity);
        this.loud = ears.number("soglia", from.loud, 0.0, 100.0);
        this.pause = ears.number("pausa", from.pause, 1.0, 120.0);
        ears.done();
        Reader referee = new Reader(root, "var");
        this.replay = referee.flag("replay", from.replay);
        this.voteSeconds = referee.number("secondi", from.voteSeconds, 0.0, 60.0);
        this.accuse = referee.flag("accuse", from.accuse);
        this.cards = (int) referee.number("gialli", from.cards, 0.0, 20.0);
        referee.done();
        Reader tempt = new Reader(root, "tentazioni");
        this.temptEvery = tempt.number("ogni_secondi", from.temptEvery, 0.0, 7200.0);
        this.temptFor = tempt.number("durata", from.temptFor, 5.0, 600.0);
        for (Temptation t : Temptation.values()) {
            if (!tempt.flag(t.id, base == null || from.tempts.contains(t))) {
                this.tempts.remove(t);
            }
        }
        tempt.done();
        Reader ghosts = new Reader(root, "fantasmi");
        this.ghostEvery = ghosts.number("tentazione_ogni", from.ghostEvery, 0.0, 7200.0);
        ghosts.done();
        for (String key : root.keySet()) {
            if (!PARTS.contains(key) && !note(key)) {
                this.problems.add("«" + key + "» non è una parte del file (ci sono: partita, ascolto, var, tentazioni, fantasmi)");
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

        Severity severity(String key, Severity other) {
            this.known.add(key);
            JsonElement e = this.o.get(key);
            if (e == null) {
                return other;
            }
            Severity v = e.isJsonPrimitive() ? Severity.byName(e.getAsString().trim()) : null;
            if (v == null) {
                this.wrong(key, "deve essere facile, normale o severo, uso " + other.id);
                return other;
            }
            return v;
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
