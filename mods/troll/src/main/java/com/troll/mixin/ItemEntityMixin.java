package com.troll.mixin;

import com.troll.creature.CreatureBody;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The creature has no pockets: what it touches, it eats (see Creatures). */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void troll$noPockets(Player player, CallbackInfo ci) {
        if (CreatureBody.is(player)) {
            ci.cancel();
        }
    }
}
