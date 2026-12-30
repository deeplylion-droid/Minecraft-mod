package com.canta.client.mixin;

import com.canta.client.ClientShow;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With "blocca", in the red the legs do not answer (crouching is not walking, and the head still turns). */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
    @Inject(method = "tick", at = @At("TAIL"))
    private void canta$stop(CallbackInfo ci) {
        if (ClientShow.blocked()) {
            this.keyPresses = new Input(false, false, false, false, false, this.keyPresses.shift(), false);
            this.moveVector = Vec2.ZERO;
        }
    }
}
