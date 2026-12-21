package com.claudetto.brain;

import com.claudetto.Claudetto;
import com.claudetto.body.Body;
import com.claudetto.bot.BotInbox;
import com.claudetto.bot.Bots;
import com.claudetto.config.Config;
import com.claudetto.voice.Voice;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The bridge between the game and his thinking ({@link Thinker}): collects what happens (chat, voice, damage,
 * his tasks) on the server thread, starts and stops the thinking with the bot, and speaks for him.
 */
public final class Brain {
    static final Events EVENTS = new Events();
    static final Spending SPENDING = new Spending();

    private static volatile boolean paused;
    private static volatile boolean online, near;
    private static volatile @Nullable Thinker thinker;
    private static volatile @Nullable MinecraftServer server;
    /** Players already told that what they say near him goes to Claude (once per server start). */
    private static final Set<UUID> told = new HashSet<>();
    private static long lastHurtEvent;
    /** What he said lately, as the chat line comes back to him (to skip it): other mods may change how his name looks. */
    private static final java.util.Deque<String> said = new java.util.ArrayDeque<>();

    private Brain() {}

    public static void registerEvents() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register(Brain::afterDamage);
    }

    // ---- the bot comes and goes

    public static void onBotJoined(MinecraftServer s, ServerPlayer bot) {
        server = s;
        Voice.setBot(bot);
        EVENTS.clear();
        Config c = Config.get();
        if (!c.hasAnthropicKey()) {
            Claudetto.LOG.warn("No Anthropic key in config/claudetto/config.json: he moves only with /claudetto fai");
            return;
        }
        EVENTS.add("Sei appena entrato nel mondo: saluta in modo breve chi c'è.", true);
        startThinking(s, null);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) tellAboutPrivacy(p);
    }

    /** Before he leaves (or the server stops): he writes what to remember, waiting a little for it. */
    public static void onBotLeaving(MinecraftServer s, ServerPlayer bot) {
        Thinker t = thinker;
        thinker = null;
        // While the game goes on the summary is written in the background; when the server stops it waits a little for it
        if (t != null) t.finish(true, s.isRunning() ? 0 : 15_000);
        Voice.stop();
        Voice.setBot(null);
    }

    public static void onPlayerJoined(MinecraftServer s, ServerPlayer player) {
        if (Bots.bot(s) != null && Config.get().hasAnthropicKey()) tellAboutPrivacy(player);
    }

    private static void startThinking(MinecraftServer s, @Nullable String carried) {
        Thinker old = thinker;
        if (old != null) old.finish(false, 0);
        Thinker t = new Thinker(s, carried);
        thinker = t;
        t.start();
    }

    private static void tellAboutPrivacy(ServerPlayer p) {
        if (Bots.isBot(p) || !told.add(p.getUUID())) return;
        Config c = Config.get();
        boolean voice = c.ascolta_in_vocale && c.hasVoiceKey() && Voice.available();
        p.sendSystemMessage(Component.literal(c.nome + " è Claude, un'intelligenza artificiale: quello che scrivete in chat"
                + (voice ? " e dite a voce vicino a lui" : "") + " viene mandato ad Anthropic" + (voice ? " (e la voce a ElevenLabs)" : "")
                + " per farlo rispondere.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    // ---- every tick (server thread)

    public static void serverTick(MinecraftServer s, ServerPlayer bot) {
        server = s;
        String name = bot.getPlainTextName();
        BotInbox.Seen seen;
        while ((seen = BotInbox.poll()) != null) {
            String text = seen.text().getString().strip();
            if (text.isEmpty()) continue;
            switch (seen.kind()) {
                case CHAT -> {
                    if (bot.getUUID().equals(seen.sender())) continue;
                    ServerPlayer from = seen.sender() == null ? null : s.getPlayerList().getPlayer(seen.sender());
                    String who = from != null ? from.getPlainTextName() : "Qualcuno";
                    String where = from != null && from.level() == bot.level() ? ", " + GameState.distance(from.distanceTo(bot)) : "";
                    EVENTS.add(who + " (in chat" + where + "): " + text, true);
                }
                case SYSTEM -> {
                    // His own words come back as a chat line: skip them
                    if (text.startsWith("<" + name + ">") || isOwnLine(text)) continue;
                    EVENTS.add("[messaggio del server] " + text, true);
                }
                case ACTION_BAR -> EVENTS.add("[scritta sopra la barra] " + text, false);
                case TITLE -> EVENTS.add("[titolo sullo schermo] " + text, true);
                case DEATH -> EVENTS.add("Sei morto: " + text, true);
            }
        }
        Body body = Bots.body();
        if (body != null) {
            for (String r : body.takeReports()) EVENTS.add("[il tuo corpo] " + r, true);
        }
        if (s.getTickCount() % 20 == 0) {
            Voice.setBot(bot);
            boolean anyone = false, close = false;
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                if (Bots.isBot(p) || p.isSpectator()) continue;
                anyone = true;
                if (p.level() == bot.level() && p.distanceTo(bot) < Thinker.NEAR) close = true;
            }
            online = anyone;
            near = close;
        }
        Thinker t = thinker;
        if (t != null && EVENTS.hasImportant()) t.wake();
    }

    private static boolean isOwnLine(String text) {
        synchronized (said) {
            for (String line : said) {
                if (text.endsWith("> " + line) || text.endsWith(" " + line)) return true;
            }
        }
        return false;
    }

    private static void afterDamage(LivingEntity victim, DamageSource source, float base, float taken, boolean blocked) {
        if (!(victim instanceof ServerPlayer p) || !Bots.isBot(p) || taken <= 0) return;
        long now = System.currentTimeMillis();
        Entity by = source.getEntity();
        // A player hitting him (or a big hit, or little life left) is worth thinking about at once; the small and
        // repeated ones (sunburn, a cactus...) only once every few seconds and without waking him up
        boolean important = by instanceof Player || taken >= 4 || p.getHealth() <= p.getMaxHealth() * 0.3f;
        if (now - lastHurtEvent < (important ? 1500 : 6000)) return;
        lastHurtEvent = now;
        String who = by != null ? by.getName().getString() : cause(source.type().msgId());
        EVENTS.add("Ti ha fatto male " + who + " (-" + GameState.half(taken) + " di vita, ora hai " + GameState.half(p.getHealth()) + "/"
                + GameState.half(p.getMaxHealth()) + ")", important);
    }

    /** A few causes of damage in words; the others keep the game's name (Claude understands them). */
    private static String cause(String id) {
        return switch (id) {
            case "fall" -> "una caduta";
            case "inFire", "onFire", "campfire" -> "il fuoco";
            case "lava" -> "la lava";
            case "hotFloor" -> "il magma";
            case "drown" -> "l'acqua (stai affogando)";
            case "starve" -> "la fame";
            case "inWall" -> "un blocco (stai soffocando)";
            case "cactus" -> "un cactus";
            case "sweetBerryBush" -> "un cespuglio di bacche";
            case "lightningBolt" -> "un fulmine";
            case "freeze" -> "il gelo";
            case "magic", "indirectMagic" -> "una magia";
            case "wither" -> "l'appassimento";
            case "explosion", "explosion.player" -> "un'esplosione";
            case "outOfWorld" -> "il vuoto";
            default -> id;
        };
    }

    /** Something his senses noticed, for the next thought (it does not wake him up). */
    public static void observe(String line) {
        EVENTS.add(line, false);
    }

    /** What a player said near him on the voice chat (already written down by the transcription). */
    public static void heard(String speaker, String text, double distance) {
        if (text == null || text.isBlank()) return;
        EVENTS.add(speaker + " (a voce, " + GameState.distance(distance) + "): " + text.strip(), true);
        Thinker t = thinker;
        if (t != null) t.wake();
    }

    public static void addListening(double seconds) {
        SPENDING.addListening(seconds);
    }

    // ---- speaking

    public static void speak(MinecraftServer s, ServerPlayer bot, String text) {
        speak(s, bot, text, true);
    }

    public static void speak(MinecraftServer s, ServerPlayer bot, String text, boolean aloud) {
        String t = text.replace('\n', ' ').strip();
        if (t.length() > 256) t = t.substring(0, 253) + "...";
        Config c = Config.get();
        boolean voice = aloud && c.parla_in_vocale && Voice.available() && c.hasVoiceKey();
        if (c.scrive_in_chat || !voice) {
            s.getPlayerList().broadcastSystemMessage(Component.translatable("chat.type.text", bot.getDisplayName(), Component.literal(t)), false);
        }
        synchronized (said) {
            said.add(t);
            while (said.size() > 12) said.poll();
        }
        if (voice && Voice.say(t)) SPENDING.addSpeech(t.length());
        Claudetto.LOG.info("<{}> {}", bot.getPlainTextName(), t);
    }

    static void tellEveryone(String text) {
        MinecraftServer s = server;
        if (s == null) return;
        s.execute(() -> s.getPlayerList().broadcastSystemMessage(Component.literal(text).withStyle(ChatFormatting.GRAY), false));
    }

    /** A red line to the operators online, and the same in the log (for the parts of the mod outside the brain). */
    public static void warnOperators(String text) {
        tellOperators(text);
    }

    static void tellOperators(String text) {
        MinecraftServer s = server;
        if (s == null) return;
        s.execute(() -> {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                if (!Bots.isBot(p) && s.getPlayerList().isOp(p.nameAndId())) p.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.RED));
            }
        });
        Claudetto.LOG.warn(text);
    }

    // ---- commands

    static boolean paused() {
        return paused;
    }

    static boolean playersOnline() {
        return online;
    }

    static boolean playersNear() {
        return near;
    }

    public static void setPaused(boolean p) {
        paused = p;
    }

    public static boolean isPaused() {
        return paused;
    }

    public static boolean isThinking() {
        Thinker t = thinker;
        return t != null && !t.keyRejected();
    }

    public static String spendingLine() {
        return SPENDING.line();
    }

    /** After /claudetto ricarica: a new conversation with the new sheet, memory and key. */
    public static void reloadSheet() {
        MinecraftServer s = server;
        if (s == null || Bots.bot(s) == null) return;
        if (!Config.get().hasAnthropicKey()) {
            Thinker t = thinker;
            thinker = null;
            if (t != null) t.finish(false, 0);
            return;
        }
        startThinking(s, "Hanno appena ricaricato la tua scheda e le impostazioni: continua a giocare da dove eri.");
        EVENTS.add("Le tue istruzioni sono state ricaricate.", true);
    }

    /**
     * A new Anthropic key (/claudetto chiave claude): if he is in the game he thinks with it from now on, in a new
     * conversation. If he had no key before he never greeted anyone nor told them about Anthropic: he does it now.
     */
    public static void keyChanged(MinecraftServer s) {
        server = s;
        if (Bots.bot(s) == null || !Config.get().hasAnthropicKey()) return;
        boolean first = thinker == null;
        startThinking(s, first ? null : "Ti hanno appena dato una chiave nuova: continua a giocare da dove eri.");
        if (first) {
            EVENTS.add("Adesso puoi pensare e parlare: saluta in modo breve chi c'è.", true);
            for (ServerPlayer p : s.getPlayerList().getPlayers()) tellAboutPrivacy(p);
        }
    }

    /** The first ElevenLabs key: from now on what they say near him in the voice chat goes to ElevenLabs too. */
    public static void voiceKeyAdded(MinecraftServer s) {
        Config c = Config.get();
        if (Bots.bot(s) == null || !c.ascolta_in_vocale || !Voice.available()) return;
        Component text = Component.literal("Da adesso " + c.nome + " vi sente anche in vocale: quello che dite vicino a lui va a ElevenLabs "
                + "(per scriverlo) e poi ad Anthropic.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (!Bots.isBot(p)) p.sendSystemMessage(text);
        }
    }

    /** /claudetto dimentica: empties memoria.md and starts a new conversation. */
    public static void forget() {
        Memory.clear();
        MinecraftServer s = server;
        if (s != null && Bots.bot(s) != null && Config.get().hasAnthropicKey()) startThinking(s, null);
    }
}
