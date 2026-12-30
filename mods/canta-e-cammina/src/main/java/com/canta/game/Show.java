package com.canta.game;

import com.canta.Canta;
import com.canta.ModSounds;
import com.canta.config.Settings;
import com.canta.guide.Guide;
import com.canta.item.Props;
import com.canta.net.Fx;
import com.canta.net.Net;
import com.canta.rule.Steps;
import com.canta.voice.Microphone;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.Nullable;

/** The show: from "avvia" on the light is green while she sings and red when she stops, until somebody writes /canta ferma. */
public final class Show {
    private Show() {
    }

    /** Ticks of drum roll before the curtain goes up, and before it counts. */
    public static final int CURTAIN = 24;
    public static final int OPENING = 56;
    /** The jokes on who gets caught (canta.multa.0, canta.multa.1...). */
    public static final int JOKES = 14;

    private static boolean syncNow;
    private static int syncTimer;
    private static int second;
    /** /canta luce: the light is held by hand (null = her voice). */
    private static @Nullable Boolean held;
    private static int nothing;
    private static int lastJoke = -1;

    public static void init() {
        Steps.init();
        ServerTickEvents.END_SERVER_TICK.register(Show::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            held = null;
            nothing = 0;
            Steps.reset();
            Calibration.reset();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer p) {
                ShowData d = ShowData.get(p.level().getServer());
                if (d.phase == ShowData.Phase.RUNNING && !d.isSinger(p.getUUID()) && canPlay(p)) {
                    d.orNew(p.getUUID(), p.getGameProfile().name()).deaths++;
                    d.changed();
                    syncSoon();
                }
            }
        });
    }

    public static void syncSoon() {
        syncNow = true;
    }

    // ------------------------------------------------------------------ the tick

    private static void tick(MinecraftServer server) {
        ShowData d = ShowData.get(server);
        try {
            ServerPlayer singer = singer(server, d);
            Calibration.tick(server);
            Microphone.tick(server, Calibration.who() != null ? Calibration.who() : d.phase == ShowData.Phase.IDLE ? null : d.singer);
            if (d.phase == ShowData.Phase.OPENING) {
                if (--d.wait <= 0) {
                    begin(server, d);
                }
                d.changed();
            } else if (d.phase == ShowData.Phase.RUNNING && !d.paused && singer != null) {
                run(server, d, singer);
                d.changed();
            }
            if (++second >= 20) {
                second = 0;
                everySecond(server, d);
            }
        } catch (RuntimeException e) {
            Canta.LOG.error("The show stumbled", e);
        }
        if (syncNow || ++syncTimer >= 40) {
            syncNow = false;
            syncTimer = 0;
            sync(server, d);
        }
    }

    private static void run(MinecraftServer server, ShowData d, ServerPlayer singer) {
        Settings s = Settings.get();
        d.elapsed++;
        boolean sings = held != null ? held : Microphone.sings();
        if (sings != d.green) {
            light(server, d, sings);
        }
        d.since++;
        if (d.green) {
            d.sung++;
            d.longest = Math.max(d.longest, d.since);
        } else {
            int boo = (int) Math.round(s.booAfter * 20.0);
            if (boo > 0 && d.since % boo == 0) {
                Fx.all(server, Fx.BOO, singer.getUUID(), d.since / 20, 0, name(d));
                Canta.LOG.info("{} has been silent for {} s: the audience boos", d.singerName, d.since / 20);
            }
        }
        Steps.tick(server, d);
        listening(d, singer);
    }

    private static void light(MinecraftServer server, ShowData d, boolean green) {
        Settings s = Settings.get();
        int before = d.since;
        d.green = green;
        d.since = 0;
        Steps.changed();
        if (!green) {
            d.stops++;
            if (s.clapAfter > 0.0 && before >= s.clapAfter * 20.0) {
                Fx.all(server, Fx.CLAP, d.singer, before / 20, 0, name(d));
            }
        }
        if (Canta.LOG.isDebugEnabled() || Microphone.debug()) {
            Canta.LOG.info("[light] {} after {} ticks ({})", green ? "green" : "red", before, Microphone.describe());
        }
        sync(server, d);
    }

    /** The first half minute: is anything at all coming from her microphone? */
    private static void listening(ShowData d, ServerPlayer singer) {
        if (Microphone.heardSomething() || held != null) {
            nothing = 0;
        } else if (++nothing == 300) {
            Fx.to(singer, Fx.NOTHING, Fx.NOBODY, Microphone.present() ? 1 : 0, 0, "");
            MinecraftServer server = singer.level().getServer();
            tellStarter(server, d, Component.literal(Microphone.present()
                    ? "Non arriva niente dal microfono di " + d.singerName + ": in Simple Voice Chat è in muto (tasto M), o deve tenere premuto il tasto per parlare? Intanto può tenere premuto Z."
                    : "Simple Voice Chat non c'è sul server: " + d.singerName + " canta tenendo premuto Z.").withStyle(ChatFormatting.GOLD));
        }
    }

    private static void everySecond(MinecraftServer server, ShowData d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (d.isSinger(p.getUUID()) && !d.singerName.equals(p.getGameProfile().name())) {
                d.singerName = p.getGameProfile().name();
                d.changed();
            }
            Member m = d.member(p.getUUID());
            if (m != null) {
                m.name = p.getGameProfile().name();
            } else if (d.phase == ShowData.Phase.RUNNING && canPlay(p) && watched(d, p)) {
                d.orNew(p.getUUID(), p.getGameProfile().name());
                syncSoon();
            }
        }
        Props.check(server, d);
    }

    public static boolean canPlay(ServerPlayer p) {
        return p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE;
    }

    /** Does he have to stand still in the red? */
    public static boolean watched(ShowData d, ServerPlayer p) {
        return !Settings.get().singerFree || !d.isSinger(p.getUUID());
    }

    public static @Nullable ServerPlayer singer(MinecraftServer server, ShowData d) {
        return d.singer == null ? null : server.getPlayerList().getPlayer(d.singer);
    }

    /** What the bar calls her. */
    public static String name(ShowData d) {
        String s = Settings.get().name;
        return s.isEmpty() ? d.singerName : s;
    }

    public static int joke() {
        int n = (int) (Math.random() * (JOKES - 1));
        lastJoke = n >= lastJoke && lastJoke >= 0 ? n + 1 : n;
        return lastJoke;
    }

    // ------------------------------------------------------------------ start and stop

    public static @Nullable String start(MinecraftServer server, @Nullable ServerPlayer by, ServerPlayer singer) {
        ShowData d = ShowData.get(server);
        if (d.phase == ShowData.Phase.RUNNING || d.phase == ShowData.Phase.OPENING) {
            return "Lo spettacolo è già cominciato: chiudilo prima con /canta ferma, o cambia cantante con /canta cantante <nome>.";
        }
        d.phase = ShowData.Phase.OPENING;
        d.wait = OPENING;
        d.paused = false;
        d.singer = singer.getUUID();
        d.singerName = singer.getGameProfile().name();
        d.starter = by == null ? null : by.getUUID();
        d.elapsed = 0;
        d.green = false;
        d.since = d.sung = d.longest = d.stops = 0;
        d.members.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (canPlay(p) && watched(d, p)) {
                d.members.add(new Member(p.getUUID(), p.getGameProfile().name()));
            }
        }
        held = null;
        nothing = 0;
        d.changed();
        Guide.reset(server);
        Props.check(server, d);
        sync(server, d);
        Fx.all(server, Fx.OPENING, d.singer, 0, 0, name(d));
        Canta.LOG.info("The show starts: {} sings, {} have to stand still ({})", d.singerName, d.members.size(), Settings.get().block ? "blocked" : "a heart each time");
        return null;
    }

    private static void begin(MinecraftServer server, ShowData d) {
        d.phase = ShowData.Phase.RUNNING;
        d.wait = 0;
        d.since = 0;
        d.changed();
        Steps.changed();
        Guide.update(server, true);
        syncSoon();
        for (String p : Settings.get().problems) {
            tellStarter(server, d, Component.literal("canta.json: " + p).withStyle(ChatFormatting.RED));
        }
    }

    public static @Nullable String stop(MinecraftServer server) {
        ShowData d = ShowData.get(server);
        if (d.phase == ShowData.Phase.IDLE) {
            return "Non c'è niente da fermare.";
        }
        boolean panel = d.phase == ShowData.Phase.RUNNING && d.elapsed > 200;
        Fx.all(server, Fx.STOPPED, Fx.NOBODY, panel ? 1 : 0, 0, "");
        Canta.LOG.info("The show is over after {}: sung {}, longest song {}, stopped {} times; {}", clock(d.elapsed), clock(d.sung), clock(d.longest), d.stops,
                String.join(", ", ranking(d).stream().map(m -> m.name + " " + m.hearts + " hearts").toList()));
        d.phase = ShowData.Phase.IDLE;
        d.paused = false;
        d.green = false;
        held = null;
        d.changed();
        Props.check(server, d);
        sync(server, d);
        Guide.update(server, true);
        return null;
    }

    /** Another singer in the middle of the show: everything else goes on. */
    public static @Nullable String change(MinecraftServer server, ServerPlayer singer) {
        ShowData d = ShowData.get(server);
        if (d.phase == ShowData.Phase.IDLE) {
            return "Non c'è uno spettacolo in corso (/canta avvia <cantante>).";
        }
        if (d.isSinger(singer.getUUID())) {
            return singer.getGameProfile().name() + " canta già.";
        }
        d.singer = singer.getUUID();
        d.singerName = singer.getGameProfile().name();
        d.green = false;
        d.since = 0;
        nothing = 0;
        Steps.changed();
        d.changed();
        Props.check(server, d);
        Fx.all(server, Fx.SINGER, d.singer, 0, 0, name(d));
        Canta.LOG.info("Now {} sings", d.singerName);
        sync(server, d);
        return null;
    }

    public static @Nullable String pause(MinecraftServer server, boolean on) {
        ShowData d = ShowData.get(server);
        if (d.phase == ShowData.Phase.IDLE) {
            return "Non c'è uno spettacolo in corso.";
        }
        if (d.paused != on) {
            d.paused = on;
            d.green = false;
            d.since = 0;
                Steps.changed();
            d.changed();
            Fx.all(server, Fx.PAUSED, Fx.NOBODY, on ? 1 : 0, 0, "");
            Canta.LOG.info("The show is {}", on ? "paused" : "going on");
            sync(server, d);
        }
        return null;
    }

    /** For the tests and the pictures: the light by hand, null = her voice again. */
    public static void hold(@Nullable Boolean green) {
        held = green;
    }

    /** The dragon is dead. */
    public static void dragonDead(MinecraftServer server) {
        ShowData d = ShowData.get(server);
        if (d.phase != ShowData.Phase.RUNNING) {
            return;
        }
        d.phase = ShowData.Phase.FINISHED;
        d.green = true;
        d.since = 0;
        d.changed();
        sync(server, d);
        Fx.all(server, Fx.VICTORY, d.singer == null ? Fx.NOBODY : d.singer, (int) (d.elapsed / 20), 0, name(d));
        Canta.LOG.info("The dragon is dead after {}", clock(d.elapsed));
    }

    // ------------------------------------------------------------------ who comes, who goes

    public static void joined(MinecraftServer server, ServerPlayer p) {
        ShowData d = ShowData.get(server);
        if (d.isSinger(p.getUUID())) {
            // she is back: everybody has a moment to stop
            d.green = false;
            d.since = 0;
            nothing = 0;
            Steps.changed();
        }
        Steps.later(p);
        syncSoon();
    }

    public static void left(ServerPlayer p) {
        Steps.forget(p.getUUID());
        Microphone.key(p.getUUID(), false);
        syncSoon();
    }

    // ------------------------------------------------------------------ the file

    public static void settingsChanged(MinecraftServer server) {
        ShowData d = ShowData.get(server);
        for (String p : Settings.get().problems) {
            tellStarter(server, d, Component.literal("canta.json: " + p).withStyle(ChatFormatting.RED));
        }
        if (Settings.get().problems.isEmpty()) {
            tellStarter(server, d, Component.literal("canta.json: riletto, tutto a posto.").withStyle(ChatFormatting.GREEN));
        }
        Guide.update(server, true);
        syncSoon();
    }

    /** To who started the show, or to the operators. */
    public static void tellStarter(MinecraftServer server, ShowData d, Component text) {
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

    /** Who has lost the most, first. */
    public static List<Member> ranking(ShowData d) {
        List<Member> out = new ArrayList<>(d.members);
        out.sort(Comparator.comparingDouble((Member m) -> -m.hearts).thenComparingInt(m -> -m.fines));
        return out;
    }

    public static Net.State state(MinecraftServer server, ShowData d) {
        Settings s = Settings.get();
        boolean waiting = d.phase == ShowData.Phase.RUNNING && singer(server, d) == null;
        int flags = (d.paused ? Net.PAUSED : 0) | (waiting ? Net.WAITING : 0) | (d.green ? Net.GREEN : 0) | (s.block ? Net.BLOCK : 0) | (s.singerFree ? Net.SINGER_FREE : 0);
        List<Net.Person> people = new ArrayList<>();
        for (Member m : ranking(d)) {
            if (!s.singerFree || !d.isSinger(m.id)) {
                people.add(new Net.Person(m.id, m.name, server.getPlayerList().getPlayer(m.id) != null, m.hearts, m.fines, m.deaths));
            }
        }
        UUID who = d.singer == null ? Fx.NOBODY : d.singer;
        return new Net.State(d.phase.ordinal(), flags, (int) d.elapsed, d.since, new Net.Singer(who, name(d), d.sung, d.longest, d.stops), people);
    }

    public static void sync(MinecraftServer server, ShowData d) {
        Net.sendAll(server, state(server, d));
    }

    /** A sound where he is, heard {@code blocks} away. */
    public static void sound(ServerPlayer p, net.minecraft.sounds.SoundEvent event, float blocks, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), event, SoundSource.PLAYERS, blocks / 16.0F, pitch);
    }

    /** The bolt that takes a heart. */
    public static void bang(ServerPlayer p) {
        sound(p, ModSounds.FINE, 32.0F, 0.92F + p.getRandom().nextFloat() * 0.16F);
    }

    public static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s % 3600 / 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
    }
}
