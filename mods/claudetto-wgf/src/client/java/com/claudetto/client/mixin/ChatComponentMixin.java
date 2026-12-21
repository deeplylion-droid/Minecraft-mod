package com.claudetto.client.mixin;

import com.claudetto.config.Secrets;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A line with an API key (for example /claudetto chiave claude ...) is not kept among the lines the arrow keys bring
 * back, nor in command_history.txt: in a live, pressing the up arrow in the chat must not show it.
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    @Inject(method = "addRecentChat", at = @At("HEAD"), cancellable = true)
    private void claudetto$forgetKeys(String message, CallbackInfo ci) {
        if (Secrets.looksSecret(message)) ci.cancel();
    }
}
