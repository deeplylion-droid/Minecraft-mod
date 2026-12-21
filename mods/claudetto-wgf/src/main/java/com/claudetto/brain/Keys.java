package com.claudetto.brain;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicServiceException;
import com.claudetto.Claudetto;
import com.claudetto.bot.Bots;
import com.claudetto.config.Config;
import com.claudetto.config.Secrets;
import com.claudetto.voice.Voice;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

import java.time.Duration;

/**
 * The two API keys given from the game (1.0.3): /claudetto chiave claude|elevenlabs <chiave>, or the same words in the
 * chat. The key is tried first (a free call to Anthropic, 3 characters to ElevenLabs); a key the service refuses is not
 * saved, so it never replaces a good one. A saved key goes in config/claudetto/config.json and is used at once. It is
 * never shown (only its last 4 characters) nor logged, and a key typed in the public chat is stopped before anyone sees it.
 */
public final class Keys {
    private Keys() {}

    /** A key pasted in the chat (with or without "chiave claude") never reaches the other players, the log or him. */
    public static void registerChatGuard() {
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
            String text = message.signedContent();
            if (!Secrets.looksSecret(text)) return true;
            Claudetto.LOG.info("Stopped a chat message from {} that looked like an API key (nobody saw it)", sender.getPlainTextName());
            Secrets.Given given = Secrets.parse(text);
            if (given != null) {
                give(sender.createCommandSourceStack(), given.service(), given.key());
            } else {
                sender.sendSystemMessage(Component.literal("Questo messaggio sembrava una chiave: l'ho fermato, non l'ha visto nessuno (neanche "
                        + Config.get().nome + "). Per dargliela: /claudetto chiave claude <chiave> oppure /claudetto chiave elevenlabs <chiave>.")
                        .withStyle(ChatFormatting.RED));
            }
            return false;
        });
    }

    public static final String NOT_ALLOWED = "Le chiavi le può dare solo un operatore.";

    /** Operators only (the command is open to everyone so that a refused line is never written back with the key). */
    public static boolean allowed(CommandSourceStack source) {
        return Commands.LEVEL_GAMEMASTERS.check(source.permissions());
    }

    /** /claudetto chiave: which keys are there (to operators only). */
    public static int showStatus(CommandSourceStack source) {
        return tell(source, allowed(source) ? status() : NOT_ALLOWED);
    }

    /** A gold line only to whoever typed the command (whatever the gamerule send_command_feedback says). */
    public static int tell(CommandSourceStack source, String text) {
        reply(source, text, ChatFormatting.GOLD);
        return 1;
    }

    /** Which keys are there (only their last 4 characters). */
    public static String status() {
        Config c = Config.get();
        return "Chiave di Claude: " + have(c.chiave_anthropic) + ". Chiave di ElevenLabs: " + have(c.chiave_elevenlabs)
                + ". Per darle: /claudetto chiave claude <chiave> e /claudetto chiave elevenlabs <chiave>"
                + " (fatelo a live spenta: mentre la scrivete, la chiave si vede sullo schermo).";
    }

    private static String have(@Nullable String key) {
        return key == null || key.isBlank() ? "manca" : "c'è (finisce con " + Secrets.tail(key) + ")";
    }

    /** Tries the key in the background; if the service does not refuse it, saves it and uses it at once. */
    public static void give(CommandSourceStack source, Secrets.Service service, String typed) {
        try {
            if (!allowed(source)) {
                reply(source, NOT_ALLOWED + " Il messaggio non l'ha visto nessuno.", ChatFormatting.RED);
                return;
            }
            String key = Secrets.clean(typed);
            String problem = Secrets.problem(service, key);
            if (problem != null) {
                reply(source, "Questa chiave di " + service.label + " non va: " + problem + ". Non l'ho salvata.", ChatFormatting.RED);
                return;
            }
            reply(source, "Provo la chiave di " + service.label + " (finisce con " + Secrets.tail(key) + ")...", ChatFormatting.GOLD);
            MinecraftServer server = source.getServer();
            Thread t = new Thread(() -> {
                Result r = service == Secrets.Service.CLAUDE ? checkClaude(key) : checkVoice(key);
                server.execute(() -> saveAndUse(source, service, key, r));
            }, "ClaudettoWGF key check");
            t.setDaemon(true);
            t.start();
        } catch (RuntimeException e) {
            // Never let it reach vanilla: it would write the whole command, key included, in the log
            Claudetto.LOG.error("Could not take the {} key: {}", service.label, e.getClass().getSimpleName());
            reply(source, "Qualcosa è andato storto: la chiave non è salvata.", ChatFormatting.RED);
        }
    }

    private static void saveAndUse(CommandSourceStack source, Secrets.Service service, String key, Result r) {
        try {
            Config before = Config.get();
            String old = service == Secrets.Service.CLAUDE ? before.chiave_anthropic : before.chiave_elevenlabs;
            if (r.refused()) {
                boolean hadOne = old != null && !old.isBlank();
                reply(source, r.text() + " Non l'ho salvata" + (hadOne ? ": resta quella di prima (" + Secrets.tail(old) + ")." : "."), ChatFormatting.RED);
                return;
            }
            boolean hadVoice = before.hasVoiceKey();
            if (!Config.setKey(service, key)) {
                reply(source, "Non riesco a scrivere config/claudetto/config.json (guarda il log del server): la chiave non è salvata.", ChatFormatting.RED);
                return;
            }
            Claudetto.LOG.info("{} gave a new {} key (ending {})", source.getTextName(), service.label, Secrets.tail(key));
            MinecraftServer server = source.getServer();
            String after = "";
            if (service == Secrets.Service.CLAUDE) {
                boolean online = Bots.bot(server) != null;
                after = online ? " " + Config.get().nome + " pensa con questa da adesso." : " Fallo entrare con /claudetto entra.";
                Brain.keyChanged(server);
            } else {
                if (r.voiceCheck() != null) Voice.keyAccepted(r.voiceCheck());
                else Voice.configReloaded();
                if (!hadVoice) Brain.voiceKeyAdded(server);
            }
            reply(source, "Salvata. " + r.text() + after, r.ok() ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        } catch (RuntimeException e) {
            Claudetto.LOG.error("Could not save the {} key: {}", service.label, e.getClass().getSimpleName());
            reply(source, "Qualcosa è andato storto: la chiave non è salvata.", ChatFormatting.RED);
        }
    }

    /** {@code refused}: the service said no to this key (it is not saved). */
    record Result(boolean ok, boolean refused, String text, Voice.@Nullable KeyCheck voiceCheck) {
        Result(boolean ok, boolean refused, String text) {
            this(ok, refused, text, null);
        }
    }

    /** A free call with the new key: the description of the model in the settings. */
    private static Result checkClaude(String key) {
        Config c = Config.get();
        AnthropicOkHttpClient.Builder b = AnthropicOkHttpClient.builder().apiKey(key).timeout(Duration.ofSeconds(20)).maxRetries(1);
        if (c.indirizzo_api != null && !c.indirizzo_api.isBlank()) b.baseUrl(c.indirizzo_api.trim());
        AnthropicClient client = b.build();
        try {
            client.models().retrieve(c.modello);
            return new Result(true, false, "La chiave di Claude funziona (modello " + c.modello + ").");
        } catch (AnthropicServiceException e) {
            int code = e.statusCode();
            if (code == 401 || code == 403) {
                return new Result(false, true, "Anthropic rifiuta questa chiave (errore " + code + "): ricopiala tutta dalla Console di Claude.");
            }
            if (code == 404) {
                return new Result(false, false, "La chiave funziona, ma il modello " + c.modello + " non c'è per questo account: "
                        + "cambia «modello» in config/claudetto/config.json e scrivi /claudetto ricarica.");
            }
            return new Result(false, false, "Non sono riuscito a provarla (Anthropic ha risposto " + code + "): la uso lo stesso.");
        } catch (RuntimeException e) {
            return new Result(false, false, "Non sono riuscito a provarla (" + e.getClass().getSimpleName() + ", forse la rete): la uso lo stesso.");
        } finally {
            client.close();
        }
    }

    /** ElevenLabs says a 3-character line with the new key and the chosen voice (and the spare one if needed). */
    private static Result checkVoice(String key) {
        try {
            Voice.KeyCheck k = Voice.checkKey(key);
            String voice = k.defaultVoice() ? "Chris Basetta" : "scelta";
            if (k.code() == 200 || k.spareOnly()) Brain.SPENDING.addSpeech(3);
            if (k.code() == 200) {
                return new Result(true, false, "La chiave di ElevenLabs funziona, con la voce " + voice + "."
                        + (Voice.available() ? "" : " Manca però Simple Voice Chat sul server: senza, scrive solo in chat."), k);
            }
            if (k.spareOnly()) {
                return new Result(true, false, "La chiave di ElevenLabs funziona, ma la voce " + voice + " con il vostro piano non si può usare (errore "
                        + k.code() + "): parlerà con la voce di riserva. Le voci della libreria di ElevenLabs vogliono un piano a pagamento.", k);
            }
            if (k.code() == 401 || k.code() == 403) {
                return new Result(false, true, "ElevenLabs rifiuta questa chiave (errore " + k.code() + (k.detail().isBlank() ? "" : ": " + k.detail())
                        + "). Se l'avete creata con i permessi limitati, lasciate accesi Text to Speech e Speech to Text.", k);
            }
            if (k.code() == 429) {
                return new Result(false, false, "ElevenLabs adesso è occupato (errore 429): non ho potuto provarla, la uso lo stesso.", k);
            }
            return new Result(false, false, "ElevenLabs ha risposto " + k.code() + (k.detail().isBlank() ? "" : " (" + k.detail() + ")")
                    + ": la uso lo stesso.", k);
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return new Result(false, false, "Non sono riuscito a provarla (" + e.getClass().getSimpleName() + ", forse la rete): la uso lo stesso.");
        }
    }

    private static void reply(CommandSourceStack source, String text, ChatFormatting colour) {
        // Only to who gave the key (not to the other operators), whatever the gamerule send_command_feedback says
        source.sendSystemMessage(Component.literal(text).withStyle(colour));
    }
}
