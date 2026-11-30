package com.naufraghi.client.mixin;

import com.naufraghi.client.sun.BurntSkins;
import com.naufraghi.data.ModData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sunburnt players are drawn with a reddened copy of their skin; your own arm too, in first person. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void naufraghi$sunburn(Avatar entity, AvatarRenderState state, float partial, CallbackInfo ci) {
        int stage = ModData.sunburn(entity).stage();
        if (stage > 0) {
            state.skin = BurntSkins.burnt(state.skin, stage);
        }
    }

    @ModifyVariable(method = "renderRightHand", at = @At("HEAD"), argsOnly = true)
    private Identifier naufraghi$rightArm(Identifier skin) {
        return naufraghi$arm(skin);
    }

    @ModifyVariable(method = "renderLeftHand", at = @At("HEAD"), argsOnly = true)
    private Identifier naufraghi$leftArm(Identifier skin) {
        return naufraghi$arm(skin);
    }

    private static Identifier naufraghi$arm(Identifier skin) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return skin;
        }
        int stage = ModData.sunburn(mc.player).stage();
        if (stage <= 0) {
            return skin;
        }
        Identifier burnt = BurntSkins.texture(skin, stage);
        return burnt != null ? burnt : skin;
    }
}
