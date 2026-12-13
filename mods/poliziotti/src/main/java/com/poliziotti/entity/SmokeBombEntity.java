package com.poliziotti.entity;

import com.poliziotti.item.ModItems;
import com.poliziotti.server.Gadgets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** A thrown smoke bomb: where it lands, a thick cloud that blinds whoever is inside. */
public class SmokeBombEntity extends ThrowableItemProjectile {
    public SmokeBombEntity(EntityType<? extends SmokeBombEntity> type, Level level) {
        super(type, level);
    }

    public SmokeBombEntity(Level level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.SMOKE_BOMB, owner, level, stack);
    }

    public SmokeBombEntity(Level level, double x, double y, double z, ItemStack stack) {
        super(ModEntities.SMOKE_BOMB, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.SMOKE_BOMB;
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            Gadgets.smokeCloud(level, hit.getLocation(), this.getOwner() instanceof LivingEntity l ? l : null);
            this.discard();
        }
    }
}
