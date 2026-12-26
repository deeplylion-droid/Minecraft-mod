package com.soldi.client.mixin;

import com.soldi.client.NameTags;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The balance next to the name in the player list too. */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void soldi$balance(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(NameTags.withBalance(cir.getReturnValue(), info.getProfile().id()));
    }
}
