package com.troll.creature;

import com.troll.ModSounds;
import com.troll.server.Kings;
import com.troll.Troll;
import com.troll.arena.Arena;
import com.troll.data.ModData;
import com.troll.entity.ModEntities;
import com.troll.entity.Shark;
import com.troll.net.Net;
import com.troll.server.Fx;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The creature's powers on the server: dash, block-crushing bite, wave, call of the other sharks. */
public final class CreaturePowers {
    private CreaturePowers() {
    }

    /** A dash hurts whoever it touches for this long. */
    private static final int DASH_TICKS = 12;
    /** The wave runs this many blocks a tick. */
    private static final double WAVE_SPEED = 0.9;
    /** Ticks from the power to the slam of the tail that sends the wave: the giant is slower. */
    private static final int SLAM = 12;
    private static final int GIANT_SLAM = 14;

    private static final class Dash {
        final UUID who;
        int left = DASH_TICKS;
        final Set<Integer> hit = new HashSet<>();

        Dash(UUID who) {
            this.who = who;
        }
    }

    private static final class Wave {
        final UUID who;
        final ServerLevel level;
        Vec3 at;
        final double radius;
        final double strength;
        /** Ticks to the slam of the tail. */
        int wait;
        double front;
        final Set<Integer> hit = new HashSet<>();

        Wave(UUID who, ServerLevel level, Vec3 at, double radius, double strength, int wait) {
            this.wait = wait;
            this.who = who;
            this.level = level;
            this.at = at;
            this.radius = radius;
            this.strength = strength;
        }
    }

    private static final List<Dash> DASHES = new ArrayList<>();
    private static final List<Wave> WAVES = new ArrayList<>();

    static void reset() {
        DASHES.clear();
        WAVES.clear();
    }

    /** He is not the creature any more: his sharks go away. */
    static void forget(ServerPlayer p) {
        DASHES.removeIf(d -> d.who.equals(p.getUUID()));
        for (ServerLevel level : p.level().getServer().getAllLevels()) {
            for (Shark s : Shark.ofOwner(level, p.getUUID())) {
                s.goAway();
            }
        }
    }

    private static @Nullable Component say(ServerPlayer p, Component c) {
        p.sendOverlayMessage(c.copy().withStyle(ChatFormatting.RED));
        return c;
    }

    /** {@code test} = from the command: any stage, no recharge. Returns what is wrong, or null. */
    public static @Nullable Component cast(ServerPlayer p, CreaturePower power, boolean test) {
        Creature c = p.getAttached(ModData.CREATURE);
        if (c == null) {
            return Component.translatable("troll.creature.none");
        }
        if (p.isSpectator() || !p.isAlive()) {
            return null;
        }
        CreatureFile f = CreatureFile.server();
        CreatureFile.PowerCfg cfg = f.power(power);
        if (!test && !f.unlocked(power, c.stage())) {
            int at = f.unlockedAt(power);
            return say(p, at < 0 ? Component.translatable("troll.cast.off", cfg.name()) : Component.translatable("troll.creature.locked", cfg.name(), f.stage(at).name()));
        }
        long now = p.level().getGameTime();
        long ready = ModData.creatureReadyAt(p, power.ordinal());
        if (!test && now < ready) {
            return say(p, Component.translatable("troll.cast.cooldown", cfg.name(), (ready - now + 19) / 20));
        }
        Component wrong = switch (power) {
            case DASH -> dash(p, cfg);
            case CRUNCH -> crunch(p, cfg, c.stage());
            case WAVE -> wave(p, cfg, c.stage());
            case CALL -> call(p, cfg, c.stage());
        };
        if (wrong != null) {
            return say(p, wrong);
        }
        List<Long> list = new ArrayList<>(Collections.nCopies(CreaturePower.ALL.length, 0L));
        for (int i = 0; i < list.size(); i++) {
            list.set(i, ModData.creatureReadyAt(p, i));
        }
        list.set(power.ordinal(), now + cfg.cooldown());
        p.setAttached(ModData.CREATURE_READY, list);
        Troll.LOGGER.info("{} used {}", p.getPlainTextName(), power.id);
        return null;
    }

    // ------------------------------------------------------------------ dash

