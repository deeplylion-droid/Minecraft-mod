package com.ondate.abyss;

import com.ondate.Ondate;
import com.ondate.data.ModData;
import com.ondate.entity.DeepCreature;
import com.ondate.game.Game;
import com.ondate.game.Quakes;
import com.ondate.net.Fx;
import com.ondate.scenario.BossSpec;
import com.ondate.scenario.Group;
import com.ondate.scenario.Scenario;
import com.ondate.scenario.Side;
import com.ondate.server.Remote;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The creatures around the house in the deep: any mob, by id, also of other mods. Their own brain is switched off and
 * {@link SeaMonster} swims for them, so a drowned, a shark of another mod or a boss made huge all do the same job: they come out
 * of the dark from their side, choose a window and throw themselves at it.
 */
public final class SeaMonsters {
    private SeaMonsters() {
    }

    private static final Map<UUID, SeaMonster> ALL = new HashMap<>();
    private static final List<Entity> STALE = new ArrayList<>();
    private static final Set<String> TOLD = new java.util.HashSet<>();
    /** A group that cannot be placed for this long is given up. */
    private static final int GIVE_UP_TICKS = 20 * 15;
    private static @Nullable ServerBossEvent bar;

    static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && mob.hasAttached(ModData.SEA)) {
                ModData.Raid info = mob.getAttached(ModData.SEA);
                AbyssData d = AbyssData.get(level.getServer());
                if (info != null && info.game() == d.gameId && d.phase.under()) {
                    enlist(mob, info);
                } else {
                    STALE.add(entity);
                }
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> ALL.remove(entity.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ALL.clear();
            STALE.clear();
            TOLD.clear();
            removeBar();
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            // a land animal brought down here does not drown, and a squeezed one does not choke
            return !(entity instanceof Mob && ALL.containsKey(entity.getUUID())) || !(source.is(DamageTypes.DROWN) || source.is(DamageTypes.IN_WALL)
                    || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FALL) || source.is(DamageTypes.DRY_OUT));
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            SeaMonster m = ALL.get(victim.getUUID());
            if (m != null && taken > 0.0F) {
                m.hurt(taken, source.getEntity());
            }
        });
    }

    private static void enlist(Mob mob, ModData.Raid info) {
        SeaMonster old = ALL.get(mob.getUUID());
        if (old != null && old.mob == mob) {
            return;
        }
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        ALL.put(mob.getUUID(), new SeaMonster(mob, info));
    }

    static int count(int game) {
        int n = 0;
        for (SeaMonster m : ALL.values()) {
            if (m.info.game() == game && m.mob.isAlive() && !m.leaving() && m.info.breakSpeed() > 0.0F) {
                n++;
            }
        }
        return n;
    }

    static boolean bossThere(AbyssData d) {
        SeaMonster m = d.boss == null ? null : ALL.get(d.boss);
        return m != null && m.mob.isAlive();
    }

    static void tick(ServerLevel level, AbyssData d, Scenario sc, boolean frozen) {
        if (!STALE.isEmpty()) {
            for (Entity e : STALE) {
                if (!e.isRemoved() && !ALL.containsKey(e.getUUID())) {
                    e.discard();
                }
            }
            STALE.clear();
        }
        if (ALL.isEmpty() || level.dimension() != Abyss.DIMENSION) {
            return;
        }
        List<ServerPlayer> fighters = Abyss.fighters(level.getServer(), d);
        for (SeaMonster m : List.copyOf(ALL.values())) {
            if (m.mob.isRemoved() || m.mob.level() != level) {
                continue;
            }
            if (m.info.game() != d.gameId) {
                m.mob.discard();
                continue;
            }
            if (!m.mob.isAlive() || frozen && !m.leaving()) {
                continue;
            }
            try {
                m.tick(level, d, sc, fighters);
            } catch (RuntimeException e) {
                Ondate.LOG.error("Ondate: error with {}", m.mob.getType().toShortString(), e);
            }
        }
        if (d.phase == AbyssPhase.BOSS) {
            bossBar(level, d, sc);
        }
    }

    /** The house goes on: they stay behind (they run upwards past the windows, and are gone). */
    static void leave(ServerLevel level, AbyssData d) {
        for (SeaMonster m : ALL.values()) {
            if (m.mob.isAlive()) {
                m.leave();
            }
        }
    }

    static void dismiss(ServerLevel level, int game) {
        for (SeaMonster m : List.copyOf(ALL.values())) {
            if (!m.mob.isRemoved() && !m.mob.isDeadOrDying()) {
                level.sendParticles(ParticleTypes.BUBBLE, m.mob.getX(), m.mob.getY() + m.mob.getBbHeight() * 0.5, m.mob.getZ(), 20,
                        m.mob.getBbWidth() * 0.4, m.mob.getBbHeight() * 0.3, m.mob.getBbWidth() * 0.4, 0.1);
                m.mob.discard();
            }
        }
    }

    // ------------------------------------------------------------------ coming out

    static void spawnDue(MinecraftServer server, ServerLevel level, AbyssData d, Scenario sc, List<Group> groups, int stop) {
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
            while (d.spawned[i] < due && tries++ < 8) {
                if (spawn(level, d, sc, g, d.spawned[i], stop, false, null) != null) {
                    d.spawned[i]++;
                    d.failed[i] = 0;
                } else {
                    d.failed[i]++;
                    if (d.failed[i] >= GIVE_UP_TICKS && TOLD.add(g.mob())) {
                        Ondate.LOG.warn("Ondate: cannot place {}: given up", g.mob());
                        Remote.warn(server, "Non riesco a far comparire " + g.mob() + ": gruppo saltato.");
                    }
                    break;
                }
            }
        }
    }

    static void spawnBoss(MinecraftServer server, ServerLevel level, AbyssData d, Scenario sc, BossSpec b) {
        float health = b.healthFor(d.extra);
        Group g = new Group(b.mob(), null, 1, b.side(), 0.0F, 1, 0.0F, 1.0F, 1.0F, b.speed(), b.scale(), b.damage(), null, 14.0F, false, b.nbt(), b.name(),
                2.0F, true, 0.0F);
        Mob boss = spawn(level, d, sc, g, 0, d.stop, true, health);
        if (boss == null) {
            if (d.elapsed > 100) {
                Ondate.LOG.warn("Ondate: the boss {} cannot come out", b.mob());
                d.bossBeaten = true;
            }
            return;
        }
        d.bossOut = true;
        d.boss = boss.getUUID();
        d.changed();
        Abyss.syncSoon();
        Ondate.LOG.info("Ondate: the boss {} ({}) is out at {} with {} life", b.name(), b.mob(), boss.blockPosition().toShortString(), health);
        Quakes.rumble(level, boss.getX(), boss.getY(), boss.getZ(), 120.0, 0.7F, 40);
        Fx.all(server, Fx.ABYSS_BOSS_OUT, 0, 0.0F, b.name());
    }

    private static @Nullable Mob spawn(ServerLevel level, AbyssData d, Scenario sc, Group g, int index, int stop, boolean boss, @Nullable Float bossHealth) {
        Identifier key = Identifier.tryParse(g.mob());
        Optional<EntityType<?>> type = key == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(key);
        if (type.isEmpty()) {
            return null;
        }
        CompoundTag tag;
        try {
            tag = g.nbt() == null ? new CompoundTag() : TagParser.parseCompoundFully(g.nbt());
        } catch (Exception e) {
            tag = new CompoundTag();
        }
        tag.putString("id", key.toString());
        Vec3 c = Platforms.centre(d.deep, d.width).add(0.0, d.height * 0.4, 0.0);
        Vec3 at = place(level, d, sc, g, index, boss, c);
        Entity entity = EntityType.loadEntityRecursive(tag, level, new EntitySpawnRequest(EntitySpawnReason.EVENT, false), e -> {
            e.snapTo(at.x, at.y, at.z, e.getYRot(), e.getXRot());
            return e;
        });
        if (!(entity instanceof Mob mob)) {
            if (entity != null) {
                entity.discard();
            }
            return null;
        }
        if (g.nbt() == null) {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.EVENT, null);
        }
        if (g.baby()) {
            mob.setBaby(true);
        }
        float toughness = Game.configure(mob, g, sc, boss, bossHealth);
        // the name of the boss is in its bar: over its face, against the glass, it would only be in the way
        mob.setCustomNameVisible(false);
        float yaw = (float) (net.minecraft.util.Mth.atan2(c.z - at.z, c.x - at.x) * net.minecraft.util.Mth.RAD_TO_DEG) - 90.0F;
        EntityDimensions real = mob.getDimensions(mob.getPose());
        mob.snapTo(at.x, at.y - real.height() * 0.5, at.z, yaw, 0.0F);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        for (Entity rider : List.copyOf(mob.getPassengers())) {
            // everybody swims by himself down here
            rider.stopRiding();
            rider.discard();
        }
        ModData.Raid info = new ModData.Raid(d.gameId, stop, g.breakSpeed(), g.attack() * g.damage(), boss ? ModData.BOSS : 0, toughness);
        mob.setAttached(ModData.SEA, info);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        if (!level.addFreshEntity(mob)) {
            return null;
        }
        enlist(mob, info);
        SeaMonster m = ALL.get(mob.getUUID());
        if (m != null) {
            m.speed = g.speed();
        }
        if (Ondate.DEBUG) {
            Ondate.LOG.info("[sea] {} at {} (stop {}, {}x{}, {} life)", g.name() != null ? g.name() : g.mob(), mob.blockPosition().toShortString(), stop + 1,
                    String.format(java.util.Locale.ROOT, "%.2f", real.width()), String.format(java.util.Locale.ROOT, "%.2f", real.height()), (int) mob.getMaxHealth());
        }
        return mob;
    }

    /** Out in the dark, on its side. */
    private static Vec3 place(ServerLevel level, AbyssData d, Scenario sc, Group g, int index, boolean boss, Vec3 c) {
        var r = level.getRandom();
        double far = sc.abyss().distance() * (boss ? 1.3 : 0.9 + r.nextDouble() * 0.25);
        if (g.side() == Side.SOPRA || g.side() == Side.SOTTO) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double out = r.nextDouble() * d.width * 0.5;
            return c.add(Math.cos(a) * out, g.side() == Side.SOPRA ? far : -far, Math.sin(a) * out);
        }
        double base = g.side() == Side.CASUALE ? r.nextDouble() * Math.PI * 2.0
                : g.side() == Side.TUTTI ? Side.FOUR[Math.floorMod(index, 4)].angle() : g.side().angle();
        double a = base + (g.side() == Side.CASUALE || boss ? 0.0 : (r.nextDouble() - 0.5) * 0.9);
        return c.add(Math.cos(a) * far, (r.nextDouble() - 0.45) * (boss ? 2.0 : 8.0), Math.sin(a) * far);
    }

    // ------------------------------------------------------------------ the bar of the boss

    private static void bossBar(ServerLevel level, AbyssData d, Scenario sc) {
        SeaMonster m = d.boss == null ? null : ALL.get(d.boss);
        if (m == null || !(m.mob instanceof LivingEntity boss)) {
            return;
        }
        if (bar == null) {
            BossSpec b = sc.boss();
            bar = new ServerBossEvent(UUID.randomUUID(), Component.literal(b == null ? "Boss" : b.name()), Game.colour(b == null ? "" : b.bar()),
                    BossEvent.BossBarOverlay.NOTCHED_10);
            bar.setDarkenScreen(false);
            bar.setPlayBossMusic(true);
            bar.setCreateWorldFog(false);
        }
        bar.setProgress(net.minecraft.util.Mth.clamp(boss.getHealth() / boss.getMaxHealth(), 0.0F, 1.0F));
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            boolean near = p.level() == level;
            if (near && !bar.getPlayers().contains(p)) {
                bar.addPlayer(p);
            } else if (!near && bar.getPlayers().contains(p)) {
                bar.removePlayer(p);
            }
        }
    }

    static void removeBar() {
        if (bar != null) {
            bar.removeAllPlayers();
            bar = null;
        }
    }

    /** For the tests: what they are doing. */
    static String status() {
        StringBuilder sb = new StringBuilder();
        for (SeaMonster m : ALL.values()) {
            sb.append(m).append("; ");
        }
        return sb.toString();
    }
}
