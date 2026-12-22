package com.troll.client.mixin;

import com.troll.client.fx.GlitchFx;
import com.troll.client.render.TrollVisual;
import com.troll.client.render.TrollVisualHash;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The body when the glitch has it: floating players flail and kick, a hit throws the limbs out of place
 * for a second, a lagging player freezes half way, and the king in his glitch form twitches now and then.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void troll$pose(AvatarRenderState state, CallbackInfo ci) {
        TrollVisual v = state.getData(TrollVisual.KEY);
        if (v == null) {
            return;
        }
        PlayerModel m = (PlayerModel) (Object) this;
        float t = v.time;
        if (v.floating) {
            float a = t * 0.75F;
            m.rightArm.xRot = -2.5F + Mth.sin(a) * 0.55F;
            m.leftArm.xRot = -2.5F + Mth.sin(a + 2.2F) * 0.55F;
            m.rightArm.zRot = 0.55F + Mth.cos(a * 0.8F) * 0.35F;
            m.leftArm.zRot = -0.55F - Mth.cos(a * 0.8F + 1.0F) * 0.35F;
            m.rightLeg.xRot = Mth.sin(a * 1.1F) * 0.8F;
            m.leftLeg.xRot = Mth.sin(a * 1.1F + Mth.PI) * 0.8F;
            m.rightLeg.zRot = 0.12F;
            m.leftLeg.zRot = -0.12F;
        }
        if (v.split >= 0.0F) {
            // the limbs jump about, less and less
            float k = 1.0F - v.split / GlitchFx.SPLIT;
            long s = (long) (t / 1.5F);
            m.rightArm.xRot += (TrollVisualHash.of(s, v.id) - 0.5F) * 2.2F * k;
            m.leftArm.xRot += (TrollVisualHash.of(s, v.id + 1) - 0.5F) * 2.2F * k;
            m.rightLeg.xRot += (TrollVisualHash.of(s, v.id + 2) - 0.5F) * 0.9F * k;
            m.leftLeg.xRot += (TrollVisualHash.of(s, v.id + 3) - 0.5F) * 0.9F * k;
            m.head.zRot += (TrollVisualHash.of(s, v.id + 4) - 0.5F) * 0.7F * k;
            m.body.zRot += (TrollVisualHash.of(s, v.id + 5) - 0.5F) * 0.2F * k;
        } else if (v.form) {
            long s = (long) (t / 2.0F);
            if (TrollVisualHash.of(s / 2, v.id + 11) < 0.07F) {
                m.head.zRot += (TrollVisualHash.of(s, v.id) - 0.5F) * 1.1F;
                m.head.yRot += (TrollVisualHash.of(s, v.id + 1) - 0.5F) * 0.8F;
                m.rightArm.zRot += TrollVisualHash.of(s, v.id + 2) * 0.5F;
            }
        }
    }
}
