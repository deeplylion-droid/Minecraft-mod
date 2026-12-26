package com.ondate.client.mixin;

import com.ondate.client.abyss.AbyssClient;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** In the abyss the lamps of the house reach further on what swims around it: a monster comes out of the dark, whatever mod it is from. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
    private void ondate$lamps(Entity entity, float partial, CallbackInfoReturnable<Integer> cir) {
        int light = AbyssClient.lit(entity, partial, cir.getReturnValueI());
        if (light != cir.getReturnValueI()) {
            cir.setReturnValue(light);
        }
    }
}
