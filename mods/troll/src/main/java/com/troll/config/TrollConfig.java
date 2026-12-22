package com.troll.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.troll.Troll;
import com.troll.power.Power;
import io.netty.buffer.ByteBuf;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The character file, config/troll/troll.json: the name of the character, his colours, every power
 * (on or off, name on the wheel, recharge and duration in seconds, a few numbers of its own), the
 * antivirus and the finale. Written the first time with the defaults, read again by /troll ricarica
 * and by itself when the file changes. The server sends it to every client.
 */
public record TrollConfig(String name, int color, int color2, boolean crown, boolean formAtStart, double range,
                          List<PowerCfg> powers, int lagSeconds, boolean invertMouse, int ghostDepth, float ghostSink,
                          int decoys, int floatStrength, boolean softLanding,
                          int antivirusSeconds, boolean antivirusReveals, boolean finale, int finaleHits) {

    /** One power: on or off, its name on the wheel, recharge and duration (ticks). */
    public record PowerCfg(boolean active, String name, String hint, int cooldown, int duration) {
    }

    public static final int VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static TrollConfig current = defaults();
    private static long lastModified = -1;
    private static int checkIn;

    public static TrollConfig get() {
        return current;
    }

    public PowerCfg power(Power p) {
        return this.powers.get(p.ordinal());
    }

    public static TrollConfig defaults() {
        List<PowerCfg> list = new ArrayList<>();
        for (Power p : Power.ALL) {
            list.add(new PowerCfg(true, p.defaultName, p.defaultHint, p.defaultCooldown * 20, p.defaultDuration * 20));
        }
        return new TrollConfig("Re Glitch", 0xC040FF, 0x30F0FF, true, false, 40.0, List.copyOf(list), 5, true, 6, 1.2F, 1, 1, true,
                30, true, true, 8);
    }

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("troll").resolve("troll.json");
    }

    /** Reads the file (writing it first if it is not there). Returns an error to show, or null. */
    public static String load() {
        Path path = file();
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                    GSON.toJson(toJson(defaults()), w);
                }
                Troll.LOGGER.info("Wrote the default character file {}", path);
            }
            lastModified = Files.getLastModifiedTime(path).toMillis();
            JsonObject root;
            try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(r).getAsJsonObject();
            }
            current = fromJson(root);
            Troll.LOGGER.info("Character file read: {} ({} powers on)", current.name(),
                    current.powers().stream().filter(PowerCfg::active).count());
            return null;
        } catch (IOException | RuntimeException e) {
            Troll.LOGGER.error("Could not read the character file {}", path, e);
            return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
    }

    /** Called every tick on the server: reads the file again when it changed. True when it did. */
    public static boolean pollChanges() {
        if (--checkIn > 0) {
            return false;
        }
        checkIn = 100;
        Path path = file();
        try {
            if (Files.exists(path) && Files.getLastModifiedTime(path).toMillis() != lastModified) {
                return load() == null;
            }
        } catch (IOException ignored) {
        }
        return false;
    }

    // ------------------------------------------------------------------ json

    private static JsonObject toJson(TrollConfig c) {
        JsonObject root = new JsonObject();
        root.addProperty("_info", "File del personaggio della mod Troll. Cambia nome, colori e poteri (secondi), salva: "
                + "la mod lo rilegge da sola (o /troll ricarica). Per tornare ai valori di partenza cancella il file.");
        root.addProperty("versione", VERSION);
        JsonObject who = new JsonObject();
        who.addProperty("nome", c.name);
        who.addProperty("colore", hex(c.color));
        who.addProperty("colore2", hex(c.color2));
        who.addProperty("corona", c.crown);
        who.addProperty("forma_visibile_all_inizio", c.formAtStart);
        who.addProperty("_forma", "La forma glitch (corona e pixel corrotti) si mostra e si nasconde dal centro della ruota.");
        root.add("personaggio", who);
        root.addProperty("distanza_bersaglio", tidy(c.range));
        JsonObject powers = new JsonObject();
        for (Power p : Power.ALL) {
            PowerCfg pc = c.power(p);
            JsonObject o = new JsonObject();
            o.addProperty("attivo", pc.active);
            o.addProperty("nome", pc.name);
            o.addProperty("descrizione", pc.hint);
            o.addProperty("ricarica", tidy(pc.cooldown / 20.0));
            if (p.defaultDuration > 0) {
                o.addProperty("durata", tidy(pc.duration / 20.0));
            }
            switch (p) {
                case LAG -> o.addProperty("secondi_indietro", c.lagSeconds);
                case INVERTITI -> o.addProperty("inverti_anche_il_mouse", c.invertMouse);
                case FANTASMA -> {
                    o.addProperty("profondita_massima", c.ghostDepth);
                    o.addProperty("velocita_affondo", c.ghostSink);
                }
                case COPIA -> o.addProperty("quante", c.decoys);
                case FLUTTUA -> {
                    o.addProperty("forza", c.floatStrength);
                    o.addProperty("atterraggio_morbido", c.softLanding);
                }
                default -> {
                }
            }
            powers.add(p.id, o);
        }
        root.add("poteri", powers);
        JsonObject av = new JsonObject();
        av.addProperty("durata", c.antivirusSeconds);
        av.addProperty("vede_il_re_invisibile_e_le_copie", c.antivirusReveals);
        root.add("antivirus", av);
        JsonObject fin = new JsonObject();
        fin.addProperty("attivo", c.finale);
        fin.addProperty("colpi_per_ripulire", c.finaleHits);
        fin.addProperty("_info", "Chi ha l'antivirus attivo e colpisce il re lo ripulisce un po': a zero il re perde i poteri.");
        root.add("finale", fin);
        return root;
    }

    private static TrollConfig fromJson(JsonObject root) {
        TrollConfig d = defaults();
        JsonObject who = obj(root, "personaggio");
        String name = str(who, "nome", d.name);
        int color = color(str(who, "colore", hex(d.color)), d.color);
        int color2 = color(str(who, "colore2", hex(d.color2)), d.color2);
        boolean crown = bool(who, "corona", d.crown);
        boolean formAtStart = bool(who, "forma_visibile_all_inizio", d.formAtStart);
        double range = Math.max(4.0, Math.min(128.0, num(root, "distanza_bersaglio", d.range)));
        JsonObject powers = obj(root, "poteri");
        List<PowerCfg> list = new ArrayList<>();
        int lag = d.lagSeconds;
        boolean mouse = d.invertMouse;
        int depth = d.ghostDepth;
        float sink = d.ghostSink;
        int decoys = d.decoys;
        int strength = d.floatStrength;
        boolean soft = d.softLanding;
        for (Power p : Power.ALL) {
            PowerCfg def = d.power(p);
            JsonObject o = obj(powers, p.id);
            int cooldown = (int) Math.round(Math.max(0.0, num(o, "ricarica", def.cooldown / 20.0)) * 20.0);
            int duration = (int) Math.round(Math.max(0.5, num(o, "durata", def.duration / 20.0)) * 20.0);
            if (p.defaultDuration == 0) {
                duration = 0;
            }
            list.add(new PowerCfg(bool(o, "attivo", def.active), str(o, "nome", def.name), str(o, "descrizione", def.hint), cooldown, duration));
            switch (p) {
                case LAG -> lag = (int) clamp(num(o, "secondi_indietro", lag), 1, 15);
                case INVERTITI -> mouse = bool(o, "inverti_anche_il_mouse", mouse);
                case FANTASMA -> {
                    depth = (int) clamp(num(o, "profondita_massima", depth), 1, 30);
                    sink = (float) clamp(num(o, "velocita_affondo", sink), 0.2, 6.0);
                }
                case COPIA -> decoys = (int) clamp(num(o, "quante", decoys), 1, 6);
                case FLUTTUA -> {
                    strength = (int) clamp(num(o, "forza", strength), 1, 5);
                    soft = bool(o, "atterraggio_morbido", soft);
                }
                default -> {
                }
            }
        }
        JsonObject av = obj(root, "antivirus");
        JsonObject fin = obj(root, "finale");
        return new TrollConfig(name, color, color2, crown, formAtStart, range, List.copyOf(list), lag, mouse, depth, sink, decoys, strength, soft,
                (int) clamp(num(av, "durata", d.antivirusSeconds), 1, 600), bool(av, "vede_il_re_invisibile_e_le_copie", d.antivirusReveals),
                bool(fin, "attivo", d.finale), (int) clamp(num(fin, "colpi_per_ripulire", d.finaleHits), 1, 200));
    }

    private static JsonObject obj(JsonObject o, String key) {
        JsonElement e = o == null ? null : o.get(key);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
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
            return def;
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    private static int color(String s, int def) {
        try {
            String t = s.trim();
            if (t.startsWith("#")) {
                t = t.substring(1);
            }
            return Integer.parseInt(t, 16) & 0xFFFFFF;
        } catch (RuntimeException e) {
            return def;
        }
    }

    // ------------------------------------------------------------------ network

    /** 20 instead of 20.0 in the file, 2.5 stays 2.5. */
    private static Number tidy(double v) {
        return v == Math.rint(v) ? (Number) (long) v : (Number) v;
    }

    public static final StreamCodec<ByteBuf, TrollConfig> STREAM_CODEC = StreamCodec.of(TrollConfig::write, TrollConfig::read);

    private static void write(ByteBuf raw, TrollConfig c) {
        FriendlyByteBuf b = new FriendlyByteBuf(raw);
        b.writeUtf(c.name);
        b.writeInt(c.color);
        b.writeInt(c.color2);
        b.writeBoolean(c.crown);
        b.writeBoolean(c.formAtStart);
        b.writeDouble(c.range);
        b.writeVarInt(c.powers.size());
        for (PowerCfg p : c.powers) {
            b.writeBoolean(p.active);
            b.writeUtf(p.name);
            b.writeUtf(p.hint);
            b.writeVarInt(p.cooldown);
            b.writeVarInt(p.duration);
        }
        b.writeVarInt(c.lagSeconds);
        b.writeBoolean(c.invertMouse);
        b.writeVarInt(c.ghostDepth);
        b.writeFloat(c.ghostSink);
        b.writeVarInt(c.decoys);
        b.writeVarInt(c.floatStrength);
        b.writeBoolean(c.softLanding);
        b.writeVarInt(c.antivirusSeconds);
        b.writeBoolean(c.antivirusReveals);
        b.writeBoolean(c.finale);
        b.writeVarInt(c.finaleHits);
    }

    private static TrollConfig read(ByteBuf raw) {
        FriendlyByteBuf b = new FriendlyByteBuf(raw);
        String name = b.readUtf();
        int color = b.readInt();
        int color2 = b.readInt();
        boolean crown = b.readBoolean();
        boolean formAtStart = b.readBoolean();
        double range = b.readDouble();
        int n = b.readVarInt();
        List<PowerCfg> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            list.add(new PowerCfg(b.readBoolean(), b.readUtf(), b.readUtf(), b.readVarInt(), b.readVarInt()));
        }
        while (list.size() < Power.ALL.length) {
            Power p = Power.ALL[list.size()];
            list.add(new PowerCfg(false, p.defaultName, p.defaultHint, p.defaultCooldown * 20, p.defaultDuration * 20));
        }
        return new TrollConfig(name, color, color2, crown, formAtStart, range, List.copyOf(list), b.readVarInt(), b.readBoolean(), b.readVarInt(),
                b.readFloat(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readBoolean(), b.readBoolean(), b.readVarInt());
    }
}
