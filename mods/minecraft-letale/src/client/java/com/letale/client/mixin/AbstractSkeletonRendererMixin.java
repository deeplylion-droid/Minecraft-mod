package com.letale.client.mixin;

import com.letale.item.ModItems;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.AbstractSkeletonRenderer;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A sniper skeleton holds its rifle to the shoulder, aimed where it looks (not the bone arms of a melee skeleton). */
@Mixin(AbstractSkeletonRenderer.class)
public abstract class AbstractSkeletonRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/skeleton/AbstractSkeleton;Lnet/minecraft/client/renderer/entity/state/SkeletonRenderState;F)V",
            at = @At("TAIL"))
    private void letale$rifle(AbstractSkeleton entity, SkeletonRenderState state, float partial, CallbackInfo ci) {
        if (entity.getMainHandItem().is(ModItems.SNIPER_RIFLE)) {
            state.isHoldingBow = true;
        }
    }

    @Inject(method = "getArmPose(Lnet/minecraft/world/entity/monster/skeleton/AbstractSkeleton;Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
            at = @At("RETURN"), cancellable = true)
    private void letale$aim(AbstractSkeleton mob, HumanoidArm arm, CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
        if (mob.getMainArm() == arm && mob.getMainHandItem().is(ModItems.SNIPER_RIFLE)) {
            cir.setReturnValue(HumanoidModel.ArmPose.CROSSBOW_HOLD);
        }
    }
}
