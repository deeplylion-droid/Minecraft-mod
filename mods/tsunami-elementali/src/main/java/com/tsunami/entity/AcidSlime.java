package com.tsunami.entity;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.game.TsunamiData;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Slime acido: a cube of acid with a skeleton floating inside. It jumps like a slime, its touch poisons,
 * it spits acid that leaves puddles, and when it dies it splits into smaller ones (like the slimes).
 */
public class AcidSlime extends Slime implements Elemental, Animated {
    public static final int NONE = 0;
    public static final int ATTACK = 1;
    public static final int CAST = 2;
    public static final int ATTACK_TICKS = 10;
    public static final int CAST_TICKS = 14;
    public static final int CAST_RELEASE = 8;

    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(AcidSlime.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_START = SynchedEntityData.defineId(AcidSlime.class, EntityDataSerializers.INT);

    private int localActionStart;
    private int serverActionStart;
    private int spit = 60;
    private LivingEntity spitAt;

    public AcidSlime(EntityType<? extends AcidSlime> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    public Element element() {
        return Element.ACIDO;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, NONE);
        builder.define(DATA_ACTION_START, 0);
    }

    public int action() {
        return this.entityData.get(DATA_ACTION);
    }

    public float actionTime(float partial) {
        return this.tickCount - this.localActionStart + partial;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACTION.equals(key) || DATA_ACTION_START.equals(key)) {
            this.localActionStart = this.tickCount;
        }
    }

    private void startAction(int action) {
        this.entityData.set(DATA_ACTION, action);
        this.entityData.set(DATA_ACTION_START, this.tickCount);
        this.localActionStart = this.tickCount;
        this.serverActionStart = this.tickCount;
    }

    @Override
    public void setSize(int size, boolean updateHealth) {
        super.setSize(size, updateHealth);
        int s = this.getSize();
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1.0 + 1.5 * s);
        this.xpReward = s + 1;
    }

    @Override
    protected void setCubeMobHealth(int size) {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(size * size * 2.0 + 6.0);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        int action = this.action();
        if (action != NONE) {
            int t = this.tickCount - this.serverActionStart;
            if (action == CAST && t == CAST_RELEASE && this.spitAt != null && this.spitAt.isAlive()) {
                int s = this.getSize();
                // the mouth of the model, just outside the gel (the model is drawn 0.86 times the size)
                Vec3 from = ElementalMob.modelPoint(this, new Vec3(0.0, 5.5, 7.0), s * 0.86);
                ElementBolt.shoot(level, this, Element.ACIDO, ElementBolt.GLOB, from, this.spitAt.position(), 0.6F, 2.0F + s, 0.3F + 0.15F * s)
                        .splash(1.2F + 0.5F * s);
            }
            if (t >= (action == CAST ? CAST_TICKS : ATTACK_TICKS)) {
                this.startAction(NONE);
            }
            return;
        }
        LivingEntity target = this.getTarget();
        if (--this.spit <= 0 && target != null && !this.isTiny() && this.onGround()) {
            double d = this.distanceTo(target);
            if (d > 4.0 && d < 14.0 && this.hasLineOfSight(target)) {
                this.spit = 70 + this.random.nextInt(60);
                this.spitAt = target;
                this.startAction(CAST);
            } else {
                this.spit = 10;
            }
        }
    }

    @Override
    protected void dealDamage(LivingEntity target) {
        if (this.level() instanceof ServerLevel level && this.isAlive() && this.doTeamsAllowDamage(target) && this.isWithinMeleeAttackRange(target)
                && this.hasLineOfSight(target)) {
            if (target.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE))) {
                target.addEffect(new MobEffectInstance(MobEffects.POISON, 50 + 20 * this.getSize(), 0));
                this.playSound(ModSounds.MOB_ATTACK[Element.ACIDO.ordinal()], 1.0F, this.getSoundPitch());
                if (this.action() == NONE) {
                    this.startAction(ATTACK);
                }
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(ModDamage.WAVE)) {
            return false;
        }
        return super.hurtServer(level, source, amount * Elemental.weaponScale(source, Element.ACIDO));
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level && TsunamiData.get(level.getServer()).bunker) {
            int s = this.getSize();
            int n = s >= 4 ? 3 : s >= 2 ? 1 : this.random.nextInt(2);
            if (n > 0) {
                EssenceOrb.drop(level, this.position().add(0.0, this.getBbHeight() * 0.5, 0.0), Element.ACIDO, n);
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !this.entityTags().contains(ElementalMob.SIEGE_TAG) && super.removeWhenFarAway(distance);
    }

    @Override
    protected ParticleOptions getParticleType() {
        return new DustParticleOptions(Element.ACIDO.colour, 1.2F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.MOB_HURT[Element.ACIDO.ordinal()];
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MOB_DEATH[Element.ACIDO.ordinal()];
    }
}
