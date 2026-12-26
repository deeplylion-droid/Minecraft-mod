package com.soldi.mixin;

import com.soldi.economy.Expenses;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The smithing table is crafting too. */
@Mixin(SmithingMenu.class)
abstract class SmithingMenuMixin {
    @Inject(method = "onTake", at = @At("HEAD"))
    private void soldi$forged(Player player, ItemStack carried, CallbackInfo ci) {
        if (player instanceof ServerPlayer p && !carried.isEmpty()) {
            Expenses.crafted(p, carried);
        }
    }
}
