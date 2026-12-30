package com.vincoli.client.mixin;

import com.vincoli.client.ClientGame;
import com.vincoli.vincolo.Vincolo;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Everything upside down: forward is back, left is right. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
    @Inject(method = "tick", at = @At("TAIL"))
    private void vincoli$inverted(CallbackInfo ci) {
        if (ClientGame.on(Vincolo.CONTROLLI_INVERTITI)) {
            Input k = this.keyPresses;
            this.keyPresses = new Input(k.backward(), k.forward(), k.right(), k.left(), k.jump(), k.shift(), k.sprint());
            this.moveVector = new Vec2(-this.moveVector.x, -this.moveVector.y);
        }
    }
}
