package com.naufraghi.mixin;

import com.naufraghi.entity.Anaconda;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A player hitting a piece of the anaconda sends that piece's id: find it (the dragon's parts are found the same way). */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "getEntityOrPart(I)Lnet/minecraft/world/entity/Entity;", at = @At("RETURN"), cancellable = true)
    private void naufraghi$part(int id, CallbackInfoReturnable<Entity> cir) {
        if (cir.getReturnValue() != null) {
            return;
        }
        ServerLevel self = (ServerLevel) (Object) this;
        for (Anaconda a : Anaconda.SERVER) {
            int k = id - a.getId() - 1;
            if (a.level() == self && k >= 0 && k < Anaconda.PARTS) {
                cir.setReturnValue(a.parts[k]);
                return;
            }
        }
    }
}
