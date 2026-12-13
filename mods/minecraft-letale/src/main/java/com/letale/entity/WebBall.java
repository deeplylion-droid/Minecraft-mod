package com.letale.entity;

import com.letale.effect.ModEffects;
import com.letale.item.ModItems;
import com.letale.util.Fx;
import com.letale.util.TempBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A ball of web spat by a spider (or thrown by a player): whoever it hits is stuck in a cobweb for a few seconds. */
public class WebBall extends ThrowableItemProjectile {
    /** How long the cobweb stays. */
    public static final int WEB_TICKS = 140;

    public WebBall(EntityType<? extends WebBall> type, Level level) {
        super(type, level);
    }

    public WebBall(Level level, double x, double y, double z, ItemStack stack) {
        super(ModEntities.WEB_BALL, x, y, z, level, stack);
    }

    public WebBall(ServerLevel level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.WEB_BALL, owner, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.WEB_BALL;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.02;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (hit.getEntity() instanceof LivingEntity target && !(target instanceof Spider) && this.level() instanceof ServerLevel level) {
            target.addEffect(ModEffects.quiet(MobEffects.SLOWNESS, 60, 3));
            TempBlocks.web(level, target.blockPosition(), WEB_TICKS);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (this.level() instanceof ServerLevel level) {
            BlockPos at = hit.getBlockPos().relative(hit.getDirection());
            TempBlocks.web(level, at, WEB_TICKS);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.HOSTILE, 0.8F, 0.6F);
            Fx.send(level, Fx.WEB, this, hit.getLocation(), 0.0F, 48.0);
            this.discard();
        }
    }
}
