package com.limiti.mixin;

import com.limiti.server.Hands;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    /** Tied hands: nothing is picked up from the ground. */
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void limiti$noPickup(Player player, CallbackInfo ci) {
        if (Hands.tied(player)) {
            ci.cancel();
        }
    }
}
