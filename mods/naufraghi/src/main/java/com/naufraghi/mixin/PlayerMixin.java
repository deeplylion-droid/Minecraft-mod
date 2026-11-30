package com.naufraghi.mixin;

import com.naufraghi.data.ModData;
import com.naufraghi.survival.ThirstLogic;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Too thirsty to sprint, like when too hungry. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "hasEnoughFoodToDoExhaustiveManoeuvres", at = @At("RETURN"), cancellable = true)
    private void naufraghi$thirsty(CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (cir.getReturnValueZ() && !self.getAbilities().mayfly && ModData.thirst(self).level() <= ThirstLogic.NO_SPRINT) {
            cir.setReturnValue(false);
        }
    }
}
