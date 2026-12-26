package com.soldi.mixin;

import com.soldi.economy.Expenses;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Something was eaten: it goes on the bill. */
@Mixin(Consumable.class)
abstract class ConsumableMixin {
    @Inject(method = "onConsume", at = @At("HEAD"))
    private void soldi$ate(Level level, LivingEntity user, ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
        if (user instanceof ServerPlayer player && stack.has(DataComponents.FOOD)) {
            Expenses.ate(player, stack);
        }
    }
}
