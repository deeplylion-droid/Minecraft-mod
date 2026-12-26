package com.troll.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.troll.Troll;
import com.troll.client.ClientState;
import com.troll.client.creature.CreatureClient;
import com.troll.client.hud.ScreenFx;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The picture itself breaking (post effects) and jolting when a trick hits. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Unique
    private static final Identifier TROLL_GLITCH = Troll.id("glitch");
    @Unique
    private static final Identifier TROLL_LAG = Troll.id("lag");

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "update", at = @At("TAIL"))
    private void troll$postEffects(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (this.minecraft.player == null || this.minecraft.level == null) {
            return;
        }
        GameRenderer self = (GameRenderer) (Object) this;
        if (ClientState.status().lagging(ClientState.now())) {
            self.getRequestedPostEffects().add(TROLL_LAG);
        }
        if (ScreenFx.glitchOn()) {
            self.getRequestedPostEffects().add(TROLL_GLITCH);
        }
    }

    /** A creature has no hands to show in first person. */
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void troll$noHands(CallbackInfo ci) {
        if (CreatureClient.is()) {
            ci.cancel();
        }
    }

    @Inject(method = "bobHurt", at = @At("HEAD"))
    private void troll$shake(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
        float shake = ScreenFx.shake(cameraState.cameraEntityPartialTicks) * this.minecraft.options.screenEffectScale().get().floatValue();
        if (shake > 0.01F) {
            float t = ScreenFx.time(cameraState.cameraEntityPartialTicks);
            // short jerks, not a swaying boat: the picture jumps from place to place
            float step = (float) Math.floor(t * 1.5F);
            float a = Mth.frac(Mth.sin(step * 12.9898F) * 43758.547F) - 0.5F;
            float b = Mth.frac(Mth.sin(step * 78.233F) * 12543.123F) - 0.5F;
            poseStack.translate(a * 0.14F * shake, b * 0.10F * shake, 0.0F);
            poseStack.rotateDegrees(Axis.ZP, a * 3.0F * shake);
        }
    }
}
