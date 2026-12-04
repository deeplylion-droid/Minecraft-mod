package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.block.ModBlocks;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A coconut thrown by an angry monkey: a bonk on the head more than a wound. */
public class ThrownCoconut extends ThrowableItemProjectile {
    /** Damage to players and to everything else. */
    public static final float PLAYER_DAMAGE = 1.0F;
    public static final float MOB_DAMAGE = 3.0F;

    public ThrownCoconut(EntityType<? extends ThrownCoconut> type, Level level) {
        super(type, level);
    }

    public ThrownCoconut(Level level, LivingEntity owner) {
        super(ModEntities.THROWN_COCONUT, owner, level, new ItemStack(ModBlocks.COCONUT));
    }

    @Override
    protected Item getDefaultItem() {
        return ModBlocks.COCONUT.asItem();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof Monkey);
    }

    @Override
    public void handleEntityEvent(@EntityEvent.Value byte id) {
        if (id == 3) {
            ItemStack stack = this.getItem();
            if (stack.isEmpty()) {
                return;
            }
            ItemParticleOption bits = new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack));
            for (int i = 0; i < 12; i++) {
                this.level().addParticle(bits, this.getX(), this.getY(), this.getZ(), (this.random.nextFloat() - 0.5) * 0.3, this.random.nextFloat() * 0.25,
                        (this.random.nextFloat() - 0.5) * 0.3);
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (this.level() instanceof ServerLevel level) {
            Entity target = hit.getEntity();
            Entity owner = this.getOwner();
            DamageSource source = this.damageSources().source(ModDamage.MONKEY, this, owner == null ? this : owner);
            float damage = target instanceof Player ? PLAYER_DAMAGE : MOB_DAMAGE;
            if (target.hurtServer(level, source, damage) && target instanceof LivingEntity living) {
                Vec3 v = this.getDeltaMovement();
                living.knockback(0.3, -v.x, -v.z, source, damage);
            }
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.COCONUT_BONK, SoundSource.NEUTRAL, 1.2F,
                    0.9F + this.random.nextFloat() * 0.2F);
            if (this.random.nextInt(3) == 0) {
                // this one did not break: it rolls away, yours to keep
                ItemEntity item = new ItemEntity(level, this.getX(), this.getY(), this.getZ(), new ItemStack(ModBlocks.COCONUT));
                item.setDefaultPickUpDelay();
                level.addFreshEntity(item);
            } else {
                level.broadcastEntityEvent(this, (byte) 3);
            }
            this.discard();
        }
    }
}
