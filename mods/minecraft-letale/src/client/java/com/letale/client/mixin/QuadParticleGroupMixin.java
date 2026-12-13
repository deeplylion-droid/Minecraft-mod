package com.letale.client.mixin;

import com.letale.client.particle.LetaleParticle;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla culls a particle when its centre leaves the screen. The puffs of the mushroom cloud and of
 * the gas are blocks wide: the cap would lose its edge at the top of the screen. Those are kept while
 * any part of them is in view.
 */
@Mixin(QuadParticleGroup.class)
public class QuadParticleGroupMixin {
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/culling/Frustum;pointInFrustum(DDD)Z"))
    private boolean letale$bigPuffs(Frustum frustum, double x, double y, double z, Operation<Boolean> original,
                                    @Local SingleQuadParticle particle) {
        if (particle instanceof LetaleParticle puff && puff.big()) {
            double r = puff.cullRadius();
            return frustum.isVisible(new AABB(x - r, y - r, z - r, x + r, y + r, z + r));
        }
        return original.call(frustum, x, y, z);
    }
}
