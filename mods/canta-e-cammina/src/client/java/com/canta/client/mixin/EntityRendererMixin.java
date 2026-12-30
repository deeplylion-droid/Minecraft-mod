package com.canta.client.mixin;

import com.canta.client.render.Spotlight;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Under the spotlight the singer is lit also at night. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
    private void canta$spotlight(Entity entity, float partial, CallbackInfoReturnable<Integer> cir) {
        int light = Spotlight.light(entity, cir.getReturnValueI());
        if (light != cir.getReturnValueI()) {
            cir.setReturnValue(light);
        }
    }
}
