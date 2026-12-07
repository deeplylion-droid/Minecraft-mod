package com.natale.client.mixin;

import com.natale.client.costume.Look;
import com.natale.client.costume.Rig;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Santa's and the elves' body language (Rig), and their own body, arms and legs hidden under the
 * costume. The model is shared by every player and this runs again right before each one is drawn.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("HEAD"))
    private void natale$limitHead(AvatarRenderState state, CallbackInfo ci) {
        Look look = Look.of(state);
        if (look != null) {
            look.realPitch = Rig.clampPitch(state, look.role);
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void natale$pose(AvatarRenderState state, CallbackInfo ci) {
        Look look = Look.of(state);
        if (look == null) {
            return;
        }
        PlayerModel m = (PlayerModel) (Object) this;
        Rig.adjust(m, state, look.role);
        Rig.restorePitch(state, look.realPitch);
        m.body.visible = false;
        m.rightArm.visible = false;
        m.leftArm.visible = false;
        m.rightLeg.visible = false;
        m.leftLeg.visible = false;
        if (look.role.isSanta()) {
            // the hat's fur band sits where the skin's hat layer would be
            m.hat.visible = false;
        }
    }
}
