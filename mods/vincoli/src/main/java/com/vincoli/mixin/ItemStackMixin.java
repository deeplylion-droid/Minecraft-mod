package com.vincoli.mixin;

import com.vincoli.rule.Gates;
import com.vincoli.vincolo.Action;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Things crafted, counted for the final panel. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @Inject(method = "onCraftedBy", at = @At("TAIL"))
    private void vincoli$crafted(Player player, int count, CallbackInfo ci) {
        Gates.work(player, Action.FABBRICARE, count);
    }
}
