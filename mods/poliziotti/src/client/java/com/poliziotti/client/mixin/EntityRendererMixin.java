package com.poliziotti.client.mixin;

import com.poliziotti.client.fx.ScanGlow;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The scanner's outlines: crooks red, suspects yellow, through the walls. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V",
            at = @At("TAIL"))
    private void poliziotti$glow(Entity entity, EntityRenderState state, float partial, CallbackInfo ci) {
        int c = ScanGlow.color(entity.getId());
        if (c != 0) {
            state.outlineColor = c;
        }
    }
}
