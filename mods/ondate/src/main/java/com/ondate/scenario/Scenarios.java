package com.ondate.scenario;

import com.ondate.Ondate;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

/**
 * The scenario files in {@code config/ondate/}: one {@code <id>.json} per scenario. The first time the folder
 * is empty the defaults of the jar are written there ({@code vanilla}, {@code dinosauri}, {@code abisso}); after that the
 * files are the truth: they are read again with {@code /ondate ricarica}, and by themselves when one of them
 * changes (checked every few seconds while no wave is running, and before a game starts).
 */
public final class Scenarios {
    private Scenarios() {
    }

    /** The scenarios written into the folder the first time (from {@code ondate/scenari/} of the jar). */
    public static final String[] DEFAULTS = {"vanilla", "dinosauri", "abisso"};
    private static final String JAR_DIR = "/ondate/scenari/";

    private static final Map<String, Scenario> LOADED = new LinkedHashMap<>();
    private static final Map<String, Long> STAMPS = new HashMap<>();
    private static int checkTimer;
    /** Problems already told, so the director hears about each one once. */
    private static final List<String> NEWS = new ArrayList<>();

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("ondate");
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++checkTimer >= 100) {
                checkTimer = 0;
                if (changed()) {
                    reload(server, null);
                }
            }
        });
    }

    /** All the scenarios, in a stable order (the defaults first). */
    public static List<Scenario> all() {
        return List.copyOf(LOADED.values());
    }

    public static @Nullable Scenario get(@Nullable String id) {
        if (id == null) {
            return null;
        }
        Scenario s = LOADED.get(id.toLowerCase(Locale.ROOT));
        if (s == null) {
            for (Scenario other : LOADED.values()) {
                if (other.name().equalsIgnoreCase(id)) {
                    return other;
                }
            }
        }
        return s;
    }

    public static List<String> ids() {
        return List.copyOf(LOADED.keySet());
    }

    /** With this mob installed the dinosaurs are the first choice. */
    public static final String DINO_MOB = "ancientcreature:ancient_creature";

    /** The scenario to use when none was chosen: the dinosaurs if they are installed, else the first. */
    public static @Nullable Scenario preferred() {
        Scenario dino = LOADED.get("dinosauri");
        if (dino != null && dino.abyss() == null && !dino.waves().isEmpty() && ScenarioParser.installed(DINO_MOB)) {
            return dino;
        }
        Scenario vanilla = LOADED.get("vanilla");
        if (vanilla != null && vanilla.abyss() == null && !vanilla.waves().isEmpty()) {
            return vanilla;
        }
        for (Scenario s : LOADED.values()) {
            if (!s.waves().isEmpty() && s.abyss() == null) {
                return s;
            }
        }
        return null;
    }

    /**
     * Reads the folder again (writing the defaults first if it is empty). Returns a short report; problems of
     * the files go to {@code news}.
     */
    public static synchronized String reload(@Nullable MinecraftServer server, @Nullable List<String> news) {
        Path dir = folder();
        try {
            Files.createDirectories(dir);
            writeDefaults(dir);
        } catch (IOException e) {
            Ondate.LOG.error("Ondate: cannot prepare {}", dir, e);
        }
        Map<String, Scenario> found = new LinkedHashMap<>();
        Map<String, Long> stamps = new HashMap<>();
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.json")) {
            for (Path p : ds) {
                files.add(p);
            }
        } catch (IOException e) {
            Ondate.LOG.error("Ondate: cannot list {}", dir, e);
        }
        files.sort((a, b) -> order(a).compareTo(order(b)));
        for (Path p : files) {
            String id = idOf(p);
            try {
                Scenario s = ScenarioParser.parse(id, text(p));
                found.put(id, s);
                stamps.put(id, Files.getLastModifiedTime(p).toMillis());
                Ondate.LOG.info("Ondate: scenario '{}' ({}): {} waves, boss {}, {} problems", id, s.name(), s.waves().size(),
                        s.boss() == null ? "none" : s.boss().mob(), s.problems().size());
                for (String problem : s.problems()) {
                    Ondate.LOG.warn("Ondate: {}.json: {}", id, problem);
                    String line = id + ".json: " + problem;
                    if (news != null) {
                        news.add(line);
                    } else if (!NEWS.contains(line)) {
                        NEWS.add(line);
                    }
                }
            } catch (IOException | RuntimeException e) {
                Ondate.LOG.error("Ondate: cannot read {}", p, e);
                String line = id + ".json: non riesco a leggerlo (" + e.getMessage() + ")";
                if (news != null) {
                    news.add(line);
                } else {
                    NEWS.add(line);
                }
            }
        }
        LOADED.clear();
        LOADED.putAll(found);
        STAMPS.clear();
        STAMPS.putAll(stamps);
        if (server != null) {
            com.ondate.game.Game.scenariosReloaded(server);
        }
        return LOADED.size() + " scenari: " + String.join(", ", LOADED.keySet());
    }

    /** A file's text: UTF-8, or the old Windows encoding if some editor saved it that way (its accents are not UTF-8). */
    private static String text(Path p) throws IOException {
        byte[] bytes = Files.readAllBytes(p);
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1252"));
        }
    }

    /** Problems found while reloading by itself, not yet told to anybody. */
    public static List<String> takeNews() {
        List<String> out = List.copyOf(NEWS);
        NEWS.clear();
        return out;
    }

    /** True if a file was added, removed or changed since the last reading. */
    public static boolean changed() {
        Path dir = folder();
        if (!Files.isDirectory(dir)) {
            return false;
        }
        Map<String, Long> now = new HashMap<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.json")) {
            for (Path p : ds) {
                now.put(idOf(p), Files.getLastModifiedTime(p).toMillis());
            }
        } catch (IOException e) {
            return false;
        }
        return !now.equals(STAMPS);
    }

    private static String order(Path p) {
        String id = idOf(p);
        for (int i = 0; i < DEFAULTS.length; i++) {
            if (DEFAULTS[i].equals(id)) {
                return "0" + i;
            }
        }
        return "1" + id;
    }

    private static String idOf(Path p) {
        String name = p.getFileName().toString();
        return name.substring(0, name.length() - ".json".length()).toLowerCase(Locale.ROOT);
    }

    /** Writes the jar's scenarios, each one only once: the ones already written are listed in the file {@code .scritti}. */
    private static void writeDefaults(Path dir) throws IOException {
        Path marker = dir.resolve(".scritti");
        List<String> written = Files.exists(marker) ? Files.readAllLines(marker, StandardCharsets.UTF_8) : new ArrayList<>();
        boolean changedMarker = false;
        for (String id : DEFAULTS) {
            if (written.contains(id)) {
                // written once already: if the user deleted or renamed it, that was on purpose
                continue;
            }
            Path target = dir.resolve(id + ".json");
            if (!Files.exists(target)) {
                try (InputStream in = Scenarios.class.getResourceAsStream(JAR_DIR + id + ".json")) {
                    if (in == null) {
                        Ondate.LOG.error("Ondate: the default scenario {} is missing from the jar", id);
                        continue;
                    }
                    Files.copy(in, target);
                    Ondate.LOG.info("Ondate: wrote the default scenario {}", target);
                }
            }
            written = new ArrayList<>(written);
            written.add(id);
            changedMarker = true;
        }
        if (changedMarker) {
            Files.write(marker, written, StandardCharsets.UTF_8);
        }
    }

    /** The default text of a scenario, from the jar (for {@code /ondate ripristina}). */
    public static @Nullable String defaultText(String id) {
        try (InputStream in = Scenarios.class.getResourceAsStream(JAR_DIR + id + ".json")) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    /** Puts the jar's version of a default scenario back (the old file is kept as {@code <id>.json.vecchio}). */
    public static boolean restore(String id) throws IOException {
        String text = defaultText(id);
        if (text == null) {
            return false;
        }
        Path dir = folder();
        Files.createDirectories(dir);
        Path target = dir.resolve(id + ".json");
        if (Files.exists(target)) {
            Path old = dir.resolve(id + ".json.vecchio");
            Files.copy(target, old, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(target, text, StandardCharsets.UTF_8);
        return true;
    }
}
