package com.claudetto.config;

import com.claudetto.Claudetto;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * config/claudetto/config.json on the server. The keys are in Italian because the user edits this file by hand.
 * The two API keys live only here, never in the repository; an operator can write them here from the game with
 * /claudetto chiave (Secrets: a key typed in the public chat is stopped).
 */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Config current = new Config();

    // ---- keys
    public String chiave_anthropic = "";
    public String chiave_elevenlabs = "";

    // ---- who he is
    public String nome = "ClaudettoWGF";
    /** Joins by himself when the first player enters (otherwise /claudetto entra). */
    public boolean entra_da_solo = false;
    /** Commands run for him when he joins, with @s = him (for example the choice of a role in our mods). */
    public List<String> comandi_entrata = new ArrayList<>();

    // ---- brain
    public String modello = "claude-opus-5-5";
    /** low, medium, high, xhigh, max: low answers faster. */
    public String sforzo = "low";
    /** If the model declines a request, the API retries it on another model (server-side fallbacks). */
    public boolean riserva_automatica = true;
    public int max_token_risposta = 3000;
    /** In the last 60 minutes (20 $ asked by the user; until 1.0.0 it was 5). 0 = no cap. */
    public double spesa_massima_ora_usd = 20.0;
    /** Since the server started. 0 = no cap. */
    public double spesa_massima_partita_usd = 25.0;
    /** With players near him and nothing happening, he thinks again after this many seconds. */
    public int pensa_ogni_secondi = 20;
    /** At least this many seconds between two requests. */
    public double pausa_minima_secondi = 2.5;
    /** Only for tests: another address for the Anthropic API (empty = the real one). */
    public String indirizzo_api = "";
    /** Only for tests: another address for ElevenLabs (empty = the real one). */
    public String indirizzo_elevenlabs = "";
    public boolean scrive_in_chat = true;

    // ---- senses (1.0.4)
    /** He warns at once (in chat and aloud) whoever has a creeper right behind them, without waiting for the brain. */
    public boolean sesto_senso = true;

    // ---- voice (Simple Voice Chat + ElevenLabs)
    public boolean parla_in_vocale = true;
    public boolean ascolta_in_vocale = true;
    /** ElevenLabs voice id; empty = "Chris Basetta - Smiley and Engaging", a young Italian man (ElevenLabs.DEFAULT_VOICE). */
    public String voce_id = "";
    public String voce_modello = "eleven_flash_v2_5";
    public String trascrizione_modello = "scribe_v2";
    public double distanza_voce = 24;

    // ---- skin
    /** auto, larghe, sottili */
    public String skin_braccia = "auto";
    /** Signed textures (for example from mineskin.org): then even players without this mod see the skin. */
    public String skin_value = "";
    public String skin_signature = "";

    // ---- prices in USD per million tokens: input, output, cache read, cache write (5 minutes)
    public Map<String, double[]> prezzi = defaultPrices();

    // ---- version of this file (not to be changed by hand): an older file is updated when it is read
    public int versione_config = 0;
    private static final int CONFIG_VERSION = 2;

    private static Map<String, double[]> defaultPrices() {
        Map<String, double[]> m = new LinkedHashMap<>();
        m.put("claude-opus-5-5", new double[]{4.0, 20.0, 0.20, 5.0});
        m.put("claude-sonnet-5-5", new double[]{2.0, 10.0, 0.10, 2.5});
        m.put("claude-haiku-5-5", new double[]{0.10, 0.50, 0.01, 0.125});
        return m;
    }

    public static Config get() {
        return current;
    }

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("claudetto");
    }

    public static Path file(String name) {
        return dir().resolve(name);
    }

    /** Reads the file (or writes the defaults) and the sheet and memory files. */
    public static synchronized void load() {
        Path dir = dir();
        try {
            Files.createDirectories(dir);
            Path json = dir.resolve("config.json");
            Config read = null;
            if (Files.exists(json)) {
                try (Reader r = Files.newBufferedReader(json, StandardCharsets.UTF_8)) {
                    read = GSON.fromJson(r, Config.class);
                } catch (RuntimeException e) {
                    Claudetto.LOG.error("config/claudetto/config.json is not valid JSON: keeping the previous settings", e);
                    return;
                }
            }
            current = read != null ? read.fill() : new Config();
            current.upgrade();
            // Write it back: new settings of a newer version appear with their default value
            try (Writer w = Files.newBufferedWriter(json, StandardCharsets.UTF_8)) {
                GSON.toJson(current, w);
            }
            copyDefault("scheda.md");
            copyDefault("memoria.md");
        } catch (IOException e) {
            Claudetto.LOG.error("Cannot read or write config/claudetto", e);
        }
    }

    /**
     * /claudetto chiave: puts the key in config.json, read again from the disk so that nothing else in it changes (any
     * other edit made by hand is read too, as with /claudetto ricarica). False if the file cannot be read or written.
     */
    public static synchronized boolean setKey(Secrets.Service service, String key) {
        Path json = dir().resolve("config.json");
        try {
            Files.createDirectories(dir());
            Config cfg = null;
            if (Files.exists(json)) {
                try (Reader r = Files.newBufferedReader(json, StandardCharsets.UTF_8)) {
                    cfg = GSON.fromJson(r, Config.class);
                } catch (RuntimeException e) {
                    Claudetto.LOG.error("config/claudetto/config.json is not valid JSON: the new key was not saved ({})", e.getMessage());
                    return false;
                }
            }
            cfg = cfg != null ? cfg.fill() : new Config();
            cfg.upgrade();
            if (service == Secrets.Service.CLAUDE) cfg.chiave_anthropic = key;
            else cfg.chiave_elevenlabs = key;
            try (Writer w = Files.newBufferedWriter(json, StandardCharsets.UTF_8)) {
                GSON.toJson(cfg, w);
            }
            current = cfg;
            return true;
        } catch (IOException e) {
            Claudetto.LOG.error("Cannot write config/claudetto/config.json: the new key was not saved", e);
            return false;
        }
    }

    private Config fill() {
        Config d = new Config();
        if (nome == null || nome.isBlank()) nome = d.nome;
        if (chiave_anthropic == null) chiave_anthropic = "";
        if (chiave_elevenlabs == null) chiave_elevenlabs = "";
        if (comandi_entrata == null) comandi_entrata = new ArrayList<>();
        if (modello == null || modello.isBlank()) modello = d.modello;
        if (sforzo == null || sforzo.isBlank()) sforzo = d.sforzo;
        if (voce_id == null) voce_id = "";
        if (indirizzo_api == null) indirizzo_api = "";
        if (indirizzo_elevenlabs == null) indirizzo_elevenlabs = "";
        if (voce_modello == null || voce_modello.isBlank()) voce_modello = d.voce_modello;
        if (trascrizione_modello == null || trascrizione_modello.isBlank()) trascrizione_modello = d.trascrizione_modello;
        if (skin_braccia == null) skin_braccia = "auto";
        if (skin_value == null) skin_value = "";
        if (skin_signature == null) skin_signature = "";
        if (prezzi == null) prezzi = new LinkedHashMap<>();
        for (Map.Entry<String, double[]> e : defaultPrices().entrySet()) prezzi.putIfAbsent(e.getKey(), e.getValue());
        if (max_token_risposta < 256) max_token_risposta = 256;
        if (pensa_ogni_secondi < 5) pensa_ogni_secondi = 5;
        if (pausa_minima_secondi < 1) pausa_minima_secondi = 1;
        return this;
    }

    /**
     * Files written by 1.0.0 have no version. Their hourly cap is the old default (5 $): it becomes the new one
     * (20 $), so replacing the jar is enough. A cap the players changed by hand stays as it is.
     */
    private void upgrade() {
        if (versione_config < 2 && spesa_massima_ora_usd == 5.0) {
            spesa_massima_ora_usd = new Config().spesa_massima_ora_usd;
            Claudetto.LOG.info("config/claudetto/config.json: hourly spending cap 5 $ -> {} $", spesa_massima_ora_usd);
        }
        versione_config = CONFIG_VERSION;
    }

    /**
     * The sheets that older versions wrote (SHA-256 of the text without trailing spaces and line endings). One of these
     * on the server was never edited, so the new sheet takes its place; a sheet the players wrote stays as it is.
     */
    private static final Set<String> OLD_SHEETS = Set.of(
            "617d3e929ac05c061fabdcd70470cd783980e3ffbc88efda33eb429d855608dd"); // 1.0.0 and 1.0.1

    private static void copyDefault(String name) throws IOException {
        Path target = dir().resolve(name);
        boolean replace = false;
        if (Files.exists(target)) {
            if (!name.equals("scheda.md") || !OLD_SHEETS.contains(sha256(Files.readString(target, StandardCharsets.UTF_8)))) return;
            replace = true;
        }
        try (InputStream in = Config.class.getResourceAsStream("/claudetto/" + name)) {
            if (in != null) Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            else if (!replace) Files.writeString(target, "", StandardCharsets.UTF_8);
        }
        if (replace) Claudetto.LOG.info("config/claudetto/{} was the sheet of an older version, never edited: replaced with the new one", name);
    }

    private static String sha256(String text) {
        String norm = text.replace("\r\n", "\n").replace('\r', '\n').lines().map(String::stripTrailing)
                .collect(Collectors.joining("\n")).strip();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(norm.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }

    /** The whole text of a file in config/claudetto, or "" if it is missing. */
    public static String read(String name) {
        try {
            Path p = file(name);
            return Files.exists(p) ? Files.readString(p, StandardCharsets.UTF_8) : "";
        } catch (IOException e) {
            Claudetto.LOG.warn("Cannot read config/claudetto/{}", name, e);
            return "";
        }
    }

    public static void write(String name, String text) {
        try {
            Files.createDirectories(dir());
            Files.writeString(file(name), text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            Claudetto.LOG.warn("Cannot write config/claudetto/{}", name, e);
        }
    }

    public boolean hasAnthropicKey() {
        return chiave_anthropic != null && !chiave_anthropic.isBlank();
    }

    public boolean hasVoiceKey() {
        return chiave_elevenlabs != null && !chiave_elevenlabs.isBlank();
    }

    /** USD per token: input, output, cache read, cache write. Unknown models cost like Opus, to stay on the safe side. */
    public double[] pricePerToken(String model) {
        double[] p = prezzi.get(model);
        if (p == null || p.length < 4) p = defaultPrices().get("claude-opus-5-5");
        return new double[]{p[0] / 1e6, p[1] / 1e6, p[2] / 1e6, p[3] / 1e6};
    }
}
