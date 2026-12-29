package com.elementi.client.mixin;

import com.elementi.client.ClientGame;
import com.elementi.client.render.ElementLayers;
import com.elementi.element.Element;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** One's own arm in first person is an element's too. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {
    @Inject(method = "renderPlayerHand", at = @At("TAIL"))
    private void elementi$arm(PoseStack poseStack, SubmitNodeCollector collector, int light, HumanoidArm arm, PlayerRenderState player, CallbackInfo ci) {
        Element e = ClientGame.mine();
        Minecraft mc = Minecraft.getInstance();
        if (e != null && player.avatarRenderState != null && mc.player != null) {
            ElementLayers.firstPerson(poseStack, collector, light, arm, player.avatarRenderState, e, mc.player.tickCount + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        }
    }
}
