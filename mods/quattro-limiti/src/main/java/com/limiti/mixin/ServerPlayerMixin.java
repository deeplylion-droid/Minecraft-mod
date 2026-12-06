package com.limiti.mixin;

import com.limiti.server.Speech;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    /** The mute can't write on signs (the sign stays blank). */
    @Inject(method = "openTextEdit", at = @At("HEAD"), cancellable = true)
    private void limiti$noSign(SignBlockEntity sign, SignTextSlot slot, CallbackInfo ci) {
        if (Speech.isMute((ServerPlayer) (Object) this)) {
            Speech.refuse((ServerPlayer) (Object) this);
            ci.cancel();
        }
    }
}
