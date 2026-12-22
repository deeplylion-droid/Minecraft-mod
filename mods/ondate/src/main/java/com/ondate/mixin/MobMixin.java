package com.ondate.mixin;

import com.ondate.ai.Horde;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The creatures of the waves do not burn in the sun and never despawn (not even in Peaceful). */
@Mixin(Mob.class)
abstract class MobMixin {
    @Inject(method = "isSunBurnTick", at = @At("HEAD"), cancellable = true)
    private void ondate$noSun(CallbackInfoReturnable<Boolean> cir) {
        if (Horde.isRaider((Mob) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "checkDespawn", at = @At("HEAD"), cancellable = true)
    private void ondate$stay(CallbackInfo ci) {
        if (Horde.isRaider((Mob) (Object) this)) {
            ci.cancel();
        }
    }
}
