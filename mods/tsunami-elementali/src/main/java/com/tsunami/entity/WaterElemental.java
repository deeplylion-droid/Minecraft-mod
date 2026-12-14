package com.tsunami.entity;

import com.tsunami.element.Element;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Elementale d'acqua: a body of living water; it punches and throws a burst of water bolts that push away. */
public class WaterElemental extends ElementalMob {
    public WaterElemental(EntityType<? extends WaterElemental> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    public Element element() {
        return Element.ACQUA;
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
        return 16;
    }

    @Override
    protected int castRelease() {
        return 9;
    }

    @Override
    public int deathTicks() {
        return 24;
    }

    @Override
    protected void cast(ServerLevel level, LivingEntity target) {
        Vec3 from = this.castPoint();
        Vec3 to = this.aimAt(target);
        Vec3 dir = to.subtract(from);
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x).normalize();
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.75F;
        for (int i = -1; i <= 1; i++) {
            Vec3 aim = to.add(side.scale(i * 1.4));
            ElementBolt.shoot(level, this, Element.ACQUA, ElementBolt.BOLT, from, aim, 0.95F, dmg, this.isBig() ? 0.7F : 0.45F);
        }
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(4) == 0) {
            this.level().addParticle(ParticleTypes.DRIPPING_WATER, this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0, 0, 0);
        }
    }

    @Override
    protected Vec3 castModelPoint() {
        // the release point of this model's cast animation
        return new Vec3(0.0, 18.9, 14.5);
    }
}
