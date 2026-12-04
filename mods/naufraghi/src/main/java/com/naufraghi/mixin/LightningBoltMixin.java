package com.naufraghi.mixin;

import com.naufraghi.server.Storm;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The lightning of the tropical storm does not set the island on fire (the camp is made of wood and leaves). */
@Mixin(LightningBolt.class)
public abstract class LightningBoltMixin {
    @Inject(method = "spawnFire", at = @At("HEAD"), cancellable = true)
    private void naufraghi$noStormFires(int additionalSources, CallbackInfo ci) {
        if (((Entity) (Object) this).level() instanceof ServerLevel level && Storm.raging(level)) {
            ci.cancel();
        }
    }
}
