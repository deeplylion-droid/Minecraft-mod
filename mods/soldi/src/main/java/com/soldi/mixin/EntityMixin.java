package com.soldi.mixin;

import com.soldi.economy.Expenses;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A portal took a player to another world (a command that moves him does not pass here). */
@Mixin(Entity.class)
abstract class EntityMixin {
    @Inject(method = "teleportToPortalDestination", at = @At("TAIL"))
    private void soldi$crossed(ServerLevel level, TeleportTransition transition, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && player.level() != level) {
            Expenses.crossed(player, level);
        }
    }
}
