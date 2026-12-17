package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * A fake copy of the Error: it looks the same (no boss bar), walks at you and hits hard, but bursts into pixels at
 * the first blow, and it is gone by itself after {@link #LIFE} ticks.
 */
public class ErrorClone extends ElementalMob {
    public static final int LIFE = 240;

    public ErrorClone(EntityType<? extends ErrorClone> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    public Element element() {
        return Element.GLITCH;
    }

    @Override
    protected int attackTicks() {
        return 24;
    }

    @Override
    protected int attackHit() {
        return 12;
    }

    @Override
    protected int castTicks() {
        return 10;
    }

    @Override
    protected int castRelease() {
        return 5;
    }

    @Override
    public int deathTicks() {
        return 2;
    }

    @Override
    protected float castMax() {
        // it never casts
        return 0.0F;
    }

    @Override
    protected float reach() {
        return 4.4F;
    }

    @Override
    protected void cast(ServerLevel level, LivingEntity target) {
    }

    @Override
    protected int essence() {
        return 0;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.tickCount > LIFE) {
            this.vanish(level);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof net.minecraft.world.entity.player.Player || source.getEntity() instanceof Turret) {
            // one blow and it is gone
            this.vanish(level);
            return true;
        }
        return super.hurtServer(level, source, amount);
    }

    /** It bursts into pixels. */
    public void vanish(ServerLevel level) {
        if (this.isRemoved()) {
            return;
        }
        Fx.show(level, Fx.GLITCH_PUFF, this, Element.GLITCH, this.getX(), this.getY(), this.getZ(), this.getBbWidth(), this.getBbHeight(), 0, 1.0F);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.GLITCH, SoundSource.HOSTILE, 2.0F, 1.4F);
        this.discard();
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }
}
