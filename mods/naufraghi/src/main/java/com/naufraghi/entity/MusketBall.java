package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A lead ball from a flintlock (a pirate's or yours): fast, nearly straight, a puff of smoke behind it. */
public class MusketBall extends ThrowableItemProjectile {
    private float damage = 6.0F;

    public MusketBall(EntityType<? extends MusketBall> type, Level level) {
        super(type, level);
    }

    public MusketBall(Level level, LivingEntity owner, float damage) {
        super(ModEntities.MUSKET_BALL, owner, level, new ItemStack(ModItems.MUSKET_BALL));
        this.damage = damage;
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.MUSKET_BALL;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.006;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.tickCount > 1) {
            this.level().addParticle(ParticleTypes.SMOKE, this.xOld, this.yOld, this.zOld, 0.0, 0.0, 0.0);
        }
        if (this.tickCount > 60 && !this.level().isClientSide()) {
            this.discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        // the pirates do not shoot each other
        Entity owner = this.getOwner();
        return super.canHitEntity(entity) && !(owner instanceof Pirate && entity instanceof Pirate);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (this.level() instanceof ServerLevel level) {
            Entity target = hit.getEntity();
            Entity owner = this.getOwner();
            DamageSource source = this.damageSources().source(ModDamage.MUSKET, this, owner == null ? this : owner);
            if (target.hurtServer(level, source, this.damage) && target instanceof LivingEntity living) {
                Vec3 v = this.getDeltaMovement();
                living.knockback(0.25, -v.x, -v.z, source, this.damage);
            }
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level) {
            if (hit.getType() == HitResult.Type.BLOCK) {
                level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(), 6, 0.05, 0.05, 0.05, 0.2);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.MUSKET_RICOCHET, SoundSource.NEUTRAL, 0.8F,
                        0.9F + this.random.nextFloat() * 0.3F);
            }
            this.discard();
        }
    }
}
