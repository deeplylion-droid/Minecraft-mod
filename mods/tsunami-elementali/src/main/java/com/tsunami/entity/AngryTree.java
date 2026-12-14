package com.tsunami.entity;

import com.tsunami.element.Element;
import com.tsunami.power.Zones;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Albero furioso: a walking tree; a two-armed slam that throws up and roots that come out under the target. Fire hurts it twice. */
public class AngryTree extends ElementalMob {
    public AngryTree(EntityType<? extends AngryTree> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 55.0)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    public Element element() {
        return Element.NATURA;
    }

    @Override
    protected int attackTicks() {
        return 20;
    }

    @Override
    protected int attackHit() {
        return 11;
    }

    @Override
    protected int castTicks() {
        return 22;
    }

    @Override
    protected int castRelease() {
        return 13;
    }

    @Override
    public int deathTicks() {
        return 32;
    }

    @Override
    protected float castMin() {
        return 3.0F;
    }

    @Override
    protected float castMax() {
        return 14.0F;
    }

    @Override
    protected void onMelee(ServerLevel level, LivingEntity target) {
        target.push(0.0, 0.6, 0.0);
        target.needsSync = true;
    }

    @Override
    protected void cast(ServerLevel level, LivingEntity target) {
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.7F;
        Zones.add(Zones.Kind.ROOTS, level, this, Element.NATURA, target.position(), this.isBig() ? 3.4F : 2.4F, 12, 50, dmg);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return super.hurtServer(level, source, source.is(DamageTypeTags.IS_FIRE) ? amount * 2.0F : amount);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(30) == 0) {
            this.level().addParticle(ParticleTypes.CHERRY_LEAVES, this.getRandomX(0.8), this.getY() + this.getBbHeight() * 0.9, this.getRandomZ(0.8), 0, 0, 0);
        }
    }
}
