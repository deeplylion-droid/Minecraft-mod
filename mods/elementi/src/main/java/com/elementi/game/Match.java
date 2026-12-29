package com.elementi.game;

import com.elementi.Elementi;
import com.elementi.config.Settings;
import com.elementi.data.Gauge;
import com.elementi.data.Look;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.element.Power;
import com.elementi.guide.Guide;
import com.elementi.net.Fx;
import com.elementi.net.Net;
import com.elementi.power.Powers;
import com.elementi.power.TempBlocks;
import com.elementi.rule.Bodies;
import com.elementi.rule.Exclusives;
import com.elementi.rule.DragonFart;
import com.elementi.rule.Relics;
import com.elementi.rule.Rules;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.WeatherData;
import net.minecraft.world.level.portal.TeleportTransition;
import org.jspecify.annotations.Nullable;

/**
 * The match: the elements are dealt (or given by hand), and from there everything goes on by itself until the dragon is
 * dead and somebody writes /elementi ferma.
 */
public final class Match {
    private Match() {
    }

    // ---- the scene of the cards, the same on every client ({@link com.elementi.client.hud.CardsHud})
    /** Ticks before the first card is turned, and between one and the next. */
    public static final int FIRST_CARD = 44;
    public static final int EACH_CARD = 13;
    /** No rain for the first ten minutes. */
    private static final int FIRST_DRY = 12000;
    /** After the last card, before the elements are really on. */
    public static final int LAST_CARD = 10;
    /** In a swap everything changes at this tick. */
    public static final int SWAP_AT = 25;

