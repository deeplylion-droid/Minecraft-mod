package com.disabilities.config;

import com.disabilities.Disabilities;
import com.disabilities.condition.Condition;
import com.disabilities.server.AllAtOnce;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;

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

/**
 * The rules of the "every disability at once" challenge, {@code config/disabilita/tutte.json}: written the first time
 * from the jar (with its notes), read again by itself when it changes. A mistake never stops the game: the starting
 * value is used and the operators are told in chat.
 */
public final class AllFile {
    public double turnSeconds = 120.0;
    public int perDeath = 1;
    public double gapSeconds = 8.0;
    public double slowest = 0.6;
    public boolean guide = true;
    /** Whether the sun can kill an albino in the challenge (otherwise it stops at two hearts). */
    public boolean sunKills = false;
    /** Conditions nobody gets (a mask). */
    public long left;

    public final List<String> problems = new ArrayList<>();

    private static final String JAR_FILE = "/disabilities/tutte.json";
    private static final Set<String> KNOWN = Set.of("secondi_turno", "tolte_a_ogni_morte", "secondi_tra_episodi", "velocita_minima", "il_sole_uccide", "guida", "escluse");
    private static AllFile current = new AllFile();
    private static long stamp = -1;
    private static int timer;

    private AllFile() {
    }

    public static AllFile get() {
        return current;
    }

    public int turnTicks() {
        return (int) Math.round(this.turnSeconds * 20.0);
    }

    public int gapTicks() {
        return (int) Math.round(this.gapSeconds * 20.0);
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> load());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++timer >= 60) {
                timer = 0;
                if (changed()) {
                    load();
                    AllAtOnce.fileChanged(server);
                }
            }
        });
    }

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("disabilita").resolve("tutte.json");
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
        try (InputStream in = AllFile.class.getResourceAsStream(JAR_FILE)) {
            return in == null ? "{}" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "{}";
        }
    }

    /** Reads the file (writing it first if it is not there). */
    public static void load() {
        AllFile out = new AllFile();
        Path path = file();
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, jarText(), StandardCharsets.UTF_8);
            }
            stamp = Files.getLastModifiedTime(path).toMillis();
            out.read(HandJson.read(text(path)));
        } catch (IOException | RuntimeException e) {
            Disabilities.LOGGER.error("Could not read {}", path, e);
            out = new AllFile();
            out.problems.add("tutte.json non si legge (" + reason(e) + "): uso i valori di partenza finché non lo correggi");
        }
        current = out;
        for (String p : out.problems) {
            Disabilities.LOGGER.warn("tutte.json: {}", p);
        }
    }

    /** Puts the jar's file back (the old one is kept as {@code tutte.json.vecchio}). */
    public static void restore() throws IOException {
        Path path = file();
        Files.createDirectories(path.getParent());
        if (Files.exists(path)) {
            Files.copy(path, path.resolveSibling("tutte.json.vecchio"), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(path, jarText(), StandardCharsets.UTF_8);
        load();
    }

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

    private void read(JsonObject o) {
        this.turnSeconds = this.number(o, "secondi_turno", this.turnSeconds, 10.0, 3600.0);
        this.perDeath = (int) Math.round(this.number(o, "tolte_a_ogni_morte", this.perDeath, 0.0, 33.0));
        this.gapSeconds = this.number(o, "secondi_tra_episodi", this.gapSeconds, 0.0, 600.0);
        this.slowest = this.number(o, "velocita_minima", this.slowest, 0.1, 1.0);
        this.guide = this.yes(o, "guida", this.guide);
        this.sunKills = this.yes(o, "il_sole_uccide", this.sunKills);
        JsonElement out = o.get("escluse");
        if (out != null) {
            if (!out.isJsonArray()) {
                this.problems.add("«escluse»: deve essere un elenco tra parentesi quadre [ ]");
            } else {
                for (JsonElement e : out.getAsJsonArray()) {
                    String name = e.isJsonPrimitive() ? e.getAsString() : "";
                    Condition c = Condition.byId(name.trim());
                    if (c == null) {
                        this.problems.add("«escluse»: non conosco «" + name + "»");
                    } else {
                        this.left |= c.bit();
                    }
                }
            }
        }
        for (String key : o.keySet()) {
            if (!KNOWN.contains(key) && !key.startsWith("_") && !key.equals("nota") && !key.equals("commento")) {
                this.problems.add("«" + key + "»: questa voce non esiste");
            }
        }
    }

    private boolean yes(JsonObject o, String key, boolean other) {
        JsonElement e = o.get(key);
        if (e == null) {
            return other;
        }
        String s = e.isJsonPrimitive() ? e.getAsString().trim().toLowerCase(Locale.ROOT) : "";
        if (Set.of("true", "si", "sì").contains(s)) {
            return true;
        }
        if (Set.of("false", "no").contains(s)) {
            return false;
        }
        this.problems.add("«" + key + "»: deve essere true o false, uso " + other);
        return other;
    }

    private double number(JsonObject o, String key, double other, double min, double max) {
        JsonElement e = o.get(key);
        if (e == null) {
            return other;
        }
        try {
            double v = e.getAsDouble();
            if (Double.isNaN(v) || v < min || v > max) {
                this.problems.add("«" + key + "»: deve essere tra " + shown(min) + " e " + shown(max) + ", uso " + shown(other));
                return other;
            }
            return v;
        } catch (RuntimeException x) {
            this.problems.add("«" + key + "»: deve essere un numero, uso " + shown(other));
            return other;
        }
    }

    private static String shown(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
