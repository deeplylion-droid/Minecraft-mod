package com.catena.client.mixin;

import com.catena.client.render.FirstPersonWrist;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your chained wrist in first person: the empty off hand, that vanilla leaves out, and the cuff on every bare arm. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {
    @Inject(method = "submitHandsWithItems", at = @At("TAIL"))
    private void catena$wrist(float partial, PoseStack poseStack, SubmitNodeCollector collector, PlayerRenderState player,
                              FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        FirstPersonWrist.draw((FirstPersonHandsInvoker) this, partial, poseStack, collector, player, state);
    }

    @Inject(method = "renderPlayerHand", at = @At("TAIL"))
    private void catena$cuff(PoseStack poseStack, SubmitNodeCollector collector, int light, HumanoidArm arm, PlayerRenderState player, CallbackInfo ci) {
        if (player.avatarRenderState != null) {
            FirstPersonWrist.cuff(poseStack, collector, light, arm, player.avatarRenderState);
        }
    }
}
