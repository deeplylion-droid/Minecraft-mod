package com.limiti.mixin;

import com.limiti.server.Hands;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    /** Tied hands: no climbing ladders and vines (but scaffolding still works: you stand on it). */
    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void limiti$noClimbing(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player && Hands.tied(player)
                && !player.getInBlockState().is(net.minecraft.world.level.block.Blocks.SCAFFOLDING)) {
            cir.setReturnValue(false);
        }
    }
}
