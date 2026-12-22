package com.ondate.mixin;

import com.ondate.server.Keeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The director's remote is not dropped where a player dies: it comes back when he respawns. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "dropEquipment", at = @At("HEAD"))
    private void ondate$keepRemote(ServerLevel level, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            Keeper.stash(player);
        }
    }
}
