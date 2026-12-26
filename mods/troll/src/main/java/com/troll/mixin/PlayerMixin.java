package com.troll.mixin;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerLevel;
import com.troll.creature.Creatures;
import com.troll.creature.CreatureSwim;
import com.troll.creature.CreatureBody;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.troll.data.ModData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The creature's swimming and biting; and the ghost blocks: for a few seconds no block holds the player (like a spectator, on both sides: his
 * client moves through blocks and the server accepts it), and he is never "on the ground".
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isSpectator()Z"))
    private boolean troll$ghost(boolean spectator) {
        return spectator || ModData.ghost((Player) (Object) this);
    }

    /** The creature swims in its own way. */
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void troll$swim(Vec3 input, CallbackInfo ci) {
        Player p = (Player) (Object) this;
        if (p.isLocalPlayer() && CreatureBody.is(p) && CreatureSwim.travel(p, input, ((LivingEntityAccessor) p).troll$jumping())) {
            ci.cancel();
        }
    }

    /** Its bite has its own death message. */
    @Inject(method = "createAttackSource", at = @At("HEAD"), cancellable = true)
    private void troll$jaws(ItemStack weapon, CallbackInfoReturnable<DamageSource> cir) {
        Player p = (Player) (Object) this;
        if (CreatureBody.is(p) && p.level() instanceof ServerLevel level) {
            cir.setReturnValue(Creatures.source(level, Creatures.BITE, p));
        }
    }
}
