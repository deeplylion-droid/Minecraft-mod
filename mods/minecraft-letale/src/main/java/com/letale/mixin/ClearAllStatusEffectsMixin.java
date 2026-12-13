package com.letale.mixin;

import com.letale.effect.ModEffects;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Milk does not take away the wounds, the radiation nor the zombie infection. */
@Mixin(ClearAllStatusEffectsConsumeEffect.class)
public abstract class ClearAllStatusEffectsMixin {
    @WrapOperation(method = "apply", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;removeAllEffects()Z"))
    private boolean letale$keepWounds(LivingEntity user, Operation<Boolean> original) {
        List<MobEffectInstance> keep = ModEffects.stubborn(user);
        boolean removed = original.call(user);
        for (MobEffectInstance e : keep) {
            user.addEffect(e);
        }
        return removed;
    }
}
