package com.tsunami.entity;

import net.minecraft.world.phys.Vec3;
import com.tsunami.element.Element;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Elementale di magma: basalt plates and lava cracks; a two-handed smash that sets on fire and lava globs. Water hurts it. */
public class MagmaElemental extends ElementalMob {
    public MagmaElemental(EntityType<? extends MagmaElemental> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 38.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    public Element element() {
        return Element.LAVA;
    }

    @Override
    protected int attackTicks() {
        return 16;
    }

    @Override
    protected int attackHit() {
        return 8;
    }

    @Override
    protected int castTicks() {
        return 18;
    }

    @Override
    protected int castRelease() {
        return 10;
    }

    @Override
    public int deathTicks() {
        return 30;
    }

    @Override
    protected void cast(ServerLevel level, LivingEntity target) {
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.85F;
        ElementBolt.shoot(level, this, Element.LAVA, ElementBolt.GLOB, this.castPoint(), target.position(), 0.75F, dmg, this.isBig() ? 0.9F : 0.6F)
                .splash(2.2F);
    }

    @Override
    public boolean isSensitiveToWater() {
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            if (this.random.nextInt(3) == 0) {
                this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0, 0.02, 0);
            }
            if (this.random.nextInt(20) == 0) {
                this.level().addParticle(ParticleTypes.LAVA, this.getRandomX(0.5), this.getY() + this.getBbHeight() * 0.6, this.getRandomZ(0.5), 0, 0, 0);
            }
        }
    }

    @Override
    protected Vec3 castModelPoint() {
        // the release point of this model's cast animation
        return new Vec3(-3.2, 27.1, 20.5);
    }
}
