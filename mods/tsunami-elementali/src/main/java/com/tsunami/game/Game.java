package com.tsunami.game;

import com.tsunami.ModSounds;
import com.tsunami.Tsunami;
import com.tsunami.bunker.Bunker;
import com.tsunami.bunker.Construction;
import com.tsunami.bunker.Layout;
import com.tsunami.bunker.Upgrade;
import com.tsunami.element.Element;
import com.tsunami.net.Net;
import com.tsunami.server.ModRules;
import com.tsunami.siege.Bosses;
import com.tsunami.siege.Siege;
import com.tsunami.util.Fx;
import com.tsunami.wave.Aftermath;
import com.tsunami.wave.Destruction;
import com.tsunami.wave.Flood;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The game: calm, a titan rises, its tsunami runs over the town, the flood stands over the bunker, it
 * goes away leaving the element's marks, the element's monsters come out, then the element's boss. Beat it
 * and the next element starts with a new calm. After the void the game is won.
 */
public final class Game {
    private Game() {
    }

    /** The titan rises, roars, raises its arms and hits the ground at this tick: the wave starts. */
    public static final int TITAN_SLAM = 190;
    /** The siren starts this many ticks before the titan (with the alarm). */
    public static final int ALARM_LEAD = 400;
    /** The wave turns into a standing flood when its front is this far past the bunker. */
    public static final float FLOOD_AFTER = 60.0F;
    /** At most so long for the monsters before the boss comes anyway. */
    public static final int SIEGE_MAX = 3600;
    /** The victory lasts so long (fireworks), then it stays won. */
    public static final int VICTORY_TICKS = 600;

