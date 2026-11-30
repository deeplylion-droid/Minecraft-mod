package com.naufraghi.mixin;

import com.naufraghi.entity.Anaconda;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Inside an anaconda nothing heals you: with a full stomach the natural regeneration (half a heart every
 * half second) would undo the digestion, and the snake could never finish its meal.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void naufraghi$noHealingInside(float amount, CallbackInfo ci) {
        if (Anaconda.holding((LivingEntity) (Object) this)) {
            ci.cancel();
        }
    }
}
