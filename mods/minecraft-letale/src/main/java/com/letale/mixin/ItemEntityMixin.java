package com.letale.mixin;

import com.letale.item.ModItems;
import com.letale.leprosy.Leprosy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The leper's bell thrown to somebody: whoever picks it up (not who threw it) has leprosy. */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void letale$bell(Player player, CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (self.level().isClientSide() || !self.getItem().is(ModItems.LEPER_BELL) || self.hasPickUpDelay()
                || !(player instanceof ServerPlayer p) || p.isSpectator()) {
            return;
        }
        Entity thrower = self.getOwner();
        if (thrower == null || thrower == player) {
            return;
        }
        if (Leprosy.give(p, thrower instanceof Player by ? by : null)) {
            self.discard();
            ci.cancel();
        }
    }
}
