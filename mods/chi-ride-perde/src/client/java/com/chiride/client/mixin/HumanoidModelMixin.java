package com.chiride.client.mixin;

import com.chiride.client.render.ClownVisual;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The helmets grow with the giant heads (the armour is a model of its own). */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void chiride$helmet(HumanoidRenderState state, CallbackInfo ci) {
        if (state instanceof AvatarRenderState s && !((Object) this instanceof PlayerModel) && s.getData(ClownVisual.KEY) instanceof ClownVisual v && v.head > 0.0F) {
            HumanoidModel<?> m = (HumanoidModel<?>) (Object) this;
            float k = 1.0F + 1.25F * v.head;
            m.head.xScale = k;
            m.head.yScale = k;
            m.head.zScale = k;
        }
    }
}
