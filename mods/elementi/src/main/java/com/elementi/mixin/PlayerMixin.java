package com.elementi.mixin;

import com.elementi.element.Element;
import com.elementi.rule.Earth;
import com.elementi.rule.Rules;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Earth digs with bare hands, and does not swim. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @ModifyVariable(method = "getDestroySpeed", at = @At("STORE"), ordinal = 0)
    private float elementi$hands(float speed, @Local(argsOnly = true) BlockState state) {
        return Earth.digs((Player) (Object) this) ? Math.max(speed, Earth.speed(state)) : speed;
    }

    @ModifyReturnValue(method = "hasCorrectToolForDrops", at = @At("RETURN"))
    private boolean elementi$drops(boolean right, @Local(argsOnly = true) BlockState state) {
        return right || Earth.digs((Player) (Object) this);
    }

    @Inject(method = "updateSwimming", at = @At("HEAD"), cancellable = true)
    private void elementi$stone(CallbackInfo ci) {
        Player p = (Player) (Object) this;
        if (Rules.pays(p, Element.TERRA)) {
            p.setSwimming(false);
            ci.cancel();
        }
    }
}
