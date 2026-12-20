package com.tsunami.entity;

import com.tsunami.element.Element;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Ombra del vuoto: a tall shadow full of stars; it claws, throws void orbs that follow you, and appears behind you. */
public class VoidShade extends ElementalMob {
    private int blink = 80;

    public VoidShade(EntityType<? extends VoidShade> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 26.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    public Element element() {
        return Element.VUOTO;
    }

    @Override
    protected int attackTicks() {
        return 12;
    }

    @Override
    protected int attackHit() {
        return 7;
    }

    @Override
    protected int castTicks() {
        return 20;
    }

    @Override
    protected int castRelease() {
        return 12;
    }

    @Override
    public int deathTicks() {
        return 20;
    }

    @Override
    protected void onMelee(ServerLevel level, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
    }

    @Override
    protected void cast(ServerLevel level, LivingEntity target) {
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.8F;
        ElementBolt.shoot(level, this, Element.VUOTO, ElementBolt.ORB, this.castPoint(), this.aimAt(target), 0.55F, dmg, this.isBig() ? 1.0F : 0.7F)
                .homing(target).life(140);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = this.getTarget();
        if (--this.blink <= 0 && target != null && this.action() == NONE && this.distanceTo(target) > 5.0F) {
            this.blink = 120 + this.random.nextInt(100);
            this.blinkBehind(level, target);
        }
    }

    /** Appears a few blocks behind the target, looking at its back. */
    private void blinkBehind(ServerLevel level, LivingEntity target) {
        Vec3 back = Vec3.directionFromRotation(0.0F, target.getYRot()).scale(-2.6);
        Vec3 from = this.position();
        if (com.tsunami.bunker.Bunker.onPlatform(level, target.getX() + back.x, target.getZ() + back.z, 0.5)) {
            return; // never through the dome: it stays outside and goes on hitting the glass
        }
        if (this.randomTeleport(target.getX() + back.x, target.getY(), target.getZ() + back.z, false, state -> false)) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1.3, from.z, 30, 0.4, 0.9, 0.4, 0.05);
            level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.3, this.getZ(), 30, 0.4, 0.9, 0.4, 0.3);
            level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, this.getSoundSource(), 1.0F, 0.6F);
            this.getLookControl().setLookAt(target, 90.0F, 90.0F);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && this.random.nextInt(4) == 0 && this.getTarget() != null) {
            this.blink = 0;
        }
        return hurt;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(3) == 0) {
            this.level().addParticle(ParticleTypes.REVERSE_PORTAL, this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0, 0, 0);
        }
    }

    @Override
    protected Vec3 castModelPoint() {
        // the release point of this model's cast animation
        return new Vec3(0.0, 23.4, 23.1);
    }
}
