package com.naufraghi.client.mixin;

import com.naufraghi.client.anaconda.Swallowed;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever is inside an anaconda is not drawn (armour and held items included): only the lump shows. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDDF)Z", at = @At("HEAD"),
            cancellable = true)
    private void naufraghi$swallowed(Entity entity, Frustum culler, double x, double y, double z, float partial, CallbackInfoReturnable<Boolean> cir) {
        if (Swallowed.hidden(entity)) {
            cir.setReturnValue(false);
        }
    }
}
