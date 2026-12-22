package com.troll.mixin;

import com.troll.data.ModData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A ghost stuck inside the ground, or a player floating, is not "flying": no kick. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "getMaximumFlyingTicks", at = @At("RETURN"), cancellable = true)
    private void troll$noKick(Entity entity, CallbackInfoReturnable<Integer> cir) {
        long now = this.player.level().getGameTime();
        var s = ModData.status(this.player);
        // while it lasts, and a little after (the player is still settling)
        if (s.ghost(now - 40) || s.floating(now - 100) || s.lagging(now - 20)) {
            cir.setReturnValue(Integer.MAX_VALUE);
        }
    }
}
