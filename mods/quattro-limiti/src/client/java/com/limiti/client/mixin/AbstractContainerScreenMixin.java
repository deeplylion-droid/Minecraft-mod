package com.limiti.client.mixin;

import com.limiti.client.Me;
import com.limiti.limit.Limit;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Shadow
    protected int leftPos;
    @Shadow
    protected int topPos;

    /** How far from the mouse a blind player "feels" the items, in GUI pixels. */
    private static final int LIMITI_TOUCH = 20;

    /** Blind: only the items under your fingers (near the mouse) are visible. */
    @Inject(method = "extractSlot", at = @At("HEAD"), cancellable = true)
    private void limiti$touch(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (Me.has(Limit.BLIND)) {
            int dx = this.leftPos + slot.x + 8 - mouseX;
            int dy = this.topPos + slot.y + 8 - mouseY;
            if (dx * dx + dy * dy > LIMITI_TOUCH * LIMITI_TOUCH) {
                ci.cancel();
            }
        }
    }

    /** Blind: no item names. */
    @Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
    private void limiti$noTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (Me.has(Limit.BLIND)) {
            ci.cancel();
        }
    }
}
