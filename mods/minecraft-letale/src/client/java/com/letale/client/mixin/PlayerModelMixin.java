package com.letale.client.mixin;

import com.letale.client.pose.Poses;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lying at the wake up, limp when dead, limping on a broken leg: after vanilla's pose. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void letale$pose(AvatarRenderState state, CallbackInfo ci) {
        Poses.apply((PlayerModel) (Object) this, state);
        Poses.illness((PlayerModel) (Object) this, state);
    }
}
