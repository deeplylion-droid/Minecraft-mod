package com.elementi.mixin;

import com.elementi.rule.Bodies;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityMixin {
    /** A real lightning recharges thunder. */
    @Inject(method = "thunderHit", at = @At("HEAD"), cancellable = true)
    private void elementi$struck(ServerLevel level, LightningBolt bolt, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer p && Bodies.struck(p)) {
            ci.cancel();
        }
    }
}