    private static @Nullable Component dash(ServerPlayer p, CreatureFile.PowerCfg cfg) {
        Vec3 look = p.getLookAngle();
        double k = cfg.strength() * CreatureBody.stage(p).speed();
        Vec3 v;
        if (CreatureBody.swims(p)) {
            v = look.scale(1.45 * k);
        } else {
            // out of the water it is a leap: far enough to land back in it, or on somebody
            Vec3 flat = new Vec3(look.x, 0.0, look.z);
            flat = flat.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, p.getYRot()) : flat.normalize();
            v = flat.scale(0.95 * k).add(0.0, 0.42 + Math.max(0.0, look.y) * 0.35, 0.0);
        }
        p.setDeltaMovement(v);
        p.syncVelocity = true;
        DASHES.removeIf(d -> d.who.equals(p.getUUID()));
        DASHES.add(new Dash(p.getUUID()));
        Creatures.act(p, CreatureAct.DASH);
        Fx.sound(p, ModSounds.CREATURE_DASH, 1.3F, Creatures.pitch(p));
        Fx.send(p, Net.DASHED, 0);
        return null;
    }

    private static void tickDashes(MinecraftServer server) {
        Iterator<Dash> it = DASHES.iterator();
        while (it.hasNext()) {
            Dash d = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(d.who);
            if (p == null || !CreatureBody.is(p) || d.left-- <= 0) {
                it.remove();
                continue;
            }
            CreatureFile.Stage s = CreatureBody.stage(p);
            Vec3 mouth = CreatureBody.mouth(p);
            AABB box = p.getBoundingBox().minmax(new AABB(mouth, mouth)).inflate(0.35);
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, box, x -> x != p && x.isAlive() && !friend(p, x))) {
                if (!d.hit.add(e.getId())) {
                    continue;
                }
                if (e.hurtServer(p.level(), Creatures.source(p.level(), Creatures.BITE, p), (float) (s.damage() * 0.8))) {
                    Vec3 push = e.position().subtract(p.position());
                    push = new Vec3(push.x, 0.0, push.z);
                    push = push.lengthSqr() < 1.0E-4 ? p.getLookAngle() : push.normalize();
                    e.push(push.x * 0.6, 0.25, push.z * 0.6);
                    e.syncVelocity = true;
                    Fx.sound(e, ModSounds.CREATURE_BITE, 1.0F, Creatures.pitch(p));
                }
            }
        }
    }

    // ------------------------------------------------------------------ crunch

    /** The jaws open, then shut: what is between them breaks when they do. */
    private static @Nullable Component crunch(ServerPlayer p, CreatureFile.PowerCfg cfg, int stage) {
        Creatures.act(p, CreatureAct.CRUNCH);
        UUID who = p.getUUID();
        Kings.later(CreatureAct.SNAP, server -> {
            ServerPlayer now = server.getPlayerList().getPlayer(who);
            if (now != null && now.isAlive() && CreatureBody.is(now)) {
                snap(now, cfg, stage);
            }
        });
        return null;
    }

    private static void snap(ServerPlayer p, CreatureFile.PowerCfg cfg, int stage) {
        ServerLevel level = p.level();
        CreatureFile.Stage s = CreatureBody.stage(p);
        double r = cfg.radius(stage);
        Vec3 c = CreatureBody.middle(p).add(p.getLookAngle().scale(s.length() * 0.42 + r * 0.45));
        int broken = 0;
        BlockPos from = BlockPos.containing(c.x - r, c.y - r, c.z - r);
        BlockPos to = BlockPos.containing(c.x + r, c.y + r, c.z + r);
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (Vec3.atCenterOf(pos).distanceTo(c) > r) {
                continue;
            }
            BlockState b = level.getBlockState(pos);
            float hard = b.getDestroySpeed(level, pos);
            if (b.isAir() || b.getFluidState().isSource() && b.canBeReplaced() || hard < 0.0F || hard > cfg.hardness() || !Arena.mayBreak(level, pos)) {
                continue;
            }
            if (level.destroyBlock(pos.immutable(), cfg.drops(), p)) {
                broken++;
            }
        }
        AABB box = new AABB(c, c).inflate(r);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> x != p && x.isAlive() && !friend(p, x))) {
            e.hurtServer(level, Creatures.source(level, Creatures.BITE, p), (float) (s.damage() * 1.5));
        }
        Fx.sound(p, ModSounds.CREATURE_BITE, 1.5F, Creatures.pitch(p) * 0.8F);
        if (broken > 0) {
            Fx.sound(p, ModSounds.CREATURE_CRUNCH, 1.6F, Creatures.pitch(p));
        }
        Fx.send(level, Net.CRUNCHED, p, c, broken);
    }

    // ------------------------------------------------------------------ wave

    private static @Nullable Component wave(ServerPlayer p, CreatureFile.PowerCfg cfg, int stage) {
        double radius = cfg.radius(stage);
        Vec3 at = CreatureBody.middle(p);
        WAVES.add(new Wave(p.getUUID(), p.level(), at, radius, cfg.strength(), stage >= CreatureFile.server().last() ? GIANT_SLAM : SLAM));
        Creatures.act(p, CreatureAct.WAVE);
        // the tail comes down 0.58 s into the sound: a slower one for the giant
        Fx.sound(p, ModSounds.CREATURE_WAVE, 2.2F, stage >= CreatureFile.server().last() ? 0.83F : 1.0F);
        return null;
    }

    private static void tickWaves(MinecraftServer server) {
        Iterator<Wave> it = WAVES.iterator();
        while (it.hasNext()) {
            Wave w = it.next();
            ServerPlayer by = server.getPlayerList().getPlayer(w.who);
            if (w.wait > 0) {
                // it coils; the wave starts when the tail comes down, from where it is then
                if (by == null || by.level() != w.level || !by.isAlive()) {
                    it.remove();
                } else if (--w.wait == 0) {
                    w.at = CreatureBody.middle(by);
                    CreatureFx.wave(w.level, by, w.at, w.radius);
                }
                continue;
            }
            w.front += WAVE_SPEED;
            AABB box = new AABB(w.at, w.at).inflate(w.front + 0.6, 5.0, w.front + 0.6);
            for (Entity e : w.level.getEntities(by, box, x -> x.isAlive() && !x.isSpectator() && (by == null || !friend(by, x)))) {
                Vec3 d = new Vec3(e.getX() - w.at.x, 0.0, e.getZ() - w.at.z);
                double far = d.length();
                if (far > w.front + 0.6 || !w.hit.add(e.getId())) {
                    continue;
                }
                double k = w.strength * (1.0 - 0.45 * far / w.radius);
                Vec3 dir = far < 0.05 ? new Vec3(1.0, 0.0, 0.0) : d.scale(1.0 / far);
                // water holds you back: under it the push must be stronger to carry as far
                double out = e.isInWater() ? 2.1 : 1.25;
                e.setDeltaMovement(dir.x * out * k, (e.isInWater() ? 0.55 : 0.5) * k, dir.z * out * k);
                e.syncVelocity = true;
                if (e instanceof LivingEntity le && by != null) {
                    le.hurtServer(w.level, Creatures.source(w.level, Creatures.BITE, by), 2.0F);
                    // the hit's own knock must not cancel the wave
                    e.setDeltaMovement(dir.x * out * k, (e.isInWater() ? 0.55 : 0.5) * k, dir.z * out * k);
                }
                if (e instanceof ServerPlayer sp) {
                    Fx.to(sp, Net.SWEPT, 0);
                }
            }
            if (w.front >= w.radius) {
                it.remove();
            }
        }
    }

    // ------------------------------------------------------------------ call

    private static @Nullable Component call(ServerPlayer p, CreatureFile.PowerCfg cfg, int stage) {
        ServerLevel level = p.level();
        List<Vec3> places = Shark.placesAround(level, p.position(), cfg.count(), 4.0, 12.0);
        if (places.isEmpty()) {
            return Component.translatable("troll.creature.no_water");
        }
        for (Vec3 at : places) {
            Shark s = ModEntities.SHARK.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (s == null) {
                continue;
            }
            s.setup(Mth.clamp(stage, 1, 2), p.getUUID(), cfg.ticks());
            s.snapTo(at.x, at.y, at.z, p.getRandom().nextFloat() * 360.0F, 0.0F);
            level.addFreshEntity(s);
            level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y + 0.5, at.z, 40, 0.8, 0.5, 0.8, 0.2);
        }
        Creatures.act(p, CreatureAct.CALL);
        Fx.sound(p, ModSounds.CREATURE_CALL, 2.5F, 1.0F);
        Fx.send(p, Net.CALLED, places.size());
        return null;
    }

    // ------------------------------------------------------------------

    /** The sharks he called, and himself. */
    static boolean friend(ServerPlayer p, Entity e) {
        return e instanceof Shark s && p.getUUID().equals(s.owner());
    }

    static void tick(MinecraftServer server) {
        if (!DASHES.isEmpty()) {
            tickDashes(server);
        }
        if (!WAVES.isEmpty()) {
            tickWaves(server);
        }
    }

    /** Is a creature player somebody the hostile sharks leave alone (bigger than them)? */
    public static boolean feared(Player p, int sharkStage) {
        Creature c = p.getAttached(ModData.CREATURE);
        return c != null && c.stage() > sharkStage;
    }

    static boolean inWater(ServerLevel level, Vec3 at) {
        return level.getFluidState(BlockPos.containing(at)).is(FluidTags.WATER);
    }
}
