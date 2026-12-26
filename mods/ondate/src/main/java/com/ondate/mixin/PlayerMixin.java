package com.ondate.mixin;

import com.ondate.abyss.Abyss;
import com.ondate.server.Keeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The director's remote is not dropped where a player dies: it comes back when he respawns. In the abyss nothing is. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "dropEquipment", at = @At("HEAD"), cancellable = true)
    private void ondate$keepRemote(ServerLevel level, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            if (level.dimension() == Abyss.DIMENSION) {
                // what falls in the sea would be lost: he has it again when he is back on the surface
                ci.cancel();
            } else {
                Keeper.stash(player);
            }
        }
    }

    @Inject(method = "getBaseExperienceReward", at = @At("HEAD"), cancellable = true)
    private void ondate$keepExperience(ServerLevel level, CallbackInfoReturnable<Integer> cir) {
        if (level.dimension() == Abyss.DIMENSION) {
            cir.setReturnValue(0);
        }
    }
}
