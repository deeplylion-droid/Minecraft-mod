package com.elementi.mixin;

import com.elementi.rule.Exclusives;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only air breaks the crystals of the End (with an arrow too). */
@Mixin(EndCrystal.class)
abstract class EndCrystalMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void elementi$onlyAir(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        if (!Exclusives.crystal(level, source)) {
            cir.setReturnValue(false);
        }
    }
}