    private static long lastWaveSync;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Game::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            Bunker.resume(server);
            TsunamiData d = TsunamiData.get(server);
            // a flood cut short by a stop: the dome is mended and the round goes on from the monsters
            if (d.phase == Phase.WAVE || d.phase == Phase.FLOOD || d.phase == Phase.RECEDE || d.phase == Phase.TITAN) {
                ServerLevel level = server.overworld();
                Bunker.repair(level, d);
                if (d.phase == Phase.TITAN) {
                    setPhase(server, d, Phase.CALM, level.getGameTime(), level.getGameTime() + 600);
                } else {
                    endFlood(server, d, level.getGameTime());
                }
            }
        });
    }

    // ------------------------------------------------------------------ state for the clients

    public static WaveState state(TsunamiData d) {
        if (!d.bunker) {
            return WaveState.NONE;
        }
        int flags = 0;
        if (d.has(Upgrade.VETRO)) {
            flags |= WaveState.REINFORCED;
        }
        if (d.has(Upgrade.SCUDO)) {
            flags |= WaveState.SHIELD;
        }
        if (d.has(Upgrade.ALLARME)) {
            flags |= WaveState.ALARM;
        }
        if (d.has(Upgrade.RADAR)) {
            flags |= WaveState.RADAR;
        }
        if (d.doorOpen) {
            flags |= WaveState.DOOR_OPEN;
        }
        if (d.has(Upgrade.TORRETTE)) {
            flags |= WaveState.TURRETS;
        }
        if (d.has(Upgrade.LUCI)) {
            flags |= WaveState.LIGHTS;
        }
        if (d.has(Upgrade.REATTORE)) {
            flags |= WaveState.REACTOR;
        }
        // where the door looks (the clients place the pads' holograms with it)
        flags |= d.facing.get2DDataValue() << WaveState.FACING_SHIFT;
        return new WaveState(d.element, d.phase.ordinal(), d.phaseStart, d.phaseEnd, d.cx, d.base, d.cz, Layout.R, d.tx, d.ty, d.tz, d.tyaw,
                d.phase == Phase.TITAN || d.phase.flooded() ? d.titanStart : 0L, d.ox, d.oz, d.dx, d.dz, d.waveStart, d.speed, d.height,
                d.floodTop, d.recedeStart, d.recedeTicks, d.breachStart, d.integrity, flags);
    }

    public static void sync(MinecraftServer server) {
        Net.sendAll(server, new Net.WaveSync(state(TsunamiData.get(server))));
    }

    public static void syncTeam(MinecraftServer server) {
        Net.sendAll(server, team(TsunamiData.get(server)));
    }

    public static Net.TeamState team(TsunamiData d) {
        List<Integer> bank = new ArrayList<>();
        for (int b : d.bank) {
            bank.add(b);
        }
        return new Net.TeamState(bank, d.upgrades, d.defeated, d.element, d.tsunamis, new ArrayList<>(d.building), d.powers, Siege.alive());
    }

    public static void sendTo(ServerPlayer player) {
        TsunamiData d = TsunamiData.get(player.level().getServer());
        Net.send(player, new Net.WaveSync(state(d)));
        Net.send(player, team(d));
    }

    /** The flood's level now (NaN if none). */
    public static float level(TsunamiData d, long now) {
        return WaveMath.level(state(d), now);
    }

    // ------------------------------------------------------------------ phases

    static void setPhase(MinecraftServer server, TsunamiData d, Phase phase, long start, long end) {
        d.phase = phase;
        d.phaseStart = start;
        d.phaseEnd = end;
        d.changed();
        String el = d.element() == null ? "-" : d.element().id;
        if (end > start) {
            Tsunami.LOG.info("Phase {} ({}) for {} ticks", phase, el, end - start);
        } else {
            Tsunami.LOG.info("Phase {} ({}) until it is over", phase, el);
        }
        sync(server);
    }

    /** The bunker is ready: the first calm starts. */
    public static void bunkerReady(MinecraftServer server) {
        TsunamiData d = TsunamiData.get(server);
        ServerLevel level = server.overworld();
        Bunker.glow(level, d);
        if (d.phase == Phase.IDLE) {
            long now = level.getGameTime();
            setPhase(server, d, Phase.CALM, now, now + calmTicks(server));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                title(p, Component.translatable("tsunami.title.bunker").withStyle(ChatFormatting.AQUA),
                        Component.translatable("tsunami.subtitle.bunker"));
            }
        }
        syncTeam(server);
    }

    public static int calmTicks(MinecraftServer server) {
        return ModRules.get(server, ModRules.CALM_SECONDS) * 20;
    }

    /** Skips the calm (command, terminal): the titan rises now. */
    public static boolean callNow(MinecraftServer server) {
        TsunamiData d = TsunamiData.get(server);
        if (!d.bunker || d.phase != Phase.CALM || d.element() == null) {
            return false;
        }
        startTitan(server, d, server.overworld().getGameTime());
        return true;
    }

    private static void tick(MinecraftServer server) {
        Construction.tick(server);
        Bunker.tickGrants(server.overworld());
        TsunamiData d = TsunamiData.get(server);
        if (!d.bunker) {
            return;
        }
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        switch (d.phase) {
            case IDLE -> {
            }
            case CALM -> calm(server, d, level, now);
            case TITAN -> titan(server, d, level, now);
            case WAVE -> wave(server, d, level, now);
            case FLOOD -> flood(server, d, level, now);
            case RECEDE -> recede(server, d, level, now);
            case SIEGE -> {
                if (Siege.tick(level, d, now) || now - d.phaseStart > SIEGE_MAX) {
                    Siege.clear(level, d);
                    startBoss(server, d, now);
                }
            }
            case BOSS -> {
                if (Bosses.tick(level, d, now)) {
                    victory(server, d, now);
                }
            }
            case VICTORY -> {
                if (now < d.phaseEnd) {
                    Fx.fireworks(level, d, now);
                } else if (d.element() != null) {
                    // a world won before the new tsunamis (1.0 ended at the void): new titans rise
                    setPhase(server, d, Phase.CALM, now, now + calmTicks(server));
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                        title(p, Component.translatable("tsunami.title.more").withStyle(ChatFormatting.RED),
                                Component.translatable("tsunami.subtitle.more", d.element().title()));
                    }
                    syncTeam(server);
                }
            }
        }
    }

    // ------------------------------------------------------------------ calm

    private static void calm(MinecraftServer server, TsunamiData d, ServerLevel level, long now) {
        if (d.element() == null) {
            return;
        }
        boolean auto = ModRules.on(server, ModRules.AUTO);
        if (auto && d.has(Upgrade.ALLARME) && now == d.phaseEnd - ALARM_LEAD) {
            Siren.start(level, d);
        }
        if (auto && now >= d.phaseEnd) {
            startTitan(server, d, now);
        }
    }

    // ------------------------------------------------------------------ the titan

    private static void startTitan(MinecraftServer server, TsunamiData d, long now) {
        ServerLevel level = server.overworld();
        Element e = d.element();
        RandomSource r = level.getRandom();
        // the titan comes from a new side every time (the town in front of the bunker is hit first)
        float yaw = TitanPlan.direction(level, d, r);
        float fx = -Mth.sin(yaw * Mth.DEG_TO_RAD);
        float fz = Mth.cos(yaw * Mth.DEG_TO_RAD);
        // dx, dz: the direction the wave runs (from the titan to the bunker)
        d.dx = -fx;
        d.dz = -fz;
        double cx = d.cx + 0.5;
        double cz = d.cz + 0.5;
        d.tx = cx + fx * WaveMath.TITAN_DISTANCE;
        d.tz = cz + fz * WaveMath.TITAN_DISTANCE;
        d.ty = groundNear(level, d.tx, d.tz, d.base);
        d.tyaw = yaw + 180.0F;
        d.ox = d.tx + d.dx * 6.0;
        d.oz = d.tz + d.dz * 6.0;
        d.waveStart = 0L;
        d.recedeStart = 0L;
        d.breachStart = 0L;
        d.frontHit = false;
        d.integrity = 100.0F;
        d.speed = e.speed / 20.0F;
        d.height = e.waveHeight;
        d.floodTop = d.base + e.floodHeight;
        d.recedeTicks = e.recedeSeconds * 20;
        d.titanStart = now;
        Siren.stop(level, d);
        setPhase(server, d, Phase.TITAN, now, now + TITAN_SLAM);
        Tsunami.LOG.info("The titan of {} rises at {} {} {}", e.id, Math.round(d.tx), Math.round(d.ty), Math.round(d.tz));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            title(p, Component.translatable("tsunami.title.titan", e.title()), Component.translatable("tsunami.subtitle.titan"));
        }
        Fx.farSound(level, d.tx, d.ty + 40, d.tz, ModSounds.TITAN_RISE, 1.0F);
    }

    private static double groundNear(ServerLevel level, double x, double z, int fallback) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (level.getChunkSource().getChunkNow(bx >> 4, bz >> 4) == null) {
            return fallback;
        }
        return level.getHeight(Heightmap.Types.OCEAN_FLOOR, bx, bz);
    }

    private static void titan(MinecraftServer server, TsunamiData d, ServerLevel level, long now) {
        long t = now - d.phaseStart;
        if (t == 60) {
            Fx.farSound(level, d.tx, d.ty + 60, d.tz, ModSounds.TITAN_ROAR, 1.0F);
            Fx.shakeAll(level, d, 0.4F, 50);
        }
        if (now >= d.phaseEnd) {
            // the slam: the wave starts
            d.waveStart = now;
            setPhase(server, d, Phase.WAVE, now, 0L);
            Fx.farSound(level, d.tx, d.ty, d.tz, ModSounds.TITAN_SLAM, 1.0F);
            Fx.shakeAll(level, d, 1.0F, 30);
            Fx.farSound(level, d.ox, d.base + 4, d.oz, ModSounds.WAVE_ROAR, 1.0F);
        }
    }

    // ------------------------------------------------------------------ the wave and the flood

    private static void wave(MinecraftServer server, TsunamiData d, ServerLevel level, long now) {
        WaveState s = state(d);
        float front = WaveMath.front(s, now);
        float atBunker = (float) WaveMath.along(s, d.cx + 0.5, d.cz + 0.5);
        Destruction.tick(level, d, s, now);
        Flood.tick(level, d, s, now);
        // the wall hits the dome
        if (!d.frontHit && front >= atBunker - Layout.R - 1) {
            d.frontHit = true;
            Element e = d.element();
            Fx.shakeAll(level, d, 1.2F, 40);
            level.playSound(null, d.centre(), ModSounds.WAVE_HIT, SoundSource.AMBIENT, 6.0F, 1.0F);
            if (d.doorOpen && ModRules.on(server, ModRules.DOME_BREAKS)) {
                // the door was open: the wave comes straight in
                breach(server, d, level, now, true);
            } else {
                pressure(server, d, level, now, e.impact);
            }
        }
        if (front >= atBunker + FLOOD_AFTER) {
            setPhase(server, d, Phase.FLOOD, now, now + d.element().floodSeconds * 20L);
        }
        if (now % 10 == 0) {
            refresh(server, d, now);
        }
    }

    private static void flood(MinecraftServer server, TsunamiData d, ServerLevel level, long now) {
        WaveState s = state(d);
        Destruction.tick(level, d, s, now);
        Flood.tick(level, d, s, now);
        if (now % 20 == 0) {
            Element e = d.element();
            pressure(server, d, level, now, e.pressure);
            if (d.has(Upgrade.GENERATORE) && d.breachStart == 0L) {
                d.integrity = Math.min(100.0F, d.integrity + 0.3F);
            }
            if (d.has(Upgrade.STABILIZZATORE) && d.breachStart == 0L) {
                // the field stabiliser of floor 5
                d.integrity = Math.min(100.0F, d.integrity + com.tsunami.bunker.Boosts.STABILISER_MEND);
            }
            if (d.has(Upgrade.PILASTRI) && now % 60 == 0) {
                com.tsunami.bunker.Rooms.condense(level, d, e);
            }
        }
        if (now >= d.phaseEnd) {
            d.recedeStart = now;
            setPhase(server, d, Phase.RECEDE, now, now + d.recedeTicks);
            Fx.farSound(level, d.cx + 0.5, d.floodTop, d.cz + 0.5, ModSounds.FLOOD_RECEDE, 0.8F);
            Aftermath.start(level, d);
            if (d.has(Upgrade.PILASTRI)) {
                com.tsunami.bunker.Rooms.lightPillars(level, d, false);
            }
        }
        if (now % 10 == 0) {
            refresh(server, d, now);
        }
    }

    private static void recede(MinecraftServer server, TsunamiData d, ServerLevel level, long now) {
        WaveState s = state(d);
        Flood.tick(level, d, s, now);
        Aftermath.tick(level, d, s, now);
        if (now >= d.phaseEnd) {
            endFlood(server, d, now);
        }
    }

    /** The flood is gone: the dome mends, the monsters come out. */
    static void endFlood(MinecraftServer server, TsunamiData d, long now) {
        ServerLevel level = server.overworld();
        Aftermath.finish(level, d);
        Bunker.repair(level, d);
        d.tsunamis++;
        d.waveStart = 0L;
        d.recedeStart = 0L;
        d.breachStart = 0L;
        Flood.clear(level, d);
        setPhase(server, d, Phase.SIEGE, now, now + SIEGE_MAX);
        Siege.start(level, d, now);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            title(p, Component.translatable("tsunami.title.siege").withStyle(ChatFormatting.RED),
                    Component.translatable("tsunami.subtitle.siege", d.element().title()));
        }
        syncTeam(server);
    }

    /** Pressure on the dome (percent before the upgrades). */
    private static void pressure(MinecraftServer server, TsunamiData d, ServerLevel level, long now, float amount) {
        if (d.breachStart != 0L) {
            return;
        }
        float k = 1.0F;
        if (d.has(Upgrade.VETRO)) {
            k *= 0.6F;
        }
        if (d.has(Upgrade.SCUDO)) {
            k *= 0.35F;
        }
        if (d.has(Upgrade.STABILIZZATORE)) {
            k *= 0.5F;
        }
        float before = d.integrity;
        d.integrity = Math.max(0.0F, d.integrity - amount * k);
        if ((int) (before / 10) != (int) (d.integrity / 10)) {
            level.playSound(null, d.centre().above(6), ModSounds.GLASS_CREAK, SoundSource.BLOCKS, 2.0F, 0.8F + level.getRandom().nextFloat() * 0.3F);
            Bunker.cracks(level, d);
        }
        if (d.integrity <= 0.0F) {
            if (ModRules.on(server, ModRules.DOME_BREAKS)) {
                breach(server, d, level, now, false);
            } else {
                d.integrity = 1.0F;
            }
        }
        d.changed();
    }

    private static void breach(MinecraftServer server, TsunamiData d, ServerLevel level, long now, boolean door) {
        d.integrity = 0.0F;
        d.breachStart = now;
        Bunker.breach(level, d);
        sync(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            title(p, Component.translatable(door ? "tsunami.title.breach_door" : "tsunami.title.breach").withStyle(ChatFormatting.RED),
                    Component.translatable(d.has(Upgrade.ASCENSORE) ? "tsunami.subtitle.breach" : "tsunami.subtitle.breach_no_lift"));
        }
    }

    private static void refresh(MinecraftServer server, TsunamiData d, long now) {
        if (now - lastWaveSync >= 20) {
            lastWaveSync = now;
            sync(server);
        }
        if (now % 100 == 0) {
            Bunker.cracks(server.overworld(), d);
        }
    }

    // ------------------------------------------------------------------ the boss and the end of a round

    private static void startBoss(MinecraftServer server, TsunamiData d, long now) {
        setPhase(server, d, Phase.BOSS, now, 0L);
        Bosses.spawn(server.overworld(), d, now);
    }

    private static void victory(MinecraftServer server, TsunamiData d, long now) {
        Element beaten = d.element();
        d.defeated |= 1 << beaten.ordinal();
        d.element++;
        d.boss = null;
        d.changed();
        Element next = d.element();
        ServerLevel level = server.overworld();
        if (next == null) {
            d.wonAt = now;
            setPhase(server, d, Phase.VICTORY, now, now + VICTORY_TICKS);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                title(p, Component.translatable("tsunami.title.won").withStyle(ChatFormatting.GOLD), Component.translatable("tsunami.subtitle.won"));
            }
            level.playSound(null, d.centre(), ModSounds.VICTORY, SoundSource.MASTER, 4.0F, 1.0F);
        } else {
            setPhase(server, d, Phase.CALM, now, now + calmTicks(server));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                title(p, Component.translatable("tsunami.title.beaten", beaten.title()).withStyle(ChatFormatting.GOLD),
                        Component.translatable("tsunami.subtitle.beaten", next.title()));
            }
            level.playSound(null, d.centre(), ModSounds.ROUND_WON, SoundSource.MASTER, 3.0F, 1.0F);
        }
        syncTeam(server);
    }

    /** Starts the game again from the water (the bunker and its upgrades stay, the essences too). */
    public static void restart(MinecraftServer server, boolean wipe) {
        TsunamiData d = TsunamiData.get(server);
        ServerLevel level = server.overworld();
        Siege.clear(level, d);
        Bosses.clear(level, d);
        Bunker.repair(level, d);
        d.clearRound();
        d.element = 0;
        d.defeated = 0;
        d.tsunamis = 0;
        if (wipe) {
            java.util.Arrays.fill(d.bank, 0);
        }
        long now = level.getGameTime();
        if (d.bunker) {
            setPhase(server, d, Phase.CALM, now, now + calmTicks(server));
        }
        syncTeam(server);
    }

    /** Jumps to the next phase (command, for the tests and the video). */
    public static void skip(MinecraftServer server) {
        TsunamiData d = TsunamiData.get(server);
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        switch (d.phase) {
            case CALM -> startTitan(server, d, now);
            case TITAN -> d.phaseEnd = now;
            case WAVE -> {
                WaveState s = state(d);
                float atBunker = (float) WaveMath.along(s, d.cx + 0.5, d.cz + 0.5);
                d.waveStart = now - (long) ((atBunker + FLOOD_AFTER) / Math.max(0.01F, d.speed));
            }
            case FLOOD -> d.phaseEnd = now;
            case RECEDE -> d.phaseEnd = now;
            case SIEGE -> d.phaseStart = now - SIEGE_MAX - 1;
            case BOSS -> Bosses.kill(level, d);
            default -> {
            }
        }
        d.changed();
        sync(server);
    }

    /** The command: the monsters come out now (the flood, if any, is gone). */
    public static void forceSiege(MinecraftServer server) {
        TsunamiData d = TsunamiData.get(server);
        if (!d.bunker || d.element() == null) {
            return;
        }
        ServerLevel level = server.overworld();
        Siege.clear(level, d);
        Bosses.clear(level, d);
        Siren.stop(level, d);
        endFlood(server, d, level.getGameTime());
    }

    /** The command: the boss rises now. */
    public static void forceBoss(MinecraftServer server) {
        TsunamiData d = TsunamiData.get(server);
        if (!d.bunker || d.element() == null) {
            return;
        }
        ServerLevel level = server.overworld();
        Siege.clear(level, d);
        Bosses.clear(level, d);
        Siren.stop(level, d);
        if (d.phase.flooded() || d.phase == Phase.TITAN) {
            Aftermath.finish(level, d);
            Bunker.repair(level, d);
            Flood.clear(level, d);
            d.waveStart = 0L;
            d.recedeStart = 0L;
            d.breachStart = 0L;
        }
        startBoss(server, d, level.getGameTime());
    }

    /** Sets which element comes next (command). */
    public static void setElement(MinecraftServer server, Element e) {
        TsunamiData d = TsunamiData.get(server);
        ServerLevel level = server.overworld();
        Siege.clear(level, d);
        Bosses.clear(level, d);
        Bunker.repair(level, d);
        d.clearRound();
        d.element = e.ordinal();
        long now = level.getGameTime();
        if (d.bunker) {
            setPhase(server, d, Phase.CALM, now, now + calmTicks(server));
        }
        syncTeam(server);
    }

    public static void title(ServerPlayer p, Component title, Component subtitle) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    public static void playAll(ServerLevel level, SoundEvent sound, float volume, float pitch) {
        for (ServerPlayer p : level.players()) {
            level.playSound(null, p.getX(), p.getY(), p.getZ(), sound, SoundSource.MASTER, volume, pitch);
        }
    }

    public static BlockPos centre(TsunamiData d) {
        return d.centre();
    }
}
