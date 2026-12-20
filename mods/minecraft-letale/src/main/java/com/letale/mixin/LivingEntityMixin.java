package com.letale.mixin;

import com.letale.effect.ModEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While a player bleeds, nothing heals them: the wound must be closed first. And the landings, for the hemorrhoids. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void letale$noHealWhileBleeding(float amount, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof Player && self.hasEffect(ModEffects.BLEEDING)) {
            ci.cancel();
        }
    }

    @Inject(method = "causeFallDamage", at = @At("HEAD"))
    private void letale$landing(double fallDistance, float damageModifier, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer p && damageModifier > 0.0F) {
            com.letale.illness.Piles.landed(p, fallDistance);
        }
    }
}
