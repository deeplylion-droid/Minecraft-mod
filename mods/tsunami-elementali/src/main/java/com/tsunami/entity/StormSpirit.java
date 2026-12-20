package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.power.Storm;
import com.tsunami.power.Zones;
import com.tsunami.util.Fx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Spirito della tempesta: a small thundercloud with a lightning heart that floats on a little funnel. Its claw
 * shocks, from afar it throws a lightning arc straight at you (no shot to dodge: you hide behind something), and
 * now and then it dashes at you like a gust of wind.
 */
public class StormSpirit extends ElementalMob {
    /** The arc from the hand hurts this much of its attack. */
    public static final float ARC_SHARE = 0.8F;
    private int dash = 100;

    public StormSpirit(EntityType<? extends StormSpirit> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    public Element element() {
        return Element.TEMPESTA;
    }

    @Override
    protected int attackTicks() {
        return 12;
    }

    @Override
    protected int attackHit() {
        return 6;
    }

    @Override
    protected int castTicks() {
        return 18;
    }

    @Override
    protected int castRelease() {
        return 11;
    }

    @Override
    public int deathTicks() {
        return 24;
    }

    @Override
    protected float castMin() {
        return 3.0F;
    }

    @Override
    protected float castMax() {
        return 16.0F;
    }

    @Override
    protected void onMelee(ServerLevel level, LivingEntity target) {
        Storm.shock(target, 1.0F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 14, 0.3, 0.4, 0.3, 0.3);
    }

    @Override
    protected void cast(ServerLevel level, LivingEntity target) {
        // a lightning arc from the raised hand: it hits at once, unless something is in between
        if (!this.hasLineOfSight(target)) {
            return;
        }
        Vec3 from = this.castPoint();
        Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        Fx.arc(level, from.x, from.y, from.z, to.x, to.y, to.z);
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * ARC_SHARE;
        if (Zones.damage(level, this, false, Element.TEMPESTA, target, dmg)) {
            Storm.shock(target, 0.8F);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 16, 0.3, 0.4, 0.3, 0.4);
        level.playSound(null, from.x, from.y, from.z, ModSounds.ARC, SoundSource.HOSTILE, 1.2F, 1.1F + this.random.nextFloat() * 0.3F);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = this.getTarget();
        if (--this.dash <= 0 && target != null && this.action() == NONE && this.onGround() && !com.tsunami.power.Gild.isStatue(this)) {
            this.dash = 80 + this.random.nextInt(70);
            double d = this.distanceTo(target);
            if (d > 6.0 && d < 20.0) {
                // a gust: it shoots towards its prey
                Vec3 dir = target.position().subtract(this.position());
                dir = new Vec3(dir.x, 0.0, dir.z).normalize();
                this.setDeltaMovement(dir.x * 1.15, 0.28, dir.z * 1.15);
                this.needsSync = true;
                level.sendParticles(ParticleTypes.GUST, this.getX(), this.getY() + 0.6, this.getZ(), 1, 0, 0, 0, 0);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.TORNADO, SoundSource.HOSTILE, 0.7F, 1.6F);
            }
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(4) == 0) {
            this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, this.getRandomX(0.6), this.getY() + this.getBbHeight() * (0.3 + this.random.nextDouble() * 0.6),
                    this.getRandomZ(0.6), 0, 0, 0);
        }
    }

    @Override
    protected Vec3 castModelPoint() {
        // the front claw tip at the release of the cast, 0.55 s (from the model's manifest)
        return new Vec3(2.4, 22.7, 26.9);
    }
}
