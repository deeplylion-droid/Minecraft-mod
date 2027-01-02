package com.ascensore.client.mixin;

import com.ascensore.client.lift.ClientLift;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No name over the head of who is in the corridor: it could be him, or it could not. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void ascensore$noName(Avatar avatar, AvatarRenderState state, float partial, CallbackInfo ci) {
        if (state.z > 0.6 && ClientLift.here()) {
            state.nameTag = null;
            state.scoreText = null;
        }
    }
}
