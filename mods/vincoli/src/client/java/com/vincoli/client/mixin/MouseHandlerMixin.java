package com.vincoli.client.mixin;

import com.vincoli.client.ClientGame;
import com.vincoli.vincolo.Vincolo;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Upside down the mouse too, for who wants to feel really sick (in the file: "mouse_alla_rovescia"). */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), index = 0)
    private double vincoli$side(double x) {
        return ClientGame.mouse() && ClientGame.on(Vincolo.CONTROLLI_INVERTITI) ? -x : x;
    }

    @ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), index = 1)
    private double vincoli$up(double y) {
        return ClientGame.mouse() && ClientGame.on(Vincolo.CONTROLLI_INVERTITI) ? -y : y;
    }
}
