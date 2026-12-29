package com.elementi.mixin;

import com.elementi.rule.Exclusives;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;

/** Remembers whose hand lights this fire (a portal is only for fire). */
@Mixin(FireChargeItem.class)
abstract class FireChargeItemMixin {
    @WrapMethod(method = "useOn")
    private InteractionResult elementi$whoLights(UseOnContext context, Operation<InteractionResult> original) {
        if (context.getLevel().isClientSide()) {
            return original.call(context);
        }
        return Exclusives.by(context.getPlayer(), () -> original.call(context));
    }
}