    private static boolean syncNow;
    private static int syncTimer;
    private static int second;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Match::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Powers.reset();
            Bodies.reset();
            DragonFart.reset();
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof EnderDragon dragon && source.getEntity() instanceof ServerPlayer p && taken > 0.0F) {
                Member m = MatchData.get(dragon.level().getServer()).member(p.getUUID());
                if (m != null) {
                    m.dragon += taken;
                }
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer p) {
                MatchData d = MatchData.get(p.level().getServer());
                Member m = d.member(p.getUUID());
                if (m != null && d.phase == MatchData.Phase.RUNNING) {
                    m.deaths++;
                    d.changed();
                    syncSoon();
                }
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((old, fresh, alive) -> syncSoon());
    }

    public static void syncSoon() {
        syncNow = true;
    }

    // ------------------------------------------------------------------ the tick

    private static void tick(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        try {
            if (d.phase == MatchData.Phase.DEAL) {
                if (--d.deal <= 0) {
                    begin(server, d);
                }
                d.changed();
            } else if (d.playing() && !d.paused) {
                if (!d.swapping.isEmpty() && --d.deal <= 0) {
                    swapNow(server, d);
                }
                if (d.phase == MatchData.Phase.RUNNING && anybody(server, d)) {
                    d.elapsed++;
                    if (swapEvery(d) > 0 && d.swapping.isEmpty() && --d.nextSwap <= 0) {
                        swap(server, d);
                    }
                }
                d.changed();
            }
            Bodies.tick(server, d);
            if (++second >= 20) {
                second = 0;
                everySecond(server, d);
            }
        } catch (RuntimeException e) {
            Elementi.LOG.error("The match stumbled", e);
        }
        if (syncNow || ++syncTimer >= 40) {
            syncNow = false;
            syncTimer = 0;
            sync(server, d);
        }
    }

    private static boolean anybody(MinecraftServer server, MatchData d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (d.member(p.getUUID()) != null) {
                return true;
            }
        }
        return false;
    }

    private static void everySecond(MinecraftServer server, MatchData d) {
        boolean playing = d.playing();
        for (Member m : d.members) {
            m.away = server.getPlayerList().getPlayer(m.id) == null ? Math.min(m.away + 20, MatchData.GONE * 2) : 0;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Member m = d.member(p.getUUID());
            if (m != null) {
                m.name = p.getGameProfile().name();
            } else if (playing && canPlay(p) && p.isAlive() && !d.watchers.containsKey(p.getUUID())) {
                late(server, d, p);
            }
            // whatever happened (a death, another dimension, another world): he is what the match says
            Element should = playing && m != null ? m.element : null;
            if (ModData.element(p) != should) {
                Bodies.become(p, should);
            }
        }
        Relics.everySecond(server, d);
        double most = Settings.get().n("pioggia_minuti");
        if (playing && most > 0) {
            // fire cannot stay under a roof for half a day
            WeatherData w = server.getWeatherData();
            int ticks = (int) Math.round(most * 1200.0);
            if (w.isRaining() && w.getRainTime() > ticks) {
                w.setRainTime(ticks);
            }
            if (w.isThundering() && w.getThunderTime() > ticks) {
                w.setThunderTime(ticks);
            }
        }
    }

    public static boolean canPlay(ServerPlayer p) {
        return p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE;
    }

    // ------------------------------------------------------------------ who is what

    /** The elements for {@code n} players: the four, then thunder, then gas, then again from the start. */
    private static List<Element> deck(int n) {
        List<Element> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(Element.values()[i % Element.values().length]);
        }
        return out;
    }

    /** What to give to one more player: a missing one if there is, or the one with the fewest players. */
    private static Element spare(MatchData d) {
        Map<Element, Integer> count = new EnumMap<>(Element.class);
        for (Member m : d.members) {
            if (m.element != null) {
                count.merge(m.element, 1, Integer::sum);
            }
        }
        Element best = Element.FUOCO;
        int least = Integer.MAX_VALUE;
        for (Element e : Element.values()) {
            int n = count.getOrDefault(e, 0);
            if (n < least) {
                least = n;
                best = e;
            }
        }
        return best;
    }

    /** Somebody in the middle of the match without an element. */
    private static void late(MinecraftServer server, MatchData d, ServerPlayer p) {
        if (Settings.get().latePlay) {
            Member m = new Member(p.getUUID(), p.getGameProfile().name());
            Element ready = d.prepared.remove(p.getUUID());
            m.element = ready != null ? ready : spare(d);
            d.members.add(m);
            Bodies.become(p, m.element);
            Fx.to(p, Fx.LATE, m.element.ordinal(), 0, "");
            Elementi.LOG.info("{} arrived late: he is {}", m.name, m.element.id);
        } else {
            d.watchers.put(p.getUUID(), p.gameMode());
            p.setGameMode(GameType.SPECTATOR);
            Fx.to(p, Fx.LATE, -1, 0, "");
            Elementi.LOG.info("{} arrived late: he watches", p.getGameProfile().name());
        }
        d.changed();
        syncSoon();
    }

    /** /elementi dai: before the match it is for when it starts; during the match at once. */
    public static @Nullable String give(MinecraftServer server, ServerPlayer p, Element e) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.DEAL) {
            return "Stiamo dando le carte: aspetta un attimo.";
        }
        if (!d.playing()) {
            d.prepared.put(p.getUUID(), e);
            d.changed();
            return null;
        }
        backToPlay(d, p);
        Member m = d.member(p.getUUID());
        if (m == null) {
            m = new Member(p.getUUID(), p.getGameProfile().name());
            d.members.add(m);
        }
        m.element = e;
        d.swapping.remove(p.getUUID());
        Bodies.become(p, e);
        Fx.to(p, Fx.LATE, e.ordinal(), 1, "");
        d.changed();
        syncSoon();
        Guide.update(server, true);
        return null;
    }

    // ------------------------------------------------------------------ start and stop

    public static @Nullable String start(MinecraftServer server, @Nullable ServerPlayer by) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.RUNNING || d.phase == MatchData.Phase.DEAL) {
            return "La partita è già in corso: chiudila prima con /elementi ferma.";
        }
        if (d.phase == MatchData.Phase.FINISHED) {
            stop(server);
        }
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (canPlay(p)) {
                players.add(p);
            }
        }
        if (players.isEmpty()) {
            return "Non c'è nessuno in sopravvivenza (chi è in creativa o spettatore non conta).";
        }
        d.members.clear();
        d.watchers.clear();
        List<Element> deck = deck(players.size());
        Collections.shuffle(players, new Random());
        List<ServerPlayer> free = new ArrayList<>();
        for (ServerPlayer p : players) {
            Member m = new Member(p.getUUID(), p.getGameProfile().name());
            d.members.add(m);
            Element chosen = d.prepared.get(p.getUUID());
            if (chosen != null) {
                m.element = chosen;
                deck.remove(chosen);
            } else {
                free.add(p);
            }
        }
        // the four that matter first, then the others
        List<Element> left = new ArrayList<>(deck);
        while (left.size() > free.size()) {
            left.remove(left.size() - 1);
        }
        Collections.shuffle(left, new Random());
        for (int i = 0; i < free.size(); i++) {
            Member m = d.member(free.get(i).getUUID());
            m.element = left.get(i);
        }
        d.prepared.clear();
        d.phase = MatchData.Phase.DEAL;
        d.paused = false;
        d.elapsed = 0;
        d.swaps = 0;
        d.swapping.clear();
        d.nextSwap = swapEvery(d);
        d.relics.clear();
        d.found.clear();
        d.chests = 0;
        d.deal = FIRST_CARD + EACH_CARD * d.members.size() + LAST_CARD;
        d.starter = by == null ? null : by.getUUID();
        d.changed();
        Powers.reset();
        Exclusives.reset();
        DragonFart.reset();
        Guide.reset(server);
        if (Settings.get().n("pioggia_minuti") > 0) {
            // the first minutes are dry
            server.setWeatherParameters(FIRST_DRY, 0, false, false);
        }
        List<Net.Card> cards = new ArrayList<>();
        StringBuilder log = new StringBuilder();
        for (Member m : d.members) {
            cards.add(new Net.Card(m.id, m.name, m.element.ordinal(), ""));
            log.append(log.isEmpty() ? "" : ", ").append(m.name).append(" = ").append(m.element.id);
        }
        Net.sendAll(server, new Net.Cards(cards, false));
        Elementi.LOG.info("The match starts: {}", log);
        sync(server, d);
        return null;
    }

    /** The cards are on the table: everybody is his element now. */
    private static void begin(MinecraftServer server, MatchData d) {
        d.phase = MatchData.Phase.RUNNING;
        d.deal = 0;
        for (Member m : d.members) {
            ServerPlayer p = server.getPlayerList().getPlayer(m.id);
            if (p != null) {
                Bodies.become(p, m.element);
            }
            server.getPlayerList().broadcastSystemMessage(Component.empty().append(m.element.glyph()).append(" ")
                    .append(Component.literal(m.name).withColor(m.element.text)).append(Component.literal(" è ").withStyle(ChatFormatting.GRAY))
                    .append(m.element.title()), false);
        }
        d.changed();
        Fx.all(server, Fx.START, 0, 0, "");
        Guide.update(server, true);
        syncSoon();
        for (String p : Settings.get().problems) {
            tellStarter(server, d, p);
        }
    }

    public static @Nullable String stop(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.IDLE && d.prepared.isEmpty()) {
            return "Non c'è nessuna partita.";
        }
        d.phase = MatchData.Phase.IDLE;
        d.paused = false;
        d.members.clear();
        d.prepared.clear();
        d.swapping.clear();
        d.swapMinutes = -1.0;
        d.deal = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            backToPlay(d, p);
            Bodies.become(p, null);
        }
        Powers.reset();
        TempBlocks.clear(server);
        DragonFart.reset();
        d.changed();
        Fx.all(server, Fx.STOPPED, 0, 0, "");
        sync(server, d);
        Guide.update(server, true);
        Elementi.LOG.info("The match is closed");
        return null;
    }

    /** A spectator who came late goes back to his game mode. */
    static void backToPlay(MatchData d, ServerPlayer p) {
        GameType mode = d.watchers.remove(p.getUUID());
        if (mode == null) {
            return;
        }
        if (p.isSpectator() && mode != GameType.SPECTATOR) {
            p.setGameMode(mode);
            if (p.isAlive()) {
                TeleportTransition home = p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
                p.teleport(home);
                p.resetFallDistance();
            }
        }
        d.changed();
    }

    public static @Nullable String pause(MinecraftServer server, boolean on) {
        MatchData d = MatchData.get(server);
        if (!d.playing()) {
            return "Non c'è una partita in corso.";
        }
        if (d.paused != on) {
            d.paused = on;
            d.changed();
            Fx.all(server, Fx.PAUSED, on ? 1 : 0, 0, "");
            Elementi.LOG.info("The match is {}", on ? "paused" : "going on");
            syncSoon();
        }
        return null;
    }

    // ------------------------------------------------------------------ the swap

    /** Ticks between one swap and the next (0 = never). */
    public static int swapEvery(MatchData d) {
        double minutes = d.swapMinutes >= 0.0 ? d.swapMinutes : Settings.get().swapMinutes;
        return minutes <= 0.0 ? 0 : Math.max(400, (int) Math.round(minutes * 1200.0));
    }

    /** /elementi ruota: every so many minutes from now on (0 = no more). */
    public static @Nullable String rotate(MinecraftServer server, double minutes) {
        MatchData d = MatchData.get(server);
        d.swapMinutes = minutes;
        d.nextSwap = swapEvery(d);
        d.changed();
        syncSoon();
        return null;
    }

    /** Everybody takes the element of somebody else, now. */
    public static @Nullable String swap(MinecraftServer server, MatchData d) {
        d.nextSwap = swapEvery(d);
        List<Member> here = new ArrayList<>();
        for (Member m : d.members) {
            if (m.element != null) {
                here.add(m);
            }
        }
        if (d.phase != MatchData.Phase.RUNNING || here.size() < 2 || !d.swapping.isEmpty()) {
            return "Per scambiare gli elementi servono una partita in corso e almeno due giocatori.";
        }
        // everybody the element of who is a few places ahead: the turn where the fewest keep theirs
        Collections.shuffle(here, new Random());
        int best = 1;
        int kept = Integer.MAX_VALUE;
        for (int shift = 1; shift < here.size(); shift++) {
            int same = 0;
            for (int i = 0; i < here.size(); i++) {
                if (here.get(i).element == here.get((i + shift) % here.size()).element) {
                    same++;
                }
            }
            if (same < kept) {
                kept = same;
                best = shift;
            }
        }
        List<Net.Card> cards = new ArrayList<>();
        d.swapping.clear();
        for (int i = 0; i < here.size(); i++) {
            Member m = here.get(i);
            Member from = here.get((i + best) % here.size());
            d.swapping.put(m.id, from.element);
            cards.add(new Net.Card(m.id, m.name, from.element.ordinal(), from.name));
        }
        d.deal = SWAP_AT;
        d.swaps++;
        d.changed();
        Net.sendAll(server, new Net.Cards(cards, true));
        return null;
    }

    private static void swapNow(MinecraftServer server, MatchData d) {
        StringBuilder log = new StringBuilder();
        for (Map.Entry<UUID, Element> e : d.swapping.entrySet()) {
            Member m = d.member(e.getKey());
            if (m == null) {
                continue;
            }
            m.element = e.getValue();
            log.append(log.isEmpty() ? "" : ", ").append(m.name).append(" = ").append(m.element.id);
            ServerPlayer p = server.getPlayerList().getPlayer(m.id);
            if (p != null) {
                Bodies.become(p, m.element);
            }
        }
        d.swapping.clear();
        d.deal = 0;
        d.changed();
        Elementi.LOG.info("Swap {}: {}", d.swaps, log);
        Fx.all(server, Fx.SWAPPED, d.swaps, 0, "");
        Guide.update(server, true);
        syncSoon();
    }

    // ------------------------------------------------------------------ the end

    /** The dragon is dead. */
    public static void dragonDead(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (d.phase != MatchData.Phase.RUNNING) {
            return;
        }
        d.phase = MatchData.Phase.FINISHED;
        d.swapping.clear();
        d.changed();
        sync(server, d);
        Fx.all(server, Fx.VICTORY, (int) (d.elapsed / 20), 0, "");
        Elementi.LOG.info("The dragon is dead after {}", clock(d.elapsed));
    }

    public static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s % 3600 / 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
    }

    // ------------------------------------------------------------------ joining, leaving, the file

    public static void joined(MinecraftServer server, ServerPlayer p) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.IDLE) {
            backToPlay(d, p);
        }
        Member m = d.member(p.getUUID());
        Bodies.become(p, d.playing() && m != null ? m.element : null);
        syncSoon();
    }

    public static void left(ServerPlayer p) {
        Bodies.forget(p);
        syncSoon();
    }

    /** The file changed. */
    public static void settingsChanged(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        for (String p : Settings.get().problems) {
            tellStarter(server, d, p);
        }
        if (Settings.get().problems.isEmpty()) {
            tellStarter(server, d, null);
        }
        if (d.playing()) {
            if (d.swapMinutes < 0.0 && d.nextSwap <= 0) {
                d.nextSwap = swapEvery(d);
            }
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                Bodies.refresh(p);
            }
        }
        Guide.update(server, true);
        syncSoon();
    }

    /** Something wrong in the file (null = read again and fine): to who started the match, or to the operators. */
    private static void tellStarter(MinecraftServer server, MatchData d, @Nullable String problem) {
        Component text = problem == null ? Component.literal("elementi.json: riletto, tutto a posto.").withStyle(ChatFormatting.GREEN)
                : Component.literal("elementi.json: " + problem).withStyle(ChatFormatting.RED);
        ServerPlayer starter = d.starter == null ? null : server.getPlayerList().getPlayer(d.starter);
        if (starter != null) {
            starter.sendSystemMessage(text);
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (server.getPlayerList().isOp(p.nameAndId())) {
                p.sendSystemMessage(text);
            }
        }
    }

    // ------------------------------------------------------------------ the clients

    public static Net.GameState state(MinecraftServer server, MatchData d) {
        List<Net.Person> people = new ArrayList<>();
        for (Member m : d.members) {
            // during the deal nobody must know: the element comes with the cards
            int e = m.element == null || d.phase == MatchData.Phase.DEAL ? -1 : m.element.ordinal();
            people.add(new Net.Person(m.id, m.name, e, server.getPlayerList().getPlayer(m.id) != null, m.powers, m.denied, m.pain, m.dragon, m.deaths, m.exclusives));
        }
        int prices = 0;
        for (Element e : Element.values()) {
            if (Settings.get().price(e)) {
                prices |= 1 << e.ordinal();
            }
        }
        int powers = 0;
        for (Power p : Power.values()) {
            if (Settings.get().cooldown(p) >= 0) {
                powers |= 1 << p.ordinal();
            }
        }
        return new Net.GameState(d.phase.ordinal(), d.paused, (int) d.elapsed, Rules.locks(server), prices, powers,
                d.phase == MatchData.Phase.RUNNING && swapEvery(d) > 0 ? d.nextSwap : -1, people);
    }

    public static void sync(MinecraftServer server, MatchData d) {
        Net.sendAll(server, state(server, d));
    }

    /** Clears what was left on a player by the mod (attachments). */
    public static void clean(ServerPlayer p) {
        ModData.set(p, Look.NONE);
        ModData.set(p, Gauge.NONE);
    }

    /** The names of who can do it: "Mario e Luigi". */
    public static String who(MatchData d, Exclusive x) {
        List<String> names = new ArrayList<>();
        for (Member m : d.members) {
            if (m.element == x.element) {
                names.add(m.name);
            }
        }
        return String.join(" e ", names);
    }
}
