package com.troll.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.troll.data.ModData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Ghost blocks: for a few seconds no block holds the player (like a spectator, on both sides: his
 * client moves through blocks and the server accepts it), and he is never "on the ground".
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isSpectator()Z"))
    private boolean troll$ghost(boolean spectator) {
        return spectator || ModData.ghost((Player) (Object) this);
    }
}
