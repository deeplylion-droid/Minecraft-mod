package com.letale.client.mixin;

import com.letale.item.ModItems;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Aiming the sniper rifle is like looking through a spyglass (only the client asks this): the round
 * scope, the zoom, the slow mouse, no hands in view.
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "isScoping", at = @At("RETURN"), cancellable = true)
    private void letale$rifle(CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (!cir.getReturnValueZ() && self.isUsingItem() && self.getUseItem().is(ModItems.SNIPER_RIFLE)) {
            cir.setReturnValue(true);
        }
    }
}
