package com.vincoli.client.mixin;

import com.vincoli.client.NameTags;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The symbols next to the name in the player list too. */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void vincoli$list(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(NameTags.inList(cir.getReturnValue(), info.getProfile().id()));
    }
}
