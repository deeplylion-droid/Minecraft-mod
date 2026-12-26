package com.troll.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.troll.client.creature.CreatureVisual;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A creature player: the animal is drawn instead of his whole body, clothes and items; the name stays over it. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<S extends LivingEntityRenderState> {
    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void troll$creature(S state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        CreatureVisual v = state.getData(CreatureVisual.KEY);
        if (v != null) {
            if (!state.isInvisible) {
                v.submit(poseStack, collector, camera, state.lightCoords, state.outlineColor);
            }
            ((EntityRendererInvoker) this).troll$name(state, poseStack, collector, camera);
            ci.cancel();
        }
    }
}
