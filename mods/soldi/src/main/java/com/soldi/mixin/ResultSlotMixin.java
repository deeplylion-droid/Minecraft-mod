package com.soldi.mixin;

import com.soldi.economy.Expenses;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Something was taken from the crafting grid (with shift+click this runs once per recipe). */
@Mixin(ResultSlot.class)
abstract class ResultSlotMixin {
    @Shadow
    @Final
    private Player player;

    @Inject(method = "checkTakeAchievements", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;onCraftedBy(Lnet/minecraft/world/entity/player/Player;I)V"))
    private void soldi$crafted(ItemStack carried, CallbackInfo ci) {
        if (this.player instanceof ServerPlayer p && !carried.isEmpty()) {
            Expenses.crafted(p, carried);
        }
    }
}
