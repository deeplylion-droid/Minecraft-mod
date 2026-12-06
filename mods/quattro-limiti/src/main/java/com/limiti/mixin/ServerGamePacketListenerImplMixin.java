package com.limiti.mixin;

import com.limiti.server.Speech;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    /** The mute can't write books... */
    @Inject(method = "handleEditBook", at = @At("HEAD"), cancellable = true)
    private void limiti$noBook(ServerboundEditBookPacket packet, CallbackInfo ci) {
        if (Speech.isMute(this.player)) {
            ci.cancel();
        }
    }

    /** ...nor signs. */
    @Inject(method = "handleSignUpdate", at = @At("HEAD"), cancellable = true)
    private void limiti$noSign(ServerboundSignUpdatePacket packet, CallbackInfo ci) {
        if (Speech.isMute(this.player)) {
            ci.cancel();
        }
    }
}
