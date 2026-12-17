package com.prigioni.client.mixin;

import com.prigioni.client.skin.UniformSkins;
import com.prigioni.data.ModData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerModelType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prisoner players wear the striped uniform over their skin (UniformSkins); your own arm too, in first person. The
 * director's rifle is held with both hands at the shoulder, like a loaded crossbow (its model is made for that pose).
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "getArmPose(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
            at = @At("HEAD"), cancellable = true)
    private static void prigioni$rifle(Avatar avatar, net.minecraft.world.item.ItemStack stack, net.minecraft.world.InteractionHand hand,
            CallbackInfoReturnable<net.minecraft.client.model.HumanoidModel.ArmPose> cir) {
        if (!avatar.isSwinging() && stack.is(com.prigioni.item.ModItems.RIFLE)) {
            cir.setReturnValue(net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD);
        }
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void prigioni$uniform(Avatar entity, AvatarRenderState state, float partial, CallbackInfo ci) {
        if (ModData.role(entity).isPrisoner()) {
            state.skin = UniformSkins.dressed(state.skin);
        }
    }

    @ModifyVariable(method = "renderRightHand", at = @At("HEAD"), argsOnly = true)
    private Identifier prigioni$rightArm(Identifier skin) {
        return prigioni$arm(skin);
    }

    @ModifyVariable(method = "renderLeftHand", at = @At("HEAD"), argsOnly = true)
    private Identifier prigioni$leftArm(Identifier skin) {
        return prigioni$arm(skin);
    }

    private static Identifier prigioni$arm(Identifier skin) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ModData.role(mc.player).isPrisoner()) {
            return skin;
        }
        Identifier dressed = UniformSkins.texture(skin, mc.player.getSkin().model() == PlayerModelType.SLIM);
        return dressed != null ? dressed : skin;
    }
}
