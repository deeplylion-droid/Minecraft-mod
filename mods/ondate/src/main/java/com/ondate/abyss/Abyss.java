package com.ondate.abyss;

import com.mojang.brigadier.StringReader;
import com.ondate.ModSounds;
import com.ondate.Ondate;
import com.ondate.game.Game;
import com.ondate.game.GameData;
import com.ondate.game.Phase;
import com.ondate.game.Quakes;
import com.ondate.net.Fx;
import com.ondate.net.Net;
import com.ondate.scenario.AbyssSpec;
import com.ondate.scenario.BossSpec;
import com.ondate.scenario.Scenario;
import com.ondate.scenario.Scenarios;
import com.ondate.scenario.Wave;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The house of glass that sinks: built on the surface inside a marked platform, it goes down stage by stage in a sea of its
 * own ({@link #DIMENSION}: water from top to bottom). The house does not move there: the light, the walls of the trench that
 * run upwards, the bubbles and the noises are the clients' ({@code Net.AbyssState} tells them the depth). What is real is
 * the pressure that cracks the blocks, the water that comes in, the air that runs out, the monsters. Who arrives alive at
 * the bottom wins; at the end everybody goes back up with what is left of the house.
 */
public final class Abyss {
    private Abyss() {
    }

    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, Ondate.id("abisso"));
    /** Height of the platform in the abyss (water from the bottom of the world up to 255). */
    static final int DEEP_Y = 128;
    private static final int VICTORY_TICKS = 20 * 20;
    private static final int DEFEAT_TICKS = 20 * 12;
    /** Beyond this distance from the edge of the platform the current brings the players back (before the walls of the trench). */
    private static final double LEASH = 12.0;
    /** Ticks after the boss's death before the house goes on. */
    private static final int AFTER_BOSS = 100;

    public static final ResourceKey<DamageType> NO_AIR = ResourceKey.create(Registries.DAMAGE_TYPE, Ondate.id("senza_aria"));
    public static final ResourceKey<DamageType> PRESSURE = ResourceKey.create(Registries.DAMAGE_TYPE, Ondate.id("pressione"));

    private static @Nullable Hull hull;
    private static boolean syncNow;
    private static int syncTimer;
    private static boolean hullChanged;
    private static long bossDiedAt = -1L;
    /** What was sent last about the cracks and the holes (to send it only when it changes). */
    private static int sentHash;

    public static void init() {
        SeaMonsters.init();
        ServerTickEvents.END_SERVER_TICK.register(Abyss::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            hull = null;
            bossDiedAt = -1L;
            Bottom.forget();
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            AbyssData d = AbyssData.get(server);
            if (d.phase.running() && server.getWorldData().getDifficulty() == Difficulty.PEACEFUL) {
                server.setDifficulty(Difficulty.NORMAL, true);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> died(entity));
        ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) -> respawned(player));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            syncNow = true;
            sentHash = 0;
            server.execute(() -> back(server, handler.getPlayer()));
        });
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
            if (level instanceof ServerLevel sl && holds(sl, pos)) {
                if (player instanceof ServerPlayer p && !p.isCreative()) {
                    p.sendOverlayMessage(Component.translatable("ondate.abyss.msg.platform"));
                }
                return false;
            }
            return true;
        });
        Repairs.init();
    }

    /** The platform: on the surface, or under the house in the deep. */
    private static boolean holds(ServerLevel level, BlockPos pos) {
        AbyssData d = AbyssData.get(level.getServer());
        if (level.dimension() == DIMENSION) {
            return d.phase.deep() && Platforms.inFloor(d.deep, d.width, pos);
        }
        return Platforms.isPlatform(level, d, pos);
    }

    public static boolean running(MinecraftServer server) {
        return AbyssData.get(server).phase.running();
    }

    public static @Nullable ServerLevel sea(MinecraftServer server) {
        return server.getLevel(DIMENSION);
    }

    private static @Nullable ServerLevel levelOf(MinecraftServer server, AbyssData d) {
        return d.phase.deep() ? sea(server) : server.getLevel(d.surface);
    }

    static Hull hull(AbyssData d) {
        if (hull == null) {
            hull = new Hull(d.width, d.height);
        }
        return hull;
    }

    private static @Nullable AbyssSpec spec(AbyssData d) {
        Scenario sc = Scenarios.get(d.scenario);
        return sc == null ? null : sc.abyss();
    }

    /** The stops of the house: the stages, the boss's depth if there is one, the bottom. */
    static int stops(Scenario sc) {
        return sc.waveCount() + (sc.boss() == null ? 0 : 1) + 1;
    }

    static double depthOf(Scenario sc, int stop) {
        AbyssSpec a = sc.abyss();
        if (stop < a.stages().size()) {
            return a.stages().get(stop).depth();
        }
        return stop == a.stages().size() && sc.boss() != null ? a.bossDepth() : a.bottomDepth();
    }

    static String nameOf(Scenario sc, int stop) {
        AbyssSpec a = sc.abyss();
        if (stop < a.stages().size()) {
            return a.stages().get(stop).name();
        }
        return stop == a.stages().size() && sc.boss() != null ? sc.boss().name() : a.bottomName();
    }

    private static boolean isBossStop(Scenario sc, int stop) {
        return sc.boss() != null && stop == sc.waveCount();
    }

    // ------------------------------------------------------------------ the tick

    private static void tick(MinecraftServer server) {
        AbyssData d = AbyssData.get(server);
        if (!d.phase.running()) {
            if (server.getTickCount() % 100 == 0) {
                ServerLevel sea = sea(server);
                if (sea != null) {
                    for (ServerPlayer p : List.copyOf(sea.players())) {
                        back(server, p);
                    }
                }
            }
            return;
        }
        Scenario sc = Scenarios.get(d.scenario);
        ServerLevel level = levelOf(server, d);
        if (sc == null || sc.abyss() == null || level == null) {
            Ondate.LOG.warn("Ondate: the scenario '{}' of the dive is gone: game stopped", d.scenario);
            stop(server, "Lo scenario '" + d.scenario + "' non c'è più: partita fermata.");
            return;
        }
        long now = server.getTickCount();
        keepLoaded(server, d, now);
        boolean frozen = d.paused;
        List<ServerPlayer> fighters = fighters(server, d);
        if (d.phase.under()) {
            if (now % 20 == 0) {
                members(server, d);
            }
            if (fighters.isEmpty() && d.alive() > 0) {
                // whoever is still in the game is offline: everything waits
                frozen = true;
            }
        }
        Hull h = hull(d);
        int every = d.phase == AbyssPhase.BUILD ? 20 : 5;
        if (now % every == 0 && d.phase != AbyssPhase.VICTORY && d.phase != AbyssPhase.DEFEAT) {
            // on the surface the rooms are looked for from scratch every time; in the deep the ones known stay rooms
            d.inside = h.scan(level, d.origin(), d.phase.deep() ? d.inside : new long[0]);
            if (d.phase.under()) {
                h.sea(level);
                if (!frozen) {
                    h.flow(level, sc.abyss(), d.depth, every);
                }
            }
            hullChanged = true;
        }
        if (!frozen) {
            advance(server, level, d, sc, fighters);
        }
        if (!d.phase.running()) {
            syncNow = true;
        }
        if (d.phase.under()) {
            if (!frozen) {
                air(level, d, sc.abyss(), h, fighters);
                outside(level, d, sc.abyss(), fighters);
            }
            if (d.alive() == 0 && !d.members.isEmpty()) {
                defeat(server, d);
            }
        }
        SeaMonsters.tick(level, d, sc, frozen);
        Bottom.tick(server, d);
        if (syncNow || ++syncTimer >= 20) {
            syncNow = false;
            syncTimer = 0;
            sync(server);
        }
        if (now % 5 == 0) {
            syncHull(server, d, h);
        }
    }

    /** The chunks around the house in the deep stay loaded from the moment the building starts. */
    private static void keepLoaded(MinecraftServer server, AbyssData d, long now) {
        if (now % 100 != 0) {
            return;
        }
        ServerLevel sea = sea(server);
        if (sea != null) {
            sea.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(d.deep.offset(d.width / 2, 0, d.width / 2)), 4);
        }
    }

    private static void advance(MinecraftServer server, ServerLevel level, AbyssData d, Scenario sc, List<ServerPlayer> fighters) {
        AbyssSpec a = sc.abyss();
        switch (d.phase) {
            case BUILD -> {
                if (--d.remaining <= 0) {
                    siren(server, d, sc);
                }
            }
            case SIREN -> {
                if (d.remaining > 0) {
                    d.remaining--;
                } else {
                    Hull h = hull(d);
                    if (server.getTickCount() % 10 == 0) {
                        d.inside = h.scan(level, d.origin(), new long[0]);
                    }
                    if (h.closed() || d.waited >= 20 * a.waitIfOpen()) {
                        sink(server, d, sc);
                    } else {
                        if (d.waited++ % 60 == 0) {
                            Fx.all(server, Fx.ABYSS_OPEN, a.waitIfOpen() - d.waited / 20, 0.0F, "");
                            syncNow = true;
                        }
                    }
                }
            }
            case DIVE -> {
                d.elapsed++;
                d.remaining = Math.max(0L, d.total - d.elapsed);
                double t = d.total <= 0 ? 1.0 : Mth.clamp(d.elapsed / (double) d.total, 0.0, 1.0);
                d.depth = Mth.lerp(ease(t), d.from, d.to);
                if (d.depth >= a.darkBelow() && Platforms.lampsOut(level, d.deep, d.width)) {
                    // from here on only the players' lights are left
                    Vec3 c = Platforms.centre(d.deep, d.width);
                    level.playSound(null, c.x, c.y + 2.0, c.z, ModSounds.ABYSS_LIGHTS_OUT, SoundSource.BLOCKS, 2.5F, 1.0F);
                    Fx.all(server, Fx.ABYSS_DARK, 0, (float) d.depth, "");
                    Ondate.LOG.info("Ondate: the lamps of the platform go out at {} m", (int) d.depth);
                }
                pressing(level, d, a, 0.5F);
                if (d.elapsed >= d.total) {
                    arrive(server, level, d, sc);
                }
            }
            case STAGE -> {
                AbyssSpec.Stage s = a.stages().get(Math.min(d.stop, a.stages().size() - 1));
                d.elapsed++;
                d.remaining = Math.max(0L, 20L * s.seconds() - d.elapsed);
                Wave w = sc.wave(d.stop);
                if (w != null) {
                    SeaMonsters.spawnDue(server, level, d, sc, w.groups(), d.stop);
                }
                pressing(level, d, a, 1.0F);
                if (s.cracks() > 0 && (d.elapsed - 60) % (20L * s.every()) == 0 && d.elapsed >= 60) {
                    squeeze(level, d, a, s.cracks());
                }
                if (d.remaining <= 0) {
                    dive(server, d, sc, d.stop + 1);
                }
            }
            case BOSS -> {
                d.elapsed++;
                BossSpec b = sc.boss();
                AbyssSpec.Stage last = a.stages().getLast();
                pressing(level, d, a, 1.0F);
                if (bossDiedAt >= 0L) {
                    if (level.getGameTime() - bossDiedAt >= AFTER_BOSS || level.getGameTime() < bossDiedAt) {
                        bossDiedAt = -1L;
                        dive(server, d, sc, d.stop + 1);
                    }
                    break;
                }
                if (last.cracks() > 0 && (d.elapsed - 160) % (20L * last.every()) == 0 && d.elapsed >= 160) {
                    squeeze(level, d, a, last.cracks());
                }
                if (b == null || d.bossBeaten) {
                    dive(server, d, sc, d.stop + 1);
                    break;
                }
                if (!d.bossOut) {
                    SeaMonsters.spawnBoss(server, level, d, sc, b);
                } else {
                    SeaMonsters.spawnDue(server, level, d, sc, b.escort(), d.stop);
                }
                d.remaining = a.bossSeconds() <= 0 ? 0L : Math.max(0L, 20L * a.bossSeconds() - d.elapsed);
                if (a.bossSeconds() > 0 && d.remaining <= 0 || d.bossOut && d.elapsed > 600 && d.elapsed % 40 == 0 && !SeaMonsters.bossThere(d)) {
                    Ondate.LOG.info("Ondate: the boss lets the house go");
                    SeaMonsters.leave(level, d);
                    bossDiedAt = level.getGameTime() - AFTER_BOSS + 50;
                    Fx.all(server, Fx.ABYSS_BOSS_DEAD, 0, 0.0F, "");
                }
            }
            case VICTORY, DEFEAT -> {
                if (--d.remaining <= 0) {
                    surface(server, d);
                }
                if (d.phase == AbyssPhase.VICTORY && d.remaining % 14 == 0 && d.remaining > 40) {
                    Bottom.fireworks(level, d);
                }
            }
            default -> {
            }
        }
        d.changed();
    }

    /** Slow at the start and at the end. */
    static double ease(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    // ------------------------------------------------------------------ the phases

    private static void siren(MinecraftServer server, AbyssData d, Scenario sc) {
        d.phase = AbyssPhase.SIREN;
        d.remaining = 20L * sc.alarmSeconds();
        d.total = d.remaining;
        d.waited = 0;
        d.changed();
        syncNow = true;
        Ondate.LOG.info("Ondate: the house is about to sink");
        Fx.all(server, Fx.ABYSS_SIREN, sc.alarmSeconds(), 0.0F, sc.name());
    }

    /** The house, with everything and everybody, goes into the deep. */
    private static void sink(MinecraftServer server, AbyssData d, Scenario sc) {
        ServerLevel up = server.getLevel(d.surface);
        ServerLevel sea = sea(server);
        if (up == null || sea == null) {
            Ondate.LOG.error("Ondate: the dimension of the abyss is missing");
            stop(server, "Manca la dimensione dell'abisso: riavvia il server.");
            return;
        }
        AbyssSpec a = sc.abyss();
        Hull h = hull(d);
        d.inside = h.scan(up, d.top, new long[0]);
        boolean closed = h.closed();
        List<ServerPlayer> going = new ArrayList<>();
        d.members.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean plays = (p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE) && p.isAlive();
            if (plays) {
                d.members.put(p.getUUID(), new AbyssData.Member(p.getGameProfile().name(), p.gameMode(), false));
                going.add(p);
            } else if (p.isAlive() && p.level() == up && p.position().distanceToSqr(Platforms.centre(d.top, d.width)) < 96.0 * 96.0) {
                // who films comes along
                going.add(p);
            }
        }
        // no duplicates: the chests of the house that stays above are emptied when it comes back
        Platforms.carry(up, d.top, sea, d.deep, d.width, d.height);
        d.phase = AbyssPhase.DIVE;
        d.inside = h.scan(sea, d.deep, d.inside);
        h.sea(sea);
        d.cracks.clear();
        d.air = 20.0 * a.air();
        d.depth = 0.0;
        d.spawned = new int[0];
        d.failed = new int[0];
        d.boss = null;
        d.bossOut = false;
        d.bossBeaten = false;
        bossDiedAt = -1L;
        d.reached = 0;
        for (ServerPlayer p : going) {
            down(p, up, sea, d, h);
            if (d.members.containsKey(p.getUUID())) {
                give(p, a.tools(), true);
            }
        }
        d.extra = sc.extra(Math.max(1, d.members.size()));
        Ondate.LOG.info("Ondate: the house sinks with {} players (closed: {}, {} cells of air, {} rooms)", d.members.size(), closed, h.volume(), h.rooms.size());
        Fx.all(server, Fx.ABYSS_SINK, 0, 0.0F, "");
        dive(server, d, sc, 0);
    }

    /** Into the house of the deep, in the same place he had in the one above (or where there is room). */
    private static void down(ServerPlayer p, ServerLevel up, ServerLevel sea, AbyssData d, Hull h) {
        Vec3 rel = p.position().subtract(d.top.getX(), d.top.getY(), d.top.getZ());
        Vec3 to = new Vec3(d.deep.getX() + rel.x, d.deep.getY() + rel.y, d.deep.getZ() + rel.z);
        boolean plays = p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE;
        boolean near = p.level() == up && rel.lengthSqr() < 96.0 * 96.0;
        if (plays && (!near || !h.isRoom(BlockPos.containing(to.add(0.0, 0.2, 0.0))))) {
            to = room(d, h, to);
        } else if (!near) {
            to = Platforms.centre(d.deep, d.width);
        } else if (!plays) {
            to = new Vec3(to.x, Mth.clamp(to.y, 4.0, 250.0), to.z);
        }
        p.stopRiding();
        p.teleportTo(sea, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
        p.fallDistance = 0.0;
    }

    /** A place to stand in the house (the middle of the platform if there is none). */
    private static Vec3 room(AbyssData d, Hull h, Vec3 near) {
        BlockPos stand = h.stand(BlockPos.containing(near));
        return stand != null ? Vec3.atBottomCenterOf(stand) : Platforms.centre(d.deep, d.width);
    }

    /** Towards the stop {@code stop} (a stage, the boss, the bottom). */
    private static void dive(MinecraftServer server, AbyssData d, Scenario sc, int stop) {
        ServerLevel level = sea(server);
        stop = Math.min(stop, stops(sc) - 1);
        d.phase = AbyssPhase.DIVE;
        d.stop = stop;
        d.from = d.depth;
        d.to = depthOf(sc, stop);
        d.elapsed = 0;
        d.total = 20L * sc.abyss().descent();
        d.remaining = d.total;
        d.spawned = new int[0];
        d.failed = new int[0];
        d.changed();
        syncNow = true;
        if (level != null) {
            SeaMonsters.leave(level, d);
            if (stop == stops(sc) - 1) {
                Bottom.start(level, d);
            }
        }
        SeaMonsters.removeBar();
        Ondate.LOG.info("Ondate: down to {} ({} m)", nameOf(sc, stop), (int) d.to);
        Fx.all(server, Fx.ABYSS_DIVE, stop + 1, (float) d.to, nameOf(sc, stop));
    }

    private static void arrive(MinecraftServer server, ServerLevel level, AbyssData d, Scenario sc) {
        d.depth = d.to;
        d.elapsed = 0;
        d.reached = Math.max(d.reached, d.stop + 1);
        d.spawned = new int[0];
        d.failed = new int[0];
        d.extra = sc.extra(Math.max(1, d.alive()));
        syncNow = true;
        if (d.stop == stops(sc) - 1) {
            landed(server, level, d, sc);
        } else if (isBossStop(sc, d.stop)) {
            d.phase = AbyssPhase.BOSS;
            d.bossOut = false;
            d.boss = null;
            d.bossBeaten = false;
            bossDiedAt = -1L;
            d.total = 20L * sc.abyss().bossSeconds();
            d.remaining = d.total;
            Ondate.LOG.info("Ondate: the boss's depth, {} m", (int) d.depth);
            Fx.all(server, Fx.ABYSS_BOSS, d.stop + 1, (float) d.depth, sc.boss().name());
        } else {
            AbyssSpec.Stage s = sc.abyss().stages().get(d.stop);
            d.phase = AbyssPhase.STAGE;
            d.total = 20L * s.seconds();
            d.remaining = d.total;
            Ondate.LOG.info("Ondate: stage {} of {}: {} ({} m), {} s", d.stop + 1, sc.waveCount(), s.name(), s.depth(), s.seconds());
            Fx.all(server, Fx.ABYSS_STAGE, d.stop + 1, (float) d.depth, s.name());
        }
        d.changed();
    }

    /** The house touches the bottom: somebody alive has won. */
    private static void landed(MinecraftServer server, ServerLevel level, AbyssData d, Scenario sc) {
        d.phase = AbyssPhase.VICTORY;
        d.remaining = VICTORY_TICKS;
        d.total = VICTORY_TICKS;
        d.cracks.clear();
        SeaMonsters.dismiss(level, d.gameId);
        SeaMonsters.removeBar();
        Vec3 c = Platforms.centre(d.deep, d.width);
        Quakes.rumble(level, c.x, c.y, c.z, 96.0, 1.0F, 30);
        Bottom.dust(level, d);
        for (ServerPlayer p : fighters(server, d)) {
            p.setAirSupply(p.getMaxAirSupply());
        }
        syncNow = true;
        Ondate.LOG.info("Ondate: the house is on the bottom ({} m): victory, {} alive of {}", (int) d.depth, d.alive(), d.members.size());
        Fx.all(server, Fx.ABYSS_BOTTOM, d.alive(), (float) d.depth, sc.abyss().bottomName());
    }

    private static void defeat(MinecraftServer server, AbyssData d) {
        if (d.phase != AbyssPhase.DIVE) {
            d.elapsed = 1;
            d.total = 1;
        }
        // (in the middle of a dive the screens stay where the house was: elapsed of total)
        d.phase = AbyssPhase.DEFEAT;
        d.remaining = DEFEAT_TICKS;
        d.changed();
        syncNow = true;
        SeaMonsters.removeBar();
        Ondate.LOG.info("Ondate: nobody left at {} m", (int) d.depth);
        Fx.all(server, Fx.ABYSS_DEFEAT, d.reached, (float) d.depth, "");
    }

    /** Everybody back up, with the house as it is now. */
    private static void surface(MinecraftServer server, AbyssData d) {
        ServerLevel up = server.getLevel(d.surface);
        ServerLevel sea = sea(server);
        if (up == null) {
            up = server.overworld();
        }
        if (sea != null && d.phase.deep()) {
            SeaMonsters.dismiss(sea, d.gameId);
            Platforms.carry(sea, d.deep, up, d.top, d.width, d.height);
            // (the platform's own lamps are lit again)
            Platforms.floor(up, d.top, d.width);
            Platforms.fish(sea, d.deep, up, d.top, d.width, d.height);
            for (ServerPlayer p : List.copyOf(sea.players())) {
                if (!p.isAlive()) {
                    continue;
                }
                Vec3 rel = p.position().subtract(d.deep.getX(), d.deep.getY(), d.deep.getZ());
                AbyssData.Member m = d.members.get(p.getUUID());
                raise(up, d, p, rel, m);
            }
        }
        for (Map.Entry<UUID, AbyssData.Member> e : List.copyOf(d.members.entrySet())) {
            // who is offline gets back up when he joins (see back()), who looks at the death screen when he respawns
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null && p.isAlive() || p == null && !e.getValue().out) {
                d.members.remove(e.getKey());
            }
        }
        SeaMonsters.removeBar();
        Bottom.forget();
        d.phase = AbyssPhase.IDLE;
        d.paused = false;
        d.cracks.clear();
        d.remaining = 0;
        d.boss = null;
        d.bossOut = false;
        bossDiedAt = -1L;
        hull = null;
        d.changed();
        syncNow = true;
        sync(server);
        Net.sendAll(server, new Net.Cracks(List.of(), List.of()));
        Fx.all(server, Fx.ABYSS_SURFACE, 0, 0.0F, "");
        Game.syncSoon();
        Ondate.LOG.info("Ondate: the house is back on the surface");
    }

    private static void raise(ServerLevel up, AbyssData d, ServerPlayer p, Vec3 rel, AbyssData.@Nullable Member m) {
        if (m != null && m.out && p.gameMode() == GameType.SPECTATOR) {
            p.setGameMode(m.mode);
        }
        boolean inside = rel.x > 0.0 && rel.z > 0.0 && rel.x < d.width && rel.z < d.width && rel.y >= 0.9 && rel.y < d.height + 1;
        Vec3 to = new Vec3(d.top.getX() + rel.x, d.top.getY() + rel.y, d.top.getZ() + rel.z);
        if (!inside || p.gameMode() != GameType.SPECTATOR && !up.noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(to))) {
            Vec3 near = inside ? to : Platforms.centre(d.top, d.width);
            to = Platforms.stand(up, d.top, d.width, d.height, near, p);
            if (to == null) {
                to = Platforms.centre(d.top, d.width);
                BlockPos top = up.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(to));
                to = new Vec3(to.x, Math.max(to.y, top.getY()), to.z);
            }
        }
        p.stopRiding();
        p.teleportTo(up, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
        p.fallDistance = 0.0;
        p.setAirSupply(p.getMaxAirSupply());
        if (m != null && p.isAlive()) {
            // the game is over: nobody goes on with half a heart
            p.setHealth(p.getMaxHealth());
            p.getFoodData().setFoodLevel(20);
            p.clearFire();
        }
    }

    /** Somebody in the abyss without a game (he was away when it ended): back to the surface. */
    private static void back(MinecraftServer server, ServerPlayer p) {
        AbyssData d = AbyssData.get(server);
        if (p.level().dimension() != DIMENSION || d.phase.deep()) {
            return;
        }
        ServerLevel up = server.getLevel(d.surface);
        raise(up == null ? server.overworld() : up, d, p, new Vec3(-1.0, 0.0, 0.0), d.members.remove(p.getUUID()));
        d.changed();
        Ondate.LOG.info("Ondate: {} brought back to the surface", p.getPlainTextName());
    }

    // ------------------------------------------------------------------ the players

    static List<ServerPlayer> fighters(MinecraftServer server, AbyssData d) {
        List<ServerPlayer> out = new ArrayList<>();
        for (Map.Entry<UUID, AbyssData.Member> e : d.members.entrySet()) {
            ServerPlayer p = e.getValue().out ? null : server.getPlayerList().getPlayer(e.getKey());
            if (p != null && p.isAlive() && !p.isSpectator() && !p.isCreative()) {
                out.add(p);
            }
        }
        return out;
    }

    /** Every second: who joined comes down too, who went to creative by himself is no longer counted, nobody gets lost. */
    private static void members(MinecraftServer server, AbyssData d) {
        ServerLevel sea = sea(server);
        if (sea == null) {
            return;
        }
        Hull h = hull(d);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            AbyssData.Member m = d.members.get(p.getUUID());
            boolean plays = p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE;
            if (m == null && plays && p.isAlive()) {
                d.members.put(p.getUUID(), new AbyssData.Member(p.getGameProfile().name(), p.gameMode(), false));
                Ondate.LOG.info("Ondate: {} joins the house", p.getPlainTextName());
                syncNow = true;
            } else if (m != null && !m.out && !plays) {
                d.members.remove(p.getUUID());
                syncNow = true;
                continue;
            }
            if (plays && p.isAlive() && p.level() != sea && (m == null || !m.out)) {
                p.stopRiding();
                Vec3 to = room(d, h, Platforms.centre(d.deep, d.width));
                p.teleportTo(sea, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
            }
        }
        d.changed();
    }

    private static void died(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        AbyssData d = AbyssData.get(server);
        if (!d.phase.under()) {
            return;
        }
        if (entity instanceof ServerPlayer p) {
            AbyssData.Member m = d.members.get(p.getUUID());
            if (m != null && !m.out) {
                m.out = true;
                d.changed();
                syncNow = true;
                Ondate.LOG.info("Ondate: {} is out at {} m ({} left)", m.name, (int) d.depth, d.alive());
                Fx.all(server, Fx.PLAYER_OUT, d.alive(), 0.0F, m.name);
            }
        } else if (entity.getUUID().equals(d.boss)) {
            d.bossBeaten = true;
            bossDiedAt = level.getGameTime();
            d.changed();
            syncNow = true;
            Ondate.LOG.info("Ondate: the boss of the abyss is dead");
            Fx.all(server, Fx.ABYSS_BOSS_DEAD, 1, 0.0F, "");
        }
    }

    /** Who is out watches from inside the house. */
    private static void respawned(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        AbyssData d = AbyssData.get(server);
        AbyssData.Member m = d.members.get(p.getUUID());
        ServerLevel sea = sea(server);
        if (m == null) {
            return;
        }
        if (!d.phase.deep() || sea == null) {
            // it was over before he pressed the button: on the platform with the others
            ServerLevel up = server.getLevel(d.surface);
            if (up != null) {
                raise(up, d, p, new Vec3(-1.0, 0.0, 0.0), m);
            }
            d.members.remove(p.getUUID());
            d.changed();
            return;
        }
        if (!m.out) {
            // he died when the game was already decided: back in the house with the others, as he was
            Vec3 to = room(d, hull(d), Platforms.centre(d.deep, d.width));
            p.teleportTo(sea, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
            return;
        }
        p.setGameMode(GameType.SPECTATOR);
        Vec3 to = Platforms.centre(d.deep, d.width).add(0.0, 1.5, 0.0);
        p.teleportTo(sea, to.x, to.y, to.z, Set.of(), p.getYRot(), 0.0F, true);
    }

    /** Gives a list of items written as in /give, each with how many at the end. {@code ready}: worn, or in the hotbar. */
    static void give(ServerPlayer p, List<String> items, boolean ready) {
        for (String line : items) {
            String s = line.trim();
            int count = 1;
            int cut = s.lastIndexOf(' ');
            if (cut > 0 && s.substring(cut + 1).matches("[0-9]{1,5}")) {
                count = Math.max(1, Integer.parseInt(s.substring(cut + 1)));
                s = s.substring(0, cut).trim();
            }
            try {
                var input = new ItemParser(p.registryAccess()).parse(new StringReader(s));
                while (count > 0) {
                    ItemStack one = input.createItemStack(1);
                    int n = Math.min(count, one.getMaxStackSize());
                    ItemStack stack = input.createItemStack(n);
                    count -= n;
                    if (ready && toHand(p, stack)) {
                        continue;
                    }
                    if (!p.getInventory().add(stack) && !stack.isEmpty()) {
                        p.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
                    }
                }
            } catch (Exception e) {
                Ondate.LOG.warn("Ondate: cannot give '{}': {}", line, e.getMessage());
            }
        }
    }

    /** A tool goes where it can be used at once: a helmet on the head, the rest in the hotbar (what was there goes in the bag). */
    private static boolean toHand(ServerPlayer p, ItemStack stack) {
        if (stack.getMaxStackSize() > 1) {
            return false;
        }
        Equippable worn = stack.get(DataComponents.EQUIPPABLE);
        if (worn != null && worn.slot().isArmor()) {
            if (!p.getItemBySlot(worn.slot()).isEmpty()) {
                return false;
            }
            p.setItemSlot(worn.slot(), stack);
            return true;
        }
        Inventory inv = p.getInventory();
        int to = -1;
        for (int i = 0; i < Inventory.SELECTION_SIZE && to < 0; i++) {
            if (inv.getItem(i).isEmpty()) {
                to = i;
            }
        }
        for (int i = 0; i < Inventory.SELECTION_SIZE && to < 0; i++) {
            // (a pile of blocks makes room, a tool or the remote does not)
            if (inv.getItem(i).getMaxStackSize() > 1) {
                to = i;
            }
        }
        if (to < 0) {
            return false;
        }
        ItemStack before = inv.getItem(to);
        inv.setItem(to, stack);
        if (!before.isEmpty() && !inv.add(before) && !before.isEmpty()) {
            p.drop(before, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        return true;
    }

    // ------------------------------------------------------------------ pressure

    /** The cracks grow; the ones nobody repaired give way. */
    private static void pressing(ServerLevel level, AbyssData d, AbyssSpec a, float speed) {
        if (d.cracks.isEmpty()) {
            return;
        }
        int repair = a.stages().get(Mth.clamp(d.stop, 0, a.stages().size() - 1)).repair();
        float step = speed / (20.0F * repair);
        for (AbyssData.Crack c : List.copyOf(d.cracks.values())) {
            BlockState s = level.getBlockState(c.pos);
            if (Hull.open(s)) {
                d.cracks.remove(c.pos);
                continue;
            }
            int before = stage(c.progress);
            c.progress += step;
            if (c.progress >= 1.0F) {
                burst(level, d, c.pos);
            } else if (stage(c.progress) != before) {
                sound(level, c.pos, ModSounds.ABYSS_CRACK, 1.0F, 1.1F - 0.15F * stage(c.progress));
            }
        }
    }

    /** How a crack looks: 1, 2 or 3. */
    public static int stage(float progress) {
        return progress < 0.34F ? 1 : progress < 0.67F ? 2 : 3;
    }

    /** The pressure hits: {@code n} blocks of the shell crack together. */
    static int squeeze(ServerLevel level, AbyssData d, AbyssSpec a, int n) {
        Hull h = hull(d);
        List<BlockPos> shell = new ArrayList<>(h.shell(true));
        if (shell.isEmpty()) {
            shell.addAll(h.shell(false));
        }
        Collections.shuffle(shell, new java.util.Random(level.getRandom().nextLong()));
        List<BlockPos> hit = new ArrayList<>();
        for (int round = 0; round < 2 && hit.size() < n; round++) {
            for (BlockPos p : shell) {
                if (hit.size() >= n) {
                    break;
                }
                BlockState s = level.getBlockState(p);
                if (d.cracks.containsKey(p) || hit.contains(p) || a.isResistant(s) || s.getBlock().defaultDestroyTime() < 0.0F) {
                    continue;
                }
                float chance = a.isFragile(s) ? 1.0F : a.others();
                if (chance <= 0.0F || level.getRandom().nextFloat() > chance) {
                    continue;
                }
                hit.add(p);
            }
        }
        for (BlockPos p : hit) {
            d.cracks.put(p, new AbyssData.Crack(p, 0.04F));
            sound(level, p, ModSounds.ABYSS_CRACK, 1.6F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
        if (!hit.isEmpty()) {
            Vec3 c = Platforms.centre(d.deep, d.width);
            level.playSound(null, c.x, c.y, c.z, ModSounds.ABYSS_CREAK, SoundSource.BLOCKS, 2.0F, 0.85F + level.getRandom().nextFloat() * 0.3F);
            Quakes.rumble(level, c.x, c.y, c.z, 64.0, 0.35F, 12);
            Fx.all(level.getServer(), Fx.ABYSS_CRACK, hit.size(), 0.0F, "");
        }
        d.changed();
        return hit.size();
    }

    /** A monster's blow on a block of the house: a crack, or a deeper one. */
    static void strike(ServerLevel level, AbyssData d, AbyssSpec a, BlockPos pos, float hurt) {
        BlockState s = level.getBlockState(pos);
        if (hurt <= 0.0F || Hull.open(s) || s.getBlock().defaultDestroyTime() < 0.0F || Platforms.inFloor(d.deep, d.width, pos)) {
            return;
        }
        float k = a.isResistant(s) ? 0.0F : a.isFragile(s) ? 0.34F : 0.34F * Mth.clamp(a.others(), 0.0F, 1.0F);
        if (k <= 0.0F) {
            return;
        }
        AbyssData.Crack c = d.cracks.computeIfAbsent(pos.immutable(), p -> new AbyssData.Crack(p, 0.0F));
        c.progress += k * hurt;
        sound(level, pos, ModSounds.ABYSS_CRACK, 1.2F, 1.0F);
        if (c.progress >= 1.0F) {
            burst(level, d, pos);
        }
        d.changed();
    }

    /** The block gives way: the sea comes in. */
    static void burst(ServerLevel level, AbyssData d, BlockPos pos) {
        d.cracks.remove(pos);
        BlockState s = level.getBlockState(pos);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), true, false, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 60,
                0.3, 0.3, 0.3, 0.2);
        level.setBlock(pos, Blocks.WATER.defaultBlockState(), Hull.QUIET);
        if (s.hasBlockEntity()) {
            level.removeBlockEntity(pos);
        }
        for (Direction dir : Direction.values()) {
            // the other half of a door goes with it
            BlockPos q = pos.relative(dir);
            BlockState o = level.getBlockState(q);
            if (o.is(s.getBlock()) && s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock && dir.getAxis().isVertical()) {
                level.setBlock(q, Blocks.WATER.defaultBlockState(), Hull.QUIET);
                d.cracks.remove(q);
            }
        }
        sound(level, pos, ModSounds.ABYSS_BREAK, 2.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        Quakes.rumble(level, pos.getX(), pos.getY(), pos.getZ(), 48.0, 0.5F, 10);
        Fx.all(level.getServer(), Fx.ABYSS_BREAK, 0, 0.0F, "");
        Ondate.LOG.info("Ondate: a block of the house gave way at {}", pos.toShortString());
        d.changed();
        syncNow = true;
    }

    static void sound(ServerLevel level, BlockPos pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, SoundSource.BLOCKS, volume, pitch);
    }

    // ------------------------------------------------------------------ air, and the sea outside

    private static void air(ServerLevel level, AbyssData d, AbyssSpec a, Hull h, List<ServerPlayer> fighters) {
        double full = 20.0 * a.air();
        double before = d.air;
        if (h.leaking()) {
            d.air = Math.max(0.0, d.air - 1.0);
        } else {
            d.air = Math.min(full, d.air + a.airBack());
        }
        if (before > 0.0 && d.air <= 0.0 || before >= full && d.air < full) {
            syncNow = true;
        }
        if (d.air <= 0.0 && level.getGameTime() % 20 == 0 && a.airDamage() > 0.0F) {
            DamageSource src = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(NO_AIR));
            AABB box = Platforms.box(d.deep, d.width, d.height).inflate(1.0);
            for (ServerPlayer p : fighters) {
                if (p.level() == level && box.contains(p.position())) {
                    p.hurtServer(level, src, a.airDamage());
                }
            }
        }
    }

    /** Out of the house the sea crushes, more and more; and the current does not let anybody go far. */
    private static void outside(ServerLevel level, AbyssData d, AbyssSpec a, List<ServerPlayer> fighters) {
        Vec3 c = Platforms.centre(d.deep, d.width).add(0.0, d.height * 0.5, 0.0);
        AABB box = Platforms.box(d.deep, d.width, d.height).inflate(0.6);
        float hurt = (float) (a.outside() * d.depth / 1000.0);
        double leash = d.width * 0.5 + LEASH;
        for (ServerPlayer p : fighters) {
            if (p.level() != level) {
                continue;
            }
            if (hurt >= 0.5F && level.getGameTime() % 20 == 0 && !box.contains(p.position())) {
                DamageSource src = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(PRESSURE));
                p.hurtServer(level, src, hurt);
            }
            double far = p.position().distanceTo(c);
            if (far > leash) {
                if (far > leash + 16.0) {
                    Vec3 to = room(d, hull(d), p.position());
                    p.teleportTo(level, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
                } else {
                    Vec3 pull = c.subtract(p.position()).normalize().scale(0.12);
                    p.setDeltaMovement(p.getDeltaMovement().add(pull));
                    p.syncVelocity = true;
                }
            }
        }
    }

    // ------------------------------------------------------------------ the director

    public static @Nullable String prepare(MinecraftServer server, @Nullable ServerPlayer by, ServerLevel level, Vec3 at, int minutes, Scenario sc) {
        AbyssData d = AbyssData.get(server);
        GameData g = GameData.get(server);
        if (d.phase.running() || g.phase.running()) {
            return "C'è già una partita in corso: fermala prima.";
        }
        if (level.dimension() == DIMENSION) {
            return "Qui sei già nell'abisso: si costruisce in superficie.";
        }
        if (sea(server) == null) {
            return "Manca la dimensione dell'abisso: riavvia il server (o il mondo) con questa versione della mod.";
        }
        AbyssSpec a = sc.abyss();
        if (a == null || a.stages().isEmpty()) {
            return "Lo scenario '" + sc.id() + "' non ha tappe valide" + (sc.problems().isEmpty() ? "." : ": " + sc.problems().get(0));
        }
        if (server.getWorldData().getDifficulty() == Difficulty.PEACEFUL) {
            server.setDifficulty(Difficulty.NORMAL, true);
        }
        minutes = Mth.clamp(minutes, 0, 120);
        AbyssData.Platform p = Platforms.prepare(level, d, at, a.width(), a.height());
        d.gameId++;
        d.scenario = sc.id();
        d.surface = level.dimension();
        d.top = p.origin();
        d.width = a.width();
        d.height = a.height();
        // a new stretch of sea every time: nothing to clean
        d.deep = new BlockPos(512 * (d.gameId % 40000) - a.width() / 2, DEEP_Y, -a.width() / 2);
        d.phase = AbyssPhase.BUILD;
        d.paused = false;
        d.stop = 0;
        d.depth = 0.0;
        d.from = 0.0;
        d.to = 0.0;
        d.elapsed = 0;
        d.remaining = Math.max(20L * 5, 20L * 60 * minutes);
        d.total = d.remaining;
        d.air = 20.0 * a.air();
        d.waited = 0;
        d.members.clear();
        d.cracks.clear();
        d.inside = new long[0];
        d.changed();
        hull = null;
        g.selected = sc.id();
        g.minutes = Math.max(1, minutes);
        g.changed();
        syncNow = true;
        keepLoaded(server, d, 0);
        Vec3 c = Platforms.centre(p.origin(), a.width());
        AABB box = Platforms.box(p.origin(), a.width(), a.height());
        for (ServerPlayer x : server.getPlayerList().getPlayers()) {
            if (x.level() == level && box.contains(x.position()) && x.getY() < c.y) {
                x.teleportTo(x.getX(), c.y, x.getZ());
            }
            if (x.gameMode() == GameType.SURVIVAL || x.gameMode() == GameType.ADVENTURE) {
                give(x, a.materials(), false);
            }
        }
        Ondate.LOG.info("Ondate: the abyss is being prepared: {} min, scenario {}, platform {}", minutes, sc.id(), p.origin().toShortString());
        Fx.all(server, Fx.ABYSS_PREPARE, minutes, 0.0F, sc.name());
        return null;
    }

    public static @Nullable String stop(MinecraftServer server, @Nullable String why) {
        AbyssData d = AbyssData.get(server);
        if (!d.phase.running()) {
            return "Non c'è nessuna partita.";
        }
        Fx.all(server, Fx.STOPPED, 0, 0.0F, why == null ? "" : why);
        surface(server, d);
        return null;
    }

    /** The next step now: the siren, the dive, the next stage. */
    public static @Nullable String next(MinecraftServer server) {
        AbyssData d = AbyssData.get(server);
        Scenario sc = Scenarios.get(d.scenario);
        if (!d.phase.running() || sc == null || sc.abyss() == null) {
            return "Non c'è nessuna partita: premi Prepara.";
        }
        d.paused = false;
        switch (d.phase) {
            case BUILD -> siren(server, d, sc);
            case SIREN -> sink(server, d, sc);
            case DIVE -> d.elapsed = d.total;
            case STAGE, BOSS -> dive(server, d, sc, d.stop + 1);
            case VICTORY, DEFEAT -> surface(server, d);
            default -> {
            }
        }
        d.changed();
        syncNow = true;
        return null;
    }

    /** Straight to the boss's depth. */
    public static @Nullable String boss(MinecraftServer server) {
        AbyssData d = AbyssData.get(server);
        Scenario sc = Scenarios.get(d.scenario);
        if (!d.phase.running() || sc == null || sc.abyss() == null || d.phase == AbyssPhase.VICTORY || d.phase == AbyssPhase.DEFEAT) {
            return "Non c'è nessuna partita: premi Prepara.";
        }
        if (sc.boss() == null) {
            return "Questo scenario non ha un boss.";
        }
        if (d.phase == AbyssPhase.BOSS || d.phase == AbyssPhase.DIVE && d.stop >= sc.waveCount()) {
            return "Il boss è già qui.";
        }
        return jump(server, sc.waveCount() + 1);
    }

    /** To the stop {@code number} (1 = the first stage; after the stages the boss, then the bottom). */
    public static @Nullable String jump(MinecraftServer server, int number) {
        AbyssData d = AbyssData.get(server);
        Scenario sc = Scenarios.get(d.scenario);
        if (!d.phase.running() || sc == null || sc.abyss() == null || d.phase == AbyssPhase.VICTORY || d.phase == AbyssPhase.DEFEAT) {
            return "Non c'è nessuna partita: premi Prepara.";
        }
        if (number < 1 || number > stops(sc)) {
            return "Le tappe vanno da 1 a " + sc.waveCount() + (sc.boss() != null ? ", poi il boss (" + (sc.waveCount() + 1) + ")" : "") + " e il fondo ("
                    + stops(sc) + ").";
        }
        d.paused = false;
        if (!d.phase.under()) {
            sink(server, d, sc);
            if (!d.phase.under()) {
                return "La casa non è riuscita a scendere: guarda il log.";
            }
        }
        dive(server, d, sc, number - 1);
        return null;
    }

    public static @Nullable String pause(MinecraftServer server, boolean pause) {
        AbyssData d = AbyssData.get(server);
        if (!d.phase.running() || d.phase == AbyssPhase.VICTORY || d.phase == AbyssPhase.DEFEAT) {
            return "Non c'è nessuna partita.";
        }
        if (d.paused != pause) {
            d.paused = pause;
            d.changed();
            syncNow = true;
            Fx.all(server, Fx.PAUSED, pause ? 1 : 0, 0.0F, "");
        }
        return null;
    }

    public static @Nullable String addTime(MinecraftServer server, int seconds) {
        AbyssData d = AbyssData.get(server);
        if (d.phase == AbyssPhase.STAGE || d.phase == AbyssPhase.BOSS) {
            // the stage counts up: a later end is an earlier now
            d.elapsed = Math.max(0L, d.elapsed - 20L * seconds);
        } else if (d.phase == AbyssPhase.BUILD || d.phase == AbyssPhase.SIREN) {
            d.remaining = Mth.clamp(d.remaining + 20L * seconds, 20L, 20L * 60 * 240);
            d.total = Math.max(d.total, d.remaining);
        } else {
            return "Adesso non c'è un conto alla rovescia.";
        }
        d.changed();
        syncNow = true;
        Fx.all(server, Fx.TIME, seconds, 0.0F, "");
        return null;
    }

    /** For the tests, and to spice up a scene: {@code n} blocks crack now. */
    public static @Nullable String crackNow(MinecraftServer server, int n, boolean through) {
        AbyssData d = AbyssData.get(server);
        Scenario sc = Scenarios.get(d.scenario);
        ServerLevel sea = sea(server);
        if (!d.phase.under() || sc == null || sc.abyss() == null || sea == null) {
            return "La casa non è negli abissi.";
        }
        if (squeeze(sea, d, sc.abyss(), n) == 0) {
            return "Non c'è nessun blocco che si possa incrinare.";
        }
        if (through) {
            for (AbyssData.Crack c : List.copyOf(d.cracks.values())) {
                if (n-- > 0) {
                    burst(sea, d, c.pos);
                }
            }
        }
        return null;
    }

    public static @Nullable String remove(MinecraftServer server, ServerLevel level, Vec3 near) {
        return Platforms.remove(server, AbyssData.get(server), level, near);
    }

    public static String status(MinecraftServer server) {
        AbyssData d = AbyssData.get(server);
        Hull h = d.phase.running() ? hull(d) : null;
        return String.format(java.util.Locale.ROOT, "abyss %s%s stop %d depth %.0f elapsed %d/%d air %.0f cracks %d holes %d rooms %d volume %d water %.2f alive %d/%d monsters %d boss %s top %s deep %s",
                d.phase, d.paused ? " (paused)" : "", d.stop + 1, d.depth, d.elapsed, d.total, d.air, d.cracks.size(), h == null ? 0 : h.openings.size(),
                h == null ? 0 : h.rooms.size(), h == null ? 0 : h.volume(), h == null ? 0.0F : h.level(), d.alive(), d.members.size(),
                SeaMonsters.count(d.gameId), d.bossOut ? d.bossBeaten ? "beaten" : "out" : "no", d.top.toShortString(), d.deep.toShortString());
    }

    /** The air left (for the tests). */
    public static @Nullable String setAir(MinecraftServer server, int seconds) {
        AbyssData d = AbyssData.get(server);
        if (!d.phase.under()) {
            return "La casa non è negli abissi.";
        }
        d.air = 20.0 * seconds;
        d.changed();
        syncNow = true;
        return null;
    }

    /** Where the house is, in a line. */
    public static String describe(MinecraftServer server) {
        AbyssData d = AbyssData.get(server);
        Scenario sc = Scenarios.get(d.scenario);
        String where = switch (d.phase) {
            case IDLE -> "nessuna partita";
            case BUILD -> "si costruisce, ancora " + d.remaining / 20 + " s";
            case SIREN -> "sta per scendere";
            case DIVE -> "scende verso " + (sc == null || sc.abyss() == null ? "?" : nameOf(sc, d.stop));
            case STAGE -> "tappa " + (d.stop + 1) + (sc == null || sc.abyss() == null ? "" : " di " + sc.waveCount() + ", " + nameOf(sc, d.stop)) + ", ancora " + d.remaining / 20 + " s";
            case BOSS -> "boss";
            case VICTORY -> "arrivati sul fondo";
            case DEFEAT -> "sconfitta";
        };
        return "Abisso: " + where + (d.paused ? " (in pausa)" : "") + (d.phase.deep() ? ", " + Bottom.metres(d.depth) + ", crepe " + d.cracks.size() + ", aria " + (int) (d.air / 20.0)
                + " s, mostri " + SeaMonsters.count(d.gameId) + ", vivi " + d.alive() + "/" + d.members.size() : "") + ".";
    }

    // ------------------------------------------------------------------ what the clients know

    public static void syncSoon() {
        syncNow = true;
    }

    /** The game as the remote and the abyss's screens show it. */
    public static void sync(MinecraftServer server) {
        AbyssData d = AbyssData.get(server);
        GameData g = GameData.get(server);
        Scenario sc = Scenarios.get(d.scenario);
        boolean on = d.phase.running() && sc != null && sc.abyss() != null;
        int stops = on ? stops(sc) : 0;
        List<String> names = new ArrayList<>();
        List<Integer> depths = new ArrayList<>();
        for (int i = 0; i < stops; i++) {
            names.add(nameOf(sc, i));
            depths.add((int) depthOf(sc, i));
        }
        Hull h = hull;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            int you = Net.ABYSS;
            if (g.director != null && g.director.equals(p.getUUID())) {
                you |= Net.DIRECTOR;
            }
            AbyssData.Member m = d.members.get(p.getUUID());
            if (m != null) {
                you |= Net.MEMBER | (m.out ? Net.OUT : 0);
            }
            boolean here = p.level().dimension() == (d.phase.deep() ? DIMENSION : d.surface);
            if (here) {
                you |= Net.HERE;
            }
            boolean waiting = d.phase.under() && !d.paused && d.alive() > 0 && fighters(server, d).isEmpty();
            if (waiting) {
                you |= Net.WAITING;
            }
            if (on) {
                // the same packet as the waves, so the remote knows where the game is
                Phase same = switch (d.phase) {
                    case BUILD -> Phase.PREPARING;
                    case SIREN -> Phase.ALARM;
                    case DIVE, STAGE -> Phase.WAVE;
                    case BOSS -> Phase.BOSS;
                    case VICTORY -> Phase.VICTORY;
                    case DEFEAT -> Phase.DEFEAT;
                    case IDLE -> Phase.IDLE;
                };
                Net.send(p, new Net.GameState(same.ordinal(), d.paused || waiting, d.stop + 1, sc.waveCount(), nameOf(sc, d.stop), sc.name(),
                        (int) d.remaining, (int) d.total, SeaMonsters.count(d.gameId), 0, d.alive(), d.members.size(), 0, 0,
                        d.origin().offset(d.width / 2, 1, d.width / 2).asLong(), sc.boss() == null ? "" : sc.boss().name(), g.directorName, you, ""));
            }
            Net.send(p, new Net.AbyssState(d.phase.ordinal(), d.paused || waiting, here, d.stop, names, depths, d.from, d.to, (int) d.elapsed, (int) d.total,
                    (int) d.remaining, (int) d.air, on ? 20 * sc.abyss().air() : 1, h != null && h.leaking(), h != null && h.closed(),
                    h == null ? 0 : h.volume(), h == null ? 0.0F : h.level(), d.origin(), d.width, d.height, on ? sc.abyss().darkBelow() : 1000,
                    on && sc.boss() != null, d.alive(), d.members.size(), you));
        }
    }

    /** The cracks and the holes (only when something changed). */
    private static void syncHull(MinecraftServer server, AbyssData d, Hull h) {
        if (!hullChanged && d.cracks.isEmpty() && sentHash == 0) {
            return;
        }
        hullChanged = false;
        List<Long> cracks = new ArrayList<>();
        List<Long> holes = new ArrayList<>();
        if (d.phase.under()) {
            for (AbyssData.Crack c : d.cracks.values()) {
                // the block and how far it is (0-255), in one number: 26 + 26 + 12 bits are taken by the block
                cracks.add(c.pos.asLong());
                cracks.add((long) (Mth.clamp(c.progress, 0.0F, 1.0F) * 255.0F));
            }
            for (Hull.Opening o : h.openings) {
                if (holes.size() < 96) {
                    holes.add(o.pos().asLong());
                    holes.add((long) o.into().get3DDataValue());
                }
            }
        }
        int hash = cracks.hashCode() * 31 + holes.hashCode();
        if (hash == sentHash) {
            return;
        }
        sentHash = hash;
        Net.sendAll(server, new Net.Cracks(cracks, holes));
    }
}
