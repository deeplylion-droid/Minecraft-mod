package com.natale.entity;

import com.natale.ModDamage;
import com.natale.sound.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The snowball gun's ammunition: hard snow. 2 damage to creatures (1 to players, 4 to blazes), a little slow and cold. */
public class HardSnowball extends ThrowableItemProjectile {
    public HardSnowball(EntityType<? extends HardSnowball> type, Level level) {
        super(type, level);
    }

    public HardSnowball(Level level, LivingEntity owner) {
        super(ModEntities.HARD_SNOWBALL, owner, level, new ItemStack(Items.SNOWBALL));
    }

    @Override
    protected Item getDefaultItem() {
        return Items.SNOWBALL;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.02;
    }

    @Override
    public void handleEntityEvent(@EntityEvent.Value byte id) {
        if (id == 3) {
            for (int i = 0; i < 6; i++) {
                this.level().addParticle(ParticleTypes.ITEM_SNOWBALL, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
            }
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        Entity e = hit.getEntity();
        float damage = e instanceof Blaze ? 4.0F : e instanceof Player ? 1.0F : 2.0F;
        if (e.hurtServer(level, level.damageSources().source(ModDamage.SNOWBALL, this, this.getOwner()), damage) && e instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0), this.getOwner());
            living.setTicksFrozen(Math.min(living.getTicksRequiredToFreeze(), living.getTicksFrozen() + 25));
            Vec3 push = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(0.18);
            living.push(push.x, 0.05, push.z);
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.SNOW_HIT, SoundSource.PLAYERS, 0.6F, 0.9F + level.getRandom().nextFloat() * 0.3F);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!this.level().isClientSide()) {
            this.level().broadcastEntityEvent(this, (byte) 3);
            this.discard();
        }
    }
}
