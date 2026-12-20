package com.tsunami.entity;

import com.tsunami.element.Element;
import net.minecraft.server.level.ServerLevel;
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

/**
 * Frammento glitch: a broken piece of the world shaped like a man, made of wrong pixels. It never stays where you
 * look: it jumps a few blocks in a flicker, its touch makes the world spin, and it throws glitch orbs that follow you.
 */
public class GlitchFragment extends ElementalMob {
    private int hop = 50;

    public GlitchFragment(EntityType<? extends GlitchFragment> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 28.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    public Element element() {
        return Element.GLITCH;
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
        return 10;
    }

    @Override
    public int deathTicks() {
        return 20;
    }

    @Override
    protected void onMelee(ServerLevel level, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
        if (this.random.nextInt(3) == 0) {
            ElementBolt.glitchHop(level, target, 3.0);
        }
    }

    @Override
    protected void cast(ServerLevel level, LivingEntity target) {
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.8F;
        ElementBolt.shoot(level, this, Element.GLITCH, ElementBolt.ORB, this.castPoint(), this.aimAt(target), 0.5F, dmg, this.isBig() ? 0.9F : 0.6F)
                .homing(target).life(120);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (--this.hop <= 0 && this.action() == NONE && !com.tsunami.power.Gild.isStatue(this)) {
            this.hop = 40 + this.random.nextInt(40);
            LivingEntity target = this.getTarget();
            if (target != null && this.distanceTo(target) > 3.0F) {
                // a flicker towards the prey, a bit to the side
                Vec3 to = target.position().subtract(this.position());
                double d = to.length();
                Vec3 step = to.scale(Math.min(4.0, d - 2.0) / d);
                Vec3 side = new Vec3(-to.z, 0.0, to.x).normalize().scale((this.random.nextDouble() - 0.5) * 4.0);
                Vec3 from = this.position();
                boolean blocked = com.tsunami.bunker.Bunker.onPlatform(level, from.x + step.x + side.x, from.z + step.z + side.z, 0.5);
                if (!blocked && this.randomTeleport(from.x + step.x + side.x, from.y + 1.0, from.z + step.z + side.z, false, state -> false)) {
                    com.tsunami.util.Fx.show(level, com.tsunami.util.Fx.GLITCH_PUFF, this, Element.GLITCH, from.x, from.y, from.z, this.getBbWidth(),
                            this.getBbHeight(), 0, 0.0F);
                    level.playSound(null, from.x, from.y, from.z, com.tsunami.ModSounds.GLITCH, this.getSoundSource(), 0.7F,
                            0.7F + this.random.nextFloat() * 0.8F);
                }
            } else if (target == null && this.random.nextInt(3) == 0) {
                ElementBolt.glitchHop(level, this, 2.0 + this.random.nextDouble() * 2.0);
            }
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected Vec3 castModelPoint() {
        // the point between the hands at the release of the cast, 0.5 s (from the model's manifest)
        return new Vec3(0.7, 16.1, 20.1);
    }
}
