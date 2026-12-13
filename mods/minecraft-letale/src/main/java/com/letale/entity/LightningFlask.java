package com.letale.entity;

import com.letale.item.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** A witch's bottle of lightning: where it breaks, a real bolt strikes. */
public class LightningFlask extends ThrowableItemProjectile {
    public LightningFlask(EntityType<? extends LightningFlask> type, Level level) {
        super(type, level);
    }

    public LightningFlask(ServerLevel level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.LIGHTNING_FLASK, owner, level, stack);
    }

    public LightningFlask(Level level, double x, double y, double z, ItemStack stack) {
        super(ModEntities.LIGHTNING_FLASK, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.LIGHTNING_FLASK;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.05;
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SPLASH_POTION_BREAK, SoundSource.HOSTILE, 1.0F, 0.7F);
            LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt != null) {
                bolt.snapTo(hit.getLocation());
                level.addFreshEntity(bolt);
            }
            this.discard();
        }
    }
}
