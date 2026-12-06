package com.limiti.mixin;

import com.limiti.server.Speech;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    protected AnvilMenuMixin(MenuType<?> type, int containerId, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
        super(type, containerId, inventory, access, slots);
    }

    /** The mute can't give names at the anvil (on both sides: the client doesn't even send it). */
    @Inject(method = "setItemName", at = @At("HEAD"), cancellable = true)
    private void limiti$noName(String name, CallbackInfoReturnable<Boolean> cir) {
        if (Speech.isMute(this.player) && name != null && !name.isEmpty()) {
            cir.setReturnValue(false);
        }
    }
}
