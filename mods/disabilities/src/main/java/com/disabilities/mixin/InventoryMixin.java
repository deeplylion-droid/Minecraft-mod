package com.disabilities.mixin;

import com.disabilities.server.Ailments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla never empties a player's inventory this way: only other mods do, when they start a new
 * game for everybody (Minecraft Letale at every new attempt). Then the aids come back.
 */
@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Shadow
    @Final
    public Player player;

    @Inject(method = "clearContent", at = @At("TAIL"))
    private void disabilities$wiped(CallbackInfo ci) {
        if (this.player instanceof ServerPlayer server) {
            Ailments.afterWipe(server);
        }
    }
}
