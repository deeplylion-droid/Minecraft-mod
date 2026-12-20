package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Scorpione delle sabbie: a big armoured scorpion of sandstone. Its pincers slow you, the stinger spits venom of
 * sand that blinds, and it digs into the ground and comes out under your feet.
 */
public class SandScorpion extends ElementalMob {
    private int burrow = 140;

    public SandScorpion(EntityType<? extends SandScorpion> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 34.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    public Element element() {
        return Element.SABBIA;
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
    protected float castMax() {
        return 14.0F;
    }

    @Override
    protected void onMelee(ServerLevel level, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 0));
    }

    @Override
    protected void cast(ServerLevel level, LivingEntity target) {
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.8F;
        ElementBolt.shoot(level, this, Element.SABBIA, ElementBolt.GLOB, this.castPoint(), this.aimAt(target), 0.62F, dmg, this.isBig() ? 0.9F : 0.6F)
                .splash(1.8F);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = this.getTarget();
        if (--this.burrow <= 0 && target != null && this.action() == NONE && this.onGround() && !com.tsunami.power.Gild.isStatue(this)) {
            this.burrow = 140 + this.random.nextInt(80);
            if (this.distanceTo(target) > 6.0F) {
                this.burrowTo(level, target);
            }
        }
    }

    /** Down into the sand here, up again next to the prey. */
    private void burrowTo(ServerLevel level, LivingEntity target) {
        Vec3 from = this.position();
        double a = this.random.nextDouble() * Math.PI * 2.0;
        double r = 1.5 + this.random.nextDouble() * 1.5;
        double x = target.getX() + Math.cos(a) * r;
        double z = target.getZ() + Math.sin(a) * r;
        if (com.tsunami.bunker.Bunker.onPlatform(level, x, z, 1.0)) {
            // the bunker stops it: it does not dig its way in
            return;
        }
        if (this.randomTeleport(x, target.getY() + 1.0, z, false, state -> false)) {
            BlockParticleOption sand = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
            level.sendParticles(sand, from.x, from.y + 0.2, from.z, 40, 0.7, 0.2, 0.7, 0.15);
            level.sendParticles(sand, this.getX(), this.getY() + 0.2, this.getZ(), 50, 0.8, 0.3, 0.8, 0.25);
            level.playSound(null, from.x, from.y, from.z, ModSounds.WORM_BURROW, SoundSource.HOSTILE, 1.0F, 1.5F);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.WORM_EMERGE, SoundSource.HOSTILE, 1.0F, 1.6F);
            this.getLookControl().setLookAt(target, 90.0F, 90.0F);
            this.castCooldown = Math.min(this.castCooldown, 10);
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected Vec3 castModelPoint() {
        // the tip of the stinger at the release, 0.55 s into "cast" (right, up, forward in px, from the model's manifest)
        return new Vec3(0.0, 31.7, 18.5);
    }

    @Override
    protected Vec3 aimAt(LivingEntity target) {
        return target.position();
    }
}
