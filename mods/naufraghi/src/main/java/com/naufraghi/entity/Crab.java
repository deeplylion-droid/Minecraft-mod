package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The beach crab: scuttles sideways over the sand clicking its claws. Leave it alone and it leaves
 * you alone; hit it and it comes for you, claws up, and pinches.
 */
public class Crab extends PathfinderMob {
    /** How long a caught baby turtle keeps it busy (plus up to 3 seconds). */
    public static final int EAT_TICKS = 120;
    // client: how much it turns to walk sideways (0 = forward, 1 = sideways), the claws' snap
    public float side = 1.0F;
    public float sideO = 1.0F;
    /**
     * Ticks left to eat the baby turtle it has just caught: it stays where it is and hunts no other
     * (without this one crab sat by the nest and took every one as it came out, a second each).
     */
    private int eating;

    public Crab(EntityType<? extends Crab> type, Level level) {
        super(type, level);
        this.xpReward = 2;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.ARMOR, 3.0)
                .add(Attributes.FOLLOW_RANGE, 12.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.3, false));
        this.goalSelector.addGoal(4, new RandomStrollGoal(this, 0.9, 60));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // a baby turtle on the sand is a meal
        this.targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(this, Hatchling.class, 10, true, false,
                (target, level) -> this.eating <= 0 && target instanceof Hatchling h && h.onLand()));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.eating > 0 && this.getTarget() != null && !(this.getTarget() instanceof Hatchling)) {
            // somebody hit it while it was eating: it drops the meal and fights
            this.eating = 0;
        }
        if (this.eating > 0) {
            this.eating--;
            this.setTarget(null);
            this.getNavigation().stop();
            // (the stroll has already set this tick's step: the move control waits instead)
            this.getMoveControl().setWait();
            if (this.eating % 14 == 0) {
                this.playSound(ModSounds.CRAB_CLICK, 0.5F, 0.75F + this.random.nextFloat() * 0.2F);
            }
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        DamageSource src = this.damageSources().source(ModDamage.PINCH, this);
        boolean hurt = target.hurtServer(level, src, (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (hurt) {
            this.playSound(ModSounds.CRAB_CLICK, 1.0F, 1.3F);
            this.setLastHurtMob(target);
            if (target instanceof Hatchling && !target.isAlive()) {
                // 6 to 9 seconds to eat it: the next ones get past
                this.eating = EAT_TICKS + this.random.nextInt(60);
                this.setTarget(null);
            }
        }
        return hurt;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.sideO = this.side;
            float want = this.isAggressive() ? 0.0F : 1.0F;
            this.side += (want - this.side) * 0.12F;
        }
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.CRAB_CLICK;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CRAB_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.CRAB_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return distance > 48.0 * 48.0;
    }
}
