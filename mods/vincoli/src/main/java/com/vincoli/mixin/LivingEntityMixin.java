package com.vincoli.mixin;

import com.vincoli.rule.Rules;
import com.vincoli.vincolo.Vincolo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Who is in his underwear cannot put any armour on. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Inject(method = "canUseSlot", at = @At("HEAD"), cancellable = true)
    private void vincoli$undies(EquipmentSlot slot, CallbackInfoReturnable<Boolean> cir) {
        if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && (Object) this instanceof Player p && Rules.has(p, Vincolo.IN_MUTANDE)) {
            cir.setReturnValue(false);
        }
    }
}
