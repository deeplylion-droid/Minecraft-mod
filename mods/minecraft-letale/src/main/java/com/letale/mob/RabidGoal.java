package com.letale.mob;

import com.letale.ModDamage;
import com.letale.ModSounds;
import com.letale.data.ModData;
import com.letale.effect.ModEffects;
import com.letale.run.Runs;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.AbstractCow;

/** A rabid animal charges the nearest player it sees and bites. */
public class RabidGoal extends Goal {
    /** It runs at about this many blocks per tick (a sprinting player does 0.28). */
    public static final double RUN = 0.25;
    public static final double SEE = 16.0;
    public static final double GIVE_UP = 26.0;
    public static final int BITE_EVERY = 22;
    public static final float BLEED_CHANCE = 0.25F;

    private final Animal mob;
    private ServerPlayer target;
    private int bite;
    private int repath;
    private int snarl;

    public RabidGoal(Animal mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
    }

    private static boolean valid(ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator() && !Runs.safe(p);
    }

    @Override
    public boolean canUse() {
        if (!ModData.rabid(this.mob) || this.mob.isBaby() || !(this.mob.level() instanceof ServerLevel level)) {
            return false;
        }
        ServerPlayer best = null;
        double bestD = SEE * SEE;
        for (ServerPlayer p : level.players()) {
            double d = p.distanceToSqr(this.mob);
            if (d < bestD && valid(p) && this.mob.getSensing().hasLineOfSight(p)) {
                best = p;
                bestD = d;
            }
        }
        this.target = best;
        return best != null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.target != null && valid(this.target) && this.target.level() == this.mob.level()
                && this.target.distanceToSqr(this.mob) < GIVE_UP * GIVE_UP;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.snarl = 0;
        this.repath = 0;
    }

    @Override
    public void stop() {
        this.target = null;
        this.mob.getNavigation().stop();
    }

    /** The speed modifier that makes this animal run at {@link #RUN} blocks per tick (a mob does about 2.2 × speed² a tick). */
    private double speed() {
        double base = this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double wanted = Math.sqrt(RUN / 2.2);
        return base <= 0 ? 1.0 : wanted / base;
    }

    @Override
    public void tick() {
        if (this.target == null || !(this.mob.level() instanceof ServerLevel level)) {
            return;
        }
        this.mob.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
        if (--this.repath <= 0) {
            this.repath = 6;
            this.mob.getNavigation().moveTo(this.target, this.speed());
        }
        if (--this.snarl <= 0) {
            this.snarl = 50 + this.mob.getRandom().nextInt(40);
            level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), ModSounds.RABID_SNARL, SoundSource.HOSTILE, 1.0F,
                    this.mob instanceof Chicken ? 1.6F : this.mob instanceof AbstractCow ? 0.7F : 1.0F);
        }
        if (this.bite > 0) {
            this.bite--;
        }
        double reach = this.mob.getBbWidth() * 0.5 + this.target.getBbWidth() * 0.5 + 0.7;
        if (this.bite == 0 && this.mob.distanceToSqr(this.target) < reach * reach + 0.5 && Math.abs(this.mob.getY() - this.target.getY()) < 1.6) {
            this.bite = BITE_EVERY;
            float dmg = this.mob instanceof Chicken ? 1.5F : this.mob instanceof AbstractCow ? 4.0F : 3.0F;
            if (ModDamage.hurt(this.target, ModDamage.RABID, dmg, this.mob, this.mob)) {
                this.target.knockback(0.4, this.mob.getX() - this.target.getX(), this.mob.getZ() - this.target.getZ(), this.target.damageSources().generic(), dmg);
                if (this.mob.getRandom().nextFloat() < BLEED_CHANCE) {
                    this.target.addEffect(ModEffects.quiet(ModEffects.BLEEDING, 200, 0));
                }
            }
        }
    }
}
