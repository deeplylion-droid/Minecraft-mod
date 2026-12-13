package com.letale.mob;

import com.letale.ModDamage;
import com.letale.ModSounds;
import com.letale.data.Aim;
import com.letale.data.ModData;
import com.letale.util.Fx;
import com.letale.util.Shots;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A skeleton with a sniper rifle: it keeps its distance, aims with a red laser for almost two seconds
 * (break the line of sight!) and then shoots, far and hard.
 */
public class SniperGoal extends Goal {
    /** Ticks of aim before the shot: the laser is the warning. */
    public static final int AIM_TICKS = 36;
    public static final double RANGE = 46.0;
    /** It backs off if you are closer than this, and comes closer if you are farther. */
    public static final double NEAR = 9.0;
    public static final double KEEP = 28.0;
    public static final float DAMAGE = 6.0F;
    public static final float HEADSHOT = 1.5F;

    private final AbstractSkeleton mob;
    private int aim;
    private int lost;
    private int cooldown;
    private int repath;

    public SniperGoal(AbstractSkeleton mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity t = this.mob.getTarget();
        return t != null && t.isAlive() && this.mob.distanceTo(t) < RANGE + 8 && Mobs.isSniper(this.mob);
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.aim = 0;
        this.lost = 0;
        this.cooldown = 20 + this.mob.getRandom().nextInt(20);
    }

    @Override
    public void stop() {
        this.aim = 0;
        this.mob.removeAttached(ModData.AIM);
        this.mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (target == null || !(this.mob.level() instanceof ServerLevel level)) {
            return;
        }
        boolean see = this.mob.getSensing().hasLineOfSight(target);
        double d = this.mob.distanceTo(target);
        this.mob.getLookControl().setLookAt(target, 40.0F, 40.0F);
        if (--this.repath <= 0) {
            this.repath = 10;
            if (!see || d > KEEP) {
                this.mob.getNavigation().moveTo(target, 1.0);
            } else if (d < NEAR) {
                Vec3 away = DefaultRandomPos.getPosAway(this.mob, 14, 6, target.position());
                if (away != null) {
                    this.mob.getNavigation().moveTo(away.x, away.y, away.z, 1.25);
                }
            } else if (this.aim > 0) {
                this.mob.getNavigation().stop();
            }
        }
        if (this.cooldown > 0) {
            this.cooldown--;
            if (this.cooldown == 22) {
                level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), ModSounds.RIFLE_RELOAD, SoundSource.HOSTILE, 0.9F, 1.0F);
            }
            return;
        }
        if (see && d <= RANGE) {
            this.lost = 0;
            if (this.aim == 0) {
                this.mob.setAttached(ModData.AIM, new Aim(target.getId(), level.getGameTime()));
                level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), ModSounds.SNIPER_CHARGE, SoundSource.HOSTILE, 1.0F, 1.0F);
            }
            if (++this.aim >= AIM_TICKS) {
                this.fire(level, target);
            }
        } else if (this.aim > 0 && ++this.lost > 8) {
            this.aim = 0;
            this.mob.removeAttached(ModData.AIM);
        }
    }

    private void fire(ServerLevel level, LivingEntity target) {
        Vec3 eye = this.mob.getEyePosition();
        Vec3 aimAt = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.62, target.getZ());
        Vec3 dir = aimAt.subtract(eye).normalize();
        // the faster the target moves sideways, the more the shot misses
        Vec3 move = target.getDeltaMovement();
        double side = Math.sqrt(move.x * move.x + move.z * move.z);
        double spread = 0.008 + side * 0.11;
        dir = dir.add(this.mob.getRandom().nextGaussian() * spread, this.mob.getRandom().nextGaussian() * spread * 0.7,
                this.mob.getRandom().nextGaussian() * spread).normalize();
        Shots.Hit hit = Shots.fire(level, this.mob, eye, dir, RANGE + 10, e -> !(e instanceof AbstractSkeleton));
        if (hit.entity() instanceof LivingEntity victim) {
            float dmg = DAMAGE * (hit.headshot() ? HEADSHOT : 1.0F);
            ModDamage.hurt(victim, ModDamage.SNIPER, dmg, this.mob, this.mob);
            if (victim instanceof Player) {
                victim.knockback(0.35, -dir.x, -dir.z, victim.damageSources().generic(), DAMAGE);
            }
        }
        level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), ModSounds.SNIPER_SHOT, SoundSource.HOSTILE, 1.0F,
                0.92F + this.mob.getRandom().nextFloat() * 0.12F);
        Vec3 muzzle = eye.add(dir.scale(0.9)).add(0, -0.18, 0);
        Fx.send(level, Fx.SHOT, this.mob, hit.entity(), muzzle, hit.end(), 1.0F, 160.0);
        this.aim = 0;
        this.mob.removeAttached(ModData.AIM);
        this.cooldown = 50 + this.mob.getRandom().nextInt(25);
    }
}
