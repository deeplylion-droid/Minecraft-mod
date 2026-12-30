package com.chiride.mixin;

import com.chiride.game.Ghosts;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A ghost picks nothing up. */
@Mixin({ItemEntity.class, ExperienceOrb.class})
public class PickUpMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void chiride$ghost(Player player, CallbackInfo ci) {
        if (!player.level().isClientSide() && Ghosts.is(player)) {
            ci.cancel();
        }
    }
}
