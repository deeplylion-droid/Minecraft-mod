package com.vincoli.mixin;

import com.vincoli.rule.Ties;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hanging from a friend's rope is not flying: no "Flying is not enabled" kick. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    @Shadow
    private int aboveGroundTickCount;

    @Inject(method = "getMaximumFlyingTicks", at = @At("RETURN"), cancellable = true)
    private void vincoli$hanging(Entity entity, CallbackInfoReturnable<Integer> cir) {
        if (entity == this.player && Ties.held(this.player)) {
            // the count starts again when he is let go: without this he would be sent away at once, before he starts falling
            this.aboveGroundTickCount = 0;
            cir.setReturnValue(Integer.MAX_VALUE);
        }
    }
}
