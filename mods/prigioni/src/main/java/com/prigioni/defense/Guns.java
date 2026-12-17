package com.prigioni.defense;

import com.prigioni.ModDamage;
import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.npc.Bandit;
import com.prigioni.npc.Guard;
import com.prigioni.npc.Npc;
import com.prigioni.npc.Prisoner;
import com.prigioni.prison.Arrests;
import com.prigioni.prison.Places;
import com.prigioni.util.Fx;
import java.util.function.Predicate;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Shots: the director's rifle, the armed guards' rifles, the turrets, the bandits' pistols. A shot is instant
 * (a line from the gun) with a tracer the clients draw. Prisoners are never killed: a shot knocks them down.
 */
public final class Guns {
    private Guns() {
    }

    public static final double RIFLE_RANGE = 48.0;
    public static final float RIFLE_DAMAGE = 7.0F;
    /** A bullet on a rival director inside your prison. */
    public static final float INTRUDER_DAMAGE = 3.0F;

    /** May the guns of {@code side} shoot {@code e}? */
    public static boolean hostile(MinecraftServer server, Side side, LivingEntity e, boolean rivals) {
        if (!e.isAlive()) {
            return false;
        }
        if (e instanceof Bandit) {
            return true;
        }
        if (e instanceof Prisoner p) {
            return p.side() == side && p.isEscaping() && !p.isStunned();
        }
        if (e instanceof Player pl) {
            if (pl.isCreative() || pl.isSpectator()) {
                return false;
            }
            if (ModData.prisonerSide(pl) == side) {
                return ModData.onTheRun(pl) && !ModData.stunned(pl);
            }
            Side d = ModData.directorSide(pl);
            return rivals && d != null && d != side && Places.inside(server, side, pl.position());
        }
        return false;
    }

    /** The nearest target of {@code side}'s guns within {@code range} that {@code shooter} can see. */
    public static @Nullable LivingEntity findTarget(ServerLevel level, Entity shooter, Side side, double range, boolean rivals) {
        MinecraftServer server = level.getServer();
        LivingEntity best = null;
        double bd = range * range;
        Vec3 eye = shooter.getEyePosition();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, shooter.getBoundingBox().inflate(range))) {
            if (e == shooter || !hostile(server, side, e, true) || !rivals && e instanceof Player p && ModData.directorSide(p) != null) {
                continue;
            }
            double d = e.distanceToSqr(shooter);
            if (d < bd && clear(level, shooter, eye, e.position().add(0.0, e.getBbHeight() * 0.6, 0.0))) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    public static boolean clear(ServerLevel level, Entity shooter, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter)).getType() == HitResult.Type.MISS;
    }

    /** An NPC (armed guard, bandit) shoots {@code target}: it nearly always hits. */
    public static void npcShot(ServerLevel level, LivingEntity shooter, LivingEntity target, float damage) {
        Vec3 from = muzzle(shooter);
        Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.6, 0.0);
        boolean miss = shooter.getRandom().nextInt(6) == 0;
        if (miss) {
            aim = aim.add(shooter.getRandom().nextGaussian() * 0.8, shooter.getRandom().nextGaussian() * 0.5, shooter.getRandom().nextGaussian() * 0.8);
        }
        if (shooter instanceof Npc n) {
            n.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        }
        level.playSound(null, from.x, from.y, from.z, ModSounds.RIFLE_SHOT, SoundSource.HOSTILE, 1.4F, shooter instanceof Bandit ? 1.25F : 1.0F);
        Fx.send(level, Fx.TRACER, shooter, target, aim, shooter instanceof Bandit ? 2.0F : 0.0F, 96.0);
        if (!miss) {
            hit(level, shooter, target, damage);
        }
    }

    /** Where a shot leaves an NPC's gun: the right hand, a bit forward. */
    public static Vec3 muzzle(LivingEntity e) {
        Vec3 look = Vec3.directionFromRotation(e.getXRot(), e.getYHeadRot());
        Vec3 right = Vec3.directionFromRotation(0.0F, e.getYHeadRot() + 90.0F);
        return e.getEyePosition().add(look.scale(0.7)).add(right.scale(0.25)).add(0.0, -0.25, 0.0);
    }

    /** What a hit does: prisoners go down, players on the run are stunned, the rest is hurt. */
    public static void hit(ServerLevel level, @Nullable Entity shooter, LivingEntity target, float damage) {
        if (target instanceof Prisoner p) {
            p.knockOut(100);
            return;
        }
        if (target instanceof ServerPlayer sp && ModData.prisonerSide(sp) != null) {
            // longer than the baton's: the director has to walk over with the handcuffs
            Arrests.stunPlayer(sp, 160);
            return;
        }
        if (target instanceof ServerPlayer sp && ModData.directorSide(sp) != null && shooter != null && !(shooter instanceof Bandit)
                && !(shooter instanceof Player)) {
            damage = Math.min(damage, INTRUDER_DAMAGE);
        }
        Entity owner = shooter instanceof Turret t ? t : shooter;
        target.hurtServer(level, ModDamage.source(level, ModDamage.SHOT, shooter, owner), damage);
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 6, 0.2, 0.2, 0.2, 0.3);
    }

    /** The director's rifle: a line from the eyes, the first block or creature it meets. */
    public static void playerShot(ServerPlayer sp) {
        ServerLevel level = (ServerLevel) sp.level();
        Vec3 eye = sp.getEyePosition();
        Vec3 dir = sp.getViewVector(1.0F);
        Vec3 end = eye.add(dir.scale(RIFLE_RANGE));
        BlockHitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
        }
        Predicate<Entity> can = e -> e instanceof LivingEntity && e.isAlive() && e != sp && !e.isSpectator() && e.isPickable();
        EntityHitResult ehr = ProjectileUtil.getEntityHitResult(level, sp, eye, end, new AABB(eye, end).inflate(1.0), can, 0.3F);
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.RIFLE_SHOT, SoundSource.PLAYERS, 1.5F, 1.0F);
        if (ehr != null && ehr.getEntity() instanceof LivingEntity le) {
            Fx.send(level, Fx.TRACER, sp, le, ehr.getLocation(), 0.0F, 96.0);
            if (le instanceof Guard g && g.side() == ModData.directorSide(sp)) {
                return;
            }
            hit(level, sp, le, RIFLE_DAMAGE);
        } else {
            Fx.send(level, Fx.TRACER, sp, null, end, 0.0F, 96.0);
            if (block.getType() == HitResult.Type.BLOCK) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(block.getBlockPos())), end.x, end.y, end.z, 8,
                        0.1, 0.1, 0.1, 0.1);
            }
        }
    }
}
