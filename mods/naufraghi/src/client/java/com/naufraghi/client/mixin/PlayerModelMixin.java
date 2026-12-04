package com.naufraghi.client.mixin;

import com.naufraghi.client.pose.Poses;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The limbs of who slipped, lies in a hammock, comes round on the sand or has a hand in a clam, after vanilla's pose. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void naufraghi$pose(AvatarRenderState state, CallbackInfo ci) {
        Poses.apply((PlayerModel) (Object) this, state);
    }
}
