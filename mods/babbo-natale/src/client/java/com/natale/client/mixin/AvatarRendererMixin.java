package com.natale.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.natale.client.costume.FirstPerson;
import com.natale.client.costume.Look;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Santa and the elves: what their drawing needs (Look) and their costume arm in first person. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void natale$extract(Avatar entity, AvatarRenderState state, float partial, CallbackInfo ci) {
        Look.extract(entity, state);
    }

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void natale$hand(PoseStack poseStack, SubmitNodeCollector collector, int light, Identifier skin, ModelPart arm, boolean sleeve,
                             CallbackInfo ci) {
        if (FirstPerson.hand((AvatarRenderer<?>) (Object) this, poseStack, collector, light, skin, arm)) {
            ci.cancel();
        }
    }
}
