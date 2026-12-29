package com.elementi.mixin;

import com.elementi.rule.DragonFart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhaseManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With gas in the match the dragon does not land by itself. */
@Mixin(EnderDragonPhaseManager.class)
abstract class EnderDragonPhaseManagerMixin {
    @Shadow
    @Final
    private EnderDragon dragon;

    @Inject(method = "setPhase", at = @At("HEAD"), cancellable = true)
    private void elementi$onlyForGas(EnderDragonPhase<?> target, CallbackInfo ci) {
        if (target == EnderDragonPhase.LANDING_APPROACH && !DragonFart.mayLand(this.dragon)) {
            ci.cancel();
        }
    }
}
