package com.ondate.game;

import com.ondate.Ondate;
import com.ondate.ai.Breaker;
import com.ondate.ai.Horde;
import com.ondate.ai.Raider;
import com.ondate.data.ModData;
import com.ondate.net.Fx;
import com.ondate.net.Net;
import com.ondate.scenario.BossSpec;
import com.ondate.scenario.Group;
import com.ondate.scenario.Scenario;
import com.ondate.scenario.Scenarios;
import com.ondate.scenario.Side;
import com.ondate.scenario.Wave;
import com.ondate.server.Remote;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The game: building countdown, siren, waves, pause to repair, boss, victory or defeat. Everything runs on
 * the server's tick from {@link GameData}; the clients get the state every second ({@link Net.GameState}) and
 * the moments to show ({@link Net.Event}).
 */
public final class Game {
    private Game() {
    }

    /** Seconds of the end titles. */
    private static final int VICTORY_TICKS = 20 * 15;
    private static final int DEFEAT_TICKS = 20 * 12;
    /** A group that cannot be placed for this long is given up (and the director is told). */
    private static final int GIVE_UP_TICKS = 20 * 20;
    /** The modifiers the game puts on the creatures. */
    private static final Identifier MOD_HEALTH = Ondate.id("vita");
    private static final Identifier MOD_DAMAGE = Ondate.id("danno");
    private static final Identifier MOD_SPEED = Ondate.id("velocita");
    private static final Identifier MOD_SCALE = Ondate.id("scala");
    private static final Identifier MOD_RANGE = Ondate.id("fiuto");
    private static final Identifier MOD_STEP = Ondate.id("passo");
    private static final Identifier MOD_PUSH = Ondate.id("peso");
    private static final Identifier MOD_ARMOR = Ondate.id("corazza");
    /** Minecraft's limit for the life of a creature. */
    private static final float MAX_LIFE = 1024.0F;
    /** The longest legs the big ones get. */
    private static final double MAX_STEP = 10.0;

    private static @Nullable View VIEW;
    /** True while a creature of the waves is being added to the world (not one coming back with its chunk). */
    public static boolean spawning;
    /** The boss's fall: the game time it died (-1 = not falling), where, how it lies down; the thud, then the victory. */
    private static long bossFellAt = -1;
    private static double fallX;
    private static double fallY;
    private static double fallZ;
    private static float fallYaw;
    private static float fallHeight;
    private static float fallWidth;
    private static boolean thudDone;
    /** Ticks from its death to its body on the ground (the death of vanilla tips the body over in about 14 ticks). */
    private static final int THUD_TICKS = 13;
    /** Ticks from its death to the victory: the fall and the dust first, then the titles. */
    private static final int VICTORY_AFTER_FALL = 40;
    private static @Nullable ServerBossEvent BAR;
    private static boolean syncNow;
    private static int syncTimer;
    private static int membersTimer;
    private static int newsTimer;
    /** The groups that could not be placed (told once). */
    private static final Set<String> TOLD = new java.util.HashSet<>();

    /**
     * What the creatures need to know about the game, rebuilt every tick while the waves run.
     *
     * @param fighters the players still in the game, online
     */
    public record View(int gameId, Phase phase, boolean paused, BlockPos centre, ResourceKey<Level> dimension, Scenario scenario,
                       List<ServerPlayer> fighters) {
        public List<ServerPlayer> fighters(ServerLevel level) {
            List<ServerPlayer> out = new ArrayList<>(this.fighters.size());
            for (ServerPlayer p : this.fighters) {
                if (p.level() == level) {
                    out.add(p);
                }
            }
            return out;
        }
    }

    public static @Nullable View view() {
        return VIEW;
    }

