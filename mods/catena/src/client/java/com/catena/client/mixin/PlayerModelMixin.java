package com.catena.client.mixin;

import com.catena.client.render.ChainVisual;
import com.catena.client.render.Poses;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The body follows the chain. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void catena$pose(AvatarRenderState state, CallbackInfo ci) {
        ChainVisual v = state.getData(ChainVisual.KEY);
        if (v != null) {
            Poses.apply((PlayerModel) (Object) this, state, v);
        }
    }
}
