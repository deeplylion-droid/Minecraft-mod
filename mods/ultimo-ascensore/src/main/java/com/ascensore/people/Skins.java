package com.ascensore.people;

import com.ascensore.Ascensore;
import com.ascensore.config.Settings;
import com.ascensore.net.Net;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

/**
 * The faces of who comes: the skins of the jar, the PNG files the players put in {@code config/ascensore/skin}, and the players named in
 * {@code config/ascensore/nomi.txt} (their skins are asked to Mojang once and kept in {@code skin/da_nomi}).
 */
public final class Skins {
    private Skins() {
    }

    /** One skin of the jar. */
    public record Ready(String id, boolean slim) {
    }

    /** One skin of the server's folder. */
    public record Own(String id, boolean slim, byte[] png) {
    }

    private static final List<Ready> READY = new ArrayList<>();
    private static volatile Map<String, Own> own = Map.of();

    public static void init() {
        try (InputStream in = Skins.class.getResourceAsStream("/ascensore/skin.json")) {
            if (in == null) {
                Ascensore.LOG.error("The list of the skins is not in the jar");
            } else {
                JsonArray a = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray();
                for (JsonElement e : a) {
                    JsonObject o = e.getAsJsonObject();
                    READY.add(new Ready(o.get("id").getAsString(), o.has("slim") && o.get("slim").getAsBoolean()));
                }
            }
        } catch (IOException | RuntimeException e) {
            Ascensore.LOG.error("Could not read the list of the skins", e);
        }
        ServerLifecycleEvents.SERVER_STARTED.register(server -> reload(server, null));
    }

    public static List<Ready> ready() {
        return READY;
    }

    public static Map<String, Own> own() {
        return own;
    }

    public static Path folder() {
        return Settings.folder().resolve("skin");
    }

    public static Path names() {
        return Settings.folder().resolve("nomi.txt");
    }

    // ------------------------------------------------------------------ picking

    /** A bag of skins to draw from without repeating: shuffled, the players' own ones more often if they want so. */
    public static List<String> bag(RandomSource random) {
        List<String> out = new ArrayList<>();
        Settings s = Settings.get();
        List<String> mine = new ArrayList<>(own.keySet());
        if (s.jarSkins || mine.isEmpty() || s.ownWeight <= 0.0) {
            for (Ready r : READY) {
                out.add(r.id);
            }
        }
        shuffle(out, random);
        if (!mine.isEmpty() && s.ownWeight > 0.0) {
            shuffle(mine, random);
            // one of theirs every so many: with weight 2 about twice as often as if they were all in the same bag
            double share = Math.min(0.9, mine.size() * s.ownWeight / Math.max(1.0, mine.size() * s.ownWeight + out.size()));
            List<String> mixed = new ArrayList<>();
            int a = 0;
            int b = 0;
            while (a < out.size()) {
                if (random.nextDouble() < share) {
                    mixed.add(mine.get(b++ % mine.size()));
                } else {
                    mixed.add(out.get(a++));
                }
            }
            out = mixed.isEmpty() ? mine : mixed;
        }
        return out;
    }

    private static void shuffle(List<String> l, RandomSource random) {
        for (int i = l.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            String t = l.get(i);
            l.set(i, l.get(j));
            l.set(j, t);
        }
    }

    // ------------------------------------------------------------------ the players' own

