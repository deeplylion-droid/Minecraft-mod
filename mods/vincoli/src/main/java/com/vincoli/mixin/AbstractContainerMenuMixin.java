package com.vincoli.mixin;

import com.vincoli.rule.Gates;
import com.vincoli.rule.Rules;
import com.vincoli.vincolo.Action;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What comes out of a crafting grid (also the small one of the inventory) is only for who can craft. */
@Mixin(AbstractContainerMenu.class)
abstract class AbstractContainerMenuMixin {
    @Shadow
    @Final
    public NonNullList<Slot> slots;

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void vincoli$mayCraft(int slotIndex, int buttonNum, ContainerInput input, Player player, CallbackInfo ci) {
        if (slotIndex >= 0 && slotIndex < this.slots.size() && this.slots.get(slotIndex) instanceof ResultSlot result && result.hasItem()
                && !Rules.can(player, Action.FABBRICARE)) {
            Gates.cannot(player, Action.FABBRICARE.ordinal());
            ci.cancel();
        }
    }
}
