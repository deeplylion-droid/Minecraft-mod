package com.catena.entity;

import com.catena.ModSounds;
import com.catena.item.ModItems;
import com.catena.net.Fx;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A poop in flight, thrown like a snowball: it does not hurt, it dirties. */
public class PoopProjectile extends ThrowableItemProjectile {
    public PoopProjectile(EntityType<? extends PoopProjectile> type, Level level) {
        super(type, level);
    }

    public PoopProjectile(Level level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.POOP, owner, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.POOP;
    }

    @Override
    public void handleEntityEvent(@EntityEvent.Value byte id) {
        if (id == 3) {
            ItemStack item = this.getItem();
            ItemParticleOption bits = new ItemParticleOption(ParticleTypes.ITEM,
                    ItemStackTemplate.fromNonEmptyStack(item.isEmpty() ? new ItemStack(ModItems.POOP) : item));
            for (int i = 0; i < 14; i++) {
                this.level().addParticle(bits, this.getX(), this.getY(), this.getZ(), (this.random.nextDouble() - 0.5) * 0.25, this.random.nextDouble() * 0.2,
                        (this.random.nextDouble() - 0.5) * 0.25);
            }
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        Entity e = hit.getEntity();
        if (!(this.level() instanceof ServerLevel) || !(e instanceof LivingEntity living)) {
            return;
        }
        living.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, false, false, true));
        if (living instanceof ServerPlayer p) {
            Entity by = this.getOwner();
            Fx.to(p, Fx.SPLAT, 0, 0, by instanceof ServerPlayer q && q != p ? q.getGameProfile().name() : "");
        }
        e.push(this.getDeltaMovement().x * 0.25, 0.1, this.getDeltaMovement().z * 0.25);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.PLOP, SoundSource.NEUTRAL, 0.9F, 0.9F + this.random.nextFloat() * 0.2F);
            level.broadcastEntityEvent(this, (byte) 3);
            this.discard();
        }
    }
}
