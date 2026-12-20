package com.tsunami.entity;

import com.tsunami.element.Element;
import com.tsunami.power.Gild;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Statua d'oro: a golden warrior come alive, with a spear and a round shield. Its spear gilds you (five times and
 * you are a statue yourself), it throws three gold coins, and its shield stops most of what comes from the front.
 */
public class GoldStatue extends ElementalMob {
    /** Shots that hit the shield from the front do this much. */
    public static final float SHIELD_SHARE = 0.35F;

    public GoldStatue(EntityType<? extends GoldStatue> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 50.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    public Element element() {
        return Element.ORO;
    }

    @Override
    protected int attackTicks() {
        return 16;
    }

    @Override
    protected int attackHit() {
        return 9;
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
        return 28;
    }

    @Override
    protected void onMelee(ServerLevel level, LivingEntity target) {
        Gild.add(level, target, this, 1, 60, 0.0F);
    }

    @Override
    protected void cast(ServerLevel level, LivingEntity target) {
        // three coins in a fan
        Vec3 from = this.castPoint();
        Vec3 aim = this.aimAt(target);
        Vec3 dir = aim.subtract(from);
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x).normalize();
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.4F;
        for (int i = -1; i <= 1; i++) {
            Vec3 to = aim.add(side.scale(i * 1.4));
            ElementBolt.shoot(level, this, Element.ORO, ElementBolt.COIN, from, to, 0.75F, dmg, 0.45F).life(60);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        Entity direct = source.getDirectEntity();
        if (direct != null && direct != source.getEntity() && !Gild.isStatue(this)) {
            // a shot from the front hits the round shield
            Vec3 to = direct.position().subtract(this.position());
            Vec3 fwd = Vec3.directionFromRotation(0.0F, this.yBodyRot);
            double flat = Math.sqrt(to.x * to.x + to.z * to.z);
            if (flat > 0.1 && (to.x * fwd.x + to.z * fwd.z) / flat > 0.5) {
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SHIELD_BLOCK.value(), this.getSoundSource(), 1.0F, 0.8F);
                amount *= SHIELD_SHARE;
            }
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    protected Vec3 castModelPoint() {
        // the right fist at the release of the cast, 0.6 s (from the model's manifest)
        return new Vec3(1.7, 23.2, 15.2);
    }
}