    public static void init() {
        Horde.init();
        ServerTickEvents.END_SERVER_TICK.register(Game::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            VIEW = null;
            if (BAR != null) {
                BAR.removeAllPlayers();
                BAR = null;
            }
            TOLD.clear();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity.level() instanceof ServerLevel level) {
                died(level.getServer(), entity);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> respawned(newPlayer));
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            // a dedicated server starts with the difficulty of server.properties: in Peaceful the creatures of the game
            // would vanish (and could not come out any more)
            GameData d = GameData.get(server);
            if (d.phase.running() && server.getWorldData().getDifficulty() == Difficulty.PEACEFUL) {
                server.setDifficulty(Difficulty.NORMAL, true);
                Ondate.LOG.info("Ondate: a game was going on: the difficulty goes back from Peaceful to Normal");
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            syncNow = true;
            ServerPlayer p = handler.getPlayer();
            GameData d = GameData.get(server);
            GameData.Member m = d.members.get(p.getUUID());
            if (m != null && m.out && !d.phase.running() && p.gameMode() == GameType.SPECTATOR) {
                // the game ended while it was away: its game mode back
                restore(server, d, p, m);
                d.members.remove(p.getUUID());
                d.changed();
            }
        });
    }

    // ------------------------------------------------------------------ the tick

    private static void tick(MinecraftServer server) {
        GameData d = GameData.get(server);
        ServerLevel level = server.getLevel(d.dimension);
        if (level == null) {
            level = server.overworld();
        }
        Scenario sc = Scenarios.get(d.scenario);
        if (d.phase.running() && sc == null) {
            Ondate.LOG.warn("Ondate: the scenario '{}' of the game is gone: game stopped", d.scenario);
            stop(server, "Lo scenario '" + d.scenario + "' non c'è più: partita fermata.");
            return;
        }
        boolean frozen = d.paused;
        if (d.phase.fighting() && sc != null) {
            List<ServerPlayer> fighters = fighters(server, d);
            if (fighters.isEmpty() && d.alive() > 0) {
                // the players still in the game are all offline: everything waits (all out is the defeat, below)
                frozen = true;
            }
            VIEW = new View(d.gameId, d.phase, frozen, d.centre, d.dimension, sc, fighters);
        } else {
            VIEW = null;
        }
        Horde.tick(level, VIEW);
        if (d.phase.running() && sc != null) {
            if (++membersTimer >= 20) {
                membersTimer = 0;
                members(server, d);
            }
            if (!frozen) {
                advance(server, level, d, sc);
            }
            if (d.phase.fighting() && !d.members.isEmpty() && d.alive() == 0) {
                // everybody is out (also while the director holds the game in pause)
                defeat(server, level, d);
            }
            if (d.phase == Phase.BOSS) {
                bossBar(server, level, d);
            }
            if (d.phase == Phase.VICTORY && !frozen && d.remaining % 9 == 0 && d.remaining > 40) {
                firework(level, d.centre);
            }
        }
        if (++newsTimer >= 100) {
            newsTimer = 0;
            List<String> news = Scenarios.takeNews();
            if (!news.isEmpty()) {
                Remote.tell(server, news);
            }
        }
        if (syncNow || ++syncTimer >= 20) {
            syncNow = false;
            syncTimer = 0;
            sync(server, d, sc);
        }
    }

    private static void advance(MinecraftServer server, ServerLevel level, GameData d, Scenario sc) {
        switch (d.phase) {
            case PREPARING -> {
                if (--d.remaining <= 0) {
                    beginFight(server, d);
                    alarm(server, level, d, sc, 0);
                }
            }
            case ALARM -> {
                if (--d.remaining <= 0) {
                    if (d.wave < sc.waveCount()) {
                        startWave(server, level, d, sc, d.wave);
                    } else {
                        startBoss(server, level, d, sc);
                    }
                }
            }
            case WAVE -> {
                d.elapsed++;
                Wave w = sc.wave(d.wave);
                if (w == null) {
                    afterWave(server, level, d, sc);
                    return;
                }
                spawnDue(server, level, d, sc, w.groups(), d.wave, false);
                int pending = pending(w.groups(), d);
                int alive = Horde.count(d.gameId);
                if (d.elapsed % 20 == 0) {
                    int total = w.total(d.extra);
                    boolean few = pending == 0 && alive > 0 && (alive <= Math.max(2, total / 10) || d.elapsed > 20L * 120 && alive <= Math.max(3, total / 4));
                    if (few) {
                        Horde.glow(d.gameId, d.wave, true);
                    }
                }
                boolean timeUp = w.maxSeconds() > 0 && d.elapsed >= 20L * w.maxSeconds();
                if (pending == 0 && alive == 0 && d.elapsed > 20 || timeUp) {
                    afterWave(server, level, d, sc);
                }
            }
            case PAUSE -> {
                if (--d.remaining <= 0) {
                    alarm(server, level, d, sc, d.wave + 1);
                }
            }
            case BOSS -> {
                d.elapsed++;
                BossSpec b = sc.boss();
                if (bossFellAt >= 0) {
                    long t = level.getGameTime() - bossFellAt;
                    if (!thudDone && t >= THUD_TICKS) {
                        thudDone = true;
                        thud(level);
                    }
                    if (t >= VICTORY_AFTER_FALL || t < 0) {
                        bossFellAt = -1;
                        victory(server, level, d);
                    }
                    return;
                }
                if (b == null) {
                    victory(server, level, d);
                    return;
                }
                if (!d.bossOut) {
                    spawnBoss(server, level, d, sc, b);
                } else {
                    spawnDue(server, level, d, sc, b.escort(), sc.waveCount(), false);
                    if (d.boss != null && d.elapsed % 40 == 0) {
                        Entity e = level.getEntity(d.boss);
                        if (e != null) {
                            d.bossSeen = e.blockPosition().asLong();
                        }
                        // gone only if the place where it was last seen has its creatures loaded (after a restart, or
                        // with everybody far away, it is just not loaded yet)
                        boolean placeLoaded = d.bossSeen == 0L || level.areEntitiesLoaded(ChunkPos.containing(BlockPos.of(d.bossSeen)).pack());
                        if (e == null && placeLoaded && d.elapsed > 20L * 30 && Horde.count(d.gameId, sc.waveCount()) == 0
                                && !bossLoadedSomewhere(server, d)) {
                            // the boss is not in the world any more (removed by a command...): it counts as beaten
                            Ondate.LOG.info("Ondate: the boss is gone from the world: victory");
                            victory(server, level, d);
                        }
                    }
                }
            }
            case VICTORY, DEFEAT -> {
                if (--d.remaining <= 0) {
                    finish(server, d);
                }
            }
            default -> {
            }
        }
        d.changed();
    }

    /**
     * The boss's body hits the ground: dust all along it, the ground shakes, a heavy thud. Vanilla's death tips the
     * body over to its left (LivingEntityRenderer.setupRotations: Y by 180 - body yaw, then Z by up to 90 degrees), so
     * from the feet it lies towards (cos yaw, sin yaw).
     */
    private static void thud(ServerLevel level) {
        double dx = Math.cos(Math.toRadians(fallYaw));
        double dz = Math.sin(Math.toRadians(fallYaw));
        BlockPos under = BlockPos.containing(fallX, fallY - 0.5, fallZ);
        net.minecraft.world.level.block.state.BlockState ground = level.getBlockState(under);
        net.minecraft.core.particles.ParticleOptions dust = ground.isAir() || ground.getRenderShape() == net.minecraft.world.level.block.RenderShape.INVISIBLE
                ? ParticleTypes.CLOUD : new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground);
        // the ground where the body lands: from its feet to the side it falls on (as far as it was tall), as wide as it
        // was; a grid of puffs, big enough to be seen around the body and above it, and a cloud that stays after it
        double fx = -dz;
        double fz = dx;
        double cell = 2.5;
        int rows = Math.max(1, (int) Math.ceil(fallHeight / cell));
        int side = Math.max(0, (int) Math.round(fallWidth * 0.5 / cell));
        for (int i = 0; i <= rows; i++) {
            for (int j = -side; j <= side; j++) {
                double px = fallX + dx * i * cell + fx * j * cell;
                double pz = fallZ + dz * i * cell + fz * j * cell;
                // "true": seen from far away too (normal particles reach only who is within 32 blocks)
                level.sendParticles(dust, true, false, px, fallY + 0.3, pz, 6, 1.0, 0.25, 1.0, 0.18);
                level.sendParticles(ParticleTypes.EXPLOSION, true, false, px, fallY + 0.6 + level.getRandom().nextDouble() * Math.min(3.0, fallWidth * 0.3),
                        pz, 1, 0.8, 0.4, 0.8, 0.0);
                if ((i + j) % 2 == 0 && !playerNear(level, px, fallY, pz, 3.5)) {
                    // the dust that hangs in the air for a few seconds (not in front of somebody's eyes)
                    level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, false, px, fallY + 0.8, pz, 1, 1.0, 0.3, 1.0, 0.012);
                }
            }
        }
        double mx = fallX + dx * fallHeight * 0.5;
        double mz = fallZ + dz * fallHeight * 0.5;
        Quakes.rumble(level, mx, fallY, mz, 64.0 + fallHeight * 3.0, 1.0F, 30);
        level.playSound(null, mx, fallY, mz, com.ondate.ModSounds.GIANT_STEP, net.minecraft.sounds.SoundSource.HOSTILE, 6.0F, 0.5F);
        level.playSound(null, mx, fallY, mz, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.HOSTILE,
                2.5F, 0.45F);
        if (Ondate.DEBUG) {
            Ondate.LOG.info("[boss] the body hits the ground towards {} {}, {} blocks long", String.format(java.util.Locale.ROOT, "%.2f", dx),
                    String.format(java.util.Locale.ROOT, "%.2f", dz), (int) fallHeight);
        }
    }

    private static boolean playerNear(ServerLevel level, double x, double y, double z, double r) {
        for (ServerPlayer p : level.players()) {
            if (Math.abs(p.getX() - x) < r && Math.abs(p.getZ() - z) < r && p.getEyeY() > y - 1.0 && p.getEyeY() < y + 6.0) {
                return true;
            }
        }
        return false;
    }

    private static boolean bossLoadedSomewhere(MinecraftServer server, GameData d) {
        for (ServerLevel l : server.getAllLevels()) {
            if (d.boss != null && l.getEntity(d.boss) != null) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ the phases

    /** The siren for wave {@code index} (the boss's if it is the number of waves). */
    private static void alarm(MinecraftServer server, ServerLevel level, GameData d, Scenario sc, int index) {
        if (index > sc.waveCount() || index == sc.waveCount() && sc.boss() == null) {
            victory(server, level, d);
            return;
        }
        d.phase = Phase.ALARM;
        d.wave = index;
        d.reached = Math.max(d.reached, index + 1);
        Wave.Alarm alarm = index < sc.waveCount() ? sc.waves().get(index).alarm() : sc.boss().alarm();
        int seconds = alarm == Wave.Alarm.NESSUNO ? 0 : sc.alarmSeconds();
        d.remaining = 20L * seconds;
        d.total = d.remaining;
        Horde.glow(d.gameId, index, false);
        d.changed();
        syncNow = true;
        Ondate.LOG.info("Ondate: siren for {} ({} s)", index < sc.waveCount() ? "wave " + (index + 1) : "the boss", seconds);
        if (seconds > 0) {
            Fx.all(server, Fx.ALARM, index + 1, alarm == Wave.Alarm.MASSIMO ? 2 : 1, index < sc.waveCount() ? "" : bossName(sc));
        } else if (index < sc.waveCount()) {
            startWave(server, level, d, sc, index);
        } else {
            startBoss(server, level, d, sc);
        }
    }

    private static void startWave(MinecraftServer server, ServerLevel level, GameData d, Scenario sc, int index) {
        Wave w = sc.waves().get(index);
        d.phase = Phase.WAVE;
        d.wave = index;
        d.elapsed = 0;
        d.spawned = new int[w.groups().size()];
        d.failed = new int[w.groups().size()];
        d.extra = sc.extra(players(server, d));
        d.changed();
        syncNow = true;
        if (w.time() != null) {
            setTime(server, level, w.time());
        }
        Ondate.LOG.info("Ondate: wave {} of {}: {} creatures ({}, {} players more than {})", index + 1, sc.waveCount(), w.total(d.extra), w.name(),
                d.extra, sc.basePlayers());
        Fx.all(server, Fx.WAVE, index + 1, 0.0F, w.name());
    }

    private static void afterWave(MinecraftServer server, ServerLevel level, GameData d, Scenario sc) {
        Wave w = sc.wave(d.wave);
        boolean last = d.wave + 1 >= sc.waveCount();
        if (last && sc.boss() == null) {
            Fx.all(server, Fx.CLEARED, d.wave + 1, 1.0F, "");
            victory(server, level, d);
            return;
        }
        int pause = pauseBefore(sc, d.wave + 1, w);
        d.phase = Phase.PAUSE;
        d.remaining = 20L * pause;
        d.total = d.remaining;
        d.changed();
        syncNow = true;
        int left = Horde.count(d.gameId);
        if (left > 0) {
            // its time is over with creatures still around: they stay and keep fighting (and count in the next wave)
            Ondate.LOG.info("Ondate: wave {} over (time is up, {} creatures still around), pause of {} s", d.wave + 1, left, pause);
            Fx.all(server, Fx.CLEARED, d.wave + 1, -1.0F, Integer.toString(left));
        } else {
            Ondate.LOG.info("Ondate: wave {} beaten, pause of {} s", d.wave + 1, pause);
            Fx.all(server, Fx.CLEARED, d.wave + 1, 0.0F, "");
        }
        if (pause <= 0) {
            alarm(server, level, d, sc, d.wave + 1);
        }
    }

    private static void startBoss(MinecraftServer server, ServerLevel level, GameData d, Scenario sc) {
        BossSpec b = sc.boss();
        if (b == null) {
            victory(server, level, d);
            return;
        }
        d.phase = Phase.BOSS;
        d.wave = sc.waveCount();
        d.elapsed = 0;
        d.spawned = new int[b.escort().size()];
        d.failed = new int[b.escort().size()];
        d.bossOut = false;
        d.boss = null;
        d.bossSeen = 0L;
        d.extra = sc.extra(players(server, d));
        d.changed();
        syncNow = true;
        if (b.time() != null) {
            setTime(server, level, b.time());
        }
        spawnBoss(server, level, d, sc, b);
    }

    private static void victory(MinecraftServer server, ServerLevel level, GameData d) {
        if (d.phase == Phase.VICTORY || d.phase == Phase.DEFEAT) {
            return;
        }
        d.phase = Phase.VICTORY;
        d.remaining = VICTORY_TICKS;
        d.total = VICTORY_TICKS;
        d.changed();
        syncNow = true;
        Horde.dismiss(level, d.gameId, true);
        removeBar();
        Ondate.LOG.info("Ondate: victory ({} alive of {})", d.alive(), d.members.size());
        Fx.all(server, Fx.VICTORY, d.reached, d.alive(), "");
    }

    private static void defeat(MinecraftServer server, ServerLevel level, GameData d) {
        d.phase = Phase.DEFEAT;
        d.remaining = DEFEAT_TICKS;
        d.total = DEFEAT_TICKS;
        d.changed();
        syncNow = true;
        removeBar();
        Ondate.LOG.info("Ondate: defeat at wave {}", d.reached);
        Fx.all(server, Fx.DEFEAT, d.reached, 0.0F, "");
    }

    /** The end titles are over: everybody back as before, the creatures away. */
    private static void finish(MinecraftServer server, GameData d) {
        ServerLevel level = server.getLevel(d.dimension);
        if (level != null) {
            Horde.dismiss(level, d.gameId, true);
        }
        removeBar();
        bossFellAt = -1;
        for (Map.Entry<UUID, GameData.Member> e : List.copyOf(d.members.entrySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null) {
                restore(server, d, p, e.getValue());
                d.members.remove(e.getKey());
            } else if (!e.getValue().out) {
                d.members.remove(e.getKey());
            }
        }
        d.phase = Phase.IDLE;
        d.paused = false;
        d.boss = null;
        d.bossSeen = 0L;
        d.bossOut = false;
        d.remaining = 0;
        d.changed();
        syncNow = true;
        Ondate.LOG.info("Ondate: game over");
    }

    /** Gives a player out of the game its game mode back, on the ground by the bunker. */
    private static void restore(MinecraftServer server, GameData d, ServerPlayer p, GameData.Member m) {
        if (!m.out || p.gameMode() != GameType.SPECTATOR) {
            return;
        }
        p.setGameMode(m.mode);
        ServerLevel level = server.getLevel(d.dimension);
        if (level != null) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, d.centre);
            p.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), p.getYRot(), p.getXRot(), true);
        }
    }

    // ------------------------------------------------------------------ the players

    /** The players of the game, still in, online. */
    private static List<ServerPlayer> fighters(MinecraftServer server, GameData d) {
        List<ServerPlayer> out = new ArrayList<>();
        for (Map.Entry<UUID, GameData.Member> e : d.members.entrySet()) {
            if (!e.getValue().out) {
                ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                if (p != null && p.isAlive() && !p.isSpectator() && !p.isCreative()) {
                    out.add(p);
                }
            }
        }
        return out;
    }

    /** When the waves start: who plays (survival or adventure) is in the game. */
    private static void beginFight(MinecraftServer server, GameData d) {
        d.members.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE) {
                d.members.put(p.getUUID(), new GameData.Member(p.getGameProfile().name(), p.gameMode(), false));
            }
        }
        Ondate.LOG.info("Ondate: {} players in the game", d.members.size());
        d.changed();
    }

    /** Every second: who joined plays too, who went to creative or spectator by himself is no longer counted. */
    private static void members(MinecraftServer server, GameData d) {
        if (!d.phase.fighting()) {
            return;
        }
        boolean changed = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            GameData.Member m = d.members.get(p.getUUID());
            boolean plays = p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE;
            if (m == null && plays && p.isAlive()) {
                d.members.put(p.getUUID(), new GameData.Member(p.getGameProfile().name(), p.gameMode(), false));
                changed = true;
            } else if (m != null && !m.out && !plays) {
                d.members.remove(p.getUUID());
                changed = true;
            }
        }
        if (changed) {
            d.changed();
            syncNow = true;
        }
    }

    private static void died(MinecraftServer server, LivingEntity entity) {
        GameData d = GameData.get(server);
        if (!d.phase.running()) {
            return;
        }
        if (entity instanceof ServerPlayer p) {
            GameData.Member m = d.members.get(p.getUUID());
            if (m != null && !m.out && d.phase.fighting()) {
                m.out = true;
                d.changed();
                syncNow = true;
                Ondate.LOG.info("Ondate: {} is out ({} left)", m.name, d.alive());
                Fx.all(server, Fx.PLAYER_OUT, d.alive(), 0.0F, m.name);
            }
            return;
        }
        Raider r = Horde.get(entity);
        if (r != null && r.info.game() == d.gameId) {
            d.kills++;
            if (r.info.boss() && d.phase == Phase.BOSS && entity.getUUID().equals(d.boss) && entity.level() instanceof ServerLevel level) {
                Ondate.LOG.info("Ondate: the boss fell");
                // it falls on its side (its death animation), the ground shakes, then the victory
                bossFellAt = level.getGameTime();
                fallX = entity.getX();
                fallY = entity.getY();
                fallZ = entity.getZ();
                fallYaw = entity.yBodyRot;
                fallHeight = entity.getBbHeight();
                fallWidth = entity.getBbWidth();
                thudDone = false;
                Quakes.rumble(level, fallX, fallY, fallZ, 48.0 + fallHeight * 2.0, 0.4F, 12);
            }
        }
    }

    /** Who is out watches the rest of the game as a spectator, above the bunker. */
    private static void respawned(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        GameData d = GameData.get(server);
        GameData.Member m = d.members.get(p.getUUID());
        if (m == null || !m.out || !d.phase.running() || d.phase == Phase.IDLE) {
            return;
        }
        p.setGameMode(GameType.SPECTATOR);
        ServerLevel level = server.getLevel(d.dimension);
        if (level != null) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, d.centre);
            p.teleportTo(level, d.centre.getX() + 0.5, top.getY() + 12.0, d.centre.getZ() + 0.5 + 8.0, Set.of(), 180.0F, 40.0F, true);
        }
    }

    /** The players of the game still in (at least the ones online now). */
    private static int players(MinecraftServer server, GameData d) {
        return Math.max(1, Math.max(d.alive(), fighters(server, d).size()));
    }

    /** The pause before wave {@code next} (or before the boss): its own, else the previous wave's, else the scenario's. */
    private static int pauseBefore(Scenario sc, int next, @Nullable Wave previous) {
        if (next < sc.waveCount() && sc.waves().get(next).pauseBefore() >= 0) {
            return sc.waves().get(next).pauseBefore();
        }
        if (next == sc.waveCount() && sc.boss() != null && sc.boss().pauseBefore() >= 0) {
            return sc.boss().pauseBefore();
        }
        return previous != null && previous.pauseAfter() >= 0 ? previous.pauseAfter() : sc.pauseSeconds();
    }

    // ------------------------------------------------------------------ spawning

    private static int pending(List<Group> groups, GameData d) {
        int n = 0;
        for (int i = 0; i < groups.size(); i++) {
            if (i < d.failed.length && d.failed[i] >= GIVE_UP_TICKS) {
                continue;
            }
            n += groups.get(i).count(d.extra) - (i < d.spawned.length ? d.spawned[i] : 0);
        }
        return Math.max(0, n);
    }

    private static void spawnDue(MinecraftServer server, ServerLevel level, GameData d, Scenario sc, List<Group> groups, int wave, boolean boss) {
        if (d.spawned.length != groups.size()) {
            d.spawned = java.util.Arrays.copyOf(d.spawned, groups.size());
            d.failed = java.util.Arrays.copyOf(d.failed, groups.size());
        }
        for (int i = 0; i < groups.size(); i++) {
            Group g = groups.get(i);
            if (d.failed[i] >= GIVE_UP_TICKS) {
                continue;
            }
            int due = g.dueAfter(d.elapsed, g.count(d.extra));
            int tries = 0;
            while (d.spawned[i] < due && tries < 12) {
                tries++;
                if (spawn(server, level, d, sc, g, d.spawned[i], wave, false, null) != null) {
                    d.spawned[i]++;
                    d.failed[i] = 0;
                } else {
                    d.failed[i]++;
                    if (d.failed[i] >= GIVE_UP_TICKS) {
                        String what = g.mob() + " (" + (wave < sc.waveCount() ? "ondata " + (wave + 1) : "scorta del boss") + ")";
                        Ondate.LOG.warn("Ondate: cannot place {}: given up", what);
                        if (TOLD.add(what)) {
                            Remote.warn(server, "Non trovo dove far comparire " + what + ": gruppo saltato.");
                        }
                    }
                    break;
                }
            }
        }
    }

    private static void spawnBoss(MinecraftServer server, ServerLevel level, GameData d, Scenario sc, BossSpec b) {
        float health = b.healthFor(d.extra);
        Group g = new Group(b.mob(), null, 1, b.side(), 0.0F, 1, 0.0F, 1.0F, 1.0F, b.speed(), b.scale(), b.damage(), null, 14.0F, false, b.nbt(),
                b.name(), 1.0F, true, 0.0F);
        Mob boss = spawn(server, level, d, sc, g, 0, sc.waveCount(), true, health);
        if (boss == null) {
            d.failed = d.failed.length == 0 ? new int[1] : d.failed;
            if (d.elapsed > 20L * 30) {
                // nowhere around: in front of the bunker, wherever it is
                Ondate.LOG.warn("Ondate: no place for the boss: putting it near the centre");
                boss = spawnAt(server, level, d, sc, g, sc.waveCount(), true, health, d.centre.offset(b.side().dx * 14, 0, b.side().dz * 14));
            }
            if (boss == null) {
                return;
            }
        }
        d.bossOut = true;
        d.boss = boss.getUUID();
        d.bossSeen = boss.blockPosition().asLong();
        d.changed();
        syncNow = true;
        ModData.Raid bi = boss.getAttached(ModData.RAID);
        EntityDimensions size = boss.getDimensions(boss.getPose());
        Ondate.LOG.info("Ondate: the boss {} ({}) is out at {} with {} life ({} in Minecraft, damage x{}), {}x{} blocks", b.name(), b.mob(),
                boss.blockPosition().toShortString(), health, (int) boss.getMaxHealth(), bi == null ? 1.0F : bi.toughness(),
                String.format(java.util.Locale.ROOT, "%.2f", size.width()), String.format(java.util.Locale.ROOT, "%.2f", size.height()));
        Fx.all(server, Fx.BOSS, 0, 0.0F, b.name());
        Quakes.rumble(level, boss.getX(), boss.getY(), boss.getZ(), 160.0, 0.7F, 50);
    }

    /**
     * One creature of a group at its side of the bunker, on the ground (or in the sky). Null if there is no
     * place right now (the chunk is not loaded, everything is water or rock...).
     */
    private static @Nullable Mob spawn(MinecraftServer server, ServerLevel level, GameData d, Scenario sc, Group g, int index, int wave,
                                       boolean boss, @Nullable Float bossHealth) {
        Optional<EntityType<?>> type = typeOf(g.mob());
        if (type.isEmpty()) {
            return null;
        }
        double base;
        if (g.side() == Side.CASUALE) {
            base = level.getRandom().nextDouble() * Math.PI * 2.0;
        } else if (g.side() == Side.TUTTI) {
            base = Side.FOUR[Math.floorMod(index, 4)].angle();
        } else {
            base = g.side().angle();
        }
        double spread = g.side() == Side.CASUALE ? 0.0 : 0.45;
        for (int attempt = 0; attempt < 10; attempt++) {
            double a = base + (level.getRandom().nextDouble() - 0.5) * 2.0 * spread;
            double r = sc.distance() * (1.0 - attempt * 0.04) + (level.getRandom().nextDouble() - 0.5) * 6.0;
            int x = Mth.floor(d.centre.getX() + 0.5 + Math.cos(a) * r);
            int z = Mth.floor(d.centre.getZ() + 0.5 + Math.sin(a) * r);
            Mob mob = spawnAt(server, level, d, sc, g, wave, boss, bossHealth, new BlockPos(x, d.centre.getY(), z));
            if (mob != null) {
                return mob;
            }
        }
        return null;
    }

    /** One creature of a group at this column (on its surface, or above it for the flying ones). */
    private static @Nullable Mob spawnAt(MinecraftServer server, ServerLevel level, GameData d, Scenario sc, Group g, int wave, boolean boss,
                                         @Nullable Float bossHealth, BlockPos column) {
        Optional<EntityType<?>> found = typeOf(g.mob());
        if (found.isEmpty()) {
            return null;
        }
        EntityType<?> type = found.get();
        int x = column.getX();
        int z = column.getZ();
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null || !level.isPositionEntityTicking(new BlockPos(x, column.getY(), z))) {
            return null;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y <= level.getMinY() + 1) {
            return null;
        }
        // a quick look before making the creature: its column must not be full at the feet
        if (!level.getBlockState(new BlockPos(x, y, z)).getCollisionShape(level, new BlockPos(x, y, z)).isEmpty()) {
            return null;
        }
        // the creature first (its size and whether it flies may come from its NBT: a dinosaur's species...)
        CompoundTag tag;
        try {
            tag = g.nbt() == null ? new CompoundTag() : TagParser.parseCompoundFully(g.nbt());
        } catch (Exception e) {
            tag = new CompoundTag();
        }
        tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        Entity entity = EntityType.loadEntityRecursive(tag, level, new EntitySpawnRequest(EntitySpawnReason.EVENT, false), e -> {
            e.snapTo(x + 0.5, y, z + 0.5, e.getYRot(), e.getXRot());
            return e;
        });
        if (!(entity instanceof Mob mob)) {
            if (entity != null) {
                entity.discard();
            }
            Ondate.LOG.warn("Ondate: {} is not a creature: skipped", g.mob());
            return null;
        }
        if (g.nbt() == null) {
            // like /summon without NBT: weapons, armour, variants
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.EVENT, null);
        }
        if (g.baby()) {
            mob.setBaby(true);
        }
        boolean flying = g.flying() != null ? g.flying() : flies(mob);
        double sy = flying ? y + g.height() : y;
        float yaw = (float) (Mth.atan2(d.centre.getZ() + 0.5 - (z + 0.5), d.centre.getX() + 0.5 - (x + 0.5)) * Mth.RAD_TO_DEG) - 90.0F;
        float toughness = configure(mob, g, sc, boss, bossHealth);
        mob.snapTo(x + 0.5, sy, z + 0.5, yaw, 0.0F);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        // its size once the scale applies: vanilla resizes the box only on the creature's first tick, so until then
        // getBoundingBox() and getBbWidth() still give the size without the scale (the scale-8 T-Rex: 1.68 x 2.80)
        EntityDimensions real = mob.getDimensions(mob.getPose());
        // room for it: the box here is still the one without the scale, so for an enlarged creature this only checks
        // that the middle of its column is free at the feet. That is enough: the giants may start with their legs in the
        // ground and their head in the trees, and they smash the weak blocks they touch
        AABB box = mob.getBoundingBox();
        AABB test = box;
        if (boss || box.getYsize() > 4.0 || box.getXsize() > 2.5) {
            AABB legs = new AABB(box.minX, box.minY + 0.6, box.minZ, box.maxX, Math.min(box.maxY, box.minY + 3.6), box.maxZ);
            test = legs.deflate(box.getXsize() * 0.25, 0.0, box.getZsize() * 0.25);
        }
        if (!level.noCollision(mob, test)) {
            mob.discard();
            return null;
        }
        int flags = (flying ? ModData.FLYING : 0) | (boss ? ModData.BOSS : 0);
        boolean heavy = g.heavy() != null ? g.heavy() : boss || real.height() >= 2.9F || real.width() >= 2.0F;
        if (heavy) {
            flags |= ModData.HEAVY;
        }
        float attack = g.attack() * g.damage();
        ModData.Raid info = new ModData.Raid(d.gameId, wave, g.breakSpeed(), attack, flags, toughness);
        mob.setAttached(ModData.RAID, info);
        mob.setPersistenceRequired();
        spawning = true;
        boolean added;
        try {
            added = level.tryAddFreshEntityWithPassengers(mob);
        } finally {
            spawning = false;
        }
        if (!added) {
            return null;
        }
        Horde.enlist(mob, info);
        for (Entity rider : mob.getIndirectPassengers()) {
            // who rides it (a pillager on a ravager...) is part of the wave too
            if (rider instanceof Mob m && !Horde.isRaider(m)) {
                ModData.Raid ri = new ModData.Raid(d.gameId, wave, g.breakSpeed(), attack, 0, 1.0F);
                m.setAttached(ModData.RAID, ri);
                m.setPersistenceRequired();
                Horde.enlist(m, ri);
            }
        }
        if (flying) {
            level.sendParticles(ParticleTypes.CLOUD, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 10, mob.getBbWidth() * 0.5,
                    mob.getBbHeight() * 0.4, mob.getBbWidth() * 0.5, 0.02);
        }
        if (Ondate.DEBUG) {
            Ondate.LOG.info("[spawn] {} at {} (wave {}, {} m from the centre, {}x{}, {} life{})", g.name() != null ? g.name() : g.mob(),
                    mob.blockPosition().toShortString(), wave + 1, (int) Math.sqrt(mob.distanceToSqr(Vec3.atBottomCenterOf(d.centre))),
                    String.format(java.util.Locale.ROOT, "%.2f", real.width()), String.format(java.util.Locale.ROOT, "%.2f", real.height()),
                    (int) mob.getMaxHealth(), flying ? ", flies" : "");
        }
        return mob;
    }

    private static Optional<EntityType<?>> typeOf(String id) {
        Identifier key = Identifier.tryParse(id);
        if (key == null) {
            return Optional.empty();
        }
        return BuiltInRegistries.ENTITY_TYPE.getOptional(key);
    }

    /** The creatures that fly (they come from the sky): the flying ones of Minecraft, and any with a flying navigation. */
    private static boolean flies(Mob mob) {
        EntityType<?> type = mob.getType();
        return type == EntityTypes.PHANTOM || type == EntityTypes.GHAST || type == EntityTypes.BLAZE || type == EntityTypes.VEX
                || type == EntityTypes.BEE || type == EntityTypes.PARROT || type == EntityTypes.ALLAY || type == EntityTypes.BAT
                || type == EntityTypes.WITHER || mob.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
    }

    /**
     * Life, damage, speed, size and the senses of a creature of the waves. Everything goes through modifiers with the
     * mod's ids (a dinosaur mod may set its base values again, for example when its data is reloaded). Returns the
     * toughness of the creature: less than 1 for a boss with more life than Minecraft allows.
     */
    public static float configure(Mob mob, Group g, Scenario sc, boolean boss, @Nullable Float bossHealth) {
        BossSpec b = boss ? sc.boss() : null;
        float toughness = 1.0F;
        // the size first: the rest (the legs) depends on it
        if (g.scale() != 1.0F) {
            add(mob, Attributes.SCALE, MOD_SCALE, g.scale() - 1.0F, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            if (bossHealth != null) {
                float life = Math.min(MAX_LIFE, bossHealth);
                if (bossHealth > MAX_LIFE) {
                    toughness = MAX_LIFE / bossHealth;
                }
                health.addOrReplacePermanentModifier(new AttributeModifier(MOD_HEALTH, life - health.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
            } else if (g.health() != 1.0F) {
                health.addOrReplacePermanentModifier(new AttributeModifier(MOD_HEALTH, g.health() - 1.0F, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
        AttributeInstance damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) {
            if (boss) {
                damage.addOrReplacePermanentModifier(new AttributeModifier(MOD_DAMAGE, g.attack() - damage.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
            } else if (g.damage() != 1.0F) {
                damage.addOrReplacePermanentModifier(new AttributeModifier(MOD_DAMAGE, g.damage() - 1.0F, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
        if (g.speed() != 1.0F) {
            add(mob, Attributes.MOVEMENT_SPEED, MOD_SPEED, g.speed() - 1.0F, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            add(mob, Attributes.FLYING_SPEED, MOD_SPEED, g.speed() - 1.0F, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
        // they smell the bunker from far away (the follow range limits how far a path may go)
        AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null) {
            double want = sc.distance() * 2.0 + 32.0;
            if (range.getValue() < want) {
                range.addOrReplacePermanentModifier(new AttributeModifier(MOD_RANGE, want - range.getValue(), AttributeModifier.Operation.ADD_VALUE));
            }
        }
        // longer legs for the big ones (the step height does not grow with the scale by itself)
        float size = mob.getBbHeight();
        AttributeInstance step = mob.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) {
            double want = step.getValue();
            if (size > 2.5F) {
                want = Math.max(want, Math.min(MAX_STEP, size * 0.3));
            }
            if (g.scale() > 1.0F) {
                want = Math.max(want, Math.min(MAX_STEP, 0.6 * g.scale() + 0.4));
            }
            if (want > step.getValue() + 0.01) {
                step.addOrReplacePermanentModifier(new AttributeModifier(MOD_STEP, want - step.getValue(), AttributeModifier.Operation.ADD_VALUE));
            }
        }
        if (boss) {
            AttributeInstance push = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if (push != null) {
                double want = b != null && b.knockback() != null ? b.knockback() : Math.min(1.0, push.getBaseValue() + 0.85);
                push.addOrReplacePermanentModifier(new AttributeModifier(MOD_PUSH, want - push.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
            }
            AttributeInstance armor = mob.getAttribute(Attributes.ARMOR);
            if (armor != null && b != null && b.armor() != null) {
                armor.addOrReplacePermanentModifier(new AttributeModifier(MOD_ARMOR, b.armor() - armor.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
            }
        }
        mob.setHealth(mob.getMaxHealth());
        if (g.name() != null && !g.name().isBlank()) {
            mob.setCustomName(Component.literal(g.name()));
            mob.setCustomNameVisible(boss);
        }
        return toughness;
    }

    private static void add(Mob mob, Holder<Attribute> attribute, Identifier id, double amount, AttributeModifier.Operation op) {
        AttributeInstance a = mob.getAttribute(attribute);
        if (a != null) {
            a.addOrReplacePermanentModifier(new AttributeModifier(id, amount, op));
        }
    }

    /** A creature that got lost goes back near its side of the bunker, with a puff. */
    public static boolean bringCloser(ServerLevel level, Mob mob, View view, double distance) {
        BlockPos c = view.centre();
        double a = Math.atan2(mob.getZ() - (c.getZ() + 0.5), mob.getX() - (c.getX() + 0.5));
        Raider r = Horde.get(mob);
        boolean flying = r != null && r.info.flying();
        for (int attempt = 0; attempt < 8; attempt++) {
            double aa = a + (level.getRandom().nextDouble() - 0.5) * 0.8;
            int x = Mth.floor(c.getX() + 0.5 + Math.cos(aa) * distance);
            int z = Mth.floor(c.getZ() + 0.5 + Math.sin(aa) * distance);
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            double sy = flying ? y + 10.0 : y;
            AABB box = mob.getBoundingBox().move(x + 0.5 - mob.getX(), sy - mob.getY(), z + 0.5 - mob.getZ());
            if (!level.noCollision(mob, box.move(0.0, 0.3, 0.0).deflate(0.05))) {
                continue;
            }
            level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 10, 0.4, 0.4, 0.4, 0.02);
            mob.teleportTo(x + 0.5, sy, z + 0.5);
            mob.getNavigation().stop();
            mob.fallDistance = 0.0;
            level.sendParticles(ParticleTypes.POOF, x + 0.5, sy + mob.getBbHeight() * 0.5, z + 0.5, 10, 0.4, 0.4, 0.4, 0.02);
            if (Ondate.DEBUG) {
                Ondate.LOG.info("[horde] {} brought back to {} ({} m)", mob.getType().toShortString(), mob.blockPosition().toShortString(),
                        (int) distance);
            }
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ the director's buttons

    /** Starts the building countdown. Returns an error, or null. */
    public static @Nullable String prepare(MinecraftServer server, @Nullable ServerPlayer by, ServerLevel level, Vec3 at, int minutes,
                                           @Nullable String scenarioId) {
        GameData d = GameData.get(server);
        if (d.phase.running() && d.phase != Phase.VICTORY && d.phase != Phase.DEFEAT) {
            return "C'è già una partita in corso: fermala prima.";
        }
        if (com.ondate.abyss.Abyss.running(server)) {
            return "La casa di vetro è negli abissi: prima ferma quella partita.";
        }
        if (d.phase == Phase.VICTORY || d.phase == Phase.DEFEAT) {
            finish(server, d);
        }
        if (Scenarios.changed()) {
            Scenarios.reload(server, null);
        }
        Scenario sc = scenarioId != null ? Scenarios.get(scenarioId) : Scenarios.get(d.selected);
        if (sc == null) {
            sc = Scenarios.preferred();
        }
        if (sc == null) {
            return "Non c'è nessuno scenario valido in config/ondate/.";
        }
        if (sc.abyss() != null) {
            return com.ondate.abyss.Abyss.prepare(server, by, level, at, minutes, sc);
        }
        if (sc.waves().isEmpty()) {
            return "Lo scenario '" + sc.id() + "' non ha ondate valide" + (sc.problems().isEmpty() ? "." : ": " + sc.problems().get(0));
        }
        minutes = Mth.clamp(minutes, 0, 120);
        if (!(d.centreFixed && d.hasCentre && d.dimension == level.dimension())) {
            d.centre = BlockPos.containing(at);
            d.dimension = level.dimension();
            d.hasCentre = true;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            server.setDifficulty(Difficulty.NORMAL, true);
            if (by != null) {
                by.sendOverlayMessage(Component.translatable("ondate.msg.difficulty"));
            }
        }
        d.gameId++;
        d.scenario = sc.id();
        d.selected = sc.id();
        d.minutes = Math.max(1, minutes);
        d.phase = Phase.PREPARING;
        d.paused = false;
        d.wave = 0;
        d.reached = 0;
        d.kills = 0;
        d.elapsed = 0;
        d.remaining = Math.max(20L * 5, 20L * 60 * minutes);
        d.total = d.remaining;
        d.spawned = new int[0];
        d.failed = new int[0];
        d.boss = null;
        d.bossSeen = 0L;
        d.bossOut = false;
        d.members.clear();
        d.changed();
        TOLD.clear();
        Breaker.clear(level);
        syncNow = true;
        Ondate.LOG.info("Ondate: preparation of {} min, scenario {}, centre {}", minutes, sc.id(), d.centre.toShortString());
        Fx.all(server, Fx.PREPARE, minutes, 0.0F, sc.name());
        return null;
    }

    /** Stops everything: creatures away, everybody back as before. */
    public static @Nullable String stop(MinecraftServer server, @Nullable String why) {
        GameData d = GameData.get(server);
        if (!d.phase.running()) {
            return "Non c'è nessuna partita.";
        }
        ServerLevel level = server.getLevel(d.dimension);
        if (level != null) {
            Horde.dismiss(level, d.gameId, true);
        }
        Fx.all(server, Fx.STOPPED, 0, 0.0F, why == null ? "" : why);
        finish(server, d);
        return null;
    }

    /** The next step now: the end of the building, the wave without waiting for the siren, the next wave. */
    public static @Nullable String next(MinecraftServer server) {
        GameData d = GameData.get(server);
        Scenario sc = Scenarios.get(d.scenario);
        ServerLevel level = server.getLevel(d.dimension);
        if (sc == null || level == null || !d.phase.running()) {
            return "Non c'è nessuna partita: premi Prepara.";
        }
        d.paused = false;
        switch (d.phase) {
            case PREPARING -> {
                beginFight(server, d);
                alarm(server, level, d, sc, 0);
            }
            case ALARM -> {
                if (d.wave < sc.waveCount()) {
                    startWave(server, level, d, sc, d.wave);
                } else {
                    startBoss(server, level, d, sc);
                }
            }
            case WAVE -> {
                if (d.wave + 1 >= sc.waveCount() && sc.boss() == null) {
                    victory(server, level, d);
                } else {
                    alarm(server, level, d, sc, d.wave + 1);
                }
            }
            case PAUSE -> alarm(server, level, d, sc, d.wave + 1);
            case BOSS -> {
                return "Il boss è già qui.";
            }
            case VICTORY, DEFEAT -> finish(server, d);
            default -> {
            }
        }
        d.changed();
        syncNow = true;
        return null;
    }

    /** Straight to the boss (its siren). */
    public static @Nullable String boss(MinecraftServer server) {
        GameData d = GameData.get(server);
        Scenario sc = Scenarios.get(d.scenario);
        ServerLevel level = server.getLevel(d.dimension);
        if (sc == null || level == null || !d.phase.running() || d.phase == Phase.VICTORY || d.phase == Phase.DEFEAT) {
            return "Non c'è nessuna partita: premi Prepara.";
        }
        if (sc.boss() == null) {
            return "Questo scenario non ha un boss.";
        }
        if (d.phase == Phase.BOSS) {
            return "Il boss è già qui.";
        }
        if (d.phase == Phase.ALARM && d.wave == sc.waveCount()) {
            startBoss(server, level, d, sc);
            return null;
        }
        if (d.phase == Phase.PREPARING) {
            beginFight(server, d);
        }
        d.paused = false;
        alarm(server, level, d, sc, sc.waveCount());
        return null;
    }

    /** Wave {@code number} (1-based) from its siren. */
    public static @Nullable String jump(MinecraftServer server, int number) {
        GameData d = GameData.get(server);
        Scenario sc = Scenarios.get(d.scenario);
        ServerLevel level = server.getLevel(d.dimension);
        if (sc == null || level == null || !d.phase.running() || d.phase == Phase.VICTORY || d.phase == Phase.DEFEAT) {
            return "Non c'è nessuna partita: premi Prepara.";
        }
        if (number < 1 || number > sc.waveCount() + 1) {
            return "Le ondate vanno da 1 a " + sc.waveCount() + (sc.boss() != null ? " (" + (sc.waveCount() + 1) + " = il boss)" : "") + ".";
        }
        if (d.phase == Phase.PREPARING) {
            beginFight(server, d);
        }
        if (d.phase == Phase.BOSS) {
            removeBar();
        }
        // a jump starts that wave from clean: the creatures on the field go away
        Horde.dismiss(level, d.gameId, true);
        bossFellAt = -1;
        d.bossOut = false;
        d.boss = null;
        d.bossSeen = 0L;
        d.paused = false;
        alarm(server, level, d, sc, number - 1);
        return null;
    }

    /** The director's pause (everything frozen) or the restart. */
    public static @Nullable String pause(MinecraftServer server, boolean pause) {
        GameData d = GameData.get(server);
        if (!d.phase.running() || d.phase == Phase.VICTORY || d.phase == Phase.DEFEAT) {
            return "Non c'è nessuna partita.";
        }
        if (d.paused == pause) {
            return null;
        }
        d.paused = pause;
        d.changed();
        syncNow = true;
        Fx.all(server, Fx.PAUSED, pause ? 1 : 0, 0.0F, "");
        return null;
    }

    /** More (or less) seconds on the countdown that is running. */
    public static @Nullable String addTime(MinecraftServer server, int seconds) {
        GameData d = GameData.get(server);
        if (d.phase != Phase.PREPARING && d.phase != Phase.ALARM && d.phase != Phase.PAUSE) {
            return "Adesso non c'è un conto alla rovescia.";
        }
        d.remaining = Mth.clamp(d.remaining + 20L * seconds, 20L, 20L * 60 * 240);
        d.total = Math.max(d.total, d.remaining);
        d.changed();
        syncNow = true;
        Fx.all(server, Fx.TIME, seconds, 0.0F, "");
        return null;
    }

    /** The centre of the bunker here. */
    public static @Nullable String centre(MinecraftServer server, ServerLevel level, BlockPos pos) {
        GameData d = GameData.get(server);
        if (d.phase.fighting()) {
            return "Durante le ondate il centro non si sposta.";
        }
        d.centre = pos.immutable();
        d.dimension = level.dimension();
        d.hasCentre = true;
        d.centreFixed = d.phase == Phase.IDLE;
        d.changed();
        syncNow = true;
        return null;
    }

    /** The scenario for the next game. */
    public static @Nullable String choose(MinecraftServer server, String id) {
        Scenario sc = Scenarios.get(id);
        if (sc == null) {
            return "Non c'è uno scenario '" + id + "'.";
        }
        GameData d = GameData.get(server);
        if (!sc.id().equals(d.selected)) {
            // the minutes its file proposes (the director can still change them)
            d.minutes = Mth.clamp(sc.prepMinutes(), 1, 120);
        }
        d.selected = sc.id();
        d.changed();
        return null;
    }

    public static void setMinutes(MinecraftServer server, int minutes) {
        GameData d = GameData.get(server);
        d.minutes = Mth.clamp(minutes, 1, 120);
        d.changed();
    }

    public static void scenariosReloaded(MinecraftServer server) {
        syncNow = true;
    }

    // ------------------------------------------------------------------ the boss bar, the fireworks, the time

    private static void bossBar(MinecraftServer server, ServerLevel level, GameData d) {
        if (d.boss == null) {
            return;
        }
        Entity e = level.getEntity(d.boss);
        if (!(e instanceof LivingEntity boss)) {
            return;
        }
        if (BAR == null) {
            Scenario sc = Scenarios.get(d.scenario);
            BossSpec b = sc == null ? null : sc.boss();
            BAR = new ServerBossEvent(UUID.randomUUID(), Component.literal(b == null ? "Boss" : b.name()), colour(b == null ? "" : b.bar()),
                    BossEvent.BossBarOverlay.NOTCHED_10);
            BAR.setDarkenScreen(true);
            BAR.setPlayBossMusic(true);
            BAR.setCreateWorldFog(false);
        }
        BAR.setProgress(Mth.clamp(boss.getHealth() / boss.getMaxHealth(), 0.0F, 1.0F));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean near = p.level() == level;
            if (near && !BAR.getPlayers().contains(p)) {
                BAR.addPlayer(p);
            } else if (!near && BAR.getPlayers().contains(p)) {
                BAR.removePlayer(p);
            }
        }
    }

    private static void removeBar() {
        if (BAR != null) {
            BAR.removeAllPlayers();
            BAR = null;
        }
    }

    public static BossEvent.BossBarColor colour(String name) {
        return switch (name.toLowerCase(java.util.Locale.ROOT)) {
            case "rosa", "pink" -> BossEvent.BossBarColor.PINK;
            case "blu", "azzurro", "blue" -> BossEvent.BossBarColor.BLUE;
            case "verde", "green" -> BossEvent.BossBarColor.GREEN;
            case "giallo", "oro", "yellow" -> BossEvent.BossBarColor.YELLOW;
            case "viola", "purple" -> BossEvent.BossBarColor.PURPLE;
            case "bianco", "white" -> BossEvent.BossBarColor.WHITE;
            default -> BossEvent.BossBarColor.RED;
        };
    }

    private static void firework(ServerLevel level, BlockPos centre) {
        double a = level.getRandom().nextDouble() * Math.PI * 2.0;
        double r = 4.0 + level.getRandom().nextDouble() * 12.0;
        int x = Mth.floor(centre.getX() + 0.5 + Math.cos(a) * r);
        int z = Mth.floor(centre.getZ() + 0.5 + Math.sin(a) * r);
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
            return;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        int[] palette = {0xFF3B30, 0xFFCC00, 0x34C759, 0x0A84FF, 0xFF2D95, 0xFFFFFF, 0xFF9500};
        IntArrayList colours = new IntArrayList();
        colours.add(palette[level.getRandom().nextInt(palette.length)]);
        colours.add(palette[level.getRandom().nextInt(palette.length)]);
        FireworkExplosion.Shape[] shapes = {FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.STAR, FireworkExplosion.Shape.BURST,
                FireworkExplosion.Shape.SMALL_BALL};
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(1 + level.getRandom().nextInt(2), List.of(new FireworkExplosion(
                shapes[level.getRandom().nextInt(shapes.length)], colours, new IntArrayList(new int[]{0xFFFFFF}), level.getRandom().nextBoolean(), true))));
        level.addFreshEntity(new FireworkRocketEntity(level, x + 0.5, y + 0.5, z + 0.5, rocket));
    }

    /** The time of day a wave brings (keeps the day count). */
    private static void setTime(MinecraftServer server, ServerLevel level, long timeOfDay) {
        Optional<Holder<WorldClock>> clock = level.dimensionTypeRegistration().value().defaultClock();
        if (clock.isEmpty()) {
            return;
        }
        long now = server.clockManager().getInstance(clock.get()).totalTicks();
        long target = now - Math.floorMod(now, 24000L) + timeOfDay;
        if (target < now) {
            target += 24000L;
        }
        server.clockManager().setTotalTicks(clock.get(), target);
    }

    // ------------------------------------------------------------------ what the screens show

    public static void sync(MinecraftServer server, GameData d, @Nullable Scenario sc) {
        if (com.ondate.abyss.Abyss.running(server)) {
            // the house that sinks speaks for itself
            return;
        }
        if (sc == null) {
            sc = Scenarios.get(d.scenario);
        }
        int waves = sc == null ? 0 : sc.waveCount();
        String waveName = "";
        int waveTotal = 0;
        int left = 0;
        int sides = 0;
        int alarm = 0;
        String next = "";
        if (sc != null && d.phase.running()) {
            if (d.wave < waves) {
                Wave w = sc.waves().get(d.wave);
                waveName = w.name();
                waveTotal = w.total(d.extra);
                sides = w.sides();
                alarm = w.alarm() == Wave.Alarm.MASSIMO ? 2 : w.alarm() == Wave.Alarm.NORMALE ? 1 : 0;
            } else if (sc.boss() != null) {
                BossSpec b = sc.boss();
                waveName = b.name();
                int escort = 0;
                for (Group g : b.escort()) {
                    escort += g.count(d.extra);
                }
                waveTotal = 1 + escort;
                sides = b.side().bit();
                alarm = b.alarm() == Wave.Alarm.MASSIMO ? 2 : 1;
            }
            int alive = Horde.count(d.gameId);
            if (d.phase == Phase.WAVE && d.wave < waves) {
                left = alive + pending(sc.waves().get(d.wave).groups(), d);
            } else if (d.phase == Phase.BOSS && sc.boss() != null) {
                left = alive + pending(sc.boss().escort(), d) + (d.bossOut ? 0 : 1);
            } else {
                left = alive;
            }
            if (d.phase == Phase.PREPARING) {
                Wave w = sc.wave(0);
                next = w == null ? "" : w.name();
                if (w != null) {
                    sides = w.sides();
                    waveTotal = w.total(sc.extra(Math.max(1, players(server, d))));
                    waveName = w.name();
                }
            } else if (d.phase == Phase.PAUSE) {
                int n = d.wave + 1;
                if (n < waves) {
                    Wave w = sc.waves().get(n);
                    next = w.name();
                    sides = w.sides();
                } else if (sc.boss() != null) {
                    next = sc.boss().name();
                    sides = sc.boss().side().bit();
                }
            }
        }
        String boss = sc != null && sc.boss() != null ? sc.boss().name() : "";
        String scenario = sc != null ? sc.name() : "";
        int wave = d.wave + 1;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            int you = 0;
            if (d.director != null && d.director.equals(p.getUUID())) {
                you |= Net.DIRECTOR;
            }
            GameData.Member m = d.members.get(p.getUUID());
            if (m != null) {
                you |= Net.MEMBER;
                if (m.out) {
                    you |= Net.OUT;
                }
            }
            if (p.level().dimension() == d.dimension) {
                you |= Net.HERE;
            }
            boolean waiting = !d.paused && d.phase.fighting() && VIEW != null && VIEW.paused();
            if (waiting) {
                you |= Net.WAITING;
            }
            boolean paused = d.paused || waiting;
            Net.send(p, new Net.GameState(d.phase.ordinal(), paused, wave, waves, waveName, scenario, (int) Math.min(Integer.MAX_VALUE, d.remaining),
                    (int) Math.min(Integer.MAX_VALUE, d.total), left, waveTotal, d.alive(), d.members.size(), sides, alarm, d.centre.asLong(), boss,
                    d.directorName, you, next));
        }
    }

    /** The name of the boss of a scenario. */
    private static String bossName(Scenario sc) {
        return sc.boss() == null ? "" : sc.boss().name();
    }

    /** Asks for a state packet at the end of this tick. */
    public static void syncSoon() {
        syncNow = true;
    }

    /** Sets a player out (the director's command, for the tests). */
    public static void out(MinecraftServer server, ServerPlayer p) {
        died(server, p);
    }
}