    /** Reads the folder again, then asks Mojang for the names whose skin is not there yet; {@code done} gets a line for who asked. */
    public static void reload(MinecraftServer server, java.util.function.Consumer<String> done) {
        try {
            Files.createDirectories(folder());
            if (!Files.exists(names())) {
                Files.writeString(names(), "// Scrivi qui sotto i nomi dei giocatori, uno per riga: le loro skin arriveranno all'ascensore.\n", StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            Ascensore.LOG.warn("Could not prepare {}", folder(), e);
        }
        Thread t = new Thread(() -> {
            List<String> bad = fetchNames();
            Map<String, Own> found = scan(bad);
            server.execute(() -> {
                own = found;
                Ascensore.LOG.info("{} skins in the jar, {} of their own", READY.size(), found.size());
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    sendTo(p);
                }
                if (done != null) {
                    done.accept(found.size() + " skin vostre" + (bad.isEmpty() ? "" : "; non lette: " + String.join(", ", bad)));
                }
            });
        }, "ascensore-skin");
        t.setDaemon(true);
        t.start();
    }

    public static void sendTo(ServerPlayer p) {
        for (Own o : own.values()) {
            Net.send(p, new Net.SkinPng(o.id, o.slim, o.png));
        }
    }

    private static Map<String, Own> scan(List<String> bad) {
        Map<String, Own> out = new LinkedHashMap<>();
        for (Path dir : List.of(folder(), folder().resolve("da_nomi"))) {
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (Stream<Path> files = Files.list(dir)) {
                for (Path p : files.sorted().toList()) {
                    String name = p.getFileName().toString();
                    if (!name.toLowerCase(Locale.ROOT).endsWith(".png") || out.size() >= 200) {
                        continue;
                    }
                    try {
                        Own o = read(name.substring(0, name.length() - 4), Files.readAllBytes(p));
                        out.put(o.id, o);
                    } catch (IOException | RuntimeException e) {
                        bad.add(name);
                        Ascensore.LOG.warn("The skin {} cannot be used: {}", p, e.getMessage());
                    }
                }
            } catch (IOException e) {
                Ascensore.LOG.warn("Could not read {}", dir, e);
            }
        }
        return out;
    }

    /** Any skin (64x64, the old 64x32, or a multiple) as a clean 64x64 PNG; thin arms are recognised from the empty pixels next to them. */
    private static Own read(String name, byte[] data) throws IOException {
        BufferedImage in = ImageIO.read(new ByteArrayInputStream(data));
        if (in == null || in.getWidth() < 64 || in.getWidth() % 64 != 0 || in.getHeight() != in.getWidth() && in.getHeight() * 2 != in.getWidth()) {
            throw new IOException("not a skin (64x64)");
        }
        int k = in.getWidth() / 64;
        boolean old = in.getHeight() * 2 == in.getWidth();
        BufferedImage out = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < (old ? 32 : 64); y++) {
            for (int x = 0; x < 64; x++) {
                out.setRGB(x, y, in.getRGB(x * k, y * k));
            }
        }
        if (old) {
            // the left limbs of the old skins are the right ones in a mirror
            mirror(out, 0, 16, 16, 48);
            mirror(out, 40, 16, 32, 48);
        }
        boolean slim = !old && (out.getRGB(54, 20) >>> 24) < 128 && (out.getRGB(55, 24) >>> 24) < 128;
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(out, "png", png);
        String id = "file:" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        return new Own(id, slim, png.toByteArray());
    }

    private static void mirror(BufferedImage im, int fx, int fy, int tx, int ty) {
        // top and bottom, then the four sides (right <-> left)
        int[][] parts = {{4, 0, 4, 4, 4}, {8, 0, 4, 4, 8}, {0, 4, 4, 12, 8}, {4, 4, 4, 12, 4}, {8, 4, 4, 12, 0}, {12, 4, 4, 12, 12}};
        for (int[] p : parts) {
            for (int y = 0; y < p[3]; y++) {
                for (int x = 0; x < p[2]; x++) {
                    im.setRGB(tx + p[4] + p[2] - 1 - x, ty + p[1] + y, im.getRGB(fx + p[0] + x, fy + p[1] + y));
                }
            }
        }
    }

    // ------------------------------------------------------------------ names

    private static List<String> fetchNames() {
        List<String> bad = new ArrayList<>();
        List<String> wanted = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(names(), StandardCharsets.UTF_8)) {
                String n = line.replace("\uFEFF", "").trim();
                if (n.matches("[A-Za-z0-9_]{2,16}")) {
                    wanted.add(n);
                }
            }
        } catch (IOException e) {
            return bad;
        }
        Path dir = folder().resolve("da_nomi");
        HttpClient http = null;
        for (String n : wanted) {
            Path file = dir.resolve(n.toLowerCase(Locale.ROOT) + ".png");
            if (Files.exists(file)) {
                continue;
            }
            try {
                if (http == null) {
                    Files.createDirectories(dir);
                    http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
                }
                JsonObject who = json(http, "https://api.mojang.com/users/profiles/minecraft/" + n);
                JsonObject profile = json(http, "https://sessionserver.mojang.com/session/minecraft/profile/" + who.get("id").getAsString());
                String value = profile.getAsJsonArray("properties").get(0).getAsJsonObject().get("value").getAsString();
                JsonObject textures = JsonParser.parseString(new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("textures");
                String url = textures.getAsJsonObject("SKIN").get("url").getAsString().replace("http://", "https://");
                HttpResponse<byte[]> r = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12)).build(), HttpResponse.BodyHandlers.ofByteArray());
                if (r.statusCode() != 200) {
                    throw new IOException("answer " + r.statusCode());
                }
                read(n, r.body());
                Files.write(file, r.body());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return bad;
            } catch (IOException | RuntimeException e) {
                bad.add(n);
                Ascensore.LOG.warn("No skin for {}: {}", n, e.toString());
            }
        }
        return bad;
    }

    private static JsonObject json(HttpClient http, String url) throws IOException, InterruptedException {
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12)).build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) {
            throw new IOException("answer " + r.statusCode());
        }
        return JsonParser.parseString(r.body()).getAsJsonObject();
    }
}
