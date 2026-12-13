package com.letale.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.projectile.hurtingprojectile.Fireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A blaze's fireballs burst where they hit (no holes in the ground, but they hurt round about). */
@Mixin(SmallFireball.class)
public abstract class SmallFireballMixin extends Fireball {
    protected SmallFireballMixin(EntityType<? extends Fireball> type, Level level) {
        super(type, level);
    }

    @Inject(method = "onHit", at = @At("HEAD"))
    private void letale$burst(HitResult hit, CallbackInfo ci) {
        if (this.level() instanceof ServerLevel level && this.getOwner() instanceof Blaze) {
            level.explode(this, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, 1.4F, false, Level.ExplosionInteraction.NONE);
        }
    }
}
